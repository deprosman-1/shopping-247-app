package com.example.data.model

import androidx.compose.runtime.Immutable
import java.util.UUID

enum class CashlessPaymentMode(val title: String, val subtitle: String, val isDoorstep: Boolean) {
    ONLINE_ONE_TIME_ACCOUNT(
        title = "Paystack One-Time Virtual Account",
        subtitle = "Instant single-use bank transfer (Paystack-Titan / Wema / Linked Banks) • 30:00 timer",
        isDoorstep = false
    ),
    ONLINE_ADMIN_CONVENTIONAL_OPAY_MONIEPOINT(
        title = "OPay / Moniepoint -> Admin Conventional Account (Shoppapp)",
        subtitle = "For OPay & Moniepoint merchants/POS • Sent to Admin (Shoppapp) Bank -> 1-Hr Escrow",
        isDoorstep = false
    ),
    ONLINE_CARD_USSD(
        title = "Paystack Instant Card / USSD (Admin Shoppapp Escrow)",
        subtitle = "Visa, Mastercard & Verve via Paystack • Held 1 hr post-delivery before releasing to Shoppapp",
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
        title = "Doorstep One-Time Virtual Account",
        subtitle = "Inspect sealed parcel at delivery & transfer to 30-min Paystack account",
        isDoorstep = true
    ),
    PAY_ON_ARRIVAL_QR_LINK(
        title = "Doorstep QR Code / SMS Paystack Link",
        subtitle = "Scan rider QR or use SMS Paystack link for Card / Transfer / USSD at doorstep",
        isDoorstep = true
    )
}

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

@Immutable
data class PayOnArrivalEligibilityConfig(
    val minNaira: Double = 2000.0,
    val maxNaira: Double = 200000.0,
    val eligibleZones: List<String> = listOf(
        "Lagos",
        "Abuja",
        "Rivers",
        "Ogun",
        "Oyo",
        "Kano",
        "Enugu",
        "Pickup Station"
    )
) {
    fun evaluate(totalNaira: Double, zoneOrAddress: String): Pair<Boolean, String> {
        if (totalNaira < minNaira) {
            return false to "Pay on Arrival requires a minimum order of ₦${String.format(java.util.Locale.US, "%,.0f", minNaira)}."
        }
        if (totalNaira > maxNaira) {
            return false to "Orders above ₦${String.format(java.util.Locale.US, "%,.0f", maxNaira)} require Pay Now (Online Escrow) for cashless security."
        }
        val cleanZone = zoneOrAddress.trim()
        if (cleanZone.isNotBlank() && eligibleZones.isNotEmpty()) {
            val matched = eligibleZones.any { cleanZone.contains(it, ignoreCase = true) }
            if (!matched) {
                return false to "Delivery zone '$cleanZone' is outside Pay-on-Arrival coverage. Use Mode A: Pay Now."
            }
        }
        return true to "Eligible for Cashless Pay on Arrival (₦${String.format(java.util.Locale.US, "%,.0f", minNaira)} – ₦${String.format(java.util.Locale.US, "%,.0f", maxNaira)})"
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

@Immutable
data class EscrowAuditLogEntry(
    val id: String = "AUD-${UUID.randomUUID().toString().take(8).uppercase()}",
    val orderId: String = "",
    val actorRole: String = "SYSTEM",
    val actorId: String = "",
    val action: String = "",
    val summary: String = "",
    val createdAt: Long = System.currentTimeMillis()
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
    val adminCommissionAmount: Double = 0.0,
    val partnerNetAmount: Double = 0.0,
    val commissionPercent: Double = 10.0,
    val itemCount: Int = 0,
    val itemsSummary: String = ""
) {
    fun toJsonObject(): org.json.JSONObject = org.json.JSONObject().apply {
        put("partnerId", partnerId)
        put("partnerName", partnerName)
        put("grossAmount", grossAmount)
        put("adminCommissionAmount", adminCommissionAmount)
        put("partnerNetAmount", partnerNetAmount)
        put("commissionPercent", commissionPercent)
        put("itemCount", itemCount)
        put("itemsSummary", itemsSummary)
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
                    PartnerOrderSplit(
                        partnerId = pid,
                        partnerName = o.optString("partnerName", o.optString("partner_name", pid)).trim(),
                        grossAmount = o.optDouble("grossAmount", o.optDouble("gross_amount", 0.0)),
                        adminCommissionAmount = o.optDouble("adminCommissionAmount", o.optDouble("admin_commission_amount", 0.0)),
                        partnerNetAmount = o.optDouble("partnerNetAmount", o.optDouble("partner_net_amount", 0.0)),
                        commissionPercent = o.optDouble("commissionPercent", o.optDouble("commission_percent", 10.0)),
                        itemCount = o.optInt("itemCount", o.optInt("item_count", 0)),
                        itemsSummary = o.optString("itemsSummary", o.optString("items_summary", ""))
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
    val partnerName: String,
    val itemsSummary: String,
    val itemCount: Int,
    val grossSoldNaira: Double,
    val shoppappCommissionNaira: Double,
    val partnerNetNaira: Double,
    val cashlessState: CashlessEscrowState,
    val escrowStatus: EscrowStatus,
    val paymentModeLabel: String,
    val paymentReference: String,
    val payoutRecord: EscrowPayoutRecord? = null,
    val createdAt: Long = 0L,
    val releasedAt: Long = 0L,
    val escrowExpiresAtMs: Long = 0L,
    val disputeFlag: Boolean = false
)

@Immutable
data class PartnerEscrowDashboardSummary(
    val partnerId: String,
    val partnerName: String,
    val partnerIdentifierLabel: String = "",
    val partnerIdentifierIcon: String = "🏷️",
    val payoutAccountLabel: String = "",
    val commissionPercent: Double = 10.0,
    val totalProductsSoldGrossNaira: Double = 0.0,
    val totalUnitsSold: Int = 0,
    val totalOrdersCount: Int = 0,
    val totalShoppappCommissionNaira: Double = 0.0,
    val lockedInEscrowNaira: Double = 0.0,
    val lockedOrdersCount: Int = 0,
    val releasedToPartnerAccountNaira: Double = 0.0,
    val releasedOrdersCount: Int = 0,
    val pendingPaymentNaira: Double = 0.0,
    val disputedHoldNaira: Double = 0.0,
    val refundedNaira: Double = 0.0,
    val transactions: List<PartnerEscrowTransactionRow> = emptyList(),
    val payouts: List<EscrowPayoutRecord> = emptyList()
)

enum class PartnerMouActivationStatus {
    NO_MOU_SUBMITTED,
    AWAITING_PARTNER_SIGNATURE,
    AWAITING_ADMIN_COUNTERSIGNATURE,
    SUSPENDED_OR_TERMINATED,
    ACTIVE_SIGNED
}

@Immutable
data class PartnerMouActivationState(
    val status: PartnerMouActivationStatus = PartnerMouActivationStatus.NO_MOU_SUBMITTED,
    val isActive: Boolean = false,
    val partnerOrganizations: List<PartnerOrganization> = emptyList(),
    val pendingOrganization: PartnerOrganization? = null,
    val statusLabel: String = "Inactive — Partnership MOU not signed yet"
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
