package com.example.util

import com.example.data.model.Product

enum class ProfitHealthStatus(val label: String) {
    HEALTHY("HEALTHY MARGIN"),
    CAUTION("LOW MARGIN"),
    LOSS("LOSS ALERT")
}

/**
 * Pure analytic snapshot comparing checkout total payable amount, bargain percentage,
 * fixed default bargain amount, and profit before/after applying the bargain.
 */
data class BargainPercentageAnalysis(
    val checkoutTotalPayable: Double,
    val bargainPercent: Double,
    val defaultFixedBargainAmount: Double,
    val costBasisAmount: Double,
    val costRatioPercent: Double,
    val discountFromPercent: Double,
    val payableAfterPercentBargain: Double,
    val profitBeforeBargain: Double,
    val marginBeforeBargainPercent: Double,
    val profitAfterPercentBargain: Double,
    val marginAfterPercentBargainPercent: Double,
    val profitDropAmount: Double,
    val profitDropPercent: Double,
    val effectiveMaxDiscount: Double,
    val effectiveDiscountPercent: Double,
    val isFixedAmountHigherThanPercent: Boolean,
    val payableAfterEffectiveCap: Double,
    val profitAfterEffectiveCap: Double,
    val marginAfterEffectiveCapPercent: Double,
    val breakEvenMaxBargainPercent: Double,
    val healthStatus: ProfitHealthStatus
)

object BargainProfitAnalytics {

    fun deriveCategoryAverageCostRatioPercent(
        products: List<Product>,
        designatedCategory: String,
        fallbackPercent: Double = 70.0
    ): Double {
        val scoped = products.filter { p ->
            p.basePrice > 0.0 && p.costPrice > 0.0 && (
                designatedCategory.equals("All", ignoreCase = true) ||
                    p.category.equals(designatedCategory, ignoreCase = true)
                )
        }
        if (scoped.isEmpty()) return fallbackPercent
        val totalBase = scoped.sumOf { it.basePrice }
        if (totalBase <= 0.0) return fallbackPercent
        val totalCost = scoped.sumOf { it.costPrice }
        return ((totalCost / totalBase) * 100.0).coerceIn(5.0, 98.0)
    }

    fun compute(
        checkoutTotalPayable: Double,
        bargainPercent: Double,
        defaultFixedBargainAmount: Double,
        costRatioPercent: Double,
        explicitCostAmount: Double? = null
    ): BargainPercentageAnalysis {
        val safeTotal = checkoutTotalPayable.coerceAtLeast(0.0)
        val safePct = bargainPercent.coerceIn(0.0, 90.0)
        val safeFixed = defaultFixedBargainAmount.coerceAtLeast(0.0)
        val safeCostRatio = costRatioPercent.coerceIn(0.0, 100.0)

        val resolvedCost = when {
            explicitCostAmount != null && explicitCostAmount >= 0.0 -> explicitCostAmount
            else -> safeTotal * (safeCostRatio / 100.0)
        }
        val effectiveCostRatioPct = if (safeTotal > 0.0) (resolvedCost / safeTotal) * 100.0 else safeCostRatio

        val discountFromPct = safeTotal * (safePct / 100.0)
        val payableAfterPct = (safeTotal - discountFromPct).coerceAtLeast(0.0)

        val profitBefore = safeTotal - resolvedCost
        val marginBeforePct = if (safeTotal > 0.0) (profitBefore / safeTotal) * 100.0 else 0.0

        val profitAfterPct = payableAfterPct - resolvedCost
        val marginAfterPct = if (payableAfterPct > 0.0) (profitAfterPct / payableAfterPct) * 100.0 else 0.0

        val profitDrop = profitBefore - profitAfterPct
        val profitDropPct = if (profitBefore > 0.0) (profitDrop / profitBefore) * 100.0 else 0.0

        // Matches MainViewModel.evaluateBargain: maxOf(percentDiscount, defaultFixedAmount) capped at 90%
        val effectiveMaxDisc = maxOf(discountFromPct, safeFixed).coerceAtMost(safeTotal * 0.90)
        val effectiveDiscPct = if (safeTotal > 0.0) (effectiveMaxDisc / safeTotal) * 100.0 else 0.0
        val isFixedHigher = safeFixed > discountFromPct && safeTotal > 0.0

        val payableAfterCap = (safeTotal - effectiveMaxDisc).coerceAtLeast(0.0)
        val profitAfterCap = payableAfterCap - resolvedCost
        val marginAfterCapPct = if (payableAfterCap > 0.0) (profitAfterCap / payableAfterCap) * 100.0 else 0.0

        val breakEvenPct = if (safeTotal > 0.0) {
            (((safeTotal - resolvedCost) / safeTotal) * 100.0).coerceIn(0.0, 90.0)
        } else 0.0

        val health = when {
            profitAfterPct < 0.0 || profitAfterCap < 0.0 -> ProfitHealthStatus.LOSS
            marginAfterPct < 10.0 || marginAfterCapPct < 10.0 -> ProfitHealthStatus.CAUTION
            else -> ProfitHealthStatus.HEALTHY
        }

        return BargainPercentageAnalysis(
            checkoutTotalPayable = safeTotal,
            bargainPercent = safePct,
            defaultFixedBargainAmount = safeFixed,
            costBasisAmount = resolvedCost,
            costRatioPercent = effectiveCostRatioPct,
            discountFromPercent = discountFromPct,
            payableAfterPercentBargain = payableAfterPct,
            profitBeforeBargain = profitBefore,
            marginBeforeBargainPercent = marginBeforePct,
            profitAfterPercentBargain = profitAfterPct,
            marginAfterPercentBargainPercent = marginAfterPct,
            profitDropAmount = profitDrop,
            profitDropPercent = profitDropPct,
            effectiveMaxDiscount = effectiveMaxDisc,
            effectiveDiscountPercent = effectiveDiscPct,
            isFixedAmountHigherThanPercent = isFixedHigher,
            payableAfterEffectiveCap = payableAfterCap,
            profitAfterEffectiveCap = profitAfterCap,
            marginAfterEffectiveCapPercent = marginAfterCapPct,
            breakEvenMaxBargainPercent = breakEvenPct,
            healthStatus = health
        )
    }

    fun buildComparisonRows(
        checkoutTotalPayable: Double,
        defaultFixedBargainAmount: Double,
        costRatioPercent: Double,
        explicitCostAmount: Double? = null,
        percents: List<Double> = listOf(5.0, 10.0, 15.0, 20.0, 25.0)
    ): List<BargainPercentageAnalysis> {
        return percents.map { pct ->
            compute(
                checkoutTotalPayable = checkoutTotalPayable,
                bargainPercent = pct,
                defaultFixedBargainAmount = defaultFixedBargainAmount,
                costRatioPercent = costRatioPercent,
                explicitCostAmount = explicitCostAmount
            )
        }
    }
}
