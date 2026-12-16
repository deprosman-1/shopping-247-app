// Supabase Edge Function: paystack-escrow
// Deploy: supabase functions deploy paystack-escrow --no-verify-jwt
// Handles buyer delivery confirmation escrow release, auto-expiry release, cancellation/return wallet refunds, and bank withdrawals.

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

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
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
