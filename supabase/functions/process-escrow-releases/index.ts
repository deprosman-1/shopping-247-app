// Supabase Edge Function: process-escrow-releases
// Deploy: supabase functions deploy process-escrow-releases --no-verify-jwt
// Required Secrets: PAYSTACK_SECRET_KEY, SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY
// Recommended Secrets: ADMIN_ACTION_PIN, ADMIN_PAYSTACK_RECIPIENT_CODE, CRON_SECRET

import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type, x-cron-secret",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

function jsonResp(payload: unknown, status = 200): Response {
  return new Response(JSON.stringify(payload), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

async function initiatePaystackTransfer(
  paystackSecret: string,
  amountKobo: number,
  recipientCode: string,
  reference: string,
  reason: string,
): Promise<{ ok: boolean; transferRef: string; status: string; message: string }> {
  if (amountKobo < 100 || !recipientCode) {
    return { ok: true, transferRef: `SETTLED-LEDGER-${reference}`, status: "success", message: "Zero transfer or internal ledger allocation" };
  }
  const res = await fetch("https://api.paystack.co/transfer", {
    method: "POST",
    headers: {
      Authorization: `Bearer ${paystackSecret}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      source: "balance",
      amount: amountKobo,
      recipient: recipientCode,
      reference,
      reason,
      currency: "NGN",
    }),
  });
  const json = await res.json();
  const data = json?.data ?? {};
  const ok = Boolean(res.ok && json?.status);
  return {
    ok,
    transferRef: String(data.transfer_code ?? data.reference ?? reference),
    status: ok ? (String(data.status ?? "success").toLowerCase() === "pending" ? "queued" : "success") : "failed",
    message: String(json?.message ?? (ok ? "Transfer initiated" : "Transfer failed")),
  };
}

async function releaseSingleEscrowOrder(
  supabase: ReturnType<typeof createClient>,
  paystackSecret: string,
  adminRecipientCode: string,
  tx: Record<string, unknown>,
  triggerSource: "cron" | "buyer_early_release" | "admin_force_release",
  actorId: string,
): Promise<{ ok: boolean; orderId: string; message: string }> {
  const orderId = String(tx.order_id ?? "");
  const currentStatus = String(tx.escrow_status ?? "");
  const disputeFlag = Boolean(tx.dispute_flag);

  if (disputeFlag || currentStatus === "disputed_hold") {
    return { ok: false, orderId, message: "Blocked: active customer dispute freeze (disputed_hold)." };
  }
  if (currentStatus === "released") {
    return { ok: true, orderId, message: "Already released." };
  }
  if (currentStatus !== "in_escrow_1hr_inspection") {
    return { ok: false, orderId, message: `Order is in ${currentStatus}, not in_escrow_1hr_inspection.` };
  }

  const totalKobo = Math.max(0, Math.round(Number(tx.amount_kobo ?? 0)));
  const partnerSplitKobo = Math.max(0, Math.min(totalKobo, Math.round(Number(tx.partner_split_kobo ?? 0))));
  const adminSplitKobo = Math.max(0, totalKobo - partnerSplitKobo);
  const partnerId = String(tx.partner_id ?? "").trim();
  const subaccountCode = String(tx.subaccount_code ?? "").trim();

  let partnerRecipientCode = "";
  if (partnerId) {
    const { data: rule } = await supabase
      .from("partner_subaccounts")
      .select("recipient_code")
      .eq("partner_id", partnerId)
      .maybeSingle();
    partnerRecipientCode = String(rule?.recipient_code ?? "").trim();
  }

  const nowIso = new Date().toISOString();
  const releaseMode = triggerSource === "buyer_early_release"
    ? "RELEASED_CUSTOMER"
    : triggerSource === "admin_force_release"
      ? "RELEASED_ADMIN"
      : "AUTO_RELEASED_PAYSTACK";
  const { error: updateErr } = await supabase
    .from("escrow_transactions")
    .update({
      escrow_status: "released",
      escrow_release_mode: releaseMode,
      released_at: nowIso,
      note: `Released (${releaseMode}) via ${triggerSource} • Admin (Shoppapp) ₦${Math.round(adminSplitKobo / 100)} / Partner ₦${Math.round(partnerSplitKobo / 100)}`,
    })
    .eq("order_id", orderId)
    .in("escrow_status", ["in_escrow_1hr_inspection", "INSPECTION_ACTIVE"])
    .eq("dispute_flag", false);

  if (updateErr) {
    return { ok: false, orderId, message: updateErr.message };
  }

  // Execute Idempotent Admin & Partner Split Payouts uniformly via Paystack Transfers
  if (adminSplitKobo > 0) {
    const adminPayoutKey = `${orderId}::ADMIN`;
    const { data: existingAdminPayout } = await supabase
      .from("escrow_payouts")
      .select("id")
      .eq("payout_key", adminPayoutKey)
      .maybeSingle();

    if (!existingAdminPayout) {
      const xfer = await initiatePaystackTransfer(
        paystackSecret,
        adminSplitKobo,
        adminRecipientCode,
        `ADM-${orderId}`,
        `Shoppapp Admin Settlement (${orderId})`,
      );
      await supabase.from("escrow_payouts").insert({
        id: `PAY-${orderId}-ADM`,
        payout_key: adminPayoutKey,
        order_id: orderId,
        recipient_type: "ADMIN",
        partner_id: "",
        recipient_code: adminRecipientCode || "PRIMARY_BALANCE",
        subaccount_code: "",
        amount_kobo: adminSplitKobo,
        paystack_transfer_ref: xfer.transferRef,
        status: xfer.status,
        trigger_source: triggerSource,
      });
    }
  }

  let parsedSplits: Array<Record<string, unknown>> = [];
  try {
    const rawSplits = tx.partner_splits_json;
    if (typeof rawSplits === "string" && rawSplits.trim().startsWith("[")) {
      parsedSplits = JSON.parse(rawSplits);
    } else if (Array.isArray(rawSplits)) {
      parsedSplits = rawSplits as Array<Record<string, unknown>>;
    }
  } catch {
    parsedSplits = [];
  }

  if (parsedSplits.length > 0) {
    for (const split of parsedSplits) {
      const splitPartnerId = String(split?.partner_id ?? split?.partnerId ?? "").trim();
      if (!splitPartnerId) continue;
      const splitPartnerName = String(split?.partner_name ?? split?.partnerName ?? splitPartnerId).trim();
      const splitSubacct = String(split?.subaccount_code ?? split?.subaccountCode ?? "").trim();
      const splitKobo = Math.max(0, Math.round(Number(split?.partner_net_amount ?? split?.partnerNetAmount ?? 0) * 100));
      if (splitKobo <= 0) continue;

      const partnerPayoutKey = `${orderId}::PARTNER::${splitPartnerId}`;
      const { data: existingPartnerPayout } = await supabase
        .from("escrow_payouts")
        .select("id")
        .eq("payout_key", partnerPayoutKey)
        .maybeSingle();

      if (!existingPartnerPayout) {
        const { data: pRule } = await supabase
          .from("partner_subaccounts")
          .select("recipient_code")
          .eq("partner_id", splitPartnerId)
          .maybeSingle();
        const pRecipientCode = String(pRule?.recipient_code ?? "").trim();

        const xfer = await initiatePaystackTransfer(
          paystackSecret,
          splitKobo,
          pRecipientCode,
          `PRT-${orderId}-${splitPartnerId}`.slice(0, 48),
          `Shoppapp Partner Split Payout (${splitPartnerName} • ${orderId})`,
        );
        await supabase.from("escrow_payouts").insert({
          id: `PAY-${orderId}-PRT-${splitPartnerId}`,
          payout_key: partnerPayoutKey,
          order_id: orderId,
          recipient_type: "PARTNER",
          partner_id: splitPartnerId,
          partner_name: splitPartnerName,
          recipient_code: pRecipientCode,
          subaccount_code: splitSubacct,
          amount_kobo: splitKobo,
          paystack_transfer_ref: xfer.transferRef,
          status: xfer.status,
          trigger_source: triggerSource,
        });
      }
    }
  } else if (partnerSplitKobo > 0) {
    const partnerPayoutKey = `${orderId}::PARTNER::${partnerId || "DEFAULT"}`;
    const { data: existingPartnerPayout } = await supabase
      .from("escrow_payouts")
      .select("id")
      .eq("payout_key", partnerPayoutKey)
      .maybeSingle();

    if (!existingPartnerPayout) {
      const xfer = await initiatePaystackTransfer(
        paystackSecret,
        partnerSplitKobo,
        partnerRecipientCode,
        `PRT-${orderId}`,
        `Shoppapp Partner Split Payout (${partnerId || orderId})`,
      );
      await supabase.from("escrow_payouts").insert({
        id: `PAY-${orderId}-PRT`,
        payout_key: partnerPayoutKey,
        order_id: orderId,
        recipient_type: "PARTNER",
        partner_id: partnerId,
        partner_name: String(tx.partner_name ?? partnerId).trim(),
        recipient_code: partnerRecipientCode,
        subaccount_code: subaccountCode,
        amount_kobo: partnerSplitKobo,
        paystack_transfer_ref: xfer.transferRef,
        status: xfer.status,
        trigger_source: triggerSource,
      });
    }
  }

  const nowMs = Date.now();
  await supabase
    .from("escrow_ledger")
    .update({ status: "RELEASED", released_at: nowMs, note: `Split Payout Released (${triggerSource})` })
    .eq("order_id", orderId);

  await supabase
    .from("orders")
    .update({
      cashless_state: "released",
      escrow_status: "RELEASED",
      buyer_confirmed_delivery_at: nowMs,
      verification_note: `Escrow Released (${triggerSource}) • Paystack Split Settled`,
    })
    .eq("order_id", orderId);

  await supabase.from("audit_logs").insert({
    id: `AUD-REL-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
    order_id: orderId,
    partner_id: partnerId,
    actor_role: triggerSource === "admin_force_release" ? "ADMIN" : triggerSource === "buyer_early_release" ? "CUSTOMER" : "PG_CRON",
    actor_id: actorId,
    action: "ESCROW_SPLIT_RELEASED",
    before_state: `Escrow: ${currentStatus}`,
    after_state: `Escrow: released (${releaseMode})`,
    details_json: {
      trigger_source: triggerSource,
      release_mode: releaseMode,
      admin_split_kobo: adminSplitKobo,
      partner_split_kobo: partnerSplitKobo,
      partner_id: partnerId,
      subaccount_code: subaccountCode,
    },
  });
  await supabase.from("paystack_audit_logs").insert({
    id: `PSAUD-REL-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
    order_id: orderId,
    reference: String(tx.paystack_reference ?? ""),
    partner_id: partnerId,
    event_type: releaseMode,
    actor_role: triggerSource === "admin_force_release" ? "ADMIN" : triggerSource === "buyer_early_release" ? "CUSTOMER" : "PG_CRON",
    expected_amount_kobo: totalKobo,
    paid_amount_kobo: totalKobo,
    payload_json: { trigger_source: triggerSource, admin_split_kobo: adminSplitKobo, partner_split_kobo: partnerSplitKobo },
  });

  return { ok: true, orderId, message: `Escrow released (${releaseMode}) & split payout executed (${triggerSource}).` };
}

async function runMonthlyHostingSweep(
  supabase: ReturnType<typeof createClient>,
  paystackSecret: string,
  adminRecipientCode: string,
  targetPartnerId: string,
  actorId: string,
): Promise<{ status: boolean; paidCount: number; lockedCount: number; results: Array<Record<string, unknown>> }> {
  const billingMonth = new Date().toISOString().slice(0, 7);
  let query = supabase.from("partner_mous").select("*").eq("is_signed", true);
  if (targetPartnerId) {
    query = query.eq("partner_id", targetPartnerId);
  }
  const { data: partners, error: queryErr } = await query;
  if (queryErr) {
    throw new Error(queryErr.message);
  }

  let paidCount = 0;
  let lockedCount = 0;
  const results: Array<Record<string, unknown>> = [];

  for (const p of partners ?? []) {
    const pid = String(p.partner_id ?? "").trim();
    if (!pid) continue;

    const minResidual = Math.max(100000, Number(p.minimum_residual_balance_naira ?? 100000));
    const hostingFee = Math.max(0, Number(p.monthly_hosting_fee_naira ?? 0));
    const residualBefore = Number(p.residual_balance_naira ?? 0);
    const verifiedOfficialBank = Boolean(p.is_official_business_account_verified);
    const feeKobo = Math.round(hostingFee * 100);

    if (verifiedOfficialBank && residualBefore >= (minResidual + hostingFee)) {
      const txRef = `HST-${billingMonth}-${pid}`;
      const xfer = await initiatePaystackTransfer(
        paystackSecret,
        feeKobo,
        adminRecipientCode,
        txRef,
        `1st-of-Month Hosting Fee Debit (${pid} • ${billingMonth})`,
      );

      if (xfer.ok) {
        const residualAfter = residualBefore - hostingFee;
        const nowIso = new Date().toISOString();
        await supabase
          .from("partner_mous")
          .update({
            residual_balance_naira: residualAfter,
            hosting_fee_status: "PAID",
            last_hosting_debit_at: nowIso,
            last_hosting_debit_ref: xfer.transferRef,
            is_catalog_locked: false,
            catalog_lock_reason: "",
            updated_at: nowIso,
          })
          .eq("partner_id", pid);

        await supabase
          .from("partner_subaccounts")
          .update({
            residual_balance_naira: residualAfter,
            hosting_fee_status: "PAID",
            is_catalog_locked: false,
            catalog_lock_reason: "",
            updated_at: nowIso,
          })
          .eq("partner_id", pid);

        await supabase.from("partner_products").update({ is_catalog_locked: false }).eq("partner_id", pid);
        await supabase.from("products").update({ is_catalog_locked: false }).eq("partner_id", pid);

        await supabase.from("partner_hosting_debits").insert({
          id: `HDB-${Date.now()}-${pid}`.slice(0, 48),
          partner_id: pid,
          billing_month: billingMonth,
          hosting_fee_naira: hostingFee,
          residual_before_naira: residualBefore,
          residual_after_naira: residualAfter,
          status: "PAID",
          paystack_transfer_ref: xfer.transferRef,
          note: "1st-of-Month Paystack Monthly Hosting Fee transferred to Admin Official Account.",
        });

        await supabase.from("audit_logs").insert({
          id: `AUD-HST-${Date.now()}-${pid}`.slice(0, 48),
          order_id: txRef,
          partner_id: pid,
          actor_role: "PG_CRON",
          actor_id: actorId,
          action: "HOSTING_FEE_AUTO_DEBIT_PAID",
          before_state: `Residual ₦${residualBefore} | Locked ${Boolean(p.is_catalog_locked)}`,
          after_state: `Residual ₦${residualAfter} | PAID | Unlocked`,
          details_json: { billing_month: billingMonth, hosting_fee_naira: hostingFee, transfer_ref: xfer.transferRef },
        });

        paidCount += 1;
        results.push({ partner_id: pid, status: "PAID", transfer_ref: xfer.transferRef, residual_after: residualAfter });
        continue;
      }
    }

    // Insufficient residual balance below ₦100,000 + fee or Paystack debit failure -> Lock Catalog immediately
    const nowIso = new Date().toISOString();
    const lockReason = "CATALOG LOCKED — HOSTING FEE UNPAID";
    await supabase
      .from("partner_mous")
      .update({
        hosting_fee_status: "UNPAID",
        is_catalog_locked: true,
        catalog_lock_reason: lockReason,
        updated_at: nowIso,
      })
      .eq("partner_id", pid);

    await supabase
      .from("partner_subaccounts")
      .update({
        hosting_fee_status: "UNPAID",
        is_catalog_locked: true,
        catalog_lock_reason: lockReason,
        updated_at: nowIso,
      })
      .eq("partner_id", pid);

    await supabase.from("partner_products").update({ is_catalog_locked: true }).eq("partner_id", pid);
    await supabase.from("products").update({ is_catalog_locked: true }).eq("partner_id", pid);

    await supabase.from("partner_hosting_debits").insert({
      id: `HDB-LOCK-${Date.now()}-${pid}`.slice(0, 48),
      partner_id: pid,
      billing_month: billingMonth,
      hosting_fee_naira: hostingFee,
      residual_before_naira: residualBefore,
      residual_after_naira: residualBefore,
      status: "UNPAID_CATALOG_LOCKED",
      paystack_transfer_ref: "",
      note: `${lockReason} (Minimum required: ₦${minResidual + hostingFee})`,
    });

    await supabase.from("audit_logs").insert({
      id: `AUD-LOCK-${Date.now()}-${pid}`.slice(0, 48),
      order_id: billingMonth,
      partner_id: pid,
      actor_role: "PG_CRON",
      actor_id: actorId,
      action: "CATALOG_LOCKED_HOSTING_UNPAID",
      before_state: `Residual ₦${residualBefore} | Locked ${Boolean(p.is_catalog_locked)}`,
      after_state: lockReason,
      details_json: { billing_month: billingMonth, hosting_fee_naira: hostingFee, residual_before_naira: residualBefore },
    });

    lockedCount += 1;
    results.push({ partner_id: pid, status: "UNPAID_CATALOG_LOCKED", reason: lockReason });
  }

  return { status: true, paidCount, lockedCount, results };
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return jsonResp({ status: false, message: "Method not allowed" }, 405);

  const paystackSecret = Deno.env.get("PAYSTACK_SECRET_KEY")?.trim();
  const supabaseUrl = Deno.env.get("SUPABASE_URL")?.trim();
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")?.trim();
  const adminRecipientCode = Deno.env.get("ADMIN_PAYSTACK_RECIPIENT_CODE")?.trim() || "";
  const configuredAdminPin = Deno.env.get("ADMIN_ACTION_PIN")?.trim() || "";
  const cronSecret = Deno.env.get("CRON_SECRET")?.trim() || "";

  if (!paystackSecret || !supabaseUrl || !serviceRoleKey) {
    return jsonResp({ status: false, message: "Missing Paystack or Supabase service configuration." }, 500);
  }

  const supabase = createClient(supabaseUrl, serviceRoleKey);

  try {
    const body = await req.json();
    const action = String(body.action ?? "cron_auto_release").trim().toLowerCase();
    const orderId = String(body.order_id ?? "").trim();
    const targetPartnerId = String(body.target_partner_id ?? "").trim();
    const actorId = String(body.actor_id ?? "system").trim();

    if (action === "cron_auto_release") {
      const reqCronSecret = req.headers.get("x-cron-secret")?.trim() || "";
      if (cronSecret && reqCronSecret !== cronSecret) {
        return jsonResp({ status: false, message: "Unauthorized cron invocation." }, 401);
      }

      const { data: dueRows, error: dueErr } = await supabase.rpc("find_due_1hr_escrow_releases", { p_limit: 50 });
      if (dueErr) return jsonResp({ status: false, message: dueErr.message }, 500);

      let overduePickupFlagged = 0;
      try {
        const { data: overdueData } = await supabase.rpc("flag_overdue_pickup_batches");
        overduePickupFlagged = Number(overdueData ?? 0);
      } catch {
        // Non-fatal pickup deadline sweep
      }

      const results = [];
      for (const tx of dueRows ?? []) {
        results.push(await releaseSingleEscrowOrder(supabase, paystackSecret, adminRecipientCode, tx, "cron", actorId || "pg_cron_1min"));
      }
      const releasedCount = results.filter((r) => r.ok).length;
      return jsonResp({
        status: true,
        action,
        processed: results.length,
        released_count: releasedCount,
        overdue_pickup_flagged: overduePickupFlagged,
        results,
        message: `1-min cron evaluated ${results.length} due escrow order(s); released ${releasedCount}; flagged ${overduePickupFlagged} overdue pickup batch(es).`,
      });
    }

    if (action === "monthly_hosting_sweep") {
      const reqCronSecret = req.headers.get("x-cron-secret")?.trim() || "";
      if (cronSecret && !targetPartnerId && reqCronSecret !== cronSecret) {
        return jsonResp({ status: false, message: "Unauthorized monthly hosting sweep invocation." }, 401);
      }
      const sweep = await runMonthlyHostingSweep(supabase, paystackSecret, adminRecipientCode, targetPartnerId, actorId);
      return jsonResp({
        status: true,
        action,
        paid_count: sweep.paidCount,
        locked_count: sweep.lockedCount,
        results: sweep.results,
        message: `Monthly hosting fee sweep complete: ${sweep.paidCount} paid & active, ${sweep.lockedCount} catalog(s) locked.`,
      });
    }

    if (!orderId) {
      return jsonResp({ status: false, message: "order_id is required for single-order release." }, 400);
    }

    if (action === "admin_force_release") {
      const providedPin = String(body.admin_pin ?? "").trim();
      if (configuredAdminPin && providedPin !== configuredAdminPin) {
        await supabase.from("audit_logs").insert({
          id: `AUD-PINFAIL-${Date.now()}`,
          order_id: orderId,
          actor_role: "ADMIN",
          actor_id: actorId,
          action: "ADMIN_FORCE_RELEASE_PIN_DENIED",
          details_json: { reason: "invalid_pin" },
        });
        return jsonResp({ status: false, message: "Invalid Admin Action PIN." }, 403);
      }
    } else if (action !== "buyer_early_release") {
      return jsonResp({ status: false, message: `Unsupported release action: ${action}` }, 400);
    }

    const { data: tx } = await supabase
      .from("escrow_transactions")
      .select("*")
      .eq("order_id", orderId)
      .maybeSingle();

    if (!tx) {
      return jsonResp({ status: false, message: `Escrow record not found for order ${orderId}.` }, 404);
    }

    const triggerSource = action === "admin_force_release" ? "admin_force_release" : "buyer_early_release";
    const result = await releaseSingleEscrowOrder(supabase, paystackSecret, adminRecipientCode, tx, triggerSource, actorId);
    return jsonResp({ status: result.ok, order_id: orderId, message: result.message }, result.ok ? 200 : 409);
  } catch (err) {
    return jsonResp(
      { status: false, message: err instanceof Error ? err.message : "Escrow release failed" },
      500,
    );
  }
});
