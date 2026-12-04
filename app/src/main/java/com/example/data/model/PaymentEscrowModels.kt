package com.example.data.model

import androidx.compose.runtime.Immutable
import java.util.UUID

enum class EscrowStatus(val label: String) {
    NONE("No Escrow (Pay on Delivery)"),
    HELD("Held in ODIYA Escrow (Buyer Protected)"),
    DELIVERY_CONFIRMED("Delivery Confirmed — Release Queued"),
    RELEASED("Released to Merchant"),
    REFUNDED("Refunded to Customer Wallet"),
    DISPUTED("Under Return / Dispute Review")
}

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
    val status: EscrowStatus = EscrowStatus.HELD,
    val heldAt: Long = System.currentTimeMillis(),
    val releaseAfterAt: Long = System.currentTimeMillis() + (7L * 24L * 60L * 60L * 1000L),
    val releasedAt: Long = 0L,
    val refundedAt: Long = 0L,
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
    val paymentMethodName: String = PaymentMethod.OPAY.name,
    val paymentReference: String = "",
    val senderName: String = "",
    val pendingOrderId: String = "",
    val deliveryConditionId: String = "",
    val deliveryZoneId: String = "",
    val receiptUri: String = "",
    val useWalletBalance: Boolean = false,
    val walletAppliedNaira: Double = 0.0,
    val selectedSavedCardId: String = "",
    val saveCardForFuture: Boolean = true,
    val updatedAtMillis: Long = System.currentTimeMillis()
)
