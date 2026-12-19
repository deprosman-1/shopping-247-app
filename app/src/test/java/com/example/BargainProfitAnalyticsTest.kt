package com.example

import com.example.data.model.Product
import com.example.data.model.ProductColor
import com.example.util.BargainProfitAnalytics
import com.example.util.ProfitHealthStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BargainProfitAnalyticsTest {

    @Test
    fun compute_calculatesDiscountPayableProfitAndBreakEvenAccurately() {
        val result = BargainProfitAnalytics.compute(
            checkoutTotalPayable = 100_000.0,
            bargainPercent = 10.0,
            defaultFixedBargainAmount = 5_000.0,
            costRatioPercent = 70.0
        )

        assertEquals(70_000.0, result.costBasisAmount, 0.01)
        assertEquals(10_000.0, result.discountFromPercent, 0.01)
        assertEquals(90_000.0, result.payableAfterPercentBargain, 0.01)
        assertEquals(30_000.0, result.profitBeforeBargain, 0.01)
        assertEquals(30.0, result.marginBeforeBargainPercent, 0.01)
        assertEquals(20_000.0, result.profitAfterPercentBargain, 0.01)
        assertEquals(22.22, result.marginAfterPercentBargainPercent, 0.05)
        assertEquals(10_000.0, result.profitDropAmount, 0.01)
        assertEquals(33.33, result.profitDropPercent, 0.05)
        assertFalse(result.isFixedAmountHigherThanPercent)
        assertEquals(10_000.0, result.effectiveMaxDiscount, 0.01)
        assertEquals(30.0, result.breakEvenMaxBargainPercent, 0.01)
        assertEquals(ProfitHealthStatus.HEALTHY, result.healthStatus)
    }

    @Test
    fun compute_flagsLossAndFixedCapOverrideWhenDiscountExceedsMargin() {
        val lossResult = BargainProfitAnalytics.compute(
            checkoutTotalPayable = 50_000.0,
            bargainPercent = 5.0,
            defaultFixedBargainAmount = 15_000.0,
            costRatioPercent = 80.0
        )

        // 5% = ₦2,500, fixed default = ₦15,000 -> runtime maxOf picks ₦15,000 (30%)
        assertTrue(lossResult.isFixedAmountHigherThanPercent)
        assertEquals(15_000.0, lossResult.effectiveMaxDiscount, 0.01)
        assertEquals(30.0, lossResult.effectiveDiscountPercent, 0.01)
        assertEquals(35_000.0, lossResult.payableAfterEffectiveCap, 0.01)
        assertEquals(-5_000.0, lossResult.profitAfterEffectiveCap, 0.01)
        assertEquals(ProfitHealthStatus.LOSS, lossResult.healthStatus)
    }

    @Test
    fun deriveCategoryAverageCostRatioPercent_usesMatchingCategoryProducts() {
        val products = listOf(
            Product(
                id = "p1", title = "Shoe A", category = "Shoes", brand = "B",
                availableSizes = listOf("42"), availableColors = listOf(ProductColor("Black", "#000000")),
                basePrice = 100_000.0, costPrice = 60_000.0, stockQuantity = 5, imageUrl = "", description = ""
            ),
            Product(
                id = "p2", title = "Shirt B", category = "Clothes", brand = "B",
                availableSizes = listOf("L"), availableColors = listOf(ProductColor("White", "#FFFFFF")),
                basePrice = 100_000.0, costPrice = 85_000.0, stockQuantity = 5, imageUrl = "", description = ""
            )
        )
        assertEquals(60.0, BargainProfitAnalytics.deriveCategoryAverageCostRatioPercent(products, "Shoes"), 0.01)
        assertEquals(72.5, BargainProfitAnalytics.deriveCategoryAverageCostRatioPercent(products, "All"), 0.01)
        assertEquals(70.0, BargainProfitAnalytics.deriveCategoryAverageCostRatioPercent(emptyList(), "Shoes"), 0.01)
    }

    @Test
    fun generateBracketAmounts_producesExactStepSequenceForTenToHundredByFive() {
        val amounts = BargainProfitAnalytics.generateBracketAmounts(
            minAmount = 10.0,
            maxAmount = 100.0,
            stepAmount = 5.0
        )
        assertEquals(19, amounts.size)
        assertEquals(10.0, amounts.first(), 0.01)
        assertEquals(15.0, amounts[1], 0.01)
        assertEquals(20.0, amounts[2], 0.01)
        assertEquals(25.0, amounts[3], 0.01)
        assertEquals(100.0, amounts.last(), 0.01)
    }

    @Test
    fun computeBracketAnalysis_evaluatesMinKindOfferMaxCapAndBreakEven() {
        val analysis = BargainProfitAnalytics.computeBracketAnalysis(
            checkoutTotalPayable = 5_000.0,
            minDeductibleAmount = 10.0,
            maxDeductibleAmount = 100.0,
            stepAmount = 5.0,
            costRatioPercent = 70.0
        )
        // Cost = 3,500; profit before = 1,500; break-even deductible = 1,500
        assertEquals(3_500.0, analysis.costBasisAmount, 0.01)
        assertEquals(1_500.0, analysis.profitBeforeBargain, 0.01)
        assertEquals(1_500.0, analysis.breakEvenMaxDeductibleAmount, 0.01)
        assertEquals(4_990.0, analysis.minRow.payableAfterDeduction, 0.01)
        assertEquals(1_490.0, analysis.minRow.profitAfterDeduction, 0.01)
        assertTrue(analysis.minRow.isMinKindOffer)
        assertEquals(4_900.0, analysis.maxRow.payableAfterDeduction, 0.01)
        assertEquals(1_400.0, analysis.maxRow.profitAfterDeduction, 0.01)
        assertTrue(analysis.maxRow.isMaxCap)
        assertEquals(ProfitHealthStatus.HEALTHY, analysis.healthStatus)
        assertTrue(analysis.stepRows.size >= 3)
        assertEquals(10.0, analysis.stepRows.first().deductibleAmount, 0.01)
        assertEquals(100.0, analysis.stepRows.last().deductibleAmount, 0.01)
    }
}

