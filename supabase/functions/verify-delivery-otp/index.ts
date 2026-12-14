// Supabase Edge Function: verify-delivery-otp
// Deploy: supabase functions deploy verify-delivery-otp --no-verify-jwt
// Required Secrets: SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY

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

async function sha256Hex(input: string): Promise<string> {
  const bytes = new TextEncoder().encode(input);
  const digest = await crypto.subtle.digest("SHA-256", bytes);
  return Array.from(new Uint8Array(digest))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return jsonResp({ status: false, message: "Method not allowed" }, 405);

  const supabaseUrl = Deno.env.get("SUPABASE_URL")?.trim();
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")?.trim();
  if (!supabaseUrl || !serviceRoleKey) {
    return jsonResp({ status: false, message: "Supabase service credentials unavailable." }, 500);
  }

  const supabase = createClient(supabaseUrl, serviceRoleKey);

  try {
    const body = await req.json();
    const orderId = String(body.order_id ?? "").trim();
    const rawOtp = String(body.otp ?? "").replace(/\D/g, "").slice(0, 4);
    const gpsCoords = String(body.gps_coords ?? "").trim();
    const riderId = String(body.rider_id ?? body.officer_id ?? "dispatch_rider").trim();
    const rawActorRole = String(body.actor_role ?? "RIDER").trim().toUpperCase();
    const actorRole = rawActorRole === "STATION_OFFICER" ? "STATION_OFFICER" : "RIDER";

    if (!orderId || rawOtp.length !== 4) {
      return jsonResp({ status: false, message: "Valid order_id and 4-digit delivery OTP are required." }, 400);
    }

    const { data: tx } = await supabase
      .from("escrow_transactions")
      .select("*")
      .eq("order_id", orderId)
      .maybeSingle();

    if (!tx) {
      return jsonResp({ status: false, message: `Order ${orderId} escrow record not found.` }, 404);
    }

    if (tx.escrow_status === "unpaid") {
      return jsonResp(
        { status: false, message: "Order is still UNPAID. Customer must complete cashless transfer/QR payment first." },
        409,
      );
    }

    if (tx.escrow_status === "in_escrow_1hr_inspection") {
      return jsonResp({
        status: true,
        already_verified: true,
        escrow_expires_at: tx.escrow_expires_at,
        message: "Delivery OTP already verified — 1-hour inspection window is active.",
      });
    }

    if (tx.escrow_status !== "in_escrow_awaiting_delivery") {
      return jsonResp(
        { status: false, message: `Order is currently ${tx.escrow_status} and cannot accept OTP verification.` },
        409,
      );
    }

    const candidateHash = await sha256Hex(`${orderId}::${rawOtp}`);
    if (!tx.delivery_otp_hash || candidateHash !== String(tx.delivery_otp_hash)) {
      await supabase.from("audit_logs").insert({
        id: `AUD-OTPF-${Date.now()}`,
        order_id: orderId,
        actor_role: "RIDER",
        actor_id: riderId,
        action: "DELIVERY_OTP_REJECTED",
        details_json: { gps_coords: gpsCoords },
      });
      return jsonResp({ status: false, message: "Incorrect 4-digit delivery OTP." }, 403);
    }

    const nowMs = Date.now();
    const oneHourMs = 60 * 60 * 1000;
    const deliveredIso = new Date(nowMs).toISOString();
    const expiresMs = nowMs + oneHourMs;
    const expiresIso = new Date(expiresMs).toISOString();

    await supabase
      .from("escrow_transactions")
      .update({
        escrow_status: "in_escrow_1hr_inspection",
        escrow_release_mode: "INSPECTION_ACTIVE",
        delivered_at: deliveredIso,
        handover_verified_at: deliveredIso,
        otp_verified_at: deliveredIso,
        otp_gps_coords: gpsCoords,
        rider_id: riderId,
        escrow_expires_at: expiresIso,
        escrow_release_due_at: expiresIso,
        note: `2FA OTP verified by ${actorRole} (${riderId})${gpsCoords ? ` (${gpsCoords})` : ""} • 60-min Buyer Inspection Active`,
      })
      .eq("order_id", orderId);

    await supabase
      .from("shipment_batches")
      .update({
        handover_verified_at: deliveredIso,
        batch_status: "HANDED_OVER",
      })
      .eq("order_id", orderId);

    await supabase
      .from("escrow_ledger")
      .update({
        status: "DELIVERY_CONFIRMED",
        release_after_at: expiresMs,
        note: "Delivery OTP verified — 1-hour buyer unboxing & inspection timer running",
      })
      .eq("order_id", orderId);

    await supabase
      .from("orders")
      .update({
        status: "DELIVERED",
        cashless_state: "in_escrow_1hr_inspection",
        escrow_status: "DELIVERY_CONFIRMED",
        delivered_at: deliveredIso,
        otp_verified_at: deliveredIso,
        escrow_expires_at: expiresIso,
        escrow_release_at: expiresMs,
        verification_note: `Delivery OTP verified • 1-Hour Unboxing & Inspection Timer started (ends ${expiresIso})`,
      })
      .eq("order_id", orderId);

    await supabase.from("audit_logs").insert({
      id: `AUD-OTP-${Date.now()}`,
      order_id: orderId,
      actor_role: actorRole,
      actor_id: riderId,
      action: "DELIVERY_OTP_VERIFIED_1HR_ESCROW_STARTED",
      details_json: { gps_coords: gpsCoords, delivered_at: deliveredIso, escrow_expires_at: expiresIso },
    });
    await supabase.from("paystack_audit_logs").insert({
      id: `PSAUD-OTP-${Date.now()}`,
      order_id: orderId,
      reference: String(tx.paystack_reference ?? ""),
      partner_id: String(tx.partner_id ?? ""),
      event_type: "DELIVERY_PIN_VERIFIED_INSPECTION_STARTED",
      actor_role: actorRole,
      expected_amount_kobo: Number(tx.amount_kobo ?? 0),
      paid_amount_kobo: Number(tx.amount_kobo ?? 0),
      payload_json: { rider_id: riderId, gps_coords: gpsCoords, escrow_release_due_at: expiresIso },
    });

    await supabase.from("customer_notifications").upsert(
      {
        id: `otp_ok_${orderId}`,
        target_customer_id: String(tx.customer_id ?? ""),
        target_phone: String(tx.customer_phone ?? ""),
        audience: "CUSTOMER",
        category: "ESCROW",
        title: `1-Hour Inspection Started (${orderId})`,
        body: "Delivery OTP verified! You now have 60 minutes to unbox and test your item, or release funds immediately.",
        reference_id: orderId,
        dedup_key: `otp_ok_${orderId}`,
        created_at: nowMs,
      },
      { onConflict: "id" },
    );

    return jsonResp({
      status: true,
      order_id: orderId,
      escrow_status: "in_escrow_1hr_inspection",
      delivered_at: deliveredIso,
      escrow_expires_at: expiresIso,
      message: "Delivery OTP verified. 60-minute inspection escrow timer started.",
    });
  } catch (err) {
    return jsonResp(
      { status: false, message: err instanceof Error ? err.message : "Failed to verify delivery OTP" },
      500,
    );
  }
});
