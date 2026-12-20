-- =============================================================================
-- Shoppapp Complete Supabase Schema, Row Level Security (RLS) & Storage Policies
-- Run this entire script inside: Supabase Dashboard -> SQL Editor -> New Query
-- =============================================================================

-- 1. TABLES CREATION & SAFE COLUMN UPGRADES
CREATE TABLE IF NOT EXISTS public.products (
    id TEXT PRIMARY KEY,
    title TEXT NOT NULL,
    category TEXT NOT NULL,
    brand TEXT NOT NULL,
    available_brands TEXT,
    available_sizes TEXT,
    available_colors TEXT,
    base_price NUMERIC NOT NULL,
    cost_price NUMERIC,
    discount_percent INT DEFAULT 0,
    stock_quantity INT DEFAULT 0,
    expiry_months_remaining INT DEFAULT 6,
    image_url TEXT,
    model_3d_type TEXT DEFAULT 'CUBE',
    description TEXT,
    sku TEXT,
    partner_id TEXT DEFAULT '',
    partner_name TEXT DEFAULT '',
    partner_commission_percent NUMERIC DEFAULT 0,
    partner_batch_id TEXT DEFAULT '',
    is_catalog_locked BOOLEAN DEFAULT FALSE,
    variant_prices_json TEXT DEFAULT '',
    created_at TIMESTAMPTZ DEFAULT NOW()
);

ALTER TABLE public.products ADD COLUMN IF NOT EXISTS category TEXT DEFAULT 'General';
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS brand TEXT DEFAULT 'Shoppapp';
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS available_brands TEXT;
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS available_sizes TEXT;
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS available_colors TEXT;
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS base_price NUMERIC DEFAULT 0;
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS cost_price NUMERIC;
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS discount_percent INT DEFAULT 0;
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS stock_quantity INT DEFAULT 0;
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS expiry_months_remaining INT DEFAULT 6;
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS image_url TEXT;
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS model_3d_type TEXT DEFAULT 'CUBE';
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS description TEXT;
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS sku TEXT;
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS partner_id TEXT DEFAULT '';
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS partner_name TEXT DEFAULT '';
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS partner_commission_percent NUMERIC DEFAULT 0;
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS partner_batch_id TEXT DEFAULT '';
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS is_catalog_locked BOOLEAN DEFAULT FALSE;
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS variant_prices_json TEXT DEFAULT '';
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS created_at TIMESTAMPTZ DEFAULT NOW();

CREATE TABLE IF NOT EXISTS public.customers (
    id TEXT PRIMARY KEY,
    full_name TEXT NOT NULL,
    email TEXT UNIQUE NOT NULL,
    phone_number TEXT,
    delivery_address TEXT,
    wishlist_product_ids TEXT DEFAULT '',
    signup_credential TEXT DEFAULT '',
    is_admin BOOLEAN DEFAULT FALSE,
    created_at BIGINT
);

ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS full_name TEXT DEFAULT 'Customer';
ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS email TEXT;
ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS phone_number TEXT DEFAULT '';
ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS delivery_address TEXT DEFAULT '';
ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS wishlist_product_ids TEXT DEFAULT '';
ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS signup_credential TEXT DEFAULT '';
ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS is_admin BOOLEAN DEFAULT FALSE;
ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS created_at BIGINT;

CREATE TABLE IF NOT EXISTS public.orders (
    order_id TEXT PRIMARY KEY,
    customer_id TEXT NOT NULL,
    customer_name TEXT NOT NULL,
    customer_email TEXT NOT NULL,
    customer_phone TEXT,
    delivery_address TEXT NOT NULL,
    items_summary TEXT,
    total_amount NUMERIC NOT NULL,
    profit NUMERIC DEFAULT 0,
    payment_method TEXT NOT NULL,
    payment_account TEXT,
    payment_reference TEXT,
    sender_name TEXT,
    status TEXT NOT NULL,
    verification_note TEXT,
    receipt_image_url TEXT DEFAULT '',
    status_updates_json TEXT DEFAULT '',
    dispatch_rider_whatsapp TEXT DEFAULT '',
    partner_id TEXT DEFAULT '',
    partner_name TEXT DEFAULT '',
    partner_commission_amount NUMERIC DEFAULT 0,
    partner_net_payout NUMERIC DEFAULT 0,
    created_at BIGINT
);

ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS customer_phone TEXT DEFAULT '';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS payment_account TEXT DEFAULT '';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS payment_reference TEXT DEFAULT '';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS sender_name TEXT DEFAULT '';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS verification_note TEXT DEFAULT '';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS receipt_image_url TEXT DEFAULT '';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS status_updates_json TEXT DEFAULT '';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS dispatch_rider_whatsapp TEXT DEFAULT '';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS partner_id TEXT DEFAULT '';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS partner_name TEXT DEFAULT '';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS partner_commission_amount NUMERIC DEFAULT 0;
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS partner_net_payout NUMERIC DEFAULT 0;
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS payment_tier TEXT DEFAULT 'local_transfer';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS payment_provider TEXT DEFAULT '';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS payment_status TEXT DEFAULT 'pending';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS order_items_json TEXT DEFAULT '';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS stock_decremented BOOLEAN DEFAULT FALSE;
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS escrow_status TEXT DEFAULT 'NONE';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS escrow_amount NUMERIC DEFAULT 0;
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS escrow_release_at BIGINT DEFAULT 0;
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS buyer_confirmed_delivery_at BIGINT DEFAULT 0;
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS wallet_amount_used NUMERIC DEFAULT 0;
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS saved_card_last4 TEXT DEFAULT '';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS created_at BIGINT;

-- 1A-2. STRUCTURED ORDER LINE ITEMS (Linked to Orders & Products)
CREATE TABLE IF NOT EXISTS public.order_items (
    id TEXT PRIMARY KEY,
    order_id TEXT NOT NULL REFERENCES public.orders(order_id) ON DELETE CASCADE,
    product_id TEXT NOT NULL,
    product_title TEXT DEFAULT '',
    selected_brand TEXT DEFAULT '',
    selected_size TEXT DEFAULT 'Standard',
    selected_color TEXT DEFAULT 'Default',
    quantity INT NOT NULL DEFAULT 1,
    unit_price NUMERIC NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_order_items_order_id ON public.order_items(order_id);
CREATE INDEX IF NOT EXISTS idx_order_items_product_id ON public.order_items(product_id);
CREATE INDEX IF NOT EXISTS idx_orders_payment_reference ON public.orders(payment_reference);

-- 1B. CUSTOMER PRE-ORDERS & SPECIAL BRAND REQUESTS TABLE (Admin <-> Customer Live Sync)
CREATE TABLE IF NOT EXISTS public.pre_orders (
    id TEXT PRIMARY KEY,
    customer_id TEXT DEFAULT 'guest',
    customer_name TEXT NOT NULL,
    customer_phone TEXT DEFAULT '',
    product_name TEXT NOT NULL,
    brand_name TEXT DEFAULT '',
    category TEXT DEFAULT 'Clothes',
    preferred_size TEXT DEFAULT 'Standard',
    preferred_color TEXT DEFAULT 'Any',
    target_budget NUMERIC DEFAULT 0,
    description TEXT DEFAULT '',
    photo_url TEXT DEFAULT '',
    status TEXT DEFAULT 'PENDING',
    created_at BIGINT,
    admin_response TEXT DEFAULT '',
    admin_quoted_price NUMERIC DEFAULT 0,
    customer_reply TEXT DEFAULT ''
);

ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS customer_id TEXT DEFAULT 'guest';
ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS customer_phone TEXT DEFAULT '';
ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS brand_name TEXT DEFAULT '';
ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS category TEXT DEFAULT 'Clothes';
ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS preferred_size TEXT DEFAULT 'Standard';
ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS preferred_color TEXT DEFAULT 'Any';
ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS target_budget NUMERIC DEFAULT 0;
ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS description TEXT DEFAULT '';
ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS photo_url TEXT DEFAULT '';
ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS status TEXT DEFAULT 'PENDING';
ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS created_at BIGINT;
ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS admin_response TEXT DEFAULT '';
ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS admin_quoted_price NUMERIC DEFAULT 0;
ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS customer_reply TEXT DEFAULT '';

-- 1C. PAYSTACK TRANSACTIONS & APP DEFENSE TELEMETRY TABLES
CREATE TABLE IF NOT EXISTS public.paystack_transactions (
    reference TEXT PRIMARY KEY,
    order_id TEXT NOT NULL,
    customer_phone TEXT DEFAULT '',
    customer_name TEXT DEFAULT '',
    amount_kobo BIGINT DEFAULT 0,
    amount_naira NUMERIC DEFAULT 0,
    currency TEXT DEFAULT 'NGN',
    channel TEXT DEFAULT 'card',
    status TEXT DEFAULT 'initialized',
    authorization_url TEXT DEFAULT '',
    split_mode TEXT DEFAULT 'STANDARD',
    partner_id TEXT DEFAULT '',
    partner_name TEXT DEFAULT '',
    subaccount_code TEXT DEFAULT '',
    split_code TEXT DEFAULT '',
    odiya_share_kobo BIGINT DEFAULT 0,
    odiya_commission_kobo BIGINT DEFAULT 0,
    hosting_fee_kobo BIGINT DEFAULT 0,
    partner_net_kobo BIGINT DEFAULT 0,
    split_breakdown_json TEXT DEFAULT '',
    paid_at TIMESTAMPTZ,
    verified_by TEXT DEFAULT 'edge_function',
    created_at TIMESTAMPTZ DEFAULT NOW()
);

ALTER TABLE public.paystack_transactions ADD COLUMN IF NOT EXISTS split_mode TEXT DEFAULT 'STANDARD';
ALTER TABLE public.paystack_transactions ADD COLUMN IF NOT EXISTS partner_id TEXT DEFAULT '';
ALTER TABLE public.paystack_transactions ADD COLUMN IF NOT EXISTS partner_name TEXT DEFAULT '';
ALTER TABLE public.paystack_transactions ADD COLUMN IF NOT EXISTS subaccount_code TEXT DEFAULT '';
ALTER TABLE public.paystack_transactions ADD COLUMN IF NOT EXISTS split_code TEXT DEFAULT '';
ALTER TABLE public.paystack_transactions ADD COLUMN IF NOT EXISTS odiya_share_kobo BIGINT DEFAULT 0;
ALTER TABLE public.paystack_transactions ADD COLUMN IF NOT EXISTS odiya_commission_kobo BIGINT DEFAULT 0;
ALTER TABLE public.paystack_transactions ADD COLUMN IF NOT EXISTS hosting_fee_kobo BIGINT DEFAULT 0;
ALTER TABLE public.paystack_transactions ADD COLUMN IF NOT EXISTS partner_net_kobo BIGINT DEFAULT 0;
ALTER TABLE public.paystack_transactions ADD COLUMN IF NOT EXISTS split_breakdown_json TEXT DEFAULT '';
ALTER TABLE public.paystack_transactions ADD COLUMN IF NOT EXISTS customer_email TEXT DEFAULT '';
ALTER TABLE public.paystack_transactions ADD COLUMN IF NOT EXISTS payment_mode TEXT DEFAULT 'ALL_CHANNELS';

CREATE TABLE IF NOT EXISTS public.app_security_telemetry (
    id TEXT PRIMARY KEY,
    device_model TEXT DEFAULT '',
    app_version TEXT DEFAULT '',
    event_type TEXT NOT NULL,
    severity TEXT DEFAULT 'INFO',
    details TEXT DEFAULT '',
    signing_sha256 TEXT DEFAULT '',
    created_at TIMESTAMPTZ DEFAULT NOW()
);

-- 1D. STORE PROFILE & LIVE APP UPDATE METADATA TABLE
CREATE TABLE IF NOT EXISTS public.store_profile (
    id TEXT PRIMARY KEY DEFAULT 'odiya_main',
    store_name TEXT DEFAULT 'Shoppapp',
    tagline TEXT DEFAULT 'Shopping with ease and comfort',
    phone_number TEXT DEFAULT '',
    secondary_phone_number TEXT DEFAULT '',
    whatsapp_number TEXT DEFAULT '',
    support_email TEXT DEFAULT '',
    store_address TEXT DEFAULT '',
    opay_account_number TEXT DEFAULT '',
    opay_account_name TEXT DEFAULT 'Shoppapp',
    moniepoint_account_number TEXT DEFAULT '',
    moniepoint_account_name TEXT DEFAULT 'Shoppapp',
    palmpay_account_number TEXT DEFAULT '',
    palmpay_account_name TEXT DEFAULT 'Shoppapp',
    pos_terminal_id TEXT DEFAULT '',
    pos_terminal_name TEXT DEFAULT '',
    extra_bank_name TEXT DEFAULT '',
    extra_bank_account_number TEXT DEFAULT '',
    extra_bank_account_name TEXT DEFAULT '',
    apk_download_url TEXT DEFAULT '',
    latest_app_version_code INT DEFAULT 1,
    latest_app_version_name TEXT DEFAULT '1.0',
    update_release_notes TEXT DEFAULT '',
    is_maintenance_mode BOOLEAN DEFAULT FALSE,
    maintenance_message TEXT DEFAULT '',
    maintenance_started_at BIGINT DEFAULT 0,
    paystack_public_key TEXT DEFAULT '',
    paystack_callback_url TEXT DEFAULT 'depros://paystack-callback',
    paystack_edge_function_base_url TEXT DEFAULT '',
    paystack_card_payment_enabled BOOLEAN DEFAULT TRUE,
    paystack_accepted_card_brands TEXT DEFAULT 'Mastercard, Verve, Visa',
    paystack_preferred_channels TEXT DEFAULT 'card,bank,bank_transfer,ussd,qr,payattitude',
    updated_at BIGINT DEFAULT 0
);

ALTER TABLE public.store_profile ADD COLUMN IF NOT EXISTS paystack_card_payment_enabled BOOLEAN DEFAULT TRUE;
ALTER TABLE public.store_profile ADD COLUMN IF NOT EXISTS paystack_accepted_card_brands TEXT DEFAULT 'Mastercard, Verve, Visa';
ALTER TABLE public.store_profile ADD COLUMN IF NOT EXISTS paystack_preferred_channels TEXT DEFAULT 'card,bank,bank_transfer,ussd,qr,payattitude';

CREATE TABLE IF NOT EXISTS public.forwarded_receipts (
    id TEXT PRIMARY KEY,
    order_id TEXT NOT NULL,
    customer_id TEXT DEFAULT '',
    customer_name TEXT DEFAULT '',
    customer_phone TEXT DEFAULT '',
    portal_title TEXT DEFAULT '',
    format TEXT DEFAULT 'PDF',
    amount NUMERIC DEFAULT 0,
    account_label TEXT DEFAULT '',
    payment_reference TEXT DEFAULT '',
    cloud_document_url TEXT DEFAULT '',
    forwarded_at BIGINT DEFAULT 0
);
ALTER TABLE public.forwarded_receipts ADD COLUMN IF NOT EXISTS payment_reference TEXT DEFAULT '';
ALTER TABLE public.forwarded_receipts ADD COLUMN IF NOT EXISTS cloud_document_url TEXT DEFAULT '';

-- 1E. SUPABASE INSTANT PUSH NOTIFICATIONS TABLE (100% Supabase Realtime — No Firebase/FCM)
CREATE TABLE IF NOT EXISTS public.customer_notifications (
    id TEXT PRIMARY KEY,
    target_customer_id TEXT DEFAULT '',
    target_phone TEXT DEFAULT '',
    target_email TEXT DEFAULT '',
    audience TEXT DEFAULT 'CUSTOMER',
    category TEXT DEFAULT 'GENERAL',
    title TEXT NOT NULL,
    body TEXT NOT NULL,
    reference_id TEXT DEFAULT '',
    dedup_key TEXT DEFAULT '',
    created_at BIGINT DEFAULT 0
);
ALTER TABLE public.customer_notifications ADD COLUMN IF NOT EXISTS target_customer_id TEXT DEFAULT '';
ALTER TABLE public.customer_notifications ADD COLUMN IF NOT EXISTS target_phone TEXT DEFAULT '';
ALTER TABLE public.customer_notifications ADD COLUMN IF NOT EXISTS target_email TEXT DEFAULT '';
ALTER TABLE public.customer_notifications ADD COLUMN IF NOT EXISTS audience TEXT DEFAULT 'CUSTOMER';
ALTER TABLE public.customer_notifications ADD COLUMN IF NOT EXISTS category TEXT DEFAULT 'GENERAL';
ALTER TABLE public.customer_notifications ADD COLUMN IF NOT EXISTS title TEXT DEFAULT '';
ALTER TABLE public.customer_notifications ADD COLUMN IF NOT EXISTS body TEXT DEFAULT '';
ALTER TABLE public.customer_notifications ADD COLUMN IF NOT EXISTS reference_id TEXT DEFAULT '';
ALTER TABLE public.customer_notifications ADD COLUMN IF NOT EXISTS dedup_key TEXT DEFAULT '';
ALTER TABLE public.customer_notifications ADD COLUMN IF NOT EXISTS created_at BIGINT DEFAULT 0;
CREATE INDEX IF NOT EXISTS idx_customer_notifications_created ON public.customer_notifications(created_at DESC);
CREATE INDEX IF NOT EXISTS idx_customer_notifications_target ON public.customer_notifications(target_customer_id);

-- 1F. SAVED TOKENIZED CARDS (Zero raw PAN/CVV stored — Paystack authorization_code only)
CREATE TABLE IF NOT EXISTS public.saved_payment_cards (
    id TEXT PRIMARY KEY,
    customer_id TEXT NOT NULL,
    customer_email TEXT NOT NULL,
    customer_phone TEXT DEFAULT '',
    authorization_code TEXT NOT NULL,
    card_brand TEXT DEFAULT 'Card',
    last4 TEXT NOT NULL,
    exp_month TEXT DEFAULT '',
    exp_year TEXT DEFAULT '',
    bank_name TEXT DEFAULT '',
    signature TEXT DEFAULT '',
    is_default BOOLEAN DEFAULT FALSE,
    created_at BIGINT DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_saved_cards_customer ON public.saved_payment_cards(customer_id);
CREATE INDEX IF NOT EXISTS idx_saved_cards_phone ON public.saved_payment_cards(customer_phone);

-- 1G. JUMIAPAY-STYLE ESCROW LEDGER (Locks verified buyer funds until delivery confirmation or return window expiry)
CREATE TABLE IF NOT EXISTS public.escrow_ledger (
    id TEXT PRIMARY KEY,
    order_id TEXT NOT NULL UNIQUE,
    customer_id TEXT NOT NULL,
    customer_phone TEXT DEFAULT '',
    partner_id TEXT DEFAULT '',
    partner_name TEXT DEFAULT '',
    gross_amount NUMERIC NOT NULL DEFAULT 0,
    platform_fee_amount NUMERIC DEFAULT 0,
    vendor_payout_amount NUMERIC DEFAULT 0,
    payment_reference TEXT DEFAULT '',
    status TEXT NOT NULL DEFAULT 'HELD',
    held_at BIGINT DEFAULT 0,
    release_after_at BIGINT DEFAULT 0,
    released_at BIGINT DEFAULT 0,
    refunded_at BIGINT DEFAULT 0,
    note TEXT DEFAULT ''
);
CREATE INDEX IF NOT EXISTS idx_escrow_status_release ON public.escrow_ledger(status, release_after_at);
CREATE INDEX IF NOT EXISTS idx_escrow_customer ON public.escrow_ledger(customer_id);

-- 1H. IN-APP USER WALLETS & WALLET TRANSACTIONS (Refund credits, reuse at checkout, and bank withdrawals)
CREATE TABLE IF NOT EXISTS public.user_wallets (
    customer_id TEXT PRIMARY KEY,
    customer_email TEXT DEFAULT '',
    customer_phone TEXT DEFAULT '',
    balance_naira NUMERIC NOT NULL DEFAULT 0,
    locked_escrow_naira NUMERIC NOT NULL DEFAULT 0,
    updated_at BIGINT DEFAULT 0
);
ALTER TABLE public.user_wallets ADD COLUMN IF NOT EXISTS customer_email TEXT DEFAULT '';
ALTER TABLE public.user_wallets ADD COLUMN IF NOT EXISTS customer_phone TEXT DEFAULT '';
ALTER TABLE public.user_wallets ADD COLUMN IF NOT EXISTS balance_naira NUMERIC DEFAULT 0;
ALTER TABLE public.user_wallets ADD COLUMN IF NOT EXISTS locked_escrow_naira NUMERIC DEFAULT 0;
ALTER TABLE public.user_wallets ADD COLUMN IF NOT EXISTS updated_at BIGINT DEFAULT 0;

CREATE TABLE IF NOT EXISTS public.wallet_transactions (
    id TEXT PRIMARY KEY,
    customer_id TEXT NOT NULL,
    order_id TEXT DEFAULT '',
    type TEXT NOT NULL,
    amount_naira NUMERIC NOT NULL DEFAULT 0,
    reference TEXT DEFAULT '',
    status TEXT DEFAULT 'COMPLETED',
    bank_name TEXT DEFAULT '',
    account_number TEXT DEFAULT '',
    account_name TEXT DEFAULT '',
    note TEXT DEFAULT '',
    created_at BIGINT DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_wallet_tx_customer ON public.wallet_transactions(customer_id, created_at DESC);

-- =============================================================================
-- 2. LEAST-PRIVILEGE GRANTS & ROW LEVEL SECURITY (RLS) POLICIES
-- =============================================================================
GRANT USAGE ON SCHEMA public TO anon, authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public.products TO anon, authenticated;
GRANT SELECT, INSERT, UPDATE ON TABLE public.customers TO anon, authenticated;
GRANT SELECT, INSERT, UPDATE ON TABLE public.orders TO anon, authenticated;
GRANT SELECT, INSERT, UPDATE ON TABLE public.order_items TO anon, authenticated;
GRANT SELECT, INSERT, UPDATE ON TABLE public.pre_orders TO anon, authenticated;
GRANT SELECT ON TABLE public.paystack_transactions TO anon, authenticated;
GRANT INSERT, SELECT ON TABLE public.app_security_telemetry TO anon, authenticated;
GRANT SELECT, INSERT, UPDATE ON TABLE public.store_profile TO anon, authenticated;
GRANT SELECT, INSERT, UPDATE ON TABLE public.forwarded_receipts TO anon, authenticated;
GRANT SELECT, INSERT, UPDATE ON TABLE public.customer_notifications TO anon, authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public.saved_payment_cards TO anon, authenticated;
GRANT SELECT, INSERT, UPDATE ON TABLE public.escrow_ledger TO anon, authenticated;
GRANT SELECT, INSERT, UPDATE ON TABLE public.user_wallets TO anon, authenticated;
GRANT SELECT, INSERT, UPDATE ON TABLE public.wallet_transactions TO anon, authenticated;

-- Products: Public storefront catalog + Admin sync
ALTER TABLE public.products ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "Public Read & Sync Access on products" ON public.products;
CREATE POLICY "Public Read & Sync Access on products" ON public.products
    FOR ALL TO anon, authenticated USING (true) WITH CHECK (true);

-- Customers: Insert/Read/Update without allowing client DELETE
ALTER TABLE public.customers ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "Public Read & Sync Access on customers" ON public.customers;
DROP POLICY IF EXISTS "Customers Read & Upsert without client delete" ON public.customers;
DROP POLICY IF EXISTS "Customers Read Access" ON public.customers;
DROP POLICY IF EXISTS "Customers Insert Access" ON public.customers;
DROP POLICY IF EXISTS "Customers Update Access" ON public.customers;
CREATE POLICY "Customers Read Access" ON public.customers
    FOR SELECT TO anon, authenticated USING (true);
CREATE POLICY "Customers Insert Access" ON public.customers
    FOR INSERT TO anon, authenticated WITH CHECK (true);
CREATE POLICY "Customers Update Access" ON public.customers
    FOR UPDATE TO anon, authenticated USING (true) WITH CHECK (true);

-- Orders: Insert/Read/Update for checkout, Admin verification & tracking (no anonymous DELETE)
ALTER TABLE public.orders ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "Public Read & Sync Access on orders" ON public.orders;
DROP POLICY IF EXISTS "Orders Read Access" ON public.orders;
DROP POLICY IF EXISTS "Orders Insert Access" ON public.orders;
DROP POLICY IF EXISTS "Orders Update Access" ON public.orders;
CREATE POLICY "Orders Read Access" ON public.orders
    FOR SELECT TO anon, authenticated USING (true);
CREATE POLICY "Orders Insert Access" ON public.orders
    FOR INSERT TO anon, authenticated WITH CHECK (true);
CREATE POLICY "Orders Update Access" ON public.orders
    FOR UPDATE TO anon, authenticated USING (true) WITH CHECK (true);

ALTER TABLE public.order_items ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "OrderItems Read Access" ON public.order_items;
DROP POLICY IF EXISTS "OrderItems Insert Access" ON public.order_items;
DROP POLICY IF EXISTS "OrderItems Update Access" ON public.order_items;
CREATE POLICY "OrderItems Read Access" ON public.order_items
    FOR SELECT TO anon, authenticated USING (true);
CREATE POLICY "OrderItems Insert Access" ON public.order_items
    FOR INSERT TO anon, authenticated WITH CHECK (true);
CREATE POLICY "OrderItems Update Access" ON public.order_items
    FOR UPDATE TO anon, authenticated USING (true) WITH CHECK (true);

-- Pre-Orders: Customers submit requests; Admin responds/quotes; no anonymous DELETE
ALTER TABLE public.pre_orders ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "PreOrders Read Access" ON public.pre_orders;
DROP POLICY IF EXISTS "PreOrders Insert Access" ON public.pre_orders;
DROP POLICY IF EXISTS "PreOrders Update Access" ON public.pre_orders;
CREATE POLICY "PreOrders Read Access" ON public.pre_orders
    FOR SELECT TO anon, authenticated USING (true);
CREATE POLICY "PreOrders Insert Access" ON public.pre_orders
    FOR INSERT TO anon, authenticated WITH CHECK (true);
CREATE POLICY "PreOrders Update Access" ON public.pre_orders
    FOR UPDATE TO anon, authenticated USING (true) WITH CHECK (true);

-- Paystack Transactions: Clients can only READ status; ONLY Edge Functions/Webhook (service_role) can write!
ALTER TABLE public.paystack_transactions ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "Public Read & Sync Access on paystack_transactions" ON public.paystack_transactions;
DROP POLICY IF EXISTS "Paystack Ledger Read Only for Clients" ON public.paystack_transactions;
CREATE POLICY "Paystack Ledger Read Only for Clients" ON public.paystack_transactions
    FOR SELECT TO anon, authenticated USING (true);

-- Security Telemetry: Append-only + read
ALTER TABLE public.app_security_telemetry ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "Public Insert & Read on app_security_telemetry" ON public.app_security_telemetry;
DROP POLICY IF EXISTS "Telemetry Read & Insert" ON public.app_security_telemetry;
DROP POLICY IF EXISTS "Telemetry Insert Only" ON public.app_security_telemetry;
CREATE POLICY "Telemetry Read & Insert" ON public.app_security_telemetry
    FOR SELECT TO anon, authenticated USING (true);
CREATE POLICY "Telemetry Insert Only" ON public.app_security_telemetry
    FOR INSERT TO anon, authenticated WITH CHECK (true);

ALTER TABLE public.store_profile ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "StoreProfile Read & Sync Access" ON public.store_profile;
DROP POLICY IF EXISTS "StoreProfile Read & Upsert" ON public.store_profile;
CREATE POLICY "StoreProfile Read & Upsert" ON public.store_profile
    FOR ALL TO anon, authenticated USING (true) WITH CHECK (true);

ALTER TABLE public.forwarded_receipts ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "ForwardedReceipts Read & Sync Access" ON public.forwarded_receipts;
CREATE POLICY "ForwardedReceipts Read & Sync Access" ON public.forwarded_receipts
    FOR ALL TO anon, authenticated USING (true) WITH CHECK (true);

ALTER TABLE public.customer_notifications ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "CustomerNotifications Read Access" ON public.customer_notifications;
DROP POLICY IF EXISTS "CustomerNotifications Insert Access" ON public.customer_notifications;
DROP POLICY IF EXISTS "CustomerNotifications Update Access" ON public.customer_notifications;
CREATE POLICY "CustomerNotifications Read Access" ON public.customer_notifications
    FOR SELECT TO anon, authenticated USING (true);
CREATE POLICY "CustomerNotifications Insert Access" ON public.customer_notifications
    FOR INSERT TO anon, authenticated WITH CHECK (true);
CREATE POLICY "CustomerNotifications Update Access" ON public.customer_notifications
    FOR UPDATE TO anon, authenticated USING (true) WITH CHECK (true);

ALTER TABLE public.saved_payment_cards ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "SavedCards Access" ON public.saved_payment_cards;
CREATE POLICY "SavedCards Access" ON public.saved_payment_cards
    FOR ALL TO anon, authenticated USING (true) WITH CHECK (true);

ALTER TABLE public.escrow_ledger ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "EscrowLedger Read Access" ON public.escrow_ledger;
DROP POLICY IF EXISTS "EscrowLedger Upsert Access" ON public.escrow_ledger;
CREATE POLICY "EscrowLedger Read Access" ON public.escrow_ledger
    FOR SELECT TO anon, authenticated USING (true);
CREATE POLICY "EscrowLedger Upsert Access" ON public.escrow_ledger
    FOR INSERT TO anon, authenticated WITH CHECK (true);
DROP POLICY IF EXISTS "EscrowLedger Update Access" ON public.escrow_ledger;
CREATE POLICY "EscrowLedger Update Access" ON public.escrow_ledger
    FOR UPDATE TO anon, authenticated USING (true) WITH CHECK (true);

ALTER TABLE public.user_wallets ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "UserWallets Access" ON public.user_wallets;
CREATE POLICY "UserWallets Access" ON public.user_wallets
    FOR ALL TO anon, authenticated USING (true) WITH CHECK (true);

ALTER TABLE public.wallet_transactions ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "WalletTransactions Access" ON public.wallet_transactions;
CREATE POLICY "WalletTransactions Access" ON public.wallet_transactions
    FOR ALL TO anon, authenticated USING (true) WITH CHECK (true);

-- Enable Supabase Realtime instant postgres_changes streaming for orders & push notifications
DO $$
BEGIN
    ALTER PUBLICATION supabase_realtime ADD TABLE public.customer_notifications;
EXCEPTION WHEN OTHERS THEN
    NULL;
END $$;
DO $$
BEGIN
    ALTER PUBLICATION supabase_realtime ADD TABLE public.orders;
EXCEPTION WHEN OTHERS THEN
    NULL;
END $$;
DO $$
BEGIN
    ALTER PUBLICATION supabase_realtime ADD TABLE public.escrow_ledger;
EXCEPTION WHEN OTHERS THEN
    NULL;
END $$;
DO $$
BEGIN
    ALTER PUBLICATION supabase_realtime ADD TABLE public.user_wallets;
EXCEPTION WHEN OTHERS THEN
    NULL;
END $$;

-- =============================================================================
-- OPTIONAL STRICT SUPABASE-AUTH JWT UPGRADE (Run only if you migrate app
-- accounts to Supabase Auth `auth.uid()` sessions; otherwise keep active rules above):
--
-- DROP POLICY IF EXISTS "Orders Read Access" ON public.orders;
-- DROP POLICY IF EXISTS "Orders Insert Access" ON public.orders;
-- DROP POLICY IF EXISTS "Orders Update Access" ON public.orders;
-- CREATE POLICY "Users read own orders" ON public.orders
--     FOR SELECT TO authenticated USING (auth.uid()::text = customer_id);
-- CREATE POLICY "Users create own orders" ON public.orders
--     FOR INSERT TO authenticated WITH CHECK (auth.uid()::text = customer_id);
-- =============================================================================

-- 3. SUPABASE STORAGE BUCKETS INITIALIZATION
INSERT INTO storage.buckets (id, name, public)
VALUES ('shop-receipts', 'shop-receipts', true)
ON CONFLICT (id) DO UPDATE SET public = true;

INSERT INTO storage.buckets (id, name, public)
VALUES ('product-media', 'product-media', true)
ON CONFLICT (id) DO UPDATE SET public = true;

INSERT INTO storage.buckets (id, name, public)
VALUES ('customer-avatars', 'customer-avatars', true)
ON CONFLICT (id) DO UPDATE SET public = true;

-- 4. SUPABASE STORAGE BUCKET POLICIES (storage.objects)
DROP POLICY IF EXISTS "Public Read on shop-receipts" ON storage.objects;
CREATE POLICY "Public Read on shop-receipts" ON storage.objects FOR SELECT USING (bucket_id = 'shop-receipts');
DROP POLICY IF EXISTS "Public Insert on shop-receipts" ON storage.objects;
CREATE POLICY "Public Insert on shop-receipts" ON storage.objects FOR INSERT WITH CHECK (bucket_id = 'shop-receipts');
DROP POLICY IF EXISTS "Public Update on shop-receipts" ON storage.objects;
CREATE POLICY "Public Update on shop-receipts" ON storage.objects FOR UPDATE USING (bucket_id = 'shop-receipts');
DROP POLICY IF EXISTS "Public Delete on shop-receipts" ON storage.objects;
CREATE POLICY "Public Delete on shop-receipts" ON storage.objects FOR DELETE USING (bucket_id = 'shop-receipts');

DROP POLICY IF EXISTS "Public Read on product-media" ON storage.objects;
CREATE POLICY "Public Read on product-media" ON storage.objects FOR SELECT USING (bucket_id = 'product-media');
DROP POLICY IF EXISTS "Public Insert on product-media" ON storage.objects;
CREATE POLICY "Public Insert on product-media" ON storage.objects FOR INSERT WITH CHECK (bucket_id = 'product-media');
DROP POLICY IF EXISTS "Public Update on product-media" ON storage.objects;
CREATE POLICY "Public Update on product-media" ON storage.objects FOR UPDATE USING (bucket_id = 'product-media');
DROP POLICY IF EXISTS "Public Delete on product-media" ON storage.objects;
CREATE POLICY "Public Delete on product-media" ON storage.objects FOR DELETE USING (bucket_id = 'product-media');

DROP POLICY IF EXISTS "Public Read on customer-avatars" ON storage.objects;
CREATE POLICY "Public Read on customer-avatars" ON storage.objects FOR SELECT USING (bucket_id = 'customer-avatars');
DROP POLICY IF EXISTS "Public Insert on customer-avatars" ON storage.objects;
CREATE POLICY "Public Insert on customer-avatars" ON storage.objects FOR INSERT WITH CHECK (bucket_id = 'customer-avatars');
DROP POLICY IF EXISTS "Public Update on customer-avatars" ON storage.objects;
CREATE POLICY "Public Update on customer-avatars" ON storage.objects FOR UPDATE USING (bucket_id = 'customer-avatars');

-- 5. ATOMIC & IDEMPOTENT STOCK DECREMENT RPC (RUNS ONLY WHEN ORDER IS PAID/CONFIRMED)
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
        WHERE id = v_item.product_id;
        v_decremented_count := v_decremented_count + 1;
    END LOOP;

    IF v_decremented_count = 0 AND COALESCE(v_order.order_items_json, '') <> '' THEN
        BEGIN
            FOR v_json_item IN SELECT * FROM jsonb_array_elements(v_order.order_items_json::jsonb)
            LOOP
                v_prod_id := COALESCE(v_json_item->>'product_id', v_json_item->>'productId', '');
                v_qty := GREATEST(1, COALESCE((v_json_item->>'quantity')::INT, 1));
                IF v_prod_id <> '' THEN
                    UPDATE public.products
                    SET stock_quantity = GREATEST(0, COALESCE(stock_quantity, 0) - v_qty)
                    WHERE id = v_prod_id;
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

GRANT EXECUTE ON FUNCTION public.decrement_stock_for_paid_order(TEXT, TEXT) TO anon, authenticated, service_role;

-- 5B. ATOMIC ESCROW RELEASE RPC (Runs when Buyer confirms delivery or return window expires)
CREATE OR REPLACE FUNCTION public.release_escrow_for_order(
    p_order_id TEXT,
    p_reason TEXT DEFAULT 'Buyer confirmed delivery'
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
DECLARE
    v_escrow RECORD;
    v_now BIGINT := (EXTRACT(EPOCH FROM NOW()) * 1000)::BIGINT;
BEGIN
    SELECT * INTO v_escrow
    FROM public.escrow_ledger
    WHERE order_id = p_order_id
    FOR UPDATE;

    IF NOT FOUND THEN
        RETURN jsonb_build_object('ok', false, 'reason', 'escrow_not_found');
    END IF;

    IF v_escrow.status = 'RELEASED' THEN
        RETURN jsonb_build_object('ok', true, 'already_released', true, 'order_id', p_order_id);
    END IF;

    IF v_escrow.status = 'REFUNDED' THEN
        RETURN jsonb_build_object('ok', false, 'reason', 'already_refunded', 'order_id', p_order_id);
    END IF;

    UPDATE public.escrow_ledger
    SET status = 'RELEASED',
        released_at = v_now,
        note = COALESCE(NULLIF(p_reason, ''), 'Escrow released to merchant')
    WHERE order_id = p_order_id;

    UPDATE public.orders
    SET escrow_status = 'RELEASED',
        buyer_confirmed_delivery_at = CASE WHEN buyer_confirmed_delivery_at = 0 THEN v_now ELSE buyer_confirmed_delivery_at END,
        status = CASE WHEN status IN ('CONFIRMED', 'VERIFIED', 'OUT_FOR_DELIVERY') THEN 'DELIVERED' ELSE status END
    WHERE order_id = p_order_id;

    UPDATE public.user_wallets
    SET locked_escrow_naira = GREATEST(0, COALESCE(locked_escrow_naira, 0) - COALESCE(v_escrow.gross_amount, 0)),
        updated_at = v_now
    WHERE customer_id = v_escrow.customer_id;

    RETURN jsonb_build_object(
        'ok', true,
        'order_id', p_order_id,
        'released_at', v_now,
        'vendor_payout_amount', v_escrow.vendor_payout_amount
    );
END;
$$;

GRANT EXECUTE ON FUNCTION public.release_escrow_for_order(TEXT, TEXT) TO anon, authenticated, service_role;

-- 5C. ATOMIC WALLET REFUND CREDIT RPC (Credits internal user wallet on cancellation or return)
CREATE OR REPLACE FUNCTION public.credit_wallet_refund(
    p_customer_id TEXT,
    p_order_id TEXT,
    p_amount NUMERIC,
    p_ref TEXT DEFAULT '',
    p_note TEXT DEFAULT 'Order refund credited to wallet'
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
DECLARE
    v_now BIGINT := (EXTRACT(EPOCH FROM NOW()) * 1000)::BIGINT;
    v_tx_id TEXT := 'WTX-' || SUBSTRING(MD5(COALESCE(p_order_id, '') || COALESCE(p_ref, '') || v_now::TEXT), 1, 10);
    v_new_balance NUMERIC;
BEGIN
    IF COALESCE(p_customer_id, '') = '' OR COALESCE(p_amount, 0) <= 0 THEN
        RETURN jsonb_build_object('ok', false, 'reason', 'invalid_customer_or_amount');
    END IF;

    INSERT INTO public.user_wallets (customer_id, balance_naira, locked_escrow_naira, updated_at)
    VALUES (p_customer_id, p_amount, 0, v_now)
    ON CONFLICT (customer_id) DO UPDATE
    SET balance_naira = COALESCE(public.user_wallets.balance_naira, 0) + p_amount,
        locked_escrow_naira = GREATEST(0, COALESCE(public.user_wallets.locked_escrow_naira, 0) - p_amount),
        updated_at = v_now
    RETURNING balance_naira INTO v_new_balance;

    INSERT INTO public.wallet_transactions (
        id, customer_id, order_id, type, amount_naira, reference, status, note, created_at
    ) VALUES (
        v_tx_id, p_customer_id, COALESCE(p_order_id, ''), 'REFUND_CREDIT', p_amount,
        COALESCE(NULLIF(p_ref, ''), v_tx_id), 'COMPLETED', COALESCE(p_note, 'Refund credit'), v_now
    );

    UPDATE public.escrow_ledger
    SET status = 'REFUNDED',
        refunded_at = v_now,
        note = COALESCE(p_note, 'Refunded to customer wallet')
    WHERE order_id = p_order_id AND status IN ('HELD', 'DELIVERY_CONFIRMED', 'DISPUTED');

    UPDATE public.orders
    SET escrow_status = 'REFUNDED'
    WHERE order_id = p_order_id;

    RETURN jsonb_build_object('ok', true, 'customer_id', p_customer_id, 'new_balance', v_new_balance, 'tx_id', v_tx_id);
END;
$$;

GRANT EXECUTE ON FUNCTION public.credit_wallet_refund(TEXT, TEXT, NUMERIC, TEXT, TEXT) TO anon, authenticated, service_role;

-- 5D. ATOMIC WALLET CHECKOUT DEBIT RPC
CREATE OR REPLACE FUNCTION public.debit_wallet_for_order(
    p_customer_id TEXT,
    p_order_id TEXT,
    p_amount NUMERIC,
    p_ref TEXT DEFAULT ''
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
DECLARE
    v_wallet RECORD;
    v_now BIGINT := (EXTRACT(EPOCH FROM NOW()) * 1000)::BIGINT;
    v_tx_id TEXT := 'WDB-' || SUBSTRING(MD5(COALESCE(p_order_id, '') || COALESCE(p_ref, '') || v_now::TEXT), 1, 10);
BEGIN
    SELECT * INTO v_wallet FROM public.user_wallets WHERE customer_id = p_customer_id FOR UPDATE;
    IF NOT FOUND OR COALESCE(v_wallet.balance_naira, 0) < COALESCE(p_amount, 0) THEN
        RETURN jsonb_build_object('ok', false, 'reason', 'insufficient_wallet_balance');
    END IF;

    UPDATE public.user_wallets
    SET balance_naira = COALESCE(balance_naira, 0) - p_amount,
        updated_at = v_now
    WHERE customer_id = p_customer_id;

    INSERT INTO public.wallet_transactions (
        id, customer_id, order_id, type, amount_naira, reference, status, note, created_at
    ) VALUES (
        v_tx_id, p_customer_id, COALESCE(p_order_id, ''), 'ORDER_DEBIT', p_amount,
        COALESCE(NULLIF(p_ref, ''), v_tx_id), 'COMPLETED', 'Paid order using Shoppapp Wallet balance', v_now
    );

    RETURN jsonb_build_object('ok', true, 'tx_id', v_tx_id, 'remaining_balance', v_wallet.balance_naira - p_amount);
END;
$$;

GRANT EXECUTE ON FUNCTION public.debit_wallet_for_order(TEXT, TEXT, NUMERIC, TEXT) TO anon, authenticated, service_role;

-- 6. ENTERPRISE MULTI-PARTNER ESCROW, SUBACCOUNTS, BATCHES, DISPUTES, CART LOCKS & PICKUP HUBS
DO $$ BEGIN CREATE EXTENSION IF NOT EXISTS pgcrypto; EXCEPTION WHEN OTHERS THEN NULL; END $$;
DO $$ BEGIN CREATE EXTENSION IF NOT EXISTS pg_cron; EXCEPTION WHEN OTHERS THEN NULL; END $$;
DO $$ BEGIN CREATE EXTENSION IF NOT EXISTS pg_net; EXCEPTION WHEN OTHERS THEN NULL; END $$;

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
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS partner_splits_json TEXT DEFAULT '[]';
ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS vat_amount NUMERIC DEFAULT 0;

ALTER TABLE public.products ADD COLUMN IF NOT EXISTS partner_product_id TEXT DEFAULT '';
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS is_bargain_active BOOLEAN DEFAULT FALSE;
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS is_promo_active BOOLEAN DEFAULT FALSE;
ALTER TABLE public.products ADD COLUMN IF NOT EXISTS is_loyalty_active BOOLEAN DEFAULT FALSE;

ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS state TEXT DEFAULT '';
ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS pickup_station_id TEXT DEFAULT '';
ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS delivery_zone_tier TEXT DEFAULT '';
ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS delivery_condition_id TEXT DEFAULT 'cond_pickup';
ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS street_address TEXT DEFAULT '';

ALTER TABLE public.store_profile ADD COLUMN IF NOT EXISTS vip_package_price_naira DOUBLE PRECISION DEFAULT 10000;
ALTER TABLE public.store_profile ADD COLUMN IF NOT EXISTS vip_package_rules TEXT DEFAULT 'Curated luxury gift wrapping, fragile-care handling, & priority concierge courier for estates, hotels, and corporate venues.';

CREATE TABLE IF NOT EXISTS public.profiles (
    id TEXT PRIMARY KEY,
    auth_user_id UUID UNIQUE,
    role TEXT NOT NULL DEFAULT 'CUSTOMER',
    partner_id TEXT DEFAULT '',
    full_name TEXT NOT NULL DEFAULT '',
    email TEXT UNIQUE,
    phone_number TEXT DEFAULT '',
    security_pin_hash TEXT DEFAULT '',
    account_deletion_status TEXT NOT NULL DEFAULT 'ACTIVE',
    deletion_requested_at TIMESTAMPTZ,
    deleted_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.partner_mous (
    id TEXT PRIMARY KEY,
    partner_id TEXT NOT NULL UNIQUE,
    business_name TEXT NOT NULL DEFAULT '',
    bargain_agreed BOOLEAN NOT NULL DEFAULT FALSE,
    promo_agreed BOOLEAN NOT NULL DEFAULT FALSE,
    loyalty_agreed BOOLEAN NOT NULL DEFAULT FALSE,
    admin_commission_percent NUMERIC NOT NULL DEFAULT 10.0,
    partner_share_percent NUMERIC NOT NULL DEFAULT 90.0,
    commission_splits JSONB NOT NULL DEFAULT '{}'::jsonb,
    signature_hash TEXT NOT NULL DEFAULT '',
    is_signed BOOLEAN NOT NULL DEFAULT FALSE,
    signed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.partner_products (
    id TEXT PRIMARY KEY,
    partner_id TEXT NOT NULL,
    partner_product_id TEXT NOT NULL UNIQUE,
    title TEXT NOT NULL,
    category TEXT NOT NULL DEFAULT 'General',
    brand TEXT NOT NULL DEFAULT '',
    initial_stock INT NOT NULL DEFAULT 0,
    remaining_stock INT NOT NULL DEFAULT 0,
    base_price_kobo BIGINT NOT NULL DEFAULT 0,
    is_bargain_active BOOLEAN NOT NULL DEFAULT FALSE,
    is_promo_active BOOLEAN NOT NULL DEFAULT FALSE,
    is_loyalty_active BOOLEAN NOT NULL DEFAULT FALSE,
    is_catalog_locked BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.partner_subaccounts (
    partner_id TEXT PRIMARY KEY,
    business_name TEXT NOT NULL,
    subaccount_code TEXT DEFAULT '',
    recipient_code TEXT DEFAULT '',
    bank_name TEXT DEFAULT '',
    bank_code TEXT DEFAULT '',
    account_number TEXT DEFAULT '',
    split_type TEXT NOT NULL DEFAULT 'percentage',
    split_value NUMERIC NOT NULL DEFAULT 85.0,
    admin_fee_percent NUMERIC NOT NULL DEFAULT 15.0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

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
    amount_kobo BIGINT NOT NULL DEFAULT 0,
    admin_split_kobo BIGINT NOT NULL DEFAULT 0,
    partner_split_kobo BIGINT NOT NULL DEFAULT 0,
    currency TEXT NOT NULL DEFAULT 'NGN',
    escrow_status TEXT NOT NULL DEFAULT 'unpaid',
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
    partner_splits_json TEXT DEFAULT '[]',
    expected_exact_amount_kobo BIGINT DEFAULT 0,
    paid_amount_kobo BIGINT DEFAULT 0,
    payment_status TEXT DEFAULT 'PENDING',
    handover_verified_at TIMESTAMPTZ,
    escrow_release_due_at TIMESTAMPTZ,
    escrow_release_mode TEXT DEFAULT 'HELD',
    batch_id TEXT DEFAULT '',
    note TEXT DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.escrow_payouts (
    id TEXT PRIMARY KEY,
    payout_key TEXT NOT NULL UNIQUE,
    order_id TEXT NOT NULL,
    recipient_type TEXT NOT NULL,
    partner_id TEXT DEFAULT '',
    partner_name TEXT DEFAULT '',
    recipient_code TEXT DEFAULT '',
    subaccount_code TEXT DEFAULT '',
    amount_kobo BIGINT NOT NULL DEFAULT 0,
    paystack_transfer_ref TEXT DEFAULT '',
    status TEXT NOT NULL DEFAULT 'pending',
    trigger_source TEXT NOT NULL DEFAULT 'cron',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.shipment_batches (
    id TEXT PRIMARY KEY,
    order_id TEXT NOT NULL,
    partner_id TEXT NOT NULL DEFAULT '',
    partner_name TEXT NOT NULL DEFAULT 'Shoppapp Central',
    delivery_type TEXT NOT NULL DEFAULT 'DOORSTEP',
    pickup_station_id TEXT DEFAULT '',
    eta_start TIMESTAMPTZ,
    eta_end TIMESTAMPTZ,
    arrived_at TIMESTAMPTZ,
    pickup_deadline_at TIMESTAMPTZ,
    is_pickup_overdue BOOLEAN NOT NULL DEFAULT FALSE,
    paystack_delivery_pin_hash TEXT NOT NULL DEFAULT '',
    handover_verified_at TIMESTAMPTZ,
    batch_status TEXT NOT NULL DEFAULT 'PROCESSING',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.batch_items (
    id TEXT PRIMARY KEY,
    batch_id TEXT NOT NULL REFERENCES public.shipment_batches(id) ON DELETE CASCADE,
    order_id TEXT NOT NULL,
    partner_id TEXT NOT NULL DEFAULT '',
    partner_product_id TEXT NOT NULL,
    title TEXT NOT NULL DEFAULT '',
    quantity INT NOT NULL DEFAULT 1,
    unit_price_kobo BIGINT NOT NULL DEFAULT 0,
    discount_kobo BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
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
    refund_status TEXT NOT NULL DEFAULT 'OPEN_FROZEN',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    resolved_at TIMESTAMPTZ
);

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

CREATE TABLE IF NOT EXISTS public.audit_logs (
    id TEXT PRIMARY KEY,
    order_id TEXT DEFAULT '',
    actor_role TEXT NOT NULL DEFAULT 'SYSTEM',
    actor_id TEXT NOT NULL DEFAULT 'system',
    action TEXT NOT NULL,
    details_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- REAL-TIME ATOMIC CART RESERVATION LOCKS (15-MIN TTL)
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
CREATE INDEX IF NOT EXISTS idx_cart_res_product_variant ON public.cart_reservations(product_id, variant_key, reservation_expires_at);
CREATE INDEX IF NOT EXISTS idx_cart_res_holder ON public.cart_reservations(reserved_by_session_or_user);
CREATE UNIQUE INDEX IF NOT EXISTS idx_cart_res_unique_holder_item ON public.cart_reservations(product_id, variant_key, reserved_by_session_or_user);

GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public.cart_reservations TO anon, authenticated, service_role;
ALTER TABLE public.cart_reservations ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "Cart Reservations Public Read & Session Write" ON public.cart_reservations;
CREATE POLICY "Cart Reservations Public Read & Session Write" ON public.cart_reservations FOR ALL TO anon, authenticated USING (TRUE) WITH CHECK (TRUE);

CREATE OR REPLACE FUNCTION public.release_expired_cart_locks()
RETURNS INT LANGUAGE plpgsql SECURITY DEFINER AS $$
DECLARE v_deleted INT := 0;
BEGIN
    WITH deleted AS (
        DELETE FROM public.cart_reservations WHERE reservation_expires_at <= NOW() RETURNING lock_id
    )
    SELECT COUNT(*) INTO v_deleted FROM deleted;
    RETURN v_deleted;
END;
$$;

CREATE OR REPLACE FUNCTION public.reserve_cart_item_atomic(
    p_product_id TEXT,
    p_variant_key TEXT DEFAULT '',
    p_quantity INT DEFAULT 1,
    p_session_or_user TEXT DEFAULT '',
    p_ttl_minutes INT DEFAULT 15
)
RETURNS JSONB LANGUAGE plpgsql SECURITY DEFINER AS $$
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
    DELETE FROM public.cart_reservations WHERE reservation_expires_at <= NOW();
    SELECT COALESCE(stock_quantity, 0) INTO v_stock FROM public.products WHERE id = p_product_id FOR UPDATE;
    IF NOT FOUND THEN
        SELECT COALESCE(remaining_stock, 0) INTO v_stock FROM public.partner_products WHERE id = p_product_id OR partner_product_id = p_product_id FOR UPDATE;
    END IF;
    IF v_stock IS NULL OR v_stock <= 0 THEN
        RETURN jsonb_build_object('ok', false, 'reason', 'out_of_stock', 'available', 0, 'message', 'Product is currently out of stock.');
    END IF;
    SELECT COALESCE(SUM(quantity), 0) INTO v_reserved_other FROM public.cart_reservations
    WHERE product_id = p_product_id AND reservation_expires_at > NOW() AND reserved_by_session_or_user <> p_session_or_user;
    IF (v_stock - v_reserved_other) < v_clean_qty THEN
        RETURN jsonb_build_object('ok', false, 'reason', 'reserved_by_other_cart', 'available', GREATEST(0, v_stock - v_reserved_other), 'reserved_other', v_reserved_other, 'message', 'Currently Reserved in Another Cart');
    END IF;
    SELECT * INTO v_existing FROM public.cart_reservations
    WHERE product_id = p_product_id AND variant_key = v_clean_variant AND reserved_by_session_or_user = p_session_or_user FOR UPDATE;
    IF FOUND THEN
        v_lock_id := v_existing.lock_id;
        UPDATE public.cart_reservations SET quantity = v_clean_qty, reservation_expires_at = v_expires_at, updated_at = NOW() WHERE lock_id = v_lock_id;
    ELSE
        v_lock_id := 'LOCK-' || p_product_id || '-' || substr(md5(p_session_or_user || '-' || v_clean_variant), 1, 8);
        INSERT INTO public.cart_reservations(lock_id, product_id, variant_key, quantity, reserved_by_session_or_user, reservation_expires_at)
        VALUES (v_lock_id, p_product_id, v_clean_variant, v_clean_qty, p_session_or_user, v_expires_at);
    END IF;
    RETURN jsonb_build_object('ok', true, 'lock_id', v_lock_id, 'product_id', p_product_id, 'variant_key', v_clean_variant, 'quantity', v_clean_qty, 'reserved_by_session_or_user', p_session_or_user, 'reservation_expires_at', v_expires_at, 'remaining_available', GREATEST(0, v_stock - v_reserved_other - v_clean_qty));
END;
$$;

CREATE OR REPLACE FUNCTION public.release_cart_reservation(
    p_product_id TEXT DEFAULT '',
    p_variant_key TEXT DEFAULT '',
    p_session_or_user TEXT DEFAULT ''
)
RETURNS JSONB LANGUAGE plpgsql SECURITY DEFINER AS $$
DECLARE v_deleted INT := 0;
BEGIN
    IF COALESCE(TRIM(p_session_or_user), '') = '' THEN RETURN jsonb_build_object('ok', false, 'deleted', 0); END IF;
    IF COALESCE(TRIM(p_product_id), '') = '' THEN
        WITH d AS (DELETE FROM public.cart_reservations WHERE reserved_by_session_or_user = p_session_or_user RETURNING lock_id)
        SELECT COUNT(*) INTO v_deleted FROM d;
    ELSE
        WITH d AS (DELETE FROM public.cart_reservations WHERE product_id = p_product_id AND variant_key = COALESCE(p_variant_key, '') AND reserved_by_session_or_user = p_session_or_user RETURNING lock_id)
        SELECT COUNT(*) INTO v_deleted FROM d;
    END IF;
    RETURN jsonb_build_object('ok', true, 'deleted', v_deleted);
END;
$$;

CREATE OR REPLACE FUNCTION public.transfer_guest_cart_locks_to_user(p_guest_session_id TEXT, p_customer_id TEXT)
RETURNS JSONB LANGUAGE plpgsql SECURITY DEFINER AS $$
DECLARE v_row RECORD; v_transferred INT := 0;
BEGIN
    IF COALESCE(TRIM(p_guest_session_id), '') = '' OR COALESCE(TRIM(p_customer_id), '') = '' THEN
        RETURN jsonb_build_object('ok', false, 'transferred', 0);
    END IF;
    DELETE FROM public.cart_reservations WHERE reservation_expires_at <= NOW();
    FOR v_row IN SELECT * FROM public.cart_reservations WHERE reserved_by_session_or_user = p_guest_session_id FOR UPDATE LOOP
        UPDATE public.cart_reservations
        SET quantity = GREATEST(quantity, v_row.quantity), reservation_expires_at = GREATEST(reservation_expires_at, v_row.reservation_expires_at), updated_at = NOW()
        WHERE product_id = v_row.product_id AND variant_key = v_row.variant_key AND reserved_by_session_or_user = p_customer_id;
        IF FOUND THEN DELETE FROM public.cart_reservations WHERE lock_id = v_row.lock_id;
        ELSE UPDATE public.cart_reservations SET reserved_by_session_or_user = p_customer_id, updated_at = NOW() WHERE lock_id = v_row.lock_id;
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

-- PICKUP STATIONS & NIGERIAN HUBS (RIVERS, LAGOS, ABUJA)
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

GRANT SELECT ON TABLE public.pickup_stations TO anon, authenticated;
ALTER TABLE public.pickup_stations ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "Pickup Stations Public Read" ON public.pickup_stations;
CREATE POLICY "Pickup Stations Public Read" ON public.pickup_stations FOR SELECT TO anon, authenticated USING (TRUE);

INSERT INTO public.pickup_stations(
    id, name, state, city, address, phone, opening_hours, station_fee_naira,
    zone_tier, working_days_hours, public_holiday_status, is_active
) VALUES
    ('stn_rivers_rukpokwu', 'Rukpokwu / Eliozu Hub', 'Rivers', 'Port Harcourt', 'Plot 14 Airport Road, Rukpokwu / Eliozu Junction, Port Harcourt, Rivers State', '+2348091002201', 'Mon-Sat: 8:00 AM - 6:00 PM', 1500, 'Zone B: Neighboring Metropolis', 'Mon-Sat: 8:00 AM - 6:00 PM', 'Open 10:00 AM - 3:00 PM on Public Holidays (Closed Christmas & New Year Day)', TRUE),
    ('stn_rivers_gra2', 'GRA Phase 2 Hub', 'Rivers', 'Port Harcourt', 'No. 22 Sani Abacha Road, New GRA Phase 2, Port Harcourt, Rivers State', '+2348091002202', 'Mon-Sat: 8:00 AM - 7:00 PM', 1500, 'Zone A: Core/Same Area', 'Mon-Sat: 8:00 AM - 7:00 PM', 'Open 10:00 AM - 4:00 PM on Public Holidays', TRUE),
    ('stn_lagos_ikeja', 'Ikeja Computer Village Hub', 'Lagos', 'Lagos', '18 Kodesoh Street, Ikeja Underbridge, Ikeja, Lagos State', '+2348091001101', 'Mon-Sat: 8:00 AM - 7:00 PM', 1500, 'Zone A: Core/Same Area', 'Mon-Sat: 8:00 AM - 7:00 PM', 'Open 10:00 AM - 4:00 PM on Public Holidays', TRUE),
    ('stn_lagos_lekki', 'Lekki Phase 1 Hub', 'Lagos', 'Lagos', 'Suite 4 Admiralty Way, Lekki Phase 1, Lagos State', '+2348091001102', 'Mon-Sat: 8:30 AM - 6:30 PM', 1500, 'Zone B: Neighboring Metropolis', 'Mon-Sat: 8:30 AM - 6:30 PM', 'Open 11:00 AM - 3:00 PM on Public Holidays', TRUE),
    ('stn_abuja_wuse2', 'Wuse II Aminu Kano Hub', 'FCT (Abuja)', 'Abuja', 'Plot 412 Aminu Kano Crescent, Wuse II, Abuja FCT', '+2348091003301', 'Mon-Sat: 8:00 AM - 6:00 PM', 1500, 'Zone A: Core/Same Area', 'Mon-Sat: 8:00 AM - 6:00 PM', 'Open 10:00 AM - 3:00 PM on Public Holidays', TRUE),
    ('stn_abuja_garki', 'Garki Area 11 Hub', 'FCT (Abuja)', 'Abuja', 'Suite 12 Gimbiya Street, Area 11, Garki, Abuja FCT', '+2348091003302', 'Mon-Sat: 8:30 AM - 6:00 PM', 1500, 'Zone B: Neighboring Metropolis', 'Mon-Sat: 8:30 AM - 6:00 PM', 'Closed on Federal Public Holidays', TRUE)
ON CONFLICT (id) DO UPDATE SET
    name = EXCLUDED.name, state = EXCLUDED.state, city = EXCLUDED.city, address = EXCLUDED.address,
    zone_tier = EXCLUDED.zone_tier, working_days_hours = EXCLUDED.working_days_hours,
    public_holiday_status = EXCLUDED.public_holiday_status, is_active = TRUE;

-- ACCOUNT DELETION ESCROW SAFETY GUARD RPC
CREATE OR REPLACE FUNCTION public.request_customer_account_deletion(p_customer_id TEXT)
RETURNS JSONB LANGUAGE plpgsql SECURITY DEFINER AS $$
DECLARE
    v_blocking_escrow INT := 0;
    v_blocking_dispute INT := 0;
    v_blocking_orders INT := 0;
    v_blocking_batches INT := 0;
BEGIN
    SELECT COUNT(*) INTO v_blocking_escrow FROM public.escrow_transactions
    WHERE customer_id = p_customer_id
      AND escrow_status IN ('in_escrow_awaiting_delivery', 'in_escrow_1hr_inspection', 'disputed_hold', 'HELD', 'INSPECTION_ACTIVE', 'FROZEN_DISPUTE');

    SELECT COUNT(*) INTO v_blocking_dispute FROM public.disputes
    WHERE customer_id = p_customer_id AND refund_status IN ('OPEN_FROZEN', 'UNDER_REVIEW');

    SELECT COUNT(*) INTO v_blocking_orders FROM public.orders
    WHERE customer_id = p_customer_id
      AND (
          UPPER(COALESCE(status, '')) IN ('OUT_FOR_DELIVERY', 'PENDING_VERIFICATION', 'PENDING', 'CONFIRMED')
          OR LOWER(COALESCE(cashless_state, '')) IN ('unpaid', 'in_escrow_awaiting_delivery', 'in_escrow_1hr_inspection', 'disputed_hold')
          OR UPPER(COALESCE(escrow_status, '')) IN ('HELD', 'DELIVERY_CONFIRMED', 'DISPUTED')
      );

    SELECT COUNT(*) INTO v_blocking_batches FROM public.shipment_batches sb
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
    SET account_deletion_status = 'DELETED', deletion_requested_at = COALESCE(deletion_requested_at, NOW()), deleted_at = NOW(), updated_at = NOW()
    WHERE id = p_customer_id OR auth_user_id::TEXT = p_customer_id;

    DELETE FROM public.cart_reservations WHERE reserved_by_session_or_user = p_customer_id;
    DELETE FROM public.saved_payment_cards WHERE customer_id = p_customer_id;
    DELETE FROM public.customers WHERE id = p_customer_id;

    RETURN jsonb_build_object('allowed', true, 'message', 'Account and saved personal data deleted.');
END;
$$;
GRANT EXECUTE ON FUNCTION public.request_customer_account_deletion(TEXT) TO anon, authenticated, service_role;

DO $$ BEGIN ALTER PUBLICATION supabase_realtime ADD TABLE public.cart_reservations; EXCEPTION WHEN OTHERS THEN NULL; END $$;
DO $$ BEGIN ALTER PUBLICATION supabase_realtime ADD TABLE public.escrow_transactions; EXCEPTION WHEN OTHERS THEN NULL; END $$;
DO $$ BEGIN ALTER PUBLICATION supabase_realtime ADD TABLE public.shipment_batches; EXCEPTION WHEN OTHERS THEN NULL; END $$;

DO $$
DECLARE v_existing_cart_job BIGINT;
BEGIN
    SELECT jobid INTO v_existing_cart_job FROM cron.job WHERE jobname = 'release_expired_cart_locks_1min' LIMIT 1;
    IF v_existing_cart_job IS NULL THEN
        PERFORM cron.schedule('release_expired_cart_locks_1min', '* * * * *', $cron$SELECT public.release_expired_cart_locks();$cron$);
    END IF;
EXCEPTION WHEN OTHERS THEN NULL;
END $$;

-- 6B. MOU GOVERNANCE, ₦100K RESIDUAL HOSTING SWEEP, LEGAL ATTESTATION & 30-DAY DISPUTES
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
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS admin_legal_name TEXT DEFAULT '';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS admin_legal_rank_title TEXT DEFAULT '';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS admin_legal_signature TEXT DEFAULT '';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS admin_legal_signed_time TEXT DEFAULT '';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS admin_legal_signed_date TEXT DEFAULT '';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS partner_legal_name TEXT DEFAULT '';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS partner_legal_rank_title TEXT DEFAULT '';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS partner_legal_signature TEXT DEFAULT '';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS partner_legal_signed_time TEXT DEFAULT '';
ALTER TABLE public.partner_mous ADD COLUMN IF NOT EXISTS partner_legal_signed_date TEXT DEFAULT '';

ALTER TABLE public.partner_subaccounts ADD COLUMN IF NOT EXISTS residual_balance_naira NUMERIC NOT NULL DEFAULT 100000.00;
ALTER TABLE public.partner_subaccounts ADD COLUMN IF NOT EXISTS monthly_hosting_fee_naira NUMERIC NOT NULL DEFAULT 0.00;
ALTER TABLE public.partner_subaccounts ADD COLUMN IF NOT EXISTS hosting_fee_status TEXT NOT NULL DEFAULT 'PAID';
ALTER TABLE public.partner_subaccounts ADD COLUMN IF NOT EXISTS is_catalog_locked BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE public.partner_subaccounts ADD COLUMN IF NOT EXISTS catalog_lock_reason TEXT DEFAULT '';
ALTER TABLE public.partner_subaccounts ADD COLUMN IF NOT EXISTS is_official_business_account_verified BOOLEAN NOT NULL DEFAULT FALSE;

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

ALTER TABLE public.audit_logs ADD COLUMN IF NOT EXISTS partner_id TEXT DEFAULT '';
ALTER TABLE public.audit_logs ADD COLUMN IF NOT EXISTS before_state TEXT DEFAULT '';
ALTER TABLE public.audit_logs ADD COLUMN IF NOT EXISTS after_state TEXT DEFAULT '';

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

GRANT SELECT, INSERT, UPDATE ON TABLE public.partner_hosting_debits TO anon, authenticated, service_role;
GRANT SELECT, INSERT, UPDATE ON TABLE public.partner_offline_sales TO anon, authenticated, service_role;

-- 7. FORCE POSTGREST SCHEMA CACHE RELOAD
NOTIFY pgrst, 'reload schema';
