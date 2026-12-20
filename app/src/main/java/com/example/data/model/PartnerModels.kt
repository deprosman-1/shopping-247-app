package com.example.data.model

import java.util.UUID

enum class PartnerAgreementStatus(val label: String) {
    PENDING_FINALIZATION("Awaiting Shoppapp Signature"),
    FINALIZED("Agreement Finalized & Active"),
    SUSPENDED("Paused / Expired"),
    TERMINATED("Contract Terminated • Products Deleted")
}

enum class HostingPeriodUnit(val label: String) {
    PER_WEEK("Per Week"),
    PER_MONTH("Per Month"),
    PER_QUARTER("Per Quarter"),
    PER_DURATION("Full Hosting Duration")
}

enum class PartnerSubmissionStatus(val label: String) {
    PENDING_ADMIN_VERIFICATION("In Admin Control Room (Not on Supabase)"),
    VERIFIED_READY_FOR_CLOUD("Verified • Ready for Batch Cloud Upload"),
    UPLOADED_TO_SUPABASE("Live on Supabase Cloud & Catalog"),
    REJECTED("Declined by Admin")
}

enum class PartnerTransactionType(val label: String) {
    PRODUCT_UPLOADED_TO_ADMIN("Uploaded to Admin Control Room"),
    ADMIN_VERIFIED_PRODUCT("Verified by Admin"),
    BATCH_UPLOADED_TO_SUPABASE("Batch Uploaded to Supabase Cloud"),
    CUSTOMER_ORDER_PAYMENT_ALERT("Customer Order Payment Alert"),
    ORDER_CONFIRMED_SALE("Confirmed Sale & Profit Split"),
    MONTHLY_HOSTING_FEE("Monthly Hosting Payment (30-Day Cycle)"),
    CATALOG_LOCKED_HOSTING_ENDED("Catalog Locked • Hosting Period Ended"),
    HOSTING_CONTRACT_RENEWED("Hosting Contract Renewed & Unlocked"),
    CONTRACT_TERMINATED_DELETED("Contract Terminated • Products Deleted Outright"),
    PARTNER_OFFLINE_SALE_REMOVAL("Partner Offline Sale (Add-to-Cart Stock Removal)"),
    UNREPORTED_OFFLINE_SALE_PENALTY("Unreported Offline Sale • Accrued Hosting % Fee"),
    HOSTING_FEE_AUTO_DEBIT_SUCCESS("1st-of-Month Paystack Hosting Fee Debit -> Admin"),
    CATALOG_LOCKED_HOSTING_UNPAID("CATALOG LOCKED — HOSTING FEE UNPAID"),
    CATALOG_UNLOCKED_HOSTING_PAID("Catalog Unlocked • Hosting Fee Paid"),
    DISPUTE_ESCROW_FROZEN("Customer Dispute Freeze • 30-Day Window"),
    CUSTOMER_FIRST_REFUND_SETTLED("Customer-First Refund Settled • Split Forfeited")
}

enum class SalesReportPeriod(val label: String, val shortLabel: String, val lookbackDays: Long) {
    DAILY("Daily Report (24 Hours)", "Daily", 1L),
    WEEKLY("Weekly Report (7 Days)", "Weekly", 7L),
    MONTHLY("Monthly Report (30 Days)", "Monthly", 30L),
    QUARTERLY("Quarterly Report (90 Days)", "Quarterly", 90L),
    SIX_MONTHLY("Six-Monthly Report (180 Days)", "Six-Monthly", 180L),
    YEARLY("Yearly Report (365 Days)", "Yearly", 365L)
}

data class PartnerOrganization(
    val id: String = "PRT-${UUID.randomUUID().toString().take(6).uppercase()}",
    val businessName: String,
    val ownerName: String,
    val ownerPhone: String,
    val businessAddress: String,
    val primaryCategory: String,
    val opayAccountNumber: String = "",
    val opayAccountName: String = "",
    val moniepointAccountNumber: String = "",
    val moniepointAccountName: String = "",
    val agreementDate: String,
    val hostingDuration: String = "6 Months",
    val agreedQuantityPerPeriod: Int = 20,
    val periodUnit: HostingPeriodUnit = HostingPeriodUnit.PER_MONTH,
    val monthlyHostingPayment: Double = 15000.0,
    val stipulatedCommissionPercent: Double = 10.0,
    val partnerSignatureName: String = "",
    val partnerSignatureStrokes: String = "",
    val adminCounterSignatureName: String = "",
    val adminCounterSignatureStrokes: String = "",
    val adminSignedAt: Long = 0L,
    val status: PartnerAgreementStatus = PartnerAgreementStatus.PENDING_FINALIZATION,
    val createdAt: Long = System.currentTimeMillis(),
    val isCatalogLocked: Boolean = false,
    val catalogLockedAt: Long = 0L,
    val hostingContractStartAt: Long = 0L,
    val hostingContractEndAt: Long = 0L,
    val lastHostingBillingAt: Long = 0L,
    val nextHostingBillingDueAt: Long = 0L,
    val hostingCyclesBilled: Int = 0,
    val totalHostingFeesAutoDeducted: Double = 0.0,
    val totalAutoDeducted247Share: Double = 0.0,
    val totalAutoPartnerNetDeposited: Double = 0.0,
    val totalAccruedOfflinePenalty: Double = 0.0,
    val paystackSubaccountCode: String = "",
    val paystackRecipientCode: String = "",
    val paystackBankCode: String = "",
    val paystackAccountNumber: String = "",
    val paystackAccountName: String = "",
    val pendingHostingFeeBalance: Double = 0.0,
    val autoDeductHostingFromPaystackSplit: Boolean = true,
    val nextOfKinName: String = "",
    val nextOfKinGender: String = "",
    val nextOfKinPhone: String = "",
    val customerId: String = "",
    val selectedCategories: List<String> = emptyList(),
    val sampleProductName: String = "",
    val sampleProductImageUrl: String = "",
    val partnerIdentifierLabel: String = "",
    val partnerIdentifierIcon: String = "🏷️",
    val bargainAgreed: Boolean = true,
    val promoAgreed: Boolean = true,
    val loyaltyAgreed: Boolean = false,
    val isBusinessAccountVerified: Boolean = false,
    val verifiedBusinessBankName: String = "",
    val mouTermsAccepted: Boolean = true,
    val logoUrl: String = "",
    val catalogLockReason: String = "",
    val hostingFeeStatus: String = "PAID",
    val residualBalanceNaira: Double = 100_000.0,
    val notRemovedOfflineSaleQty: Int = 0,
    val mouComplianceStatus: String = "COMPLIANT",
    val defaultPaymentDisbursed: Boolean = true,
    val adminLegalPractitionerName: String = "",
    val adminLegalPractitionerRank: String = "",
    val adminLegalPractitionerSignatureStrokes: String = "",
    val adminLegalPractitionerSignedTime: String = "",
    val adminLegalPractitionerSignedDate: String = "",
    val partnerLegalPractitionerName: String = "",
    val partnerLegalPractitionerRank: String = "",
    val partnerLegalPractitionerSignatureStrokes: String = "",
    val partnerLegalPractitionerSignedTime: String = "",
    val partnerLegalPractitionerSignedDate: String = ""
)

data class PartnerComplianceTableRow(
    val partnerId: String,
    val partnerName: String,
    val partnerLogoUrl: String,
    val primaryCategory: String,
    val productsSoldUnits: Int,
    val grossSalesNaira: Double,
    val outOfStockCount: Int,
    val restockedQty: Int,
    val newStockBalanceUnits: Int,
    val offlineSaleQty: Int,
    val offlineRemovedFromCatalogQty: Int,
    val notRemovedOfflineSaleQty: Int,
    val defaultPaymentDisbursed: Boolean,
    val defaultPaymentLabel: String,
    val hostingFeeStatus: String,
    val monthlyHostingFeeNaira: Double,
    val residualBalanceNaira: Double,
    val isCatalogLocked: Boolean,
    val catalogLockStatusLabel: String,
    val mouComplianceStatus: String
)

enum class PartnershipInterestStatus(val label: String) {
    PENDING("Pending Admin Review"),
    ACCEPTED("Accepted • Complete Full MOU"),
    REJECTED("Declined by Admin")
}

data class PartnershipInterestRequest(
    val id: String = "PINT-${UUID.randomUUID().toString().take(8).uppercase()}",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val customerEmail: String = "",
    val businessName: String = "",
    val officeAddress: String = "",
    val productCategories: List<String> = emptyList(),
    val note: String = "",
    val status: PartnershipInterestStatus = PartnershipInterestStatus.PENDING,
    val adminReply: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class PartnershipChatMessage(
    val id: String = "PMSG-${UUID.randomUUID().toString().take(8).uppercase()}",
    val threadKey: String,
    val partnerId: String = "",
    val customerId: String = "",
    val customerPhone: String = "",
    val senderName: String = "",
    val senderRole: String = "PARTNER", // "PARTNER" or "ADMIN"
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class PartnerProductSubmission(
    val id: String = "PSUB-${UUID.randomUUID().toString().take(8).uppercase()}",
    val partnerId: String,
    val partnerName: String,
    val category: String,
    val productName: String,
    val brand: String,
    val quantity: Int,
    val sizesCsv: String,
    val colors: List<ProductColor>,
    val sellingPrice: Double,
    val promoDiscountPercent: Int = 0,
    val commissionPercent: Double = 10.0,
    val imageUrl: String,
    val description: String = "",
    val batchNumber: String = "",
    val status: PartnerSubmissionStatus = PartnerSubmissionStatus.PENDING_ADMIN_VERIFICATION,
    val publishedProductId: String = "",
    val adminNote: String = "",
    val submittedAt: Long = System.currentTimeMillis(),
    val verifiedAt: Long = 0L,
    val uploadedToCloudAt: Long = 0L,
    val partnerIdentifierLabel: String = "",
    val partnerIdentifierIcon: String = "🏷️",
    val partnerProductId: String = "SKU-${UUID.randomUUID().toString().take(6).uppercase()}",
    val isBargainActive: Boolean = false,
    val isPromoActive: Boolean = false,
    val isLoyaltyActive: Boolean = false,
    val expiryMonthsRemaining: Int = 12,
    val sourcingOrigin: ProductSourcingOrigin = ProductSourcingOrigin.LOCAL_SOURCED
)

data class PartnerFolderTransaction(
    val id: String = "PTXN-${UUID.randomUUID().toString().take(8).uppercase()}",
    val partnerId: String,
    val partnerName: String,
    val type: PartnerTransactionType,
    val productId: String = "",
    val productName: String = "",
    val category: String = "",
    val batchNumber: String = "",
    val quantity: Int = 0,
    val grossAmount: Double = 0.0,
    val commissionPercent: Double = 0.0,
    val commissionProfitAmount: Double = 0.0,
    val partnerNetAmount: Double = 0.0,
    val orderId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val paymentMethod: String = "",
    val paymentAccount: String = "",
    val paymentReference: String = "",
    val receiptImageUrl: String = "",
    val alertSentToAdmin: Boolean = false,
    val alertSentToPartner: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
    val note: String = ""
)

data class PartnerMouFinancialAnalysis(
    val usdToNgnRate: Double,
    val projectedUnitsPerMonth: Int,
    val averageUnitPriceNaira: Double,
    val monthlyHostingFeeNaira: Double,
    val commissionPercent: Double,
    val staffPaymentMonthlyNaira: Double,
    val equipmentMaintenanceMonthlyNaira: Double,
    val otherOperatingCostMonthlyNaira: Double,
    val taxRatePercent: Double,
    val grossMerchandiseValueNaira: Double,
    val commissionRevenueNaira: Double,
    val totalMonthlyRevenueNaira: Double,
    val totalRunningCostNaira: Double,
    val preTaxNetProfitNaira: Double,
    val taxAmountNaira: Double,
    val postTaxNetProfitNaira: Double,
    val netProfitMarginPercent: Double,
    val breakEvenUnitsNeeded: Int
) {
    val safeFx: Double get() = usdToNgnRate.coerceAtLeast(1.0)
    val postTaxNetProfitUsd: Double get() = postTaxNetProfitNaira / safeFx
    val totalMonthlyRevenueUsd: Double get() = totalMonthlyRevenueNaira / safeFx
    val totalRunningCostUsd: Double get() = totalRunningCostNaira / safeFx
    val monthlyHostingFeeUsd: Double get() = monthlyHostingFeeNaira / safeFx
    val taxAmountUsd: Double get() = taxAmountNaira / safeFx
    val isProfitable: Boolean get() = postTaxNetProfitNaira > 0.0
}

fun computePartnerMouProfitAnalysis(
    usdToNgnRate: Double,
    projectedUnitsPerMonth: Int,
    averageUnitPriceNaira: Double,
    monthlyHostingFeeNaira: Double,
    commissionPercent: Double,
    staffPaymentMonthlyNaira: Double,
    equipmentMaintenanceMonthlyNaira: Double,
    otherOperatingCostMonthlyNaira: Double,
    taxRatePercent: Double
): PartnerMouFinancialAnalysis {
    val safeFx = usdToNgnRate.coerceAtLeast(1.0)
    val units = projectedUnitsPerMonth.coerceAtLeast(0)
    val unitPrice = averageUnitPriceNaira.coerceAtLeast(0.0)
    val hosting = monthlyHostingFeeNaira.coerceAtLeast(0.0)
    val commPct = commissionPercent.coerceIn(0.0, 95.0)
    val staffCost = staffPaymentMonthlyNaira.coerceAtLeast(0.0)
    val equipCost = equipmentMaintenanceMonthlyNaira.coerceAtLeast(0.0)
    val otherCost = otherOperatingCostMonthlyNaira.coerceAtLeast(0.0)
    val safeTaxPct = taxRatePercent.coerceIn(0.0, 60.0)

    val gmv = units * unitPrice
    val commRevenue = gmv * (commPct / 100.0)
    val totalRevenue = hosting + commRevenue
    val totalRunningCost = staffCost + equipCost + otherCost
    val preTaxProfit = totalRevenue - totalRunningCost
    val taxAmount = if (preTaxProfit > 0.0) preTaxProfit * (safeTaxPct / 100.0) else 0.0
    val postTaxProfit = preTaxProfit - taxAmount
    val marginPct = if (totalRevenue > 0.0) (postTaxProfit / totalRevenue) * 100.0 else 0.0

    val perUnitComm = unitPrice * (commPct / 100.0)
    val shortfallAfterHosting = (totalRunningCost - hosting).coerceAtLeast(0.0)
    val breakEvenUnits = if (shortfallAfterHosting <= 0.0) {
        0
    } else if (perUnitComm > 0.0) {
        kotlin.math.ceil(shortfallAfterHosting / perUnitComm).toInt()
    } else {
        Int.MAX_VALUE
    }

    return PartnerMouFinancialAnalysis(
        usdToNgnRate = safeFx,
        projectedUnitsPerMonth = units,
        averageUnitPriceNaira = unitPrice,
        monthlyHostingFeeNaira = hosting,
        commissionPercent = commPct,
        staffPaymentMonthlyNaira = staffCost,
        equipmentMaintenanceMonthlyNaira = equipCost,
        otherOperatingCostMonthlyNaira = otherCost,
        taxRatePercent = safeTaxPct,
        grossMerchandiseValueNaira = gmv,
        commissionRevenueNaira = commRevenue,
        totalMonthlyRevenueNaira = totalRevenue,
        totalRunningCostNaira = totalRunningCost,
        preTaxNetProfitNaira = preTaxProfit,
        taxAmountNaira = taxAmount,
        postTaxNetProfitNaira = postTaxProfit,
        netProfitMarginPercent = marginPct,
        breakEvenUnitsNeeded = breakEvenUnits
    )
}
