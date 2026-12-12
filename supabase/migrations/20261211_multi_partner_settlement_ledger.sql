-- =============================================================================
-- SHOPPAPP: MULTI-PARTNER SEPARATE SETTLEMENT LEDGER & EXACT PAYABLE ENFORCEMENT
-- Migration: 20261211_multi_partner_settlement_ledger.sql
-- Purpose:
--   1. Persist partner_splits_json on orders, escrow_transactions & escrow_ledger
--      so mixed-cart orders (multiple distinct partners + Shoppapp Direct) track
--      each partner's independent gross, commission, locked & released payouts.
--   2. Add partner_name and partner_id index on escrow_payouts for fast
--      per-partner dashboard reconciliation.
-- =============================================================================

ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS partner_splits_json TEXT DEFAULT '[]';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS vat_amount NUMERIC DEFAULT 0;

ALTER TABLE public.escrow_transactions ADD COLUMN IF NOT EXISTS partner_splits_json TEXT DEFAULT '[]';

ALTER TABLE public.escrow_ledger ADD COLUMN IF NOT EXISTS partner_splits_json TEXT DEFAULT '[]';

ALTER TABLE public.escrow_payouts ADD COLUMN IF NOT EXISTS partner_name TEXT DEFAULT '';

CREATE INDEX IF NOT EXISTS idx_escrow_payouts_partner_id
    ON public.escrow_payouts(partner_id, created_at DESC)
    WHERE partner_id <> '';

NOTIFY pgrst, 'reload schema';
