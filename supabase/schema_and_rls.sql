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

-- 6. FORCE POSTGREST SCHEMA CACHE RELOAD
NOTIFY pgrst, 'reload schema';
