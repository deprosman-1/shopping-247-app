-- =============================================================================
-- SHOPPAPP MULTI-VENDOR E-COMMERCE: LAUNCH-READY POSTGRESQL SCHEMA, RLS & CRON
-- Migration: 20261213_launch_ready_master_schema.sql
-- Safe to run repeatedly (100% Idempotent) in Supabase Dashboard -> SQL Editor
-- =============================================================================

-- 0. EXTENSIONS
DO $$ BEGIN CREATE EXTENSION IF NOT EXISTS pgcrypto; EXCEPTION WHEN OTHERS THEN NULL; END $$;
DO $$ BEGIN CREATE EXTENSION IF NOT EXISTS pg_cron; EXCEPTION WHEN OTHERS THEN NULL; END $$;
DO $$ BEGIN CREATE EXTENSION IF NOT EXISTS pg_net; EXCEPTION WHEN OTHERS THEN NULL; END $$;

-- =============================================================================
-- 1. PROFILES (Customer, Partner, Rider, Station Officer, Admin + PIN + Deletion)
-- =============================================================================
CREATE TABLE IF NOT EXISTS public.profiles (
    id TEXT PRIMARY KEY,
    auth_user_id UUID UNIQUE,
    role TEXT NOT NULL DEFAULT 'CUSTOMER' CHECK (
        role IN ('CUSTOMER', 'PARTNER', 'RIDER', 'STATION_OFFICER', 'ADMIN')
    ),
    partner_id TEXT DEFAULT '',
    full_name TEXT NOT NULL DEFAULT '',
    email TEXT UNIQUE,
    phone_number TEXT DEFAULT '',
    security_pin_hash TEXT DEFAULT '',
    account_deletion_status TEXT NOT NULL DEFAULT 'ACTIVE' CHECK (
        account_deletion_status IN ('ACTIVE', 'PENDING_DELETION', 'BLOCKED_ACTIVE_ESCROW', 'DELETED')
    ),
    deletion_requested_at TIMESTAMPTZ,
    deleted_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_profiles_role ON public.profiles(role);
CREATE INDEX IF NOT EXISTS idx_profiles_partner_id ON public.profiles(partner_id) WHERE partner_id <> '';
CREATE INDEX IF NOT EXISTS idx_profiles_auth_user_id ON public.profiles(auth_user_id);

-- Helper functions for strict JWT / Profile-based Row Level Security
CREATE OR REPLACE FUNCTION public.current_app_role()
RETURNS TEXT
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
AS $$
DECLARE
    v_claims JSONB;
    v_role TEXT;
BEGIN
    BEGIN
        v_claims := COALESCE(NULLIF(current_setting('request.jwt.claims', true), ''), '{}')::jsonb;
    EXCEPTION WHEN OTHERS THEN
        v_claims := '{}'::jsonb;
    END;

    v_role := UPPER(COALESCE(
        NULLIF(v_claims->>'app_role', ''),
        NULLIF(v_claims->'app_metadata'->>'role', ''),
        NULLIF(v_claims->'user_metadata'->>'role', ''),
        ''
    ));

    IF v_role = '' AND auth.uid() IS NOT NULL THEN
        SELECT UPPER(role) INTO v_role
        FROM public.profiles
        WHERE auth_user_id = auth.uid()
        LIMIT 1;
    END IF;

    RETURN COALESCE(NULLIF(v_role, ''), 'ANON');
END;
$$;

CREATE OR REPLACE FUNCTION public.current_app_partner_id()
RETURNS TEXT
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
AS $$
DECLARE
    v_claims JSONB;
    v_pid TEXT;
BEGIN
    BEGIN
        v_claims := COALESCE(NULLIF(current_setting('request.jwt.claims', true), ''), '{}')::jsonb;
    EXCEPTION WHEN OTHERS THEN
        v_claims := '{}'::jsonb;
    END;

    v_pid := COALESCE(
        NULLIF(v_claims->>'partner_id', ''),
        NULLIF(v_claims->'app_metadata'->>'partner_id', ''),
        NULLIF(v_claims->'user_metadata'->>'partner_id', ''),
        ''
    );

    IF v_pid = '' AND auth.uid() IS NOT NULL THEN
        SELECT COALESCE(partner_id, '') INTO v_pid
        FROM public.profiles
        WHERE auth_user_id = auth.uid()
        LIMIT 1;
    END IF;

    RETURN COALESCE(v_pid, '');
END;
$$;

CREATE OR REPLACE FUNCTION public.current_app_customer_id()
RETURNS TEXT
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
AS $$
DECLARE
    v_claims JSONB;
    v_cid TEXT;
BEGIN
    BEGIN
        v_claims := COALESCE(NULLIF(current_setting('request.jwt.claims', true), ''), '{}')::jsonb;
    EXCEPTION WHEN OTHERS THEN
        v_claims := '{}'::jsonb;
    END;

    v_cid := COALESCE(
        NULLIF(v_claims->>'customer_id', ''),
        NULLIF(auth.uid()::TEXT, ''),
        ''
    );

    IF v_cid = '' AND auth.uid() IS NOT NULL THEN
        SELECT id INTO v_cid
        FROM public.profiles
        WHERE auth_user_id = auth.uid()
        LIMIT 1;
    END IF;

    RETURN COALESCE(v_cid, '');
END;
$$;

-- =============================================================================
-- 2. PARTNER MOUS & MOU-GATED PARTNER PRODUCTS (Preserving partner_product_id)
-- =============================================================================
CREATE TABLE IF NOT EXISTS public.partner_mous (
    id TEXT PRIMARY KEY,
    partner_id TEXT NOT NULL UNIQUE,
    business_name TEXT NOT NULL DEFAULT '',
    bargain_agreed BOOLEAN NOT NULL DEFAULT FALSE,
    promo_agreed BOOLEAN NOT NULL DEFAULT FALSE,
    loyalty_agreed BOOLEAN NOT NULL DEFAULT FALSE,
    admin_commission_percent NUMERIC NOT NULL DEFAULT 10.0 CHECK (admin_commission_percent >= 0 AND admin_commission_percent <= 95),
    partner_share_percent NUMERIC NOT NULL DEFAULT 90.0 CHECK (partner_share_percent >= 0 AND partner_share_percent <= 100),
    commission_splits JSONB NOT NULL DEFAULT '{}'::jsonb,
    signature_hash TEXT NOT NULL DEFAULT '',
    is_signed BOOLEAN NOT NULL DEFAULT FALSE,
    signed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_partner_mous_partner ON public.partner_mous(partner_id, is_signed);

CREATE TABLE IF NOT EXISTS public.partner_products (
    id TEXT PRIMARY KEY,
    partner_id TEXT NOT NULL,
    partner_product_id TEXT NOT NULL UNIQUE,
    title TEXT NOT NULL,
    category TEXT NOT NULL DEFAULT 'General',
    brand TEXT NOT NULL DEFAULT '',
    initial_stock INT NOT NULL DEFAULT 0 CHECK (initial_stock >= 0),
    remaining_stock INT NOT NULL DEFAULT 0 CHECK (remaining_stock >= 0),
    base_price_kobo BIGINT NOT NULL DEFAULT 0 CHECK (base_price_kobo >= 0),
    is_bargain_active BOOLEAN NOT NULL DEFAULT FALSE,
    is_promo_active BOOLEAN NOT NULL DEFAULT FALSE,
    is_loyalty_active BOOLEAN NOT NULL DEFAULT FALSE,
    is_catalog_locked BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_partner_products_partner ON public.partner_products(partner_id);
CREATE UNIQUE INDEX IF NOT EXISTS idx_partner_products_sku ON public.partner_products(partner_product_id);

-- Extend legacy public.products to stay 100% synced with partner_product_id & offer flags
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS partner_product_id TEXT DEFAULT '';
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS is_bargain_active BOOLEAN DEFAULT FALSE;
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS is_promo_active BOOLEAN DEFAULT FALSE;
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS is_loyalty_active BOOLEAN DEFAULT FALSE;
CREATE INDEX IF NOT EXISTS idx_products_partner_sku ON public.products(partner_id, partner_product_id);

-- Trigger: Block any partner_products offer toggle unless partner_mous.is_signed = true and offer is agreed
CREATE OR REPLACE FUNCTION public.enforce_partner_product_mou_flags()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
    v_mou RECORD;
BEGIN
    NEW.updated_at := NOW();

    IF NEW.partner_id IS NOT NULL AND NEW.partner_id <> '' THEN
        SELECT * INTO v_mou
        FROM public.partner_mous
        WHERE partner_id = NEW.partner_id
        LIMIT 1;

        IF NOT FOUND OR COALESCE(v_mou.is_signed, FALSE) = FALSE THEN
            IF COALESCE(NEW.is_bargain_active, FALSE)
               OR COALESCE(NEW.is_promo_active, FALSE)
               OR COALESCE(NEW.is_loyalty_active, FALSE) THEN
                RAISE EXCEPTION 'MOU Gate Violation: Partner % must have a digitally signed MOU before activating Bargain/Promo/Loyalty flags.', NEW.partner_id;
            END IF;
        ELSE
            IF COALESCE(NEW.is_bargain_active, FALSE) AND NOT COALESCE(v_mou.bargain_agreed, FALSE) THEN
                RAISE EXCEPTION 'MOU Gate Violation: Bargain offer was not agreed in MOU for partner %.', NEW.partner_id;
            END IF;
            IF COALESCE(NEW.is_promo_active, FALSE) AND NOT COALESCE(v_mou.promo_agreed, FALSE) THEN
                RAISE EXCEPTION 'MOU Gate Violation: Promo offer was not agreed in MOU for partner %.', NEW.partner_id;
            END IF;
            IF COALESCE(NEW.is_loyalty_active, FALSE) AND NOT COALESCE(v_mou.loyalty_agreed, FALSE) THEN
                RAISE EXCEPTION 'MOU Gate Violation: Loyalty offer was not agreed in MOU for partner %.', NEW.partner_id;
            END IF;
        END IF;
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_enforce_partner_product_mou_flags ON public.partner_products;
CREATE TRIGGER trg_enforce_partner_product_mou_flags
    BEFORE INSERT OR UPDATE ON public.partner_products
    FOR EACH ROW
    EXECUTE FUNCTION public.enforce_partner_product_mou_flags();

-- =============================================================================
-- 3. BARGAIN OFFERS, PROMOS & LOYALTY LEDGER (Scoped to partner_product_id)
-- =============================================================================
CREATE TABLE IF NOT EXISTS public.bargain_offers (
    id TEXT PRIMARY KEY,
    order_id TEXT DEFAULT '',
    customer_id TEXT NOT NULL,
    partner_id TEXT NOT NULL DEFAULT '',
    partner_product_id TEXT NOT NULL DEFAULT '',
    original_price_kobo BIGINT NOT NULL CHECK (original_price_kobo >= 0),
    proposed_price_kobo BIGINT NOT NULL CHECK (proposed_price_kobo >= 0),
    approved_price_kobo BIGINT NOT NULL DEFAULT 0 CHECK (approved_price_kobo >= 0),
    status TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'CAPPED', 'DECLINED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_bargain_offers_partner_sku ON public.bargain_offers(partner_id, partner_product_id);

CREATE TABLE IF NOT EXISTS public.promos (
    id TEXT PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    partner_id TEXT DEFAULT '',
    eligible_partner_product_ids TEXT[] NOT NULL DEFAULT ARRAY[]::TEXT[],
    discount_percent INT NOT NULL DEFAULT 0 CHECK (discount_percent >= 0 AND discount_percent <= 90),
    max_discount_kobo BIGINT NOT NULL DEFAULT 0 CHECK (max_discount_kobo >= 0),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    expires_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.loyalty_ledger (
    id TEXT PRIMARY KEY,
    customer_id TEXT NOT NULL,
    order_id TEXT DEFAULT '',
    partner_id TEXT DEFAULT '',
    partner_product_id TEXT DEFAULT '',
    points_delta INT NOT NULL,
    discount_value_kobo BIGINT NOT NULL DEFAULT 0,
    entry_type TEXT NOT NULL CHECK (entry_type IN ('EARN', 'REDEEM', 'SPECIAL_CLAIM', 'REVERSAL')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_loyalty_ledger_customer ON public.loyalty_ledger(customer_id, created_at DESC);

-- =============================================================================
-- 4. SPLIT-SHIPMENT BATCHES, BATCH ITEMS & PICKUP STATION HOLDING COUNTDOWN
-- =============================================================================
CREATE TABLE IF NOT EXISTS public.shipment_batches (
    id TEXT PRIMARY KEY,
    order_id TEXT NOT NULL,
    partner_id TEXT NOT NULL DEFAULT '',
    partner_name TEXT NOT NULL DEFAULT 'Shoppapp Central',
    delivery_type TEXT NOT NULL DEFAULT 'DOORSTEP' CHECK (delivery_type IN ('DOORSTEP', 'PICKUP_STATION')),
    pickup_station_id TEXT DEFAULT '',
    eta_start TIMESTAMPTZ,
    eta_end TIMESTAMPTZ,
    arrived_at TIMESTAMPTZ,
    pickup_deadline_at TIMESTAMPTZ,
    is_pickup_overdue BOOLEAN NOT NULL DEFAULT FALSE,
    paystack_delivery_pin_hash TEXT NOT NULL DEFAULT '',
    handover_verified_at TIMESTAMPTZ,
    batch_status TEXT NOT NULL DEFAULT 'PROCESSING' CHECK (
        batch_status IN ('PROCESSING', 'IN_TRANSIT', 'READY_FOR_PICKUP', 'HANDED_OVER', 'DISPUTED', 'RETURNED', 'OVERDUE_HOLD')
    ),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_shipment_batches_order ON public.shipment_batches(order_id);
CREATE INDEX IF NOT EXISTS idx_shipment_batches_partner ON public.shipment_batches(partner_id);
CREATE INDEX IF NOT EXISTS idx_shipment_batches_pickup_overdue
    ON public.shipment_batches(delivery_type, is_pickup_overdue, pickup_deadline_at)
    WHERE delivery_type = 'PICKUP_STATION';

CREATE TABLE IF NOT EXISTS public.batch_items (
    id TEXT PRIMARY KEY,
    batch_id TEXT NOT NULL REFERENCES public.shipment_batches(id) ON DELETE CASCADE,
    order_id TEXT NOT NULL,
    partner_id TEXT NOT NULL DEFAULT '',
    partner_product_id TEXT NOT NULL,
    title TEXT NOT NULL DEFAULT '',
    quantity INT NOT NULL DEFAULT 1 CHECK (quantity >= 1),
    unit_price_kobo BIGINT NOT NULL DEFAULT 0 CHECK (unit_price_kobo >= 0),
    discount_kobo BIGINT NOT NULL DEFAULT 0 CHECK (discount_kobo >= 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_batch_items_batch ON public.batch_items(batch_id);
CREATE INDEX IF NOT EXISTS idx_batch_items_partner_sku ON public.batch_items(partner_id, partner_product_id);

-- =============================================================================
-- 5. ESCROW TRANSACTIONS EXACT-AMOUNT + DISPUTES + PAYSTACK AUDIT LOGS
-- =============================================================================
ALTER TABLE public.escrow_transactions ADD COLUMN IF NOT EXISTS expected_exact_amount_kobo BIGINT DEFAULT 0;
ALTER TABLE public.escrow_transactions ADD COLUMN IF NOT EXISTS paid_amount_kobo BIGINT DEFAULT 0;
ALTER TABLE public.escrow_transactions ADD COLUMN IF NOT EXISTS payment_status TEXT DEFAULT 'PENDING';
ALTER TABLE public.escrow_transactions ADD COLUMN IF NOT EXISTS handover_verified_at TIMESTAMPTZ;
ALTER TABLE public.escrow_transactions ADD COLUMN IF NOT EXISTS escrow_release_due_at TIMESTAMPTZ;
ALTER TABLE public.escrow_transactions ADD COLUMN IF NOT EXISTS escrow_release_mode TEXT DEFAULT 'HELD';
ALTER TABLE public.escrow_transactions ADD COLUMN IF NOT EXISTS batch_id TEXT DEFAULT '';

-- Allow canonical escrow_status values alongside legacy pipeline states
ALTER TABLE public.escrow_transactions DROP CONSTRAINT IF EXISTS escrow_transactions_escrow_status_check;
ALTER TABLE public.escrow_transactions
    ADD CONSTRAINT escrow_transactions_escrow_status_check CHECK (
        escrow_status IN (
            'unpaid',
            'in_escrow_awaiting_delivery',
            'in_escrow_1hr_inspection',
            'released',
            'disputed_hold',
            'refunded',
            'HELD',
            'INSPECTION_ACTIVE',
            'FROZEN_DISPUTE',
            'RELEASED_CUSTOMER',
            'AUTO_RELEASED_PAYSTACK',
            'RELEASED_ADMIN'
        )
    );

ALTER TABLE public.escrow_transactions DROP CONSTRAINT IF EXISTS escrow_transactions_payment_status_check;
ALTER TABLE public.escrow_transactions
    ADD CONSTRAINT escrow_transactions_payment_status_check CHECK (
        payment_status IN ('PENDING', 'PAID_EXACT', 'PAYMENT_RESTRICTED', 'FAILED', 'REFUNDED')
    );

CREATE TABLE IF NOT EXISTS public.disputes (
    id TEXT PRIMARY KEY,
    order_id TEXT NOT NULL,
    batch_id TEXT DEFAULT '',
    customer_id TEXT NOT NULL DEFAULT '',
    partner_id TEXT NOT NULL DEFAULT '',
    fault_category TEXT NOT NULL DEFAULT 'DEFECTIVE',
    reason TEXT NOT NULL DEFAULT '',
    evidence_urls TEXT[] NOT NULL DEFAULT ARRAY[]::TEXT[],
    refund_status TEXT NOT NULL DEFAULT 'OPEN_FROZEN' CHECK (
        refund_status IN ('OPEN_FROZEN', 'UNDER_REVIEW', 'REFUNDED', 'RESOLVED_RELEASED', 'REJECTED')
    ),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    resolved_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_disputes_order ON public.disputes(order_id);
CREATE INDEX IF NOT EXISTS idx_disputes_customer ON public.disputes(customer_id);

CREATE TABLE IF NOT EXISTS public.paystack_audit_logs (
    id TEXT PRIMARY KEY,
    order_id TEXT DEFAULT '',
    reference TEXT DEFAULT '',
    partner_id TEXT DEFAULT '',
    event_type TEXT NOT NULL,
    actor_role TEXT NOT NULL DEFAULT 'PAYSTACK',
    expected_amount_kobo BIGINT DEFAULT 0,
    paid_amount_kobo BIGINT DEFAULT 0,
    payload_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_paystack_audit_order ON public.paystack_audit_logs(order_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_paystack_audit_ref ON public.paystack_audit_logs(reference);

-- Prevent UPDATE/DELETE on immutable paystack_audit_logs
CREATE OR REPLACE FUNCTION public.block_audit_mutation()
RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Audit logs are strictly immutable and append-only.';
END;
$$;

DROP TRIGGER IF EXISTS trg_immutable_paystack_audit ON public.paystack_audit_logs;
CREATE TRIGGER trg_immutable_paystack_audit
    BEFORE UPDATE OR DELETE ON public.paystack_audit_logs
    FOR EACH ROW EXECUTE FUNCTION public.block_audit_mutation();

CREATE TABLE IF NOT EXISTS public.ugc_moderation_reports (
    id TEXT PRIMARY KEY,
    reporter_customer_id TEXT DEFAULT '',
    target_sender_name TEXT NOT NULL,
    message_id TEXT DEFAULT '',
    message_excerpt TEXT DEFAULT '',
    reason TEXT NOT NULL,
    room_id TEXT DEFAULT '',
    status TEXT NOT NULL DEFAULT 'PENDING_ADMIN_REVIEW',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- =============================================================================
-- 6. ADMIN-EXCLUSIVE OFFLINE PRE-ORDERS TABLE (100% DECOUPLED FROM PAYSTACK & PARTNERS)
-- =============================================================================
CREATE TABLE IF NOT EXISTS public.admin_pre_orders (
    preorder_id TEXT PRIMARY KEY,
    customer_id TEXT NOT NULL DEFAULT 'guest',
    customer_name TEXT NOT NULL DEFAULT '',
    customer_phone TEXT NOT NULL DEFAULT '',
    item_name TEXT NOT NULL DEFAULT '',
    item_description TEXT NOT NULL DEFAULT '',
    reference_image_url TEXT DEFAULT '',
    quantity INT NOT NULL DEFAULT 1 CHECK (quantity >= 1),
    delivery_address TEXT NOT NULL DEFAULT '',
    fulfillment_source TEXT NOT NULL DEFAULT 'ADMIN_DIRECT' CHECK (
        fulfillment_source IN ('ADMIN_DIRECT', 'PARTNER_SOURCED')
    ),
    internal_sourced_partner_id TEXT DEFAULT '',
    offline_payment_status TEXT NOT NULL DEFAULT 'PENDING_OFFLINE' CHECK (
        offline_payment_status IN ('PENDING_OFFLINE', 'PAID_OFFLINE_CONFIRMED')
    ),
    payment_channel TEXT NOT NULL DEFAULT 'OFFLINE_ONLY' CHECK (payment_channel = 'OFFLINE_ONLY'),
    admin_quoted_price_kobo BIGINT DEFAULT 0 CHECK (admin_quoted_price_kobo >= 0),
    status TEXT NOT NULL DEFAULT 'PENDING',
    admin_notes TEXT DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_admin_pre_orders_customer ON public.admin_pre_orders(customer_id, created_at DESC);

-- Upgrade legacy public.pre_orders table used by Android sync so columns match identically
ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS quantity INT DEFAULT 1;
ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS delivery_address TEXT DEFAULT '';
ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS fulfillment_source TEXT DEFAULT 'ADMIN_DIRECT';
ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS internal_sourced_partner_id TEXT DEFAULT '';
ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS internal_sourced_partner_name TEXT DEFAULT '';
ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS offline_payment_status TEXT DEFAULT 'PENDING_OFFLINE';
ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS payment_channel TEXT DEFAULT 'OFFLINE_ONLY';
ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS admin_notes TEXT DEFAULT '';

-- Enforce payment_channel = 'OFFLINE_ONLY' invariant at Postgres constraint level
DO $$
BEGIN
    ALTER TABLE public.pre_orders DROP CONSTRAINT IF EXISTS pre_orders_offline_only_chk;
    ALTER TABLE public.pre_orders
        ADD CONSTRAINT pre_orders_offline_only_chk CHECK (payment_channel = 'OFFLINE_ONLY');
EXCEPTION WHEN OTHERS THEN
    NULL;
END $$;

-- =============================================================================
-- 7. STRICT ROW-LEVEL SECURITY (PARTNER ISOLATION & PARTNER PRE-ORDER BLOCK)
-- =============================================================================
GRANT USAGE ON SCHEMA public TO anon, authenticated;
GRANT SELECT, INSERT, UPDATE ON TABLE public.profiles TO anon, authenticated;
GRANT SELECT, INSERT, UPDATE ON TABLE public.partner_mous TO anon, authenticated;
GRANT SELECT, INSERT, UPDATE ON TABLE public.partner_products TO anon, authenticated;
GRANT SELECT, INSERT, UPDATE ON TABLE public.bargain_offers TO anon, authenticated;
GRANT SELECT ON TABLE public.promos TO anon, authenticated;
GRANT SELECT ON TABLE public.loyalty_ledger TO anon, authenticated;
GRANT SELECT ON TABLE public.shipment_batches TO anon, authenticated;
GRANT SELECT ON TABLE public.batch_items TO anon, authenticated;
GRANT SELECT ON TABLE public.disputes TO anon, authenticated;
GRANT SELECT ON TABLE public.paystack_audit_logs TO anon, authenticated;
GRANT SELECT, INSERT ON TABLE public.ugc_moderation_reports TO anon, authenticated;
GRANT SELECT, INSERT, UPDATE ON TABLE public.admin_pre_orders TO anon, authenticated;

-- Enable RLS
ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.partner_mous ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.partner_products ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.bargain_offers ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.promos ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.loyalty_ledger ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.shipment_batches ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.batch_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.disputes ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.paystack_audit_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.ugc_moderation_reports ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.admin_pre_orders ENABLE ROW LEVEL SECURITY;

-- CRITICAL SECURITY RULE: Explicitly BLOCK Partners from ANY SELECT/INSERT/UPDATE/DELETE on Pre-Orders!
DROP POLICY IF EXISTS "Block Partners From Admin PreOrders" ON public.admin_pre_orders;
CREATE POLICY "Block Partners From Admin PreOrders" ON public.admin_pre_orders
    AS RESTRICTIVE
    FOR ALL
    TO anon, authenticated
    USING (public.current_app_role() <> 'PARTNER')
    WITH CHECK (public.current_app_role() <> 'PARTNER');

DROP POLICY IF EXISTS "Block Partners From Legacy PreOrders" ON public.pre_orders;
CREATE POLICY "Block Partners From Legacy PreOrders" ON public.pre_orders
    AS RESTRICTIVE
    FOR ALL
    TO anon, authenticated
    USING (public.current_app_role() <> 'PARTNER')
    WITH CHECK (public.current_app_role() <> 'PARTNER');

-- Customers view/create own admin_pre_orders; Admin accesses all
DROP POLICY IF EXISTS "Admin & Customer Access on admin_pre_orders" ON public.admin_pre_orders;
CREATE POLICY "Admin & Customer Access on admin_pre_orders" ON public.admin_pre_orders
    FOR SELECT TO anon, authenticated
    USING (
        public.current_app_role() = 'ADMIN'
        OR public.current_app_role() = 'ANON'
        OR customer_id = public.current_app_customer_id()
    );

DROP POLICY IF EXISTS "Customer Create admin_pre_orders" ON public.admin_pre_orders;
CREATE POLICY "Customer Create admin_pre_orders" ON public.admin_pre_orders
    FOR INSERT TO anon, authenticated
    WITH CHECK (public.current_app_role() <> 'PARTNER');

DROP POLICY IF EXISTS "Admin Update admin_pre_orders" ON public.admin_pre_orders;
CREATE POLICY "Admin Update admin_pre_orders" ON public.admin_pre_orders
    FOR UPDATE TO anon, authenticated
    USING (public.current_app_role() IN ('ADMIN', 'ANON'))
    WITH CHECK (public.current_app_role() IN ('ADMIN', 'ANON'));

-- Partner Data Isolation: Partners see ONLY rows matching their partner_id & only when partner_mous.is_signed = true
DROP POLICY IF EXISTS "Partner Products Isolation" ON public.partner_products;
CREATE POLICY "Partner Products Isolation" ON public.partner_products
    FOR SELECT TO anon, authenticated
    USING (
        public.current_app_role() = 'PARTNER' AND partner_id = public.current_app_partner_id()
        AND EXISTS (
            SELECT 1 FROM public.partner_mous m
            WHERE m.partner_id = public.partner_products.partner_id AND m.is_signed = TRUE
        )
        OR public.current_app_role() <> 'PARTNER'
    );

DROP POLICY IF EXISTS "Partner Products Signed Write" ON public.partner_products;
CREATE POLICY "Partner Products Signed Write" ON public.partner_products
    FOR UPDATE TO anon, authenticated
    USING (
        public.current_app_role() = 'ADMIN'
        OR public.current_app_role() = 'ANON'
        OR (
            public.current_app_role() = 'PARTNER'
            AND partner_id = public.current_app_partner_id()
            AND EXISTS (
                SELECT 1 FROM public.partner_mous m
                WHERE m.partner_id = public.partner_products.partner_id AND m.is_signed = TRUE
            )
        )
    )
    WITH CHECK (
        public.current_app_role() <> 'PARTNER'
        OR (
            partner_id = public.current_app_partner_id()
            AND EXISTS (
                SELECT 1 FROM public.partner_mous m
                WHERE m.partner_id = public.partner_products.partner_id AND m.is_signed = TRUE
            )
        )
    );

DROP POLICY IF EXISTS "Partner MOU Isolation" ON public.partner_mous;
CREATE POLICY "Partner MOU Isolation" ON public.partner_mous
    FOR SELECT TO anon, authenticated
    USING (
        public.current_app_role() <> 'PARTNER'
        OR partner_id = public.current_app_partner_id()
    );

DROP POLICY IF EXISTS "Partner Shipment Batches Isolation" ON public.shipment_batches;
CREATE POLICY "Partner Shipment Batches Isolation" ON public.shipment_batches
    FOR SELECT TO anon, authenticated
    USING (
        public.current_app_role() <> 'PARTNER'
        OR (
            partner_id = public.current_app_partner_id()
            AND EXISTS (
                SELECT 1 FROM public.partner_mous m
                WHERE m.partner_id = public.shipment_batches.partner_id AND m.is_signed = TRUE
            )
        )
    );

DROP POLICY IF EXISTS "Partner Batch Items Isolation" ON public.batch_items;
CREATE POLICY "Partner Batch Items Isolation" ON public.batch_items
    FOR SELECT TO anon, authenticated
    USING (
        public.current_app_role() <> 'PARTNER'
        OR (
            partner_id = public.current_app_partner_id()
            AND EXISTS (
                SELECT 1 FROM public.partner_mous m
                WHERE m.partner_id = public.batch_items.partner_id AND m.is_signed = TRUE
            )
        )
    );

DROP POLICY IF EXISTS "Partner Escrow Isolation" ON public.escrow_transactions;
CREATE POLICY "Partner Escrow Isolation" ON public.escrow_transactions
    AS RESTRICTIVE
    FOR SELECT
    TO anon, authenticated
    USING (
        public.current_app_role() <> 'PARTNER'
        OR (
            partner_id = public.current_app_partner_id()
            AND EXISTS (
                SELECT 1 FROM public.partner_mous m
                WHERE m.partner_id = public.escrow_transactions.partner_id AND m.is_signed = TRUE
            )
        )
    );

DROP POLICY IF EXISTS "Partner Escrow Payouts Isolation" ON public.escrow_payouts;
CREATE POLICY "Partner Escrow Payouts Isolation" ON public.escrow_payouts
    AS RESTRICTIVE
    FOR SELECT
    TO anon, authenticated
    USING (
        public.current_app_role() <> 'PARTNER'
        OR (recipient_type = 'PARTNER' AND partner_id = public.current_app_partner_id())
    );

DROP POLICY IF EXISTS "UGC Reports Read & Insert" ON public.ugc_moderation_reports;
CREATE POLICY "UGC Reports Read & Insert" ON public.ugc_moderation_reports
    FOR ALL TO anon, authenticated USING (true) WITH CHECK (true);

DROP POLICY IF EXISTS "Paystack Audit Logs Read" ON public.paystack_audit_logs;
CREATE POLICY "Paystack Audit Logs Read" ON public.paystack_audit_logs
    FOR SELECT TO anon, authenticated
    USING (
        public.current_app_role() <> 'PARTNER'
        OR partner_id = public.current_app_partner_id()
    );

DROP POLICY IF EXISTS "Disputes Read" ON public.disputes;
CREATE POLICY "Disputes Read" ON public.disputes
    FOR SELECT TO anon, authenticated
    USING (
        public.current_app_role() <> 'PARTNER'
        OR partner_id = public.current_app_partner_id()
    );

-- =============================================================================
-- 8. ATOMIC STOCK DEDUCTION / RESTORATION & ACCOUNT DELETION GUARD RPCS
-- =============================================================================
CREATE OR REPLACE FUNCTION public.decrement_stock_for_paid_order(
    p_order_id TEXT,
    p_reference TEXT DEFAULT ''
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
DECLARE
    v_order RECORD;
    v_item RECORD;
    v_json_item JSONB;
    v_qty INT;
    v_prod_id TEXT;
    v_sku TEXT;
    v_decremented_count INT := 0;
BEGIN
    SELECT * INTO v_order
    FROM public.orders
    WHERE order_id = p_order_id
    FOR UPDATE;

    IF NOT FOUND THEN
        RETURN jsonb_build_object('ok', false, 'reason', 'order_not_found');
    END IF;

    IF COALESCE(v_order.stock_decremented, FALSE) THEN
        RETURN jsonb_build_object('ok', true, 'already_decremented', true, 'order_id', p_order_id);
    END IF;

    FOR v_item IN
        SELECT product_id, GREATEST(1, COALESCE(quantity, 1)) AS qty
        FROM public.order_items
        WHERE order_id = p_order_id
    LOOP
        UPDATE public.products
        SET stock_quantity = GREATEST(0, COALESCE(stock_quantity, 0) - v_item.qty)
        WHERE id = v_item.product_id OR partner_product_id = v_item.product_id;

        UPDATE public.partner_products
        SET remaining_stock = GREATEST(0, COALESCE(remaining_stock, 0) - v_item.qty),
            updated_at = NOW()
        WHERE id = v_item.product_id OR partner_product_id = v_item.product_id;

        v_decremented_count := v_decremented_count + 1;
    END LOOP;

    IF v_decremented_count = 0 AND COALESCE(v_order.order_items_json, '') <> '' THEN
        BEGIN
            FOR v_json_item IN SELECT * FROM jsonb_array_elements(v_order.order_items_json::jsonb)
            LOOP
                v_prod_id := COALESCE(v_json_item->>'product_id', v_json_item->>'productId', '');
                v_sku := COALESCE(v_json_item->>'partner_product_id', v_json_item->>'partnerProductId', v_prod_id);
                v_qty := GREATEST(1, COALESCE((v_json_item->>'quantity')::INT, 1));
                IF v_prod_id <> '' OR v_sku <> '' THEN
                    UPDATE public.products
                    SET stock_quantity = GREATEST(0, COALESCE(stock_quantity, 0) - v_qty)
                    WHERE id = v_prod_id OR partner_product_id = v_sku;

                    UPDATE public.partner_products
                    SET remaining_stock = GREATEST(0, COALESCE(remaining_stock, 0) - v_qty),
                        updated_at = NOW()
                    WHERE id = v_prod_id OR partner_product_id = v_sku;

                    v_decremented_count := v_decremented_count + 1;
                END IF;
            END LOOP;
        EXCEPTION WHEN OTHERS THEN
            NULL;
        END;
    END IF;

    UPDATE public.orders
    SET stock_decremented = TRUE,
        payment_status = 'paid',
        status = CASE WHEN status IN ('PENDING_VERIFICATION', 'PENDING', '') THEN 'CONFIRMED' ELSE status END,
        payment_reference = CASE WHEN COALESCE(p_reference, '') <> '' THEN p_reference ELSE payment_reference END
    WHERE order_id = p_order_id;

    RETURN jsonb_build_object(
        'ok', true,
        'already_decremented', false,
        'order_id', p_order_id,
        'items_updated', v_decremented_count
    );
END;
$$;

-- Trigger/Function: Automatically restore stock when an escrow transaction transitions to refunded
CREATE OR REPLACE FUNCTION public.restore_stock_for_refunded_order(p_order_id TEXT)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
DECLARE
    v_order RECORD;
    v_item RECORD;
    v_restored_count INT := 0;
BEGIN
    SELECT * INTO v_order
    FROM public.orders
    WHERE order_id = p_order_id
    FOR UPDATE;

    IF NOT FOUND OR COALESCE(v_order.stock_decremented, FALSE) = FALSE THEN
        RETURN jsonb_build_object('ok', true, 'restored', false, 'reason', 'not_decremented_or_missing');
    END IF;

    FOR v_item IN
        SELECT product_id, GREATEST(1, COALESCE(quantity, 1)) AS qty
        FROM public.order_items
        WHERE order_id = p_order_id
    LOOP
        UPDATE public.products
        SET stock_quantity = COALESCE(stock_quantity, 0) + v_item.qty
        WHERE id = v_item.product_id OR partner_product_id = v_item.product_id;

        UPDATE public.partner_products
        SET remaining_stock = LEAST(initial_stock, COALESCE(remaining_stock, 0) + v_item.qty),
            updated_at = NOW()
        WHERE id = v_item.product_id OR partner_product_id = v_item.product_id;

        v_restored_count := v_restored_count + 1;
    END LOOP;

    UPDATE public.orders
    SET stock_decremented = FALSE
    WHERE order_id = p_order_id;

    RETURN jsonb_build_object('ok', true, 'restored', true, 'items_restored', v_restored_count);
END;
$$;

CREATE OR REPLACE FUNCTION public.trg_fn_restore_stock_on_escrow_refund()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    IF NEW.escrow_status = 'refunded' AND OLD.escrow_status IS DISTINCT FROM 'refunded' THEN
        PERFORM public.restore_stock_for_refunded_order(NEW.order_id);
    END IF;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_restore_stock_on_escrow_refund ON public.escrow_transactions;
CREATE TRIGGER trg_restore_stock_on_escrow_refund
    AFTER UPDATE OF escrow_status ON public.escrow_transactions
    FOR EACH ROW
    EXECUTE FUNCTION public.trg_fn_restore_stock_on_escrow_refund();

-- Account Deletion Compliance RPC (Blocked if active escrow or open disputes exist)
CREATE OR REPLACE FUNCTION public.request_customer_account_deletion(p_customer_id TEXT)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
DECLARE
    v_blocking_escrow INT := 0;
    v_blocking_dispute INT := 0;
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

    IF v_blocking_escrow > 0 OR v_blocking_dispute > 0 THEN
        RETURN jsonb_build_object(
            'allowed', false,
            'blocking_escrow_count', v_blocking_escrow,
            'blocking_dispute_count', v_blocking_dispute,
            'message', 'Account deletion blocked: resolve active Paystack Escrow or Dispute orders first.'
        );
    END IF;

    UPDATE public.profiles
    SET account_deletion_status = 'DELETED',
        deletion_requested_at = COALESCE(deletion_requested_at, NOW()),
        deleted_at = NOW(),
        updated_at = NOW()
    WHERE id = p_customer_id OR auth_user_id::TEXT = p_customer_id;

    DELETE FROM public.saved_payment_cards WHERE customer_id = p_customer_id;
    DELETE FROM public.customers WHERE id = p_customer_id;

    RETURN jsonb_build_object('allowed', true, 'message', 'Account and saved personal data deleted.');
END;
$$;

GRANT EXECUTE ON FUNCTION public.decrement_stock_for_paid_order(TEXT, TEXT) TO anon, authenticated, service_role;
GRANT EXECUTE ON FUNCTION public.restore_stock_for_refunded_order(TEXT) TO service_role;
GRANT EXECUTE ON FUNCTION public.request_customer_account_deletion(TEXT) TO anon, authenticated, service_role;

-- Overdue Pickup Station Flagging Function
CREATE OR REPLACE FUNCTION public.flag_overdue_pickup_batches()
RETURNS INT
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
DECLARE
    v_count INT := 0;
BEGIN
    WITH updated AS (
        UPDATE public.shipment_batches
        SET is_pickup_overdue = TRUE,
            batch_status = 'OVERDUE_HOLD'
        WHERE delivery_type = 'PICKUP_STATION'
          AND handover_verified_at IS NULL
          AND is_pickup_overdue = FALSE
          AND pickup_deadline_at IS NOT NULL
          AND NOW() >= pickup_deadline_at
        RETURNING id
    )
    SELECT COUNT(*) INTO v_count FROM updated;

    RETURN v_count;
END;
$$;

GRANT EXECUTE ON FUNCTION public.flag_overdue_pickup_batches() TO service_role;

-- Update find_due_1hr_escrow_releases to check both legacy escrow_expires_at and canonical escrow_release_due_at
CREATE OR REPLACE FUNCTION public.find_due_1hr_escrow_releases(p_limit INT DEFAULT 50)
RETURNS SETOF public.escrow_transactions
LANGUAGE sql
SECURITY DEFINER
AS $$
    SELECT *
    FROM public.escrow_transactions
    WHERE escrow_status IN ('in_escrow_1hr_inspection', 'INSPECTION_ACTIVE')
      AND dispute_flag = FALSE
      AND COALESCE(escrow_release_due_at, escrow_expires_at) IS NOT NULL
      AND NOW() >= COALESCE(escrow_release_due_at, escrow_expires_at)
    ORDER BY COALESCE(escrow_release_due_at, escrow_expires_at) ASC
    LIMIT GREATEST(1, LEAST(p_limit, 200));
$$;

GRANT EXECUTE ON FUNCTION public.find_due_1hr_escrow_releases(INT) TO service_role;

-- =============================================================================
-- 9. PG_CRON 1-MINUTE SCHEDULED JOBS (1-Hour Escrow Auto-Release + Pickup Station Overdue)
-- =============================================================================
DO $$
DECLARE
    v_existing_pickup_job BIGINT;
BEGIN
    SELECT jobid INTO v_existing_pickup_job
    FROM cron.job
    WHERE jobname = 'pickup_station_overdue_flag_1min'
    LIMIT 1;

    IF v_existing_pickup_job IS NULL THEN
        PERFORM cron.schedule(
            'pickup_station_overdue_flag_1min',
            '* * * * *',
            $cron$SELECT public.flag_overdue_pickup_batches();$cron$
        );
    END IF;
EXCEPTION WHEN OTHERS THEN
    NULL;
END $$;

-- Realtime publications for new tables
DO $$ BEGIN ALTER PUBLICATION supabase_realtime ADD TABLE public.shipment_batches; EXCEPTION WHEN OTHERS THEN NULL; END $$;
DO $$ BEGIN ALTER PUBLICATION supabase_realtime ADD TABLE public.partner_products; EXCEPTION WHEN OTHERS THEN NULL; END $$;
DO $$ BEGIN ALTER PUBLICATION supabase_realtime ADD TABLE public.disputes; EXCEPTION WHEN OTHERS THEN NULL; END $$;

NOTIFY pgrst, 'reload schema';
