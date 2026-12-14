// Supabase Edge Function: create-paystack-payment
// Deploy: supabase functions deploy create-paystack-payment --no-verify-jwt
// Required Secrets: PAYSTACK_SECRET_KEY, SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY

import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

type PaymentMode =
  | "ONLINE_ONE_TIME_ACCOUNT"
  | "ONLINE_ADMIN_CONVENTIONAL_OPAY_MONIEPOINT"
  | "ONLINE_CARD_USSD"
  | "PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT"
  | "PAY_ON_ARRIVAL_QR_LINK";

const VALID_PAYMENT_MODES = new Set<string>([
  "ONLINE_ONE_TIME_ACCOUNT",
  "ONLINE_ADMIN_CONVENTIONAL_OPAY_MONIEPOINT",
  "ONLINE_CARD_USSD",
  "PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT",
  "PAY_ON_ARRIVAL_QR_LINK",
]);

function jsonResp(payload: unknown, status = 200): Response {
  return new Response(JSON.stringify(payload), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

function cleanPhoneEmail(phone: string, rawEmail: string, ref: string): string {
  if (rawEmail && rawEmail.includes("@")) return rawEmail.trim();
  const digits = phone.replace(/\D/g, "");
  const token = digits.slice(-11) || ref.replace(/[^A-Za-z0-9]/g, "").slice(0, 10).toLowerCase() || "buyer";
  return `customer.${token}@shoppapp.store`;
}

function normalizeNuban(raw: string): string {
  const compact = raw.replace(/[\s-]/g, "");
  const match = compact.match(/(?<!\d)(\d{10})(?!\d)/);
  return match ? match[1] : "";
}

function formatBankName(rawBank: string, rawSlug: string): string {
  const s = rawSlug.trim().toLowerCase();
  const b = rawBank.trim();
  if (s === "titan-paystack" || b.toLowerCase() === "titan-paystack") return "Paystack-Titan";
  if (s === "wema-bank" || b.toLowerCase() === "wema-bank") return "Wema Bank";
  return b || "Paystack-Titan";
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return jsonResp({ status: false, message: "Method not allowed" }, 405);

  const paystackSecret = Deno.env.get("PAYSTACK_SECRET_KEY")?.trim();
  const supabaseUrl = Deno.env.get("SUPABASE_URL")?.trim();
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")?.trim();

  if (!supabaseUrl || !serviceRoleKey) {
    return jsonResp(
      { status: false, message: "Missing Supabase service credentials." },
      500,
    );
  }

  const supabase = createClient(supabaseUrl, serviceRoleKey);

  try {
    const body = await req.json();
    const orderId = String(body.order_id ?? "").trim();
    if (!orderId) return jsonResp({ status: false, message: "order_id is required." }, 400);

    const amountKobo = Math.round(Number(body.amount_kobo ?? Math.round(Number(body.amount_naira ?? 0) * 100)));
    if (!Number.isFinite(amountKobo) || amountKobo < 100) {
      return jsonResp({ status: false, message: "Amount must be >= ₦1 (100 kobo)." }, 400);
    }

    const rawPaymentMode = String(body.payment_mode ?? "ONLINE_ONE_TIME_ACCOUNT").trim().toUpperCase();
    if (!VALID_PAYMENT_MODES.has(rawPaymentMode)) {
      return jsonResp({ status: false, message: `Unsupported payment_mode: ${rawPaymentMode}` }, 400);
    }
    const paymentMode = rawPaymentMode as PaymentMode;

    if (paymentMode !== "ONLINE_ADMIN_CONVENTIONAL_OPAY_MONIEPOINT" && !paystackSecret) {
      return jsonResp(
        { status: false, message: "Missing PAYSTACK_SECRET_KEY in Supabase Edge Secrets." },
        500,
      );
    }

    const customerId = String(body.customer_id ?? "guest").trim();
    const customerName = String(body.customer_name ?? "Customer").trim();
    const customerPhone = String(body.customer_phone ?? "").trim();
    const reference = String(body.reference ?? `PAY-${orderId}-${Date.now()}`).trim();
    const customerEmail = cleanPhoneEmail(customerPhone, String(body.customer_email ?? ""), reference);
    const deliveryZone = String(body.delivery_zone ?? "").trim();
    const partnerId = String(body.partner_id ?? "").trim();
    const partnerName = String(body.partner_name ?? "").trim();
    let subaccountCode = String(body.subaccount_code ?? "").trim();
    let partnerSplitKobo = Math.max(0, Math.min(amountKobo, Math.round(Number(body.partner_split_kobo ?? 0))));
    const callbackUrl = String(body.callback_url ?? "depros://paystack-callback").trim() || "depros://paystack-callback";

    // Parse optional multi-partner splits array/JSON
    let partnerSplitsJson = "[]";
    let parsedSplits: Array<Record<string, unknown>> = [];
    try {
      const rawSplits = body.partner_splits_json ?? body.partner_splits ?? "[]";
      if (typeof rawSplits === "string" && rawSplits.trim().startsWith("[")) {
        parsedSplits = JSON.parse(rawSplits);
        partnerSplitsJson = rawSplits.trim();
      } else if (Array.isArray(rawSplits)) {
        parsedSplits = rawSplits as Array<Record<string, unknown>>;
        partnerSplitsJson = JSON.stringify(parsedSplits);
      }
    } catch {
      parsedSplits = [];
      partnerSplitsJson = "[]";
    }

    if (parsedSplits.length > 0 && partnerSplitKobo === 0) {
      const summed = parsedSplits.reduce((acc, s) => {
        const netNaira = Number(s?.partner_net_amount ?? s?.partnerNetAmount ?? 0);
        return acc + (Number.isFinite(netNaira) ? Math.round(netNaira * 100) : 0);
      }, 0);
      if (summed > 0) {
        partnerSplitKobo = Math.max(0, Math.min(amountKobo, summed));
      }
    }

    // Look up authoritative partner subaccount & split rule if present in DB
    if (partnerId) {
      const { data: rule } = await supabase
        .from("partner_subaccounts")
        .select("*")
        .eq("partner_id", partnerId)
        .eq("is_active", true)
        .maybeSingle();

      if (rule) {
        if (!subaccountCode && rule.subaccount_code) {
          subaccountCode = String(rule.subaccount_code).trim();
        }
        if (partnerSplitKobo === 0) {
          if (String(rule.split_type) === "flat") {
            partnerSplitKobo = Math.max(0, Math.min(amountKobo, Math.round(Number(rule.split_value ?? 0) * 100)));
          } else {
            const pct = Math.max(0, Math.min(100, Number(rule.split_value ?? 85)));
            partnerSplitKobo = Math.round((amountKobo * pct) / 100);
          }
        }
      }
    }

    const adminSplitKobo = Math.max(0, amountKobo - partnerSplitKobo);
    const expiresAtMs = Date.now() + 30 * 60 * 1000;
    const expiresAtIso = new Date(expiresAtMs).toISOString();

    const sharedMetadata = {
      order_id: orderId,
      customer_id: customerId,
      customer_name: customerName,
      customer_phone: customerPhone,
      customer_email: customerEmail,
      payment_mode: paymentMode,
      delivery_zone: deliveryZone,
      partner_id: partnerId,
      partner_name: partnerName,
      subaccount_code: subaccountCode,
      expected_amount_kobo: amountKobo,
      admin_split_kobo: adminSplitKobo,
      partner_split_kobo: partnerSplitKobo,
      partner_splits_json: partnerSplitsJson,
      admin_settlement_target: "SHOPPAPP_ADMIN_CONVENTIONAL",
      escrow_hold_minutes: 60,
      cashless_only: true,
    };

    const isAdminConventional = paymentMode === "ONLINE_ADMIN_CONVENTIONAL_OPAY_MONIEPOINT";
    const isOneTimeVirtualAccount =
      paymentMode === "ONLINE_ONE_TIME_ACCOUNT" ||
      paymentMode === "PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT";

    let accountNumber = "";
    let bankName = "";
    let accountName = "";
    let authorizationUrl = "";
    let doorstepQrPayload = "";
    let returnedRef = reference;
    let returnedExpiresIso = expiresAtIso;

    if (isAdminConventional) {
      // OPay & Moniepoint do not accept Paystack-Titan one-time NUBANs — serve authoritative Admin (Shoppapp) Conventional Bank
      let { data: storeProfile } = await supabase
        .from("store_profile")
        .select("*")
        .eq("id", "odiya_main")
        .maybeSingle();
      if (!storeProfile) {
        const { data: fallbackProfile } = await supabase
          .from("store_profile")
          .select("*")
          .limit(1)
          .maybeSingle();
        storeProfile = fallbackProfile;
      }

      const extraAcct = normalizeNuban(String(storeProfile?.extra_bank_account_number ?? ""));
      const opayAcct = normalizeNuban(String(storeProfile?.opay_account_number ?? ""));
      const monieAcct = normalizeNuban(String(storeProfile?.moniepoint_account_number ?? ""));
      const requestedPortal = String(body.preferred_portal ?? "").trim().toLowerCase();

      if (extraAcct) {
        accountNumber = extraAcct;
        bankName = String(storeProfile?.extra_bank_name ?? "Shoppapp Conventional Bank").trim() || "Shoppapp Conventional Bank";
        accountName = String(storeProfile?.extra_bank_account_name ?? storeProfile?.store_name ?? "Shoppapp").trim() || "Shoppapp";
      } else if (requestedPortal === "moniepoint" && monieAcct) {
        accountNumber = monieAcct;
        bankName = "Moniepoint (Admin Conventional)";
        accountName = String(storeProfile?.moniepoint_account_name ?? storeProfile?.store_name ?? "Shoppapp").trim() || "Shoppapp";
      } else if (opayAcct) {
        accountNumber = opayAcct;
        bankName = "OPay (Admin Conventional)";
        accountName = String(storeProfile?.opay_account_name ?? storeProfile?.store_name ?? "Shoppapp").trim() || "Shoppapp";
      } else if (monieAcct) {
        accountNumber = monieAcct;
        bankName = "Moniepoint (Admin Conventional)";
        accountName = String(storeProfile?.moniepoint_account_name ?? storeProfile?.store_name ?? "Shoppapp").trim() || "Shoppapp";
      } else {
        bankName = String(storeProfile?.extra_bank_name ?? "Shoppapp Conventional Bank").trim() || "Shoppapp Conventional Bank";
        accountName = String(storeProfile?.extra_bank_account_name ?? storeProfile?.store_name ?? "Shoppapp").trim() || "Shoppapp";
      }
      returnedRef = reference.startsWith("CONV-") ? reference : `CONV-${orderId}`;
    } else if (isOneTimeVirtualAccount) {
      const chargePayload = {
        email: customerEmail,
        amount: amountKobo,
        currency: "NGN",
        reference,
        bank_transfer: { account_expires_at: expiresAtIso },
        metadata: {
          ...sharedMetadata,
          allowed_bank_portals: ["paystack-titan", "wema-bank", "paystack-linked-banks"],
          excluded_portals: ["opay", "moniepoint"],
        },
      };

      const chargeRes = await fetch("https://api.paystack.co/charge", {
        method: "POST",
        headers: {
          Authorization: `Bearer ${paystackSecret}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify(chargePayload),
      });
      const chargeJson = await chargeRes.json();
      const d = chargeJson?.data ?? {};

      accountNumber = normalizeNuban(String(d.account_number ?? d.bank_transfer?.account_number ?? ""));
      bankName = formatBankName(String(d.bank?.name ?? d.bank_name ?? ""), String(d.bank?.slug ?? ""));
      accountName = String(d.account_name ?? `Shoppapp Checkout (${orderId})`).trim();
      returnedRef = String(d.reference ?? reference).trim();
      returnedExpiresIso = String(d.account_expires_at ?? expiresAtIso).trim();

      if (!chargeRes.ok || !chargeJson?.status || !accountNumber || accountNumber === "0000000000") {
        return jsonResp(
          {
            status: false,
            reference: returnedRef,
            message: chargeJson?.message || "Paystack failed to issue a live 30-min one-time NUBAN virtual account.",
          },
          chargeRes.ok ? 422 : chargeRes.status,
        );
      }
    } else {
      const channels =
        paymentMode === "PAY_ON_ARRIVAL_QR_LINK"
          ? ["qr", "bank_transfer", "ussd", "bank", "card"]
          : ["card", "ussd", "bank", "bank_transfer", "qr"];

      const initPayload: Record<string, unknown> = {
        email: customerEmail,
        amount: amountKobo,
        currency: "NGN",
        reference,
        channels,
        callback_url: callbackUrl,
        metadata: sharedMetadata,
      };

      const initRes = await fetch("https://api.paystack.co/transaction/initialize", {
        method: "POST",
        headers: {
          Authorization: `Bearer ${paystackSecret}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify(initPayload),
      });
      const initJson = await initRes.json();
      if (!initRes.ok || !initJson?.status || !initJson?.data?.authorization_url) {
        return jsonResp(
          {
            status: false,
            reference,
            message: initJson?.message || "Paystack failed to initialize cashless checkout.",
          },
          initRes.ok ? 422 : initRes.status,
        );
      }

      authorizationUrl = String(initJson.data.authorization_url).trim();
      doorstepQrPayload = authorizationUrl;
      returnedRef = String(initJson.data.reference ?? reference).trim();
    }

    // Persist initialized transaction & unpaid escrow record
    const txChannel = isAdminConventional
      ? "admin_conventional_opay_moniepoint"
      : isOneTimeVirtualAccount
        ? "bank_transfer"
        : "card_ussd";
    const txStatus = isAdminConventional
      ? "pending_admin_confirmation"
      : isOneTimeVirtualAccount
        ? "pending_transfer"
        : "initialized";

    await supabase.from("paystack_transactions").upsert(
      {
        reference: returnedRef,
        order_id: orderId,
        customer_phone: customerPhone,
        customer_name: customerName,
        customer_email: customerEmail,
        amount_kobo: amountKobo,
        amount_naira: amountKobo / 100,
        currency: "NGN",
        channel: txChannel,
        status: txStatus,
        authorization_url: authorizationUrl,
        payment_mode: paymentMode,
        partner_id: partnerId,
        partner_name: partnerName,
        subaccount_code: subaccountCode,
        odiya_share_kobo: adminSplitKobo,
        partner_net_kobo: partnerSplitKobo,
        verified_by: "create_paystack_payment_edge",
      },
      { onConflict: "reference" },
    );

    const escrowInitNote = isAdminConventional
      ? `OPay/Moniepoint -> Admin Conventional (${bankName}) • awaiting Admin credit alert confirmation into 1-Hr Escrow`
      : `Initialized 100% cashless session (${paymentMode}) • awaiting Paystack webhook (1-Hr Post-Delivery Escrow)`;

    await supabase.from("escrow_transactions").upsert(
      {
        id: `ESCTX-${orderId}`,
        order_id: orderId,
        customer_id: customerId || "guest",
        customer_phone: customerPhone,
        partner_id: partnerId,
        partner_name: partnerName,
        subaccount_code: subaccountCode,
        paystack_reference: returnedRef,
        payment_mode: paymentMode,
        virtual_account_number: accountNumber,
        virtual_account_bank: bankName,
        virtual_account_name: accountName,
        virtual_account_expires_at: returnedExpiresIso,
        doorstep_qr_payload: doorstepQrPayload,
        amount_kobo: amountKobo,
        expected_exact_amount_kobo: amountKobo,
        paid_amount_kobo: 0,
        payment_status: "PENDING",
        admin_split_kobo: adminSplitKobo,
        partner_split_kobo: partnerSplitKobo,
        partner_splits_json: partnerSplitsJson,
        currency: "NGN",
        escrow_status: "unpaid",
        escrow_release_mode: "HELD",
        note: escrowInitNote,
      },
      { onConflict: "order_id" },
    );

    const orderUpdateBase: Record<string, unknown> = {
      payment_reference: returnedRef,
      cashless_state: "unpaid",
      cashless_payment_mode: paymentMode,
      virtual_account_number: accountNumber,
      virtual_account_bank: bankName,
      virtual_account_name: accountName,
      virtual_account_expires_at: expiresAtMs,
      doorstep_qr_payload: doorstepQrPayload,
      partner_splits_json: partnerSplitsJson,
    };
    const { error: orderUpdErr } = await supabase
      .from("orders")
      .update(isAdminConventional ? { ...orderUpdateBase, conventional_transfer_channel: bankName } : orderUpdateBase)
      .eq("order_id", orderId);
    if (orderUpdErr && isAdminConventional) {
      await supabase.from("orders").update(orderUpdateBase).eq("order_id", orderId);
    }

    await supabase.from("audit_logs").insert({
      id: `AUD-INIT-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
      order_id: orderId,
      actor_role: "SYSTEM",
      actor_id: customerId || "buyer",
      action: isAdminConventional ? "ADMIN_CONVENTIONAL_TRANSFER_SESSION_CREATED" : "PAYMENT_SESSION_CREATED",
      details_json: {
        payment_mode: paymentMode,
        reference: returnedRef,
        amount_kobo: amountKobo,
        admin_split_kobo: adminSplitKobo,
        partner_split_kobo: partnerSplitKobo,
        virtual_account_bank: bankName,
      },
    });
    await supabase.from("paystack_audit_logs").insert({
      id: `PSAUD-INIT-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
      order_id: orderId,
      reference: returnedRef,
      partner_id: partnerId,
      event_type: isAdminConventional ? "ADMIN_CONVENTIONAL_SESSION_CREATED" : "PAYSTACK_SESSION_CREATED",
      actor_role: "SYSTEM",
      expected_amount_kobo: amountKobo,
      paid_amount_kobo: 0,
      payload_json: { payment_mode: paymentMode, virtual_account_bank: bankName },
    });

    const responseMessage = isAdminConventional
      ? (accountNumber
        ? `Admin Conventional Account (${accountName}) Ready: ${accountNumber} (${bankName}) • Pay from OPay/Moniepoint to lock 1-Hr Escrow`
        : `Order logged on Admin Conventional rail (${bankName}) — ask Admin to configure Shoppapp conventional account number`)
      : accountNumber
        ? `30-min One-Time Account Ready: ${accountNumber} (${bankName}) — Paystack-Titan / Wema / Linked Banks only`
        : `Paystack Card/USSD Ready — funds locked in 1-Hour Post-Delivery Escrow before release to Admin (Shoppapp)`;

    return jsonResp({
      status: true,
      reference: returnedRef,
      payment_mode: paymentMode,
      account_number: accountNumber,
      bank_name: bankName,
      account_name: accountName,
      expires_at_iso: returnedExpiresIso,
      authorization_url: authorizationUrl,
      doorstep_qr_payload: doorstepQrPayload,
      admin_split_kobo: adminSplitKobo,
      partner_split_kobo: partnerSplitKobo,
      escrow_hold_minutes: 60,
      message: responseMessage,
    });
  } catch (err) {
    return jsonResp(
      { status: false, message: err instanceof Error ? err.message : "Failed to initialize cashless Paystack payment" },
      500,
    );
  }
});
