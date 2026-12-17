// Supabase Edge Function: paystack-subaccount
// Deploy: supabase functions deploy paystack-subaccount --no-verify-jwt
// Secret required: supabase secrets set PAYSTACK_SECRET_KEY=sk_live_your_secret_key

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

const CONVENTIONAL_NG_BANK_CODES = new Set([
  "044", "058", "011", "057", "033", "070", "035", "221",
  "232", "076", "032", "214", "050", "082", "101", "215",
  "068", "063", "023", "301", "030", "100", "102", "103", "104"
]);

function looksLikeBusinessAccountName(accountName: string, businessName: string): boolean {
  const upperAcc = accountName.toUpperCase();
  const corporateMarkers = [
    "LIMITED", "LTD", "PLC", "ENTERPRISE", "ENTERPRISES", "VENTURES",
    "NIG", "NIGERIA", "GLOBAL", "STORES", "STORE", "BOUTIQUE",
    "COLLECTIONS", "TRADING", "PARTNERS", "INDUSTRIES", "CONCEPT",
    "CONCEPTS", "SHOP", "SERVICES", "GROUP", "INC", "LLC", "LLP",
    "CONSULT", "LOGISTICS", "SUPPLIES", "HOLDINGS", "SOLUTIONS", "CO"
  ];
  if (corporateMarkers.some((m) => new RegExp(`\\b${m}\\b`, "i").test(upperAcc))) {
    return true;
  }
  const cleanBiz = businessName.toUpperCase().replace(/[^A-Z0-9\s]/g, " ").trim();
  if (!cleanBiz) return false;
  const bizTokens = cleanBiz.split(/\s+/).filter((t) => t.length >= 3);
  if (bizTokens.length >= 2) {
    const matched = bizTokens.filter((t) => upperAcc.includes(t));
    if (matched.length >= 2) return true;
  }
  return false;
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
    const action = String(body.action ?? "create").trim().toLowerCase();

    if (action === "list_banks") {
      const bankRes = await fetch("https://api.paystack.co/bank?country=nigeria&perPage=100", {
        method: "GET",
        headers: {
          Authorization: `Bearer ${paystackSecret}`,
          "Content-Type": "application/json",
        },
      });
      const bankJson = await bankRes.json();
      return new Response(JSON.stringify(bankJson), {
        status: bankRes.status,
        headers: { ...corsHeaders, "Content-Type": "application/json" },
      });
    }

    if (action === "resolve_business_account") {
      const bankCode = String(body.bank_code ?? body.settlement_bank ?? "").trim();
      const accountNumber = String(body.account_number ?? "").replace(/\D/g, "");
      const businessName = String(body.business_name ?? "").trim();

      if (!bankCode || accountNumber.length !== 10) {
        return new Response(
          JSON.stringify({
            status: false,
            is_conventional_bank: false,
            is_verified_business_account: false,
            message: "Conventional Nigerian bank code and a 10-digit NUBAN account number are required.",
          }),
          { status: 400, headers: { ...corsHeaders, "Content-Type": "application/json" } },
        );
      }

      const isConventionalBank = CONVENTIONAL_NG_BANK_CODES.has(bankCode);
      if (!isConventionalBank) {
        return new Response(
          JSON.stringify({
            status: false,
            is_conventional_bank: false,
            is_verified_business_account: false,
            message: "Per MOU rules, please provide a verifiable Business Account with a conventional Nigerian commercial bank (e.g., Access, GTBank, First Bank, Zenith, UBA, Fidelity, Wema, Stanbic, Polaris, Union, FCMB).",
          }),
          { status: 400, headers: { ...corsHeaders, "Content-Type": "application/json" } },
        );
      }

      const resolveRes = await fetch(
        `https://api.paystack.co/bank/resolve?account_number=${encodeURIComponent(accountNumber)}&bank_code=${encodeURIComponent(bankCode)}`,
        {
          method: "GET",
          headers: {
            Authorization: `Bearer ${paystackSecret}`,
            "Content-Type": "application/json",
          },
        },
      );
      const resolveJson = await resolveRes.json();
      const resolvedAccountName = String(resolveJson?.data?.account_name ?? "").trim();
      if (!resolveRes.ok || !resolveJson?.status || !resolvedAccountName) {
        return new Response(
          JSON.stringify({
            status: false,
            is_conventional_bank: isConventionalBank,
            is_verified_business_account: false,
            message: resolveJson?.message ?? "Paystack could not resolve this NUBAN account number. Check bank & account digits.",
          }),
          { status: resolveRes.status || 400, headers: { ...corsHeaders, "Content-Type": "application/json" } },
        );
      }

      const isBusinessAccount = looksLikeBusinessAccountName(resolvedAccountName, businessName);
      return new Response(
        JSON.stringify({
          status: true,
          is_conventional_bank: true,
          is_verified_business_account: isBusinessAccount,
          resolved_account_name: resolvedAccountName,
          account_number: accountNumber,
          bank_code: bankCode,
          message: isBusinessAccount
            ? `Verified Corporate/Business Account: ${resolvedAccountName}`
            : `Resolved account '${resolvedAccountName}'. Caution: Business/Corporate account registration (e.g. LTD / ENTERPRISES / VENTURES / business name match) is required for automated 30-day ₦100,000-minimum hosting billing.`,
        }),
        { status: 200, headers: { ...corsHeaders, "Content-Type": "application/json" } },
      );
    }

    const businessName = String(body.business_name ?? "").trim();
    const bankCode = String(body.bank_code ?? body.settlement_bank ?? "").trim();
    const accountNumber = String(body.account_number ?? "").replace(/\D/g, "");
    const existingCode = String(body.subaccount_code ?? "").trim();
    const rawPct = Number(body.percentage_charge ?? 10);
    const percentageCharge = Number.isFinite(rawPct) ? Math.min(Math.max(rawPct, 0.5), 95) : 10;
    const primaryEmail = String(body.primary_contact_email ?? "").trim();
    const primaryPhone = String(body.primary_contact_phone ?? "").trim();
    const partnerId = String(body.partner_id ?? "").trim();

    if (!businessName || !bankCode || accountNumber.length < 10) {
      return new Response(
        JSON.stringify({
          status: false,
          message: "business_name, settlement bank_code, and 10-digit account_number are required.",
        }),
        { status: 400, headers: { ...corsHeaders, "Content-Type": "application/json" } },
      );
    }

    const endpoint = existingCode.startsWith("ACCT_")
      ? `https://api.paystack.co/subaccount/${encodeURIComponent(existingCode)}`
      : "https://api.paystack.co/subaccount";
    const method = existingCode.startsWith("ACCT_") ? "PUT" : "POST";

    const paystackRes = await fetch(endpoint, {
      method,
      headers: {
        Authorization: `Bearer ${paystackSecret}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        business_name: businessName,
        settlement_bank: bankCode,
        account_number: accountNumber,
        percentage_charge: percentageCharge,
        description: `Shoppapp Partner Subaccount${partnerId ? ` (${partnerId})` : ""}`,
        ...(primaryEmail && primaryEmail.includes("@") ? { primary_contact_email: primaryEmail } : {}),
        ...(primaryPhone ? { primary_contact_phone: primaryPhone } : {}),
      }),
    });

    const paystackJson = await paystackRes.json();
    return new Response(JSON.stringify(paystackJson), {
      status: paystackRes.status,
      headers: { ...corsHeaders, "Content-Type": "application/json" },
    });
  } catch (err) {
    return new Response(
      JSON.stringify({
        status: false,
        message: err instanceof Error ? err.message : "Failed to register Paystack subaccount",
      }),
      { status: 500, headers: { ...corsHeaders, "Content-Type": "application/json" } },
    );
  }
});
