-- =============================================================================
-- Migration: 20261215_cart_locks_locations_uniform_paystack.sql
-- Purpose:
--   1. Atomic Concurrency Cart Reservation Locks (`SELECT ... FOR UPDATE`, 15-min TTL,
--      auto-expiry release, and seamless guest -> logged-in customer transfer)
--   2. Nigerian States + Dependent Pickup Stations (`zone_tier`, `working_days_hours`,
--      `public_holiday_status`) with Rivers (Rukpokwu / Eliozu Hub, GRA Phase 2 Hub),
--      Lagos, and Abuja hubs
--   3. Customer Delivery Location & Delivery Condition columns + strict Account Deletion
--      Escrow/In-Transit/Awaiting-Payment Safety Lock RPC
--   4. Store Profile VIP Special Package configurable price & rules
-- =============================================================================

-- 1. REAL-TIME ATOMIC CART RESERVATION LOCKS
CREATE TABLE IF NOT EXISTS public.cart_reservations (
    lock_id TEXT PRIMARY KEY,
    product_id TEXT NOT NULL,
    variant_key TEXT NOT NULL DEFAULT '',
    quantity INT NOT NULL CHECK (quantity >= 1),
    reserved_by_session_or_user TEXT NOT NULL,
    reservation_expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_cart_res_product_variant
    ON public.cart_reservations(product_id, variant_key, reservation_expires_at);
CREATE INDEX IF NOT EXISTS idx_cart_res_holder
    ON public.cart_reservations(reserved_by_session_or_user);
CREATE UNIQUE INDEX IF NOT EXISTS idx_cart_res_unique_holder_item
    ON public.cart_reservations(product_id, variant_key, reserved_by_session_or_user);

GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public.cart_reservations TO anon, authenticated, service_role;
ALTER TABLE public.cart_reservations ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Cart Reservations Public Read & Session Write" ON public.cart_reservations;
CREATE POLICY "Cart Reservations Public Read & Session Write" ON public.cart_reservations
    FOR ALL TO anon, authenticated
    USING (TRUE)
    WITH CHECK (TRUE);

-- Atomic release of expired cart locks
CREATE OR REPLACE FUNCTION public.release_expired_cart_locks()
RETURNS INT
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
DECLARE
    v_deleted INT := 0;
BEGIN
    WITH deleted AS (
        DELETE FROM public.cart_reservations
        WHERE reservation_expires_at <= NOW()
        RETURNING lock_id
    )
    SELECT COUNT(*) INTO v_deleted FROM deleted;
    RETURN v_deleted;
END;
$$;

-- Atomic Cart Item Reservation using SELECT ... FOR UPDATE on product row
CREATE OR REPLACE FUNCTION public.reserve_cart_item_atomic(
    p_product_id TEXT,
    p_variant_key TEXT DEFAULT '',
    p_quantity INT DEFAULT 1,
    p_session_or_user TEXT DEFAULT '',
    p_ttl_minutes INT DEFAULT 15
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
DECLARE
    v_stock INT := 0;
    v_reserved_other INT := 0;
    v_existing RECORD;
    v_expires_at TIMESTAMPTZ := NOW() + make_interval(mins => GREATEST(1, COALESCE(p_ttl_minutes, 15)));
    v_clean_variant TEXT := COALESCE(p_variant_key, '');
    v_clean_qty INT := GREATEST(1, COALESCE(p_quantity, 1));
    v_lock_id TEXT;
BEGIN
    IF COALESCE(TRIM(p_product_id), '') = '' OR COALESCE(TRIM(p_session_or_user), '') = '' THEN
        RETURN jsonb_build_object('ok', false, 'reason', 'invalid_arguments', 'message', 'Product ID and session ID are required.');
    END IF;

    -- Purge expired reservations first
    DELETE FROM public.cart_reservations WHERE reservation_expires_at <= NOW();

    -- Lock product inventory row for serialized concurrency protection
    SELECT COALESCE(stock_quantity, 0) INTO v_stock
    FROM public.products
    WHERE id = p_product_id
    FOR UPDATE;

    IF NOT FOUND THEN
        SELECT COALESCE(remaining_stock, 0) INTO v_stock
        FROM public.partner_products
        WHERE id = p_product_id OR partner_product_id = p_product_id
        FOR UPDATE;
    END IF;

    IF v_stock IS NULL OR v_stock <= 0 THEN
        RETURN jsonb_build_object('ok', false, 'reason', 'out_of_stock', 'available', 0, 'message', 'Product is currently out of stock.');
    END IF;

    SELECT COALESCE(SUM(quantity), 0) INTO v_reserved_other
    FROM public.cart_reservations
    WHERE product_id = p_product_id
      AND reservation_expires_at > NOW()
      AND reserved_by_session_or_user <> p_session_or_user;

    IF (v_stock - v_reserved_other) < v_clean_qty THEN
        RETURN jsonb_build_object(
            'ok', false,
            'reason', 'reserved_by_other_cart',
            'available', GREATEST(0, v_stock - v_reserved_other),
            'reserved_other', v_reserved_other,
            'message', 'Currently Reserved in Another Cart'
        );
    END IF;

    SELECT * INTO v_existing
    FROM public.cart_reservations
    WHERE product_id = p_product_id
      AND variant_key = v_clean_variant
      AND reserved_by_session_or_user = p_session_or_user
    FOR UPDATE;

    IF FOUND THEN
        v_lock_id := v_existing.lock_id;
        UPDATE public.cart_reservations
        SET quantity = v_clean_qty,
            reservation_expires_at = v_expires_at,
            updated_at = NOW()
        WHERE lock_id = v_lock_id;
    ELSE
        v_lock_id := 'LOCK-' || p_product_id || '-' || substr(md5(p_session_or_user || '-' || v_clean_variant), 1, 8);
        INSERT INTO public.cart_reservations(
            lock_id, product_id, variant_key, quantity, reserved_by_session_or_user, reservation_expires_at
        ) VALUES (
            v_lock_id, p_product_id, v_clean_variant, v_clean_qty, p_session_or_user, v_expires_at
        );
    END IF;

    RETURN jsonb_build_object(
        'ok', true,
        'lock_id', v_lock_id,
        'product_id', p_product_id,
        'variant_key', v_clean_variant,
        'quantity', v_clean_qty,
        'reserved_by_session_or_user', p_session_or_user,
        'reservation_expires_at', v_expires_at,
        'remaining_available', GREATEST(0, v_stock - v_reserved_other - v_clean_qty)
    );
END;
$$;

-- Release a specific item lock (or all locks if product_id is blank)
CREATE OR REPLACE FUNCTION public.release_cart_reservation(
    p_product_id TEXT DEFAULT '',
    p_variant_key TEXT DEFAULT '',
    p_session_or_user TEXT DEFAULT ''
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
DECLARE
    v_deleted INT := 0;
BEGIN
    IF COALESCE(TRIM(p_session_or_user), '') = '' THEN
        RETURN jsonb_build_object('ok', false, 'deleted', 0);
    END IF;

    IF COALESCE(TRIM(p_product_id), '') = '' THEN
        WITH d AS (
            DELETE FROM public.cart_reservations
            WHERE reserved_by_session_or_user = p_session_or_user
            RETURNING lock_id
        )
        SELECT COUNT(*) INTO v_deleted FROM d;
    ELSE
        WITH d AS (
            DELETE FROM public.cart_reservations
            WHERE product_id = p_product_id
              AND variant_key = COALESCE(p_variant_key, '')
              AND reserved_by_session_or_user = p_session_or_user
            RETURNING lock_id
        )
        SELECT COUNT(*) INTO v_deleted FROM d;
    END IF;

    RETURN jsonb_build_object('ok', true, 'deleted', v_deleted);
END;
$$;

-- Seamless lock transfer when a Guest logs in or signs up at checkout
CREATE OR REPLACE FUNCTION public.transfer_guest_cart_locks_to_user(
    p_guest_session_id TEXT,
    p_customer_id TEXT
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
DECLARE
    v_row RECORD;
    v_transferred INT := 0;
BEGIN
    IF COALESCE(TRIM(p_guest_session_id), '') = '' OR COALESCE(TRIM(p_customer_id), '') = '' THEN
        RETURN jsonb_build_object('ok', false, 'transferred', 0);
    END IF;

    DELETE FROM public.cart_reservations WHERE reservation_expires_at <= NOW();

    FOR v_row IN
        SELECT * FROM public.cart_reservations
        WHERE reserved_by_session_or_user = p_guest_session_id
        FOR UPDATE
    LOOP
        UPDATE public.cart_reservations
        SET quantity = GREATEST(quantity, v_row.quantity),
            reservation_expires_at = GREATEST(reservation_expires_at, v_row.reservation_expires_at),
            updated_at = NOW()
        WHERE product_id = v_row.product_id
          AND variant_key = v_row.variant_key
          AND reserved_by_session_or_user = p_customer_id;

        IF FOUND THEN
            DELETE FROM public.cart_reservations WHERE lock_id = v_row.lock_id;
        ELSE
            UPDATE public.cart_reservations
            SET reserved_by_session_or_user = p_customer_id,
                updated_at = NOW()
            WHERE lock_id = v_row.lock_id;
        END IF;
        v_transferred := v_transferred + 1;
    END LOOP;

    RETURN jsonb_build_object('ok', true, 'transferred', v_transferred);
END;
$$;

GRANT EXECUTE ON FUNCTION public.release_expired_cart_locks() TO anon, authenticated, service_role;
GRANT EXECUTE ON FUNCTION public.reserve_cart_item_atomic(TEXT, TEXT, INT, TEXT, INT) TO anon, authenticated, service_role;
GRANT EXECUTE ON FUNCTION public.release_cart_reservation(TEXT, TEXT, TEXT) TO anon, authenticated, service_role;
GRANT EXECUTE ON FUNCTION public.transfer_guest_cart_locks_to_user(TEXT, TEXT) TO anon, authenticated, service_role;

-- 2. PICKUP STATIONS: ZONE TIER, WORKING DAYS/HOURS & PUBLIC HOLIDAY OPERATING STATUS
CREATE TABLE IF NOT EXISTS public.pickup_stations (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    state TEXT NOT NULL,
    city TEXT DEFAULT '',
    address TEXT DEFAULT '',
    phone TEXT DEFAULT '',
    opening_hours TEXT DEFAULT 'Mon-Sat 8:00 AM - 6:00 PM',
    station_fee_naira DOUBLE PRECISION DEFAULT 1500,
    partner_id TEXT DEFAULT '',
    zone_tier TEXT DEFAULT 'Zone A: Core/Same Area',
    working_days_hours TEXT DEFAULT 'Mon-Sat: 8:00 AM - 6:00 PM',
    public_holiday_status TEXT DEFAULT 'Open 10:00 AM - 3:00 PM on Public Holidays',
    is_active BOOLEAN DEFAULT TRUE
);

ALTER TABLE public.pickup_stations ADD COLUMN IF NOT EXISTS zone_tier TEXT DEFAULT 'Zone A: Core/Same Area';
ALTER TABLE public.pickup_stations ADD COLUMN IF NOT EXISTS working_days_hours TEXT DEFAULT 'Mon-Sat: 8:00 AM - 6:00 PM';
ALTER TABLE public.pickup_stations ADD COLUMN IF NOT EXISTS public_holiday_status TEXT DEFAULT 'Open 10:00 AM - 3:00 PM on Public Holidays';

INSERT INTO public.pickup_stations(
    id, name, state, city, address, phone, opening_hours, station_fee_naira,
    zone_tier, working_days_hours, public_holiday_status, is_active
) VALUES
    (
        'stn_rivers_rukpokwu',
        'Rukpokwu / Eliozu Hub',
        'Rivers',
        'Port Harcourt',
        'Plot 14 Airport Road, Rukpokwu / Eliozu Junction, Port Harcourt, Rivers State',
        '+2348091002201',
        'Mon-Sat: 8:00 AM - 6:00 PM',
        1500,
        'Zone B: Neighboring Metropolis',
        'Mon-Sat: 8:00 AM - 6:00 PM',
        'Open 10:00 AM - 3:00 PM on Public Holidays (Closed Christmas & New Year Day)',
        TRUE
    ),
    (
        'stn_rivers_gra2',
        'GRA Phase 2 Hub',
        'Rivers',
        'Port Harcourt',
        'No. 22 Sani Abacha Road, New GRA Phase 2, Port Harcourt, Rivers State',
        '+2348091002202',
        'Mon-Sat: 8:00 AM - 7:00 PM',
        1500,
        'Zone A: Core/Same Area',
        'Mon-Sat: 8:00 AM - 7:00 PM',
        'Open 10:00 AM - 4:00 PM on Public Holidays',
        TRUE
    ),
    (
        'stn_lagos_ikeja',
        'Ikeja Computer Village Hub',
        'Lagos',
        'Lagos',
        '18 Kodesoh Street, Ikeja Underbridge, Ikeja, Lagos State',
        '+2348091001101',
        'Mon-Sat: 8:00 AM - 7:00 PM',
        1500,
        'Zone A: Core/Same Area',
        'Mon-Sat: 8:00 AM - 7:00 PM',
        'Open 10:00 AM - 4:00 PM on Public Holidays',
        TRUE
    ),
    (
        'stn_lagos_lekki',
        'Lekki Phase 1 Hub',
        'Lagos',
        'Lagos',
        'Suite 4 Admiralty Way, Lekki Phase 1, Lagos State',
        '+2348091001102',
        'Mon-Sat: 8:30 AM - 6:30 PM',
        1500,
        'Zone B: Neighboring Metropolis',
        'Mon-Sat: 8:30 AM - 6:30 PM',
        'Open 11:00 AM - 3:00 PM on Public Holidays',
        TRUE
    ),
    (
        'stn_abuja_wuse2',
        'Wuse II Aminu Kano Hub',
        'FCT (Abuja)',
        'Abuja',
        'Plot 412 Aminu Kano Crescent, Wuse II, Abuja FCT',
        '+2348091003301',
        'Mon-Sat: 8:00 AM - 6:00 PM',
        1500,
        'Zone A: Core/Same Area',
        'Mon-Sat: 8:00 AM - 6:00 PM',
        'Open 10:00 AM - 3:00 PM on Public Holidays',
        TRUE
    ),
    (
        'stn_abuja_garki',
        'Garki Area 11 Hub',
        'FCT (Abuja)',
        'Abuja',
        'Suite 12 Gimbiya Street, Area 11, Garki, Abuja FCT',
        '+2348091003302',
        'Mon-Sat: 8:30 AM - 6:00 PM',
        1500,
        'Zone B: Neighboring Metropolis',
        'Mon-Sat: 8:30 AM - 6:00 PM',
        'Closed on Federal Public Holidays',
        TRUE
    )
ON CONFLICT (id) DO UPDATE SET
    name = EXCLUDED.name,
    state = EXCLUDED.state,
    city = EXCLUDED.city,
    address = EXCLUDED.address,
    zone_tier = EXCLUDED.zone_tier,
    working_days_hours = EXCLUDED.working_days_hours,
    public_holiday_status = EXCLUDED.public_holiday_status,
    is_active = TRUE;

-- 3. CUSTOMER LOCATION HIERARCHY & STORE PROFILE VIP PACKAGE CONFIG
ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS state TEXT DEFAULT '';
ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS pickup_station_id TEXT DEFAULT '';
ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS delivery_zone_tier TEXT DEFAULT '';
ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS delivery_condition_id TEXT DEFAULT 'cond_pickup';
ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS street_address TEXT DEFAULT '';

ALTER TABLE public.store_profile ADD COLUMN IF NOT EXISTS vip_package_price_naira DOUBLE PRECISION DEFAULT 10000;
ALTER TABLE public.store_profile ADD COLUMN IF NOT EXISTS vip_package_rules TEXT DEFAULT 'Curated luxury gift wrapping, fragile-care handling, & priority concierge courier for estates, hotels, and corporate venues.';

-- 4. UPGRADE ACCOUNT DELETION GUARD RPC:
--    Blocks deletion if customer has ANY active order in transit, awaiting payment,
--    active uncollected batch, locked in escrow, or open dispute.
CREATE OR REPLACE FUNCTION public.request_customer_account_deletion(p_customer_id TEXT)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
DECLARE
    v_blocking_escrow INT := 0;
    v_blocking_dispute INT := 0;
    v_blocking_orders INT := 0;
    v_blocking_batches INT := 0;
BEGIN
    SELECT COUNT(*) INTO v_blocking_escrow
    FROM public.escrow_transactions
    WHERE customer_id = p_customer_id
      AND escrow_status IN (
          'in_escrow_awaiting_delivery',
          'in_escrow_1hr_inspection',
          'disputed_hold',
          'HELD',
          'INSPECTION_ACTIVE',
          'FROZEN_DISPUTE'
      );

    SELECT COUNT(*) INTO v_blocking_dispute
    FROM public.disputes
    WHERE customer_id = p_customer_id
      AND refund_status IN ('OPEN_FROZEN', 'UNDER_REVIEW');

    SELECT COUNT(*) INTO v_blocking_orders
    FROM public.orders
    WHERE customer_id = p_customer_id
      AND (
          UPPER(COALESCE(status, '')) IN ('OUT_FOR_DELIVERY', 'PENDING_VERIFICATION', 'PENDING', 'CONFIRMED')
          OR LOWER(COALESCE(cashless_state, '')) IN ('unpaid', 'in_escrow_awaiting_delivery', 'in_escrow_1hr_inspection', 'disputed_hold')
          OR UPPER(COALESCE(escrow_status, '')) IN ('HELD', 'DELIVERY_CONFIRMED', 'DISPUTED')
      );

    SELECT COUNT(*) INTO v_blocking_batches
    FROM public.shipment_batches sb
    JOIN public.orders o ON o.order_id = sb.order_id
    WHERE o.customer_id = p_customer_id
      AND sb.handover_verified_at IS NULL
      AND UPPER(COALESCE(sb.batch_status, '')) NOT IN ('CANCELLED', 'REFUNDED', 'HANDED_OVER');

    IF v_blocking_escrow > 0 OR v_blocking_dispute > 0 OR v_blocking_orders > 0 OR v_blocking_batches > 0 THEN
        RETURN jsonb_build_object(
            'allowed', false,
            'blocking_escrow_count', v_blocking_escrow,
            'blocking_dispute_count', v_blocking_dispute,
            'blocking_orders_count', v_blocking_orders,
            'blocking_batches_count', v_blocking_batches,
            'message', 'Account deletion blocked: you have active orders in transit, awaiting payment, or locked in Paystack Escrow.'
        );
    END IF;

    UPDATE public.profiles
    SET account_deletion_status = 'DELETED',
        deletion_requested_at = COALESCE(deletion_requested_at, NOW()),
        deleted_at = NOW(),
        updated_at = NOW()
    WHERE id = p_customer_id OR auth_user_id::TEXT = p_customer_id;

    DELETE FROM public.cart_reservations WHERE reserved_by_session_or_user = p_customer_id;
    DELETE FROM public.saved_payment_cards WHERE customer_id = p_customer_id;
    DELETE FROM public.customers WHERE id = p_customer_id;

    RETURN jsonb_build_object('allowed', true, 'message', 'Account and saved personal data deleted.');
END;
$$;

-- 5. PG_CRON 1-MINUTE SWEEP FOR EXPIRED CART RESERVATIONS
DO $$
DECLARE
    v_existing_cart_job BIGINT;
BEGIN
    SELECT jobid INTO v_existing_cart_job
    FROM cron.job
    WHERE jobname = 'release_expired_cart_locks_1min'
    LIMIT 1;

    IF v_existing_cart_job IS NULL THEN
        PERFORM cron.schedule(
            'release_expired_cart_locks_1min',
            '* * * * *',
            $cron$SELECT public.release_expired_cart_locks();$cron$
        );
    END IF;
EXCEPTION WHEN OTHERS THEN
    NULL;
END $$;

DO $$ BEGIN ALTER PUBLICATION supabase_realtime ADD TABLE public.cart_reservations; EXCEPTION WHEN OTHERS THEN NULL; END $$;

NOTIFY pgrst, 'reload schema';
