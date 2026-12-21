package com.example.data.model

import androidx.compose.runtime.Immutable
import java.util.UUID

enum class CheckoutPaymentGroup(val title: String, val subtitle: String) {
    PAY_NOW_ONLINE(
        title = "Pay Now Online",
        subtitle = "Saved Cards, Paystack One-Time Virtual Account or Card / Bank / USSD"
    ),
    PAYMENT_ON_ARRIVAL(
        title = "Payment on Arrival (Cashless)",
        subtitle = "Pickup Station or Doorstep Delivery digital payment options"
    )
}

enum class ArrivalPaymentChannel(val label: String) {
    PICKUP_STATION("Pickup Station"),
    DOORSTEP_DELIVERY("Doorstep Delivery Payment")
}

enum class CashlessPaymentMode(val title: String, val subtitle: String, val isDoorstep: Boolean) {
    ONLINE_ONE_TIME_ACCOUNT(
        title = "Paystack One-Time Virtual Account",
        subtitle = "Instant single-use bank transfer (Paystack-Titan / Wema / Linked Banks) • 30:00 timer",
        isDoorstep = false
    ),
    ONLINE_CARD_USSD(
        title = "Paystack Instant Card / USSD / Bank Portal",
        subtitle = "Paystack Hosted Portal (Visa, Mastercard, Verve, Bank, USSD) • Held 1 hr post-delivery",
        isDoorstep = false
    ),
    SAVED_CARD(
        title = "Saved Card (1-Click Paystack)",
        subtitle = "One-tap tokenized card payment with Paystack protection",
        isDoorstep = false
    ),
    WALLET(
        title = "Shoppapp Wallet Balance",
        subtitle = "Instant payment using refunded / internal wallet balance",
        isDoorstep = false
    ),
    PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT(
        title = "Doorstep / Station One-Time Virtual Account",
        subtitle = "Transfer digitally on arrival (Zero Cash) before product inspection",
        isDoorstep = true
    ),
    PAY_ON_ARRIVAL_QR_LINK(
        title = "Doorstep / Station QR Code & Paystack Link",
        subtitle = "Scan rider/station QR or use Paystack link for Card / Transfer / USSD at handover",
        isDoorstep = true
    );

    val paymentGroup: CheckoutPaymentGroup
        get() = if (isDoorstep) CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL else CheckoutPaymentGroup.PAY_NOW_ONLINE

    fun isAllowedForGroup(group: CheckoutPaymentGroup): Boolean = when (group) {
        CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL ->
            this == PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT || this == PAY_ON_ARRIVAL_QR_LINK
        CheckoutPaymentGroup.PAY_NOW_ONLINE ->
            this == ONLINE_ONE_TIME_ACCOUNT || this == ONLINE_CARD_USSD || this == SAVED_CARD || this == WALLET
    }

    companion object {
        fun eligibleModesFor(group: CheckoutPaymentGroup): List<CashlessPaymentMode> = when (group) {
            CheckoutPaymentGroup.PAY_NOW_ONLINE ->
                listOf(ONLINE_ONE_TIME_ACCOUNT, ONLINE_CARD_USSD)
            CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL ->
                listOf(PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT, PAY_ON_ARRIVAL_QR_LINK)
        }

        fun fromDbOrName(raw: String?): CashlessPaymentMode {
            val clean = raw?.trim().orEmpty()
            if (clean.isBlank()) return ONLINE_ONE_TIME_ACCOUNT
            if (clean.contains("CONVENTIONAL", ignoreCase = true) ||
                clean.contains("OPAY", ignoreCase = true) ||
                clean.contains("MONIEPOINT", ignoreCase = true)
            ) {
                return ONLINE_ONE_TIME_ACCOUNT
            }
            return entries.firstOrNull { it.name.equals(clean, ignoreCase = true) }
                ?: ONLINE_ONE_TIME_ACCOUNT
        }
    }
}

@Immutable
data class CustomerEscrowTxSummary(
    val orderId: String,
    val stageLabel: String,
    val paymentChannel: String = "Paystack",
    val grossAmountNaira: Double,
    val adminProfitNaira: Double,
    val partnerPayoutNaira: Double,
    val timestampMillis: Long,
    val timestampFormatted: String,
    val releasedAtFormatted: String = "",
    val reference: String = ""
) {
    val paymentReference: String get() = reference
}

@Immutable
data class CustomerEscrowSummaryRow(
    val customerKey: String,
    val customerName: String,
    val customerPhone: String,
    val transactionCount: Int = 0,
    val ongoingEscrowNaira: Double = 0.0,
    val releasedNaira: Double = 0.0,
    val refundedNaira: Double = 0.0,
    val remainingEscrowBalanceNaira: Double = 0.0,
    val latestActivityMillis: Long = 0L,
    val latestTimestampFormatted: String = "",
    val transactions: List<CustomerEscrowTxSummary> = emptyList()
) {
    val customerId: String get() = customerKey
    val releasedEscrowNaira: Double get() = releasedNaira
    val refundedEscrowNaira: Double get() = refundedNaira
    val latestTimestampMillis: Long get() = latestActivityMillis
}

@Immutable
data class DailySalesCustomerAggregate(
    val dateYmd: String,
    val customerKey: String,
    val customerName: String,
    val customerPhone: String,
    val orderCount: Int,
    val dailyTotalNaira: Double,
    val paystackAdminProfitNaira: Double,
    val partnerPayoutShareNaira: Double,
    val latestTimestampMillis: Long = 0L,
    val latestOrderTimeFormatted: String = ""
) {
    val totalSalesNaira: Double get() = dailyTotalNaira
    val adminProfitNaira: Double get() = paystackAdminProfitNaira
    val partnerShareNaira: Double get() = partnerPayoutShareNaira
    val latestTransactionTimestamp: String get() = latestOrderTimeFormatted
}

@Immutable
data class DailySalesAggregateReport(
    val dateYmd: String,
    val totalDailySalesAllCustomers: Double,
    val expectedNextDayPaystackSplitTotal: Double,
    val adminTenPercentProfitTotal: Double,
    val partnerNetShareTotal: Double,
    val orderCount: Int,
    val perCustomerSales: List<DailySalesCustomerAggregate>
)

enum class CashlessEscrowState(val dbValue: String, val label: String) {
    UNPAID("unpaid", "Awaiting Digital Payment"),
    IN_ESCROW_AWAITING_DELIVERY("in_escrow_awaiting_delivery", "Locked in Escrow • Awaiting Delivery OTP"),
    IN_ESCROW_1HR_INSPECTION("in_escrow_1hr_inspection", "Delivered • 1-Hr Inspection Countdown"),
    RELEASED("released", "Released • Split Settled"),
    DISPUTED_HOLD("disputed_hold", "Disputed Hold • Auto-Release Halted"),
    REFUNDED("refunded", "Refunded via Paystack");

    companion object {
        fun fromDb(raw: String?): CashlessEscrowState {
            val norm = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.dbValue == norm || it.name.lowercase() == norm } ?: UNPAID
        }
    }
}

enum class EscrowStatus(val label: String) {
    NONE("Unpaid / Awaiting Digital Payment"),
    HELD("Locked in Escrow (1-Hr Post-Delivery Protection)"),
    DELIVERY_CONFIRMED("1-Hr Inspection Active"),
    RELEASED("Released — Admin & Partner Settled"),
    REFUNDED("Refunded via Paystack / Wallet"),
    DISPUTED("Disputed Hold — Auto-Release Halted")
}

enum class CheckoutPaymentOutcome(val title: String) {
    AWAITING_PAYMENT("Awaiting Payment"),
    PAYMENT_COMPLETED("Payment Completed"),
    PAYMENT_INCONCLUSIVE("Awaiting Doorstep or Pickup Payment"),
    FAILED_TRANSACTION("Failed Transaction")
}

@Immutable
data class CheckoutPaymentOutcomeState(
    val orderId: String = "",
    val outcome: CheckoutPaymentOutcome = CheckoutPaymentOutcome.AWAITING_PAYMENT,
    val headline: String = "",
    val detailMessage: String = "",
    val reference: String = "",
    val expectedNaira: Double = 0.0,
    val paidNaira: Double = 0.0,
    val channel: String = "",
    val isAmountMismatch: Boolean = false,
    val isNetworkDisruption: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
data class PayOnArrivalEligibilityConfig(
    val minNaira: Double = 2000.0,
    val maxNaira: Double = 200000.0,
    val eligibleZones: List<String> = DEFAULT_ELIGIBLE_ZONES
) {
    fun evaluateAmountOnly(totalNaira: Double): Pair<Boolean, String> {
        if (totalNaira < minNaira) {
            return false to "Pay on Arrival requires a minimum order of ₦${String.format(java.util.Locale.US, "%,.0f", minNaira)}."
        }
        if (totalNaira > maxNaira) {
            return false to "Orders above ₦${String.format(java.util.Locale.US, "%,.0f", maxNaira)} require Pay Now (Online Escrow) for cashless security."
        }
        return true to "Eligible for Cashless Pay on Arrival (₦${String.format(java.util.Locale.US, "%,.0f", minNaira)} – ₦${String.format(java.util.Locale.US, "%,.0f", maxNaira)})"
    }

    fun evaluate(totalNaira: Double, zoneOrAddress: String): Pair<Boolean, String> {
        val amountCheck = evaluateAmountOnly(totalNaira)
        if (!amountCheck.first) return amountCheck

        val cleanZone = zoneOrAddress.trim()
        if (cleanZone.isNotBlank() && eligibleZones.isNotEmpty()) {
            val matched = eligibleZones.any { token ->
                matchesZoneOrAddress(cleanZone, token)
            }
            if (!matched) {
                return false to "Delivery zone '$cleanZone' is outside Pay-on-Arrival coverage. Use Mode A: Pay Now."
            }
        }
        return amountCheck
    }

    companion object {
        const val DEFAULT_ELIGIBLE_ZONES_CSV: String =
            "All Nigerian States, Pickup Station, Lagos Mainland Same-Day, Lagos Mainland, South-West Express, South-West, Lagos, Abuja, Rivers, Port Harcourt, Ogun, Oyo, Osun, Ondo, Ekiti, Kwara, Delta, Edo, Anambra, Enugu, Abia, Imo, Akwa Ibom, Cross River, Bayelsa, Ebonyi, Kano, Kaduna, Plateau, Bauchi, Borno, Niger, Benue, Sokoto, Katsina, Kogi, Adamawa, Taraba, Nasarawa, Gombe, Jigawa, Kebbi, Yobe, Zamfara"

        val NON_POA_ELIGIBLE_DELIVERY_OPTION_IDS: Set<String> = setOf(
            "cond_pickup",
            "cond_express",
            "cond_vip"
        )

        fun isDeliveryOptionAllowedForZone(optionId: String, isZonePayOnArrivalCovered: Boolean): Boolean {
            if (isZonePayOnArrivalCovered) return true
            return optionId != "cond_doorstep" && optionId in NON_POA_ELIGIBLE_DELIVERY_OPTION_IDS
        }

        val DEFAULT_ELIGIBLE_ZONES: List<String> =
            DEFAULT_ELIGIBLE_ZONES_CSV.split(",").map { it.trim() }.filter { it.isNotBlank() }

        private val NIGERIA_STATE_CITY_ALIASES: Map<String, List<String>> = mapOf(
            "lagos" to listOf("ikeja", "yaba", "surulere", "festac", "oshodi", "agege", "vi", "victoria island", "ikoyi", "lekki", "ajah", "chevron", "lagos mainland", "lagos island"),
            "abuja" to listOf("fct", "fct abuja", "wuse", "maitama", "garki", "gwarinpa", "kubwa", "lugbe", "asokoro", "utako", "jabi", "abuja fct"),
            "rivers" to listOf("port harcourt", "portharcourt", "porthar-court", "port-harcourt", "rukpokwu", "eliozu", "gra phase", "obio akpor", "eleme", "south-south"),
            "oyo" to listOf("ibadan", "ogbomoso", "south-west"),
            "ogun" to listOf("abeokuta", "sagamu", "ota", "ijebu", "south-west"),
            "osun" to listOf("osogbo", "ife", "ilesa", "south-west"),
            "ondo" to listOf("akure", "owo", "south-west"),
            "ekiti" to listOf("ado ekiti", "ado-ekiti", "south-west"),
            "kwara" to listOf("ilorin", "offa", "south-west"),
            "delta" to listOf("warri", "asaba", "sapele", "effurun", "ughelli", "south-south"),
            "edo" to listOf("benin", "benin city", "auchi", "ekpoma", "south-south"),
            "anambra" to listOf("awka", "onitsha", "nnewi", "south-east"),
            "enugu" to listOf("enugu", "nsukka", "south-east"),
            "abia" to listOf("aba", "umuahia", "south-east"),
            "imo" to listOf("owerri", "orlu", "south-east"),
            "akwa ibom" to listOf("uyo", "eket", "ikot ekpene", "south-south"),
            "cross river" to listOf("calabar", "ikom", "south-south"),
            "bayelsa" to listOf("yenagoa", "south-south"),
            "ebonyi" to listOf("abakaliki", "south-east"),
            "kano" to listOf("kano", "northern region"),
            "kaduna" to listOf("kaduna", "zaria", "kafanchan", "northern region"),
            "plateau" to listOf("jos", "bukuru", "northern region"),
            "bauchi" to listOf("bauchi", "northern region"),
            "borno" to listOf("maiduguri", "northern region"),
            "niger" to listOf("minna", "suleja", "bida", "northern region"),
            "benue" to listOf("makurdi", "gboko", "otukpo", "northern region"),
            "sokoto" to listOf("sokoto", "northern region"),
            "katsina" to listOf("katsina", "funtua", "northern region"),
            "kogi" to listOf("lokoja", "okene", "northern region"),
            "adamawa" to listOf("yola", "mubi", "northern region"),
            "taraba" to listOf("jalingo", "northern region"),
            "nasarawa" to listOf("lafia", "keffi", "northern region"),
            "gombe" to listOf("gombe", "northern region"),
            "jigawa" to listOf("dutse", "northern region"),
            "kebbi" to listOf("birnin kebbi", "northern region"),
            "yobe" to listOf("damaturu", "potiskum", "northern region"),
            "zamfara" to listOf("gusau", "northern region"),
            "pickup station" to listOf("shoppapp pickup station", "pickup hub", "all nigerian states")
        )

        private val NATIONWIDE_TOKENS = setOf(
            "all", "all states", "all nigerian states", "nigeria", "nationwide", "all cities", "all zones"
        )

        private fun normalizeLocationText(raw: String): String {
            return raw.lowercase(java.util.Locale.US)
                .replace("-", " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        }

        private fun isDomesticNigerianLocation(normalizedTarget: String): Boolean {
            if (normalizedTarget.contains("international") ||
                normalizedTarget.contains("dhl") ||
                normalizedTarget.contains("fedex")
            ) {
                return false
            }
            if (normalizedTarget.contains("pickup") || normalizedTarget.contains("nigerian states")) {
                return true
            }
            return NIGERIA_STATE_CITY_ALIASES.any { (state, aliases) ->
                normalizedTarget.contains(state) || aliases.any { normalizedTarget.contains(it) }
            }
        }

        fun matchesZoneOrAddress(targetText: String, rawToken: String): Boolean {
            val cleanTok = normalizeLocationText(rawToken)
            val cleanTarget = normalizeLocationText(targetText)
            if (cleanTok.isBlank() || cleanTarget.isBlank()) return false

            if (cleanTok in NATIONWIDE_TOKENS) {
                return isDomesticNigerianLocation(cleanTarget)
            }
            if (cleanTarget.contains(cleanTok)) return true
            val compactTarget = cleanTarget.replace(" ", "")
            val compactTok = cleanTok.replace(" ", "")
            if (compactTok.length >= 4 && compactTarget.contains(compactTok)) return true

            // Keep Lagos Mainland vs Lagos Island distinct when an admin restricts one of them
            if (cleanTok.contains("lagos mainland") && cleanTarget.contains("lagos island") && !cleanTarget.contains("lagos mainland")) {
                return false
            }
            if (cleanTok.contains("lagos island") && cleanTarget.contains("lagos mainland") && !cleanTarget.contains("lagos island")) {
                return false
            }

            // Resolve city <-> state aliases in both directions (e.g., "Port Harcourt" <-> "Rivers")
            NIGERIA_STATE_CITY_ALIASES.forEach { (state, aliases) ->
                val tokenNamesState = cleanTok == state || aliases.any { cleanTok.contains(it) || it.replace(" ", "") == compactTok }
                val targetNamesState = cleanTarget.contains(state) || aliases.any { cleanTarget.contains(it) || compactTarget.contains(it.replace(" ", "")) }
                if (tokenNamesState && targetNamesState) return true
            }
            return false
        }
    }
}

@Immutable
data class PartnerSubaccountRule(
    val partnerId: String,
    val businessName: String,
    val subaccountCode: String = "",
    val recipientCode: String = "",
    val bankName: String = "",
    val bankCode: String = "",
    val accountNumber: String = "",
    val splitType: String = "percentage",
    val splitValue: Double = 85.0,
    val adminFeePercent: Double = 15.0,
    val isActive: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
data class EscrowPayoutRecord(
    val id: String = "PAY-${UUID.randomUUID().toString().take(8).uppercase()}",
    val payoutKey: String,
    val orderId: String,
    val recipientType: String, // "ADMIN" or "PARTNER"
    val partnerId: String = "",
    val partnerName: String = "",
    val recipientCode: String = "",
    val subaccountCode: String = "",
    val amountNaira: Double = 0.0,
    val paystackTransferRef: String = "",
    val status: String = "success",
    val triggerSource: String = "cron",
    val createdAt: Long = System.currentTimeMillis()
)

fun formatTimestampSeconds(millis: Long): String {
    if (millis <= 0L) return "—"
    return java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date(millis))
}

@Immutable
data class EscrowAuditLogEntry(
    val id: String = "AUD-${UUID.randomUUID().toString().take(8).uppercase()}",
    val orderId: String = "",
    val actorRole: String = "SYSTEM",
    val actorId: String = "",
    val action: String = "",
    val summary: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val partnerId: String = "",
    val beforeState: String = "",
    val afterState: String = ""
)

@Immutable
data class IntervalEscrowBreakdown(
    val period: SalesReportPeriod,
    val grossSalesNaira: Double = 0.0,
    val adminSplitShareNaira: Double = 0.0,
    val partnerSplitShareNaira: Double = 0.0,
    val unitsSold: Int = 0,
    val orderCount: Int = 0
)

@Immutable
data class EscrowTimelineEvent(
    val id: String,
    val timestampMillis: Long,
    val timestampFormatted: String,
    val partnerId: String,
    val partnerName: String,
    val orderId: String,
    val eventType: String,
    val description: String,
    val grossNaira: Double = 0.0,
    val adminSplitNaira: Double = 0.0,
    val partnerSplitNaira: Double = 0.0,
    val statusBadge: String = ""
)

@Immutable
data class AdminMasterEscrowMetrics(
    val period: SalesReportPeriod = SalesReportPeriod.MONTHLY,
    val partnerFilterId: String? = null,
    val totalLockedInEscrowNaira: Double = 0.0,
    val activeWaitingDeliveryNaira: Double = 0.0,
    val activeOneHourInspectionNaira: Double = 0.0,
    val frozenDisputedFundsNaira: Double = 0.0,
    val dailySplitReleasedAdminNaira: Double = 0.0,
    val dailySplitReleasedPartnerNaira: Double = 0.0,
    val totalUnitsSold: Int = 0,
    val totalSalesGrossNaira: Double = 0.0,
    val adminSplitPerProductAvgNaira: Double = 0.0,
    val adminTotalSplitShareNaira: Double = 0.0,
    val partnerSplitPerProductAvgNaira: Double = 0.0,
    val partnerTotalSplitShareNaira: Double = 0.0,
    val intervalBreakdowns: List<IntervalEscrowBreakdown> = emptyList(),
    val activityStream: List<EscrowTimelineEvent> = emptyList()
)

@Immutable
data class SavedPaymentCard(
    val id: String = "CARD-${UUID.randomUUID().toString().take(8).uppercase()}",
    val customerId: String,
    val customerEmail: String,
    val customerPhone: String = "",
    val authorizationCode: String,
    val cardBrand: String = "Card",
    val last4: String,
    val expMonth: String = "",
    val expYear: String = "",
    val bankName: String = "",
    val signature: String = "",
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Immutable
data class PartnerOrderSplit(
    val partnerId: String,
    val partnerName: String = "",
    val grossAmount: Double = 0.0,
    val commissionPercent: Double = 10.0,
    val adminCommissionAmount: Double = 0.0,
    val partnerNetAmount: Double = 0.0,
    val unitsCount: Int = 1,
    val subaccountCode: String = "",
    val recipientCode: String = "",
    val itemsLabel: String = ""
) {
    val itemCount: Int get() = unitsCount
    val itemsSummary: String get() = itemsLabel

    fun toJsonObject(): org.json.JSONObject = org.json.JSONObject().apply {
        put("partnerId", partnerId)
        put("partnerName", partnerName)
        put("grossAmount", grossAmount)
        put("commissionPercent", commissionPercent)
        put("adminCommissionAmount", adminCommissionAmount)
        put("partnerNetAmount", partnerNetAmount)
        put("unitsCount", unitsCount)
        put("itemCount", unitsCount)
        put("subaccountCode", subaccountCode)
        put("recipientCode", recipientCode)
        put("itemsLabel", itemsLabel)
        put("itemsSummary", itemsLabel)
    }

    companion object {
        fun listToJsonString(list: List<PartnerOrderSplit>): String {
            if (list.isEmpty()) return ""
            val arr = org.json.JSONArray()
            list.forEach { arr.put(it.toJsonObject()) }
            return arr.toString()
        }

        fun listFromJsonString(raw: String?): List<PartnerOrderSplit> {
            val clean = raw?.trim().orEmpty()
            if (clean.isBlank() || clean == "null") return emptyList()
            return runCatching {
                val arr = org.json.JSONArray(clean)
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val pid = o.optString("partnerId", o.optString("partner_id", "")).trim()
                    if (pid.isBlank()) return@mapNotNull null
                    val units = o.optInt(
                        "unitsCount",
                        o.optInt("itemCount", o.optInt("item_count", 1))
                    ).coerceAtLeast(1)
                    val label = o.optString(
                        "itemsLabel",
                        o.optString("itemsSummary", o.optString("items_summary", ""))
                    )
                    PartnerOrderSplit(
                        partnerId = pid,
                        partnerName = o.optString("partnerName", o.optString("partner_name", pid)).trim(),
                        grossAmount = o.optDouble("grossAmount", o.optDouble("gross_amount", 0.0)),
                        commissionPercent = o.optDouble("commissionPercent", o.optDouble("commission_percent", 10.0)),
                        adminCommissionAmount = o.optDouble("adminCommissionAmount", o.optDouble("admin_commission_amount", 0.0)),
                        partnerNetAmount = o.optDouble("partnerNetAmount", o.optDouble("partner_net_amount", 0.0)),
                        unitsCount = units,
                        subaccountCode = o.optString("subaccountCode", o.optString("subaccount_code", "")).trim(),
                        recipientCode = o.optString("recipientCode", o.optString("recipient_code", "")).trim(),
                        itemsLabel = label
                    )
                }
            }.getOrDefault(emptyList())
        }
    }
}

@Immutable
data class PartnerEscrowTransactionRow(
    val orderId: String,
    val partnerId: String,
    val partnerName: String = "",
    val customerName: String = "",
    val itemsSummary: String = "",
    val unitsCount: Int = 1,
    val grossAmount: Double = 0.0,
    val adminCommissionAmount: Double = 0.0,
    val partnerNetAmount: Double = 0.0,
    val escrowStatus: EscrowStatus = EscrowStatus.NONE,
    val cashlessState: CashlessEscrowState = CashlessEscrowState.UNPAID,
    val paymentModeLabel: String = "",
    val paymentReference: String = "",
    val payoutStatus: String = "",
    val payoutRef: String = "",
    val heldAt: Long = 0L,
    val releaseAfterAt: Long = 0L,
    val releasedAt: Long = 0L,
    val slaExpiresAt: Long = 0L,
    val commissionForfeited: Boolean = false
)

@Immutable
data class PartnerEscrowDashboardSummary(
    val partnerId: String = "",
    val partnerName: String = "",
    val subaccountCode: String = "",
    val recipientCode: String = "",
    val totalOrdersCount: Int = 0,
    val totalUnitsSold: Int = 0,
    val grossSalesNaira: Double = 0.0,
    val adminCommissionNaira: Double = 0.0,
    val lockedInEscrowNaira: Double = 0.0,
    val releasedToPartnerNaira: Double = 0.0,
    val disputedHoldNaira: Double = 0.0,
    val refundedNaira: Double = 0.0,
    val awaitingPaymentNaira: Double = 0.0,
    val lastReleasedAt: Long = 0L,
    val transactions: List<PartnerEscrowTransactionRow> = emptyList(),
    val payouts: List<EscrowPayoutRecord> = emptyList(),
    val partnerLogoUrl: String = "",
    val adminSplitPerProductAvgNaira: Double = 0.0,
    val partnerSplitPerProductAvgNaira: Double = 0.0,
    val dailySplitReleaseNaira: Double = 0.0,
    val offlineSoldUnits: Int = 0,
    val notRemovedFromCatalogUnits: Int = 0,
    val remainingInventoryUnits: Int = 0,
    val hostingFeeStatus: String = "PAID",
    val catalogLockReason: String = "",
    val intervalBreakdowns: List<IntervalEscrowBreakdown> = emptyList(),
    val activityFeed: List<EscrowTimelineEvent> = emptyList()
)

enum class PartnerMouActivationStatus {
    INACTIVE_NO_CUSTOMER,
    INACTIVE_NO_MOU,
    INACTIVE_MOU_PENDING,
    ACTIVE_MOU_FINALIZED
}

@Immutable
data class PartnerMouActivationState(
    val status: PartnerMouActivationStatus = PartnerMouActivationStatus.INACTIVE_NO_CUSTOMER,
    val isActive: Boolean = false,
    val matchedPartner: PartnerOrganization? = null,
    val allMatchedPartners: List<PartnerOrganization> = emptyList(),
    val statusLabel: String = "Inactive — Partnership MOU not signed yet",
    val helperMessage: String = ""
)

@Immutable
data class EscrowLedgerEntry(
    val id: String,
    val orderId: String,
    val customerId: String,
    val customerPhone: String = "",
    val partnerId: String = "",
    val partnerName: String = "",
    val grossAmount: Double = 0.0,
    val platformFeeAmount: Double = 0.0,
    val vendorPayoutAmount: Double = 0.0,
    val paymentReference: String = "",
    val paymentMode: String = CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT.name,
    val cashlessState: CashlessEscrowState = CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY,
    val status: EscrowStatus = EscrowStatus.HELD,
    val heldAt: Long = System.currentTimeMillis(),
    val deliveredAt: Long = 0L,
    val otpVerifiedAt: Long = 0L,
    val otpGpsCoords: String = "",
    val releaseAfterAt: Long = System.currentTimeMillis() + (60L * 60L * 1000L),
    val releasedAt: Long = 0L,
    val refundedAt: Long = 0L,
    val disputeFlag: Boolean = false,
    val disputeCategory: String = "",
    val disputePhotoUri: String = "",
    val note: String = "",
    val partnerSplits: List<PartnerOrderSplit> = emptyList()
)

enum class WalletTransactionType(val label: String) {
    REFUND_CREDIT("Order Refund Credit"),
    ORDER_DEBIT("Checkout Wallet Payment"),
    WALLET_TOPUP("Wallet Top-Up"),
    WITHDRAWAL_REQUEST("Bank Withdrawal Request"),
    WITHDRAWAL_PAID("Bank Withdrawal Completed")
}

@Immutable
data class UserWallet(
    val customerId: String = "",
    val customerEmail: String = "",
    val customerPhone: String = "",
    val balanceNaira: Double = 0.0,
    val lockedEscrowNaira: Double = 0.0,
    val totalRefundedNaira: Double = 0.0,
    val totalWithdrawnNaira: Double = 0.0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
data class WalletTransaction(
    val id: String = "WTX-${UUID.randomUUID().toString().take(8).uppercase()}",
    val customerId: String = "",
    val orderId: String = "",
    val type: WalletTransactionType = WalletTransactionType.REFUND_CREDIT,
    val amountNaira: Double = 0.0,
    val reference: String = "",
    val status: String = "COMPLETED",
    val bankName: String = "",
    val accountNumber: String = "",
    val accountName: String = "",
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class PersistedCheckoutSnapshot(
    val stepName: String = "",
    val paymentMethodName: String = PaymentMethod.PAYSTACK.name,
    val cashlessPaymentMode: String = CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT.name,
    val paymentReference: String = "",
    val senderName: String = "",
    val pendingOrderId: String = "",
    val isSubmissionFailedOrInterrupted: Boolean = false,
    val deliveryConditionId: String = "",
    val deliveryZoneId: String = "",
    val receiptUri: String = "",
    val virtualAccountNumber: String = "",
    val virtualBankName: String = "",
    val virtualAccountName: String = "",
    val virtualAccountExpiresAtMs: Long = 0L,
    val doorstepQrPayload: String = "",
    val doorstepPaymentUrl: String = "",
    val useWalletBalance: Boolean = false,
    val walletAppliedNaira: Double = 0.0,
    val selectedSavedCardId: String = "",
    val saveCardForFuture: Boolean = true,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

enum class CustomerDeliveryPaymentFlow(val title: String, val shortBadge: String) {
    ONLINE_INSTANT_PAYMENT(
        title = "Online Instant Payment",
        shortBadge = "Online Instant Payment"
    ),
    POA_PICKUP_STATION(
        title = "Payment on Arrival — Pickup Station Delivery",
        shortBadge = "Pay on Arrival • Pickup Station"
    ),
    POA_DOORSTEP_DELIVERY(
        title = "Payment on Arrival — Doorstep Delivery",
        shortBadge = "Pay on Arrival • Doorstep"
    )
}

enum class OrderTrafficStage(
    val title: String,
    val shortLabel: String,
    val sectionLabel: String
) {
    ORDER_RECEIVED("Order Received & Queued", "Order Received", "TRANSIT"),
    ARRIVED_AIRPORT("Arrives Airport", "Arrives Airport", "TRANSIT"),
    PICKED_UP_BY_COURIER("Picked Up by Courier Agent", "Picked Up by Courier", "TRANSIT"),
    ARRIVED_WAREHOUSE_SORTING("Arrives Warehouse for Sorting & Packaging", "Arrives Warehouse (Sorting)", "TRANSIT"),
    ENROUTE_TO_PICKUP_STATION("Enroute to Pickup Station", "Enroute Pickup Station", "TRANSIT"),
    ARRIVED_PICKUP_STATION("Arrives Pickup Station", "Arrives Pickup Station", "TRANSIT"),
    READY_FOR_PICKUP("Order Ready for Pickup", "Order Ready for Pickup", "TRANSIT"),
    ORDER_DISPATCHED("Order Dispatched", "Order Dispatched", "TRANSIT"),
    ARRIVED_DELIVERY_ADDRESS("Order Arrives Delivery Address", "Arrives Delivery Address", "TRANSIT"),
    PAYMENT_ACTIVATION("Payment Activation (1-Time Acct / QR / Card)", "Payment Activation", "PAYMENT"),
    PAYSTACK_RELEASE_PIN("Paystack Release of 4-Digit PIN After Payment", "Paystack Release 4-Digit PIN", "PAYMENT"),
    CUSTOMER_RELEASE_PIN_STAFF("Customer Release 4-Digit PIN to Pickup Station Staff", "Customer Release PIN -> Staff", "PIN"),
    CUSTOMER_RELEASE_PIN_RIDER("Customer Release 4-Digit PIN to Doorstep Rider", "Customer Release PIN -> Rider", "PIN"),
    PIN_SENT_TO_PAYSTACK("4-Digit PIN Sent to Paystack", "4-Digit PIN Sent to Paystack", "PIN"),
    DELIVERED_PIN_CONFIRMED("Order Delivered Successfully (4-Digit PIN Confirmed)", "Delivered (PIN Confirmed)", "DELIVERY"),
    ESCROW_LOCKED("Escrow Locked", "Escrow Locked", "ESCROW"),
    ESCROW_RELEASED_CUSTOMER("Escrow Released by Customer", "Released by Customer", "ESCROW"),
    ESCROW_RELEASED_ADMIN("Escrow Released by Admin", "Released by Admin", "ESCROW"),
    ESCROW_RELEASED_PAYSTACK("Escrow Released by Paystack", "Released by Paystack", "ESCROW"),
    DISPUTE_REPORTED_REFUND("Dispute Reported for Refund", "Dispute Reported", "DISPUTE"),
    ESCROW_FROZEN("Escrow Frozen", "Escrow Frozen", "DISPUTE"),
    DISPUTE_SETTLED("Dispute Settled", "Dispute Settled", "DISPUTE");

    companion object {
        fun stagesForFlow(
            flow: CustomerDeliveryPaymentFlow,
            isOnlinePickupStation: Boolean = false
        ): List<OrderTrafficStage> {
            val escrowAndDisputeStages = listOf(
                ESCROW_RELEASED_CUSTOMER,
                ESCROW_RELEASED_ADMIN,
                ESCROW_RELEASED_PAYSTACK,
                DISPUTE_REPORTED_REFUND,
                ESCROW_FROZEN,
                DISPUTE_SETTLED
            )
            return when (flow) {
                CustomerDeliveryPaymentFlow.ONLINE_INSTANT_PAYMENT -> {
                    val transit = if (isOnlinePickupStation) {
                        listOf(
                            ARRIVED_AIRPORT,
                            PICKED_UP_BY_COURIER,
                            ARRIVED_WAREHOUSE_SORTING,
                            ENROUTE_TO_PICKUP_STATION,
                            ARRIVED_PICKUP_STATION,
                            READY_FOR_PICKUP
                        )
                    } else {
                        listOf(
                            ARRIVED_AIRPORT,
                            PICKED_UP_BY_COURIER,
                            ARRIVED_WAREHOUSE_SORTING,
                            ORDER_DISPATCHED,
                            ARRIVED_DELIVERY_ADDRESS
                        )
                    }
                    val pinStage = if (isOnlinePickupStation) CUSTOMER_RELEASE_PIN_STAFF else CUSTOMER_RELEASE_PIN_RIDER
                    transit + listOf(
                        PAYSTACK_RELEASE_PIN,
                        pinStage,
                        PIN_SENT_TO_PAYSTACK,
                        DELIVERED_PIN_CONFIRMED,
                        ESCROW_LOCKED
                    ) + escrowAndDisputeStages
                }

                CustomerDeliveryPaymentFlow.POA_PICKUP_STATION -> listOf(
                    ARRIVED_AIRPORT,
                    PICKED_UP_BY_COURIER,
                    ARRIVED_WAREHOUSE_SORTING,
                    ENROUTE_TO_PICKUP_STATION,
                    ARRIVED_PICKUP_STATION,
                    READY_FOR_PICKUP,
                    PAYMENT_ACTIVATION,
                    PAYSTACK_RELEASE_PIN,
                    CUSTOMER_RELEASE_PIN_STAFF,
                    PIN_SENT_TO_PAYSTACK,
                    DELIVERED_PIN_CONFIRMED,
                    ESCROW_LOCKED
                ) + escrowAndDisputeStages

                CustomerDeliveryPaymentFlow.POA_DOORSTEP_DELIVERY -> listOf(
                    ARRIVED_AIRPORT,
                    PICKED_UP_BY_COURIER,
                    ARRIVED_WAREHOUSE_SORTING,
                    ORDER_DISPATCHED,
                    ARRIVED_DELIVERY_ADDRESS,
                    PAYMENT_ACTIVATION,
                    PAYSTACK_RELEASE_PIN,
                    CUSTOMER_RELEASE_PIN_RIDER,
                    PIN_SENT_TO_PAYSTACK,
                    DELIVERED_PIN_CONFIRMED,
                    ESCROW_LOCKED
                ) + escrowAndDisputeStages
            }
        }
    }
}

@Immutable
data class OrderTrafficEvent(
    val stage: OrderTrafficStage,
    val timestampMillis: Long = System.currentTimeMillis(),
    val actorRole: String = "ADMIN",
    val note: String = ""
) {
    fun toJsonObject(): org.json.JSONObject = org.json.JSONObject().apply {
        put("stage", stage.name)
        put("timestampMillis", timestampMillis)
        put("actorRole", actorRole)
        put("note", note)
    }

    companion object {
        fun listToJsonString(events: List<OrderTrafficEvent>): String {
            if (events.isEmpty()) return ""
            val arr = org.json.JSONArray()
            events.forEach { arr.put(it.toJsonObject()) }
            return arr.toString()
        }

        fun listFromJsonString(raw: String?): List<OrderTrafficEvent> {
            val clean = raw?.trim().orEmpty()
            if (clean.isBlank() || clean == "null") return emptyList()
            return runCatching {
                val arr = org.json.JSONArray(clean)
                (0 until arr.length()).mapNotNull { idx ->
                    val o = arr.optJSONObject(idx) ?: return@mapNotNull null
                    val stageName = o.optString("stage", "")
                    val stage = OrderTrafficStage.entries.firstOrNull { it.name == stageName }
                        ?: return@mapNotNull null
                    OrderTrafficEvent(
                        stage = stage,
                        timestampMillis = o.optLong("timestampMillis", 0L),
                        actorRole = o.optString("actorRole", "ADMIN"),
                        note = o.optString("note", "")
                    )
                }
            }.getOrDefault(emptyList())
        }
    }
}

@Immutable
data class OrderPartnerBadgeInfo(
    val partnerId: String,
    val badgeIcon: String,
    val badgeLabel: String,
    val businessName: String,
    val isOfficialStorefront: Boolean = false
)

fun formatDayDateTimeSeconds(millis: Long): String {
    if (millis <= 0L) return "—"
    return java.text.SimpleDateFormat("EEE, dd MMM yyyy • HH:mm:ss", java.util.Locale.US)
        .format(java.util.Date(millis))
}

