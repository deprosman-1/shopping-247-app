// Supabase Edge Function: initiate-escrow-refund
// Deploy: supabase functions deploy initiate-escrow-refund --no-verify-jwt
// Required Secrets: PAYSTACK_SECRET_KEY, SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY

import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

function jsonResp(payload: unknown, status = 200): Response {
  return new Response(JSON.stringify(payload), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return jsonResp({ status: false, message: "Method not allowed" }, 405);

  const paystackSecret = Deno.env.get("PAYSTACK_SECRET_KEY")?.trim();
  const supabaseUrl = Deno.env.get("SUPABASE_URL")?.trim();
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")?.trim();

  if (!paystackSecret || !supabaseUrl || !serviceRoleKey) {
    return jsonResp({ status: false, message: "Missing Paystack or Supabase service configuration." }, 500);
  }

  const supabase = createClient(supabaseUrl, serviceRoleKey);

  try {
    const body = await req.json();
    const rawAction = String(body.action ?? "freeze_dispute").trim().toLowerCase();
    const action = rawAction === "submit_refund_claim" ? "freeze_dispute" : rawAction;
    const orderId = String(body.order_id ?? "").trim();
    const faultCategory = String(body.fault_category ?? "").trim();
    const reason = String(body.reason ?? "").trim();
    const photoUrl = String(body.photo_url ?? "").trim();
    const mediaType = String(body.media_type ?? "IMAGE").trim().toUpperCase();
    const refundChoice = String(body.refund_choice ?? "DIRECT_ACCOUNT_CREDIT").trim().toUpperCase();
    const bankName = String(body.customer_bank_name ?? body.bank_name ?? "").trim();
    const accountNumber = String(body.customer_account_number ?? body.account_number ?? "").trim();
    const accountName = String(body.customer_account_name ?? body.account_name ?? "").trim();
    const selectedReasons: string[] = Array.isArray(body.selected_reasons)
      ? body.selected_reasons.map((item: unknown) => String(item ?? "").trim()).filter(Boolean)
      : (faultCategory ? [faultCategory] : []);
    const actorId = String(body.actor_id ?? "customer").trim();

    if (!orderId) return jsonResp({ status: false, message: "order_id is required." }, 400);

    const { data: tx } = await supabase
      .from("escrow_transactions")
      .select("*")
      .eq("order_id", orderId)
      .maybeSingle();

    if (!tx) return jsonResp({ status: false, message: `Escrow record not found for order ${orderId}.` }, 404);

    if (action === "freeze_dispute") {
      if (tx.escrow_status === "released") {
        return jsonResp(
          { status: false, message: "Escrow split payout was already released before refund claim submission." },
          409,
        );
      }
      if (tx.escrow_status === "refunded") {
        return jsonResp(
          { status: true, order_id: orderId, escrow_status: "refunded", message: "Order is already refunded." },
          200,
        );
      }
      if (!faultCategory && selectedReasons.length === 0) {
        return jsonResp(
          { status: false, message: "At least one fault reason is required to freeze Paystack escrow." },
          400,
        );
      }

      const categoryLabel = faultCategory || selectedReasons.join(", ");
      const slaExpiresAtIso = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000).toISOString();
      const beforeState = `Escrow: ${String(tx.escrow_status)} | Mode: ${String(tx.escrow_release_mode ?? "HELD")}`;
      const afterState = `Escrow: disputed_hold | 30-Day SLA Until: ${slaExpiresAtIso.slice(0, 10)}`;
      const freezeNote =
        `DISPUTED HOLD (${categoryLabel}) — Paystack escrow frozen beyond 1-hr release window • ` +
        `30-Day SLA until ${slaExpiresAtIso.slice(0, 10)} • Choice: ${refundChoice}` +
        (reason ? ` • ${reason}` : "");

      await supabase
        .from("escrow_transactions")
        .update({
          escrow_status: "disputed_hold",
          escrow_release_mode: "FROZEN_DISPUTE",
          dispute_flag: true,
          dispute_category: categoryLabel,
          dispute_photo_url: photoUrl,
          dispute_sla_expires_at: slaExpiresAtIso,
          refund_choice: refundChoice,
          note: freezeNote,
        })
        .eq("order_id", orderId);

      await supabase.from("disputes").upsert(
        {
          id: `DSP-${orderId}`,
          order_id: orderId,
          batch_id: String(tx.batch_id ?? ""),
          customer_id: String(tx.customer_id ?? ""),
          partner_id: String(tx.partner_id ?? ""),
          fault_category: categoryLabel,
          selected_reasons: selectedReasons.length > 0 ? selectedReasons : [categoryLabel],
          reason,
          evidence_urls: photoUrl ? [photoUrl] : [],
          proof_media_type: mediaType || "IMAGE",
          refund_choice: refundChoice,
          customer_bank_name: bankName,
          customer_account_number: accountNumber,
          customer_account_name: accountName,
          sla_expires_at: slaExpiresAtIso,
          refund_status: "OPEN_FROZEN",
        },
        { onConflict: "id" },
      );

      await supabase
        .from("escrow_ledger")
        .update({ status: "DISPUTED", note: freezeNote })
        .eq("order_id", orderId);

      await supabase
        .from("orders")
        .update({
          cashless_state: "disputed_hold",
          escrow_status: "DISPUTED",
          dispute_flag: true,
          verification_note: freezeNote,
        })
        .eq("order_id", orderId);

      await supabase.from("audit_logs").insert({
        id: `AUD-DISP-${Date.now()}`,
        order_id: orderId,
        partner_id: String(tx.partner_id ?? ""),
        actor_role: "CUSTOMER",
        actor_id: actorId,
        action: "DISPUTE_FREEZE_30DAY_ESCROW",
        before_state: beforeState,
        after_state: afterState,
        details_json: {
          fault_category: categoryLabel,
          selected_reasons: selectedReasons,
          refund_choice: refundChoice,
          media_type: mediaType,
          sla_expires_at: slaExpiresAtIso,
          bank_name: bankName,
          account_number_last4: accountNumber.slice(-4),
          reason,
          photo_url: photoUrl,
        },
      });
      await supabase.from("paystack_audit_logs").insert({
        id: `PSAUD-DISP-${Date.now()}`,
        order_id: orderId,
        reference: String(tx.paystack_reference ?? ""),
        partner_id: String(tx.partner_id ?? ""),
        event_type: "DISPUTE_FROZEN_ESCROW",
        actor_role: "CUSTOMER",
        expected_amount_kobo: Number(tx.amount_kobo ?? 0),
        paid_amount_kobo: Number(tx.amount_kobo ?? 0),
        payload_json: {
          fault_category: categoryLabel,
          refund_choice: refundChoice,
          sla_expires_at: slaExpiresAtIso,
        },
      });

      return jsonResp({
        status: true,
        order_id: orderId,
        escrow_status: "disputed_hold",
        sla_expires_at: slaExpiresAtIso,
        message: "Dispute registered — Paystack escrow frozen beyond 1-hr window with 30-day resolution SLA.",
      });
    }

    if (action === "execute_refund") {
      if (tx.escrow_status === "refunded") {
        return jsonResp({ status: true, order_id: orderId, message: "Order already refunded." });
      }
      if (tx.escrow_status === "released") {
        return jsonResp({ status: false, message: "Cannot refund: escrow split payout has already been released." }, 409);
      }

      const paystackRef = String(tx.paystack_reference ?? "").trim();
      const amountKobo = Math.max(0, Math.round(Number(tx.amount_kobo ?? 0)));

      if (!paystackRef || amountKobo < 100) {
        return jsonResp({ status: false, message: "Missing verified Paystack transaction reference for refund." }, 400);
      }

      // Customer-First Refund Settlement Execution:
      // Always execute the refund / transfer to Customer's account FIRST (even if Customer checked "Reuse money").
      const refundRes = await fetch("https://api.paystack.co/refund", {
        method: "POST",
        headers: {
          Authorization: `Bearer ${paystackSecret}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          transaction: paystackRef,
          amount: amountKobo,
          currency: "NGN",
          customer_note:
            reason ||
            `Customer-first escrow refund settled (${orderId}).` +
              (refundChoice === "REUSE_AFTER_CUSTOMER_CREDIT"
                ? " Released to customer account first; available for optional reorder."
                : ""),
          merchant_note: `Disputed escrow refund (${faultCategory || tx.dispute_category || "dispute"}) • Admin & Partner splits forfeited`,
        }),
      });
      const refundJson = await refundRes.json();
      if (!refundRes.ok || !refundJson?.status) {
        return jsonResp(
          { status: false, message: refundJson?.message || "Paystack Refund API rejected request." },
          refundRes.ok ? 422 : refundRes.status,
        );
      }

      const refundRef = String(refundJson?.data?.id ?? refundJson?.data?.transaction?.reference ?? `RF-CUSTFIRST-${paystackRef}`);
      const nowIso = new Date().toISOString();
      const nowMs = Date.now();
      const beforeState = `Escrow: ${String(tx.escrow_status)} | Frozen: ₦${Math.round(amountKobo / 100)}`;
      const afterState = `Settled Customer FIRST (${refundRef}) | Admin & Partner Commissions Forfeited (₦0)`;
      const refundNote =
        `Customer-First Paystack Escrow Refund Settled (${refundRef}) • ₦${Math.round(amountKobo / 100).toLocaleString("en-NG")} • ` +
        `Admin & Partner split commissions forfeited.`;

      await supabase
        .from("escrow_transactions")
        .update({
          escrow_status: "refunded",
          payment_status: "REFUNDED",
          escrow_release_mode: "REFUNDED",
          refunded_at: nowIso,
          customer_first_payout_ref: refundRef,
          customer_first_settled_at: nowIso,
          admin_commission_forfeited: true,
          partner_commission_forfeited: true,
          admin_split_kobo: 0,
          partner_split_kobo: 0,
          note: refundNote,
        })
        .eq("order_id", orderId);

      await supabase
        .from("disputes")
        .update({
          refund_status: "REFUNDED",
          resolved_at: nowIso,
          customer_first_payout_ref: refundRef,
          customer_first_settled_at: nowIso,
          admin_commission_forfeited: true,
          partner_commission_forfeited: true,
        })
        .eq("order_id", orderId);

      await supabase
        .from("escrow_ledger")
        .update({
          status: "REFUNDED",
          platform_fee_amount: 0,
          vendor_payout_amount: 0,
          refunded_at: nowMs,
          note: refundNote,
        })
        .eq("order_id", orderId);

      await supabase
        .from("orders")
        .update({
          status: "CANCELLED",
          payment_status: "refunded",
          cashless_state: "refunded",
          escrow_status: "REFUNDED",
          verification_note: refundNote,
        })
        .eq("order_id", orderId);

      await supabase.from("audit_logs").insert({
        id: `AUD-REF-${Date.now()}`,
        order_id: orderId,
        partner_id: String(tx.partner_id ?? ""),
        actor_role: "ADMIN",
        actor_id: actorId,
        action: "PAYSTACK_CUSTOMER_FIRST_REFUND_EXECUTED",
        before_state: beforeState,
        after_state: afterState,
        details_json: {
          paystack_reference: paystackRef,
          customer_first_payout_ref: refundRef,
          amount_kobo: amountKobo,
          refund_choice: refundChoice || tx.refund_choice,
          admin_commission_forfeited: true,
          partner_commission_forfeited: true,
        },
      });
      await supabase.from("paystack_audit_logs").insert({
        id: `PSAUD-REF-${Date.now()}`,
        order_id: orderId,
        reference: paystackRef,
        partner_id: String(tx.partner_id ?? ""),
        event_type: "PAYSTACK_CUSTOMER_FIRST_REFUND",
        actor_role: "ADMIN",
        expected_amount_kobo: amountKobo,
        paid_amount_kobo: amountKobo,
        payload_json: {
          refund_reference: refundRef,
          admin_commission_forfeited: true,
          partner_commission_forfeited: true,
        },
      });

      return jsonResp({
        status: true,
        order_id: orderId,
        refund_reference: refundRef,
        customer_first_payout_ref: refundRef,
        admin_commission_forfeited: true,
        partner_commission_forfeited: true,
        message: refundNote,
      });
    }

    return jsonResp({ status: false, message: `Unsupported refund action: ${action}` }, 400);
  } catch (err) {
    return jsonResp(
      { status: false, message: err instanceof Error ? err.message : "Escrow dispute/refund failed" },
      500,
    );
  }
});
