// Supabase Edge Function: paystack-init
// Deploy: supabase functions deploy paystack-init --no-verify-jwt
// Secret required: supabase secrets set PAYSTACK_SECRET_KEY=sk_live_your_secret_key

import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

function toHex(buffer: ArrayBuffer): string {
  return Array.from(new Uint8Array(buffer))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

async function sha256Hex(input: string): Promise<string> {
  const bytes = new TextEncoder().encode(input);
  const digest = await crypto.subtle.digest("SHA-256", bytes);
  return toHex(digest);
}

function generateFourDigitOtp(): string {
  const buf = new Uint32Array(1);
  crypto.getRandomValues(buf);
  const code = 1000 + (buf[0] % 9000);
  return String(code);
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  if (req.method !== "POST") {
    return new Response(
      JSON.stringify({ status: false, message: "Method not allowed. Use POST." }),
      { status: 405, headers: { ...corsHeaders, "Content-Type": "application/json" } },
    );
  }

  const paystackSecret = Deno.env.get("PAYSTACK_SECRET_KEY")?.trim();
  if (!paystackSecret) {
    return new Response(
      JSON.stringify({
        status: false,
        message: "PAYSTACK_SECRET_KEY is not configured in Supabase Edge Function Secrets.",
      }),
      { status: 500, headers: { ...corsHeaders, "Content-Type": "application/json" } },
    );
  }

  try {
    const body = await req.json();
    const orderId = String(body.order_id ?? body.metadata?.order_id ?? "").trim();
    const reference = String(body.reference ?? "").trim();
    const metadata = typeof body.metadata === "object" && body.metadata !== null ? body.metadata : {};
    const rawEmail = String(body.email ?? "").trim();
    const rawPhoneDigits = String(metadata.customer_phone ?? body.customer_phone ?? "").replace(/\D/g, "");
    const normalizedPhoneDigits =
      rawPhoneDigits.startsWith("234") && rawPhoneDigits.length === 13
        ? "0" + rawPhoneDigits.slice(3)
        : rawPhoneDigits.slice(-11);
    const fallbackToken =
      normalizedPhoneDigits ||
      (reference || orderId || "guest").replace(/[^A-Za-z0-9]/g, "").slice(0, 10).toLowerCase() ||
      "guest";
    const email = rawEmail && rawEmail.includes("@") ? rawEmail : `customer.${fallbackToken}@shoppapp.store`;
    const rawCallbackUrl = String(body.callback_url ?? "depros://paystack-callback").trim();
    const callbackLower = rawCallbackUrl.toLowerCase();
    const callbackPointsToSupabase =
      callbackLower.includes(".supabase.co") ||
      callbackLower.includes(".supabase.in") ||
      callbackLower.includes("supabase.com/dashboard");
    const callbackUrl =
      !rawCallbackUrl || callbackPointsToSupabase ? "depros://paystack-callback" : rawCallbackUrl;

    const amountKobo = Math.round(Number(body.amount ?? 0));
    if (!Number.isFinite(amountKobo) || amountKobo < 100) {
      return new Response(
        JSON.stringify({ status: false, message: "Invalid payment amount (minimum 100 kobo / ₦1)." }),
        { status: 400, headers: { ...corsHeaders, "Content-Type": "application/json" } },
      );
    }
    if (!email || !email.includes("@")) {
      return new Response(
        JSON.stringify({ status: false, message: "Valid customer receipt email is required." }),
        { status: 400, headers: { ...corsHeaders, "Content-Type": "application/json" } },
      );
    }

    const requestedAction = String(body.action ?? "").trim().toLowerCase();
    const requestedSplitMode = String(body.split_mode ?? metadata.split_mode ?? "STANDARD").trim().toUpperCase();
    const purpose = String(body.purpose ?? metadata.purpose ?? "ORDER_CHECKOUT").trim().toUpperCase();

    if (requestedAction === "bank_transfer_one_time") {
      const expiresAtIso = String(
        body.account_expires_at ?? new Date(Date.now() + 30 * 60 * 1000).toISOString(),
      ).trim();
      const rawBatchOrOrder = String(body.batch_order_id ?? orderId ?? reference).trim();
      const rawParent = String(body.parent_order_id ?? orderId ?? rawBatchOrOrder).trim();
      const parentOrderId = rawParent.replace(/-B\d+$/i, "") || rawParent;
      const batchOrderId = rawBatchOrOrder;
      const dvaPurpose = String(body.purpose ?? metadata.purpose ?? "PICKUP_STATION_ONE_TIME_ACCOUNT").trim().toUpperCase();
      const chargePayload: Record<string, unknown> = {
        email,
        amount: amountKobo,
        currency: "NGN",
        reference: reference || undefined,
        bank_transfer: {
          account_expires_at: expiresAtIso,
        },
        metadata: {
          ...metadata,
          order_id: parentOrderId || batchOrderId,
          parent_order_id: parentOrderId,
          batch_order_id: batchOrderId,
          purpose: dvaPurpose,
          payment_mode: "BANK_TRANSFER_ONE_TIME",
          customer_name: String(metadata.customer_name ?? body.customer_name ?? ""),
          customer_phone: String(metadata.customer_phone ?? body.customer_phone ?? ""),
          customer_email: email,
          store_brand: "Shoppapp",
        },
      };

      let chargeRes = await fetch("https://api.paystack.co/charge", {
        method: "POST",
        headers: {
          Authorization: `Bearer ${paystackSecret}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify(chargePayload),
      });
      let chargeJson = await chargeRes.json();
      if (!chargeRes.ok && expiresAtIso) {
        const fallbackPayload = {
          ...chargePayload,
          bank_transfer: {},
        };
        const retryRes = await fetch("https://api.paystack.co/charge", {
          method: "POST",
          headers: {
            Authorization: `Bearer ${paystackSecret}`,
            "Content-Type": "application/json",
          },
          body: JSON.stringify(fallbackPayload),
        });
        const retryJson = await retryRes.json();
        if (retryRes.ok || retryJson?.data?.account_number) {
          chargeRes = retryRes;
          chargeJson = retryJson;
        }
      }
      const d = chargeJson?.data ?? {};
      const rawAcctNum = String(
        d.account_number ?? d.bank_transfer?.account_number ?? d.bank?.account_number ?? "",
      ).trim();
      const compactAcct = rawAcctNum.replace(/[\s-]/g, "");
      const nubanMatch = compactAcct.match(/(?<!\d)(\d{10})(?!\d)/);
      const acctNum = nubanMatch ? nubanMatch[1] : "";
      const rawBankName = String(d.bank?.name ?? d.bank_name ?? "").trim();
      const rawBankSlug = String(d.bank?.slug ?? "").trim().toLowerCase();
      const bankName =
        rawBankSlug === "titan-paystack" || rawBankName.toLowerCase() === "titan-paystack"
          ? "Paystack-Titan"
          : rawBankSlug === "wema-bank" || rawBankName.toLowerCase() === "wema-bank"
            ? "Wema Bank"
            : rawBankName || "Paystack-Titan / Wema Bank";
      const acctName = String(d.account_name ?? `Shoppapp (${batchOrderId || parentOrderId})`).trim();
      const returnedRef = String(d.reference ?? reference ?? "").trim();
      const returnedExpires = String(d.account_expires_at ?? expiresAtIso).trim();
      const isTestAccount =
        paystackSecret.startsWith("sk_test_") ||
        acctNum === "0000000000" ||
        bankName.toLowerCase().includes("test bank");
      const dvaReady = Boolean(chargeRes.ok && chargeJson?.status && acctNum && !isTestAccount);

      const supabaseUrl = Deno.env.get("SUPABASE_URL");
      const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
      if (returnedRef && supabaseUrl && serviceRoleKey) {
        try {
          const supabase = createClient(supabaseUrl, serviceRoleKey);
          const coreDvaRow = {
            reference: returnedRef,
            order_id: parentOrderId || batchOrderId || returnedRef,
            customer_phone: String(metadata.customer_phone ?? body.customer_phone ?? ""),
            customer_name: String(metadata.customer_name ?? body.customer_name ?? ""),
            amount_kobo: amountKobo,
            amount_naira: amountKobo / 100,
            currency: "NGN",
            channel: "bank_transfer",
            status: dvaReady ? "pending_transfer" : "dva_error",
            verified_by: dvaReady ? "paystack_charge_dva_edge" : "paystack_charge_dva_failed",
          };
          const { error: dvaUpsertErr } = await supabase.from("paystack_transactions").upsert(
            {
              ...coreDvaRow,
              customer_email: email,
              payment_mode: "BANK_TRANSFER_ONE_TIME",
              partner_id: String(body.partner_id ?? metadata.partner_id ?? ""),
              partner_name: String(body.partner_name ?? metadata.partner_name ?? ""),
            },
            { onConflict: "reference" },
          );
          if (dvaUpsertErr) {
            await supabase.from("paystack_transactions").upsert(coreDvaRow, { onConflict: "reference" });
          }
          if (dvaReady && parentOrderId) {
            await supabase
              .from("orders")
              .update({
                payment_reference: returnedRef,
                payment_status: "pending_transfer",
              })
              .eq("order_id", parentOrderId);
          }
        } catch (dbErr) {
          console.warn("Non-fatal one-time account log error:", dbErr);
        }
      }

      return new Response(
        JSON.stringify({
          ...chargeJson,
          is_test_account: isTestAccount,
          data: {
            ...d,
            account_number: acctNum,
            bank_name: bankName,
            account_name: acctName,
            reference: returnedRef,
            account_expires_at: returnedExpires,
          },
        }),
        {
          status: chargeRes.status,
          headers: { ...corsHeaders, "Content-Type": "application/json" },
        },
      );
    }

    if (requestedAction === "charge_authorization") {
      const authorizationCode = String(body.authorization_code ?? "").trim();
      if (!authorizationCode) {
        return new Response(
          JSON.stringify({ status: false, message: "Missing Paystack authorization_code for 1-click charge." }),
          { status: 400, headers: { ...corsHeaders, "Content-Type": "application/json" } },
        );
      }
      const customerId = String(metadata.customer_id ?? body.customer_id ?? "").trim();
      const chargeAuthPayload = {
        authorization_code: authorizationCode,
        email,
        amount: amountKobo,
        currency: "NGN",
        reference: reference || undefined,
        metadata: {
          ...metadata,
          order_id: orderId,
          customer_id: customerId,
          purpose,
          payment_mode: "SAVED_CARD_ONE_CLICK",
          customer_name: String(metadata.customer_name ?? body.customer_name ?? ""),
          customer_phone: String(metadata.customer_phone ?? body.customer_phone ?? ""),
          customer_email: email,
          store_brand: "Shoppapp",
        },
      };
      const chargeRes = await fetch("https://api.paystack.co/transaction/charge_authorization", {
        method: "POST",
        headers: {
          Authorization: `Bearer ${paystackSecret}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify(chargeAuthPayload),
      });
      const chargeJson = await chargeRes.json();
      const txStatus = String(chargeJson?.data?.status ?? "").toLowerCase();
      const returnedRef = String(chargeJson?.data?.reference ?? reference ?? "").trim();

      const supabaseUrl = Deno.env.get("SUPABASE_URL");
      const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
      if (chargeRes.ok && chargeJson?.status && returnedRef && supabaseUrl && serviceRoleKey) {
        try {
          const supabase = createClient(supabaseUrl, serviceRoleKey);
          await supabase.from("paystack_transactions").upsert(
            {
              reference: returnedRef,
              order_id: orderId || returnedRef,
              customer_phone: String(metadata.customer_phone ?? body.customer_phone ?? ""),
              customer_name: String(metadata.customer_name ?? body.customer_name ?? ""),
              amount_kobo: amountKobo,
              amount_naira: amountKobo / 100,
              currency: "NGN",
              channel: "card",
              status: txStatus || "pending",
              customer_email: email,
              payment_mode: "SAVED_CARD_ONE_CLICK",
              verified_by: "paystack_charge_authorization_edge",
            },
            { onConflict: "reference" },
          );
          if (txStatus === "success" && orderId) {
            const nowMs = Date.now();
            const otpPlain = generateFourDigitOtp();
            const otpHash = await sha256Hex(`${orderId}::${otpPlain}`);
            const amountNaira = amountKobo / 100;
            const partnerSplitKobo = Math.max(0, Math.min(amountKobo, Math.round(Number(metadata.partner_split_kobo ?? 0))));
            const adminSplitKobo = Math.max(0, amountKobo - partnerSplitKobo);

            await supabase
              .from("orders")
              .update({
                status: "CONFIRMED",
                payment_reference: returnedRef,
                payment_tier: "paystack",
                payment_provider: "paystack_saved_card",
                payment_status: "paid",
                cashless_state: "in_escrow_awaiting_delivery",
                cashless_payment_mode: "ONLINE_CARD_USSD",
                delivery_otp_hash: otpHash,
                escrow_status: "HELD",
                escrow_amount: amountNaira,
                escrow_release_at: 0,
                verification_note: `Paystack 1-Click Saved Card verified • Ref ${returnedRef} • Locked in 1-Hr Post-Delivery Escrow (releases to Admin Shoppapp)`,
              })
              .eq("order_id", orderId);

            await supabase.from("escrow_transactions").upsert(
              {
                id: `ESCTX-${orderId}`,
                order_id: orderId,
                customer_id: customerId || "guest",
                customer_phone: String(metadata.customer_phone ?? body.customer_phone ?? ""),
                partner_id: String(metadata.partner_id ?? ""),
                partner_name: String(metadata.partner_name ?? ""),
                subaccount_code: String(metadata.subaccount_code ?? ""),
                paystack_reference: returnedRef,
                payment_mode: "ONLINE_CARD_USSD",
                amount_kobo: amountKobo,
                admin_split_kobo: adminSplitKobo,
                partner_split_kobo: partnerSplitKobo,
                currency: "NGN",
                escrow_status: "in_escrow_awaiting_delivery",
                delivery_otp_hash: otpHash,
                dispute_flag: false,
                note: `1-Click Saved Card verified • Locked in 1-Hr Post-Delivery Escrow before release to Admin (Shoppapp)`,
              },
              { onConflict: "order_id" },
            );

            await supabase.from("escrow_ledger").upsert(
              {
                id: `ESC-${orderId}`,
                order_id: orderId,
                customer_id: customerId || "guest",
                customer_phone: String(metadata.customer_phone ?? body.customer_phone ?? ""),
                gross_amount: amountNaira,
                platform_fee_amount: adminSplitKobo / 100,
                vendor_payout_amount: partnerSplitKobo / 100,
                payment_reference: returnedRef,
                status: "HELD",
                held_at: nowMs,
                release_after_at: 0,
                note: "Locked in Shoppapp Escrow via 1-Click Saved Card • 1-Hr Post-Delivery Hold before release to Admin (Shoppapp)",
              },
              { onConflict: "order_id" },
            );
            await supabase.rpc("decrement_stock_for_paid_order", {
              p_order_id: orderId,
              p_reference: returnedRef,
            });
          }
        } catch (dbErr) {
          console.warn("Non-fatal charge_authorization log error:", dbErr);
        }
      }

      return new Response(JSON.stringify(chargeJson), {
        status: chargeRes.status,
        headers: { ...corsHeaders, "Content-Type": "application/json" },
      });
    }

    const rawBearer = String(body.bearer ?? "account").trim().toLowerCase();
    const bearer = rawBearer === "subaccount" ? "subaccount" : "account";

    const rawAllocations = Array.isArray(body.split_allocations) ? body.split_allocations : [];
    const validAllocations = rawAllocations
      .map((a: Record<string, unknown>) => ({
        partner_id: String(a?.partner_id ?? "").trim(),
        partner_name: String(a?.partner_name ?? "").trim(),
        subaccount: String(a?.subaccount ?? a?.subaccount_code ?? "").trim(),
        partner_net_kobo: Math.round(Number(a?.partner_net_kobo ?? 0)),
        commission_kobo: Math.round(Number(a?.commission_kobo ?? 0)),
        hosting_offset_kobo: Math.round(Number(a?.hosting_offset_kobo ?? 0)),
      }))
      .filter((a: { subaccount: string; partner_net_kobo: number }) =>
        a.subaccount.startsWith("ACCT_") && a.partner_net_kobo >= 100
      );

    const directSubaccount = String(body.subaccount ?? "").trim();
    const odiyaCommissionKobo = Math.max(0, Math.round(Number(body.odiya_commission_kobo ?? metadata.odiya_commission_kobo ?? 0)));
    const hostingFeeKobo = Math.max(0, Math.round(Number(body.hosting_fee_kobo ?? metadata.hosting_fee_kobo ?? 0)));

    let resolvedSplitMode = "STANDARD";
    let resolvedSubaccount = "";
    let resolvedSplitCode = "";
    let resolvedOdiyaShareKobo = amountKobo;
    let resolvedPartnerNetKobo = 0;

    const ALLOWED_CHANNELS = new Set([
      "card",
      "bank",
      "ussd",
      "qr",
      "bank_transfer",
      "payattitude",
      "mobile_money",
      "eft",
    ]);
    const DEFAULT_CHANNELS = ["card", "bank", "bank_transfer", "ussd", "qr", "payattitude"];
    const paymentMode = String(body.payment_mode ?? metadata.payment_mode ?? "ALL_CHANNELS").trim().toUpperCase();
    const cardUsageRequested = body.card_usage_enabled !== false && metadata.card_usage_enabled !== false;
    const rawChannels = Array.isArray(body.channels)
      ? body.channels
      : (Array.isArray(metadata.enabled_channels) ? metadata.enabled_channels : []);
    const sanitizedChannels = rawChannels
      .map((c: unknown) => String(c ?? "").trim().toLowerCase())
      .filter((c: string) => ALLOWED_CHANNELS.has(c));
    const baseChannels = sanitizedChannels.length > 0 ? sanitizedChannels : DEFAULT_CHANNELS;
    // Guarantee Nigeria bank (OPay), bank_transfer, and ussd remain available whenever not in CARD_ONLY mode
    const mergedChannels = paymentMode === "CARD_ONLY"
      ? (cardUsageRequested ? ["card"] : ["bank", "bank_transfer", "ussd"])
      : Array.from(new Set([...baseChannels, "bank", "bank_transfer", "ussd"]));
    const channels = cardUsageRequested ? mergedChannels : mergedChannels.filter((c: string) => c !== "card");

    const initPayload: Record<string, unknown> = {
      amount: amountKobo,
      email,
      currency: "NGN",
      // Omit restrictive `channels` on ALL_CHANNELS when cards are enabled so Paystack shows ALL dashboard-enabled channels (OPay, Bank, Transfer, USSD, Card, QR, Payattitude)
      ...(paymentMode === "ALL_CHANNELS" && cardUsageRequested ? {} : { channels }),
      ...(reference ? { reference } : {}),
      callback_url: callbackUrl,
    };

    if (purpose === "PARTNER_HOSTING_FEE" || requestedSplitMode === "HOSTING_FEE_100_SHOPPAPP" || requestedSplitMode === "HOSTING_FEE_100_ODIYA") {
      // Monthly Hosting Fee settles 100% directly into Shoppapp's main Paystack settlement account
      resolvedSplitMode = "HOSTING_FEE_100_SHOPPAPP";
      resolvedOdiyaShareKobo = amountKobo;
      resolvedPartnerNetKobo = 0;
    } else if (validAllocations.length >= 2) {
      // Multi-Partner Dynamic Flat Split via Paystack /split API
      const totalPartnersNet = validAllocations.reduce((sum: number, a: { partner_net_kobo: number }) => sum + a.partner_net_kobo, 0);
      const safePartnerTotal = Math.min(totalPartnersNet, Math.max(0, amountKobo - 100));
      const ratio = totalPartnersNet > safePartnerTotal && totalPartnersNet > 0 ? safePartnerTotal / totalPartnersNet : 1;
      const splitSubaccounts = validAllocations.map((a: { subaccount: string; partner_net_kobo: number }) => ({
        subaccount: a.subaccount,
        share: Math.max(100, Math.floor(a.partner_net_kobo * ratio)),
      }));
      const splitCreateRes = await fetch("https://api.paystack.co/split", {
        method: "POST",
        headers: {
          Authorization: `Bearer ${paystackSecret}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          name: `Shoppapp-${orderId || reference || Date.now()}`.slice(0, 60),
          type: "flat",
          currency: "NGN",
          subaccounts: splitSubaccounts,
          bearer_type: "account",
        }),
      });
      const splitCreateJson = await splitCreateRes.json();
      const createdSplitCode = String(splitCreateJson?.data?.split_code ?? "").trim();
      if (splitCreateRes.ok && createdSplitCode) {
        initPayload.split_code = createdSplitCode;
        resolvedSplitCode = createdSplitCode;
        resolvedSplitMode = "PARTNER_MULTI_SPLIT";
        resolvedPartnerNetKobo = splitSubaccounts.reduce((s: number, x: { share: number }) => s + x.share, 0);
        resolvedOdiyaShareKobo = Math.max(0, amountKobo - resolvedPartnerNetKobo);
      } else {
        // Fallback to first partner subaccount if /split failed
        const first = validAllocations[0];
        const charge = Math.max(0, amountKobo - first.partner_net_kobo);
        if (charge < amountKobo) {
          initPayload.subaccount = first.subaccount;
          if (charge > 0) initPayload.transaction_charge = charge;
          initPayload.bearer = bearer;
          resolvedSubaccount = first.subaccount;
          resolvedSplitMode = "PARTNER_SUBACCOUNT";
          resolvedOdiyaShareKobo = charge;
          resolvedPartnerNetKobo = amountKobo - charge;
        }
      }
    } else if (validAllocations.length === 1 || directSubaccount.startsWith("ACCT_")) {
      const targetSub = validAllocations.length === 1 ? validAllocations[0].subaccount : directSubaccount;
      const partnerNetFromBody = validAllocations.length === 1
        ? validAllocations[0].partner_net_kobo
        : Math.max(0, amountKobo - Math.round(Number(body.transaction_charge ?? body.odiya_share_kobo ?? 0)));
      const safePartnerNet = Math.min(Math.max(0, partnerNetFromBody), amountKobo);
      const odiyaChargeKobo = Math.max(0, amountKobo - safePartnerNet);

      if (safePartnerNet >= 100 && odiyaChargeKobo < amountKobo) {
        initPayload.subaccount = targetSub;
        if (odiyaChargeKobo > 0) {
          initPayload.transaction_charge = odiyaChargeKobo;
        }
        initPayload.bearer = bearer;
        resolvedSubaccount = targetSub;
        resolvedSplitMode = "PARTNER_SUBACCOUNT";
        resolvedOdiyaShareKobo = odiyaChargeKobo;
        resolvedPartnerNetKobo = safePartnerNet;
      } else {
        // 100% kept by Shoppapp (e.g., due hosting fee equals full cart)
        resolvedSplitMode = "HOSTING_OFFSET_100_SHOPPAPP";
        resolvedOdiyaShareKobo = amountKobo;
        resolvedPartnerNetKobo = 0;
      }
    }

    const partnerId = String(body.partner_id ?? metadata.partner_id ?? validAllocations[0]?.partner_id ?? "").trim();
    const partnerName = String(body.partner_name ?? metadata.partner_name ?? validAllocations[0]?.partner_name ?? "").trim();
    const splitBreakdownJson = validAllocations.length > 0 ? JSON.stringify(validAllocations) : "";

    initPayload.metadata = {
      ...metadata,
      order_id: orderId,
      purpose,
      payment_mode: paymentMode,
      enabled_channels: channels,
      card_usage_enabled: channels.includes("card"),
      split_mode: resolvedSplitMode,
      partner_id: partnerId,
      partner_name: partnerName,
      subaccount_code: resolvedSubaccount,
      split_code: resolvedSplitCode,
      odiya_share_kobo: resolvedOdiyaShareKobo,
      odiya_commission_kobo: odiyaCommissionKobo,
      hosting_fee_kobo: hostingFeeKobo,
      partner_net_kobo: resolvedPartnerNetKobo,
      customer_email: email,
      store_brand: "Shoppapp",
    };

    const paystackRes = await fetch("https://api.paystack.co/transaction/initialize", {
      method: "POST",
      headers: {
        Authorization: `Bearer ${paystackSecret}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify(initPayload),
    });

    const paystackJson = await paystackRes.json();

    // Record initialized payment session + split breakdown in public.paystack_transactions using service_role
    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (paystackRes.ok && paystackJson?.status && supabaseUrl && serviceRoleKey) {
      try {
        const supabase = createClient(supabaseUrl, serviceRoleKey);
        const resolvedRef = paystackJson.data?.reference || reference;
        if (resolvedRef) {
          const baseTxRow = {
            reference: resolvedRef,
            order_id: orderId || resolvedRef,
            customer_phone: String(metadata.customer_phone ?? ""),
            customer_name: String(metadata.customer_name ?? ""),
            amount_kobo: amountKobo,
            amount_naira: amountKobo / 100,
            currency: "NGN",
            status: "initialized",
            authorization_url: String(paystackJson.data?.authorization_url ?? ""),
            split_mode: resolvedSplitMode,
            partner_id: partnerId,
            partner_name: partnerName,
            subaccount_code: resolvedSubaccount,
            split_code: resolvedSplitCode,
            odiya_share_kobo: resolvedOdiyaShareKobo,
            odiya_commission_kobo: odiyaCommissionKobo,
            hosting_fee_kobo: hostingFeeKobo,
            partner_net_kobo: resolvedPartnerNetKobo,
            split_breakdown_json: splitBreakdownJson,
            verified_by: "paystack_init_edge",
          };
          const { error: upsertErr } = await supabase.from("paystack_transactions").upsert(
            { ...baseTxRow, customer_email: email, payment_mode: paymentMode },
            { onConflict: "reference" },
          );
          if (upsertErr) {
            await supabase.from("paystack_transactions").upsert(baseTxRow, { onConflict: "reference" });
          }
        }
      } catch (dbErr) {
        console.warn("Non-fatal paystack_transactions pre-log error:", dbErr);
      }
    }

    return new Response(
      JSON.stringify({
        ...paystackJson,
        split_summary: {
          split_mode: resolvedSplitMode,
          subaccount_code: resolvedSubaccount,
          split_code: resolvedSplitCode,
          odiya_share_kobo: resolvedOdiyaShareKobo,
          odiya_commission_kobo: odiyaCommissionKobo,
          hosting_fee_kobo: hostingFeeKobo,
          partner_net_kobo: resolvedPartnerNetKobo,
        },
      }),
      {
        status: paystackRes.status,
        headers: { ...corsHeaders, "Content-Type": "application/json" },
      },
    );
  } catch (err) {
    return new Response(
      JSON.stringify({
        status: false,
        message: err instanceof Error ? err.message : "Failed to initialize Paystack transaction",
      }),
      { status: 500, headers: { ...corsHeaders, "Content-Type": "application/json" } },
    );
  }
});
