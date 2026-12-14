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
    const action = String(body.action ?? "freeze_dispute").trim().toLowerCase();
    const orderId = String(body.order_id ?? "").trim();
    const faultCategory = String(body.fault_category ?? "").trim();
    const reason = String(body.reason ?? "").trim();
    const photoUrl = String(body.photo_url ?? "").trim();
    const actorId = String(body.actor_id ?? "customer").trim();

    if (!orderId) return jsonResp({ status: false, message: "order_id is required." }, 400);

    const { data: tx } = await supabase
      .from("escrow_transactions")
      .select("*")
      .eq("order_id", orderId)
      .maybeSingle();

    if (!tx) return jsonResp({ status: false, message: `Escrow record not found for order ${orderId}.` }, 404);

    if (action === "freeze_dispute") {
      if (tx.escrow_status !== "in_escrow_1hr_inspection") {
        return jsonResp(
          { status: false, message: `Dispute freeze is only permitted during in_escrow_1hr_inspection (current: ${tx.escrow_status}).` },
          409,
        );
      }

      if (tx.escrow_expires_at && new Date(tx.escrow_expires_at).getTime() <= Date.now()) {
        return jsonResp(
          { status: false, message: "The 1-hour inspection window has already expired; escrow cannot be frozen." },
          409,
        );
      }

      if (!faultCategory || !photoUrl) {
        return jsonResp(
          { status: false, message: "Both fault_category and unboxing photo_url are required to freeze escrow." },
          400,
        );
      }

      const freezeNote = `DISPUTED HOLD (${faultCategory}) — Frozen during 1-hr inspection${reason ? `: ${reason}` : ""}`;
      await supabase
        .from("escrow_transactions")
        .update({
          escrow_status: "disputed_hold",
          escrow_release_mode: "FROZEN_DISPUTE",
          dispute_flag: true,
          dispute_category: faultCategory,
          dispute_photo_url: photoUrl,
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
          fault_category: faultCategory,
          reason,
          evidence_urls: photoUrl ? [photoUrl] : [],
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
        actor_role: "CUSTOMER",
        actor_id: actorId,
        action: "DISPUTE_FREEZE_1HR_ESCROW",
        details_json: { fault_category: faultCategory, reason, photo_url: photoUrl },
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
        payload_json: { fault_category: faultCategory, reason, photo_url: photoUrl },
      });

      return jsonResp({
        status: true,
        order_id: orderId,
        escrow_status: "disputed_hold",
        message: "Dispute registered — 1-hour escrow countdown frozen and split payouts blocked.",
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
      const paymentMode = String(tx.payment_mode ?? "").trim().toUpperCase();
      const isConventionalTransfer =
        paymentMode === "ONLINE_ADMIN_CONVENTIONAL_OPAY_MONIEPOINT" ||
        paystackRef.startsWith("CONV-");

      if ((!paystackRef && !isConventionalTransfer) || amountKobo < 100) {
        return jsonResp({ status: false, message: "Missing verified Paystack transaction reference for refund." }, 400);
      }

      let refundRef = "";
      if (isConventionalTransfer) {
        refundRef = `CONV-RF-${orderId}-${Date.now()}`;
        const customerId = String(tx.customer_id ?? "").trim();
        if (customerId && customerId !== "guest") {
          try {
            await supabase.rpc("credit_wallet_refund", {
              p_customer_id: customerId,
              p_order_id: orderId,
              p_amount: amountKobo / 100,
              p_ref: refundRef,
              p_note: reason || `Conventional transfer dispute refund (${orderId})`,
            });
          } catch {
            // Non-fatal wallet fallback if buyer chooses Admin manual bank reversal
          }
        }
      } else {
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
            customer_note: reason || `Refund after return pickup (${orderId})`,
            merchant_note: `Disputed 1-hr escrow refund (${faultCategory || tx.dispute_category || "dispute"})`,
          }),
        });
        const refundJson = await refundRes.json();
        if (!refundRes.ok || !refundJson?.status) {
          return jsonResp(
            { status: false, message: refundJson?.message || "Paystack Refund API rejected request." },
            refundRes.ok ? 422 : refundRes.status,
          );
        }

        refundRef = String(refundJson?.data?.id ?? refundJson?.data?.transaction?.reference ?? `RF-${paystackRef}`);
      }

      const nowIso = new Date().toISOString();
      const nowMs = Date.now();
      const refundNote = isConventionalTransfer
        ? `Admin Conventional / Wallet Refund Issued (${refundRef}) • ₦${Math.round(amountKobo / 100).toLocaleString("en-NG")}`
        : `Paystack Cashless Refund Issued (${refundRef}) • ₦${Math.round(amountKobo / 100).toLocaleString("en-NG")}`;

      await supabase
        .from("escrow_transactions")
        .update({
          escrow_status: "refunded",
          payment_status: "REFUNDED",
          escrow_release_mode: "REFUNDED",
          refunded_at: nowIso,
          note: refundNote,
        })
        .eq("order_id", orderId);

      await supabase
        .from("disputes")
        .update({ refund_status: "REFUNDED", resolved_at: nowIso })
        .eq("order_id", orderId);

      await supabase
        .from("escrow_ledger")
        .update({ status: "REFUNDED", refunded_at: nowMs, note: refundNote })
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
        actor_role: "ADMIN",
        actor_id: actorId,
        action: "PAYSTACK_CASHLESS_REFUND_EXECUTED",
        details_json: { paystack_reference: paystackRef, refund_reference: refundRef, amount_kobo: amountKobo },
      });
      await supabase.from("paystack_audit_logs").insert({
        id: `PSAUD-REF-${Date.now()}`,
        order_id: orderId,
        reference: paystackRef,
        partner_id: String(tx.partner_id ?? ""),
        event_type: "PAYSTACK_REFUND_EXECUTED",
        actor_role: "ADMIN",
        expected_amount_kobo: amountKobo,
        paid_amount_kobo: amountKobo,
        payload_json: { refund_reference: refundRef },
      });

      return jsonResp({
        status: true,
        order_id: orderId,
        refund_reference: refundRef,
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
