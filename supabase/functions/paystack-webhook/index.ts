// Supabase Edge Function: paystack-webhook
// Deploy: supabase functions deploy paystack-webhook --no-verify-jwt
// Required Secrets: PAYSTACK_SECRET_KEY, SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY
// Optional Secrets: WHATSAPP_ACCESS_TOKEN, WHATSAPP_PHONE_NUMBER_ID, TERMII_API_KEY, TERMII_SENDER_ID, ADMIN_WHATSAPP_NUMBER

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
      headers: { Authorization: `Bearer ${token}`, "Content-Type": "application/json" },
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
  if (!waSent) await sendTermiiSmsFallback(toPhone, message);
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
    // Non-fatal notification insert fallback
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
              ...params,
              createdAt: nowMs,
            },
          },
        ],
      }),
    });
  } catch {
    // Non-fatal realtime broadcast
  }
}

Deno.serve(async (req: Request) => {
  if (req.method !== "POST") {
    return new Response("Method not allowed", { status: 405 });
  }

  const paystackSecret = Deno.env.get("PAYSTACK_SECRET_KEY")?.trim();
  const supabaseUrl = Deno.env.get("SUPABASE_URL")?.trim();
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")?.trim();

  if (!paystackSecret || !supabaseUrl || !serviceRoleKey) {
    return new Response("Webhook server credentials missing", { status: 500 });
  }

  const signature = req.headers.get("x-paystack-signature")?.trim().toLowerCase() ?? "";
  if (!signature) {
    return new Response("Missing x-paystack-signature header", { status: 401 });
  }

  const rawBody = await req.text();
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

  const supabase = createClient(supabaseUrl, serviceRoleKey);

  try {
    const event = JSON.parse(rawBody);
    const eventName = String(event?.event ?? "");
    const data = event?.data ?? {};
    const reference = String(data?.reference ?? "").trim();

    if (!reference) {
      return new Response(JSON.stringify({ received: true, skipped: "no_reference" }), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      });
    }

    const currency = String(data?.currency ?? "NGN").trim().toUpperCase();
    const amountKobo = Math.round(Number(data?.amount ?? 0));
    const amountNaira = amountKobo / 100;
    const channel = String(data?.channel ?? "paystack").trim();
    const paymentMode = String(data?.metadata?.payment_mode ?? "ONLINE_ONE_TIME_ACCOUNT").trim();
    const rawOrderId = String(
      data?.metadata?.order_id ?? data?.metadata?.parent_order_id ?? data?.metadata?.batch_order_id ?? "",
    ).trim();
    let orderId = rawOrderId.replace(/-B\d+$/i, "").trim();

    if (!orderId) {
      const { data: txLookup } = await supabase
        .from("paystack_transactions")
        .select("order_id")
        .eq("reference", reference)
        .maybeSingle();
      orderId = String(txLookup?.order_id ?? "").trim();
    }
    if (!orderId) {
      const { data: orderLookup } = await supabase
        .from("orders")
        .select("order_id")
        .eq("payment_reference", reference)
        .maybeSingle();
      orderId = String(orderLookup?.order_id ?? "").trim();
    }

    if (eventName === "charge.success") {
      // 1. Strict Currency Guard
      if (currency !== "NGN") {
        await supabase.from("audit_logs").insert({
          id: `AUD-CURR-${Date.now()}`,
          order_id: orderId || reference,
          actor_role: "PAYSTACK_WEBHOOK",
          actor_id: "paystack",
          action: "REJECTED_WRONG_CURRENCY",
          details_json: { reference, currency, amount_kobo: amountKobo },
        });
        return new Response(JSON.stringify({ received: true, rejected: "invalid_currency", currency }), {
          status: 200,
          headers: { "Content-Type": "application/json" },
        });
      }

      if (!orderId) {
        return new Response(JSON.stringify({ received: true, skipped: "order_id_unresolved" }), {
          status: 200,
          headers: { "Content-Type": "application/json" },
        });
      }

      // 2. Idempotency Guard: Check whether this reference was already settled into escrow
      const { data: existingEscrow } = await supabase
        .from("escrow_transactions")
        .select("*")
        .eq("order_id", orderId)
        .maybeSingle();

      if (
        existingEscrow &&
        existingEscrow.paystack_reference === reference &&
        existingEscrow.escrow_status !== "unpaid"
      ) {
        return new Response(
          JSON.stringify({ received: true, idempotent_duplicate: true, order_id: orderId, reference }),
          { status: 200, headers: { "Content-Type": "application/json" } },
        );
      }

      // 3. Authoritative Expected Kobo Verification
      const { data: existingOrder } = await supabase
        .from("orders")
        .select("customer_id, customer_name, customer_phone, customer_email, total_amount, partner_id, partner_name, partner_splits_json, status_updates_json")
        .eq("order_id", orderId)
        .maybeSingle();

      const expectedKoboFromEscrow = Number(existingEscrow?.amount_kobo ?? 0);
      const expectedKoboFromOrder = existingOrder?.total_amount
        ? Math.round(Number(existingOrder.total_amount) * 100)
        : 0;
      const expectedKobo = expectedKoboFromEscrow > 0 ? expectedKoboFromEscrow : expectedKoboFromOrder;

      // Enforce exact payable amount: decline BOTH underpayment (<) and overpayment (>)
      if (expectedKobo > 0 && amountKobo !== expectedKobo) {
        const isUnder = amountKobo < expectedKobo;
        const mismatchReason = isUnder ? "underpayment" : "overpayment";
        const declineNote = `PAYMENT RESTRICTED — Pay Complete Amount: Declined (${mismatchReason}): paid ₦${(amountKobo / 100).toLocaleString("en-NG")} does not match exact stated payable ₦${(expectedKobo / 100).toLocaleString("en-NG")}.`;
        await supabase.from("orders").update({
          payment_status: "PAYMENT_RESTRICTED",
          cashless_state: "unpaid",
          verification_note: declineNote,
        }).eq("order_id", orderId);
        await supabase.from("escrow_transactions").upsert(
          {
            id: `ESCTX-${orderId}`,
            order_id: orderId,
            paystack_reference: reference,
            expected_exact_amount_kobo: expectedKobo,
            paid_amount_kobo: amountKobo,
            payment_status: "PAYMENT_RESTRICTED",
            escrow_status: "unpaid",
            note: declineNote,
          },
          { onConflict: "order_id" },
        );
        await supabase.from("audit_logs").insert({
          id: `AUD-MISMATCH-${Date.now()}`,
          order_id: orderId,
          actor_role: "PAYSTACK_WEBHOOK",
          actor_id: "paystack",
          action: isUnder ? "REJECTED_UNDERPAYMENT" : "REJECTED_OVERPAYMENT",
          details_json: { reference, paid_kobo: amountKobo, expected_kobo: expectedKobo, reason: mismatchReason },
        });
        await supabase.from("paystack_audit_logs").insert({
          id: `PSAUD-MISMATCH-${Date.now()}`,
          order_id: orderId,
          reference,
          partner_id: String(existingEscrow?.partner_id ?? existingOrder?.partner_id ?? ""),
          event_type: "PAYMENT_RESTRICTED_AMOUNT_MISMATCH",
          actor_role: "PAYSTACK_WEBHOOK",
          expected_amount_kobo: expectedKobo,
          paid_amount_kobo: amountKobo,
          payload_json: { reason: mismatchReason, auto_reverse_initiated: true },
        });
        return new Response(
          JSON.stringify({
            received: true,
            payment_status: "PAYMENT_RESTRICTED",
            alert_banner: "PAYMENT RESTRICTED",
            action_prompt: "Pay Complete Amount",
            rejected: mismatchReason,
            paid_kobo: amountKobo,
            expected_kobo: expectedKobo,
          }),
          { status: 200, headers: { "Content-Type": "application/json" } },
        );
      }

      // 4. Generate 4-Digit 2FA Delivery OTP & SHA-256 Hash (`order_id::otp`)
      const deliveryOtpPlain = generateFourDigitOtp();
      const deliveryOtpHash = await sha256Hex(`${orderId}::${deliveryOtpPlain}`);

      const partnerId = String(existingEscrow?.partner_id ?? data?.metadata?.partner_id ?? existingOrder?.partner_id ?? "").trim();
      const partnerName = String(existingEscrow?.partner_name ?? data?.metadata?.partner_name ?? existingOrder?.partner_name ?? "").trim();
      const subaccountCode = String(existingEscrow?.subaccount_code ?? data?.metadata?.subaccount_code ?? "").trim();
      const partnerSplitsJson = String(
        existingEscrow?.partner_splits_json ??
        data?.metadata?.partner_splits_json ??
        existingOrder?.partner_splits_json ??
        "[]",
      ).trim() || "[]";
      let partnerSplitKobo = Math.max(
        0,
        Math.min(
          amountKobo,
          Math.round(Number(existingEscrow?.partner_split_kobo ?? data?.metadata?.partner_split_kobo ?? 0)),
        ),
      );
      if (partnerSplitKobo === 0 && partnerSplitsJson.startsWith("[")) {
        try {
          const arr = JSON.parse(partnerSplitsJson) as Array<Record<string, unknown>>;
          const summed = arr.reduce((acc, s) => acc + Math.round(Number(s?.partner_net_amount ?? s?.partnerNetAmount ?? 0) * 100), 0);
          if (summed > 0) partnerSplitKobo = Math.max(0, Math.min(amountKobo, summed));
        } catch {
          // ignore parse failure
        }
      }
      const adminSplitKobo = Math.max(0, amountKobo - partnerSplitKobo);

      const customerId = String(existingEscrow?.customer_id ?? existingOrder?.customer_id ?? data?.metadata?.customer_id ?? "guest").trim();
      const customerName = String(existingOrder?.customer_name ?? data?.metadata?.customer_name ?? "Customer").trim();
      const customerPhone = String(existingEscrow?.customer_phone ?? existingOrder?.customer_phone ?? data?.metadata?.customer_phone ?? "").trim();
      const customerEmail = String(existingOrder?.customer_email ?? data?.metadata?.customer_email ?? data?.customer?.email ?? "").trim();

      // 5. Upsert verified Paystack transaction log
      await supabase.from("paystack_transactions").upsert(
        {
          reference,
          order_id: orderId,
          customer_phone: customerPhone,
          customer_name: customerName,
          customer_email: customerEmail,
          amount_kobo: amountKobo,
          amount_naira: amountNaira,
          currency: "NGN",
          channel,
          status: "success",
          payment_mode: paymentMode,
          partner_id: partnerId,
          partner_name: partnerName,
          subaccount_code: subaccountCode,
          odiya_share_kobo: adminSplitKobo,
          partner_net_kobo: partnerSplitKobo,
          paid_at: data?.paid_at ?? new Date().toISOString(),
          verified_by: "paystack_webhook_hmac_sha512",
        },
        { onConflict: "reference" },
      );

      // 6. Lock Funds in Escrow (`in_escrow_awaiting_delivery`)
      const lockNote = `Payment Confirmed via Paystack (${channel}) • ₦${amountNaira.toLocaleString("en-NG")} Locked in Escrow (1-Hr Post-Delivery Hold) • Ref ${reference}`;
      await supabase.from("escrow_transactions").upsert(
        {
          id: `ESCTX-${orderId}`,
          order_id: orderId,
          customer_id: customerId || "guest",
          customer_phone: customerPhone,
          partner_id: partnerId,
          partner_name: partnerName,
          subaccount_code: subaccountCode,
          paystack_reference: reference,
          payment_mode: paymentMode,
          amount_kobo: amountKobo,
          expected_exact_amount_kobo: expectedKobo > 0 ? expectedKobo : amountKobo,
          paid_amount_kobo: amountKobo,
          payment_status: "PAID_EXACT",
          admin_split_kobo: adminSplitKobo,
          partner_split_kobo: partnerSplitKobo,
          partner_splits_json: partnerSplitsJson,
          currency: "NGN",
          escrow_status: "in_escrow_awaiting_delivery",
          escrow_release_mode: "HELD",
          delivery_otp_hash: deliveryOtpHash,
          dispute_flag: false,
          note: lockNote,
        },
        { onConflict: "order_id" },
      );

      await supabase
        .from("shipment_batches")
        .update({ paystack_delivery_pin_hash: deliveryOtpHash })
        .eq("order_id", orderId);

      // Sync legacy `escrow_ledger` for backwards-compatible dashboards
      const nowMs = Date.now();
      await supabase.from("escrow_ledger").upsert(
        {
          id: `ESC-${orderId}`,
          order_id: orderId,
          customer_id: customerId || "guest",
          customer_phone: customerPhone,
          partner_id: partnerId,
          partner_name: partnerName,
          gross_amount: amountNaira,
          platform_fee_amount: adminSplitKobo / 100,
          vendor_payout_amount: partnerSplitKobo / 100,
          partner_splits_json: partnerSplitsJson,
          payment_reference: reference,
          status: "HELD",
          held_at: nowMs,
          release_after_at: 0,
          note: lockNote,
        },
        { onConflict: "order_id" },
      );

      const existingUpdates = String(existingOrder?.status_updates_json ?? "").trim();
      const timelineEntry = `CONFIRMED|${nowMs}|${lockNote}`;
      const nextUpdates = existingUpdates
        ? (existingUpdates.includes(reference) ? existingUpdates : `${existingUpdates};${timelineEntry}`)
        : timelineEntry;

      await supabase
        .from("orders")
        .update({
          status: "CONFIRMED",
          payment_reference: reference,
          payment_tier: "paystack",
          payment_provider: "paystack",
          payment_status: "paid",
          cashless_state: "in_escrow_awaiting_delivery",
          delivery_otp_hash: deliveryOtpHash,
          escrow_status: "HELD",
          escrow_amount: amountNaira,
          verification_note: lockNote,
          status_updates_json: nextUpdates,
        })
        .eq("order_id", orderId);

      // 7. Atomically decrement product stock once
      try {
        await supabase.rpc("decrement_stock_for_paid_order", {
          p_order_id: orderId,
          p_reference: reference,
        });
      } catch {
        // Non-fatal stock decrement notice
      }

      // 8. Record Audit Log & Immutable Paystack Audit Ledger
      await supabase.from("audit_logs").insert({
        id: `AUD-PAY-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
        order_id: orderId,
        actor_role: "PAYSTACK_WEBHOOK",
        actor_id: "paystack",
        action: "PAYMENT_CONFIRMED_LOCKED_IN_ESCROW",
        details_json: {
          reference,
          channel,
          payment_mode: paymentMode,
          amount_kobo: amountKobo,
          admin_split_kobo: adminSplitKobo,
          partner_split_kobo: partnerSplitKobo,
        },
      });
      await supabase.from("paystack_audit_logs").insert({
        id: `PSAUD-PAY-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
        order_id: orderId,
        reference,
        partner_id: partnerId,
        event_type: "CHARGE_SUCCESS_ESCROW_HELD",
        actor_role: "PAYSTACK_WEBHOOK",
        expected_amount_kobo: expectedKobo > 0 ? expectedKobo : amountKobo,
        paid_amount_kobo: amountKobo,
        payload_json: { channel, payment_mode: paymentMode, admin_split_kobo: adminSplitKobo, partner_split_kobo: partnerSplitKobo },
      });

      // 9. Send 2FA Delivery OTP & Escrow Lock Notification via Realtime Push + WhatsApp/SMS
      const adminPhone = Deno.env.get("ADMIN_WHATSAPP_NUMBER")?.trim() || "";
      const formattedAmt = `₦${Math.round(amountNaira).toLocaleString("en-NG")}`;

      await Promise.all([
        publishSupabaseInstantPush(supabase, supabaseUrl, serviceRoleKey, {
          id: `pay_ok_${orderId}`,
          targetCustomerId: customerId,
          targetPhone: customerPhone,
          targetEmail: customerEmail,
          audience: "CUSTOMER",
          category: "PAYMENT",
          title: `Payment Confirmed — Locked in Escrow (${orderId})`,
          body: `${formattedAmt} (${channel}) locked in Escrow. Your 4-digit Delivery OTP is ${deliveryOtpPlain}. Share it ONLY when the rider hands over your package to start your 1-hour inspection countdown.`,
          referenceId: orderId,
          dedupKey: `pay_ok_${orderId}`,
        }),
        notifyWithWhatsAppAndSmsFallback(
          customerPhone,
          `Shoppapp: ${formattedAmt} confirmed for Order ${orderId} (Ref: ${reference}) and locked in Escrow. Your 4-digit Delivery OTP is ${deliveryOtpPlain}. Give this code ONLY to your rider upon arrival to start your 1-hour unboxing & inspection window.`,
        ),
        adminPhone
          ? notifyWithWhatsAppAndSmsFallback(
            adminPhone,
            `SHOPPAPP ESCROW LOCKED: Order ${orderId} paid ${formattedAmt} via Paystack (${channel}). Split -> Admin ₦${Math.round(adminSplitKobo / 100).toLocaleString("en-NG")} / Partner ₦${Math.round(partnerSplitKobo / 100).toLocaleString("en-NG")}.`,
          )
          : Promise.resolve(),
      ]);

      return new Response(
        JSON.stringify({
          received: true,
          escrow_status: "in_escrow_awaiting_delivery",
          order_id: orderId,
          reference,
        }),
        { status: 200, headers: { "Content-Type": "application/json" } },
      );
    }

    if (eventName === "charge.failed" && orderId) {
      await supabase
        .from("orders")
        .update({
          payment_status: "failed",
          cashless_state: "unpaid",
          verification_note: `Paystack attempt failed (${channel}) • Ref ${reference}. Retry cashless transfer or card/USSD.`,
        })
        .eq("order_id", orderId);

      await supabase.from("audit_logs").insert({
        id: `AUD-FAIL-${Date.now()}`,
        order_id: orderId,
        actor_role: "PAYSTACK_WEBHOOK",
        actor_id: "paystack",
        action: "PAYMENT_ATTEMPT_FAILED",
        details_json: { reference, channel },
      });
    }

    return new Response(JSON.stringify({ received: true, event: eventName, reference, order_id: orderId }), {
      status: 200,
      headers: { "Content-Type": "application/json" },
    });
  } catch (err) {
    return new Response(
      JSON.stringify({ error: err instanceof Error ? err.message : "Webhook processing failure" }),
      { status: 500, headers: { "Content-Type": "application/json" } },
    );
  }
});
