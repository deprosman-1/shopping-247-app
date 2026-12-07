// Supabase Edge Function: paystack-verify
// Deploy: supabase functions deploy paystack-verify --no-verify-jwt
// Secret required: supabase secrets set PAYSTACK_SECRET_KEY=sk_live_your_secret_key

import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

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
        const oneDayMs = 24 * 60 * 60 * 1000;
        const oneHourMs = 60 * 60 * 1000;
        const releaseAt = nowMs + oneDayMs;
        const amountNaira = amountKobo / 100;
        const customerId = String(txData.metadata?.customer_id ?? "").trim();
        const customerPhone = String(txData.metadata?.customer_phone ?? txData.customer?.phone ?? "");

        const { data: existingOrder } = await supabase
          .from("orders")
          .select("payment_status, created_at, verification_note")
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

        const splitTag = partnerNetKobo > 0
          ? ` • Split: Shoppapp ₦${Math.round(odiyaShareKobo / 100).toLocaleString("en-NG")} / Partner ₦${Math.round(partnerNetKobo / 100).toLocaleString("en-NG")}`
          : "";
        const verifyNote = `ORDER & PAYMENT CONFIRMED — Paystack verified (${channel}) • Ref ${reference}${splitTag} • Held in 24h Escrow`;
        const { error: updateErr } = await supabase
          .from("orders")
          .update({
            status: "CONFIRMED",
            payment_reference: reference,
            verification_note: verifyNote,
            payment_tier: "paystack",
            payment_provider: "paystack",
            payment_status: "paid",
            escrow_status: "HELD",
            escrow_amount: amountNaira,
            escrow_release_at: releaseAt,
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

        // Hold verified buyer funds in Escrow Ledger until buyer confirms delivery or return window expires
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
              platform_fee_amount: odiyaShareKobo / 100,
              vendor_payout_amount: partnerNetKobo > 0 ? partnerNetKobo / 100 : amountNaira,
              payment_reference: reference,
              status: "HELD",
              held_at: nowMs,
              release_after_at: releaseAt,
              note: "Locked in Shoppapp Escrow upon Paystack verification for 24h protection",
            },
            { onConflict: "order_id" },
          );
          if (customerId) {
            const { data: w } = await supabase
              .from("user_wallets")
              .select("locked_escrow_naira, balance_naira")
              .eq("customer_id", customerId)
              .maybeSingle();
            await supabase.from("user_wallets").upsert(
              {
                customer_id: customerId,
                customer_email: txCustomerEmail,
                customer_phone: customerPhone,
                balance_naira: Number(w?.balance_naira ?? 0),
                locked_escrow_naira: Number(w?.locked_escrow_naira ?? 0) + amountNaira,
                updated_at: nowMs,
              },
              { onConflict: "customer_id" },
            );
          }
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

        // Emit Supabase Realtime confirmed notification
        try {
          await supabase.from("customer_notifications").upsert(
            {
              id: `pay_ok_${orderId}`,
              target_customer_id: customerId,
              target_phone: customerPhone,
              target_email: txCustomerEmail,
              audience: "CUSTOMER",
              category: "PAYMENT",
              title: `ORDER & PAYMENT CONFIRMED (${orderId})`,
              body: `Shoppapp account credited ₦${Math.round(amountNaira).toLocaleString("en-NG")} via Paystack (${channel}). Funds protected in 24h Escrow before release.`,
              reference_id: orderId,
              dedup_key: `pay_ok_${orderId}`,
              created_at: nowMs,
            },
            { onConflict: "id" },
          );
        } catch {
          // Non-fatal notification insert
        }
      } else if ((txStatus === "failed" || txStatus === "reversed") && orderId && purpose !== "PARTNER_HOSTING_FEE") {
        const failNote = `ORDER & PAYMENT FAILED — Paystack attempt ${txStatus} (${channel}) • Ref ${reference}. Please retry or use another gateway.`;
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
