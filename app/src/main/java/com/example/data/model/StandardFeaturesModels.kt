package com.example.data.model

import androidx.compose.runtime.Immutable
import java.util.UUID

@Immutable
data class SavedAddress(
    val id: String = UUID.randomUUID().toString(),
    val label: String = "Home",
    val recipientName: String = "",
    val phoneNumber: String = "",
    val streetAddress: String = "",
    val stateZone: String = "Lagos Mainland",
    val isDefault: Boolean = false,
    val pickupStationId: String = "",
    val pickupStationName: String = "",
    val pickupStationState: String = ""
)

@Immutable
data class DeliveryZoneOption(
    val id: String,
    val zoneName: String,
    val statesSummary: String,
    val fee: Double,
    val etaLabel: String,
    val isPayOnArrivalCovered: Boolean = true
)

enum class ReturnRefundStatus(val label: String) {
    PENDING_REVIEW("Pending Admin Review"),
    APPROVED_RETURN("Return Approved — Ship Back"),
    REFUNDED("Refund Completed"),
    DECLINED("Declined")
}

enum class RefundReasonCategory(val label: String) {
    PHYSICAL_DAMAGE_TRANSPORT("Physical damage by transportation"),
    ORDER_DISCREPANCY("Discrepancy between what was ordered versus what was delivered (size, brand, quantity, color)"),
    PRODUCT_MALFUNCTION("Product malfunction")
}

enum class RefundSettlementChoice(val label: String) {
    DIRECT_ACCOUNT_CREDIT("Direct account credit"),
    REUSE_AFTER_CUSTOMER_CREDIT("Reuse money to purchase another item")
}

enum class UnfreezeReleaseBasis(val code: String, val label: String) {
    CUSTOMER_MINOR_ISSUE_SECTION_B(
        "Section (b)",
        "Section (b): Customer accepted minor issue after Admin explanation & authorized Unfreeze/Release"
    ),
    WRONG_IMAGE_UPLOAD_SECTION_C(
        "Section (c)",
        "Section (c): Customer uploaded non-matching / wrong product image instead of exact delivered product image/screenshot"
    ),
    UNRELATED_OR_CUSTOMER_DAMAGE_SECTION_D(
        "Section (d)",
        "Section (d): Reason unrelated to Return Policy (physical damage caused by customer, wrong handling, or wrong usage)"
    ),
    LATE_PICKUP_RETURN_BREACH_SECTION_E(
        "Section (e)",
        "Section (e): Product not returned to Pickup Station within 24 hours of refund request"
    )
}

@Immutable
data class ReturnRefundRequest(
    val id: String = "RET-${UUID.randomUUID().toString().take(6).uppercase()}",
    val orderId: String,
    val customerId: String,
    val customerName: String,
    val customerPhone: String,
    val reason: String,
    val details: String,
    val proofImageUrl: String = "",
    val refundAmount: Double,
    val status: ReturnRefundStatus = ReturnRefundStatus.PENDING_REVIEW,
    val adminNote: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val partnerId: String = "",
    val partnerName: String = "",
    val selectedReasons: List<RefundReasonCategory> = emptyList(),
    val proofMediaType: String = "IMAGE",
    val refundChoice: RefundSettlementChoice = RefundSettlementChoice.DIRECT_ACCOUNT_CREDIT,
    val bankName: String = "",
    val accountNumber: String = "",
    val accountName: String = "",
    val orderSubmittedAt: Long = 0L,
    val itemsBreakdownLabel: String = "",
    val frozenAt: Long = 0L,
    val slaExpiresAt: Long = 0L,
    val customerFirstPayoutRef: String = "",
    val customerFirstSettledAt: Long = 0L,
    val adminCommissionForfeited: Boolean = false,
    val partnerCommissionForfeited: Boolean = false,
    val resolvedAt: Long = 0L,
    val imageVerificationStatus: String = "VERIFIED_DELIVERED_IMAGE",
    val unfreezeBasis: UnfreezeReleaseBasis? = null,
    val unfreezePinIssued: String = "",
    val unfreezePinIssuedAt: Long = 0L,
    val unfreezeRequestedBy: String = "",
    val unfreezePinConfirmedAt: Long = 0L,
    val unfreezePayoutRef: String = ""
)

enum class SupportTicketStatus(val label: String) {
    OPEN("Open"),
    IN_PROGRESS("Admin Reviewing"),
    RESOLVED("Resolved")
}

@Immutable
data class SupportTicket(
    val id: String = "TKT-${UUID.randomUUID().toString().take(6).uppercase()}",
    val customerId: String = "",
    val customerName: String,
    val customerPhone: String,
    val orderId: String = "",
    val subject: String,
    val message: String,
    val status: SupportTicketStatus = SupportTicketStatus.OPEN,
    val adminReply: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Immutable
data class LoyaltyAccount(
    val pointsBalance: Int = 0,
    val lifetimeEarnedPoints: Int = 0,
    val referralCode: String = "ODY-${UUID.randomUUID().toString().take(4).uppercase()}",
    val referredByCode: String = "",
    val referralBonusClaimed: Boolean = false,
    val totalOrdersRewarded: Int = 0
)

enum class OfflineActionType(val label: String) {
    CLOUD_INVENTORY_SYNC("Cloud Inventory & Orders Sync"),
    SUPPORT_TICKET_SYNC("Customer Support Ticket"),
    RETURN_REQUEST_SYNC("Return/Refund Request"),
    PREORDER_SYNC("Custom Pre-Order Request"),
    PAYMENT_CREDIT_SYNC("Bank Portal Credit & Confirmation Sync"),
    NEW_PRODUCT_ALERT("New Product Customer Phone Alert")
}

@Immutable
data class OfflineQueuedAction(
    val id: String = UUID.randomUUID().toString(),
    val type: OfflineActionType,
    val referenceId: String,
    val summary: String,
    val createdAt: Long = System.currentTimeMillis(),
    val retryCount: Int = 0
)
