package com.example.ui.screens

import android.widget.Toast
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.CustomerAccountDestination
import com.example.MainViewModel
import com.example.data.model.CashlessEscrowState
import com.example.data.model.EscrowPayoutRecord
import com.example.data.model.EscrowStatus
import com.example.data.model.PartnerEscrowTransactionRow
import com.example.data.model.PartnerMouActivationStatus
import com.example.data.model.SalesReportPeriod
import com.example.data.model.formatTimestampSeconds
import com.example.ui.components.SynchronizedDisputeResolutionPanel
import com.example.ui.theme.AccentGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.PaystackNavy
import com.example.ui.theme.PaystackTeal
import com.example.ui.theme.SuccessGreen
import com.example.util.PartnerDocumentExporter
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class PartnerLedgerFilter(val label: String) {
    ALL("All Orders"),
    LOCKED("Locked in Escrow"),
    RELEASED("Released"),
    DISPUTED("Disputed"),
    PAYOUTS("Settlement Payouts")
}

@Composable
fun PartnerEscrowDashboardPage(
    viewModel: MainViewModel,
    scrollable: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val mouState by viewModel.partnerMouActivationState.collectAsState()
    val allOrders by viewModel.allOrders.collectAsState()
    val allProducts by viewModel.allProducts.collectAsState()
    val partnerTransactions by viewModel.partnerTransactions.collectAsState()
    val returnRequests by viewModel.returnRequests.collectAsState()
    val escrowLedger by viewModel.escrowLedger.collectAsState()
    val escrowPayouts by viewModel.escrowPayouts.collectAsState()
    val storeProfile by viewModel.storeProfile.collectAsState()

    val nairaFormat = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply {
            maximumFractionDigits = 0
        }
    }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

    var selectedPartnerId by remember(mouState.matchedPartner?.id) {
        mutableStateOf(mouState.matchedPartner?.id.orEmpty())
    }
    var selectedFilter by remember { mutableStateOf(PartnerLedgerFilter.ALL) }
    var selectedPeriod by remember { mutableStateOf(SalesReportPeriod.MONTHLY) }
    var isSyncing by remember { mutableStateOf(false) }
    var showFundUnlockDialog by remember { mutableStateOf(false) }
    var liveNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            liveNowMs = System.currentTimeMillis()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (scrollable) Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
                else Modifier.padding(vertical = 4.dp)
            )
            .testTag("partner_escrow_dashboard_page"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!mouState.isActive || mouState.matchedPartner == null) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                border = BorderStroke(1.3.dp, AccentGold.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("partner_escrow_inactive_gate")
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(shape = RoundedCornerShape(999.dp), color = AccentGold.copy(alpha = 0.16f)) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Partner Escrow Inactive",
                            tint = AccentGold,
                            modifier = Modifier.padding(14.dp).size(34.dp)
                        )
                    }
                    Surface(shape = RoundedCornerShape(999.dp), color = AccentGold.copy(alpha = 0.18f)) {
                        Text(
                            text = "INACTIVE • PARTNERSHIP MOU REQUIRED",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = AccentGold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                    Text(
                        text = "Partner Escrow Dashboard is Inactive",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = mouState.helperMessage.ifBlank {
                            "Sign and finalize your Partnership MOU with Shoppapp Admin to unlock live monitoring of your products sold, locked escrow balances, and payouts released to your account."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    val ctaLabel = if (mouState.status == PartnerMouActivationStatus.INACTIVE_NO_CUSTOMER) {
                        "Sign In / Create Account"
                    } else {
                        "Open Partnership & Sign MOU"
                    }
                    Button(
                        onClick = {
                            if (mouState.status == PartnerMouActivationStatus.INACTIVE_NO_CUSTOMER) {
                                viewModel.selectCustomerAccountDestination(CustomerAccountDestination.WELCOME_PROFILE)
                            } else {
                                viewModel.selectCustomerAccountDestination(CustomerAccountDestination.PARTNERSHIP)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = PaystackNavy),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("partner_escrow_go_to_mou_button")
                    ) {
                        Icon(Icons.Default.Handshake, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(ctaLabel, fontWeight = FontWeight.Black)
                    }
                }
            }
            return@Column
        }

        val activePartners = mouState.allMatchedPartners.ifEmpty { listOfNotNull(mouState.matchedPartner) }
        val activeOrg = activePartners.find { it.id == selectedPartnerId } ?: activePartners.first()
        val effectivePartnerId = activeOrg.id

        // Strict Tenant Isolation: ALL data scoped exclusively by authenticated effectivePartnerId
        val summary = remember(effectivePartnerId, selectedPeriod, allOrders, allProducts, partnerTransactions, escrowLedger, escrowPayouts, liveNowMs) {
            viewModel.computePartnerIsolatedSnapshot(effectivePartnerId, selectedPeriod, liveNowMs)
        }
        val partnerProducts = remember(allProducts, effectivePartnerId) {
            allProducts.filter { it.partnerId == effectivePartnerId }
        }
        val partnerScopedTxns = remember(partnerTransactions, effectivePartnerId) {
            partnerTransactions.filter { it.partnerId == effectivePartnerId }
        }
        val ordersById = remember(allOrders) { allOrders.associateBy { it.orderId } }
        val isCatalogLocked = activeOrg.isCatalogLocked || summary.catalogLockReason.isNotBlank()

        // Catalog Lock Alert Banner (Sec 5.3)
        if (isCatalogLocked) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF7F1D1D).copy(alpha = 0.25f)),
                border = BorderStroke(1.5.dp, Color(0xFFEF4444)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("partner_catalog_locked_banner")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Warning, contentDescription = "Catalog Locked", tint = Color(0xFFEF4444), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = summary.catalogLockReason.ifBlank { "CATALOG LOCKED — HOSTING FEE UNPAID" },
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp,
                            color = Color(0xFFFCA5A5)
                        )
                    }
                    Text(
                        text = "Sec 5.1–5.3: Maintain ₦100,000.00 minimum residual balance plus ${nairaFormat.format(activeOrg.monthlyHostingPayment)} monthly hosting fee. Current residual: ${nairaFormat.format(activeOrg.residualBalanceNaira)}.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Button(
                        onClick = { showFundUnlockDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = PaystackNavy),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("partner_unlock_hosting_button")
                    ) {
                        Icon(Icons.Default.AccountBalance, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Fund Account & Auto-Debit Hosting Fee to Unlock", fontWeight = FontWeight.Black, fontSize = 11.5.sp)
                    }
                }
            }
        }

        // Tenant-Isolated Partner Header Card with Partner ID, Name & Logo
        Card(
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.2.dp, PaystackTeal.copy(alpha = 0.6f)),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("partner_escrow_active_header_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(colors = listOf(Color(0xFF062E22), Color(0xFF0B3B36), Color(0xFF0E293D))))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        val logoModel = summary.partnerLogoUrl.ifBlank { activeOrg.logoUrl.ifBlank { activeOrg.sampleProductImageUrl } }
                        if (logoModel.isNotBlank()) {
                            AsyncImage(
                                model = logoModel,
                                contentDescription = "${activeOrg.businessName} Logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.2.dp, CyberCyan, RoundedCornerShape(12.dp))
                            )
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CyberCyan.copy(alpha = 0.16f))
                            ) {
                                Icon(Icons.Default.Storefront, contentDescription = "Partner Logo", tint = CyberCyan, modifier = Modifier.size(24.dp))
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = "Isolated Tenant", tint = SuccessGreen, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "ID: ${activeOrg.id} • TENANT ISOLATED",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    color = SuccessGreen
                                )
                            }
                            Text(
                                text = summary.partnerName.ifBlank { activeOrg.businessName },
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Residual: ${nairaFormat.format(activeOrg.residualBalanceNaira)} (Min ₦100,000) • Hosting: ${summary.hostingFeeStatus}",
                                fontSize = 10.sp,
                                color = CyberCyan
                            )
                        }
                    }
                    OutlinedButton(
                        enabled = !isSyncing,
                        onClick = {
                            isSyncing = true
                            viewModel.syncCashlessEscrowDashboardFromCloud { _, msg ->
                                isSyncing = false
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        },
                        border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.7f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("partner_escrow_sync_button")
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = CyberCyan)
                        } else {
                            Icon(Icons.Default.CloudSync, contentDescription = "Sync Partner Ledger", tint = CyberCyan, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Sync", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CyberCyan)
                    }
                }

                // 6-Interval Timeframe Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SalesReportPeriod.entries.forEach { period ->
                        val isSel = selectedPeriod == period
                        FilterChip(
                            selected = isSel,
                            onClick = { selectedPeriod = period },
                            label = { Text(period.shortLabel, fontSize = 10.5.sp, fontWeight = if (isSel) FontWeight.Black else FontWeight.Medium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentGold.copy(alpha = 0.25f),
                                selectedLabelColor = AccentGold,
                                labelColor = Color.White.copy(alpha = 0.8f)
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("partner_interval_chip_${period.name.lowercase()}")
                        )
                    }
                }

                if (activePartners.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        activePartners.forEach { org ->
                            FilterChip(
                                selected = org.id == effectivePartnerId,
                                onClick = { selectedPartnerId = org.id },
                                label = { Text(org.businessName, fontSize = 11.5.sp, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PartnerEscrowKpiTile(
                        title = "Products Sold (${summary.totalUnitsSold} units)",
                        amount = nairaFormat.format(summary.grossSalesNaira),
                        subtext = "${summary.totalOrdersCount} order(s) • ${selectedPeriod.shortLabel}",
                        accent = CyberCyan,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("partner_escrow_kpi_sold")
                    )
                    PartnerEscrowKpiTile(
                        title = "Platform Split Fee",
                        amount = nairaFormat.format(summary.adminCommissionNaira),
                        subtext = "Avg ${nairaFormat.format(summary.adminSplitPerProductAvgNaira)}/unit",
                        accent = Color(0xFFFDE68A),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("partner_escrow_kpi_commission")
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PartnerEscrowKpiTile(
                        title = "Locked / Frozen Escrow",
                        amount = nairaFormat.format(summary.lockedInEscrowNaira + summary.disputedHoldNaira),
                        subtext = if (summary.disputedHoldNaira > 0.0) {
                            "Incl. ${nairaFormat.format(summary.disputedHoldNaira)} 30d dispute"
                        } else {
                            "Awaiting release"
                        },
                        accent = AccentGold,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("partner_escrow_kpi_locked")
                    )
                    PartnerEscrowKpiTile(
                        title = "Released to Account",
                        amount = nairaFormat.format(summary.releasedToPartnerNaira),
                        subtext = "Daily release: ${nairaFormat.format(summary.dailySplitReleaseNaira)}",
                        accent = SuccessGreen,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("partner_escrow_kpi_released")
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val csv = viewModel.buildEscrowCsvReport("PARTNER", effectivePartnerId, selectedPeriod)
                            PartnerDocumentExporter.shareCsvReport(
                                context = context,
                                fileName = "${activeOrg.id}_${selectedPeriod.shortLabel}_Escrow",
                                subject = "${activeOrg.businessName} Partner Escrow CSV (${selectedPeriod.shortLabel})",
                                csvContent = csv
                            )
                        },
                        border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("partner_export_csv_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Export CSV", fontSize = 11.sp, fontWeight = FontWeight.Black, color = CyberCyan)
                    }
                    OutlinedButton(
                        onClick = {
                            PartnerDocumentExporter.shareSalesReportPdf(
                                context = context,
                                partner = activeOrg,
                                period = selectedPeriod,
                                partnerProducts = partnerProducts,
                                transactions = partnerScopedTxns,
                                storeProfile = storeProfile
                            )
                        },
                        border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("partner_export_pdf_button")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = AccentGold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Export PDF", fontSize = 11.sp, fontWeight = FontWeight.Black, color = AccentGold)
                    }
                }
            }
        }

        // Partner 6-Interval Revenue Split & Inventory Summary Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("YOUR 6-INTERVAL REVENUE SPLIT & STOCK SUMMARY", fontWeight = FontWeight.Black, fontSize = 11.5.sp, color = CyberCyan)
                Text(
                    text = "Remaining Stock: ${summary.remainingInventoryUnits} • Offline Sold: ${summary.offlineSoldUnits} • Not Removed Flag: ${summary.notRemovedFromCatalogUnits}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (summary.notRemovedFromCatalogUnits > 0) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurface
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                summary.intervalBreakdowns.forEach { ib ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${ib.period.shortLabel} (${ib.unitsSold}u)", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("Gross ${nairaFormat.format(ib.grossSalesNaira)}", fontSize = 10.5.sp, modifier = Modifier.weight(1f))
                        Text("Your Net ${nairaFormat.format(ib.partnerSplitShareNaira)}", fontSize = 10.5.sp, fontWeight = FontWeight.Black, color = SuccessGreen)
                    }
                }
            }
        }

        // Offline Sale Quick Action Panel ("Mark Offline Sale as Sold")
        if (partnerProducts.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("partner_offline_sold_quick_panel")
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.PointOfSale, contentDescription = null, tint = AccentGold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("INVENTORY & MARK OFFLINE SALE AS SOLD", fontWeight = FontWeight.Black, fontSize = 11.5.sp, color = AccentGold)
                    }
                    Text(
                        text = "Keep catalog accurate: tap 'Mark Offline Sale as Sold' whenever you sell an item offline so Admin does not flag 'Not Removed from Catalog'.",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    partnerProducts.take(8).forEach { prod ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(prod.title, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "Stock: ${prod.stockQuantity} • ${nairaFormat.format(prod.basePrice)}",
                                    fontSize = 10.5.sp,
                                    color = if (prod.stockQuantity <= 0) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                enabled = prod.stockQuantity > 0,
                                onClick = {
                                    viewModel.markOfflineSaleAsSold(
                                        partnerId = effectivePartnerId,
                                        productId = prod.id,
                                        quantitySold = 1
                                    ) { _, msg ->
                                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = PaystackNavy),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("partner_escrow_mark_offline_sold_${prod.id}")
                            ) {
                                Text("Mark Offline Sale as Sold", fontSize = 10.5.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }
        }

        // Synchronized Partner-Isolated Dispute Resolution Tracker
        SynchronizedDisputeResolutionPanel(
            role = "PARTNER",
            partnerFilterId = effectivePartnerId,
            requests = returnRequests,
            ordersById = ordersById
        )

        // Second-by-Second YYYY-MM-DD HH:MM:SS Activity Stream (Strictly Tenant Filtered)
        if (summary.activityFeed.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("LIVE ACTIVITY FEED (YYYY-MM-DD HH:MM:SS)", fontWeight = FontWeight.Black, fontSize = 11.5.sp, color = CyberCyan)
                    }
                    summary.activityFeed.take(10).forEach { ev ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ev.timestampFormatted, fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${ev.orderId} • ${ev.eventType}", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(
                                text = nairaFormat.format(ev.partnerSplitNaira),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black,
                                color = if (ev.statusBadge.contains("FROZEN")) Color(0xFFEF4444) else SuccessGreen
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PartnerLedgerFilter.entries.forEach { filter ->
                val count = when (filter) {
                    PartnerLedgerFilter.ALL -> summary.transactions.size
                    PartnerLedgerFilter.LOCKED -> summary.transactions.count {
                        it.escrowStatus == EscrowStatus.HELD ||
                            it.escrowStatus == EscrowStatus.DELIVERY_CONFIRMED ||
                            it.cashlessState == CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY ||
                            it.cashlessState == CashlessEscrowState.IN_ESCROW_1HR_INSPECTION
                    }
                    PartnerLedgerFilter.RELEASED -> summary.transactions.count {
                        it.escrowStatus == EscrowStatus.RELEASED || it.cashlessState == CashlessEscrowState.RELEASED
                    }
                    PartnerLedgerFilter.DISPUTED -> summary.transactions.count {
                        it.escrowStatus == EscrowStatus.DISPUTED || it.cashlessState == CashlessEscrowState.DISPUTED_HOLD
                    }
                    PartnerLedgerFilter.PAYOUTS -> summary.payouts.size
                }
                val isSelected = selectedFilter == filter
                FilterChip(
                    selected = isSelected,
                    onClick = { selectedFilter = filter },
                    label = {
                        Text(
                            text = "${filter.label} ($count)",
                            fontSize = 11.5.sp,
                            fontWeight = if (isSelected) FontWeight.Black else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyberCyan.copy(alpha = 0.20f),
                        selectedLabelColor = CyberCyan
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("partner_escrow_filter_${filter.name.lowercase()}")
                )
            }
        }

        if (selectedFilter == PartnerLedgerFilter.PAYOUTS) {
            if (summary.payouts.isEmpty()) {
                PartnerEmptyLedgerCard("No settlement payouts released to your account yet.")
            } else {
                summary.payouts.forEach { payout ->
                    PartnerPayoutRowCard(
                        payout = payout,
                        nairaFormat = nairaFormat,
                        dateFormat = dateFormat
                    )
                }
            }
        } else {
            val filteredRows = remember(summary.transactions, selectedFilter) {
                summary.transactions.filter { row ->
                    when (selectedFilter) {
                        PartnerLedgerFilter.ALL -> true
                        PartnerLedgerFilter.LOCKED -> row.escrowStatus == EscrowStatus.HELD ||
                            row.escrowStatus == EscrowStatus.DELIVERY_CONFIRMED ||
                            row.cashlessState == CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY ||
                            row.cashlessState == CashlessEscrowState.IN_ESCROW_1HR_INSPECTION
                        PartnerLedgerFilter.RELEASED -> row.escrowStatus == EscrowStatus.RELEASED ||
                            row.cashlessState == CashlessEscrowState.RELEASED
                        PartnerLedgerFilter.DISPUTED -> row.escrowStatus == EscrowStatus.DISPUTED ||
                            row.cashlessState == CashlessEscrowState.DISPUTED_HOLD
                        PartnerLedgerFilter.PAYOUTS -> false
                    }
                }
            }
            if (filteredRows.isEmpty()) {
                PartnerEmptyLedgerCard("No partner transaction records match this filter yet.")
            } else {
                filteredRows.forEach { row ->
                    PartnerEscrowTransactionCard(
                        row = row,
                        nairaFormat = nairaFormat,
                        dateFormat = dateFormat
                    )
                }
            }
        }
    }

    if (showFundUnlockDialog && mouState.matchedPartner != null) {
        val activeOrg = (mouState.allMatchedPartners.find { it.id == selectedPartnerId } ?: mouState.matchedPartner!!)
        val suggestedDeposit = ((100_000.0 + activeOrg.monthlyHostingPayment) - activeOrg.residualBalanceNaira).coerceAtLeast(activeOrg.monthlyHostingPayment)
        var depositInput by remember(activeOrg.id) { mutableStateOf(suggestedDeposit.toInt().toString()) }
        AlertDialog(
            onDismissRequest = { showFundUnlockDialog = false },
            title = { Text("Fund Residual & Unlock Catalog", fontWeight = FontWeight.Black) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Sec 5.1–5.3 requires ₦100,000.00 minimum residual balance + ${nairaFormat.format(activeOrg.monthlyHostingPayment)} monthly hosting fee. Enter deposit to credit your official business bank balance & trigger Paystack auto-debit:",
                        fontSize = 11.5.sp
                    )
                    OutlinedTextField(
                        value = depositInput,
                        onValueChange = { depositInput = it.filter { c -> c.isDigit() } },
                        label = { Text("Credit Deposit Amount (₦)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("partner_unlock_deposit_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val dep = depositInput.toDoubleOrNull() ?: 0.0
                        viewModel.creditPartnerHostingAndUnlockCatalog(activeOrg.id, dep) { ok, msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            if (ok) showFundUnlockDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = PaystackNavy),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Credit & Unlock Now", fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { showFundUnlockDialog = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun PartnerEscrowKpiTile(
    title: String,
    amount: String,
    subtext: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
            Text(
                text = title,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.82f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = amount,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtext,
                fontSize = 9.5.sp,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PartnerEscrowTransactionCard(
    row: PartnerEscrowTransactionRow,
    nairaFormat: NumberFormat,
    dateFormat: SimpleDateFormat
) {
    val isReleased = row.escrowStatus == EscrowStatus.RELEASED || row.cashlessState == CashlessEscrowState.RELEASED
    val isDisputed = row.escrowStatus == EscrowStatus.DISPUTED || row.cashlessState == CashlessEscrowState.DISPUTED_HOLD
    val isRefunded = row.escrowStatus == EscrowStatus.REFUNDED || row.cashlessState == CashlessEscrowState.REFUNDED
    val statusColor = when {
        isReleased -> SuccessGreen
        isDisputed -> Color(0xFFEF4444)
        isRefunded -> CyberCyan
        else -> AccentGold
    }
    val statusText = when {
        isReleased -> "RELEASED TO ACCOUNT"
        isDisputed -> "FROZEN > 1-HR • 30D SLA"
        isRefunded -> "REFUNDED (COMM. FORFEITED)"
        row.escrowStatus == EscrowStatus.HELD || row.escrowStatus == EscrowStatus.DELIVERY_CONFIRMED -> "LOCKED IN ESCROW"
        else -> "AWAITING PAYMENT"
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("partner_escrow_tx_row_${row.orderId}")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.orderId,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Customer: ${row.customerName.ifBlank { "Shoppapp Buyer" }} • ${row.unitsCount} unit(s)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(shape = RoundedCornerShape(8.dp), color = statusColor.copy(alpha = 0.16f)) {
                    Text(
                        text = statusText,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (row.itemsSummary.isNotBlank()) {
                Text(
                    text = row.itemsSummary,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("partner_order_mou_split_${row.orderId}")
            ) {
                Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "Partner MOU Split",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        color = AccentGold
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Your Product Sales (Gross)", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(nairaFormat.format(row.grossAmount), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Shoppapp Commission", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("-${nairaFormat.format(row.adminCommissionAmount)}", fontSize = 11.sp, color = AccentGold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Your Net Settlement", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(
                            nairaFormat.format(row.partnerNetAmount),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            color = statusColor
                        )
                    }
                    if (row.heldAt > 0L) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Timestamp", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatTimestampSeconds(row.heldAt), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                    if (isReleased && row.releasedAt > 0L) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Released Timestamp", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatTimestampSeconds(row.releasedAt), fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = SuccessGreen)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PartnerPayoutRowCard(
    payout: EscrowPayoutRecord,
    nairaFormat: NumberFormat,
    dateFormat: SimpleDateFormat
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("partner_escrow_payout_row_${payout.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Order ${payout.orderId}",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.5.sp
                    )
                }
                Text(
                    text = "Ref: ${payout.paystackTransferRef.ifBlank { payout.payoutKey }} • ${payout.triggerSource}",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Released: ${formatTimestampSeconds(payout.createdAt)}",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = SuccessGreen,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = nairaFormat.format(payout.amountNaira),
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
                color = SuccessGreen
            )
        }
    }
}

@Composable
private fun PartnerEmptyLedgerCard(message: String) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(32.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
