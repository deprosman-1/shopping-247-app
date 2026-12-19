package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Product
import com.example.ui.theme.AccentGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.SuccessGreen
import com.example.util.BargainProfitAnalytics
import com.example.util.ProfitHealthStatus
import java.text.NumberFormat
import java.util.Locale

private val AlertRed = Color(0xFFDC2626)

@Composable
fun BargainPercentageAnalyticsCard(
    minDeductibleAmount: Double,
    maxDeductibleAmount: Double,
    stepAmount: Double,
    minCheckoutThreshold: Double,
    designatedCategory: String,
    catalogProducts: List<Product>,
    nairaFormat: NumberFormat,
    modifier: Modifier = Modifier
) {
    val catalogAvgCostRatio = remember(catalogProducts, designatedCategory) {
        BargainProfitAnalytics.deriveCategoryAverageCostRatioPercent(
            products = catalogProducts,
            designatedCategory = designatedCategory,
            fallbackPercent = 70.0
        )
    }

    var simulatedCheckoutInput by remember(minCheckoutThreshold) {
        val seed = if (minCheckoutThreshold > 0.0) minCheckoutThreshold.toLong() else 100_000L
        mutableStateOf(seed.toString())
    }
    var customCostMode by remember { mutableStateOf(false) } // false = Cost % ratio, true = Exact ₦ cost
    var costRatioInput by remember(catalogAvgCostRatio) {
        mutableStateOf(String.format(Locale.US, "%.0f", catalogAvgCostRatio))
    }
    var exactCostInput by remember { mutableStateOf("") }

    val checkoutPayable = simulatedCheckoutInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val costRatioPct = costRatioInput.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: catalogAvgCostRatio
    val explicitCostAmt = if (customCostMode) exactCostInput.toDoubleOrNull()?.coerceAtLeast(0.0) else null

    val analysis = remember(
        checkoutPayable,
        minDeductibleAmount,
        maxDeductibleAmount,
        stepAmount,
        costRatioPct,
        explicitCostAmt
    ) {
        BargainProfitAnalytics.computeBracketAnalysis(
            checkoutTotalPayable = checkoutPayable,
            minDeductibleAmount = minDeductibleAmount,
            maxDeductibleAmount = maxDeductibleAmount,
            stepAmount = stepAmount,
            costRatioPercent = costRatioPct,
            explicitCostAmount = explicitCostAmt,
            maxRows = 7
        )
    }

    val statusColor = when (analysis.healthStatus) {
        ProfitHealthStatus.HEALTHY -> SuccessGreen
        ProfitHealthStatus.CAUTION -> AccentGold
        ProfitHealthStatus.LOSS -> AlertRed
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, statusColor.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("bargain_percentage_analytics_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.Analytics,
                        contentDescription = "Bargain deductible bracket profit analytics",
                        tint = statusColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "DEDUCTIBLE BRACKET ANALYTICS & PROFIT",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Bracket ${nairaFormat.format(analysis.minDeductibleAmount)} – ${nairaFormat.format(analysis.maxDeductibleAmount)} (step ${nairaFormat.format(analysis.stepAmount)}) off checkout total",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = statusColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = analysis.healthStatus.label,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black,
                        color = statusColor,
                        modifier = Modifier
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                            .testTag("bargain_analytics_health_badge")
                    )
                }
            }

            // Inputs: Simulated Checkout Payable Total + Cost Basis
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = simulatedCheckoutInput,
                    onValueChange = { simulatedCheckoutInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Checkout Total (₦)", fontSize = 11.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1.25f)
                        .testTag("bargain_analytics_checkout_total_input")
                )
                if (!customCostMode) {
                    OutlinedTextField(
                        value = costRatioInput,
                        onValueChange = { costRatioInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Cost Ratio (%)", fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bargain_analytics_cost_ratio_input")
                    )
                } else {
                    OutlinedTextField(
                        value = exactCostInput,
                        onValueChange = { exactCostInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Product Cost (₦)", fontSize = 11.sp) },
                        placeholder = { Text("e.g. 70000", fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bargain_analytics_exact_cost_input")
                    )
                }
            }

            // Quick Checkout Total Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (minCheckoutThreshold > 0.0) {
                    val threshStr = minCheckoutThreshold.toLong().toString()
                    FilterChip(
                        selected = simulatedCheckoutInput == threshStr,
                        onClick = { simulatedCheckoutInput = threshStr },
                        label = { Text("Threshold (${nairaFormat.format(minCheckoutThreshold)})", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyberCyan,
                            selectedLabelColor = Color.Black
                        )
                    )
                }
                listOf(1_000L, 5_000L, 25_000L, 50_000L, 100_000L, 200_000L).forEach { amt ->
                    FilterChip(
                        selected = simulatedCheckoutInput == amt.toString(),
                        onClick = { simulatedCheckoutInput = amt.toString() },
                        label = { Text(nairaFormat.format(amt), fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyberCyan,
                            selectedLabelColor = Color.Black
                        )
                    )
                }
            }

            // Cost Mode Toggle + Preset Ratios
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = !customCostMode,
                    onClick = { customCostMode = false },
                    label = { Text("Cost % (Avg ${fmtPct(catalogAvgCostRatio)}%)", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                )
                FilterChip(
                    selected = customCostMode,
                    onClick = {
                        if (exactCostInput.isBlank()) {
                            exactCostInput = analysis.costBasisAmount.toLong().toString()
                        }
                        customCostMode = true
                    },
                    label = { Text("Exact Cost (₦)", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                )
                if (!customCostMode) {
                    listOf(50, 60, 70, 75, 80).forEach { ratio ->
                        FilterChip(
                            selected = costRatioInput == ratio.toString(),
                            onClick = { costRatioInput = ratio.toString() },
                            label = { Text("$ratio%", fontSize = 10.sp) }
                        )
                    }
                }
            }

            HorizontalDivider()

            // Primary Min vs Max Bracket KPI Tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnalyticMetricTile(
                    label = "Min / Kind Offer (${nairaFormat.format(analysis.minRow.deductibleAmount)})",
                    value = nairaFormat.format(analysis.minRow.payableAfterDeduction),
                    subtext = "Profit: ${nairaFormat.format(analysis.minRow.profitAfterDeduction)} (${fmtPct(analysis.minRow.marginAfterDeductionPercent)}%)",
                    accent = AccentGold,
                    modifier = Modifier.weight(1f).testTag("bargain_analytics_min_tile")
                )
                AnalyticMetricTile(
                    label = "Max Cap (${nairaFormat.format(analysis.maxRow.deductibleAmount)})",
                    value = nairaFormat.format(analysis.maxRow.payableAfterDeduction),
                    subtext = "Profit: ${nairaFormat.format(analysis.maxRow.profitAfterDeduction)} (${fmtPct(analysis.maxRow.marginAfterDeductionPercent)}%)",
                    accent = CyberCyan,
                    modifier = Modifier.weight(1f).testTag("bargain_analytics_max_tile")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnalyticMetricTile(
                    label = "Profit Before Bargain",
                    value = nairaFormat.format(analysis.profitBeforeBargain),
                    subtext = "Margin: ${fmtPct(analysis.marginBeforeBargainPercent)}%",
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                AnalyticMetricTile(
                    label = "Break-Even Safe Deduction",
                    value = nairaFormat.format(analysis.breakEvenMaxDeductibleAmount),
                    subtext = "Cost basis: ${nairaFormat.format(analysis.costBasisAmount)}",
                    accent = statusColor,
                    modifier = Modifier.weight(1f).testTag("bargain_analytics_profit_after_tile")
                )
            }

            // Rule Summary Banner
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = statusColor.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (analysis.maxRow.profitAfterDeduction < 0.0) Icons.Default.Warning else Icons.Default.TrendingDown,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Max Deduction Impact: -${nairaFormat.format(analysis.maxRow.deductibleAmount)} (${fmtPct(analysis.maxRow.equivalentPercent)}% of checkout)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusColor
                        )
                    }
                    Text(
                        text = "Instant Approval Rule: Any customer offer from ${nairaFormat.format(analysis.minDeductibleAmount)} to ${nairaFormat.format(analysis.maxDeductibleAmount)} is approved instantly. Any offer below ${nairaFormat.format(analysis.minDeductibleAmount)} or above ${nairaFormat.format(analysis.maxDeductibleAmount)} receives the lowest bracket deduction (${nairaFormat.format(analysis.minDeductibleAmount)}) as a kind offer.",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Bracket Step Matrix
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Bracket Step → Checkout Payable & Profit Matrix",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Text("Cut (₦)", fontSize = 10.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(0.95f))
                    Text("% eq.", fontSize = 10.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(0.65f))
                    Text("Payable", fontSize = 10.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1.1f))
                    Text("Profit", fontSize = 10.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1.05f))
                    Text("Margin", fontSize = 10.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(0.7f))
                }
                analysis.stepRows.forEach { row ->
                    val rowColor = when (row.healthStatus) {
                        ProfitHealthStatus.HEALTHY -> SuccessGreen
                        ProfitHealthStatus.CAUTION -> AccentGold
                        ProfitHealthStatus.LOSS -> AlertRed
                    }
                    val badgeBg = when {
                        row.isMinKindOffer -> AccentGold.copy(alpha = 0.14f)
                        row.isMaxCap -> CyberCyan.copy(alpha = 0.14f)
                        else -> Color.Transparent
                    }
                    val tag = when {
                        row.isMinKindOffer -> " min"
                        row.isMaxCap -> " max"
                        else -> ""
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 42.dp)
                            .background(badgeBg, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                            .testTag("bargain_analytics_step_${row.deductibleAmount.toLong()}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${nairaFormat.format(row.deductibleAmount)}$tag",
                            fontSize = 10.sp,
                            fontWeight = if (row.isMinKindOffer || row.isMaxCap) FontWeight.Black else FontWeight.Bold,
                            color = when {
                                row.isMinKindOffer -> AccentGold
                                row.isMaxCap -> CyberCyan
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(0.95f)
                        )
                        Text(
                            text = "${fmtPct2(row.equivalentPercent)}%",
                            fontSize = 9.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.weight(0.65f)
                        )
                        Text(
                            text = nairaFormat.format(row.payableAfterDeduction),
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1.1f)
                        )
                        Text(
                            text = nairaFormat.format(row.profitAfterDeduction),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = rowColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1.05f)
                        )
                        Row(
                            modifier = Modifier.weight(0.7f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (row.profitAfterDeduction >= 0.0) Icons.Default.TrendingUp else Icons.Default.TrendingDown,
                                contentDescription = null,
                                tint = rowColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = "${fmtPct(row.marginAfterDeductionPercent)}%",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black,
                                color = rowColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticMetricTile(
    label: String,
    value: String,
    subtext: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(accent.copy(alpha = 0.09f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Black,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtext,
                fontSize = 9.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun fmtPct(value: Double): String {
    return if (kotlin.math.abs(value - value.toLong()) < 0.05) {
        value.toLong().toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }
}

private fun fmtPct2(value: Double): String {
    return when {
        value > 0.0 && value < 0.1 -> String.format(Locale.US, "%.2f", value)
        kotlin.math.abs(value - value.toLong()) < 0.05 -> value.toLong().toString()
        else -> String.format(Locale.US, "%.1f", value)
    }
}
