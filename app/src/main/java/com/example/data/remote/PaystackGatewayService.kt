package com.example.data.remote

import com.example.util.AppDefenseManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

data class PaystackInitResult(
    val success: Boolean,
    val authorizationUrl: String = "",
    val accessCode: String = "",
    val reference: String = "",
    val message: String = ""
)

data class PaystackOneTimeAccountResult(
    val success: Boolean,
    val accountNumber: String = "",
    val bankName: String = "",
    val accountName: String = "",
    val reference: String = "",
    val expiresAt: String = "",
    val expiresAtMs: Long = 0L,
    val authorizationUrl: String = "",
    val doorstepQrPayload: String = "",
    val adminSplitKobo: Long = 0L,
    val partnerSplitKobo: Long = 0L,
    val message: String = ""
)

data class PaystackAuthorizationToken(
    val authorizationCode: String = "",
    val cardBrand: String = "",
    val last4: String = "",
    val expMonth: String = "",
    val expYear: String = "",
    val bankName: String = "",
    val signature: String = "",
    val reusable: Boolean = false
)

data class PaystackVerifyResult(
    val success: Boolean,
    val status: String = "",
    val amountNaira: Double = 0.0,
    val reference: String = "",
    val channel: String = "",
    val message: String = "",
    val customerEmail: String = "",
    val authorizationToken: PaystackAuthorizationToken? = null,
    val isNetworkError: Boolean = false,
    val isInconclusive: Boolean = false
)

data class EscrowActionResult(
    val success: Boolean,
    val message: String = "",
    val reference: String = "",
    val remainingBalance: Double? = null
)

data class PaystackCheckoutUiState(
    val isLoading: Boolean = false,
    val orderId: String = "",
    val reference: String = "",
    val authorizationUrl: String = "",
    val statusMessage: String = "",
    val isVerifiedPaid: Boolean = false,
    val purpose: String = "ORDER_CHECKOUT",
    val partnerId: String = "",
    val hostingOffsetAppliedNaira: Double = 0.0,
    val paymentChannelMode: String = com.example.data.model.PaystackPaymentChannelMode.ALL_CHANNELS.name,
    val activeChannels: List<String> = com.example.data.model.PaystackPaymentChannelMode.ALL_CHANNELS.channels
)

data class PaystackBankOption(
    val name: String,
    val code: String
)

data class PartnerPaystackSplitAllocation(
    val partnerId: String,
    val partnerName: String,
    val subaccountCode: String,
    val grossNaira: Double,
    val commissionPercent: Double,
    val commissionNaira: Double,
    val hostingOffsetNaira: Double,
    val partnerNetNaira: Double,
    val partnerIdentifierLabel: String = "",
    val partnerIdentifierIcon: String = ""
) {
    val partnerNetKobo: Long get() = Math.round(partnerNetNaira * 100.0).coerceAtLeast(0L)
    val commissionKobo: Long get() = Math.round(commissionNaira * 100.0).coerceAtLeast(0L)
    val hostingOffsetKobo: Long get() = Math.round(hostingOffsetNaira * 100.0).coerceAtLeast(0L)
}

data class PaystackSplitPlan(
    val splitMode: String = "STANDARD",
    val totalAmountNaira: Double = 0.0,
    val shoppappStoreItemsAndDeliveryNaira: Double = 0.0,
    val shoppappCommissionNaira: Double = 0.0,
    val hostingOffsetNaira: Double = 0.0,
    val shoppappTotalShareNaira: Double = 0.0,
    val totalPartnerNetNaira: Double = 0.0,
    val allocations: List<PartnerPaystackSplitAllocation> = emptyList()
) {
    val hasActiveSubaccountSplit: Boolean
        get() = allocations.any { it.subaccountCode.startsWith("ACCT_") && it.partnerNetKobo >= 100L }

    val hasPartnerItems: Boolean
        get() = allocations.isNotEmpty() || shoppappCommissionNaira > 0.0 || hostingOffsetNaira > 0.0

    val shoppappTotalShareKobo: Long
        get() = Math.round(shoppappTotalShareNaira * 100.0).coerceAtLeast(0L)

    val shoppappCommissionKobo: Long
        get() = Math.round(shoppappCommissionNaira * 100.0).coerceAtLeast(0L)

    val hostingOffsetKobo: Long
        get() = Math.round(hostingOffsetNaira * 100.0).coerceAtLeast(0L)

    val totalPartnerNetKobo: Long
        get() = Math.round(totalPartnerNetNaira * 100.0).coerceAtLeast(0L)
}

data class PaystackSubaccountResult(
    val success: Boolean,
    val subaccountCode: String = "",
    val accountName: String = "",
    val bankName: String = "",
    val message: String = ""
)

data class PaystackBusinessBankVerifyResult(
    val success: Boolean,
    val isConventionalBank: Boolean = false,
    val isVerifiedBusinessAccount: Boolean = false,
    val resolvedAccountName: String = "",
    val bankName: String = "",
    val bankCode: String = "",
    val accountNumber: String = "",
    val message: String = ""
)

/**
 * Supabase Edge Function-backed Paystack Merchant Gateway client.
 * Security Architecture:
 * - Secret Key (`sk_live_...` / `sk_test_...`) NEVER leaves Supabase Edge Functions.
 * - Client only communicates over HTTPS with Supabase Edge Functions (`paystack-init`, `paystack-verify`, `paystack-subaccount`)
 *   and opens the Paystack Hosted Checkout (`authorization_url`) in the system browser / Custom Tab.
 */
class PaystackGatewayService {
    companion object {
        val ALLOWED_PAYSTACK_CHANNELS = listOf("card", "bank", "bank_transfer", "ussd", "qr", "payattitude", "mobile_money", "eft")
        val DEFAULT_PAYSTACK_CHANNELS = listOf("card", "bank", "bank_transfer", "ussd", "qr", "payattitude")

        val CONVENTIONAL_NIGERIAN_COMMERCIAL_BANKS = listOf(
            PaystackBankOption("Access Bank", "044"),
            PaystackBankOption("Guaranty Trust Bank (GTBank)", "058"),
            PaystackBankOption("First Bank of Nigeria", "011"),
            PaystackBankOption("Zenith Bank", "057"),
            PaystackBankOption("United Bank for Africa (UBA)", "033"),
            PaystackBankOption("Fidelity Bank", "070"),
            PaystackBankOption("Wema Bank", "035"),
            PaystackBankOption("Stanbic IBTC Bank", "221"),
            PaystackBankOption("Sterling Bank", "232"),
            PaystackBankOption("Polaris Bank", "076"),
            PaystackBankOption("Union Bank of Nigeria", "032"),
            PaystackBankOption("First City Monument Bank (FCMB)", "214"),
            PaystackBankOption("Ecobank Nigeria", "050"),
            PaystackBankOption("Keystone Bank", "082"),
            PaystackBankOption("Providus Bank", "101"),
            PaystackBankOption("Unity Bank", "215")
        )

        val SUPPORTED_NIGERIAN_SETTLEMENT_BANKS = CONVENTIONAL_NIGERIAN_COMMERCIAL_BANKS + listOf(
            PaystackBankOption("Kuda Bank", "50211"),
            PaystackBankOption("OPay Digital Services (OPay)", "999992"),
            PaystackBankOption("Moniepoint MFB", "50515"),
            PaystackBankOption("PalmPay", "999991")
        )

        private val CONVENTIONAL_BANK_CODE_SET = CONVENTIONAL_NIGERIAN_COMMERCIAL_BANKS.map { it.code }.toSet()

        fun isConventionalNigerianBank(bankCode: String): Boolean {
            return bankCode.trim() in CONVENTIONAL_BANK_CODE_SET
        }

        fun looksLikeCorporateBusinessAccountName(accountName: String, declaredBusinessName: String = ""): Boolean {
            val upper = accountName.trim().uppercase()
            if (upper.isBlank()) return false
            val markers = listOf(
                "LIMITED", "LTD", "PLC", "ENTERPRISE", "ENTERPRISES", "VENTURES",
                "NIG", "NIGERIA", "GLOBAL", "STORES", "STORE", "BOUTIQUE",
                "COLLECTIONS", "TRADING", "PARTNERS", "INDUSTRIES", "CONCEPT",
                "CONCEPTS", "SHOP", "SERVICES", "GROUP", "INC", "LLC", "LLP",
                "CONSULT", "LOGISTICS", "SUPPLIES", "HOLDINGS", "SOLUTIONS", "CO"
            )
            if (markers.any { marker -> Regex("\\b$marker\\b").containsMatchIn(upper) }) {
                return true
            }
            val bizTokens = declaredBusinessName
                .uppercase()
                .replace(Regex("[^A-Z0-9\\s]"), " ")
                .trim()
                .split(Regex("\\s+"))
                .filter { it.length >= 3 }
            if (bizTokens.size >= 2) {
                val matched = bizTokens.count { upper.contains(it) }
                if (matched >= 2) return true
            }
            return false
        }

        fun sanitizeAndroidCallbackUrl(rawUrl: String?): String {
            val trimmed = rawUrl?.trim().orEmpty()
            if (trimmed.isBlank()) return "depros://paystack-callback"
            val lower = trimmed.lowercase()
            val pointsToSupabase = lower.contains(".supabase.co") ||
                lower.contains(".supabase.in") ||
                lower.contains("supabase.com/dashboard")
            if (pointsToSupabase) return "depros://paystack-callback"
            if (lower.startsWith("depros://") || lower.startsWith("deprosboutique://")) {
                return trimmed
            }
            if (lower.startsWith("https://")) {
                return trimmed
            }
            return "depros://paystack-callback"
        }

        fun formatShoppappCustomerEmail(
            customerPhone: String,
            referenceOrFallback: String = ""
        ): String {
            val rawDigits = customerPhone.filter { it.isDigit() }
            val normalizedDigits = when {
                rawDigits.startsWith("234") && rawDigits.length == 13 -> "0" + rawDigits.drop(3)
                rawDigits.length > 11 -> rawDigits.takeLast(11)
                else -> rawDigits
            }
            val token = normalizedDigits.ifBlank {
                referenceOrFallback.filter { it.isLetterOrDigit() }.take(10).lowercase().ifBlank { "guest" }
            }
            return "customer.$token@shoppapp.store"
        }
    }

    fun resolvePaystackChannels(
        channelMode: com.example.data.model.PaystackPaymentChannelMode = com.example.data.model.PaystackPaymentChannelMode.ALL_CHANNELS,
        cardPaymentEnabled: Boolean = true,
        preferredChannelsCsv: String = "card,bank,bank_transfer,ussd,qr,payattitude"
    ): List<String> {
        val configured = preferredChannelsCsv
            .split(",")
            .map { it.trim().lowercase() }
            .filter { it in ALLOWED_PAYSTACK_CHANNELS }
            .distinct()
            .ifEmpty { DEFAULT_PAYSTACK_CHANNELS }

        val requested = when (channelMode) {
            com.example.data.model.PaystackPaymentChannelMode.CARD_ONLY ->
                if (cardPaymentEnabled) listOf("card") else listOf("bank", "bank_transfer", "ussd")
            com.example.data.model.PaystackPaymentChannelMode.CARD_AND_TRANSFER ->
                if (cardPaymentEnabled) listOf("card", "bank_transfer", "bank") else listOf("bank_transfer", "bank")
            com.example.data.model.PaystackPaymentChannelMode.ALL_CHANNELS -> {
                val base = (listOf("card", "bank", "bank_transfer", "ussd", "qr") + configured).distinct()
                if (cardPaymentEnabled) base else base.filterNot { it == "card" }
            }
        }
        return requested.ifEmpty { listOf("bank", "bank_transfer", "ussd") }
    }

    fun calculatePaystackSplitPlan(
        cartItems: List<com.example.data.model.CartItem>,
        partners: List<com.example.data.model.PartnerOrganization>,
        deliveryFeeNaira: Double,
        couponDiscountNaira: Double = 0.0,
        loyaltyDiscountNaira: Double = 0.0,
        customBargainTotal: Double? = null,
        applyDueHostingFeeOffset: Boolean = true
    ): PaystackSplitPlan {
        val rawSubtotal = cartItems.sumOf { it.unitPrice * it.quantity }.coerceAtLeast(0.0)
        val safeCoupon = couponDiscountNaira.coerceIn(0.0, rawSubtotal)
        val safeLoyalty = loyaltyDiscountNaira.coerceIn(0.0, (rawSubtotal - safeCoupon).coerceAtLeast(0.0))
        val discountedItemsTotal = if (customBargainTotal != null) {
            (customBargainTotal - deliveryFeeNaira).coerceAtLeast(0.0)
        } else {
            (rawSubtotal - safeCoupon - safeLoyalty).coerceAtLeast(0.0)
        }
        val discountFactor = if (rawSubtotal > 0.0) {
            (discountedItemsTotal / rawSubtotal).coerceIn(0.0, 2.0)
        } else 1.0

        val totalPayableNaira = customBargainTotal ?: (discountedItemsTotal + deliveryFeeNaira.coerceAtLeast(0.0))
        val storeOwnItemsNaira = cartItems
            .filter { it.product.partnerId.isBlank() }
            .sumOf { (it.unitPrice * it.quantity) * discountFactor }
        val shoppappStoreAndDeliveryNaira = (storeOwnItemsNaira + deliveryFeeNaira.coerceAtLeast(0.0)).coerceAtLeast(0.0)

        val partnerGroups = cartItems.filter { it.product.partnerId.isNotBlank() }.groupBy { it.product.partnerId }
        val allocations = mutableListOf<PartnerPaystackSplitAllocation>()
        var totalCommission = 0.0
        var totalHostingOffset = 0.0
        var totalPartnerNet = 0.0

        partnerGroups.forEach { (partnerId, pItems) ->
            val org = partners.find { it.id == partnerId }
            val partnerName = org?.businessName ?: pItems.firstOrNull()?.product?.partnerName ?: "Partner Business"
            val grossNaira = pItems.sumOf { (it.unitPrice * it.quantity) * discountFactor }
            val commissionNaira = pItems.sumOf { item ->
                val pct = item.product.partnerCommissionPercent.takeIf { it > 0.0 }
                    ?: org?.stipulatedCommissionPercent
                    ?: 10.0
                ((item.unitPrice * item.quantity) * discountFactor) * (pct.coerceIn(0.0, 95.0) / 100.0)
            }
            val rawPartnerNet = (grossNaira - commissionNaira).coerceAtLeast(0.0)
            val dueHosting = if (applyDueHostingFeeOffset && org?.autoDeductHostingFromPaystackSplit == true) {
                org.pendingHostingFeeBalance.coerceAtLeast(0.0)
            } else 0.0
            val hostingOffset = minOf(rawPartnerNet, dueHosting)
            val finalPartnerNet = (rawPartnerNet - hostingOffset).coerceAtLeast(0.0)
            val effPct = if (grossNaira > 0.0) Math.round((commissionNaira / grossNaira) * 1000.0) / 10.0 else (org?.stipulatedCommissionPercent ?: 10.0)

            totalCommission += commissionNaira
            totalHostingOffset += hostingOffset
            totalPartnerNet += finalPartnerNet

            val resolvedIdLabel = org?.partnerIdentifierLabel?.takeIf { it.isNotBlank() }
                ?: pItems.firstOrNull()?.product?.partnerIdentifierLabel.orEmpty()
            val resolvedIdIcon = org?.partnerIdentifierIcon?.takeIf { it.isNotBlank() }
                ?: pItems.firstOrNull()?.product?.partnerIdentifierIcon.orEmpty()

            allocations.add(
                PartnerPaystackSplitAllocation(
                    partnerId = partnerId,
                    partnerName = partnerName,
                    subaccountCode = org?.paystackSubaccountCode?.trim().orEmpty(),
                    grossNaira = grossNaira,
                    commissionPercent = effPct,
                    commissionNaira = commissionNaira,
                    hostingOffsetNaira = hostingOffset,
                    partnerNetNaira = finalPartnerNet,
                    partnerIdentifierLabel = resolvedIdLabel,
                    partnerIdentifierIcon = resolvedIdIcon
                )
            )
        }

        val activeSubAllocations = allocations.filter { it.subaccountCode.startsWith("ACCT_") && it.partnerNetKobo >= 100L }
        val splitMode = when {
            activeSubAllocations.size >= 2 -> "PARTNER_MULTI_SPLIT"
            activeSubAllocations.size == 1 -> "PARTNER_SUBACCOUNT"
            else -> "STANDARD"
        }

        val shoppappTotalShare = (totalPayableNaira - totalPartnerNet).coerceAtLeast(0.0)
        return PaystackSplitPlan(
            splitMode = splitMode,
            totalAmountNaira = totalPayableNaira,
            shoppappStoreItemsAndDeliveryNaira = shoppappStoreAndDeliveryNaira,
            shoppappCommissionNaira = totalCommission,
            hostingOffsetNaira = totalHostingOffset,
            shoppappTotalShareNaira = shoppappTotalShare,
            totalPartnerNetNaira = totalPartnerNet,
            allocations = allocations
        )
    }
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private fun Request.Builder.addSupabasePublicAuth(anonKey: String): Request.Builder {
        val cleanKey = anonKey.trim().replace("\"", "").replace("'", "").trim()
        header("apikey", cleanKey)
        // Legacy anon keys are 3-part JWTs (eyJ...); new sb_publishable_ keys must NOT be sent as Bearer JWTs
        if (cleanKey.startsWith("eyJ") && cleanKey.count { it == '.' } == 2) {
            header("Authorization", "Bearer $cleanKey")
        }
        return this
    }

    fun generatePaystackReference(orderId: String): String {
        val cleanOrd = orderId.replace(Regex("[^A-Za-z0-9]"), "").takeLast(7).ifBlank { "ORDER" }
        val token = UUID.randomUUID().toString().replace("-", "").take(8).uppercase()
        return "PSKODY-$cleanOrd-$token"
    }

    fun resolveEdgeBaseUrl(supabaseUrl: String, overrideEdgeBaseUrl: String = ""): String {
        val cleanOverride = overrideEdgeBaseUrl.trim().trimEnd('/')
        if (cleanOverride.startsWith("https://", ignoreCase = true)) {
            return cleanOverride
        }
        val cleanSb = supabaseUrl.trim().trimEnd('/')
        return if (cleanSb.startsWith("https://", ignoreCase = true)) {
            "$cleanSb/functions/v1"
        } else {
            ""
        }
    }

    fun buildCustomerReceiptEmail(customerPhone: String, supportEmail: String, reference: String): String {
        val phoneDigits = customerPhone.filter { it.isDigit() }
        if (phoneDigits.isNotBlank()) {
            return formatShoppappCustomerEmail(customerPhone, reference)
        }
        val cleanSupport = supportEmail.trim()
        if (cleanSupport.contains("@") && cleanSupport.contains(".")) {
            return cleanSupport
        }
        return formatShoppappCustomerEmail("", reference)
    }

    suspend fun initializeTransaction(
        supabaseUrl: String,
        supabaseAnonKey: String,
        overrideEdgeBaseUrl: String,
        orderId: String,
        amountNaira: Double,
        customerName: String,
        customerPhone: String,
        supportEmail: String,
        callbackUrl: String = "depros://paystack-callback",
        referenceOverride: String = "",
        splitPlan: PaystackSplitPlan? = null,
        purpose: String = "ORDER_CHECKOUT",
        partnerId: String = "",
        partnerName: String = "",
        hostingFeeNaira: Double = 0.0,
        channelMode: com.example.data.model.PaystackPaymentChannelMode = com.example.data.model.PaystackPaymentChannelMode.ALL_CHANNELS,
        cardPaymentEnabled: Boolean = true,
        preferredChannelsCsv: String = "card,bank,ussd,qr,mobile_money,bank_transfer",
        acceptedCardBrands: String = "Mastercard, Verve, Visa"
    ): PaystackInitResult = withContext(Dispatchers.IO) {
        if (amountNaira <= 0.0) {
            return@withContext PaystackInitResult(false, message = "Order amount must be greater than ₦0.")
        }
        val edgeBase = resolveEdgeBaseUrl(supabaseUrl, overrideEdgeBaseUrl)
        if (edgeBase.isBlank() || supabaseAnonKey.isBlank()) {
            return@withContext PaystackInitResult(
                success = false,
                message = "Connect Supabase Cloud URL & Anon Key first, then deploy Paystack Edge Functions ('paystack-init') in Supabase."
            )
        }
        val ref = referenceOverride.ifBlank { generatePaystackReference(orderId) }
        val amountKobo = (amountNaira * 100.0).toLong().coerceAtLeast(100L)
        val safeEmail = buildCustomerReceiptEmail(customerPhone, supportEmail, ref)
        val resolvedChannels = resolvePaystackChannels(
            channelMode = channelMode,
            cardPaymentEnabled = cardPaymentEnabled,
            preferredChannelsCsv = preferredChannelsCsv
        )
        val activeAllocations = splitPlan?.allocations
            ?.filter { it.subaccountCode.startsWith("ACCT_") && it.partnerNetKobo >= 100L }
            .orEmpty()
        val resolvedPurpose = purpose.ifBlank { "ORDER_CHECKOUT" }
        val resolvedSplitMode = when {
            resolvedPurpose == "PARTNER_HOSTING_FEE" -> "HOSTING_FEE_100_SHOPPAPP"
            splitPlan != null && activeAllocations.isNotEmpty() -> splitPlan.splitMode
            else -> "STANDARD"
        }

        val sanitizedCallback = sanitizeAndroidCallbackUrl(callbackUrl)
        val payload = JSONObject().apply {
            put("order_id", orderId)
            put("reference", ref)
            put("amount", amountKobo)
            put("amount_naira", amountNaira)
            put("currency", "NGN")
            put("email", safeEmail)
            put("callback_url", sanitizedCallback)
            if (channelMode != com.example.data.model.PaystackPaymentChannelMode.ALL_CHANNELS || !cardPaymentEnabled) {
                put("channels", JSONArray(resolvedChannels))
            }
            put("payment_mode", channelMode.name)
            put("purpose", resolvedPurpose)
            put("split_mode", resolvedSplitMode)
            put("bearer", "account")

            if (resolvedPurpose == "PARTNER_HOSTING_FEE") {
                val hKobo = Math.round(hostingFeeNaira.coerceAtLeast(amountNaira) * 100.0).coerceAtLeast(amountKobo)
                put("partner_id", partnerId)
                put("partner_name", partnerName)
                put("odiya_share_kobo", amountKobo)
                put("hosting_fee_kobo", hKobo)
                put("odiya_commission_kobo", 0L)
            } else if (splitPlan != null && activeAllocations.isNotEmpty()) {
                val primaryPartner = activeAllocations.first()
                put("partner_id", partnerId.ifBlank { primaryPartner.partnerId })
                put("partner_name", partnerName.ifBlank { primaryPartner.partnerName })
                put("odiya_share_kobo", splitPlan.shoppappTotalShareKobo)
                put("odiya_commission_kobo", splitPlan.shoppappCommissionKobo)
                put("hosting_fee_kobo", splitPlan.hostingOffsetKobo)
                if (activeAllocations.size == 1) {
                    put("subaccount", primaryPartner.subaccountCode)
                    val shoppappCharge = (amountKobo - primaryPartner.partnerNetKobo).coerceAtLeast(0L)
                    if (shoppappCharge > 0L) {
                        put("transaction_charge", shoppappCharge)
                    }
                }
                put("split_allocations", JSONArray().apply {
                    activeAllocations.forEach { alloc ->
                        put(JSONObject().apply {
                            put("partner_id", alloc.partnerId)
                            put("partner_name", alloc.partnerName)
                            put("partner_identifier_label", alloc.partnerIdentifierLabel)
                            put("partner_identifier_icon", alloc.partnerIdentifierIcon)
                            put("subaccount", alloc.subaccountCode)
                            put("partner_net_kobo", alloc.partnerNetKobo)
                            put("commission_kobo", alloc.commissionKobo)
                            put("hosting_offset_kobo", alloc.hostingOffsetKobo)
                        })
                    }
                })
            }

            put("metadata", JSONObject().apply {
                put("order_id", orderId)
                put("parent_order_id", orderId.replace(Regex("-B\\d+$", RegexOption.IGNORE_CASE), ""))
                put("purpose", resolvedPurpose)
                put("split_mode", resolvedSplitMode)
                put("payment_mode", channelMode.name)
                put("card_usage_enabled", cardPaymentEnabled && resolvedChannels.contains("card"))
                put("accepted_card_brands", acceptedCardBrands.ifBlank { "Mastercard, Verve, Visa" })
                put("enabled_channels", JSONArray(resolvedChannels))
                if (partnerId.isNotBlank() || activeAllocations.isNotEmpty()) {
                    put("partner_id", partnerId.ifBlank { activeAllocations.first().partnerId })
                    put("partner_name", partnerName.ifBlank { activeAllocations.first().partnerName })
                }
                if (splitPlan != null && splitPlan.allocations.isNotEmpty()) {
                    put(
                        "partner_identifiers",
                        splitPlan.allocations.joinToString(", ") { a ->
                            "${a.partnerIdentifierIcon} ${a.partnerIdentifierLabel.ifBlank { a.partnerName }}".trim()
                        }
                    )
                }
                if (splitPlan != null) {
                    put("odiya_share_kobo", splitPlan.shoppappTotalShareKobo)
                    put("odiya_commission_kobo", splitPlan.shoppappCommissionKobo)
                    put("hosting_fee_kobo", splitPlan.hostingOffsetKobo)
                    put("partner_net_kobo", splitPlan.totalPartnerNetKobo)
                } else if (resolvedPurpose == "PARTNER_HOSTING_FEE") {
                    put("odiya_share_kobo", amountKobo)
                    put("hosting_fee_kobo", amountKobo)
                    put("partner_net_kobo", 0L)
                }
                put("customer_name", AppDefenseManager.sanitizeTextInput(customerName, 80))
                put("customer_phone", AppDefenseManager.sanitizeTextInput(customerPhone, 32))
                put("customer_email", safeEmail)
                put("store_brand", "Shoppapp")
            })
        }

        val initUrl = "$edgeBase/paystack-init"
        if (!AppDefenseManager.isTrustedHttpsUrl(initUrl)) {
            return@withContext PaystackInitResult(false, message = "Paystack endpoint must use strict HTTPS.")
        }

        try {
            val req = Request.Builder()
                .url(initUrl)
                .addSupabasePublicAuth(supabaseAnonKey)
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val hint = when (resp.code) {
                        404 -> "Supabase Edge Function 'paystack-init' is not deployed yet. Copy the Edge Function code from Admin -> Supabase Cloud Tab."
                        401, 403 -> "Paystack Edge Function rejected auth. Check PAYSTACK_SECRET_KEY in Supabase Edge Function Secrets."
                        else -> "Paystack init HTTP ${resp.code}: ${raw.take(180)}"
                    }
                    return@withContext PaystackInitResult(false, reference = ref, message = hint)
                }
                val json = JSONObject(raw.ifBlank { "{}" })
                val dataObj = json.optJSONObject("data") ?: json
                val authUrl = dataObj.optString("authorization_url").trim()
                val accessCode = dataObj.optString("access_code").trim()
                val returnedRef = dataObj.optString("reference").ifBlank { ref }

                if (!AppDefenseManager.isTrustedHttpsUrl(authUrl)) {
                    return@withContext PaystackInitResult(
                        success = false,
                        reference = returnedRef,
                        message = json.optString("message").ifBlank { "Invalid authorization URL returned by Paystack Edge Function." }
                    )
                }
                PaystackInitResult(
                    success = true,
                    authorizationUrl = authUrl,
                    accessCode = accessCode,
                    reference = returnedRef,
                    message = "Paystack checkout session ready."
                )
            }
        } catch (e: Exception) {
            PaystackInitResult(
                success = false,
                reference = ref,
                message = "Network timeout reaching Paystack Edge Function: ${e.message ?: "Check internet connection"}"
            )
        }
    }

    suspend fun generateOneTimePickupAccount(
        supabaseUrl: String,
        supabaseAnonKey: String,
        overrideEdgeBaseUrl: String,
        parentOrderId: String,
        batchOrderId: String,
        amountNaira: Double,
        customerName: String,
        customerPhone: String,
        supportEmail: String,
        purpose: String = "PICKUP_STATION_ONE_TIME_ACCOUNT"
    ): PaystackOneTimeAccountResult = withContext(Dispatchers.IO) {
        if (amountNaira <= 0.0) {
            return@withContext PaystackOneTimeAccountResult(false, message = "Batch amount must be greater than ₦0.")
        }
        val edgeBase = resolveEdgeBaseUrl(supabaseUrl, overrideEdgeBaseUrl)
        if (edgeBase.isBlank() || supabaseAnonKey.isBlank()) {
            return@withContext PaystackOneTimeAccountResult(
                success = false,
                message = "Connect Supabase Cloud URL & Anon Key and deploy 'paystack-init' first to issue a live Paystack one-time account."
            )
        }
        val ref = generatePaystackReference(batchOrderId.ifBlank { parentOrderId })
        val amountKobo = (amountNaira * 100.0).toLong().coerceAtLeast(100L)
        val safeEmail = buildCustomerReceiptEmail(customerPhone, supportEmail, ref)
        val initUrl = "$edgeBase/paystack-init"
        if (!AppDefenseManager.isTrustedHttpsUrl(initUrl)) {
            return@withContext PaystackOneTimeAccountResult(false, message = "Paystack endpoint must use strict HTTPS.")
        }

        val cleanParentId = parentOrderId.replace(Regex("-B\\d+$", RegexOption.IGNORE_CASE), "").trim()
        val payload = JSONObject().apply {
            put("action", "bank_transfer_one_time")
            put("order_id", cleanParentId.ifBlank { batchOrderId })
            put("parent_order_id", cleanParentId.ifBlank { batchOrderId })
            put("batch_order_id", batchOrderId.ifBlank { cleanParentId })
            put("purpose", purpose)
            put("reference", ref)
            put("amount", amountKobo)
            put("email", safeEmail)
            put("customer_name", AppDefenseManager.sanitizeTextInput(customerName, 80))
            put("customer_phone", AppDefenseManager.sanitizeTextInput(customerPhone, 32))
            put("metadata", JSONObject().apply {
                put("order_id", cleanParentId.ifBlank { batchOrderId })
                put("parent_order_id", cleanParentId)
                put("batch_order_id", batchOrderId.ifBlank { cleanParentId })
                put("purpose", purpose)
                put("customer_name", AppDefenseManager.sanitizeTextInput(customerName, 80))
                put("customer_phone", AppDefenseManager.sanitizeTextInput(customerPhone, 32))
                put("store_brand", "Shoppapp")
            })
        }

        try {
            val req = Request.Builder()
                .url(initUrl)
                .addSupabasePublicAuth(supabaseAnonKey)
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw.ifBlank { "{}" }) }.getOrDefault(JSONObject())
                val dataObj = json.optJSONObject("data") ?: JSONObject()
                val rawAcctNum = dataObj.optString("account_number").ifBlank {
                    dataObj.optJSONObject("bank_transfer")?.optString("account_number").orEmpty()
                }.trim()
                val rawBankName = dataObj.optString("bank_name").ifBlank {
                    dataObj.optJSONObject("bank")?.optString("name").orEmpty()
                }.trim()
                val bankSlug = dataObj.optJSONObject("bank")?.optString("slug").orEmpty().lowercase()
                val bankName = when {
                    rawBankName.equals("titan-paystack", ignoreCase = true) || bankSlug == "titan-paystack" -> "Paystack-Titan"
                    rawBankName.equals("wema-bank", ignoreCase = true) || bankSlug == "wema-bank" -> "Wema Bank"
                    rawBankName.isNotBlank() -> rawBankName
                    else -> "Paystack-Titan / Wema Bank"
                }
                val acctName = dataObj.optString("account_name").ifBlank { "Shoppapp (${batchOrderId.ifBlank { cleanParentId }})" }
                val returnedRef = dataObj.optString("reference").ifBlank { ref }
                val expiresAt = dataObj.optString("account_expires_at").trim()
                val isTestPlaceholder = com.example.util.MerchantAppLauncher.isSandboxPlaceholderAccount(rawAcctNum) ||
                    bankName.contains("test bank", ignoreCase = true) ||
                    json.optBoolean("is_test_account", false)
                val acctNum = com.example.util.MerchantAppLauncher.sanitizeAccountNumberForClipboard(rawAcctNum)

                if (isTestPlaceholder) {
                    return@withContext PaystackOneTimeAccountResult(
                        success = false,
                        reference = returnedRef,
                        message = "Paystack Test Mode returned sandbox account ($rawAcctNum) — OPay & Nigerian banks reject test accounts. Switch PAYSTACK_SECRET_KEY in Supabase Secrets to sk_live_... or pay via Paystack Web Portal."
                    )
                }
                if (!resp.isSuccessful || !json.optBoolean("status", false) || acctNum.isBlank()) {
                    val msg = json.optString("message").ifBlank {
                        "Paystack one-time transfer account unavailable right now (HTTP ${resp.code})."
                    }
                    return@withContext PaystackOneTimeAccountResult(false, reference = returnedRef, message = msg)
                }
                PaystackOneTimeAccountResult(
                    success = true,
                    accountNumber = acctNum,
                    bankName = bankName,
                    accountName = acctName,
                    reference = returnedRef,
                    expiresAt = expiresAt,
                    message = "One-time Paystack account $acctNum ($bankName) ready for ${batchOrderId.ifBlank { cleanParentId }}."
                )
            }
        } catch (e: Exception) {
            PaystackOneTimeAccountResult(
                success = false,
                reference = ref,
                message = "Network error generating Paystack one-time account: ${e.message ?: "Retry"}"
            )
        }
    }

    suspend fun verifyTransaction(
        supabaseUrl: String,
        supabaseAnonKey: String,
        overrideEdgeBaseUrl: String,
        reference: String,
        orderIdFallback: String = ""
    ): PaystackVerifyResult = withContext(Dispatchers.IO) {
        val cleanRef = AppDefenseManager.sanitizeTextInput(reference, 64)
        if (cleanRef.isBlank()) {
            return@withContext PaystackVerifyResult(false, message = "Missing Paystack payment reference.")
        }
        val cleanSb = supabaseUrl.trim().trimEnd('/')
        val edgeBase = resolveEdgeBaseUrl(cleanSb, overrideEdgeBaseUrl)
        if (edgeBase.isBlank() || supabaseAnonKey.isBlank()) {
            return@withContext PaystackVerifyResult(false, reference = cleanRef, message = "Supabase connection required to verify Paystack payment.")
        }

        // 1. Poll live Paystack Verify Edge Function + Webhook Ledger (Transfer/USSD/OPay are async and can briefly stay 'pending' or 'ongoing')
        var lastObservedStatus = ""
        var lastObservedChannel = "paystack"
        var lastObservedAmountNaira = 0.0
        var anyHttpResponse = false
        var hadNetworkException = false
        val maxAttempts = 3
        for (attempt in 1..maxAttempts) {
            try {
                val verifyUrl = "$edgeBase/paystack-verify"
                if (AppDefenseManager.isTrustedHttpsUrl(verifyUrl)) {
                    val payload = JSONObject().put("reference", cleanRef).toString()
                    val req = Request.Builder()
                        .url(verifyUrl)
                        .addSupabasePublicAuth(supabaseAnonKey)
                        .header("Content-Type", "application/json")
                        .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()

                    client.newCall(req).execute().use { resp ->
                        anyHttpResponse = true
                        val raw = resp.body?.string().orEmpty()
                        if (resp.isSuccessful && raw.isNotBlank()) {
                            val json = JSONObject(raw)
                            val dataObj = json.optJSONObject("data") ?: json
                            val status = dataObj.optString("status", "").lowercase()
                            val amountKobo = dataObj.optDouble("amount", 0.0)
                            val channel = dataObj.optString("channel", "paystack")
                            if (amountKobo > 0.0) {
                                lastObservedAmountNaira = amountKobo / 100.0
                            }
                            if (status == "success") {
                                val authObj = dataObj.optJSONObject("authorization")
                                val custEmail = dataObj.optJSONObject("customer")?.optString("email", "").orEmpty()
                                val token = if (authObj != null &&
                                    authObj.optBoolean("reusable", false) &&
                                    authObj.optString("authorization_code", "").isNotBlank() &&
                                    authObj.optString("last4", "").isNotBlank()
                                ) {
                                    PaystackAuthorizationToken(
                                        authorizationCode = authObj.optString("authorization_code"),
                                        cardBrand = authObj.optString("brand").ifBlank { authObj.optString("card_type", "Card") }.trim(),
                                        last4 = authObj.optString("last4").takeLast(4),
                                        expMonth = authObj.optString("exp_month"),
                                        expYear = authObj.optString("exp_year"),
                                        bankName = authObj.optString("bank"),
                                        signature = authObj.optString("signature"),
                                        reusable = true
                                    )
                                } else null
                                return@withContext PaystackVerifyResult(
                                    success = true,
                                    status = "success",
                                    amountNaira = amountKobo / 100.0,
                                    reference = cleanRef,
                                    channel = channel,
                                    message = "Paystack payment verified ($channel)!",
                                    customerEmail = custEmail,
                                    authorizationToken = token
                                )
                            }
                            if (status.isNotBlank()) {
                                lastObservedStatus = status
                                lastObservedChannel = channel
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                hadNetworkException = true
            }

            // 2. Fallback check against paystack_transactions table updated by paystack-webhook
            try {
                val cleanOrd = AppDefenseManager.sanitizeTextInput(orderIdFallback, 48).trim()
                val filterQuery = if (cleanOrd.isNotBlank()) {
                    "or=(reference.eq.$cleanRef,order_id.eq.$cleanOrd)"
                } else {
                    "reference=eq.$cleanRef"
                }
                val tableUrl = "$cleanSb/rest/v1/paystack_transactions?$filterQuery&select=reference,status,amount_naira,channel&order=paid_at.desc.nullslast&limit=1"
                if (AppDefenseManager.isTrustedHttpsUrl(tableUrl)) {
                    val req = Request.Builder()
                        .url(tableUrl)
                        .addSupabasePublicAuth(supabaseAnonKey)
                        .get()
                        .build()
                    client.newCall(req).execute().use { resp ->
                        anyHttpResponse = true
                        if (resp.isSuccessful) {
                            val arr = JSONArray(resp.body?.string().orEmpty().ifBlank { "[]" })
                            if (arr.length() > 0) {
                                val row = arr.getJSONObject(0)
                                val st = row.optString("status").lowercase()
                                val amt = row.optDouble("amount_naira", 0.0)
                                val ch = row.optString("channel", "paystack")
                                if (amt > 0.0) lastObservedAmountNaira = amt
                                if (st == "success") {
                                    return@withContext PaystackVerifyResult(
                                        success = true,
                                        status = "success",
                                        amountNaira = amt,
                                        reference = cleanRef,
                                        channel = ch,
                                        message = "Verified via Paystack Webhook Ledger ($ch)."
                                    )
                                }
                                if (st.isNotBlank() && lastObservedStatus.isBlank()) {
                                    lastObservedStatus = st
                                    lastObservedChannel = ch
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                hadNetworkException = true
            }

            val shouldRetry = lastObservedStatus in setOf("pending", "ongoing", "processing", "queued", "")
            if (attempt < maxAttempts && shouldRetry) {
                kotlinx.coroutines.delay(2000L)
            } else {
                break
            }
        }

        if (!anyHttpResponse && hadNetworkException) {
            return@withContext PaystackVerifyResult(
                success = false,
                status = "network_error",
                amountNaira = lastObservedAmountNaira,
                reference = cleanRef,
                channel = lastObservedChannel,
                isNetworkError = true,
                isInconclusive = false,
                message = "Network disrupted Paystack payment verification ($cleanRef). Check internet and tap Verify Payment again."
            )
        }

        val isPendingInconclusive = lastObservedStatus in setOf("pending", "ongoing", "processing", "queued", "")
        val hintMessage = when (lastObservedStatus) {
            "ongoing", "pending", "processing", "queued" ->
                "Paystack has not finalized your Bank Transfer / USSD / OPay confirmation yet ($cleanRef, status: $lastObservedStatus). Re-open Portal or tap Verify Payment shortly."
            "abandoned" ->
                "Payment inside Paystack was cancelled or abandoned before completion ($cleanRef, status: abandoned)."
            "failed", "reversed", "declined" ->
                "Paystack reported a failed/declined transaction ($cleanRef, status: $lastObservedStatus)."
            "" ->
                "Payment confirmation is still inconclusive on Paystack ($cleanRef). Complete checkout inside Paystack then tap Verify Payment."
            else ->
                "Paystack reports status '$lastObservedStatus' for $cleanRef ($lastObservedChannel)."
        }

        PaystackVerifyResult(
            success = false,
            status = lastObservedStatus.ifBlank { "pending" },
            amountNaira = lastObservedAmountNaira,
            reference = cleanRef,
            channel = lastObservedChannel,
            message = hintMessage,
            isNetworkError = false,
            isInconclusive = isPendingInconclusive
        )
    }

    suspend fun createOrUpdatePartnerSubaccount(
        supabaseUrl: String,
        supabaseAnonKey: String,
        overrideEdgeBaseUrl: String,
        partnerId: String,
        businessName: String,
        bankCode: String,
        accountNumber: String,
        commissionPercent: Double,
        existingSubaccountCode: String = "",
        contactEmail: String = "",
        contactPhone: String = ""
    ): PaystackSubaccountResult = withContext(Dispatchers.IO) {
        val edgeBase = resolveEdgeBaseUrl(supabaseUrl, overrideEdgeBaseUrl)
        if (edgeBase.isBlank() || supabaseAnonKey.isBlank()) {
            return@withContext PaystackSubaccountResult(
                success = false,
                message = "Connect Supabase Cloud URL & Anon Key first to register Paystack subaccounts."
            )
        }
        val cleanAcc = accountNumber.filter { it.isDigit() }
        if (cleanAcc.length < 10 || bankCode.isBlank()) {
            return@withContext PaystackSubaccountResult(
                success = false,
                message = "Select settlement bank and enter a valid 10-digit account number."
            )
        }
        val endpoint = "$edgeBase/paystack-subaccount"
        if (!AppDefenseManager.isTrustedHttpsUrl(endpoint)) {
            return@withContext PaystackSubaccountResult(false, message = "Subaccount endpoint must use HTTPS.")
        }
        val payload = JSONObject().apply {
            put("action", "create")
            put("partner_id", partnerId)
            put("business_name", AppDefenseManager.sanitizeTextInput(businessName, 80))
            put("bank_code", bankCode.trim())
            put("account_number", cleanAcc)
            put("percentage_charge", commissionPercent.coerceIn(0.5, 95.0))
            if (existingSubaccountCode.startsWith("ACCT_")) {
                put("subaccount_code", existingSubaccountCode.trim())
            }
            if (contactEmail.contains("@")) put("primary_contact_email", contactEmail.trim())
            if (contactPhone.isNotBlank()) put("primary_contact_phone", contactPhone.trim())
        }
        try {
            val req = Request.Builder()
                .url(endpoint)
                .addSupabasePublicAuth(supabaseAnonKey)
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw.ifBlank { "{}" }) }.getOrDefault(JSONObject())
                val dataObj = json.optJSONObject("data") ?: JSONObject()
                val subCode = dataObj.optString("subaccount_code").ifBlank { existingSubaccountCode }.trim()
                if (!resp.isSuccessful || !json.optBoolean("status", false) || subCode.isBlank()) {
                    val hint = when (resp.code) {
                        404 -> "Deploy 'paystack-subaccount' Edge Function in Supabase, or paste an ACCT_... subaccount code manually."
                        else -> json.optString("message").ifBlank { "Paystack subaccount HTTP ${resp.code}" }
                    }
                    return@withContext PaystackSubaccountResult(false, message = hint)
                }
                PaystackSubaccountResult(
                    success = true,
                    subaccountCode = subCode,
                    accountName = dataObj.optString("account_name"),
                    bankName = dataObj.optString("settlement_bank"),
                    message = "Paystack Split Subaccount active: $subCode"
                )
            }
        } catch (e: Exception) {
            PaystackSubaccountResult(
                success = false,
                message = "Could not reach paystack-subaccount Edge Function: ${e.message ?: "Network error"}"
            )
        }
    }

    suspend fun verifyPartnerBusinessBankAccount(
        supabaseUrl: String,
        supabaseAnonKey: String,
        overrideEdgeBaseUrl: String,
        businessName: String,
        bankCode: String,
        accountNumber: String,
        enteredAccountName: String = ""
    ): PaystackBusinessBankVerifyResult = withContext(Dispatchers.IO) {
        val cleanBankCode = bankCode.trim()
        val cleanAcc = accountNumber.filter { it.isDigit() }
        val selectedBank = SUPPORTED_NIGERIAN_SETTLEMENT_BANKS.find { it.code == cleanBankCode }
        val resolvedBankName = selectedBank?.name ?: cleanBankCode

        if (!isConventionalNigerianBank(cleanBankCode)) {
            return@withContext PaystackBusinessBankVerifyResult(
                success = false,
                isConventionalBank = false,
                isVerifiedBusinessAccount = false,
                bankName = resolvedBankName,
                bankCode = cleanBankCode,
                accountNumber = cleanAcc,
                message = "MOU requires a verifiable Business Account with a conventional Nigerian commercial bank (e.g., Access, GTBank, First Bank, Zenith, UBA, Fidelity, Wema, Stanbic)."
            )
        }
        if (cleanAcc.length != 10) {
            return@withContext PaystackBusinessBankVerifyResult(
                success = false,
                isConventionalBank = true,
                isVerifiedBusinessAccount = false,
                bankName = resolvedBankName,
                bankCode = cleanBankCode,
                accountNumber = cleanAcc,
                message = "Enter a valid 10-digit corporate NUBAN account number."
            )
        }

        val edgeBase = resolveEdgeBaseUrl(supabaseUrl, overrideEdgeBaseUrl)
        if (edgeBase.isBlank() || supabaseAnonKey.isBlank()) {
            return@withContext PaystackBusinessBankVerifyResult(
                success = false,
                isConventionalBank = true,
                isVerifiedBusinessAccount = false,
                bankName = resolvedBankName,
                bankCode = cleanBankCode,
                accountNumber = cleanAcc,
                message = "Connect Supabase Cloud URL & Anon Key so Paystack can authenticate your Business Account live."
            )
        }

        val endpoint = "$edgeBase/paystack-subaccount"
        if (!AppDefenseManager.isTrustedHttpsUrl(endpoint)) {
            return@withContext PaystackBusinessBankVerifyResult(
                success = false,
                isConventionalBank = true,
                message = "Account verification endpoint must use HTTPS."
            )
        }
        val payload = JSONObject().apply {
            put("action", "resolve_business_account")
            put("business_name", AppDefenseManager.sanitizeTextInput(businessName, 80))
            put("bank_code", cleanBankCode)
            put("account_number", cleanAcc)
            if (enteredAccountName.isNotBlank()) {
                put("entered_account_name", AppDefenseManager.sanitizeTextInput(enteredAccountName, 80))
            }
        }
        try {
            val req = Request.Builder()
                .url(endpoint)
                .addSupabasePublicAuth(supabaseAnonKey)
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw.ifBlank { "{}" }) }.getOrDefault(JSONObject())
                val resolvedName = json.optString("resolved_account_name", "")
                    .ifBlank { json.optJSONObject("data")?.optString("account_name").orEmpty() }
                    .trim()
                val isConv = json.optBoolean("is_conventional_bank", isConventionalNigerianBank(cleanBankCode))
                val isBiz = if (json.has("is_verified_business_account")) {
                    json.optBoolean("is_verified_business_account", false)
                } else {
                    looksLikeCorporateBusinessAccountName(resolvedName, businessName)
                }
                val ok = resp.isSuccessful && json.optBoolean("status", false) && resolvedName.isNotBlank() && isConv && isBiz
                val msg = json.optString("message").ifBlank {
                    when {
                        !isConv -> "Account must be with a conventional Nigerian commercial bank."
                        resolvedName.isBlank() -> "Paystack could not resolve NUBAN account ($cleanAcc) at $resolvedBankName."
                        !isBiz -> "Resolved '$resolvedName', which appears non-corporate. Please enter your registered business/corporate account name."
                        else -> "✅ Authenticated Corporate Business Account: $resolvedName ($resolvedBankName)"
                    }
                }
                PaystackBusinessBankVerifyResult(
                    success = ok,
                    isConventionalBank = isConv,
                    isVerifiedBusinessAccount = isBiz,
                    resolvedAccountName = resolvedName,
                    bankName = resolvedBankName,
                    bankCode = cleanBankCode,
                    accountNumber = cleanAcc,
                    message = msg
                )
            }
        } catch (e: Exception) {
            PaystackBusinessBankVerifyResult(
                success = false,
                isConventionalBank = true,
                isVerifiedBusinessAccount = false,
                bankName = resolvedBankName,
                bankCode = cleanBankCode,
                accountNumber = cleanAcc,
                message = "Could not reach Paystack account verification service: ${e.message ?: "Network error"}"
            )
        }
    }

    suspend fun chargeSavedCardAuthorization(
        supabaseUrl: String,
        supabaseAnonKey: String,
        overrideEdgeBaseUrl: String,
        orderId: String,
        authorizationCode: String,
        customerId: String,
        customerEmail: String,
        customerName: String,
        customerPhone: String,
        amountNaira: Double,
        reference: String
    ): PaystackVerifyResult = withContext(Dispatchers.IO) {
        val edgeBase = resolveEdgeBaseUrl(supabaseUrl, overrideEdgeBaseUrl)
        if (edgeBase.isBlank() || supabaseAnonKey.isBlank()) {
            return@withContext PaystackVerifyResult(
                success = false,
                status = "config_missing",
                reference = reference,
                channel = "card",
                message = "Supabase connection required to charge saved card via Paystack."
            )
        }
        val endpoint = "$edgeBase/paystack-init"
        if (!AppDefenseManager.isTrustedHttpsUrl(endpoint)) {
            return@withContext PaystackVerifyResult(false, status = "error", reference = reference, message = "Endpoint must use HTTPS.")
        }
        val amountKobo = Math.round(amountNaira * 100.0).coerceAtLeast(100L)
        val safeEmail = customerEmail.takeIf { it.contains("@") }
            ?: formatShoppappCustomerEmail(customerPhone, reference)
        val payload = JSONObject().apply {
            put("action", "charge_authorization")
            put("authorization_code", authorizationCode.trim())
            put("order_id", orderId)
            put("customer_id", customerId)
            put("email", safeEmail)
            put("amount", amountKobo)
            put("reference", reference)
            put("customer_name", customerName)
            put("customer_phone", customerPhone)
            put("metadata", JSONObject().apply {
                put("order_id", orderId)
                put("customer_id", customerId)
                put("customer_name", customerName)
                put("customer_phone", customerPhone)
                put("customer_email", safeEmail)
                put("payment_mode", "SAVED_CARD_ONE_CLICK")
            })
        }
        try {
            val req = Request.Builder()
                .url(endpoint)
                .addSupabasePublicAuth(supabaseAnonKey)
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw.ifBlank { "{}" }) }.getOrDefault(JSONObject())
                val dataObj = json.optJSONObject("data") ?: JSONObject()
                val st = dataObj.optString("status", "").lowercase()
                val retRef = dataObj.optString("reference", reference).ifBlank { reference }
                if (resp.isSuccessful && json.optBoolean("status", false) && st == "success") {
                    return@withContext PaystackVerifyResult(
                        success = true,
                        status = "success",
                        amountNaira = amountNaira,
                        reference = retRef,
                        channel = "card",
                        message = "1-Click Saved Card payment confirmed & locked in Shoppapp Escrow!",
                        customerEmail = safeEmail
                    )
                }
                PaystackVerifyResult(
                    success = false,
                    status = st.ifBlank { "pending" },
                    reference = retRef,
                    channel = "card",
                    message = json.optString("message").ifBlank { "Saved card charge was not completed (status: ${st.ifBlank { "pending" }})." },
                    isInconclusive = st in setOf("pending", "ongoing", "processing", "queued", "")
                )
            }
        } catch (e: Exception) {
            PaystackVerifyResult(
                success = false,
                status = "network_error",
                reference = reference,
                channel = "card",
                message = e.message ?: "Network error during 1-click card charge.",
                isNetworkError = true
            )
        }
    }

    suspend fun callEscrowEndpoint(
        supabaseUrl: String,
        supabaseAnonKey: String,
        overrideEdgeBaseUrl: String,
        action: String,
        orderId: String = "",
        customerId: String = "",
        amountNaira: Double = 0.0,
        reason: String = "",
        bankName: String = "",
        accountNumber: String = "",
        accountName: String = "",
        adminPin: String = "",
        deliveryOtpHash: String = ""
    ): EscrowActionResult = withContext(Dispatchers.IO) {
        val edgeBase = resolveEdgeBaseUrl(supabaseUrl, overrideEdgeBaseUrl)
        if (edgeBase.isBlank() || supabaseAnonKey.isBlank()) {
            return@withContext EscrowActionResult(false, message = "Offline mode — escrow/wallet change queued locally.")
        }
        val endpoint = "$edgeBase/paystack-escrow"
        if (!AppDefenseManager.isTrustedHttpsUrl(endpoint)) {
            return@withContext EscrowActionResult(false, message = "Escrow endpoint requires HTTPS.")
        }
        val payload = JSONObject().apply {
            put("action", action)
            if (orderId.isNotBlank()) put("order_id", orderId)
            if (customerId.isNotBlank()) put("customer_id", customerId)
            if (amountNaira > 0.0) put("amount_naira", amountNaira)
            if (reason.isNotBlank()) put("reason", reason)
            if (bankName.isNotBlank()) put("bank_name", bankName)
            if (accountNumber.isNotBlank()) put("account_number", accountNumber)
            if (accountName.isNotBlank()) put("account_name", accountName)
            if (adminPin.isNotBlank()) put("admin_pin", adminPin)
            if (deliveryOtpHash.isNotBlank()) put("delivery_otp_hash", deliveryOtpHash)
        }
        try {
            val req = Request.Builder()
                .url(endpoint)
                .addSupabasePublicAuth(supabaseAnonKey)
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw.ifBlank { "{}" }) }.getOrDefault(JSONObject())
                val ok = resp.isSuccessful && json.optBoolean("status", false)
                EscrowActionResult(
                    success = ok,
                    message = json.optString("message").ifBlank { if (ok) "Escrow action completed" else "HTTP ${resp.code}" },
                    reference = json.optString("reference", ""),
                    remainingBalance = if (json.has("remaining_balance")) json.optDouble("remaining_balance") else null
                )
            }
        } catch (e: Exception) {
            EscrowActionResult(false, message = e.message ?: "Network error contacting paystack-escrow")
        }
    }

    suspend fun createCashlessPaystackPayment(
        supabaseUrl: String,
        supabaseAnonKey: String,
        overrideEdgeBaseUrl: String,
        orderId: String,
        customerId: String,
        customerName: String,
        customerPhone: String,
        customerEmail: String,
        paymentMode: com.example.data.model.CashlessPaymentMode,
        amountNaira: Double,
        deliveryZone: String = "",
        partnerId: String = "",
        partnerName: String = "",
        subaccountCode: String = "",
        partnerSplitNaira: Double = 0.0,
        partnerSplits: List<com.example.data.model.PartnerOrderSplit> = emptyList(),
        referenceOverride: String = "",
        callbackUrl: String = "depros://paystack-callback"
    ): PaystackOneTimeAccountResult = withContext(Dispatchers.IO) {
        if (amountNaira <= 0.0) {
            return@withContext PaystackOneTimeAccountResult(false, message = "Order amount must be greater than ₦0.")
        }
        val edgeBase = resolveEdgeBaseUrl(supabaseUrl, overrideEdgeBaseUrl)
        val ref = referenceOverride.ifBlank { generatePaystackReference(orderId) }
        val amountKobo = Math.round(amountNaira * 100.0).coerceAtLeast(100L)
        val partnerSplitKobo = Math.round(partnerSplitNaira * 100.0).coerceIn(0L, amountKobo)
        val adminSplitKobo = (amountKobo - partnerSplitKobo).coerceAtLeast(0L)
        val expiresMs = System.currentTimeMillis() + (30L * 60L * 1000L)

        if (edgeBase.isBlank() || supabaseAnonKey.isBlank()) {
            return@withContext PaystackOneTimeAccountResult(
                success = false,
                reference = ref,
                expiresAtMs = expiresMs,
                adminSplitKobo = adminSplitKobo,
                partnerSplitKobo = partnerSplitKobo,
                message = "Connect Supabase Cloud to generate live Paystack ${paymentMode.title}."
            )
        }

        val endpoint = "$edgeBase/create-paystack-payment"
        if (!AppDefenseManager.isTrustedHttpsUrl(endpoint)) {
            return@withContext PaystackOneTimeAccountResult(false, reference = ref, message = "Endpoint must use HTTPS.")
        }

        val partnerSplitsJsonStr = com.example.data.model.PartnerOrderSplit.listToJsonString(partnerSplits)
        val payload = JSONObject().apply {
            put("order_id", orderId)
            put("customer_id", customerId)
            put("customer_name", AppDefenseManager.sanitizeTextInput(customerName, 80))
            put("customer_phone", AppDefenseManager.sanitizeTextInput(customerPhone, 32))
            put("customer_email", customerEmail.takeIf { it.contains("@") } ?: buildCustomerReceiptEmail(customerPhone, "", ref))
            put("payment_mode", paymentMode.name)
            put("amount_kobo", amountKobo)
            put("amount_naira", amountNaira)
            put("delivery_zone", deliveryZone)
            put("partner_id", partnerId)
            put("partner_name", partnerName)
            put("subaccount_code", subaccountCode)
            put("partner_split_kobo", partnerSplitKobo)
            if (partnerSplitsJsonStr.isNotBlank()) {
                put("partner_splits_json", partnerSplitsJsonStr)
                put("partner_splits", JSONArray(partnerSplitsJsonStr))
            }
            put("reference", ref)
            put("callback_url", sanitizeAndroidCallbackUrl(callbackUrl))
        }

        try {
            val req = Request.Builder()
                .url(endpoint)
                .addSupabasePublicAuth(supabaseAnonKey)
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.code == 404) {
                    // Graceful fallback to existing paystack-init when new Edge Function is pending deployment
                    return@withContext if (paymentMode == com.example.data.model.CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT ||
                        paymentMode == com.example.data.model.CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT
                    ) {
                        generateOneTimePickupAccount(
                            supabaseUrl = supabaseUrl,
                            supabaseAnonKey = supabaseAnonKey,
                            overrideEdgeBaseUrl = overrideEdgeBaseUrl,
                            parentOrderId = orderId,
                            batchOrderId = orderId,
                            amountNaira = amountNaira,
                            customerName = customerName,
                            customerPhone = customerPhone,
                            supportEmail = customerEmail,
                            purpose = paymentMode.name
                        ).copy(
                            expiresAtMs = expiresMs,
                            adminSplitKobo = adminSplitKobo,
                            partnerSplitKobo = partnerSplitKobo
                        )
                    } else {
                        val initRes = initializeTransaction(
                            supabaseUrl = supabaseUrl,
                            supabaseAnonKey = supabaseAnonKey,
                            overrideEdgeBaseUrl = overrideEdgeBaseUrl,
                            orderId = orderId,
                            amountNaira = amountNaira,
                            customerName = customerName,
                            customerPhone = customerPhone,
                            supportEmail = customerEmail,
                            callbackUrl = callbackUrl,
                            referenceOverride = ref
                        )
                        PaystackOneTimeAccountResult(
                            success = initRes.success,
                            reference = initRes.reference,
                            authorizationUrl = initRes.authorizationUrl,
                            doorstepQrPayload = initRes.authorizationUrl,
                            expiresAtMs = expiresMs,
                            adminSplitKobo = adminSplitKobo,
                            partnerSplitKobo = partnerSplitKobo,
                            message = initRes.message
                        )
                    }
                }
                val raw = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw.ifBlank { "{}" }) }.getOrDefault(JSONObject())
                val ok = resp.isSuccessful && json.optBoolean("status", false)
                val acctNum = com.example.util.MerchantAppLauncher.sanitizeAccountNumberForClipboard(json.optString("account_number"))
                val bankName = json.optString("bank_name")
                val acctName = json.optString("account_name")
                val authUrl = json.optString("authorization_url")
                val qrPayload = json.optString("doorstep_qr_payload").ifBlank { authUrl }
                val retRef = json.optString("reference", ref).ifBlank { ref }
                if (!ok) {
                    return@withContext PaystackOneTimeAccountResult(
                        success = false,
                        reference = retRef,
                        message = json.optString("message").ifBlank { "Paystack HTTP ${resp.code}" }
                    )
                }
                PaystackOneTimeAccountResult(
                    success = true,
                    accountNumber = acctNum,
                    bankName = bankName,
                    accountName = acctName,
                    reference = retRef,
                    expiresAt = json.optString("expires_at_iso"),
                    expiresAtMs = expiresMs,
                    authorizationUrl = authUrl,
                    doorstepQrPayload = qrPayload,
                    adminSplitKobo = json.optLong("admin_split_kobo", adminSplitKobo),
                    partnerSplitKobo = json.optLong("partner_split_kobo", partnerSplitKobo),
                    message = if (acctNum.isNotBlank()) {
                        "30-min One-Time Account Ready: $acctNum ($bankName)"
                    } else {
                        "Paystack Checkout Ready (${paymentMode.title})"
                    }
                )
            }
        } catch (e: Exception) {
            PaystackOneTimeAccountResult(
                success = false,
                reference = ref,
                message = e.message ?: "Network error contacting create-paystack-payment"
            )
        }
    }

    suspend fun verifyDeliveryOtp(
        supabaseUrl: String,
        supabaseAnonKey: String,
        overrideEdgeBaseUrl: String,
        orderId: String,
        otp: String,
        gpsCoords: String = "",
        riderId: String = "dispatch_rider"
    ): EscrowActionResult = withContext(Dispatchers.IO) {
        val edgeBase = resolveEdgeBaseUrl(supabaseUrl, overrideEdgeBaseUrl)
        if (edgeBase.isBlank() || supabaseAnonKey.isBlank()) {
            return@withContext EscrowActionResult(false, message = "Offline — OTP verified locally.")
        }
        val endpoint = "$edgeBase/verify-delivery-otp"
        if (!AppDefenseManager.isTrustedHttpsUrl(endpoint)) {
            return@withContext EscrowActionResult(false, message = "HTTPS required.")
        }
        val payload = JSONObject().apply {
            put("order_id", orderId)
            put("otp", otp.filter { it.isDigit() }.take(4))
            if (gpsCoords.isNotBlank()) put("gps_coords", gpsCoords)
            put("rider_id", riderId)
        }
        try {
            val req = Request.Builder()
                .url(endpoint)
                .addSupabasePublicAuth(supabaseAnonKey)
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw.ifBlank { "{}" }) }.getOrDefault(JSONObject())
                val ok = resp.isSuccessful && json.optBoolean("status", false)
                EscrowActionResult(
                    success = ok,
                    message = json.optString("message").ifBlank { if (ok) "OTP Verified" else "HTTP ${resp.code}" },
                    reference = orderId
                )
            }
        } catch (e: Exception) {
            EscrowActionResult(false, message = e.message ?: "Network error verifying OTP")
        }
    }

    suspend fun processEscrowRelease(
        supabaseUrl: String,
        supabaseAnonKey: String,
        overrideEdgeBaseUrl: String,
        action: String, // "buyer_early_release" | "admin_force_release" | "cron_auto_release"
        orderId: String = "",
        adminPin: String = "",
        actorId: String = "system"
    ): EscrowActionResult = withContext(Dispatchers.IO) {
        val edgeBase = resolveEdgeBaseUrl(supabaseUrl, overrideEdgeBaseUrl)
        if (edgeBase.isBlank() || supabaseAnonKey.isBlank()) {
            return@withContext EscrowActionResult(false, message = "Offline — escrow release synced locally.")
        }
        val endpoint = "$edgeBase/process-escrow-releases"
        if (!AppDefenseManager.isTrustedHttpsUrl(endpoint)) {
            return@withContext EscrowActionResult(false, message = "HTTPS required.")
        }
        val payload = JSONObject().apply {
            put("action", action)
            if (orderId.isNotBlank()) put("order_id", orderId)
            if (adminPin.isNotBlank()) put("admin_pin", adminPin)
            put("actor_id", actorId)
        }
        try {
            val req = Request.Builder()
                .url(endpoint)
                .addSupabasePublicAuth(supabaseAnonKey)
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw.ifBlank { "{}" }) }.getOrDefault(JSONObject())
                val ok = resp.isSuccessful && json.optBoolean("status", false)
                EscrowActionResult(
                    success = ok,
                    message = json.optString("message").ifBlank { if (ok) "Escrow split payout executed" else "HTTP ${resp.code}" },
                    reference = orderId
                )
            }
        } catch (e: Exception) {
            EscrowActionResult(false, message = e.message ?: "Network error processing escrow release")
        }
    }

    suspend fun initiateEscrowRefund(
        supabaseUrl: String,
        supabaseAnonKey: String,
        overrideEdgeBaseUrl: String,
        action: String, // "freeze_dispute" | "execute_refund" | "submit_refund_claim"
        orderId: String,
        faultCategory: String = "",
        reason: String = "",
        photoUrl: String = "",
        actorId: String = "customer",
        refundChoice: String = "",
        bankName: String = "",
        accountNumber: String = "",
        accountName: String = "",
        mediaType: String = "IMAGE"
    ): EscrowActionResult = withContext(Dispatchers.IO) {
        val edgeBase = resolveEdgeBaseUrl(supabaseUrl, overrideEdgeBaseUrl)
        if (edgeBase.isBlank() || supabaseAnonKey.isBlank()) {
            return@withContext EscrowActionResult(false, message = "Offline — dispute/refund saved locally.")
        }
        val endpoint = "$edgeBase/initiate-escrow-refund"
        if (!AppDefenseManager.isTrustedHttpsUrl(endpoint)) {
            return@withContext EscrowActionResult(false, message = "HTTPS required.")
        }
        val payload = JSONObject().apply {
            put("action", action)
            put("order_id", orderId)
            if (faultCategory.isNotBlank()) put("fault_category", faultCategory)
            if (reason.isNotBlank()) put("reason", reason)
            if (photoUrl.isNotBlank()) put("photo_url", photoUrl)
            put("actor_id", actorId)
            if (refundChoice.isNotBlank()) put("refund_choice", refundChoice)
            if (bankName.isNotBlank()) put("customer_bank_name", bankName)
            if (accountNumber.isNotBlank()) put("customer_account_number", accountNumber)
            if (accountName.isNotBlank()) put("customer_account_name", accountName)
            if (mediaType.isNotBlank()) put("media_type", mediaType)
        }
        try {
            val req = Request.Builder()
                .url(endpoint)
                .addSupabasePublicAuth(supabaseAnonKey)
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw.ifBlank { "{}" }) }.getOrDefault(JSONObject())
                val ok = resp.isSuccessful && json.optBoolean("status", false)
                EscrowActionResult(
                    success = ok,
                    message = json.optString("message").ifBlank { if (ok) "Escrow dispute/refund updated" else "HTTP ${resp.code}" },
                    reference = json.optString("refund_reference", orderId)
                )
            }
        } catch (e: Exception) {
            EscrowActionResult(false, message = e.message ?: "Network error initiating escrow refund")
        }
    }

    fun buildEdgeFunctionSetupGuide(): String {
        return """
            === SHOPPAPP UNIFORM PAYSTACK & ESCROW MANUAL SETUP ===
            1. IN-APP MANUAL SETTINGS (Admin Control Room -> Store & Security):
               - Paystack Public Key: pk_live_... (or pk_test_...)
               - Primary Settlement Bank Name, 10-digit NUBAN & Account Name
               - Accepted Card Brands & Paystack Channels (card,bank,bank_transfer,ussd,qr,payattitude)
               - VIP Package Price & Rules (Admin Control Room -> Delivery Options)

            2. SUPABASE EDGE FUNCTION SECRETS (Supabase Dashboard -> Edge Functions -> Secrets):
               supabase secrets set PAYSTACK_SECRET_KEY=sk_live_xxxxxxxxx
               supabase secrets set ADMIN_ACTION_PIN=2468
               supabase secrets set CRON_SECRET=your_random_cron_secret
               supabase secrets set ADMIN_PAYSTACK_RECIPIENT_CODE=RCP_xxxxxxxxx
               (NEVER put sk_live_... inside GitHub or Android source code!)

            3. DEPLOY ALL 9 PAYSTACK & ESCROW EDGE FUNCTIONS (repo supabase/functions/):
               supabase functions deploy create-paystack-payment --no-verify-jwt
               supabase functions deploy paystack-webhook --no-verify-jwt
               supabase functions deploy verify-delivery-otp --no-verify-jwt
               supabase functions deploy process-escrow-releases --no-verify-jwt
               supabase functions deploy initiate-escrow-refund --no-verify-jwt
               supabase functions deploy paystack-init --no-verify-jwt
               supabase functions deploy paystack-verify --no-verify-jwt
               supabase functions deploy paystack-escrow --no-verify-jwt
               supabase functions deploy paystack-subaccount --no-verify-jwt

            4. PAYSTACK DASHBOARD -> Settings -> API Keys & Webhooks:
               - Webhook URL: https://<YOUR_PROJECT_REF>.supabase.co/functions/v1/paystack-webhook
               - Callback URL: depros://paystack-callback
        """.trimIndent()
    }
}
