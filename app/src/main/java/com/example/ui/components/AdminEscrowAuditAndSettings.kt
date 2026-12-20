package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.MainViewModel
import com.example.data.model.EscrowAuditLogEntry
import com.example.data.model.EscrowPayoutRecord
import com.example.data.model.StoreProfileConfig
import com.example.ui.theme.AccentGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.PaystackNavy
import com.example.ui.theme.PaystackTeal
import com.example.ui.theme.SuccessGreen
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AdminRealTimeEscrowMetrics(
    val lockedInEscrowNaira: Double,
    val lockedCount: Int,
    val oneHourInspectionNaira: Double,
    val inspectionCount: Int,
    val autoReleasedTodayNaira: Double,
    val releasedCount: Int,
    val adminNetSplitEarnedNaira: Double,
    val partnerSplitsDisbursedNaira: Double,
    val activeDisputesNaira: Double,
    val disputesCount: Int,
    val balanceLeftInEscrowNaira: Double = lockedInEscrowNaira + activeDisputesNaira,
    val totalReleasedAllTimeNaira: Double = autoReleasedTodayNaira
)

@Composable
fun AdminEscrowMetricsGrid(
    metrics: AdminRealTimeEscrowMetrics,
    totalRecords: Int,
    nairaFormat: NumberFormat,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.2.dp, PaystackTeal.copy(alpha = 0.55f)),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        modifier = modifier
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
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                        text = "REAL-TIME 1-HOUR ESCROW & SPLIT METRICS",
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
                        text = "$totalRecords Order(s)",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = SuccessGreen,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EscrowDashboardMetricTile(
                    title = "Balance Left in Escrow",
                    amount = nairaFormat.format(metrics.balanceLeftInEscrowNaira),
                    accent = AccentGold,
                    modifier = Modifier.weight(1f).testTag("metric_balance_left_in_escrow")
                )
                EscrowDashboardMetricTile(
                    title = "Total Released (${metrics.releasedCount})",
                    amount = nairaFormat.format(metrics.totalReleasedAllTimeNaira),
                    accent = SuccessGreen,
                    modifier = Modifier.weight(1f).testTag("metric_total_released_all_time")
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EscrowDashboardMetricTile(
                    title = "Locked in Escrow (${metrics.lockedCount})",
                    amount = nairaFormat.format(metrics.lockedInEscrowNaira),
                    accent = AccentGold,
                    modifier = Modifier.weight(1f).testTag("metric_locked_escrow")
                )
                EscrowDashboardMetricTile(
                    title = "In 1-Hr Inspection (${metrics.inspectionCount})",
                    amount = nairaFormat.format(metrics.oneHourInspectionNaira),
                    accent = PaystackTeal,
                    modifier = Modifier.weight(1f).testTag("metric_1hr_inspection")
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EscrowDashboardMetricTile(
                    title = "Released Today (${metrics.releasedCount})",
                    amount = nairaFormat.format(metrics.autoReleasedTodayNaira),
                    accent = SuccessGreen,
                    modifier = Modifier.weight(1f).testTag("metric_released_today")
                )
                EscrowDashboardMetricTile(
                    title = "Admin Net Split Earned",
                    amount = nairaFormat.format(metrics.adminNetSplitEarnedNaira),
                    accent = Color(0xFFA7F3D0),
                    modifier = Modifier.weight(1f).testTag("metric_admin_net_split")
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EscrowDashboardMetricTile(
                    title = "Partner Splits Disbursed",
                    amount = nairaFormat.format(metrics.partnerSplitsDisbursedNaira),
                    accent = CyberCyan,
                    modifier = Modifier.weight(1f).testTag("metric_partner_splits")
                )
                EscrowDashboardMetricTile(
                    title = "Active Disputes (${metrics.disputesCount})",
                    amount = nairaFormat.format(metrics.activeDisputesNaira),
                    accent = Color(0xFFFCA5A5),
                    modifier = Modifier.weight(1f).testTag("metric_active_disputes")
                )
            }
        }
    }
}

@Composable
private fun EscrowDashboardMetricTile(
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
                color = Color.White.copy(alpha = 0.80f),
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

@Composable
private fun PoaBoxLockToggleButton(
    isLocked: Boolean,
    contentDesc: String,
    onToggle: () -> Unit,
    testTag: String
) {
    OutlinedButton(
        onClick = onToggle,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.2.dp, if (isLocked) AccentGold else CyberCyan.copy(alpha = 0.7f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (isLocked) AccentGold.copy(alpha = 0.14f) else Color.Transparent,
            contentColor = if (isLocked) AccentGold else CyberCyan
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
            contentDescription = contentDesc,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = if (isLocked) "Locked" else "Lock",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun PayOnArrivalEligibilitySettingsCard(
    storeProfile: StoreProfileConfig,
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    val isMinLocked by viewModel.isPoaMinAmountLocked.collectAsState()
    val isMaxLocked by viewModel.isPoaMaxAmountLocked.collectAsState()
    val isZonesLocked by viewModel.isPoaCoverageAreaLocked.collectAsState()
    val allLocked = isMinLocked && isMaxLocked && isZonesLocked

    var minNairaInput by remember(storeProfile.payOnArrivalMinNaira) {
        mutableStateOf(storeProfile.payOnArrivalMinNaira.toInt().toString())
    }
    var maxNairaInput by remember(storeProfile.payOnArrivalMaxNaira) {
        mutableStateOf(storeProfile.payOnArrivalMaxNaira.toInt().toString())
    }
    var zonesCsvInput by remember(storeProfile.payOnArrivalEligibleZones) {
        mutableStateOf(storeProfile.payOnArrivalEligibleZones)
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, if (allLocked) AccentGold else SuccessGreen.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_poa_eligibility_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocalShipping, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Minimum Checkout Amount & Pay-on-Arrival Coverage",
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp,
                    color = SuccessGreen
                )
            }
            Text(
                text = "Set minimum/maximum ₦ checkout amount and delivery zone coverage for Mode B (Pay on Delivery via Paystack Virtual Acct / QR). Lock any box to prevent accidental edits.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = minNairaInput,
                    onValueChange = { if (!isMinLocked) minNairaInput = it.filter { c -> c.isDigit() } },
                    readOnly = isMinLocked,
                    label = { Text(if (isMinLocked) "Min Checkout for Pay on Delivery (₦) • Locked" else "Min Checkout for Pay on Delivery (₦)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("admin_poa_min_input")
                )
                PoaBoxLockToggleButton(
                    isLocked = isMinLocked,
                    contentDesc = if (isMinLocked) "Unlock minimum checkout amount" else "Lock minimum checkout amount",
                    onToggle = {
                        val nextLocked = viewModel.togglePoaMinAmountLock()
                        Toast.makeText(
                            context,
                            if (nextLocked) "🔒 Min Checkout for Pay on Delivery Locked" else "🔓 Min Checkout for Pay on Delivery Unlocked",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    testTag = "admin_poa_min_lock_button"
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = maxNairaInput,
                    onValueChange = { if (!isMaxLocked) maxNairaInput = it.filter { c -> c.isDigit() } },
                    readOnly = isMaxLocked,
                    label = { Text(if (isMaxLocked) "Max Order (₦) • Locked" else "Max Order (₦)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("admin_poa_max_input")
                )
                PoaBoxLockToggleButton(
                    isLocked = isMaxLocked,
                    contentDesc = if (isMaxLocked) "Unlock maximum order amount" else "Lock maximum order amount",
                    onToggle = {
                        val nextLocked = viewModel.togglePoaMaxAmountLock()
                        Toast.makeText(
                            context,
                            if (nextLocked) "🔒 Max Order Amount Locked" else "🔓 Max Order Amount Unlocked",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    testTag = "admin_poa_max_lock_button"
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = zonesCsvInput,
                    onValueChange = { if (!isZonesLocked) zonesCsvInput = it },
                    readOnly = isZonesLocked,
                    label = {
                        Text(
                            if (isZonesLocked) "Delivery Zone Pay on Arrival Coverage Area • Locked"
                            else "Delivery Zone Pay on Arrival Coverage Area (Comma-separated)"
                        )
                    },
                    placeholder = { Text("All Nigerian States, Pickup Station, Lagos, Abuja, Port Harcourt, Rivers...") },
                    minLines = 2,
                    modifier = Modifier.weight(1f).testTag("admin_poa_zones_input")
                )
                PoaBoxLockToggleButton(
                    isLocked = isZonesLocked,
                    contentDesc = if (isZonesLocked) "Unlock Pay on Arrival coverage area" else "Lock Pay on Arrival coverage area",
                    onToggle = {
                        val nextLocked = viewModel.togglePoaCoverageAreaLock()
                        Toast.makeText(
                            context,
                            if (nextLocked) "🔒 Pay on Arrival Coverage Area Locked" else "🔓 Pay on Arrival Coverage Area Unlocked",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    testTag = "admin_poa_zones_lock_button"
                )
            }
            if (!isZonesLocked) {
                OutlinedButton(
                    onClick = {
                        zonesCsvInput = com.example.data.model.PayOnArrivalEligibilityConfig.DEFAULT_ELIGIBLE_ZONES_CSV
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("admin_poa_cover_all_nigeria_button")
                ) {
                    Text(
                        text = "Fill All 36 Nigerian States, FCT Abuja, Cities & Pickup Stations",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = SuccessGreen
                    )
                }
            }
            Button(
                enabled = !allLocked,
                onClick = {
                    val minVal = if (isMinLocked) storeProfile.payOnArrivalMinNaira else (minNairaInput.toDoubleOrNull() ?: 2000.0)
                    val maxVal = if (isMaxLocked) storeProfile.payOnArrivalMaxNaira else (maxNairaInput.toDoubleOrNull() ?: 200000.0)
                    val csvVal = if (isZonesLocked) storeProfile.payOnArrivalEligibleZones else zonesCsvInput
                    viewModel.updatePayOnArrivalEligibilitySettings(minVal, maxVal, csvVal) { _, msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = PaystackNavy),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("admin_poa_save_button")
            ) {
                Text(
                    text = if (allLocked) "All Eligibility Boxes Locked" else "Save Pay-on-Delivery Eligibility & Coverage",
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun AdminActionPinSecurityCard(
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    var currentPinInput by remember { mutableStateOf("") }
    var newPinInput by remember { mutableStateOf("") }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, AccentGold.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_override_pin_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = AccentGold, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Escrow Override & Subaccount Confirmation PIN",
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp,
                    color = AccentGold
                )
            }
            Text(
                text = "Required for manual 'Force Release Escrow' and editing Partner Paystack Subaccount / Transfer Recipient splits (SHA-256 protected; initial default PIN: 2468).",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = currentPinInput,
                    onValueChange = { currentPinInput = it.filter { c -> c.isDigit() }.take(8) },
                    label = { Text("Current PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("admin_pin_current_input")
                )
                OutlinedTextField(
                    value = newPinInput,
                    onValueChange = { newPinInput = it.filter { c -> c.isDigit() }.take(8) },
                    label = { Text("New PIN (4-8 digits)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("admin_pin_new_input")
                )
            }
            Button(
                enabled = currentPinInput.length >= 4 && newPinInput.length >= 4,
                onClick = {
                    viewModel.updateAdminActionPin(currentPinInput, newPinInput) { ok, msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        if (ok) {
                            currentPinInput = ""
                            newPinInput = ""
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = PaystackNavy),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("admin_pin_update_button")
            ) {
                Text("Update Escrow Confirmation PIN", fontWeight = FontWeight.Black, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun AdminSplitPayoutsLedgerCard(
    payouts: List<EscrowPayoutRecord>,
    nairaFormat: NumberFormat,
    dateFormat: SimpleDateFormat
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, CyberCyan.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_split_payouts_ledger_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Paystack Automated Split Disbursements (${payouts.size})",
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp,
                    color = CyberCyan
                )
            }
            if (payouts.isEmpty()) {
                Text(
                    text = "No split payouts disbursed yet. Payouts trigger automatically once 1-Hour Inspection expires or buyer verifies satisfaction early.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                payouts.take(25).forEachIndexed { idx, p ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${p.recipientType}: ${p.partnerName.ifBlank { "Shoppapp Admin" }} (${p.orderId})",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Trigger: ${p.triggerSource} • Ref: ${p.paystackTransferRef.ifBlank { p.payoutKey }}",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (p.subaccountCode.isNotBlank() || p.recipientCode.isNotBlank()) {
                                Text(
                                    text = listOfNotNull(
                                        p.subaccountCode.takeIf { it.isNotBlank() },
                                        p.recipientCode.takeIf { it.isNotBlank() }
                                    ).joinToString(" • "),
                                    fontSize = 10.sp,
                                    color = PaystackTeal
                                )
                            }
                            Text(
                                text = dateFormat.format(Date(p.createdAt)),
                                fontSize = 9.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = nairaFormat.format(p.amountNaira),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            color = SuccessGreen
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AdminEscrowAuditLogsCard(
    auditLogs: List<EscrowAuditLogEntry>,
    dateFormat: SimpleDateFormat
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_escrow_audit_logs_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.History, contentDescription = null, tint = AccentGold, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Security & Escrow Audit Trail (${auditLogs.size})",
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp,
                    color = AccentGold
                )
            }
            if (auditLogs.isEmpty()) {
                Text(
                    text = "Audit events for webhooks, OTP checks, disputes, refunds & PIN overrides appear here.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                auditLogs.take(30).forEachIndexed { idx, log ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${log.actorRole} • ${log.action}",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black,
                                color = CyberCyan,
                                modifier = Modifier.weight(1f)
                            )
                            if (log.orderId.isNotBlank()) {
                                Text(
                                    text = log.orderId,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Text(log.summary, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                        if (log.beforeState.isNotBlank() || log.afterState.isNotBlank()) {
                            Text(
                                text = "Transition: ${log.beforeState.ifBlank { "—" }} → ${log.afterState.ifBlank { "—" }}" +
                                    if (log.partnerId.isNotBlank()) " • Partner: ${log.partnerId}" else "",
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = AccentGold
                            )
                        }
                        Text(
                            text = com.example.data.model.formatTimestampSeconds(log.createdAt),
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
