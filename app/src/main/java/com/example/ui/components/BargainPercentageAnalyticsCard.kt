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
import androidx.compose.foundation.layout.height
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
    bargainPercent: Double,
    defaultFixedAmount: Double,
    minCheckoutThreshold: Double,
    designatedCategory: String,
    catalogProducts: List<Product>,
    nairaFormat: NumberFormat,
    onSelectSimulatedPercent: ((Double) -> Unit)? = null,
    canApplyPercentToInput: Boolean = false,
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

    val analysis = remember(checkoutPayable, bargainPercent, defaultFixedAmount, costRatioPct, explicitCostAmt) {
        BargainProfitAnalytics.compute(
            checkoutTotalPayable = checkoutPayable,
            bargainPercent = bargainPercent,
            defaultFixedBargainAmount = defaultFixedAmount,
            costRatioPercent = costRatioPct,
            explicitCostAmount = explicitCostAmt
        )
    }

    val comparisonRows = remember(checkoutPayable, defaultFixedAmount, costRatioPct, explicitCostAmt) {
        BargainProfitAnalytics.buildComparisonRows(
            checkoutTotalPayable = checkoutPayable,
            defaultFixedBargainAmount = defaultFixedAmount,
            costRatioPercent = costRatioPct,
            explicitCostAmount = explicitCostAmt,
            percents = listOf(5.0, 10.0, 15.0, 20.0, 25.0)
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
                        contentDescription = "Bargain percentage profit analytics",
                        tint = statusColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "PERCENTAGE ANALYTIC CONVERTER & PROFIT",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Live effect of ${fmtPct(analysis.bargainPercent)}% bargain on checkout total payable",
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
                listOf(25_000L, 50_000L, 100_000L, 200_000L, 500_000L).forEach { amt ->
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

            // Primary Conversion KPI Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnalyticMetricTile(
                    label = "${fmtPct(analysis.bargainPercent)}% Discount Cut",
                    value = "-${nairaFormat.format(analysis.discountFromPercent)}",
                    subtext = "Off ${nairaFormat.format(analysis.checkoutTotalPayable)}",
                    accent = AccentGold,
                    modifier = Modifier.weight(1f).testTag("bargain_analytics_discount_tile")
                )
                AnalyticMetricTile(
                    label = "New Payable Total",
                    value = nairaFormat.format(analysis.payableAfterPercentBargain),
                    subtext = "Cost basis: ${nairaFormat.format(analysis.costBasisAmount)}",
                    accent = CyberCyan,
                    modifier = Modifier.weight(1f).testTag("bargain_analytics_payable_tile")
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
                    label = "Profit After ${fmtPct(analysis.bargainPercent)}%",
                    value = nairaFormat.format(analysis.profitAfterPercentBargain),
                    subtext = "Margin: ${fmtPct(analysis.marginAfterPercentBargainPercent)}%",
                    accent = statusColor,
                    modifier = Modifier.weight(1f).testTag("bargain_analytics_profit_after_tile")
                )
            }

            // Profit Drop & Break-even summary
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (analysis.profitAfterPercentBargain < 0.0) Icons.Default.Warning else Icons.Default.TrendingDown,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Profit Impact: -${nairaFormat.format(analysis.profitDropAmount)} (${fmtPct(analysis.profitDropPercent)}% of profit)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = statusColor
                            )
                        }
                    }
                    Text(
                        text = "Break-Even Max Safe Bargain: ${fmtPct(analysis.breakEvenMaxBargainPercent)}% (above this, order turns into a loss).",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (analysis.isFixedAmountHigherThanPercent) {
                        Text(
                            text = "Cap Notice: Fixed Default Amount (${nairaFormat.format(analysis.defaultFixedBargainAmount)}) exceeds ${fmtPct(analysis.bargainPercent)}% (${nairaFormat.format(analysis.discountFromPercent)}). App allows up to ${nairaFormat.format(analysis.effectiveMaxDiscount)} (${fmtPct(analysis.effectiveDiscountPercent)}%), leaving payable ${nairaFormat.format(analysis.payableAfterEffectiveCap)} & profit ${nairaFormat.format(analysis.profitAfterEffectiveCap)}.",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (analysis.profitAfterEffectiveCap < 0.0) AlertRed else AccentGold,
                            modifier = Modifier.testTag("bargain_analytics_fixed_cap_warning")
                        )
                    } else {
                        Text(
                            text = "Active Cap Check: % Limit (${nairaFormat.format(analysis.discountFromPercent)}) ≥ Fixed Default (${nairaFormat.format(analysis.defaultFixedBargainAmount)}). Customer maximum discount is ${nairaFormat.format(analysis.effectiveMaxDiscount)}.",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Quick Percentage Comparison Table (5% - 25%)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Quick % → Checkout Payable & Profit Matrix",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (canApplyPercentToInput) {
                        Text(
                            text = "Tap row to apply %",
                            fontSize = 9.5.sp,
                            color = CyberCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Text("%", fontSize = 10.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(0.55f))
                    Text("Cut", fontSize = 10.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                    Text("Payable", fontSize = 10.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1.1f))
                    Text("Profit", fontSize = 10.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1.05f))
                    Text("Margin", fontSize = 10.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(0.7f))
                }
                comparisonRows.forEach { row ->
                    val isCurrent = kotlin.math.abs(row.bargainPercent - analysis.bargainPercent) < 0.05
                    val rowColor = when (row.healthStatus) {
                        ProfitHealthStatus.HEALTHY -> SuccessGreen
                        ProfitHealthStatus.CAUTION -> AccentGold
                        ProfitHealthStatus.LOSS -> AlertRed
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .background(
                                if (isCurrent) CyberCyan.copy(alpha = 0.14f) else Color.Transparent,
                                RoundedCornerShape(6.dp)
                            )
                            .clickable(enabled = canApplyPercentToInput && onSelectSimulatedPercent != null) {
                                onSelectSimulatedPercent?.invoke(row.bargainPercent)
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("bargain_analytics_row_${row.bargainPercent.toInt()}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${row.bargainPercent.toInt()}%",
                            fontSize = 10.5.sp,
                            fontWeight = if (isCurrent) FontWeight.Black else FontWeight.Bold,
                            color = if (isCurrent) CyberCyan else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(0.55f)
                        )
                        Text(
                            text = nairaFormat.format(row.discountFromPercent),
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = nairaFormat.format(row.payableAfterPercentBargain),
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1.1f)
                        )
                        Text(
                            text = nairaFormat.format(row.profitAfterPercentBargain),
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
                                imageVector = if (row.profitAfterPercentBargain >= 0.0) Icons.Default.TrendingUp else Icons.Default.TrendingDown,
                                contentDescription = null,
                                tint = rowColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = "${fmtPct(row.marginAfterPercentBargainPercent)}%",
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
