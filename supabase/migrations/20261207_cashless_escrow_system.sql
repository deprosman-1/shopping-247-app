-- =============================================================================
-- 100% CASHLESS NIGERIAN E-COMMERCE PAYMENT, 2FA OTP & 1-HOUR ESCROW SYSTEM
-- Migration: 20261207_cashless_escrow_system.sql
-- Stack: Supabase PostgreSQL, Realtime, pg_cron, pg_net, Paystack Webhooks & Transfers
-- =============================================================================

-- 0. EXTENSIONS FOR SCHEDULED 1-MINUTE ESCROW RELEASE & ASYNC HTTP
DO $$
BEGIN
    CREATE EXTENSION IF NOT EXISTS pgcrypto;
EXCEPTION WHEN OTHERS THEN
    NULL;
END $$;

DO $$
BEGIN
    CREATE EXTENSION IF NOT EXISTS pg_cron;
EXCEPTION WHEN OTHERS THEN
    NULL;
END $$;

DO $$
BEGIN
    CREATE EXTENSION IF NOT EXISTS pg_net;
EXCEPTION WHEN OTHERS THEN
    NULL;
END $$;

-- 1. EXTEND ORDERS TABLE WITH CASHLESS VIRTUAL ACCOUNT, 2FA OTP & 1-HR ESCROW COLUMNS
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS cashless_state TEXT DEFAULT 'unpaid';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS cashless_payment_mode TEXT DEFAULT 'ONLINE_ONE_TIME_ACCOUNT';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS virtual_account_number TEXT DEFAULT '';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS virtual_account_bank TEXT DEFAULT '';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS virtual_account_name TEXT DEFAULT '';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS virtual_account_expires_at BIGINT DEFAULT 0;
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS doorstep_qr_payload TEXT DEFAULT '';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS delivery_otp_hash TEXT DEFAULT '';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS delivered_at TIMESTAMPTZ;
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS otp_verified_at TIMESTAMPTZ;
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS escrow_expires_at TIMESTAMPTZ;
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS dispute_flag BOOLEAN DEFAULT FALSE;

CREATE INDEX IF NOT EXISTS idx_orders_cashless_state ON public.orders(cashless_state);
CREATE INDEX IF NOT EXISTS idx_orders_escrow_expires_at ON public.orders(escrow_expires_at);

-- 2. PARTNER SUBACCOUNTS & SPLIT RULES TABLE
CREATE TABLE IF NOT EXISTS public.partner_subaccounts (
    partner_id TEXT PRIMARY KEY,
    business_name TEXT NOT NULL,
    subaccount_code TEXT DEFAULT '',
    recipient_code TEXT DEFAULT '',
    bank_name TEXT DEFAULT '',
    bank_code TEXT DEFAULT '',
    account_number TEXT DEFAULT '',
    split_type TEXT NOT NULL DEFAULT 'percentage' CHECK (split_type IN ('percentage', 'flat')),
    split_value NUMERIC NOT NULL DEFAULT 85.0,
    admin_fee_percent NUMERIC NOT NULL DEFAULT 15.0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_partner_subaccounts_active ON public.partner_subaccounts(is_active);
CREATE INDEX IF NOT EXISTS idx_partner_subaccounts_subaccount ON public.partner_subaccounts(subaccount_code);

-- 3. REAL-TIME CASHLESS ESCROW TRANSACTIONS TABLE (SINGLE SOURCE OF TRUTH)
CREATE TABLE IF NOT EXISTS public.escrow_transactions (
    id TEXT PRIMARY KEY,
    order_id TEXT NOT NULL UNIQUE,
    customer_id TEXT NOT NULL DEFAULT 'guest',
    customer_phone TEXT DEFAULT '',
    partner_id TEXT DEFAULT '',
    partner_name TEXT DEFAULT '',
    subaccount_code TEXT DEFAULT '',
    paystack_reference TEXT UNIQUE,
    payment_mode TEXT NOT NULL DEFAULT 'ONLINE_ONE_TIME_ACCOUNT',
    virtual_account_number TEXT DEFAULT '',
    virtual_account_bank TEXT DEFAULT '',
    virtual_account_name TEXT DEFAULT '',
    virtual_account_expires_at TIMESTAMPTZ,
    doorstep_qr_payload TEXT DEFAULT '',
    amount_kobo BIGINT NOT NULL DEFAULT 0 CHECK (amount_kobo >= 0),
    admin_split_kobo BIGINT NOT NULL DEFAULT 0 CHECK (admin_split_kobo >= 0),
    partner_split_kobo BIGINT NOT NULL DEFAULT 0 CHECK (partner_split_kobo >= 0),
    currency TEXT NOT NULL DEFAULT 'NGN' CHECK (currency = 'NGN'),
    escrow_status TEXT NOT NULL DEFAULT 'unpaid' CHECK (
        escrow_status IN (
            'unpaid',
            'in_escrow_awaiting_delivery',
            'in_escrow_1hr_inspection',
            'released',
            'disputed_hold',
            'refunded'
        )
    ),
    delivery_otp_hash TEXT DEFAULT '',
    delivered_at TIMESTAMPTZ,
    otp_verified_at TIMESTAMPTZ,
    otp_gps_coords TEXT DEFAULT '',
    rider_id TEXT DEFAULT '',
    escrow_expires_at TIMESTAMPTZ,
    released_at TIMESTAMPTZ,
    refunded_at TIMESTAMPTZ,
    dispute_flag BOOLEAN NOT NULL DEFAULT FALSE,
    dispute_category TEXT DEFAULT '',
    dispute_photo_url TEXT DEFAULT '',
    note TEXT DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_escrow_tx_status_expires
    ON public.escrow_transactions(escrow_status, escrow_expires_at)
    WHERE dispute_flag = FALSE;
CREATE INDEX IF NOT EXISTS idx_escrow_tx_customer ON public.escrow_transactions(customer_id);
CREATE INDEX IF NOT EXISTS idx_escrow_tx_partner ON public.escrow_transactions(partner_id);

-- Enforce strict idempotency on verified Paystack webhook ledger references
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_indexes
        WHERE schemaname = 'public'
          AND tablename = 'paystack_transactions'
          AND indexname = 'uq_paystack_transactions_reference'
    ) THEN
        CREATE UNIQUE INDEX uq_paystack_transactions_reference
            ON public.paystack_transactions(reference);
    END IF;
END $$;

-- 4. ESCROW SPLIT PAYOUTS LEDGER (ADMIN & PARTNER TRANSFERS, IDEMPOTENT PER PAYOUT KEY)
CREATE TABLE IF NOT EXISTS public.escrow_payouts (
    id TEXT PRIMARY KEY,
    payout_key TEXT NOT NULL UNIQUE,
    order_id TEXT NOT NULL REFERENCES public.escrow_transactions(order_id) ON DELETE RESTRICT,
    recipient_type TEXT NOT NULL CHECK (recipient_type IN ('ADMIN', 'PARTNER')),
    partner_id TEXT DEFAULT '',
    recipient_code TEXT DEFAULT '',
    subaccount_code TEXT DEFAULT '',
    amount_kobo BIGINT NOT NULL CHECK (amount_kobo >= 0),
    paystack_transfer_ref TEXT DEFAULT '',
    status TEXT NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'success', 'failed', 'queued')),
    trigger_source TEXT NOT NULL DEFAULT 'cron' CHECK (trigger_source IN ('cron', 'buyer_early_release', 'admin_force_release')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_escrow_payouts_order_id ON public.escrow_payouts(order_id);
CREATE INDEX IF NOT EXISTS idx_escrow_payouts_created_at ON public.escrow_payouts(created_at DESC);

-- 5. IMMUTABLE AUDIT LOGS (PAYMENTS, OTP VERIFICATIONS, SPLITS, PIN OVERRIDES, REFUNDS)
CREATE TABLE IF NOT EXISTS public.audit_logs (
    id TEXT PRIMARY KEY,
    order_id TEXT DEFAULT '',
    actor_role TEXT NOT NULL DEFAULT 'SYSTEM',
    actor_id TEXT NOT NULL DEFAULT 'system',
    action TEXT NOT NULL,
    details_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_audit_logs_order ON public.audit_logs(order_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_logs_created ON public.audit_logs(created_at DESC);

-- 6. DATABASE STATE-MACHINE & DISPUTE HOLD GUARD TRIGGERS
CREATE OR REPLACE FUNCTION public.enforce_cashless_escrow_transition()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    NEW.updated_at := NOW();

    IF TG_OP = 'INSERT' THEN
        RETURN NEW;
    END IF;

    -- Disputed orders cannot be released into settlement payouts while dispute_flag is TRUE
    IF NEW.escrow_status = 'released' THEN
        IF COALESCE(NEW.dispute_flag, FALSE) = TRUE OR OLD.escrow_status = 'disputed_hold' THEN
            RAISE EXCEPTION 'Blocked release: Order % has an active dispute freeze (disputed_hold).', NEW.order_id;
        END IF;
        IF OLD.escrow_status NOT IN ('in_escrow_1hr_inspection', 'released') THEN
            RAISE EXCEPTION 'Invalid state transition for %: cannot jump from % to released before OTP delivery & 1-hr inspection.', NEW.order_id, OLD.escrow_status;
        END IF;
    END IF;

    -- Terminal states cannot silently revert backwards to unpaid/awaiting delivery
    IF OLD.escrow_status = 'released' AND NEW.escrow_status <> 'released' THEN
        RAISE EXCEPTION 'Order % escrow is already released and settled.', NEW.order_id;
    END IF;
    IF OLD.escrow_status = 'refunded' AND NEW.escrow_status <> 'refunded' THEN
        RAISE EXCEPTION 'Order % escrow is already refunded.', NEW.order_id;
    END IF;

    -- Valid transition graph
    IF NEW.escrow_status IS DISTINCT FROM OLD.escrow_status THEN
        IF OLD.escrow_status = 'unpaid' AND NEW.escrow_status NOT IN ('in_escrow_awaiting_delivery', 'disputed_hold') THEN
            RAISE EXCEPTION 'Invalid transition % -> % for order %', OLD.escrow_status, NEW.escrow_status, NEW.order_id;
        ELSIF OLD.escrow_status = 'in_escrow_awaiting_delivery' AND NEW.escrow_status NOT IN ('in_escrow_1hr_inspection', 'disputed_hold', 'refunded') THEN
            RAISE EXCEPTION 'Invalid transition % -> % for order %', OLD.escrow_status, NEW.escrow_status, NEW.order_id;
        ELSIF OLD.escrow_status = 'in_escrow_1hr_inspection' AND NEW.escrow_status NOT IN ('released', 'disputed_hold', 'refunded') THEN
            RAISE EXCEPTION 'Invalid transition % -> % for order %', OLD.escrow_status, NEW.escrow_status, NEW.order_id;
        ELSIF OLD.escrow_status = 'disputed_hold' AND NEW.escrow_status NOT IN ('refunded', 'released') THEN
            RAISE EXCEPTION 'Invalid transition % -> % for order %', OLD.escrow_status, NEW.escrow_status, NEW.order_id;
        END IF;
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_enforce_cashless_escrow_transition ON public.escrow_transactions;
CREATE TRIGGER trg_enforce_cashless_escrow_transition
    BEFORE INSERT OR UPDATE ON public.escrow_transactions
    FOR EACH ROW
    EXECUTE FUNCTION public.enforce_cashless_escrow_transition();

CREATE OR REPLACE FUNCTION public.guard_escrow_payout_before_insert()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
    v_tx RECORD;
BEGIN
    SELECT escrow_status, dispute_flag
    INTO v_tx
    FROM public.escrow_transactions
    WHERE order_id = NEW.order_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Blocked payout: escrow transaction not found for order %', NEW.order_id;
    END IF;

    IF COALESCE(v_tx.dispute_flag, FALSE) = TRUE OR v_tx.escrow_status IN ('disputed_hold', 'refunded', 'unpaid', 'in_escrow_awaiting_delivery') THEN
        RAISE EXCEPTION 'Blocked payout for order % in status % (dispute_flag=%)', NEW.order_id, v_tx.escrow_status, v_tx.dispute_flag;
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_guard_escrow_payout_before_insert ON public.escrow_payouts;
CREATE TRIGGER trg_guard_escrow_payout_before_insert
    BEFORE INSERT ON public.escrow_payouts
    FOR EACH ROW
    EXECUTE FUNCTION public.guard_escrow_payout_before_insert();

-- 7. HELPER RPC FOR 1-MINUTE ESCROW EXPIRY DISCOVERY
CREATE OR REPLACE FUNCTION public.find_due_1hr_escrow_releases(p_limit INT DEFAULT 50)
RETURNS SETOF public.escrow_transactions
LANGUAGE sql
SECURITY DEFINER
AS $$
    SELECT *
    FROM public.escrow_transactions
    WHERE escrow_status = 'in_escrow_1hr_inspection'
      AND dispute_flag = FALSE
      AND escrow_expires_at IS NOT NULL
      AND escrow_expires_at <= NOW()
    ORDER BY escrow_expires_at ASC
    LIMIT GREATEST(1, LEAST(p_limit, 200));
$$;

GRANT EXECUTE ON FUNCTION public.find_due_1hr_escrow_releases(INT) TO service_role;

-- 8. LEAST-PRIVILEGE GRANTS & ROW LEVEL SECURITY (RLS)
-- Financial escrow ledger, payouts, and audit logs remain read-only for clients; mutations ONLY via Edge Functions (service_role).
GRANT USAGE ON SCHEMA public TO anon, authenticated;
GRANT SELECT ON TABLE public.escrow_transactions TO anon, authenticated;
GRANT SELECT, INSERT, UPDATE ON TABLE public.partner_subaccounts TO anon, authenticated;
GRANT SELECT ON TABLE public.escrow_payouts TO anon, authenticated;
GRANT SELECT ON TABLE public.audit_logs TO anon, authenticated;

ALTER TABLE public.escrow_transactions ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "EscrowTransactions Read Only Client" ON public.escrow_transactions;
CREATE POLICY "EscrowTransactions Read Only Client" ON public.escrow_transactions
    FOR SELECT TO anon, authenticated USING (true);

ALTER TABLE public.partner_subaccounts ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "PartnerSubaccounts Read Access" ON public.partner_subaccounts;
DROP POLICY IF EXISTS "PartnerSubaccounts Upsert Access" ON public.partner_subaccounts;
DROP POLICY IF EXISTS "PartnerSubaccounts Update Access" ON public.partner_subaccounts;
CREATE POLICY "PartnerSubaccounts Read Access" ON public.partner_subaccounts
    FOR SELECT TO anon, authenticated USING (true);
CREATE POLICY "PartnerSubaccounts Upsert Access" ON public.partner_subaccounts
    FOR INSERT TO anon, authenticated WITH CHECK (true);
CREATE POLICY "PartnerSubaccounts Update Access" ON public.partner_subaccounts
    FOR UPDATE TO anon, authenticated USING (true) WITH CHECK (true);

ALTER TABLE public.escrow_payouts ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "EscrowPayouts Read Only Client" ON public.escrow_payouts;
CREATE POLICY "EscrowPayouts Read Only Client" ON public.escrow_payouts
    FOR SELECT TO anon, authenticated USING (true);

ALTER TABLE public.audit_logs ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "AuditLogs Read Only Client" ON public.audit_logs;
CREATE POLICY "AuditLogs Read Only Client" ON public.audit_logs
    FOR SELECT TO anon, authenticated USING (true);

-- 9. ENABLE REALTIME STREAMING ON ESCROW TABLES
DO $$ BEGIN ALTER PUBLICATION supabase_realtime ADD TABLE public.escrow_transactions; EXCEPTION WHEN OTHERS THEN NULL; END $$;
DO $$ BEGIN ALTER PUBLICATION supabase_realtime ADD TABLE public.partner_subaccounts; EXCEPTION WHEN OTHERS THEN NULL; END $$;
DO $$ BEGIN ALTER PUBLICATION supabase_realtime ADD TABLE public.escrow_payouts; EXCEPTION WHEN OTHERS THEN NULL; END $$;
DO $$ BEGIN ALTER PUBLICATION supabase_realtime ADD TABLE public.audit_logs; EXCEPTION WHEN OTHERS THEN NULL; END $$;

-- 10. PG_CRON 1-MINUTE ESCROW RELEASE WORKER
-- Preserves an already-configured live cron job; replaces <YOUR_PROJECT_REF> in CI when PROJECT_REF is known.
DO $$
DECLARE
    v_existing_job_id BIGINT;
    v_target_url TEXT := COALESCE(
        NULLIF(current_setting('app.settings.supabase_url', true), ''),
        'https://<YOUR_PROJECT_REF>.supabase.co'
    );
BEGIN
    SELECT jobid INTO v_existing_job_id
    FROM cron.job
    WHERE jobname = 'cashless_escrow_1min_auto_release'
    LIMIT 1;

    -- Preserve an already-configured live cron job (which already carries the live x-cron-secret)
    IF v_existing_job_id IS NOT NULL THEN
        RETURN;
    END IF;

    IF v_target_url NOT LIKE '%<YOUR_PROJECT_REF>%' THEN
        PERFORM cron.schedule(
            'cashless_escrow_1min_auto_release',
            '* * * * *',
            $cron$
            SELECT net.http_post(
                url := COALESCE(
                    NULLIF(current_setting('app.settings.supabase_url', true), ''),
                    'https://<YOUR_PROJECT_REF>.supabase.co'
                ) || '/functions/v1/process-escrow-releases',
                headers := jsonb_build_object(
                    'Content-Type', 'application/json',
                    'x-cron-secret', COALESCE(current_setting('app.settings.cron_secret', true), '')
                ),
                body := '{"action":"cron_auto_release","actor_id":"pg_cron_1min"}'::jsonb
            )
            WHERE EXISTS (
                SELECT 1
                FROM public.escrow_transactions
                WHERE escrow_status = 'in_escrow_1hr_inspection'
                  AND dispute_flag = FALSE
                  AND escrow_expires_at IS NOT NULL
                  AND escrow_expires_at <= NOW()
            );
            $cron$
        );
    END IF;
EXCEPTION WHEN OTHERS THEN
    NULL;
END $$;

NOTIFY pgrst, 'reload schema';
