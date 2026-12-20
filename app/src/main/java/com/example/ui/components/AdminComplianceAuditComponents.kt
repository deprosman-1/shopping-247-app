package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.AdminMasterEscrowMetrics
import com.example.data.model.PartnerComplianceTableRow
import com.example.data.model.PartnerOrganization
import com.example.data.model.SalesReportPeriod
import com.example.ui.theme.AccentGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.PaystackNavy
import com.example.ui.theme.PaystackTeal
import com.example.ui.theme.SuccessGreen
import java.text.NumberFormat

@Composable
fun AdminGlobalTimeframeAndSplitPanel(
    selectedPeriod: SalesReportPeriod,
    selectedDrilldownPartnerId: String?,
    partners: List<PartnerOrganization>,
    masterMetrics: AdminMasterEscrowMetrics,
    nairaFormat: NumberFormat,
    onSelectPeriod: (SalesReportPeriod) -> Unit,
    onSelectPartnerDrilldown: (String?) -> Unit,
    onExportCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeDrilldownPartner = partners.find { it.id == selectedDrilldownPartnerId }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, CyberCyan.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_master_timeframe_split_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (activeDrilldownPartner != null) {
                            "PARTNER DRILL-DOWN: ${activeDrilldownPartner.businessName.uppercase()}"
                        } else {
                            "MASTER ESCROW ANALYTICS & 6-INTERVAL SPLITS"
                        },
                        fontWeight = FontWeight.Black,
                        fontSize = 12.5.sp,
                        color = CyberCyan
                    )
                    Text(
                        text = "Timeframe: ${selectedPeriod.label} • Frozen disputes separated from 1-hr escrow",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onExportCsv,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SuccessGreen),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("admin_escrow_export_csv_button")
                ) {
                    Icon(Icons.Default.Download, contentDescription = "Export CSV", tint = SuccessGreen, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("CSV", fontSize = 11.sp, fontWeight = FontWeight.Black, color = SuccessGreen)
                }
            }

            if (activeDrilldownPartner != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AccentGold.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, AccentGold),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Scoped Drill-Down: ${activeDrilldownPartner.businessName} (${activeDrilldownPartner.id})",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = AccentGold,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = { onSelectPartnerDrilldown(null) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Exit drill-down", modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("All Partners", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 6 Timeframe Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SalesReportPeriod.entries.forEach { interval ->
                    val isSel = interval == selectedPeriod
                    FilterChip(
                        selected = isSel,
                        onClick = { onSelectPeriod(interval) },
                        label = { Text(interval.shortLabel, fontSize = 11.sp, fontWeight = if (isSel) FontWeight.Black else FontWeight.SemiBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyberCyan.copy(alpha = 0.22f),
                            selectedLabelColor = CyberCyan
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("admin_interval_chip_${interval.name.lowercase()}")
                    )
                }
            }

            // Partner Drill-Down Chip Strip
            if (partners.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedDrilldownPartnerId.isNullOrBlank(),
                        onClick = { onSelectPartnerDrilldown(null) },
                        label = { Text("All Partners", fontSize = 10.5.sp, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    partners.forEach { p ->
                        FilterChip(
                            selected = selectedDrilldownPartnerId == p.id,
                            onClick = { onSelectPartnerDrilldown(p.id) },
                            label = { Text(p.businessName, fontSize = 10.5.sp, fontWeight = FontWeight.Bold) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_drilldown_partner_${p.id}")
                        )
                    }
                }
            }

            // Separated Frozen Disputed vs Active Escrow vs Daily Split Release Summary
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Active Escrow (Waiting Delivery + 1-Hr)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(nairaFormat.format(masterMetrics.totalLockedInEscrowNaira), fontSize = 12.sp, fontWeight = FontWeight.Black, color = PaystackTeal)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Frozen Disputed Funds (30-Day SLA)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFEF4444))
                        Text(nairaFormat.format(masterMetrics.frozenDisputedFundsNaira), fontSize = 12.sp, fontWeight = FontWeight.Black, color = Color(0xFFEF4444))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Daily Split Released (Admin / Partner)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${nairaFormat.format(masterMetrics.dailySplitReleasedAdminNaira)} / ${nairaFormat.format(masterMetrics.dailySplitReleasedPartnerNaira)}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black,
                            color = SuccessGreen
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Units Sold & Gross (${selectedPeriod.shortLabel})", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${masterMetrics.totalUnitsSold} units • ${nairaFormat.format(masterMetrics.totalSalesGrossNaira)}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Per-Product Split Avg (Admin vs Partner)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${nairaFormat.format(masterMetrics.adminSplitPerProductAvgNaira)} vs ${nairaFormat.format(masterMetrics.partnerSplitPerProductAvgNaira)}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentGold
                        )
                    }
                }
            }

            // All-6-Interval Breakdown Summary
            Text("ALL-INTERVAL SPLIT COMPARISON", fontSize = 10.5.sp, fontWeight = FontWeight.Black, color = AccentGold)
            masterMetrics.intervalBreakdowns.forEach { ib ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${ib.period.shortLabel} (${ib.unitsSold}u)", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.9f))
                    Text("Gross ${nairaFormat.format(ib.grossSalesNaira)}", fontSize = 10.5.sp, modifier = Modifier.weight(1.1f))
                    Text("Adm ${nairaFormat.format(ib.adminSplitShareNaira)}", fontSize = 10.5.sp, color = AccentGold, modifier = Modifier.weight(1f))
                    Text("Prt ${nairaFormat.format(ib.partnerSplitShareNaira)}", fontSize = 10.5.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
                }
            }

            // Live YYYY-MM-DD HH:MM:SS Activity Stream
            if (masterMetrics.activityStream.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Schedule, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("REAL-TIME ESCROW FEED (YYYY-MM-DD HH:MM:SS)", fontSize = 10.5.sp, fontWeight = FontWeight.Black, color = CyberCyan)
                }
                masterMetrics.activityStream.take(8).forEach { ev ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${ev.timestampFormatted} • ${ev.partnerName.ifBlank { "Direct" }}",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${ev.orderId} • ${ev.eventType}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = nairaFormat.format(ev.grossNaira),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black,
                            color = if (ev.statusBadge.contains("FROZEN")) Color(0xFFEF4444) else SuccessGreen
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AdminPartnerDirectoryComplianceCard(
    complianceRows: List<PartnerComplianceTableRow>,
    nairaFormat: NumberFormat,
    onDrillDownPartner: (String) -> Unit,
    onRunHostingSweep: () -> Unit,
    onFlagUnremovedOfflineSale: (PartnerComplianceTableRow) -> Unit,
    onToggleCatalogLock: (PartnerComplianceTableRow) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, AccentGold.copy(alpha = 0.6f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_partner_compliance_table_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PARTNER DIRECTORY, INVENTORY & MOU COMPLIANCE (${complianceRows.size})",
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp,
                        color = AccentGold
                    )
                    Text(
                        text = "Tracks Sold, Out-of-Stock, Restocked, New Stock Balance, Offline Not Removed, Default Payment & Day-1 Hosting Lock.",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = onRunHostingSweep,
                colors = ButtonDefaults.buttonColors(containerColor = PaystackTeal, contentColor = PaystackNavy),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("admin_run_day1_hosting_sweep_button")
            ) {
                Icon(Icons.Default.AccountBalance, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Run 1st-of-Month Paystack Hosting Auto-Debit Sweep", fontWeight = FontWeight.Black, fontSize = 11.5.sp)
            }

            if (complianceRows.isEmpty()) {
                Text("No registered partner organizations yet.", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                complianceRows.forEach { row ->
                    val statusColor = when {
                        row.isCatalogLocked -> Color(0xFFEF4444)
                        row.notRemovedOfflineSaleQty > 0 -> AccentGold
                        else -> SuccessGreen
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("compliance_row_${row.partnerId}")
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    if (row.partnerLogoUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = row.partnerLogoUrl,
                                            contentDescription = "${row.partnerName} logo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .border(1.dp, statusColor, RoundedCornerShape(8.dp))
                                        )
                                    } else {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(statusColor.copy(alpha = 0.14f))
                                        ) {
                                            Icon(Icons.Default.Storefront, contentDescription = null, tint = statusColor, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(row.partnerName, fontWeight = FontWeight.Black, fontSize = 12.5.sp)
                                        Text("${row.partnerId} • ${row.primaryCategory}", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Surface(shape = RoundedCornerShape(6.dp), color = statusColor.copy(alpha = 0.16f)) {
                                    Text(
                                        text = row.catalogLockStatusLabel,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Black,
                                        color = statusColor,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Text(
                                text = "Sold: ${row.productsSoldUnits} (${nairaFormat.format(row.grossSalesNaira)}) • Out-of-Stock: ${row.outOfStockCount} • Restocked: ${row.restockedQty} • New Stock Balance: ${row.newStockBalanceUnits}",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Offline Sold: ${row.offlineSaleQty} • Removed: ${row.offlineRemovedFromCatalogQty} • Not Removed from Catalog: ${row.notRemovedOfflineSaleQty}",
                                fontSize = 10.5.sp,
                                fontWeight = if (row.notRemovedOfflineSaleQty > 0) FontWeight.Black else FontWeight.SemiBold,
                                color = if (row.notRemovedOfflineSaleQty > 0) Color(0xFFEF4444) else CyberCyan
                            )
                            Text(
                                text = "Default Payment: ${row.defaultPaymentLabel} • Hosting Fee (${nairaFormat.format(row.monthlyHostingFeeNaira)}): ${row.hostingFeeStatus} • Residual Bal: ${nairaFormat.format(row.residualBalanceNaira)} (Min ₦100,000)",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onDrillDownPartner(row.partnerId) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Drill Down", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { onFlagUnremovedOfflineSale(row) },
                                    border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.7f)),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Default.Warning, contentDescription = null, tint = AccentGold, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Flag Not Removed", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = AccentGold)
                                }
                                OutlinedButton(
                                    onClick = { onToggleCatalogLock(row) },
                                    border = BorderStroke(1.dp, statusColor),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(
                                        if (row.isCatalogLocked) Icons.Default.LockOpen else Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = statusColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (row.isCatalogLocked) "Unlock Catalog" else "Lock Catalog", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = statusColor)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
