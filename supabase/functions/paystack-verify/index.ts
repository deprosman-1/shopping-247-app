// Supabase Edge Function: paystack-verify
// Deploy: supabase functions deploy paystack-verify --no-verify-jwt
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
    const reference = String(body.reference ?? "").trim();
    if (!reference) {
      return new Response(
        JSON.stringify({ status: false, message: "Missing transaction reference." }),
        { status: 400, headers: { ...corsHeaders, "Content-Type": "application/json" } },
      );
    }

    const verifyRes = await fetch(
      `https://api.paystack.co/transaction/verify/${encodeURIComponent(reference)}`,
      {
        method: "GET",
        headers: {
          Authorization: `Bearer ${paystackSecret}`,
          "Content-Type": "application/json",
        },
      },
    );

    const verifyJson = await verifyRes.json();
    const txData = verifyJson?.data;
    const txStatus = String(txData?.status ?? "").toLowerCase();

    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");

    if (verifyRes.ok && txData && supabaseUrl && serviceRoleKey) {
      const supabase = createClient(supabaseUrl, serviceRoleKey);
      const amountKobo = Math.round(Number(txData.amount ?? 0));
      const rawMetaOrderId = String(
        txData.metadata?.parent_order_id ?? txData.metadata?.order_id ?? txData.metadata?.batch_order_id ?? "",
      ).trim();
      let orderId = rawMetaOrderId.replace(/-B\d+$/i, "").trim();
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
      const purpose = String(txData.metadata?.purpose ?? "ORDER_CHECKOUT").toUpperCase();
      const channel = String(txData.channel ?? "paystack");
      const splitMode = String(txData.metadata?.split_mode ?? "STANDARD");
      const partnerId = String(txData.metadata?.partner_id ?? "");
      const partnerName = String(txData.metadata?.partner_name ?? "");
      const subaccountCode = String(txData.subaccount?.subaccount_code ?? txData.metadata?.subaccount_code ?? "");
      const splitCode = String(txData.split?.split_code ?? txData.metadata?.split_code ?? "");
      const odiyaShareKobo = Math.round(Number(txData.metadata?.odiya_share_kobo ?? amountKobo));
      const odiyaCommissionKobo = Math.round(Number(txData.metadata?.odiya_commission_kobo ?? 0));
      const hostingFeeKobo = Math.round(Number(txData.metadata?.hosting_fee_kobo ?? 0));
      const partnerNetKobo = Math.round(Number(txData.metadata?.partner_net_kobo ?? 0));

      const txCustomerEmail = String(txData.metadata?.customer_email ?? txData.customer?.email ?? "");
      const txPaymentMode = String(txData.metadata?.payment_mode ?? "ALL_CHANNELS");
      const baseVerifyRow = {
        reference,
        order_id: orderId || reference,
        customer_phone: String(txData.metadata?.customer_phone ?? ""),
        customer_name: String(txData.metadata?.customer_name ?? ""),
        amount_kobo: amountKobo,
        amount_naira: amountKobo / 100,
        currency: String(txData.currency ?? "NGN"),
        channel,
        status: txStatus || "pending",
        split_mode: splitMode,
        partner_id: partnerId,
        partner_name: partnerName,
        subaccount_code: subaccountCode,
        split_code: splitCode,
        odiya_share_kobo: odiyaShareKobo,
        odiya_commission_kobo: odiyaCommissionKobo,
        hosting_fee_kobo: hostingFeeKobo,
        partner_net_kobo: partnerNetKobo,
        paid_at: txData.paid_at ?? (txStatus === "success" ? new Date().toISOString() : null),
        verified_by: "paystack_verify_edge",
      };
      const { error: verifyUpsertErr } = await supabase.from("paystack_transactions").upsert(
        { ...baseVerifyRow, customer_email: txCustomerEmail, payment_mode: txPaymentMode },
        { onConflict: "reference" },
      );
      if (verifyUpsertErr) {
        await supabase.from("paystack_transactions").upsert(baseVerifyRow, { onConflict: "reference" });
      }

      if (txStatus === "success" && orderId && purpose !== "PARTNER_HOSTING_FEE") {
        const nowMs = Date.now();
        const oneHourMs = 60 * 60 * 1000;
        const amountNaira = amountKobo / 100;
        const customerId = String(txData.metadata?.customer_id ?? "").trim();
        const customerPhone = String(txData.metadata?.customer_phone ?? txData.customer?.phone ?? "");

        const { data: existingOrder } = await supabase
          .from("orders")
          .select("payment_status, created_at, verification_note, cashless_state, delivery_otp_hash, partner_id, partner_name, total_amount")
          .eq("order_id", orderId)
          .maybeSingle();

        const { data: existingEscrow } = await supabase
          .from("escrow_transactions")
          .select("escrow_status, delivery_otp_hash, paystack_reference, admin_split_kobo, partner_split_kobo, partner_id, partner_name, subaccount_code")
          .eq("order_id", orderId)
          .maybeSingle();

        const existingPayStatus = String(existingOrder?.payment_status ?? "").toLowerCase();
        const createdAtMs = Number(existingOrder?.created_at ?? 0);
        const cureExpired = existingPayStatus === "failed" && createdAtMs > 0 && (nowMs - createdAtMs) > oneHourMs;
        if (cureExpired) {
          const declinedNote = `PAYMENT DECLINED — 1-hour network cure window expired for Ref ${reference}. Excluded from Escrow.`;
          await supabase
            .from("orders")
            .update({
              payment_status: "failed",
              escrow_status: "NONE",
              verification_note: declinedNote,
            })
            .eq("order_id", orderId);

          return new Response(
            JSON.stringify({
              status: false,
              declined_expired: true,
              message: declinedNote,
              data: txData,
            }),
            { status: 200, headers: { ...corsHeaders, "Content-Type": "application/json" } },
          );
        }

        const existingEscrowState = String(existingEscrow?.escrow_status ?? existingOrder?.cashless_state ?? "").trim();
        const alreadyAdvancedEscrow =
          existingEscrowState === "in_escrow_1hr_inspection" ||
          existingEscrowState === "released" ||
          existingEscrowState === "disputed_hold" ||
          existingEscrowState === "refunded";

        if (!alreadyAdvancedEscrow) {
          const existingOtpHash = String(existingEscrow?.delivery_otp_hash ?? existingOrder?.delivery_otp_hash ?? "").trim();
          const newOtpPlain = existingOtpHash ? "" : generateFourDigitOtp();
          const deliveryOtpHash = existingOtpHash || (await sha256Hex(`${orderId}::${newOtpPlain}`));
          const resolvedPartnerNetKobo = Math.max(
            0,
            Math.min(
              amountKobo,
              Math.round(Number(existingEscrow?.partner_split_kobo ?? partnerNetKobo ?? 0)),
            ),
          );
          const resolvedAdminSplitKobo = Math.max(0, amountKobo - resolvedPartnerNetKobo);

          const splitTag = resolvedPartnerNetKobo > 0
            ? ` • Split: Admin (Shoppapp) ₦${Math.round(resolvedAdminSplitKobo / 100).toLocaleString("en-NG")} / Partner ₦${Math.round(resolvedPartnerNetKobo / 100).toLocaleString("en-NG")}`
            : ` • Releases to Admin (Shoppapp) after 1-Hr inspection`;
          const verifyNote = `ORDER & PAYMENT CONFIRMED — Paystack verified (${channel}) • Ref ${reference}${splitTag} • Locked in 1-Hr Post-Delivery Escrow`;

          const { error: updateErr } = await supabase
            .from("orders")
            .update({
              status: "CONFIRMED",
              payment_reference: reference,
              verification_note: verifyNote,
              payment_tier: "paystack",
              payment_provider: "paystack",
              payment_status: "paid",
              cashless_state: "in_escrow_awaiting_delivery",
              delivery_otp_hash: deliveryOtpHash,
              escrow_status: "HELD",
              escrow_amount: amountNaira,
              escrow_release_at: 0,
            })
            .eq("order_id", orderId);

          if (updateErr) {
            await supabase
              .from("orders")
              .update({
                status: "CONFIRMED",
                payment_reference: reference,
                verification_note: verifyNote,
              })
              .eq("order_id", orderId);
          }

          // Lock verified buyer funds in `escrow_transactions` (awaiting 4-digit OTP -> 1-Hour Post-Delivery Hold)
          try {
            await supabase.from("escrow_transactions").upsert(
              {
                id: `ESCTX-${orderId}`,
                order_id: orderId,
                customer_id: customerId || customerPhone || "guest",
                customer_phone: customerPhone,
                partner_id: String(existingEscrow?.partner_id ?? partnerId ?? existingOrder?.partner_id ?? ""),
                partner_name: String(existingEscrow?.partner_name ?? partnerName ?? existingOrder?.partner_name ?? ""),
                subaccount_code: String(existingEscrow?.subaccount_code ?? subaccountCode ?? ""),
                paystack_reference: reference,
                payment_mode: txPaymentMode,
                amount_kobo: amountKobo,
                admin_split_kobo: resolvedAdminSplitKobo,
                partner_split_kobo: resolvedPartnerNetKobo,
                currency: "NGN",
                escrow_status: "in_escrow_awaiting_delivery",
                delivery_otp_hash: deliveryOtpHash,
                dispute_flag: false,
                note: verifyNote,
              },
              { onConflict: "order_id" },
            );
          } catch (esctxErr) {
            console.warn("Non-fatal escrow_transactions upsert error:", esctxErr);
          }

          // Save tokenized reusable card (NEVER stores raw card number or CVV)
          const auth = txData.authorization;
          const shouldSaveCard = txData.metadata?.save_card !== false;
          if (shouldSaveCard && channel === "card" && auth?.reusable && auth?.authorization_code && auth?.last4) {
            try {
              const sig = String(auth.signature ?? auth.authorization_code);
              const cardId = `CARD-${sig.replace(/[^A-Za-z0-9]/g, "").slice(0, 14)}`;
              await supabase.from("saved_payment_cards").upsert(
                {
                  id: cardId,
                  customer_id: customerId || customerPhone || txCustomerEmail,
                  customer_email: txCustomerEmail,
                  customer_phone: customerPhone,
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
            } catch (cardErr) {
              console.warn("Non-fatal saved_payment_cards upsert error:", cardErr);
            }
          }

          // Hold verified buyer funds in Escrow Ledger until 4-digit OTP delivery + 1-hour inspection window expires
          try {
            await supabase.from("escrow_ledger").upsert(
              {
                id: `ESC-${orderId}`,
                order_id: orderId,
                customer_id: customerId || customerPhone || "guest",
                customer_phone: customerPhone,
                partner_id: partnerId,
                partner_name: partnerName,
                gross_amount: amountNaira,
                platform_fee_amount: resolvedAdminSplitKobo / 100,
                vendor_payout_amount: resolvedPartnerNetKobo > 0 ? resolvedPartnerNetKobo / 100 : amountNaira,
                payment_reference: reference,
                status: "HELD",
                held_at: nowMs,
                release_after_at: 0,
                note: "Locked in Shoppapp Escrow upon Paystack verification • 1-Hr Post-Delivery Hold before release to Admin (Shoppapp)",
              },
              { onConflict: "order_id" },
            );
          } catch (escErr) {
            console.warn("Non-fatal escrow_ledger upsert error:", escErr);
          }

          try {
            await supabase.rpc("decrement_stock_for_paid_order", {
              p_order_id: orderId,
              p_reference: reference,
            });
          } catch (stockErr) {
            console.warn("Non-fatal stock decrement RPC notice:", stockErr);
          }

          // Emit Supabase Realtime confirmed notification (with 4-digit OTP when generated here)
          try {
            const otpText = newOtpPlain
              ? ` Your 4-digit Delivery OTP is ${newOtpPlain}. Share ONLY upon arrival to start your 1-hour inspection hold before release to Admin (Shoppapp).`
              : " Funds protected in 1-Hour Post-Delivery Escrow before release to Admin (Shoppapp).";
            await supabase.from("customer_notifications").upsert(
              {
                id: `pay_ok_${orderId}`,
                target_customer_id: customerId,
                target_phone: customerPhone,
                target_email: txCustomerEmail,
                audience: "CUSTOMER",
                category: "PAYMENT",
                title: `ORDER & PAYMENT CONFIRMED (${orderId})`,
                body: `Shoppapp escrow locked ₦${Math.round(amountNaira).toLocaleString("en-NG")} via Paystack (${channel}).${otpText}`,
                reference_id: orderId,
                dedup_key: `pay_ok_${orderId}`,
                created_at: nowMs,
              },
              { onConflict: "id" },
            );
          } catch {
            // Non-fatal notification insert
          }
        }
      } else if ((txStatus === "failed" || txStatus === "reversed") && orderId && purpose !== "PARTNER_HOSTING_FEE") {
        const failNote = `ORDER & PAYMENT FAILED — Paystack attempt ${txStatus} (${channel}) • Ref ${reference}. Please retry or use another gateway.`;
        const { data: existingFailRow } = await supabase
          .from("orders")
          .select("payment_status, payment_reference")
          .eq("order_id", orderId)
          .maybeSingle();
        if (existingFailRow?.payment_status !== "failed" || existingFailRow?.payment_reference !== reference) {
          await supabase
            .from("orders")
            .update({
              payment_status: "failed",
              payment_reference: reference,
              verification_note: failNote,
            })
            .eq("order_id", orderId);
        }
      }
    }

    return new Response(JSON.stringify(verifyJson), {
      status: verifyRes.status,
      headers: { ...corsHeaders, "Content-Type": "application/json" },
    });
  } catch (err) {
    return new Response(
      JSON.stringify({
        status: false,
        message: err instanceof Error ? err.message : "Failed to verify Paystack transaction",
      }),
      { status: 500, headers: { ...corsHeaders, "Content-Type": "application/json" } },
    );
  }
});
