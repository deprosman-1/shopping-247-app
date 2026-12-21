package com.example.ui.components

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.MainViewModel
import com.example.data.model.CashlessEscrowState
import com.example.data.model.EscrowLedgerEntry
import com.example.data.model.EscrowStatus
import com.example.data.model.Order
import com.example.data.model.PartnerComplianceTableRow
import com.example.data.model.SalesReportPeriod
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

private enum class AdminEscrowFilter(val label: String) {
    ALL("All"),
    CUSTOMER_FLOW("Customer Flow"),
    PARTNER_LEDGERS("Partner Ledgers"),
    AWAITING_OTP("Awaiting Delivery OTP"),
    INSPECTION_1HR("1-Hr Inspection"),
    RELEASED("Released"),
    DISPUTED("Disputed Hold"),
    REFUNDED("Refunded"),
    PAYOUTS_LOGS("Splits & Rules")
}

@Composable
fun AdminEscrowLedgerSection(
    viewModel: MainViewModel,
    orders: List<Order>,
    onRequestFullScreen: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ledgerEntries by viewModel.escrowLedger.collectAsState()
    val escrowPayouts by viewModel.escrowPayouts.collectAsState()
    val escrowAuditLogs by viewModel.escrowAuditLogs.collectAsState()
    val storeProfile by viewModel.storeProfile.collectAsState()
    val allProducts by viewModel.allProducts.collectAsState()
    val partnerOrganizations by viewModel.partnerOrganizations.collectAsState()
    val partnerTransactions by viewModel.partnerTransactions.collectAsState()
    val partnerSubmissions by viewModel.partnerSubmissions.collectAsState()
    val returnRequests by viewModel.returnRequests.collectAsState()

    var isSyncing by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(AdminEscrowFilter.ALL) }
    var selectedPeriod by remember { mutableStateOf(SalesReportPeriod.MONTHLY) }
    var drilldownPartnerId by remember { mutableStateOf<String?>(null) }
    var flagTargetPartner by remember { mutableStateOf<PartnerComplianceTableRow?>(null) }
    var releaseTarget by remember { mutableStateOf<EscrowLedgerEntry?>(null) }
    var refundTarget by remember { mutableStateOf<EscrowLedgerEntry?>(null) }
    var otpTargetOrderId by remember { mutableStateOf<String?>(null) }
    var visibleEntryLimit by remember(selectedFilter, searchQuery) { mutableStateOf(20) }
    var visibleCustomerLimit by remember(searchQuery) { mutableStateOf(20) }
    var liveNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        isSyncing = true
        viewModel.syncCashlessEscrowDashboardFromCloud { _, _ ->
            isSyncing = false
        }
    }

    val liveNowMinuteBucket = liveNowMs / 60_000L

    val nairaFormat = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply {
            maximumFractionDigits = 0
        }
    }
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }

    val ordersById = remember(orders) { orders.associateBy { it.orderId } }
    val partnerSummaries = remember(orders, ledgerEntries, escrowPayouts) {
        viewModel.getAllPartnerEscrowSummaries().distinctBy { it.partnerId }
    }
    val shoppappDirectSummary = remember(orders, ledgerEntries, escrowPayouts) {
        viewModel.getShoppappDirectEscrowSummary()
    }
    val customerSummaries = remember(orders, ledgerEntries) {
        viewModel.computeCustomerEscrowSummaries().distinctBy { it.customerId }
    }
    val masterMetrics = remember(selectedPeriod, drilldownPartnerId, orders, ledgerEntries, partnerTransactions, partnerOrganizations, liveNowMinuteBucket) {
        viewModel.computeAdminMasterEscrowMetrics(
            period = selectedPeriod,
            partnerFilterId = drilldownPartnerId,
            nowMs = liveNowMs
        )
    }
    val partnerComplianceRows = remember(partnerOrganizations, allProducts, partnerTransactions, partnerSubmissions, escrowPayouts, orders) {
        viewModel.computeAdminPartnerComplianceRows()
    }

    val combinedEntries = remember(ledgerEntries, orders) {
        val byOrderId = ledgerEntries.associateBy { it.orderId }.toMutableMap()
        orders.filter {
            it.cashlessState != CashlessEscrowState.UNPAID ||
                it.escrowStatus != EscrowStatus.NONE ||
                it.paymentMethod == com.example.data.model.PaymentMethod.POS_TRANSFER ||
                it.paymentMethod == com.example.data.model.PaymentMethod.PAYSTACK ||
                it.paymentMethod == com.example.data.model.PaymentMethod.SAVED_CARD ||
                it.paymentMethod == com.example.data.model.PaymentMethod.CASH_ON_DELIVERY
        }.forEach { ord ->
            val existing = byOrderId[ord.orderId]
            val resolvedSplits = existing?.partnerSplits?.ifEmpty { ord.partnerSplits } ?: ord.partnerSplits
            val amt = ord.escrowAmount.takeIf { it > 0.0 } ?: ord.totalAmount
            val partnerSplit = if (resolvedSplits.isNotEmpty()) {
                resolvedSplits.sumOf { it.partnerNetAmount }
            } else if (ord.partnerId.isNotBlank()) {
                ord.partnerNetPayout.coerceAtLeast(0.0)
            } else 0.0
            val adminSplit = (amt - partnerSplit).coerceAtLeast(0.0)
            val resolvedPartnerLabel = when {
                resolvedSplits.size > 1 -> resolvedSplits.joinToString(", ") { it.partnerName }
                resolvedSplits.size == 1 -> resolvedSplits.first().partnerName
                ord.partnerName.isNotBlank() -> ord.partnerName
                else -> existing?.partnerName.orEmpty()
            }
            val resolvedReleasedAt = existing?.releasedAt?.takeIf { it > 0L }
                ?: ord.buyerConfirmedDeliveryAt.takeIf {
                    it > 0L && (ord.escrowStatus == EscrowStatus.RELEASED || ord.cashlessState == CashlessEscrowState.RELEASED)
                }
                ?: 0L
            byOrderId[ord.orderId] = (existing ?: EscrowLedgerEntry(
                id = "ESC-${ord.orderId}",
                orderId = ord.orderId,
                customerId = ord.customerId.ifBlank { "guest" },
                customerPhone = ord.customerPhone,
                partnerId = ord.partnerId,
                partnerName = resolvedPartnerLabel,
                grossAmount = amt,
                platformFeeAmount = adminSplit,
                vendorPayoutAmount = partnerSplit,
                paymentReference = ord.paymentReference,
                paymentMode = ord.cashlessPaymentMode.title,
                cashlessState = ord.cashlessState,
                status = ord.escrowStatus,
                heldAt = ord.createdAt,
                deliveredAt = ord.deliveredAtMs,
                otpVerifiedAt = ord.otpVerifiedAtMs,
                otpGpsCoords = ord.otpGpsCoords,
                releaseAfterAt = ord.escrowExpiresAtMs.takeIf { it > 0L } ?: ord.escrowReleaseAt,
                releasedAt = resolvedReleasedAt,
                disputeFlag = ord.disputeFlag,
                disputeCategory = ord.disputeCategory,
                disputePhotoUri = ord.disputePhotoUri,
                note = ord.verificationNote.ifBlank { ord.cashlessState.label },
                partnerSplits = resolvedSplits
            )).copy(
                partnerName = resolvedPartnerLabel.ifBlank { existing?.partnerName.orEmpty() },
                cashlessState = ord.cashlessState,
                status = ord.escrowStatus,
                heldAt = existing?.heldAt?.takeIf { it > 0L } ?: ord.createdAt,
                deliveredAt = ord.deliveredAtMs.takeIf { it > 0L } ?: existing?.deliveredAt ?: 0L,
                otpVerifiedAt = ord.otpVerifiedAtMs.takeIf { it > 0L } ?: existing?.otpVerifiedAt ?: 0L,
                otpGpsCoords = ord.otpGpsCoords.ifBlank { existing?.otpGpsCoords.orEmpty() },
                releaseAfterAt = ord.escrowExpiresAtMs.takeIf { it > 0L }
                    ?: ord.escrowReleaseAt.takeIf { it > 0L }
                    ?: existing?.releaseAfterAt
                    ?: 0L,
                releasedAt = resolvedReleasedAt,
                disputeFlag = ord.disputeFlag || existing?.disputeFlag == true,
                partnerSplits = resolvedSplits
            )
        }
        byOrderId.values.sortedByDescending { it.heldAt }
    }

    val awaitingOtpEntries = remember(combinedEntries) {
        combinedEntries.filter { it.cashlessState == CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY }
    }
    val inspectionEntries = remember(combinedEntries) {
        combinedEntries.filter { it.cashlessState == CashlessEscrowState.IN_ESCROW_1HR_INSPECTION }
    }
    LaunchedEffect(inspectionEntries.isNotEmpty()) {
        while (inspectionEntries.isNotEmpty()) {
            delay(1000L)
            liveNowMs = System.currentTimeMillis()
        }
    }
    val releasedEntries = remember(combinedEntries) {
        combinedEntries.filter { it.cashlessState == CashlessEscrowState.RELEASED || it.status == EscrowStatus.RELEASED }
    }
    val disputedEntries = remember(combinedEntries) {
        combinedEntries.filter { it.cashlessState == CashlessEscrowState.DISPUTED_HOLD || it.disputeFlag }
    }
    val refundedEntries = remember(combinedEntries) {
        combinedEntries.filter { it.cashlessState == CashlessEscrowState.REFUNDED || it.status == EscrowStatus.REFUNDED }
    }

    val metrics = remember(combinedEntries, escrowPayouts, releasedEntries, liveNowMs) {
        val oneDayAgo = liveNowMs - 24L * 60L * 60L * 1000L
        val lockedList = combinedEntries.filter {
            (it.cashlessState == CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY ||
                it.cashlessState == CashlessEscrowState.IN_ESCROW_1HR_INSPECTION ||
                it.status == EscrowStatus.HELD ||
                it.status == EscrowStatus.DELIVERY_CONFIRMED) &&
                it.cashlessState != CashlessEscrowState.RELEASED &&
                it.status != EscrowStatus.RELEASED &&
                it.cashlessState != CashlessEscrowState.REFUNDED &&
                it.status != EscrowStatus.REFUNDED &&
                !it.disputeFlag &&
                it.cashlessState != CashlessEscrowState.DISPUTED_HOLD
        }
        val inspList = combinedEntries.filter {
            it.cashlessState == CashlessEscrowState.IN_ESCROW_1HR_INSPECTION &&
                it.status != EscrowStatus.RELEASED &&
                it.status != EscrowStatus.REFUNDED
        }
        val releasedTodayList = combinedEntries.filter {
            (it.cashlessState == CashlessEscrowState.RELEASED || it.status == EscrowStatus.RELEASED) &&
                (it.releasedAt == 0L || it.releasedAt >= oneDayAgo)
        }
        val disputeList = combinedEntries.filter {
            (it.cashlessState == CashlessEscrowState.DISPUTED_HOLD || it.status == EscrowStatus.DISPUTED || it.disputeFlag) &&
                it.cashlessState != CashlessEscrowState.REFUNDED &&
                it.status != EscrowStatus.REFUNDED &&
                it.cashlessState != CashlessEscrowState.RELEASED &&
                it.status != EscrowStatus.RELEASED
        }
        val lockedNaira = lockedList.sumOf { it.grossAmount }
        val disputeNaira = disputeList.sumOf { it.grossAmount }
        val partnerDisbursed = escrowPayouts
            .filter { it.recipientType == "PARTNER" && it.status == "success" }
            .sumOf { it.amountNaira }
            .takeIf { it > 0.0 }
            ?: combinedEntries
                .filter { it.cashlessState == CashlessEscrowState.RELEASED || it.status == EscrowStatus.RELEASED }
                .sumOf { it.vendorPayoutAmount }
        val adminEarned = escrowPayouts
            .filter { it.recipientType == "ADMIN" && it.status == "success" }
            .sumOf { it.amountNaira }
            .takeIf { it > 0.0 }
            ?: combinedEntries
                .filter { it.cashlessState != CashlessEscrowState.REFUNDED && it.status != EscrowStatus.REFUNDED }
                .sumOf { it.platformFeeAmount }

        AdminRealTimeEscrowMetrics(
            lockedInEscrowNaira = lockedNaira,
            lockedCount = lockedList.size,
            oneHourInspectionNaira = inspList.sumOf { it.grossAmount },
            inspectionCount = inspList.size,
            autoReleasedTodayNaira = releasedTodayList.sumOf { it.grossAmount },
            releasedCount = releasedEntries.size,
            adminNetSplitEarnedNaira = adminEarned,
            partnerSplitsDisbursedNaira = partnerDisbursed,
            activeDisputesNaira = disputeNaira,
            disputesCount = disputeList.size,
            balanceLeftInEscrowNaira = lockedNaira + disputeNaira,
            totalReleasedAllTimeNaira = releasedEntries.sumOf { it.grossAmount }
        )
    }

    val filteredEntries = remember(combinedEntries, selectedFilter, searchQuery, ordersById) {
        val q = searchQuery.trim()
        combinedEntries.filter { entry ->
            val matchesFilter = when (selectedFilter) {
                AdminEscrowFilter.ALL -> true
                AdminEscrowFilter.CUSTOMER_FLOW -> false
                AdminEscrowFilter.PARTNER_LEDGERS -> false
                AdminEscrowFilter.AWAITING_OTP -> entry.cashlessState == CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY
                AdminEscrowFilter.INSPECTION_1HR -> entry.cashlessState == CashlessEscrowState.IN_ESCROW_1HR_INSPECTION
                AdminEscrowFilter.RELEASED -> entry.cashlessState == CashlessEscrowState.RELEASED || entry.status == EscrowStatus.RELEASED
                AdminEscrowFilter.DISPUTED -> entry.cashlessState == CashlessEscrowState.DISPUTED_HOLD || entry.disputeFlag
                AdminEscrowFilter.REFUNDED -> entry.cashlessState == CashlessEscrowState.REFUNDED || entry.status == EscrowStatus.REFUNDED
                AdminEscrowFilter.PAYOUTS_LOGS -> false
            }
            val ord = ordersById[entry.orderId]
            val matchesSearch = q.isBlank() ||
                entry.orderId.contains(q, ignoreCase = true) ||
                entry.paymentReference.contains(q, ignoreCase = true) ||
                entry.customerPhone.contains(q, ignoreCase = true) ||
                entry.customerId.contains(q, ignoreCase = true) ||
                entry.partnerName.contains(q, ignoreCase = true) ||
                (ord?.customerName?.contains(q, ignoreCase = true) == true)
            matchesFilter && matchesSearch
        }
    }

    val filteredCustomers = remember(customerSummaries, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) customerSummaries
        else customerSummaries.filter { cs ->
            cs.customerName.contains(q, ignoreCase = true) ||
                cs.customerPhone.contains(q, ignoreCase = true) ||
                cs.customerId.contains(q, ignoreCase = true) ||
                cs.transactions.any { it.orderId.contains(q, ignoreCase = true) || it.paymentReference.contains(q, ignoreCase = true) }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("admin_escrow_ledger_section"),
        contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "escrow_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Cashless Escrow & Split Dashboard",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "100% Paystack Webhook verified. 4-digit OTP starts 1-Hour Product Inspection Escrow before auto-splitting to Admin & Partners.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    enabled = !isSyncing,
                    onClick = {
                        isSyncing = true
                        viewModel.syncCashlessEscrowDashboardFromCloud { _, msg ->
                            isSyncing = false
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.2.dp, CyberCyan.copy(alpha = 0.7f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("admin_sync_escrow_ledger_button")
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = CyberCyan)
                    } else {
                        Icon(Icons.Default.CloudSync, contentDescription = "Sync Escrow Ledger", tint = CyberCyan, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sync Live", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = CyberCyan)
                }
            }
        }

        item(key = "escrow_metrics_grid") {
            AdminEscrowMetricsGrid(
                metrics = metrics,
                totalRecords = combinedEntries.size,
                nairaFormat = nairaFormat
            )
        }

        item(key = "admin_master_timeframe_panel") {
            AdminGlobalTimeframeAndSplitPanel(
                selectedPeriod = selectedPeriod,
                selectedDrilldownPartnerId = drilldownPartnerId,
                partners = partnerOrganizations,
                masterMetrics = masterMetrics,
                nairaFormat = nairaFormat,
                onSelectPeriod = { selectedPeriod = it },
                onSelectPartnerDrilldown = { drilldownPartnerId = it },
                onExportCsv = {
                    val csv = viewModel.buildEscrowCsvReport("ADMIN", drilldownPartnerId, selectedPeriod)
                    PartnerDocumentExporter.shareCsvReport(
                        context = context,
                        fileName = "Admin_Escrow_${drilldownPartnerId ?: "Master"}_${selectedPeriod.shortLabel}",
                        subject = "Admin Master Escrow CSV (${selectedPeriod.shortLabel})",
                        csvContent = csv
                    )
                }
            )
        }

        item(key = "escrow_search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search Order ID, Customer, Phone, Ref or Partner") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear Search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_escrow_search_input")
            )
        }

        item(key = "escrow_filters") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminEscrowFilter.entries.forEach { filter ->
                    val count = when (filter) {
                        AdminEscrowFilter.ALL -> combinedEntries.size
                        AdminEscrowFilter.CUSTOMER_FLOW -> customerSummaries.size
                        AdminEscrowFilter.PARTNER_LEDGERS -> partnerSummaries.size
                        AdminEscrowFilter.AWAITING_OTP -> awaitingOtpEntries.size
                        AdminEscrowFilter.INSPECTION_1HR -> inspectionEntries.size
                        AdminEscrowFilter.RELEASED -> releasedEntries.size
                        AdminEscrowFilter.DISPUTED -> disputedEntries.size
                        AdminEscrowFilter.REFUNDED -> refundedEntries.size
                        AdminEscrowFilter.PAYOUTS_LOGS -> escrowPayouts.size
                    }
                    val isSelected = selectedFilter == filter
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedFilter = filter
                            onRequestFullScreen()
                        },
                        label = {
                            Text(
                                text = "${filter.label} ($count)",
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Black else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentGold.copy(alpha = 0.22f),
                            selectedLabelColor = AccentGold
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("admin_escrow_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        if (selectedFilter == AdminEscrowFilter.CUSTOMER_FLOW) {
            item(key = "customer_flow_aggregate_card") {
                val totalOngoing = customerSummaries.sumOf { it.ongoingEscrowNaira }
                val totalReleased = customerSummaries.sumOf { it.releasedEscrowNaira }
                val totalRefunded = customerSummaries.sumOf { it.refundedEscrowNaira }
                val totalRemaining = customerSummaries.sumOf { it.remainingEscrowBalanceNaira }
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.2.dp, PaystackTeal.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_customer_escrow_aggregate_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Customer Escrow Flow Aggregate (${customerSummaries.size} Customers)",
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp,
                            color = PaystackTeal
                        )
                        Text(
                            text = "Granular customer-level tracking across Ongoing Escrow Lock, Released, Refunded & Remaining Escrow Balance (YYYY-MM-DD HH:MM).",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Aggregate Ongoing Escrow Lock", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(nairaFormat.format(totalOngoing), fontSize = 12.sp, fontWeight = FontWeight.Black, color = AccentGold)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Aggregate Released to Splits", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(nairaFormat.format(totalReleased), fontSize = 12.sp, fontWeight = FontWeight.Black, color = SuccessGreen)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Aggregate Refunded", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(nairaFormat.format(totalRefunded), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CyberCyan)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Aggregate Remaining Escrow Balance", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    Text(nairaFormat.format(totalRemaining), fontSize = 13.sp, fontWeight = FontWeight.Black, color = PaystackTeal)
                                }
                            }
                        }
                    }
                }
            }
            if (filteredCustomers.isEmpty()) {
                item(key = "customer_flow_empty") {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No customer escrow transactions match the current search.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                val streamedCustomers = filteredCustomers.take(visibleCustomerLimit)
                items(streamedCustomers, key = { "cust_flow_${it.customerId}" }) { cs ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_customer_flow_card_${cs.customerId}")
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cs.customerName, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                    Text(
                                        text = listOfNotNull(
                                            cs.customerPhone.takeIf { it.isNotBlank() },
                                            "ID: ${cs.customerId}"
                                        ).joinToString(" • "),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(shape = RoundedCornerShape(8.dp), color = PaystackTeal.copy(alpha = 0.14f)) {
                                    Text(
                                        text = "Remaining: ${nairaFormat.format(cs.remainingEscrowBalanceNaira)}",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = PaystackTeal,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Ongoing: ${nairaFormat.format(cs.ongoingEscrowNaira)}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AccentGold)
                                Text("• Released: ${nairaFormat.format(cs.releasedEscrowNaira)}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SuccessGreen)
                                Text("• Refunded: ${nairaFormat.format(cs.refundedEscrowNaira)}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CyberCyan)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                            cs.transactions.forEach { tx ->
                                val txColor = when (tx.stageLabel) {
                                    "Released" -> SuccessGreen
                                    "Refunded" -> CyberCyan
                                    else -> AccentGold
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${tx.orderId} • ${tx.stageLabel}",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = txColor
                                        )
                                        Text(
                                            text = "Tx: ${tx.timestampFormatted} (${tx.paymentChannel})",
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (tx.releasedAtFormatted.isNotBlank()) {
                                            Text(
                                                text = "Released: ${tx.releasedAtFormatted}",
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = SuccessGreen
                                            )
                                        }
                                    }
                                    Text(
                                        text = nairaFormat.format(tx.grossAmountNaira),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Black,
                                        color = txColor
                                    )
                                }
                            }
                        }
                    }
                }
                if (filteredCustomers.size > visibleCustomerLimit) {
                    item(key = "customer_flow_load_more") {
                        OutlinedButton(
                            onClick = { visibleCustomerLimit += 20 },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("admin_customer_flow_load_more_button")
                        ) {
                            Text(
                                "Load More Customers (${filteredCustomers.size - visibleCustomerLimit} remaining)",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        } else if (selectedFilter == AdminEscrowFilter.PARTNER_LEDGERS) {
            item(key = "admin_shoppapp_direct_ledger_card") {
                AdminPartnerSettlementLedgerCard(
                    title = shoppappDirectSummary.partnerName,
                    subtitle = "Shoppapp Direct Sales, Delivery & Partner Commissions",
                    summary = shoppappDirectSummary,
                    nairaFormat = nairaFormat,
                    dateFormat = dateFormat,
                    accentColor = AccentGold,
                    modifier = Modifier.testTag("admin_partner_ledger_card_shoppapp_direct")
                )
            }
            item(key = "admin_partner_compliance_table") {
                AdminPartnerDirectoryComplianceCard(
                    complianceRows = partnerComplianceRows,
                    nairaFormat = nairaFormat,
                    onDrillDownPartner = { pid ->
                        drilldownPartnerId = pid
                        Toast.makeText(context, "Drilled into isolated view for $pid", Toast.LENGTH_SHORT).show()
                    },
                    onRunHostingSweep = {
                        viewModel.runFirstOfMonthHostingFeeAutoDebitJob { _, _, msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    },
                    onFlagUnremovedOfflineSale = { row ->
                        flagTargetPartner = row
                    },
                    onToggleCatalogLock = { row ->
                        viewModel.togglePartnerCatalogLock(
                            partnerId = row.partnerId,
                            lock = !row.isCatalogLocked,
                            reason = if (!row.isCatalogLocked) "CATALOG LOCKED — HOSTING FEE UNPAID" else "Catalog unlocked by Admin"
                        ) { _, msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    }
                )
            }
            if (partnerSummaries.isEmpty()) {
                item(key = "admin_partner_ledgers_empty") {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No partner sub-ledgers recorded yet. Partner split settlements appear here automatically once partner orders are placed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(partnerSummaries, key = { "partner_ledger_${it.partnerId}" }) { pSummary ->
                    AdminPartnerSettlementLedgerCard(
                        title = pSummary.partnerName,
                        subtitle = listOfNotNull(
                            "ID: ${pSummary.partnerId}",
                            pSummary.subaccountCode.takeIf { it.isNotBlank() }?.let { "Subaccount: $it" }
                        ).joinToString(" • "),
                        summary = pSummary,
                        nairaFormat = nairaFormat,
                        dateFormat = dateFormat,
                        accentColor = CyberCyan,
                        modifier = Modifier.testTag("admin_partner_ledger_card_${pSummary.partnerId}")
                    )
                }
            }
        } else if (selectedFilter == AdminEscrowFilter.DISPUTED) {
            item(key = "admin_synchronized_disputes_panel") {
                SynchronizedDisputeResolutionPanel(
                    role = "ADMIN",
                    partnerFilterId = drilldownPartnerId,
                    requests = returnRequests,
                    ordersById = ordersById,
                    onApproveReturn = { reqId, note ->
                        viewModel.updateReturnRefundStatus(reqId, com.example.data.model.ReturnRefundStatus.APPROVED_RETURN, note)
                        Toast.makeText(context, "Approved return $reqId", Toast.LENGTH_SHORT).show()
                    },
                    onExecuteCustomerFirstRefund = { reqId, note ->
                        viewModel.resolveDisputeCustomerFirstRefund(reqId, note) { _, msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    },
                    onDecline = { reqId, note ->
                        viewModel.updateReturnRefundStatus(reqId, com.example.data.model.ReturnRefundStatus.DECLINED, note)
                        Toast.makeText(context, "Declined dispute $reqId", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        } else if (selectedFilter == AdminEscrowFilter.PAYOUTS_LOGS) {
            item(key = "poa_eligibility_editor") {
                PayOnArrivalEligibilitySettingsCard(storeProfile = storeProfile, viewModel = viewModel)
            }
            item(key = "admin_pin_updater") {
                AdminActionPinSecurityCard(viewModel = viewModel)
            }
            item(key = "payouts_ledger_card") {
                AdminSplitPayoutsLedgerCard(
                    payouts = escrowPayouts,
                    nairaFormat = nairaFormat,
                    dateFormat = dateFormat
                )
            }
            item(key = "audit_logs_card") {
                AdminEscrowAuditLogsCard(auditLogs = escrowAuditLogs, dateFormat = dateFormat)
            }
        } else if (filteredEntries.isEmpty()) {
            item(key = "escrow_empty") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_escrow_empty_state")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp, horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalanceWallet,
                            contentDescription = null,
                            tint = CyberCyan,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = if (combinedEntries.isEmpty()) "No Cashless Escrow Records Yet" else "No Matching Escrow Records",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = if (combinedEntries.isEmpty()) {
                                "Webhook-verified Paystack Virtual Account, Card/USSD & Doorstep transactions appear here automatically."
                            } else {
                                "Try clearing your search filter or switching status chips."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            val streamedEntries = filteredEntries.take(visibleEntryLimit)
            items(streamedEntries, key = { it.orderId }) { entry ->
                val matchingOrder = ordersById[entry.orderId]
                val statusColor = when (entry.cashlessState) {
                    CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY -> AccentGold
                    CashlessEscrowState.IN_ESCROW_1HR_INSPECTION -> PaystackTeal
                    CashlessEscrowState.RELEASED -> SuccessGreen
                    CashlessEscrowState.REFUNDED -> CyberCyan
                    CashlessEscrowState.DISPUTED_HOLD -> Color(0xFFEF4444)
                    CashlessEscrowState.UNPAID -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                val remMs = matchingOrder?.let { MainViewModel.remainingOneHourInspectionMs(it, liveNowMs) }
                    ?: if (entry.releaseAfterAt > liveNowMs) entry.releaseAfterAt - liveNowMs else 0L
                val remMin = (remMs / 1000L) / 60L
                val remSec = (remMs / 1000L) % 60L

                val canForceRelease = !entry.disputeFlag &&
                    entry.cashlessState != CashlessEscrowState.RELEASED &&
                    entry.cashlessState != CashlessEscrowState.REFUNDED &&
                    entry.cashlessState != CashlessEscrowState.DISPUTED_HOLD &&
                    entry.cashlessState != CashlessEscrowState.UNPAID

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.2.dp, statusColor.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_escrow_entry_card_${entry.orderId}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.orderId,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                val custLabel = listOfNotNull(
                                    matchingOrder?.customerName?.takeIf { it.isNotBlank() },
                                    entry.customerPhone.ifBlank { matchingOrder?.customerPhone.orEmpty() }.takeIf { it.isNotBlank() }
                                ).joinToString(" • ").ifBlank { "Customer" }
                                Text(
                                    text = custLabel,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(shape = RoundedCornerShape(8.dp), color = statusColor.copy(alpha = 0.16f)) {
                                Text(
                                    text = entry.cashlessState.dbValue.uppercase(),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = statusColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = PaystackTeal.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = entry.paymentMode.ifBlank { matchingOrder?.cashlessPaymentMode?.title ?: "Paystack" },
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PaystackTeal,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (entry.otpVerifiedAt > 0L) SuccessGreen.copy(alpha = 0.16f) else AccentGold.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = if (entry.otpVerifiedAt > 0L) "OTP VERIFIED ✓" else "OTP PENDING",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (entry.otpVerifiedAt > 0L) SuccessGreen else AccentGold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                            if (entry.cashlessState == CashlessEscrowState.IN_ESCROW_1HR_INSPECTION) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = CyberCyan.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "1-HR: %02d:%02d", remMin, remSec),
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                        color = CyberCyan,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val isReleased = entry.cashlessState == CashlessEscrowState.RELEASED || entry.status == EscrowStatus.RELEASED
                            val isRefunded = entry.cashlessState == CashlessEscrowState.REFUNDED || entry.status == EscrowStatus.REFUNDED
                            val isLocked = !isReleased && !isRefunded && entry.cashlessState != CashlessEscrowState.UNPAID
                            val balanceLeftOnOrder = if (isLocked) entry.grossAmount else 0.0

                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Total Order Amount", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(nairaFormat.format(entry.grossAmount), fontSize = 13.sp, fontWeight = FontWeight.Black)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Admin Split Share", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(nairaFormat.format(entry.platformFeeAmount), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = SuccessGreen)
                                }
                                if (entry.partnerSplits.isNotEmpty()) {
                                    entry.partnerSplits.forEach { sp ->
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(
                                                "Partner (${sp.partnerName} • Fee ${sp.commissionPercent.toInt()}%)",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                "${nairaFormat.format(sp.partnerNetAmount)} (${if (isReleased) "Released" else if (isLocked) "Locked" else "Pending"})",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = CyberCyan
                                            )
                                        }
                                    }
                                } else if (entry.partnerId.isNotBlank() || entry.vendorPayoutAmount > 0.0) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(
                                            "Partner Split (${entry.partnerName.ifBlank { entry.partnerId }})",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(nairaFormat.format(entry.vendorPayoutAmount), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = CyberCyan)
                                    }
                                } else {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Settlement Channel", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("Shoppapp Direct (100%)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = SuccessGreen)
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                                if (entry.heldAt > 0L && entry.cashlessState != CashlessEscrowState.UNPAID) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Locked Date & Time", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            dateFormat.format(Date(entry.heldAt)),
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Released Date & Time", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = if (isReleased && entry.releasedAt > 0L) {
                                            dateFormat.format(Date(entry.releasedAt))
                                        } else if (isReleased) {
                                            "Released (Timestamp Pending Sync)"
                                        } else if (isRefunded) {
                                            "Refunded to Customer Wallet"
                                        } else {
                                            "In Escrow — Pending Release"
                                        },
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isReleased) SuccessGreen else AccentGold
                                    )
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Balance Left in Escrow", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = if (isLocked) nairaFormat.format(balanceLeftOnOrder) else "₦0 (${entry.cashlessState.label})",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (isLocked) AccentGold else SuccessGreen
                                    )
                                }
                                if (entry.paymentReference.isNotBlank()) {
                                    Text(
                                        text = "Paystack Ref: ${entry.paymentReference}",
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (entry.otpGpsCoords.isNotBlank()) {
                                    Text(
                                        text = "Handover GPS: ${entry.otpGpsCoords}",
                                        fontSize = 10.sp,
                                        color = SuccessGreen
                                    )
                                }
                            }
                        }

                        if (matchingOrder != null) {
                            var showFullPackagingInEscrow by remember(entry.orderId) { mutableStateOf(false) }
                            OrderPackagingThumbnailStrip(
                                order = matchingOrder,
                                products = allProducts
                            )
                            TextButton(
                                onClick = { showFullPackagingInEscrow = !showFullPackagingInEscrow },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_escrow_packaging_toggle_${entry.orderId}")
                            ) {
                                Text(
                                    text = if (showFullPackagingInEscrow) "Hide Full Packaging Details" else "View Full Product Images & Packaging Info",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CyberCyan
                                )
                            }
                            if (showFullPackagingInEscrow) {
                                OrderPackagingItemsPanel(
                                    order = matchingOrder,
                                    products = allProducts,
                                    headerTitle = "ORDER PACKAGING MANIFEST",
                                    showPackingChecklist = true
                                )
                            }
                        }

                        if (entry.note.isNotBlank()) {
                            Text(entry.note, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                        }

                        if (entry.cashlessState == CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY || canForceRelease || entry.cashlessState == CashlessEscrowState.DISPUTED_HOLD) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (entry.cashlessState == CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY) {
                                    OutlinedButton(
                                        onClick = { otpTargetOrderId = entry.orderId },
                                        border = BorderStroke(1.2.dp, CyberCyan),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("admin_escrow_verify_otp_${entry.orderId}")
                                    ) {
                                        Icon(Icons.Default.Pin, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Rider OTP", fontSize = 11.sp, fontWeight = FontWeight.Black, color = CyberCyan)
                                    }
                                }
                                if (canForceRelease) {
                                    Button(
                                        onClick = { releaseTarget = entry },
                                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = PaystackNavy),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .heightIn(min = 48.dp)
                                            .testTag("admin_release_escrow_button_${entry.orderId}")
                                    ) {
                                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Release Escrow Now", fontSize = 11.sp, fontWeight = FontWeight.Black)
                                    }
                                }
                                if (entry.cashlessState == CashlessEscrowState.DISPUTED_HOLD || entry.status == EscrowStatus.DISPUTED) {
                                    OutlinedButton(
                                        onClick = { refundTarget = entry },
                                        border = BorderStroke(1.2.dp, Color(0xFFEF4444).copy(alpha = 0.7f)),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("admin_refund_escrow_button_${entry.orderId}")
                                    ) {
                                        Icon(Icons.Default.Replay, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Paystack Refund", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFEF4444))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (filteredEntries.size > visibleEntryLimit) {
                item(key = "admin_escrow_load_more") {
                    OutlinedButton(
                        onClick = { visibleEntryLimit += 20 },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("admin_escrow_load_more_button")
                    ) {
                        Text(
                            text = "Load More Escrow Transactions (${filteredEntries.size - visibleEntryLimit} remaining)",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    otpTargetOrderId?.let { oid ->
        var otpErrorMsg by remember(oid) { mutableStateOf("") }
        RiderOtpHandoverModal(
            orderId = oid,
            errorMessage = otpErrorMsg,
            onInputChanged = { if (otpErrorMsg.isNotBlank()) otpErrorMsg = "" },
            onDismiss = {
                otpErrorMsg = ""
                otpTargetOrderId = null
            },
            onVerifyOtp = { otp, gps ->
                otpErrorMsg = ""
                viewModel.submitRiderDeliveryOtp(oid, otp, gps, riderId = "admin_rider_portal") { ok, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    if (ok) {
                        otpErrorMsg = ""
                        otpTargetOrderId = null
                    } else {
                        otpErrorMsg = if (msg.contains("WRONG NUMBER", ignoreCase = true)) {
                            msg
                        } else {
                            "WRONG NUMBER — enter the verified number."
                        }
                    }
                }
            }
        )
    }

    flagTargetPartner?.let { row ->
        val pProds = remember(allProducts, row.partnerId) { allProducts.filter { it.partnerId == row.partnerId } }
        var selectedProdId by remember(row.partnerId) { mutableStateOf(pProds.firstOrNull()?.id.orEmpty()) }
        var qtyInput by remember(row.partnerId) { mutableStateOf("1") }
        var reasonInput by remember(row.partnerId) { mutableStateOf("Sold offline but Not Removed from Catalog") }
        BackHandler { flagTargetPartner = null }
        AlertDialog(
            onDismissRequest = { flagTargetPartner = null },
            title = { Text("Flag 'Not Removed from Catalog' (${row.partnerName})", fontWeight = FontWeight.Black) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Record unremoved offline sales and deduct catalog stock for MOU compliance tracking.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (pProds.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            pProds.take(8).forEach { prod ->
                                FilterChip(
                                    selected = selectedProdId == prod.id,
                                    onClick = { selectedProdId = prod.id },
                                    label = { Text("${prod.title.take(18)} (${prod.stockQuantity})", fontSize = 10.5.sp) }
                                )
                            }
                        }
                    } else {
                        Text("Partner has no catalog SKUs to flag.", fontSize = 11.sp, color = Color(0xFFEF4444))
                    }
                    OutlinedTextField(
                        value = qtyInput,
                        onValueChange = { qtyInput = it.filter { c -> c.isDigit() } },
                        label = { Text("Unremoved Offline Units *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reasonInput,
                        onValueChange = { reasonInput = it },
                        label = { Text("MOU Audit Reason") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = selectedProdId.isNotBlank() && (qtyInput.toIntOrNull() ?: 0) >= 1,
                    onClick = {
                        val qty = qtyInput.toIntOrNull() ?: 1
                        viewModel.flagUnremovedOfflineSale(
                            partnerId = row.partnerId,
                            productId = selectedProdId,
                            unreportedQty = qty,
                            reason = reasonInput
                        ) { ok, msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            if (ok) flagTargetPartner = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = PaystackNavy),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Flag Violation", fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { flagTargetPartner = null }) { Text("Cancel") }
            }
        )
    }

    releaseTarget?.let { target ->
        var pinInput by remember(target.orderId) { mutableStateOf("") }
        var noteInput by remember(target.orderId) {
            mutableStateOf("Admin verified delivery — PIN Force Release Escrow")
        }
        BackHandler { releaseTarget = null }
        AlertDialog(
            onDismissRequest = { releaseTarget = null },
            title = { Text("PIN-Protected Force Release (${target.orderId})", fontWeight = FontWeight.Black) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter your Admin Confirmation PIN to manually release ${nairaFormat.format(target.grossAmount)} (Admin ${nairaFormat.format(target.platformFeeAmount)} + Partner ${nairaFormat.format(target.vendorPayoutAmount)}).",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it.filter { c -> c.isDigit() }.take(8) },
                        label = { Text("Admin Confirmation PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_force_release_pin_input")
                    )
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        label = { Text("Audit Reason") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = pinInput.length >= 4,
                    onClick = {
                        val oid = target.orderId
                        val pin = pinInput
                        val reason = noteInput
                        viewModel.adminForceReleaseEscrowWithPin(oid, pin, reason) { ok, msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            if (ok) releaseTarget = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = PaystackNavy),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_force_release_pin_button")
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Verify PIN & Release", fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { releaseTarget = null }) { Text("Cancel") }
            }
        )
    }

    refundTarget?.let { target ->
        var refundReasonInput by remember(target.orderId) {
            mutableStateOf("Return pickup verified within 1-hr inspection — Paystack Refund")
        }
        BackHandler { refundTarget = null }
        AlertDialog(
            onDismissRequest = { refundTarget = null },
            title = { Text("Execute Paystack Escrow Refund (${target.orderId})", fontWeight = FontWeight.Black) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Refund ${nairaFormat.format(target.grossAmount)} to the customer via Paystack / Wallet and mark ${target.orderId} REFUNDED?",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = refundReasonInput,
                        onValueChange = { refundReasonInput = it },
                        label = { Text("Verified Return Note") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val oid = target.orderId
                        val reason = refundReasonInput
                        refundTarget = null
                        viewModel.executeVerifiedReturnPaystackRefund(oid, reason) { _, msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_execute_refund_button")
                ) {
                    Text("Execute Refund", fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { refundTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminPartnerSettlementLedgerCard(
    title: String,
    subtitle: String,
    summary: com.example.data.model.PartnerEscrowDashboardSummary,
    nairaFormat: NumberFormat,
    dateFormat: SimpleDateFormat,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.55f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        color = accentColor
                    )
                    Text(
                        text = subtitle,
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(shape = RoundedCornerShape(8.dp), color = accentColor.copy(alpha = 0.14f)) {
                    Text(
                        text = "${summary.totalOrdersCount} Orders • ${summary.totalUnitsSold} Units",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Products Sold (Gross)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(nairaFormat.format(summary.grossSalesNaira), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Shoppapp Commission", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(nairaFormat.format(summary.adminCommissionNaira), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = AccentGold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Locked / Balance Left in Escrow", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            nairaFormat.format(summary.lockedInEscrowNaira + summary.disputedHoldNaira),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = AccentGold
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Released to Settlement Account", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            nairaFormat.format(summary.releasedToPartnerNaira),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = SuccessGreen
                        )
                    }
                    if (summary.lastReleasedAt > 0L) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Last Release Date & Time", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(dateFormat.format(Date(summary.lastReleasedAt)), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            if (summary.transactions.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                summary.transactions.take(5).forEach { row ->
                    val isRel = row.escrowStatus == EscrowStatus.RELEASED || row.cashlessState == CashlessEscrowState.RELEASED
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${row.orderId} • ${row.customerName.ifBlank { "Customer" }}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isRel && row.releasedAt > 0L) {
                                    "Released ${dateFormat.format(Date(row.releasedAt))}"
                                } else {
                                    "Locked ${dateFormat.format(Date(row.heldAt))}"
                                },
                                fontSize = 9.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = nairaFormat.format(row.partnerNetAmount),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = if (isRel) SuccessGreen else AccentGold
                        )
                    }
                }
            }
        }
    }
}
