// Supabase Edge Function: paystack-webhook
// Deploy: supabase functions deploy paystack-webhook --no-verify-jwt
// Secret required: supabase secrets set PAYSTACK_SECRET_KEY=sk_live_your_secret_key
// Set Webhook URL in Paystack Dashboard -> Settings -> API Keys & Webhooks:
// https://<YOUR_PROJECT_REF>.supabase.co/functions/v1/paystack-webhook

import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

function toHex(buffer: ArrayBuffer): string {
  return Array.from(new Uint8Array(buffer))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

function timingSafeEqual(a: string, b: string): boolean {
  if (a.length !== b.length) return false;
  let mismatch = 0;
  for (let i = 0; i < a.length; i++) {
    mismatch |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return mismatch === 0;
}

function normalizeNgPhone(raw: string): string {
  const digits = raw.replace(/\D/g, "");
  if (!digits) return "";
  if (digits.startsWith("234") && digits.length >= 13) return digits;
  if (digits.startsWith("0") && digits.length === 11) return "234" + digits.slice(1);
  return digits.length >= 10 ? digits : "";
}

async function sendWhatsAppMessage(toPhone: string, message: string): Promise<boolean> {
  const token = Deno.env.get("WHATSAPP_ACCESS_TOKEN")?.trim();
  const phoneId = Deno.env.get("WHATSAPP_PHONE_NUMBER_ID")?.trim();
  const normalized = normalizeNgPhone(toPhone);
  if (!token || !phoneId || !normalized) return false;
  try {
    const res = await fetch(`https://graph.facebook.com/v20.0/${phoneId}/messages`, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${token}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        messaging_product: "whatsapp",
        to: normalized,
        type: "text",
        text: { body: message },
      }),
    });
    return res.ok;
  } catch {
    return false;
  }
}

async function sendTermiiSmsFallback(toPhone: string, message: string): Promise<boolean> {
  const apiKey = Deno.env.get("TERMII_API_KEY")?.trim();
  const senderId = Deno.env.get("TERMII_SENDER_ID")?.trim() || "Shoppapp";
  const normalized = normalizeNgPhone(toPhone);
  if (!apiKey || !normalized) return false;
  try {
    const res = await fetch("https://api.ng.termii.com/api/sms/send", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        to: normalized,
        from: senderId,
        sms: message,
        type: "plain",
        channel: "generic",
        api_key: apiKey,
      }),
    });
    return res.ok;
  } catch {
    return false;
  }
}

async function notifyWithWhatsAppAndSmsFallback(toPhone: string, message: string) {
  if (!toPhone) return;
  const waSent = await sendWhatsAppMessage(toPhone, message);
  if (!waSent) {
    await sendTermiiSmsFallback(toPhone, message);
  }
}

async function publishSupabaseInstantPush(
  supabase: ReturnType<typeof createClient>,
  supabaseUrl: string,
  serviceRoleKey: string,
  params: {
    id: string;
    targetCustomerId?: string;
    targetPhone?: string;
    targetEmail?: string;
    audience?: string;
    category: string;
    title: string;
    body: string;
    referenceId: string;
    dedupKey: string;
  },
) {
  const nowMs = Date.now();
  try {
    await supabase.from("customer_notifications").upsert(
      {
        id: params.id,
        target_customer_id: params.targetCustomerId ?? "",
        target_phone: params.targetPhone ?? "",
        target_email: params.targetEmail ?? "",
        audience: params.audience ?? "CUSTOMER",
        category: params.category,
        title: params.title,
        body: params.body,
        reference_id: params.referenceId,
        dedup_key: params.dedupKey,
        created_at: nowMs,
      },
      { onConflict: "id" },
    );
  } catch {
    // Non-fatal if customer_notifications migration hasn't been executed yet
  }
  try {
    await fetch(`${supabaseUrl.replace(/\/$/, "")}/realtime/v1/api/broadcast`, {
      method: "POST",
      headers: {
        apikey: serviceRoleKey,
        Authorization: `Bearer ${serviceRoleKey}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        messages: [
          {
            topic: "depros_live_calls",
            event: "call_signal",
            payload: {
              type: "SUPABASE_PUSH",
              roomId: "global_push",
              senderId: "paystack_webhook",
              id: params.id,
              targetCustomerId: params.targetCustomerId ?? "",
              targetPhone: params.targetPhone ?? "",
              targetEmail: params.targetEmail ?? "",
              audience: params.audience ?? "CUSTOMER",
              category: params.category,
              title: params.title,
              body: params.body,
              referenceId: params.referenceId,
              dedupKey: params.dedupKey,
              createdAt: nowMs,
            },
          },
        ],
      }),
    });
  } catch {
    // Non-fatal realtime broadcast failure
  }
}

Deno.serve(async (req: Request) => {
  if (req.method !== "POST") {
    return new Response("Method not allowed", { status: 405 });
  }

  const paystackSecret = Deno.env.get("PAYSTACK_SECRET_KEY")?.trim();
  if (!paystackSecret) {
    return new Response("PAYSTACK_SECRET_KEY missing", { status: 500 });
  }

  const signature = req.headers.get("x-paystack-signature")?.trim().toLowerCase() ?? "";
  if (!signature) {
    return new Response("Missing x-paystack-signature header", { status: 401 });
  }

  const rawBody = await req.text();

  // Verify HMAC-SHA512 signature using PAYSTACK_SECRET_KEY
  const key = await crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(paystackSecret),
    { name: "HMAC", hash: "SHA-512" },
    false,
    ["sign"],
  );
  const digest = await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(rawBody));
  const expectedSig = toHex(digest).toLowerCase();

  if (!timingSafeEqual(expectedSig, signature)) {
    return new Response("Invalid Paystack webhook signature", { status: 401 });
  }

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!supabaseUrl || !serviceRoleKey) {
    return new Response("Supabase service credentials unavailable", { status: 500 });
  }

  try {
    const event = JSON.parse(rawBody);
    const eventName = String(event?.event ?? "");
    const data = event?.data ?? {};
    const reference = String(data?.reference ?? "").trim();

    if (!reference) {
      return new Response(JSON.stringify({ received: true, skipped: "no reference" }), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      });
    }

    const supabase = createClient(supabaseUrl, serviceRoleKey);
    const amountKobo = Math.round(Number(data?.amount ?? 0));
    const amountNaira = amountKobo / 100;
    const channel = String(data?.channel ?? "paystack");
    const status = String(data?.status ?? (eventName === "charge.success" ? "success" : "pending")).toLowerCase();
    const purpose = String(data?.metadata?.purpose ?? "ORDER_CHECKOUT").toUpperCase();
    const splitMode = String(data?.metadata?.split_mode ?? "STANDARD");
    const partnerId = String(data?.metadata?.partner_id ?? "");
    const partnerName = String(data?.metadata?.partner_name ?? "");
    const subaccountCode = String(data?.subaccount?.subaccount_code ?? data?.metadata?.subaccount_code ?? "");
    const splitCode = String(data?.split?.split_code ?? data?.metadata?.split_code ?? "");
    const odiyaShareKobo = Math.round(Number(data?.metadata?.odiya_share_kobo ?? amountKobo));
    const odiyaCommissionKobo = Math.round(Number(data?.metadata?.odiya_commission_kobo ?? 0));
    const hostingFeeKobo = Math.round(Number(data?.metadata?.hosting_fee_kobo ?? 0));
    const partnerNetKobo = Math.round(Number(data?.metadata?.partner_net_kobo ?? 0));

    const rawOrderId = String(
      data?.metadata?.parent_order_id ?? data?.metadata?.order_id ?? data?.metadata?.batch_order_id ?? "",
    ).trim();
    let orderId = rawOrderId.replace(/-B\d+$/i, "").trim();
    if (!orderId) {
      const { data: existingTx } = await supabase
        .from("paystack_transactions")
        .select("order_id")
        .eq("reference", reference)
        .maybeSingle();
      orderId = String(existingTx?.order_id ?? "").replace(/-B\d+$/i, "").trim();
    }
    if (!orderId) {
      const { data: matchedByRef } = await supabase
        .from("orders")
        .select("order_id")
        .eq("payment_reference", reference)
        .maybeSingle();
      orderId = String(matchedByRef?.order_id ?? "").trim();
    }

    const txCustomerEmail = String(data?.metadata?.customer_email ?? data?.customer?.email ?? "");
    const txPaymentMode = String(data?.metadata?.payment_mode ?? "ALL_CHANNELS");
    const baseWebhookRow = {
      reference,
      order_id: orderId || reference,
      customer_phone: String(data?.metadata?.customer_phone ?? data?.customer?.phone ?? ""),
      customer_name: String(data?.metadata?.customer_name ?? ""),
      amount_kobo: amountKobo,
      amount_naira: amountNaira,
      currency: String(data?.currency ?? "NGN"),
      channel,
      status: eventName === "charge.success" ? "success" : status,
      split_mode: splitMode,
      partner_id: partnerId,
      partner_name: partnerName,
      subaccount_code: subaccountCode,
      split_code: splitCode,
      odiya_share_kobo: odiyaShareKobo,
      odiya_commission_kobo: odiyaCommissionKobo,
      hosting_fee_kobo: hostingFeeKobo,
      partner_net_kobo: partnerNetKobo,
      paid_at: data?.paid_at ?? new Date().toISOString(),
      verified_by: "paystack_webhook",
    };
    const { error: webhookUpsertErr } = await supabase.from("paystack_transactions").upsert(
      { ...baseWebhookRow, customer_email: txCustomerEmail, payment_mode: txPaymentMode },
      { onConflict: "reference" },
    );
    if (webhookUpsertErr) {
      await supabase.from("paystack_transactions").upsert(baseWebhookRow, { onConflict: "reference" });
    }

    const nowMs = Date.now();
    if (eventName === "charge.success" && orderId && purpose !== "PARTNER_HOSTING_FEE") {
      const oneDayMs = 24 * 60 * 60 * 1000;
      const oneHourMs = 60 * 60 * 1000;
      const releaseAt = nowMs + oneDayMs;
      const { data: existingOrder } = await supabase
        .from("orders")
        .select("customer_id, status_updates_json, total_amount, payment_status, status, customer_name, customer_phone, stock_decremented, created_at")
        .eq("order_id", orderId)
        .maybeSingle();

      const expectedTotal = Number(existingOrder?.total_amount ?? 0);
      if (expectedTotal > 0 && amountNaira + 1 < expectedTotal) {
        return new Response(
          JSON.stringify({
            received: true,
            warning: "paid_amount_less_than_order_total",
            paid_naira: amountNaira,
            expected_naira: expectedTotal,
            order_id: orderId,
          }),
          { status: 200, headers: { "Content-Type": "application/json" } },
        );
      }

      const createdAtMs = Number(existingOrder?.created_at ?? 0);
      const isFailedCureExpired =
        String(existingOrder?.payment_status ?? "").toLowerCase() === "failed" &&
        createdAtMs > 0 &&
        (nowMs - createdAtMs) > oneHourMs;
      if (isFailedCureExpired) {
        await supabase
          .from("orders")
          .update({
            payment_status: "failed",
            escrow_status: "NONE",
            verification_note: `PAYMENT DECLINED — 1-hour network cure window expired for Ref ${reference}. Excluded from Escrow.`,
          })
          .eq("order_id", orderId);
        return new Response(
          JSON.stringify({ received: true, declined_expired: true, reference, order_id: orderId }),
          { status: 200, headers: { "Content-Type": "application/json" } },
        );
      }

      const alreadyPaid = String(existingOrder?.payment_status ?? "").toLowerCase() === "paid" &&
        String(existingOrder?.status ?? "").toUpperCase() === "CONFIRMED";

      const existingUpdates = String(existingOrder?.status_updates_json ?? "").trim();
      const splitTag = partnerNetKobo > 0
        ? ` • Split: Shoppapp ₦${Math.round(odiyaShareKobo / 100).toLocaleString("en-NG")} / Partner ₦${Math.round(partnerNetKobo / 100).toLocaleString("en-NG")}`
        : "";
      const note = `ORDER & PAYMENT CONFIRMED — Paystack webhook (${channel}) • ₦${amountNaira.toLocaleString("en-NG")} • Ref ${reference}${splitTag} • Held in 24h Escrow`;
      const newEntry = `CONFIRMED|${nowMs}|${note}`;
      const nextUpdates = existingUpdates
        ? (existingUpdates.includes(reference) ? existingUpdates : `${existingUpdates};${newEntry}`)
        : newEntry;

      const fullUpdate = {
        status: "CONFIRMED",
        payment_reference: reference,
        verification_note: note,
        status_updates_json: nextUpdates,
        payment_tier: "paystack",
        payment_provider: "paystack",
        payment_status: "paid",
        escrow_status: "HELD",
        escrow_amount: amountNaira,
        escrow_release_at: releaseAt,
      };
      const { error: orderUpdateErr } = await supabase
        .from("orders")
        .update(fullUpdate)
        .eq("order_id", orderId);

      if (orderUpdateErr) {
        // Fallback for older DB schema before payment_tier/payment_status/escrow columns are applied
        await supabase
          .from("orders")
          .update({
            status: "CONFIRMED",
            payment_reference: reference,
            verification_note: note,
            status_updates_json: nextUpdates,
          })
          .eq("order_id", orderId);
      }

      const custId = String(existingOrder?.customer_id ?? data?.metadata?.customer_id ?? "");
      const custName = String(existingOrder?.customer_name ?? data?.metadata?.customer_name ?? "Customer");
      const custPhone = String(existingOrder?.customer_phone ?? data?.metadata?.customer_phone ?? "");

      // Save reusable tokenized card authorization (no PAN/CVV stored)
      const auth = data?.authorization;
      if (data?.metadata?.save_card !== false && channel === "card" && auth?.reusable && auth?.authorization_code && auth?.last4) {
        try {
          const sig = String(auth.signature ?? auth.authorization_code);
          const cardId = `CARD-${sig.replace(/[^A-Za-z0-9]/g, "").slice(0, 14)}`;
          await supabase.from("saved_payment_cards").upsert(
            {
              id: cardId,
              customer_id: custId || custPhone || txCustomerEmail,
              customer_email: txCustomerEmail,
              customer_phone: custPhone,
              authorization_code: String(auth.authorization_code),
              card_brand: String(auth.brand ?? auth.card_type ?? "Card").trim(),
              last4: String(auth.last4).slice(-4),
              exp_month: String(auth.exp_month ?? ""),
              exp_year: String(auth.exp_year ?? ""),
              bank_name: String(auth.bank ?? ""),
              signature: String(auth.signature ?? ""),
              created_at: nowMs,
            },
            { onConflict: "id" },
          );
        } catch {
          // Non-fatal saved card upsert error
        }
      }

      // Lock verified funds in Escrow Ledger until buyer confirms delivery or return window expires
      try {
        await supabase.from("escrow_ledger").upsert(
          {
            id: `ESC-${orderId}`,
            order_id: orderId,
            customer_id: custId || custPhone || "guest",
            customer_phone: custPhone,
            partner_id: partnerId,
            partner_name: partnerName,
            gross_amount: amountNaira,
            platform_fee_amount: odiyaShareKobo / 100,
            vendor_payout_amount: partnerNetKobo > 0 ? partnerNetKobo / 100 : amountNaira,
            payment_reference: reference,
            status: "HELD",
            held_at: nowMs,
            release_after_at: releaseAt,
            note: "Funds locked in Shoppapp Escrow via webhook for 24h protection",
          },
          { onConflict: "order_id" },
        );
      } catch {
        // Non-fatal escrow upsert error
      }

      // Atomically decrement product stock once for this order
      try {
        await supabase.rpc("decrement_stock_for_paid_order", {
          p_order_id: orderId,
          p_reference: reference,
        });
      } catch (stockErr) {
        console.warn("Non-fatal stock decrement RPC notice:", stockErr);
      }

      if (!alreadyPaid) {
        const adminPhone = Deno.env.get("ADMIN_WHATSAPP_NUMBER")?.trim() || "";
        const formattedAmt = `₦${Math.round(amountNaira).toLocaleString("en-NG")}`;

        await Promise.all([
          publishSupabaseInstantPush(supabase, supabaseUrl, serviceRoleKey, {
            id: `pay_ok_${orderId}`,
            targetCustomerId: custId,
            targetPhone: custPhone,
            targetEmail: txCustomerEmail,
            audience: "CUSTOMER",
            category: "PAYMENT",
            title: `ORDER & PAYMENT CONFIRMED (${orderId})`,
            body: `Hi ${custName}, Shoppapp account credited ${formattedAmt} (${channel})! Funds held safely in 24h Escrow before release. Ref: ${reference}.`,
            referenceId: orderId,
            dedupKey: `pay_ok_${orderId}`,
          }),
          notifyWithWhatsAppAndSmsFallback(
            custPhone,
            `Shoppapp: Hi ${custName}, your payment of ${formattedAmt} for Order ${orderId} (Ref: ${reference}) is confirmed and held in 24h Escrow!`,
          ),
          adminPhone
            ? notifyWithWhatsAppAndSmsFallback(
              adminPhone,
              `SHOPPAPP ADMIN ALERT: Order ${orderId} PAID ${formattedAmt} via Paystack (${channel}) by ${custName} (${custPhone}). Ref: ${reference}.`,
            )
            : Promise.resolve(),
        ]);
      }
    } else if (eventName === "charge.failed" && orderId && purpose !== "PARTNER_HOSTING_FEE") {
      try {
        await supabase
          .from("orders")
          .update({
            payment_status: "failed",
            escrow_status: "NONE",
            verification_note: `Paystack payment attempt failed/declined (${channel}) • Ref ${reference}. Excluded from Escrow unless cured within 1 hour via Paystack One-Time Account or OPay.`,
          })
          .eq("order_id", orderId);
        await publishSupabaseInstantPush(supabase, supabaseUrl, serviceRoleKey, {
          id: `pay_fail_${orderId}_${nowMs}`,
          targetPhone: String(data?.metadata?.customer_phone ?? data?.customer?.phone ?? ""),
          targetEmail: txCustomerEmail,
          audience: "CUSTOMER",
          category: "PAYMENT",
          title: `Payment Attempt Failed / Declined (${orderId})`,
          body: `Shoppapp account not credited yet (${channel}). Excluded from Escrow unless cured within 1 hour via Paystack One-Time Account or OPay.`,
          referenceId: orderId,
          dedupKey: `pay_fail_${orderId}_${reference}`,
        });
      } catch {
        // Non-fatal on older schemas
      }
    }

    return new Response(JSON.stringify({ received: true, event: eventName, reference, order_id: orderId }), {
      status: 200,
      headers: { "Content-Type": "application/json" },
    });
  } catch (err) {
    return new Response(
      JSON.stringify({ error: err instanceof Error ? err.message : "Webhook processing error" }),
      { status: 500, headers: { "Content-Type": "application/json" } },
    );
  }
});
