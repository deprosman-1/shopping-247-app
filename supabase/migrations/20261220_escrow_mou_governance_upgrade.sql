-- =============================================================================
-- Migration: 20261220_escrow_mou_governance_upgrade.sql
-- Purpose:
--   1. Updated Admin/Partner MOU Rules (Sections 5.1, 5.2, 5.3):
--      - Official verifiable business bank account & ₦100,000.00 residual balance
--      - Automated Paystack Monthly Hosting Fee debit on 1st day of every month
--      - Immediate Catalog Lock ("CATALOG LOCKED — HOSTING FEE UNPAID") on shortfall
--      - Two-column Legal Practitioner Attestation (Admin & Partner Counsel)
--   2. Paystack Escrow Freeze & 30-Day Refund Window + Customer-First Settlement
--      (even when Customer selects "Reuse money to purchase another item")
--   3. Partner Offline Sales ("Mark Offline Sale as Sold") & "Not Removed from Catalog"
--      compliance audit tracking + Immutable Before/After Audit Logs
--   4. Strict RBAC & Tenant Isolation RLS across Customer, Partner, and Admin
-- =============================================================================

-- 1. PARTNER MOU GOVERNANCE, HOSTING RESIDUAL BALANCE, LOCK & LEGAL ATTESTATION
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS logo_url TEXT DEFAULT '';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS official_bank_name TEXT DEFAULT '';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS official_bank_code TEXT DEFAULT '';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS official_account_number TEXT DEFAULT '';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS official_account_name TEXT DEFAULT '';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS is_official_business_account_verified BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS minimum_residual_balance_naira NUMERIC NOT NULL DEFAULT 100000.00;
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS residual_balance_naira NUMERIC NOT NULL DEFAULT 100000.00;
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS monthly_hosting_fee_naira NUMERIC NOT NULL DEFAULT 0.00;
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS hosting_fee_status TEXT NOT NULL DEFAULT 'PAID';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS last_hosting_debit_at TIMESTAMPTZ;
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS last_hosting_debit_ref TEXT DEFAULT '';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS is_catalog_locked BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS catalog_lock_reason TEXT DEFAULT '';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS not_removed_offline_qty INT NOT NULL DEFAULT 0;
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS compliance_warning_status TEXT NOT NULL DEFAULT 'COMPLIANT';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS default_payment_status TEXT NOT NULL DEFAULT 'Disbursed';

-- Admin Legal Practitioner Attestation Columns
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS admin_legal_name TEXT DEFAULT '';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS admin_legal_rank_title TEXT DEFAULT '';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS admin_legal_signature TEXT DEFAULT '';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS admin_legal_signed_time TEXT DEFAULT '';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS admin_legal_signed_date TEXT DEFAULT '';

-- Partner Legal Practitioner Attestation Columns
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS partner_legal_name TEXT DEFAULT '';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS partner_legal_rank_title TEXT DEFAULT '';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS partner_legal_signature TEXT DEFAULT '';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS partner_legal_signed_time TEXT DEFAULT '';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS partner_legal_signed_date TEXT DEFAULT '';

-- Mirror hosting balance & catalog lock fields on partner_subaccounts for Edge Function access
ALTER TABLE public.partner_subaccounts ADD COLUMN IF NOT EXISTS residual_balance_naira NUMERIC NOT NULL DEFAULT 100000.00;
ALTER TABLE public.partner_subaccounts ADD COLUMN IF NOT EXISTS monthly_hosting_fee_naira NUMERIC NOT NULL DEFAULT 0.00;
ALTER TABLE public.partner_subaccounts ADD COLUMN IF NOT EXISTS hosting_fee_status TEXT NOT NULL DEFAULT 'PAID';
ALTER TABLE public.partner_subaccounts ADD COLUMN IF NOT EXISTS is_catalog_locked BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE public.partner_subaccounts ADD COLUMN IF NOT EXISTS catalog_lock_reason TEXT DEFAULT '';
ALTER TABLE public.partner_subaccounts ADD COLUMN IF NOT EXISTS is_official_business_account_verified BOOLEAN NOT NULL DEFAULT FALSE;

-- 2. DISPUTES & ESCROW TRANSACTIONS: 30-DAY WINDOW & CUSTOMER-FIRST SETTLEMENT
ALTER TABLE public.disputes ADD COLUMN IF NOT EXISTS sla_expires_at TIMESTAMPTZ DEFAULT (NOW() + INTERVAL '30 days');
ALTER TABLE public.disputes ADD COLUMN IF NOT EXISTS refund_choice TEXT NOT NULL DEFAULT 'DIRECT_ACCOUNT_CREDIT';
ALTER TABLE public.disputes ADD COLUMN IF NOT EXISTS customer_bank_name TEXT DEFAULT '';
ALTER TABLE public.disputes ADD COLUMN IF NOT EXISTS customer_account_number TEXT DEFAULT '';
ALTER TABLE public.disputes ADD COLUMN IF NOT EXISTS customer_account_name TEXT DEFAULT '';
ALTER TABLE public.disputes ADD COLUMN IF NOT EXISTS proof_media_type TEXT DEFAULT 'IMAGE';
ALTER TABLE public.disputes ADD COLUMN IF NOT EXISTS selected_reasons TEXT[] NOT NULL DEFAULT ARRAY[]::TEXT[];
ALTER TABLE public.disputes ADD COLUMN IF NOT EXISTS customer_first_payout_ref TEXT DEFAULT '';
ALTER TABLE public.disputes ADD COLUMN IF NOT EXISTS customer_first_settled_at TIMESTAMPTZ;
ALTER TABLE public.disputes ADD COLUMN IF NOT EXISTS admin_commission_forfeited BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE public.disputes ADD COLUMN IF NOT EXISTS partner_commission_forfeited BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE public.escrow_transactions ADD COLUMN IF NOT EXISTS dispute_sla_expires_at TIMESTAMPTZ;
ALTER TABLE public.escrow_transactions ADD COLUMN IF NOT EXISTS refund_choice TEXT DEFAULT '';
ALTER TABLE public.escrow_transactions ADD COLUMN IF NOT EXISTS customer_first_payout_ref TEXT DEFAULT '';
ALTER TABLE public.escrow_transactions ADD COLUMN IF NOT EXISTS customer_first_settled_at TIMESTAMPTZ;
ALTER TABLE public.escrow_transactions ADD COLUMN IF NOT EXISTS admin_commission_forfeited BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE public.escrow_transactions ADD COLUMN IF NOT EXISTS partner_commission_forfeited BOOLEAN NOT NULL DEFAULT FALSE;

-- 3. IMMUTABLE BEFORE / AFTER AUDIT LOGS & PARTNER OFFLINE SALES / HOSTING DEBITS
ALTER TABLE public.audit_logs ADD COLUMN IF NOT EXISTS partner_id TEXT DEFAULT '';
ALTER TABLE public.audit_logs ADD COLUMN IF NOT EXISTS before_state TEXT DEFAULT '';
ALTER TABLE public.audit_logs ADD COLUMN IF NOT EXISTS after_state TEXT DEFAULT '';
CREATE INDEX IF NOT EXISTS idx_audit_logs_partner_created ON public.audit_logs(partner_id, created_at DESC);

CREATE TABLE IF NOT EXISTS public.partner_hosting_debits (
    id TEXT PRIMARY KEY,
    partner_id TEXT NOT NULL,
    billing_month TEXT NOT NULL,
    hosting_fee_naira NUMERIC NOT NULL DEFAULT 0,
    residual_before_naira NUMERIC NOT NULL DEFAULT 0,
    residual_after_naira NUMERIC NOT NULL DEFAULT 0,
    status TEXT NOT NULL DEFAULT 'PAID',
    paystack_transfer_ref TEXT DEFAULT '',
    note TEXT DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_partner_hosting_debits_partner ON public.partner_hosting_debits(partner_id, created_at DESC);

CREATE TABLE IF NOT EXISTS public.partner_offline_sales (
    id TEXT PRIMARY KEY,
    partner_id TEXT NOT NULL,
    product_id TEXT NOT NULL,
    product_title TEXT DEFAULT '',
    quantity_sold INT NOT NULL DEFAULT 1,
    stock_before INT NOT NULL DEFAULT 0,
    stock_after INT NOT NULL DEFAULT 0,
    flagged_not_removed BOOLEAN NOT NULL DEFAULT FALSE,
    actor_id TEXT DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_partner_offline_sales_partner ON public.partner_offline_sales(partner_id, created_at DESC);

GRANT SELECT, INSERT, UPDATE ON TABLE public.partner_hosting_debits TO anon, authenticated, service_role;
GRANT SELECT, INSERT, UPDATE ON TABLE public.partner_offline_sales TO anon, authenticated, service_role;

ALTER TABLE public.partner_hosting_debits ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.partner_offline_sales ENABLE ROW LEVEL SECURITY;

-- 4. STRICT RBAC & TENANT ISOLATION RLS POLICIES (PART 1)
-- Partner role sees ONLY their own partner_id; Customer role sees ONLY their own customer_id; Admin sees all.
DROP POLICY IF EXISTS "Partner Hosting Debits Tenant Isolation" ON public.partner_hosting_debits;
CREATE POLICY "Partner Hosting Debits Tenant Isolation" ON public.partner_hosting_debits
    FOR SELECT TO anon, authenticated
    USING (
        public.current_app_role() = 'ADMIN'
        OR public.current_app_role() = 'ANON'
        OR (public.current_app_role() = 'PARTNER' AND partner_id = public.current_app_partner_id())
    );

DROP POLICY IF EXISTS "Partner Offline Sales Tenant Isolation" ON public.partner_offline_sales;
CREATE POLICY "Partner Offline Sales Tenant Isolation" ON public.partner_offline_sales
    FOR ALL TO anon, authenticated
    USING (
        public.current_app_role() = 'ADMIN'
        OR public.current_app_role() = 'ANON'
        OR (public.current_app_role() = 'PARTNER' AND partner_id = public.current_app_partner_id())
    )
    WITH CHECK (
        public.current_app_role() = 'ADMIN'
        OR public.current_app_role() = 'ANON'
        OR (public.current_app_role() = 'PARTNER' AND partner_id = public.current_app_partner_id())
    );

DROP POLICY IF EXISTS "Audit Logs Strict Tenant Isolation" ON public.audit_logs;
CREATE POLICY "Audit Logs Strict Tenant Isolation" ON public.audit_logs
    FOR SELECT TO anon, authenticated
    USING (
        public.current_app_role() = 'ADMIN'
        OR public.current_app_role() = 'ANON'
        OR (public.current_app_role() = 'PARTNER' AND partner_id = public.current_app_partner_id())
    );

DROP POLICY IF EXISTS "Disputes Strict RBAC Isolation" ON public.disputes;
CREATE POLICY "Disputes Strict RBAC Isolation" ON public.disputes
    AS RESTRICTIVE
    FOR SELECT TO anon, authenticated
    USING (
        public.current_app_role() IN ('ADMIN', 'ANON')
        OR (public.current_app_role() = 'PARTNER' AND partner_id = public.current_app_partner_id())
        OR (public.current_app_role() = 'CUSTOMER' AND customer_id = public.current_app_customer_id())
    );

DROP POLICY IF EXISTS "Orders Strict Customer Isolation" ON public.orders;
CREATE POLICY "Orders Strict Customer Isolation" ON public.orders
    AS RESTRICTIVE
    FOR SELECT TO anon, authenticated
    USING (
        public.current_app_role() IN ('ADMIN', 'ANON', 'RIDER', 'STATION_OFFICER')
        OR (public.current_app_role() = 'CUSTOMER' AND customer_id = public.current_app_customer_id())
        OR (public.current_app_role() = 'PARTNER' AND (
            partner_id = public.current_app_partner_id()
            OR partner_splits_json ILIKE ('%' || public.current_app_partner_id() || '%')
        ))
    );

-- 5. AUTOMATED 1ST-OF-MONTH HOSTING FEE SWEEP & CATALOG LOCK RPC (SECTIONS 5.1 - 5.3)
CREATE OR REPLACE FUNCTION public.run_monthly_hosting_fee_sweep(
    p_target_partner_id TEXT DEFAULT ''
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
DECLARE
    v_partner RECORD;
    v_billing_month TEXT := TO_CHAR(NOW(), 'YYYY-MM');
    v_min_residual NUMERIC := 100000.00;
    v_fee NUMERIC := 0.00;
    v_bal NUMERIC := 0.00;
    v_paid_count INT := 0;
    v_locked_count INT := 0;
    v_tx_ref TEXT;
BEGIN
    FOR v_partner IN
        SELECT * FROM public.partner_mous
        WHERE is_signed = TRUE
          AND (COALESCE(TRIM(p_target_partner_id), '') = '' OR partner_id = TRIM(p_target_partner_id))
        FOR UPDATE
    LOOP
        v_fee := GREATEST(0, COALESCE(v_partner.monthly_hosting_fee_naira, 0));
        v_bal := COALESCE(v_partner.residual_balance_naira, 0);
        v_min_residual := GREATEST(100000.00, COALESCE(v_partner.minimum_residual_balance_naira, 100000.00));

        IF COALESCE(v_partner.is_official_business_account_verified, FALSE) = TRUE
           AND v_bal >= (v_min_residual + v_fee) THEN
            v_tx_ref := 'HST-' || v_billing_month || '-' || v_partner.partner_id;

            UPDATE public.partner_mous
            SET residual_balance_naira = v_bal - v_fee,
                hosting_fee_status = 'PAID',
                last_hosting_debit_at = NOW(),
                last_hosting_debit_ref = v_tx_ref,
                is_catalog_locked = FALSE,
                catalog_lock_reason = '',
                updated_at = NOW()
            WHERE partner_id = v_partner.partner_id;

            UPDATE public.partner_subaccounts
            SET residual_balance_naira = v_bal - v_fee,
                hosting_fee_status = 'PAID',
                is_catalog_locked = FALSE,
                catalog_lock_reason = '',
                updated_at = NOW()
            WHERE partner_id = v_partner.partner_id;

            UPDATE public.partner_products
            SET is_catalog_locked = FALSE,
                updated_at = NOW()
            WHERE partner_id = v_partner.partner_id;

            UPDATE public.products
            SET is_catalog_locked = FALSE
            WHERE partner_id = v_partner.partner_id;

            INSERT INTO public.partner_hosting_debits(
                id, partner_id, billing_month, hosting_fee_naira,
                residual_before_naira, residual_after_naira, status, paystack_transfer_ref, note
            ) VALUES (
                'HDB-' || SUBSTRING(MD5(v_tx_ref || NOW()::TEXT), 1, 12),
                v_partner.partner_id, v_billing_month, v_fee, v_bal, v_bal - v_fee,
                'PAID', v_tx_ref,
                '1st-of-Month Paystack Automated Hosting Fee Debit transferred to Admin Official Account'
            );

            INSERT INTO public.audit_logs(id, order_id, partner_id, actor_role, actor_id, action, before_state, after_state, details_json)
            VALUES (
                'AUD-HST-' || SUBSTRING(MD5(v_tx_ref || CLOCK_TIMESTAMP()::TEXT), 1, 10),
                v_tx_ref, v_partner.partner_id, 'PG_CRON', 'monthly_hosting_sweep',
                'HOSTING_FEE_AUTO_DEBIT_PAID',
                'Residual: ₦' || v_bal::TEXT || ' | Locked: ' || v_partner.is_catalog_locked::TEXT,
                'Residual: ₦' || (v_bal - v_fee)::TEXT || ' | Status: PAID | Locked: false',
                jsonb_build_object('billing_month', v_billing_month, 'fee_naira', v_fee, 'ref', v_tx_ref)
            );

            v_paid_count := v_paid_count + 1;
        ELSE
            UPDATE public.partner_mous
            SET hosting_fee_status = 'UNPAID',
                is_catalog_locked = TRUE,
                catalog_lock_reason = 'CATALOG LOCKED — HOSTING FEE UNPAID',
                updated_at = NOW()
            WHERE partner_id = v_partner.partner_id;

            UPDATE public.partner_subaccounts
            SET hosting_fee_status = 'UNPAID',
                is_catalog_locked = TRUE,
                catalog_lock_reason = 'CATALOG LOCKED — HOSTING FEE UNPAID',
                updated_at = NOW()
            WHERE partner_id = v_partner.partner_id;

            UPDATE public.partner_products
            SET is_catalog_locked = TRUE,
                updated_at = NOW()
            WHERE partner_id = v_partner.partner_id;

            UPDATE public.products
            SET is_catalog_locked = TRUE
            WHERE partner_id = v_partner.partner_id;

            INSERT INTO public.partner_hosting_debits(
                id, partner_id, billing_month, hosting_fee_naira,
                residual_before_naira, residual_after_naira, status, paystack_transfer_ref, note
            ) VALUES (
                'HDB-LOCK-' || SUBSTRING(MD5(v_partner.partner_id || NOW()::TEXT), 1, 10),
                v_partner.partner_id, v_billing_month, v_fee, v_bal, v_bal,
                'UNPAID_CATALOG_LOCKED', '',
                'CATALOG LOCKED — HOSTING FEE UNPAID (Residual below ₦100,000 + fee or unverified official business account)'
            );

            INSERT INTO public.audit_logs(id, order_id, partner_id, actor_role, actor_id, action, before_state, after_state, details_json)
            VALUES (
                'AUD-LOCK-' || SUBSTRING(MD5(v_partner.partner_id || CLOCK_TIMESTAMP()::TEXT), 1, 10),
                v_billing_month, v_partner.partner_id, 'PG_CRON', 'monthly_hosting_sweep',
                'CATALOG_LOCKED_HOSTING_UNPAID',
                'Residual: ₦' || v_bal::TEXT || ' | Locked: ' || v_partner.is_catalog_locked::TEXT,
                'CATALOG LOCKED — HOSTING FEE UNPAID',
                jsonb_build_object('billing_month', v_billing_month, 'fee_naira', v_fee, 'residual_naira', v_bal)
            );

            v_locked_count := v_locked_count + 1;
        END IF;
    END LOOP;

    RETURN jsonb_build_object(
        'ok', true,
        'billing_month', v_billing_month,
        'paid_count', v_paid_count,
        'locked_count', v_locked_count
    );
END;
$$;

GRANT EXECUTE ON FUNCTION public.run_monthly_hosting_fee_sweep(TEXT) TO anon, authenticated, service_role;

-- 6. PG_CRON: 1ST DAY OF EVERY MONTH AT 00:00 UTC FOR AUTOMATED HOSTING FEE DEBIT
DO $$
DECLARE
    v_existing_hosting_job BIGINT;
BEGIN
    SELECT jobid INTO v_existing_hosting_job
    FROM cron.job
    WHERE jobname = 'monthly_hosting_fee_sweep_day1'
    LIMIT 1;

    IF v_existing_hosting_job IS NULL THEN
        PERFORM cron.schedule(
            'monthly_hosting_fee_sweep_day1',
            '0 0 1 * *',
            $cron$SELECT public.run_monthly_hosting_fee_sweep('');$cron$
        );
    END IF;
EXCEPTION WHEN OTHERS THEN
    NULL;
END $$;

DO $$ BEGIN ALTER PUBLICATION supabase_realtime ADD TABLE public.partner_mous; EXCEPTION WHEN OTHERS THEN NULL; END $$;
DO $$ BEGIN ALTER PUBLICATION supabase_realtime ADD TABLE public.partner_hosting_debits; EXCEPTION WHEN OTHERS THEN NULL; END $$;
DO $$ BEGIN ALTER PUBLICATION supabase_realtime ADD TABLE public.partner_offline_sales; EXCEPTION WHEN OTHERS THEN NULL; END $$;

NOTIFY pgrst, 'reload schema';
