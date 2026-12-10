// Supabase Edge Function: paystack-escrow
// Deploy: supabase functions deploy paystack-escrow --no-verify-jwt
// Handles buyer delivery confirmation escrow release, auto-expiry release, cancellation/return wallet refunds, and bank withdrawals.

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

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  const configuredAdminPin = Deno.env.get("ADMIN_ACTION_PIN")?.trim() || "";
  if (!supabaseUrl || !serviceRoleKey) {
    return new Response(
      JSON.stringify({ status: false, message: "Supabase credentials unavailable." }),
      { status: 500, headers: { ...corsHeaders, "Content-Type": "application/json" } },
    );
  }

  const supabase = createClient(supabaseUrl, serviceRoleKey);

  try {
    const body = await req.json();
    const action = String(body.action ?? "").trim().toLowerCase();
    const orderId = String(body.order_id ?? "").trim();
    const customerId = String(body.customer_id ?? "").trim();
    const nowMs = Date.now();

    if (action === "notify_admin_conventional_transfer") {
      if (!orderId) {
        return new Response(
          JSON.stringify({ status: false, message: "order_id is required." }),
          { status: 400, headers: { ...corsHeaders, "Content-Type": "application/json" } },
        );
      }
      const channelUsed = String(body.reason ?? body.channel_label ?? "OPay / Moniepoint").trim();
      const nowIso = new Date(nowMs).toISOString();

      const { error: notifyOrdErr } = await supabase
        .from("orders")
        .update({
          conventional_transfer_channel: channelUsed,
          conventional_transfer_notified_at: nowIso,
        })
        .eq("order_id", orderId);
      if (notifyOrdErr) {
        await supabase
          .from("orders")
          .update({ cashless_payment_mode: "ONLINE_ADMIN_CONVENTIONAL_OPAY_MONIEPOINT" })
          .eq("order_id", orderId);
      }

      await supabase.from("audit_logs").insert({
        id: `AUD-CONVSENT-${nowMs}-${Math.random().toString(36).slice(2, 6)}`,
        order_id: orderId,
        actor_role: "CUSTOMER",
        actor_id: customerId || "buyer",
        action: "CUSTOMER_SENT_CONVENTIONAL_TRANSFER_ALERT",
        details_json: { channel_used: channelUsed, notified_at: nowIso },
      });

      await supabase.from("customer_notifications").upsert(
        {
          id: `conv_sent_${orderId}_${Math.floor(nowMs / 10000)}`,
          audience: "ADMIN",
          category: "PAYMENT",
          title: `OPay/Moniepoint Transfer Alert (${orderId})`,
          body: `Customer reported sending transfer via ${channelUsed} to Shoppapp Conventional Bank. Verify alert to lock 1-Hr Escrow.`,
          reference_id: orderId,
          dedup_key: `conv_sent_${orderId}_${Math.floor(nowMs / 10000)}`,
          created_at: nowMs,
        },
        { onConflict: "id" },
      );

      return new Response(
        JSON.stringify({
          status: true,
          action,
          order_id: orderId,
          message: `Admin alerted for ${channelUsed} transfer on ${orderId}.`,
        }),
        { status: 200, headers: { ...corsHeaders, "Content-Type": "application/json" } },
      );
    }

    if (action === "confirm_admin_conventional_escrow") {
      if (!orderId) {
        return new Response(
          JSON.stringify({ status: false, message: "order_id is required." }),
          { status: 400, headers: { ...corsHeaders, "Content-Type": "application/json" } },
        );
      }
      const providedPin = String(body.admin_pin ?? "").trim();
      const actorId = String(body.actor_id ?? "admin_pin").trim() || "admin_pin";
      if (!providedPin || (configuredAdminPin && providedPin !== configuredAdminPin)) {
        await supabase.from("audit_logs").insert({
          id: `AUD-CONVPINDENY-${nowMs}`,
          order_id: orderId,
          actor_role: "ADMIN",
          actor_id: actorId,
          action: "ADMIN_CONVENTIONAL_PIN_REJECTED",
          details_json: { reason: "invalid_or_missing_pin" },
        });
        return new Response(
          JSON.stringify({ status: false, message: "Invalid Admin Confirmation PIN." }),
          { status: 403, headers: { ...corsHeaders, "Content-Type": "application/json" } },
        );
      }

      const { data: existingOrder } = await supabase
        .from("orders")
        .select("*")
        .eq("order_id", orderId)
        .maybeSingle();

      const { data: existingEscrow } = await supabase
        .from("escrow_transactions")
        .select("*")
        .eq("order_id", orderId)
        .maybeSingle();

      const currentStatus = String(existingEscrow?.escrow_status ?? existingOrder?.cashless_state ?? "");
      if (
        currentStatus === "in_escrow_awaiting_delivery" ||
        currentStatus === "in_escrow_1hr_inspection" ||
        currentStatus === "released"
      ) {
        return new Response(
          JSON.stringify({
            status: true,
            already_locked: true,
            escrow_status: currentStatus,
            order_id: orderId,
            message: `Order ${orderId} is already locked in Escrow (${currentStatus}).`,
          }),
          { status: 200, headers: { ...corsHeaders, "Content-Type": "application/json" } },
        );
      }

      const channelLabel = String(
        body.reason ?? body.channel_label ?? "OPay / Moniepoint -> Shoppapp Conventional Bank",
      ).trim();
      const orderTotalNaira = Number(existingOrder?.total_amount ?? body.amount_naira ?? 0);
      const amountKobo = Math.max(
        100,
        Math.round(Number(existingEscrow?.amount_kobo ?? Math.round(orderTotalNaira * 100))),
      );
      const amountNaira = amountKobo / 100;
      const partnerSplitKobo = Math.max(
        0,
        Math.min(
          amountKobo,
          Math.round(
            Number(
              existingEscrow?.partner_split_kobo ??
                Math.round(Number(existingOrder?.partner_net_payout ?? 0) * 100),
            ),
          ),
        ),
      );
      const adminSplitKobo = Math.max(0, amountKobo - partnerSplitKobo);

      const clientOtpHash = String(body.delivery_otp_hash ?? "").trim();
      const serverOtpPlain = clientOtpHash ? "" : generateFourDigitOtp();
      const otpHash = clientOtpHash || (await sha256Hex(`${orderId}::${serverOtpPlain}`));
      const cleanRef = String(
        existingOrder?.payment_reference ?? existingEscrow?.paystack_reference ?? `CONV-${orderId}`,
      ).trim() || `CONV-${orderId}`;
      const lockNote = `Admin Verified Conventional Credit (${channelLabel}) • Ref ${cleanRef} • Locked in 1-Hr Post-Delivery Escrow`;

      const { error: rpcErr } = await supabase.rpc("lock_admin_conventional_escrow", {
        p_order_id: orderId,
        p_amount_kobo: amountKobo,
        p_partner_split_kobo: partnerSplitKobo,
        p_channel_label: channelLabel,
        p_delivery_otp_hash: otpHash,
        p_admin_id: actorId,
      });

      if (rpcErr) {
        await supabase.from("escrow_transactions").upsert(
          {
            id: `ESCTX-${orderId}`,
            order_id: orderId,
            customer_id: String(existingOrder?.customer_id ?? customerId ?? "guest"),
            customer_phone: String(existingOrder?.customer_phone ?? ""),
            partner_id: String(existingOrder?.partner_id ?? ""),
            partner_name: String(existingOrder?.partner_name ?? ""),
            paystack_reference: cleanRef,
            payment_mode: "ONLINE_ADMIN_CONVENTIONAL_OPAY_MONIEPOINT",
            amount_kobo: amountKobo,
            admin_split_kobo: adminSplitKobo,
            partner_split_kobo: partnerSplitKobo,
            currency: "NGN",
            escrow_status: "in_escrow_awaiting_delivery",
            delivery_otp_hash: otpHash,
            dispute_flag: false,
            note: lockNote,
          },
          { onConflict: "order_id" },
        );
      }

      await supabase
        .from("orders")
        .update({
          status: "CONFIRMED",
          payment_reference: cleanRef,
          payment_tier: "admin_conventional",
          payment_provider: "shoppapp_conventional",
          payment_status: "paid",
          cashless_state: "in_escrow_awaiting_delivery",
          cashless_payment_mode: "ONLINE_ADMIN_CONVENTIONAL_OPAY_MONIEPOINT",
          delivery_otp_hash: otpHash,
          escrow_status: "HELD",
          escrow_amount: amountNaira,
          escrow_release_at: 0,
          verification_note: lockNote,
        })
        .eq("order_id", orderId);

      await supabase.from("escrow_ledger").upsert(
        {
          id: `ESC-${orderId}`,
          order_id: orderId,
          customer_id: String(existingOrder?.customer_id ?? customerId ?? "guest"),
          customer_phone: String(existingOrder?.customer_phone ?? ""),
          partner_id: String(existingOrder?.partner_id ?? ""),
          partner_name: String(existingOrder?.partner_name ?? "Shoppapp"),
          gross_amount: amountNaira,
          platform_fee_amount: adminSplitKobo / 100,
          vendor_payout_amount: partnerSplitKobo / 100,
          payment_reference: cleanRef,
          status: "HELD",
          held_at: nowMs,
          release_after_at: 0,
          note: lockNote,
        },
        { onConflict: "order_id" },
      );

      try {
        await supabase.rpc("decrement_stock_for_paid_order", {
          p_order_id: orderId,
          p_reference: cleanRef,
        });
      } catch {
        // Non-fatal stock decrement
      }

      await supabase.from("customer_notifications").upsert(
        {
          id: `conv_otp_${orderId}`,
          target_customer_id: String(existingOrder?.customer_id ?? customerId ?? ""),
          target_phone: String(existingOrder?.customer_phone ?? ""),
          target_email: String(existingOrder?.customer_email ?? ""),
          audience: "CUSTOMER",
          category: "PAYMENT",
          title: `Transfer Confirmed — 1-Hr Escrow Locked (${orderId})`,
          body: serverOtpPlain
            ? `Your ${channelLabel} payment is locked in Escrow. Delivery OTP: ${serverOtpPlain}.`
            : `Your ${channelLabel} payment is verified and locked in 1-Hour Post-Delivery Escrow.`,
          reference_id: orderId,
          dedup_key: `conv_otp_${orderId}`,
          created_at: nowMs,
        },
        { onConflict: "id" },
      );

      return new Response(
        JSON.stringify({
          status: true,
          action,
          order_id: orderId,
          reference: cleanRef,
          escrow_status: "in_escrow_awaiting_delivery",
          message: lockNote,
        }),
        { status: 200, headers: { ...corsHeaders, "Content-Type": "application/json" } },
      );
    }

    if (action === "confirm_delivery_release") {
      if (!orderId) {
        return new Response(
          JSON.stringify({ status: false, message: "order_id is required." }),
          { status: 400, headers: { ...corsHeaders, "Content-Type": "application/json" } },
        );
      }
      const reason = String(body.reason ?? "Buyer confirmed delivery — escrow released").trim();
      const { data: rpcRes, error: rpcErr } = await supabase.rpc("release_escrow_for_order", {
        p_order_id: orderId,
        p_reason: reason,
      });
      if (rpcErr) {
        return new Response(
          JSON.stringify({ status: false, message: rpcErr.message }),
          { status: 400, headers: { ...corsHeaders, "Content-Type": "application/json" } },
        );
      }
      return new Response(
        JSON.stringify({ status: true, action, data: rpcRes }),
        { status: 200, headers: { ...corsHeaders, "Content-Type": "application/json" } },
      );
    }

    if (action === "process_expiry_releases") {
      const { data: dueRows } = await supabase
        .from("escrow_ledger")
        .select("order_id")
        .eq("status", "HELD")
        .gt("release_after_at", 0)
        .lte("release_after_at", nowMs)
        .limit(50);

      let releasedCount = 0;
      for (const row of dueRows ?? []) {
        const oid = String(row.order_id ?? "");
        if (!oid) continue;
        const { data: relRes } = await supabase.rpc("release_escrow_for_order", {
          p_order_id: oid,
          p_reason: "Return window expired — automatic escrow release",
        });
        if (relRes?.ok) releasedCount += 1;
      }
      return new Response(
        JSON.stringify({ status: true, action, released_count: releasedCount }),
        { status: 200, headers: { ...corsHeaders, "Content-Type": "application/json" } },
      );
    }

    if (action === "refund_to_wallet") {
      const amountNaira = Number(body.amount_naira ?? 0);
      const reason = String(body.reason ?? "Cancelled / returned order refunded to wallet").trim();
      const ref = String(body.reference ?? `REFUND-${orderId}-${nowMs}`).trim();
      if (!customerId || !Number.isFinite(amountNaira) || amountNaira <= 0) {
        return new Response(
          JSON.stringify({ status: false, message: "Valid customer_id and amount_naira are required." }),
          { status: 400, headers: { ...corsHeaders, "Content-Type": "application/json" } },
        );
      }
      const { data: rpcRes, error: rpcErr } = await supabase.rpc("credit_wallet_refund", {
        p_customer_id: customerId,
        p_order_id: orderId,
        p_amount: amountNaira,
        p_ref: ref,
        p_note: reason,
      });
      if (rpcErr) {
        return new Response(
          JSON.stringify({ status: false, message: rpcErr.message }),
          { status: 400, headers: { ...corsHeaders, "Content-Type": "application/json" } },
        );
      }
      await supabase.from("customer_notifications").upsert(
        {
          id: `wallet_ref_${orderId || nowMs}`,
          target_customer_id: customerId,
          audience: "CUSTOMER",
          category: "WALLET",
          title: `Wallet Refund Credited (₦${Math.round(amountNaira).toLocaleString("en-NG")})`,
          body: `${reason}. Balance is ready to reuse at checkout or withdraw to your bank.`,
          reference_id: orderId || ref,
          dedup_key: `wallet_ref_${orderId || ref}`,
          created_at: nowMs,
        },
        { onConflict: "id" },
      );
      return new Response(
        JSON.stringify({ status: true, action, data: rpcRes }),
        { status: 200, headers: { ...corsHeaders, "Content-Type": "application/json" } },
      );
    }

    if (action === "request_bank_withdrawal") {
      const amountNaira = Number(body.amount_naira ?? 0);
      const bankName = String(body.bank_name ?? "").trim();
      const accountNumber = String(body.account_number ?? "").trim();
      const accountName = String(body.account_name ?? "").trim();
      if (!customerId || !Number.isFinite(amountNaira) || amountNaira < 100 || !bankName || accountNumber.length < 10) {
        return new Response(
          JSON.stringify({ status: false, message: "Enter valid amount (>= ₦100), bank name, and 10-digit account number." }),
          { status: 400, headers: { ...corsHeaders, "Content-Type": "application/json" } },
        );
      }
      const { data: wallet } = await supabase
        .from("user_wallets")
        .select("balance_naira")
        .eq("customer_id", customerId)
        .maybeSingle();
      const avail = Number(wallet?.balance_naira ?? 0);
      if (avail < amountNaira) {
        return new Response(
          JSON.stringify({ status: false, message: `Insufficient wallet balance (₦${avail.toLocaleString("en-NG")} available).` }),
          { status: 400, headers: { ...corsHeaders, "Content-Type": "application/json" } },
        );
      }
      const txId = `WDR-${nowMs}-${Math.random().toString(36).slice(2, 6).toUpperCase()}`;
      await supabase
        .from("user_wallets")
        .update({ balance_naira: avail - amountNaira, updated_at: nowMs })
        .eq("customer_id", customerId);

      await supabase.from("wallet_transactions").insert({
        id: txId,
        customer_id: customerId,
        order_id: "",
        type: "WITHDRAWAL_REQUEST",
        amount_naira: amountNaira,
        reference: txId,
        status: "PROCESSING",
        bank_name: bankName,
        account_number: accountNumber,
        account_name: accountName,
        note: `Bank withdrawal to ${bankName} • ${accountNumber} (${accountName})`,
        created_at: nowMs,
      });

      return new Response(
        JSON.stringify({
          status: true,
          action,
          reference: txId,
          remaining_balance: avail - amountNaira,
          message: `Withdrawal request ${txId} logged for ₦${Math.round(amountNaira).toLocaleString("en-NG")} to ${bankName} (${accountNumber}).`,
        }),
        { status: 200, headers: { ...corsHeaders, "Content-Type": "application/json" } },
      );
    }

    return new Response(
      JSON.stringify({ status: false, message: `Unsupported escrow action: ${action}` }),
      { status: 400, headers: { ...corsHeaders, "Content-Type": "application/json" } },
    );
  } catch (err) {
    return new Response(
      JSON.stringify({ status: false, message: err instanceof Error ? err.message : "Escrow endpoint failure" }),
      { status: 500, headers: { ...corsHeaders, "Content-Type": "application/json" } },
    );
  }
});
