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

    /**
     * Generates sorted deductible amounts for the admin min-max bracket (e.g., 10, 15, 20, ..., 100).
     * Caps displayed chips cleanly when admin configures a very wide range.
     */
    fun generateBracketAmounts(
        minAmount: Double,
        maxAmount: Double,
        stepAmount: Double,
        maxChips: Int = 25
    ): List<Double> {
        val safeMin = minOf(minAmount, maxAmount).coerceAtLeast(0.0)
        val safeMax = maxOf(minAmount, maxAmount).coerceAtLeast(safeMin)
        val safeStep = stepAmount.coerceAtLeast(1.0)
        if (safeMax <= safeMin) return listOf(safeMin)

        val span = safeMax - safeMin
        val estimatedCount = (span / safeStep).toLong() + 1L
        val results = mutableListOf<Double>()

        if (estimatedCount <= maxChips.coerceAtLeast(2)) {
            var current = safeMin
            while (current < safeMax - 0.001 && results.size < maxChips) {
                results.add(Math.round(current * 100.0) / 100.0)
                current += safeStep
            }
            if (results.lastOrNull() != safeMax) {
                results.add(Math.round(safeMax * 100.0) / 100.0)
            }
        } else {
            val segments = (maxChips.coerceAtLeast(5) - 1)
            val stride = span / segments.toDouble()
            for (i in 0..segments) {
                val raw = safeMin + (stride * i)
                val snapped = if (i == 0) safeMin else if (i == segments) safeMax else {
                    Math.round(raw / safeStep) * safeStep
                }
                val rounded = Math.round(snapped.coerceIn(safeMin, safeMax) * 100.0) / 100.0
                if (results.lastOrNull() != rounded) {
                    results.add(rounded)
                }
            }
        }
        return results.distinct().sorted()
    }

    /**
     * Evaluates profit and payable balance impact across an admin's min-max deductible bracket.
     */
    fun computeBracketAnalysis(
        checkoutTotalPayable: Double,
        minDeductibleAmount: Double,
        maxDeductibleAmount: Double,
        stepAmount: Double,
        costRatioPercent: Double,
        explicitCostAmount: Double? = null,
        maxRows: Int = 7
    ): BargainBracketAnalysis {
        val safeTotal = checkoutTotalPayable.coerceAtLeast(0.0)
        val safeMin = minOf(minDeductibleAmount, maxDeductibleAmount).coerceAtLeast(0.0)
        val safeMax = maxOf(minDeductibleAmount, maxDeductibleAmount).coerceAtLeast(safeMin)
        val safeStep = stepAmount.coerceAtLeast(1.0)
        val safeCostRatio = costRatioPercent.coerceIn(0.0, 100.0)

        val resolvedCost = when {
            explicitCostAmount != null && explicitCostAmount >= 0.0 -> explicitCostAmount
            else -> safeTotal * (safeCostRatio / 100.0)
        }

        val profitBefore = safeTotal - resolvedCost
        val marginBeforePct = if (safeTotal > 0.0) (profitBefore / safeTotal) * 100.0 else 0.0
        val breakEvenDeductible = (safeTotal - resolvedCost).coerceAtLeast(0.0)

        fun buildRow(deductionRaw: Double): BargainBracketStepRow {
            val effDeduction = deductionRaw.coerceIn(0.0, safeTotal)
            val payable = (safeTotal - effDeduction).coerceAtLeast(0.0)
            val profit = payable - resolvedCost
            val marginPct = if (payable > 0.0) (profit / payable) * 100.0 else 0.0
            val eqPct = if (safeTotal > 0.0) (effDeduction / safeTotal) * 100.0 else 0.0
            val health = when {
                profit < 0.0 -> ProfitHealthStatus.LOSS
                marginPct < 10.0 -> ProfitHealthStatus.CAUTION
                else -> ProfitHealthStatus.HEALTHY
            }
            return BargainBracketStepRow(
                deductibleAmount = effDeduction,
                equivalentPercent = eqPct,
                payableAfterDeduction = payable,
                profitAfterDeduction = profit,
                marginAfterDeductionPercent = marginPct,
                isMinKindOffer = kotlin.math.abs(deductionRaw - safeMin) < 0.01,
                isMaxCap = kotlin.math.abs(deductionRaw - safeMax) < 0.01,
                healthStatus = health
            )
        }

        val minRow = buildRow(safeMin)
        val midRow = buildRow((safeMin + safeMax) / 2.0)
        val maxRow = buildRow(safeMax)

        val matrixAmounts = generateBracketAmounts(
            minAmount = safeMin,
            maxAmount = safeMax,
            stepAmount = safeStep,
            maxChips = maxRows.coerceAtLeast(3)
        )
        val stepRows = matrixAmounts.map { buildRow(it) }

        val overallHealth = when {
            maxRow.profitAfterDeduction < 0.0 -> ProfitHealthStatus.LOSS
            maxRow.marginAfterDeductionPercent < 10.0 -> ProfitHealthStatus.CAUTION
            else -> ProfitHealthStatus.HEALTHY
        }

        return BargainBracketAnalysis(
            checkoutTotalPayable = safeTotal,
            minDeductibleAmount = safeMin,
            maxDeductibleAmount = safeMax,
            stepAmount = safeStep,
            costBasisAmount = resolvedCost,
            profitBeforeBargain = profitBefore,
            marginBeforeBargainPercent = marginBeforePct,
            breakEvenMaxDeductibleAmount = breakEvenDeductible,
            minRow = minRow,
            midRow = midRow,
            maxRow = maxRow,
            stepRows = stepRows,
            healthStatus = overallHealth
        )
    }
}

data class BargainBracketStepRow(
    val deductibleAmount: Double,
    val equivalentPercent: Double,
    val payableAfterDeduction: Double,
    val profitAfterDeduction: Double,
    val marginAfterDeductionPercent: Double,
    val isMinKindOffer: Boolean,
    val isMaxCap: Boolean,
    val healthStatus: ProfitHealthStatus
)

data class BargainBracketAnalysis(
    val checkoutTotalPayable: Double,
    val minDeductibleAmount: Double,
    val maxDeductibleAmount: Double,
    val stepAmount: Double,
    val costBasisAmount: Double,
    val profitBeforeBargain: Double,
    val marginBeforeBargainPercent: Double,
    val breakEvenMaxDeductibleAmount: Double,
    val minRow: BargainBracketStepRow,
    val midRow: BargainBracketStepRow,
    val maxRow: BargainBracketStepRow,
    val stepRows: List<BargainBracketStepRow>,
    val healthStatus: ProfitHealthStatus
)

