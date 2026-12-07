package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.MainViewModel
import com.example.data.model.EscrowLedgerEntry
import com.example.data.model.EscrowStatus
import com.example.data.model.Order
import com.example.ui.theme.AccentGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.PaystackTeal
import com.example.ui.theme.SuccessGreen
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class AdminEscrowFilter(val label: String) {
    ALL("All"),
    HELD("Held"),
    RELEASED("Released"),
    REFUNDED("Refunded"),
    DISPUTED("Disputed")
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
    var isSyncing by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(AdminEscrowFilter.ALL) }
    var releaseTarget by remember { mutableStateOf<EscrowLedgerEntry?>(null) }
    var refundTarget by remember { mutableStateOf<EscrowLedgerEntry?>(null) }

    LaunchedEffect(Unit) {
        isSyncing = true
        viewModel.refreshEscrowLedgerFromCloud { _, _ ->
            isSyncing = false
        }
    }

    val nairaFormat = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply {
            maximumFractionDigits = 0
        }
    }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

    val combinedEntries = remember(ledgerEntries, orders) {
        val byOrderId = ledgerEntries.associateBy { it.orderId }.toMutableMap()
        orders.filter { it.escrowStatus != EscrowStatus.NONE && it.orderId !in byOrderId }.forEach { ord ->
            val amt = ord.escrowAmount.takeIf { it > 0.0 } ?: ord.totalAmount
            byOrderId[ord.orderId] = EscrowLedgerEntry(
                id = "ESC-${ord.orderId}",
                orderId = ord.orderId,
                customerId = ord.customerId.ifBlank { "guest" },
                customerPhone = ord.customerPhone,
                grossAmount = amt,
                platformFeeAmount = amt,
                vendorPayoutAmount = amt,
                paymentReference = ord.paymentReference,
                status = ord.escrowStatus,
                heldAt = ord.createdAt,
                releaseAfterAt = ord.escrowReleaseAt,
                note = ord.verificationNote.ifBlank { "Tracked via order escrow status" }
            )
        }
        byOrderId.values.sortedByDescending { it.heldAt }
    }

    val ordersById = remember(orders) { orders.associateBy { it.orderId } }

    val heldEntries = remember(combinedEntries) {
        combinedEntries.filter { it.status == EscrowStatus.HELD || it.status == EscrowStatus.DELIVERY_CONFIRMED }
    }
    val releasedEntries = remember(combinedEntries) {
        combinedEntries.filter { it.status == EscrowStatus.RELEASED }
    }
    val refundedEntries = remember(combinedEntries) {
        combinedEntries.filter { it.status == EscrowStatus.REFUNDED }
    }
    val disputedEntries = remember(combinedEntries) {
        combinedEntries.filter { it.status == EscrowStatus.DISPUTED }
    }

    val heldTotal = remember(heldEntries) { heldEntries.sumOf { it.grossAmount } }
    val releasedTotal = remember(releasedEntries) { releasedEntries.sumOf { it.grossAmount } }
    val refundedTotal = remember(refundedEntries) { refundedEntries.sumOf { it.grossAmount } }
    val platformTotal = remember(combinedEntries) {
        combinedEntries.filter { it.status != EscrowStatus.REFUNDED }.sumOf { it.platformFeeAmount }
    }

    val filteredEntries = remember(combinedEntries, selectedFilter, searchQuery, ordersById) {
        val q = searchQuery.trim()
        combinedEntries.filter { entry ->
            val matchesFilter = when (selectedFilter) {
                AdminEscrowFilter.ALL -> true
                AdminEscrowFilter.HELD -> entry.status == EscrowStatus.HELD || entry.status == EscrowStatus.DELIVERY_CONFIRMED
                AdminEscrowFilter.RELEASED -> entry.status == EscrowStatus.RELEASED
                AdminEscrowFilter.REFUNDED -> entry.status == EscrowStatus.REFUNDED
                AdminEscrowFilter.DISPUTED -> entry.status == EscrowStatus.DISPUTED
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
                    text = "Shoppapp Escrow Ledger",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Monitor all confirmed Paystack & Wallet transactions held in 24-hour Escrow before release to Shoppapp main account (failed/declined orders excluded unless cured within 1 hour)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                enabled = !isSyncing,
                onClick = {
                    isSyncing = true
                    viewModel.refreshEscrowLedgerFromCloud { _, msg ->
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
                Text("Sync Escrow", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = CyberCyan)
            }
            }
        }

        // Hero Financial Summary Card
        item(key = "escrow_summary") {
            Card(
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.2.dp, PaystackTeal.copy(alpha = 0.55f)),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_escrow_summary_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF062E22),
                                Color(0xFF0B3B36),
                                Color(0xFF0E293D)
                            )
                        )
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = AccentGold, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "BUYER-PROTECTION ESCROW OVERVIEW",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = AccentGold
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SuccessGreen.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = "${combinedEntries.size} Record(s)",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = SuccessGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EscrowMetricTile(
                        title = "Held (${heldEntries.size})",
                        amount = nairaFormat.format(heldTotal),
                        accent = AccentGold,
                        modifier = Modifier.weight(1f)
                    )
                    EscrowMetricTile(
                        title = "Released (${releasedEntries.size})",
                        amount = nairaFormat.format(releasedTotal),
                        accent = SuccessGreen,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EscrowMetricTile(
                        title = "Refunded (${refundedEntries.size})",
                        amount = nairaFormat.format(refundedTotal),
                        accent = CyberCyan,
                        modifier = Modifier.weight(1f)
                    )
                    EscrowMetricTile(
                        title = "Shoppapp Share Total",
                        amount = nairaFormat.format(platformTotal),
                        accent = Color(0xFFA7F3D0),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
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
                        AdminEscrowFilter.HELD -> heldEntries.size
                        AdminEscrowFilter.RELEASED -> releasedEntries.size
                        AdminEscrowFilter.REFUNDED -> refundedEntries.size
                        AdminEscrowFilter.DISPUTED -> disputedEntries.size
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

        if (filteredEntries.isEmpty()) {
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
                        .padding(vertical = 36.dp, horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountBalanceWallet,
                        contentDescription = null,
                        tint = CyberCyan,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = if (combinedEntries.isEmpty()) "No Escrow Records Yet" else "No Matching Escrow Records",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = if (combinedEntries.isEmpty()) {
                            "Verified Paystack & Wallet-protected orders appear here automatically. Tap Sync Escrow to pull latest Supabase ledger rows."
                        } else {
                            "Try clearing your search filter or switching status tabs."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            }
        } else {
            items(filteredEntries, key = { it.orderId }) { entry ->
                    val matchingOrder = ordersById[entry.orderId]
                    val statusColor = when (entry.status) {
                        EscrowStatus.HELD, EscrowStatus.DELIVERY_CONFIRMED -> AccentGold
                        EscrowStatus.RELEASED -> SuccessGreen
                        EscrowStatus.REFUNDED -> CyberCyan
                        EscrowStatus.DISPUTED -> Color(0xFFEF4444)
                        EscrowStatus.NONE -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val canTakeAction = entry.status == EscrowStatus.HELD ||
                        entry.status == EscrowStatus.DELIVERY_CONFIRMED ||
                        entry.status == EscrowStatus.DISPUTED

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.2.dp, statusColor.copy(alpha = 0.55f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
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
                                        entry.customerPhone.ifBlank { matchingOrder?.customerPhone.orEmpty() }.takeIf { it.isNotBlank() },
                                        entry.customerId.takeIf { it.isNotBlank() && it != "guest" }
                                    ).joinToString(" • ").ifBlank { "Guest / Unlinked Customer" }
                                    Text(
                                        text = custLabel,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = statusColor.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = entry.status.name,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        color = statusColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Text(
                                text = entry.status.label,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = statusColor
                            )

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Gross Escrow Amount", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(nairaFormat.format(entry.grossAmount), fontSize = 13.sp, fontWeight = FontWeight.Black)
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Shoppapp Platform Share", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(nairaFormat.format(entry.platformFeeAmount), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = SuccessGreen)
                                    }
                                    if (entry.partnerName.isNotBlank() || entry.partnerId.isNotBlank()) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(
                                                "Partner (${entry.partnerName.ifBlank { entry.partnerId }})",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                nairaFormat.format(entry.vendorPayoutAmount),
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = CyberCyan
                                            )
                                        }
                                    }
                                    if (entry.paymentReference.isNotBlank()) {
                                        Text(
                                            text = "Ref: ${entry.paymentReference}",
                                            fontSize = 10.5.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                if (entry.heldAt > 0L) {
                                    Text(
                                        text = "Held Since: ${dateFormat.format(Date(entry.heldAt))}",
                                        fontSize = 10.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (entry.status == EscrowStatus.HELD && entry.releaseAfterAt > 0L) {
                                    val isDue = System.currentTimeMillis() >= entry.releaseAfterAt
                                    Text(
                                        text = if (isDue) {
                                            "Auto-Release Due Since: ${dateFormat.format(Date(entry.releaseAfterAt))}"
                                        } else {
                                            "Auto-Release Window: ${dateFormat.format(Date(entry.releaseAfterAt))}"
                                        },
                                        fontSize = 10.5.sp,
                                        fontWeight = if (isDue) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isDue) AccentGold else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (entry.releasedAt > 0L) {
                                    Text(
                                        text = "Released At: ${dateFormat.format(Date(entry.releasedAt))}",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SuccessGreen
                                    )
                                }
                                if (entry.refundedAt > 0L) {
                                    Text(
                                        text = "Refunded At: ${dateFormat.format(Date(entry.refundedAt))}",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CyberCyan
                                    )
                                }
                                if (entry.note.isNotBlank()) {
                                    Text(
                                        text = entry.note,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            if (canTakeAction) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { releaseTarget = entry },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = SuccessGreen,
                                            contentColor = Color(0xFF052E16)
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("admin_release_escrow_button_${entry.orderId}")
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Release Escrow", fontSize = 11.5.sp, fontWeight = FontWeight.Black)
                                    }
                                    OutlinedButton(
                                        onClick = { refundTarget = entry },
                                        border = BorderStroke(1.2.dp, Color(0xFFEF4444).copy(alpha = 0.7f)),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("admin_refund_escrow_button_${entry.orderId}")
                                    ) {
                                        Icon(Icons.Default.Replay, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Refund Wallet", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFEF4444))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

    releaseTarget?.let { target ->
        var noteInput by remember(target.orderId) {
            mutableStateOf("Admin verified delivery — Escrow released to merchant")
        }
        AlertDialog(
            onDismissRequest = { releaseTarget = null },
            title = { Text("Release Escrow (${target.orderId})", fontWeight = FontWeight.Black) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Release ${nairaFormat.format(target.grossAmount)} from Buyer-Protection Escrow and mark Order ${target.orderId} as Delivered?",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        label = { Text("Release Note") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val oid = target.orderId
                        val reason = noteInput
                        releaseTarget = null
                        viewModel.adminReleaseEscrowForOrder(oid, reason) { _, msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color(0xFF052E16)),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Confirm Release", fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { releaseTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    refundTarget?.let { target ->
        var refundReasonInput by remember(target.orderId) {
            mutableStateOf("Admin approved Escrow refund to customer Shoppapp Wallet")
        }
        AlertDialog(
            onDismissRequest = { refundTarget = null },
            title = { Text("Refund Escrow to Wallet (${target.orderId})", fontWeight = FontWeight.Black) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Credit ${nairaFormat.format(target.grossAmount)} to the customer's Shoppapp Wallet and mark this escrow entry REFUNDED?",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = refundReasonInput,
                        onValueChange = { refundReasonInput = it },
                        label = { Text("Refund Reason") },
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
                        viewModel.adminRefundEscrowToWallet(oid, reason) { _, msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Confirm Refund", fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { refundTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun EscrowMetricTile(
    title: String,
    amount: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = title,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = amount,
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
