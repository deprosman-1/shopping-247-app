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
    val note: String = ""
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
