-- =============================================================================
-- SHOPPAPP: OPAY / MONIEPOINT ADMIN CONVENTIONAL ACCOUNT + CARD ESCROW UPDATE
-- Migration: 20261210_admin_conventional_opay_moniepoint_escrow.sql
-- Purpose:
--   1. Ensure store_profile holds Admin Conventional Bank (Shoppapp), OPay,
--      Moniepoint, and Pay-on-Arrival eligibility configuration columns.
--   2. Support cashless_payment_mode = 'ONLINE_ADMIN_CONVENTIONAL_OPAY_MONIEPOINT'
--      in orders & escrow_transactions while keeping 'ONLINE_ONE_TIME_ACCOUNT'
--      for Paystack-Titan / Wema / linked banks and 'ONLINE_CARD_USSD' for Cards.
--   3. Track Admin Conventional Bank transfer alerts & PIN confirmations into
--      the exact same 4-Digit Delivery OTP -> 1-Hour Post-Delivery Escrow pipeline.
-- =============================================================================

-- 1. STORE PROFILE COLUMNS (Admin Conventional Bank, OPay, Moniepoint & POD Rules)
ALTER TABLE public.store_profile ADD COLUMN IF NOT EXISTS extra_bank_name TEXT DEFAULT '';
ALTER TABLE public.store_profile ADD COLUMN IF NOT EXISTS extra_bank_account_number TEXT DEFAULT '';
ALTER TABLE public.store_profile ADD COLUMN IF NOT EXISTS extra_bank_account_name TEXT DEFAULT 'Shoppapp';
ALTER TABLE public.store_profile ADD COLUMN IF NOT EXISTS opay_account_number TEXT DEFAULT '';
ALTER TABLE public.store_profile ADD COLUMN IF NOT EXISTS opay_account_name TEXT DEFAULT 'Shoppapp';
ALTER TABLE public.store_profile ADD COLUMN IF NOT EXISTS moniepoint_account_number TEXT DEFAULT '';
ALTER TABLE public.store_profile ADD COLUMN IF NOT EXISTS moniepoint_account_name TEXT DEFAULT 'Shoppapp';
ALTER TABLE public.store_profile ADD COLUMN IF NOT EXISTS pay_on_arrival_min_naira NUMERIC DEFAULT 2000;
ALTER TABLE public.store_profile ADD COLUMN IF NOT EXISTS pay_on_arrival_max_naira NUMERIC DEFAULT 200000;
ALTER TABLE public.store_profile ADD COLUMN IF NOT EXISTS pay_on_arrival_eligible_zones TEXT DEFAULT 'Lagos,Abuja,Port Harcourt,Ibadan,Kano,Enugu';

-- 2. ORDERS TABLE EXTENSIONS FOR ADMIN CONVENTIONAL TRANSFER TRACKING
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS cashless_state TEXT DEFAULT 'unpaid';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS cashless_payment_mode TEXT DEFAULT 'ONLINE_ONE_TIME_ACCOUNT';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS virtual_account_number TEXT DEFAULT '';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS virtual_account_bank TEXT DEFAULT '';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS virtual_account_name TEXT DEFAULT '';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS conventional_transfer_channel TEXT DEFAULT '';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS conventional_transfer_notified_at TIMESTAMPTZ;

CREATE INDEX IF NOT EXISTS idx_orders_admin_conventional_pending
    ON public.orders(cashless_payment_mode, cashless_state)
    WHERE cashless_payment_mode = 'ONLINE_ADMIN_CONVENTIONAL_OPAY_MONIEPOINT';

-- 3. ESCROW TRANSACTIONS EXTENSIONS FOR ADMIN CONVENTIONAL ALERT CONFIRMATION
ALTER TABLE public.escrow_transactions ADD COLUMN IF NOT EXISTS admin_confirmed_by TEXT DEFAULT '';
ALTER TABLE public.escrow_transactions ADD COLUMN IF NOT EXISTS admin_confirmed_at TIMESTAMPTZ;

-- 4. SERVER-SIDE HELPER TO LOCK ADMIN CONVENTIONAL TRANSFERS INTO 1-HR ESCROW
CREATE OR REPLACE FUNCTION public.lock_admin_conventional_escrow(
    p_order_id TEXT,
    p_amount_kobo BIGINT,
    p_partner_split_kobo BIGINT DEFAULT 0,
    p_channel_label TEXT DEFAULT 'OPay / Moniepoint -> Admin Conventional (Shoppapp)',
    p_delivery_otp_hash TEXT DEFAULT '',
    p_admin_id TEXT DEFAULT 'admin_pin_2468'
)
RETURNS public.escrow_transactions
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
DECLARE
    v_tx public.escrow_transactions;
    v_admin_split BIGINT := GREATEST(0, p_amount_kobo - GREATEST(0, p_partner_split_kobo));
    v_now TIMESTAMPTZ := NOW();
BEGIN
    INSERT INTO public.escrow_transactions (
        id,
        order_id,
        payment_mode,
        amount_kobo,
        admin_split_kobo,
        partner_split_kobo,
        currency,
        escrow_status,
        delivery_otp_hash,
        admin_confirmed_by,
        admin_confirmed_at,
        note
    )
    VALUES (
        'ESCTX-' || p_order_id,
        p_order_id,
        'ONLINE_ADMIN_CONVENTIONAL_OPAY_MONIEPOINT',
        GREATEST(0, p_amount_kobo),
        v_admin_split,
        GREATEST(0, p_partner_split_kobo),
        'NGN',
        'in_escrow_awaiting_delivery',
        COALESCE(p_delivery_otp_hash, ''),
        p_admin_id,
        v_now,
        'Admin confirmed conventional transfer (' || COALESCE(p_channel_label, 'OPay / Moniepoint') || ') into 1-Hr Post-Delivery Escrow'
    )
    ON CONFLICT (order_id) DO UPDATE SET
        payment_mode = 'ONLINE_ADMIN_CONVENTIONAL_OPAY_MONIEPOINT',
        escrow_status = CASE
            WHEN public.escrow_transactions.escrow_status = 'unpaid' THEN 'in_escrow_awaiting_delivery'
            ELSE public.escrow_transactions.escrow_status
        END,
        delivery_otp_hash = COALESCE(NULLIF(p_delivery_otp_hash, ''), public.escrow_transactions.delivery_otp_hash),
        admin_confirmed_by = p_admin_id,
        admin_confirmed_at = COALESCE(public.escrow_transactions.admin_confirmed_at, v_now),
        updated_at = v_now
    RETURNING * INTO v_tx;

    UPDATE public.orders
    SET cashless_state = CASE WHEN cashless_state = 'unpaid' THEN 'in_escrow_awaiting_delivery' ELSE cashless_state END,
        cashless_payment_mode = 'ONLINE_ADMIN_CONVENTIONAL_OPAY_MONIEPOINT',
        conventional_transfer_channel = COALESCE(NULLIF(p_channel_label, ''), conventional_transfer_channel),
        delivery_otp_hash = COALESCE(NULLIF(p_delivery_otp_hash, ''), delivery_otp_hash)
    WHERE order_id = p_order_id;

    INSERT INTO public.audit_logs (id, order_id, actor_role, actor_id, action, details_json)
    VALUES (
        'AUD-CONV-' || EXTRACT(EPOCH FROM v_now)::BIGINT || '-' || SUBSTRING(MD5(p_order_id || v_now::TEXT) FROM 1 FOR 6),
        p_order_id,
        'ADMIN',
        p_admin_id,
        'ADMIN_CONVENTIONAL_ESCROW_LOCKED',
        jsonb_build_object(
            'channel', p_channel_label,
            'amount_kobo', p_amount_kobo,
            'admin_split_kobo', v_admin_split,
            'partner_split_kobo', p_partner_split_kobo
        )
    );

    RETURN v_tx;
END;
$$;

GRANT EXECUTE ON FUNCTION public.lock_admin_conventional_escrow(TEXT, BIGINT, BIGINT, TEXT, TEXT, TEXT) TO service_role;

-- 5. RELOAD POSTGREST SCHEMA CACHE
NOTIFY pgrst, 'reload schema';
