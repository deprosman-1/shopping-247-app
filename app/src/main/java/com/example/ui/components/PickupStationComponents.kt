package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.MainViewModel
import com.example.data.model.Order
import com.example.data.model.OrderPickupBatch
import com.example.data.model.PickupMilestoneStage
import com.example.data.model.PickupStation
import com.example.data.model.PickupStationPolicy
import com.example.ui.theme.AccentGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.PaystackTeal
import com.example.ui.theme.SuccessGreen
import com.example.util.DeliveryZoneHelper
import java.text.NumberFormat
import java.util.Locale

@Composable
fun PickupStationConditionsAndReturnPolicyCard(
    lateFeeNaira: Double,
    modifier: Modifier = Modifier,
    initiallyExpanded: Boolean = false
) {
    var expanded by remember(initiallyExpanded) { mutableStateOf(initiallyExpanded) }
    val nairaFmt = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply { maximumFractionDigits = 0 }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        border = BorderStroke(1.2.dp, AccentGold.copy(alpha = 0.6f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("pickup_station_conditions_policy_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.Policy,
                        contentDescription = "Shoppapp Pickup Station Conditions",
                        tint = AccentGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "SHOPPAPP PICKUP STATION CONDITIONS & RETURN POLICY",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black,
                            color = AccentGold
                        )
                        Text(
                            text = "5 Working Days Hold • +3 Days (${nairaFmt.format(lateFeeNaira)} fee) • Paystack One-Time Acct • 24h Return / 7-Day Refund",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = AccentGold
                )
            }

            // Key highlights always visible even when collapsed
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = CyberCyan.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "• Valid Order Package ID required before payment & collection.",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "• Pay via batch Paystack one-time account FIRST; agent confirms credit before parcel inspection/testing.",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "• POA orders: 5 working days free + extra 3-day holding fee (${nairaFmt.format(lateFeeNaira)}) auto-captured -> auto-cancelled after 8 working days.",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "• Instant Online Payment orders: 5 working days pickup window -> auto-cancelled after 5 working days if uncollected.",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Text(
                        text = "Pickup Station Terms & Payment Flow:",
                        fontWeight = FontWeight.Black,
                        fontSize = 11.5.sp,
                        color = CyberCyan
                    )
                    PickupStationPolicy.CONDITIONS_RULES.forEachIndexed { idx, rule ->
                        Text(
                            text = "${idx + 1}. $rule",
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Text(
                        text = "Shoppapp Product Return Policy (24 Hours Pickup Return • 7-Day Refund):",
                        fontWeight = FontWeight.Black,
                        fontSize = 11.5.sp,
                        color = SuccessGreen
                    )
                    PickupStationPolicy.RETURN_POLICY_RULES.forEachIndexed { idx, rule ->
                        Text(
                            text = "${idx + 1}. $rule",
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PickupStationSelectorSection(
    stations: List<PickupStation>,
    selectedState: String,
    selectedStation: PickupStation,
    onSelectState: (String) -> Unit,
    onSelectStation: (PickupStation) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeStations = remember(stations) { stations.filter { it.isActive } }
    val statesWithStations = remember(activeStations) {
        (activeStations.map { it.state }.distinct() + DeliveryZoneHelper.allNigeriaStates).distinct()
    }
    val stationsInState = remember(activeStations, selectedState) {
        activeStations.filter { it.state.equals(selectedState, ignoreCase = true) }
    }
    var stateDropdownExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SuccessGreen.copy(alpha = 0.08f),
        border = BorderStroke(1.2.dp, SuccessGreen.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("checkout_pickup_station_selector")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Store, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "SELECT SHOPPAPP PICKUP STATION IN YOUR STATE",
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp,
                    color = SuccessGreen
                )
            }

            ExposedDropdownMenuBox(
                expanded = stateDropdownExpanded,
                onExpandedChange = { stateDropdownExpanded = !stateDropdownExpanded }
            ) {
                OutlinedTextField(
                    value = "$selectedState (${DeliveryZoneHelper.regionForState(selectedState)})",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Nigerian State / FCT") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = stateDropdownExpanded) },
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth()
                        .testTag("pickup_state_dropdown")
                )
                ExposedDropdownMenu(
                    expanded = stateDropdownExpanded,
                    onDismissRequest = { stateDropdownExpanded = false }
                ) {
                    statesWithStations.forEach { stateName ->
                        val hasCount = activeStations.count { it.state.equals(stateName, ignoreCase = true) }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (hasCount > 0) "$stateName ($hasCount station${if (hasCount > 1) "s" else ""})" else "$stateName (Hub Dispatch)",
                                    fontWeight = if (stateName.equals(selectedState, ignoreCase = true)) FontWeight.Black else FontWeight.Medium
                                )
                            },
                            onClick = {
                                onSelectState(stateName)
                                stateDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            if (stationsInState.isNotEmpty()) {
                stationsInState.forEach { stn ->
                    val isChosen = selectedStation.id == stn.id
                    Surface(
                        onClick = { onSelectStation(stn) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isChosen) SuccessGreen.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            if (isChosen) 1.5.dp else 1.dp,
                            if (isChosen) SuccessGreen else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pickup_station_option_${stn.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = isChosen, onClick = { onSelectStation(stn) })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stn.stationName, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                Text("${stn.address} (${stn.state})", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (stn.contactPhone.isNotBlank()) {
                                    Text("Station Line: ${stn.contactPhone}", fontSize = 10.sp, color = CyberCyan)
                                }
                            }
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AccentGold.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Orders in $selectedState route through nearest regional station: ${selectedStation.stationName} (${selectedStation.state}). Admin can add a dedicated $selectedState pickup station anytime.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun CustomerActivePickupBatchesSection(
    batches: List<OrderPickupBatch>,
    lateFeeNaira: Double,
    modifier: Modifier = Modifier,
    isPaymentOnArrivalLookup: (String) -> Boolean = { true }
) {
    if (batches.isEmpty()) return
    val context = LocalContext.current
    val nairaFmt = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply { maximumFractionDigits = 0 }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("customer_pickup_batches_section")
    ) {
        Text(
            text = "ACTIVE PICKUP STATION PACKAGES (${batches.size})",
            fontWeight = FontWeight.Black,
            fontSize = 12.sp,
            color = CyberCyan
        )
        batches.forEach { batch ->
            val isPoaOrder = remember(batch.parentOrderId, isPaymentOnArrivalLookup) {
                isPaymentOnArrivalLookup(batch.parentOrderId)
            }
            val deadline = remember(batch, lateFeeNaira, isPoaOrder) {
                PickupStationPolicy.evaluateDeadline(
                    batch = batch,
                    nowMillis = System.currentTimeMillis(),
                    adminLateFeeNaira = lateFeeNaira,
                    isPaymentOnArrival = isPoaOrder
                )
            }
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    1.2.dp,
                    when (batch.milestoneStage) {
                        PickupMilestoneStage.PAID_AND_COLLECTED -> SuccessGreen
                        PickupMilestoneStage.CANCELLED_UNCOLLECTED -> Color(0xFFDC2626)
                        PickupMilestoneStage.READY_FOR_PICKUP -> AccentGold
                        else -> CyberCyan.copy(alpha = 0.6f)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_pickup_batch_card_${batch.batchOrderId}")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Package ID: ${batch.batchOrderId}",
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp,
                                color = AccentGold
                            )
                            Text(
                                text = "${batch.stationName} (${batch.stationState})",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = CyberCyan.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = batch.milestoneStage.label,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = CyberCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = batch.itemSummary,
                        fontSize = 11.sp,
                        maxLines = 2,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = "Countdown / Status: ${deadline.summaryText}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            deadline.shouldAutoCancel -> MaterialTheme.colorScheme.error
                            deadline.inAdditionalGracePeriod -> AccentGold
                            else -> SuccessGreen
                        }
                    )
                    if (batch.holdingFeeCaptured && batch.lateFeeAppliedNaira > 0.0) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = AccentGold.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("customer_pickup_holding_fee_badge_${batch.batchOrderId}")
                        ) {
                            Text(
                                text = "3-Day Holding Fee Auto-Captured (POA): ${nairaFmt.format(batch.lateFeeAppliedNaira)} added after 5 working days.",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black,
                                color = AccentGold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }

                    if (batch.paystackOneTimeAccountNumber.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = PaystackTeal.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, PaystackTeal.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "PAYSTACK ONE-TIME STATION ACCOUNT (${batch.batchOrderId})",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = PaystackTeal
                                    )
                                    Text(
                                        text = "${batch.paystackOneTimeAccountNumber} • ${batch.paystackOneTimeBankName}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Black,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Text(
                                        text = "Pay ${nairaFmt.format(batch.totalDueWithLateFeeNaira)} before inspection",
                                        fontSize = 10.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cb.setPrimaryClip(ClipData.newPlainText("Paystack One-Time Acct", batch.paystackOneTimeAccountNumber))
                                        Toast.makeText(context, "Copied Account ${batch.paystackOneTimeAccountNumber}", Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy Account", modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Copy", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPickupStationsManagementSection(
    viewModel: MainViewModel,
    pickupStations: List<PickupStation>,
    lateFeeNaira: Double
) {
    val context = LocalContext.current
    val isHoldingFeeLocked by viewModel.isPickupHoldingFeeLocked.collectAsState()
    var feeInput by remember(lateFeeNaira) { mutableStateOf(lateFeeNaira.toInt().toString()) }
    var showAddStationForm by remember { mutableStateOf(false) }
    var selectedState by remember { mutableStateOf("Lagos") }
    var stateExpanded by remember { mutableStateOf(false) }
    var selectedTier by remember { mutableStateOf(DeliveryZoneHelper.areaTiers.first()) }
    var tierExpanded by remember { mutableStateOf(false) }
    var stationNameInput by remember { mutableStateOf("") }
    var stationAddressInput by remember { mutableStateOf("") }
    var stationPhoneInput by remember { mutableStateOf("") }
    var stationHoursInput by remember { mutableStateOf("Mon–Sat: 8:00 AM – 6:00 PM") }
    var stationHolidayInput by remember { mutableStateOf("Open 10:00 AM – 3:00 PM on Public Holidays") }
    var inlineEditingStationId by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Admin Editable 3-Day Late Holding Fee WITH LOCKABLE BUTTON
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = AccentGold.copy(alpha = 0.10f)),
            border = BorderStroke(1.2.dp, AccentGold),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SHOPPAPP PICKUP STATION HOLDING FEE (AFTER 5 WORKING DAYS)",
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp,
                        color = AccentGold,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val nextLocked = viewModel.togglePickupHoldingFeeLock()
                            Toast.makeText(
                                context,
                                if (nextLocked) "🔒 Holding Fee Locked" else "🔓 Holding Fee Unlocked",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.2.dp, if (isHoldingFeeLocked) AccentGold else CyberCyan.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isHoldingFeeLocked) AccentGold.copy(alpha = 0.16f) else Color.Transparent,
                            contentColor = if (isHoldingFeeLocked) AccentGold else CyberCyan
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("admin_pickup_late_fee_lock_button")
                    ) {
                        Icon(
                            imageVector = if (isHoldingFeeLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = if (isHoldingFeeLocked) "Unlock holding fee" else "Lock holding fee",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (isHoldingFeeLocked) "Locked" else "Lock", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Text(
                    text = "Auto-captured for Payment-on-Arrival orders entering the extra 3-day grace window after 5 free working days. Instant Online Payment orders auto-cancel after 5 working days.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = feeInput,
                        onValueChange = { if (!isHoldingFeeLocked) feeInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        readOnly = isHoldingFeeLocked,
                        label = { Text(if (isHoldingFeeLocked) "3-Day Extended Fee (₦) • Locked" else "3-Day Extended Fee (₦)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_pickup_late_fee_input")
                    )
                    Button(
                        enabled = !isHoldingFeeLocked,
                        onClick = {
                            val amt = feeInput.toDoubleOrNull() ?: PickupStationPolicy.DEFAULT_LATE_PICKUP_FEE_NAIRA
                            viewModel.updatePickupLateFeeNaira(amt)
                            Toast.makeText(context, "Extended Holding Fee updated to ₦${amt.toInt()}", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .testTag("admin_save_pickup_late_fee_button")
                    ) {
                        Text("Save Fee", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // CONFIGURED NIGERIAN PICKUP STATIONS HEADER + "ADD MORE" BUTTON
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_configured_pickup_stations_header"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "CONFIGURED NIGERIAN PICKUP STATIONS (${pickupStations.size})",
                    fontWeight = FontWeight.Black,
                    fontSize = 12.5.sp,
                    color = SuccessGreen
                )
                Text(
                    text = "Edit any station directly or tap Add More to register new hubs.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = { showAddStationForm = !showAddStationForm },
                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("admin_pickup_stations_add_more_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (showAddStationForm) "Close Form" else "Add More", fontWeight = FontWeight.Black, fontSize = 12.sp)
            }
        }

        // Add Nigerian State Pickup Station Composer (Triggered by "Add More" or visible on expand)
        if (showAddStationForm) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                border = BorderStroke(1.2.dp, CyberCyan.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_add_pickup_station_form_card")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "ADD MORE PICKUP STATION (NIGERIAN STATES)",
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp,
                        color = CyberCyan
                    )
                    ExposedDropdownMenuBox(
                        expanded = stateExpanded,
                        onExpandedChange = { stateExpanded = !stateExpanded }
                    ) {
                        OutlinedTextField(
                            value = "$selectedState (${DeliveryZoneHelper.regionForState(selectedState)})",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Select Nigerian State / Region") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = stateExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                                .fillMaxWidth()
                                .testTag("admin_pickup_state_selector")
                        )
                        ExposedDropdownMenu(
                            expanded = stateExpanded,
                            onDismissRequest = { stateExpanded = false }
                        ) {
                            DeliveryZoneHelper.allNigeriaStates.forEach { st ->
                                DropdownMenuItem(
                                    text = { Text("$st • ${DeliveryZoneHelper.regionForState(st)}") },
                                    onClick = {
                                        selectedState = st
                                        stateExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    ExposedDropdownMenuBox(
                        expanded = tierExpanded,
                        onExpandedChange = { tierExpanded = !tierExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedTier,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Area Zone Tier") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = tierExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = tierExpanded,
                            onDismissRequest = { tierExpanded = false }
                        ) {
                            DeliveryZoneHelper.areaTiers.forEach { tier ->
                                DropdownMenuItem(
                                    text = { Text(tier) },
                                    onClick = {
                                        selectedTier = tier
                                        tierExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = stationNameInput,
                        onValueChange = { stationNameInput = it },
                        label = { Text("Station Name *") },
                        placeholder = { Text("e.g. Shoppapp Festac Express Hub") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_pickup_station_name_input")
                    )
                    OutlinedTextField(
                        value = stationAddressInput,
                        onValueChange = { stationAddressInput = it },
                        label = { Text("Station Street Address *") },
                        placeholder = { Text("e.g. 23 Road, Festac Town, Lagos") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_pickup_station_address_input")
                    )
                    OutlinedTextField(
                        value = stationPhoneInput,
                        onValueChange = { stationPhoneInput = it },
                        label = { Text("Agent Phone Number") },
                        placeholder = { Text("+234...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_pickup_station_phone_input")
                    )
                    OutlinedTextField(
                        value = stationHoursInput,
                        onValueChange = { stationHoursInput = it },
                        label = { Text("Working Days & Hours") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = stationHolidayInput,
                        onValueChange = { stationHolidayInput = it },
                        label = { Text("Public Holiday Status") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (stationNameInput.isBlank() || stationAddressInput.isBlank()) {
                                    Toast.makeText(context, "Enter station name and address", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                viewModel.addOrUpdatePickupStation(
                                    id = null,
                                    state = selectedState,
                                    stationName = stationNameInput,
                                    address = stationAddressInput,
                                    contactPhone = stationPhoneInput,
                                    zoneTier = selectedTier,
                                    workingDaysHours = stationHoursInput,
                                    publicHolidayStatus = stationHolidayInput
                                )
                                Toast.makeText(context, "Pickup station added in $selectedState!", Toast.LENGTH_SHORT).show()
                                stationNameInput = ""
                                stationAddressInput = ""
                                stationPhoneInput = ""
                                showAddStationForm = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("admin_add_pickup_station_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save New Station", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { showAddStationForm = false },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Cancel")
                        }
                    }
                }
            }
        }

        pickupStations.forEach { stn ->
            val isEditingThis = inlineEditingStationId == stn.id
            var editName by remember(stn.id, isEditingThis) { mutableStateOf(stn.stationName) }
            var editState by remember(stn.id, isEditingThis) { mutableStateOf(stn.state) }
            var editStateExpanded by remember(stn.id, isEditingThis) { mutableStateOf(false) }
            var editAddress by remember(stn.id, isEditingThis) { mutableStateOf(stn.address) }
            var editPhone by remember(stn.id, isEditingThis) { mutableStateOf(stn.contactPhone) }
            var editTier by remember(stn.id, isEditingThis) { mutableStateOf(stn.zoneTier) }
            var editTierExpanded by remember(stn.id, isEditingThis) { mutableStateOf(false) }
            var editHours by remember(stn.id, isEditingThis) { mutableStateOf(stn.workingDaysHours) }
            var editHoliday by remember(stn.id, isEditingThis) { mutableStateOf(stn.publicHolidayStatus) }

            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    width = if (isEditingThis) 1.5.dp else 1.dp,
                    color = when {
                        isEditingThis -> CyberCyan
                        stn.isActive -> SuccessGreen.copy(alpha = 0.5f)
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_pickup_station_card_${stn.id}")
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${stn.stationName} (${stn.state})", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            Text("${stn.regionName} • ${stn.zoneTier}", fontSize = 10.5.sp, color = PaystackTeal, fontWeight = FontWeight.SemiBold)
                            Text(stn.address, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (stn.contactPhone.isNotBlank()) {
                                Text("Agent: ${stn.contactPhone} • ${stn.workingDaysHours}", fontSize = 10.sp, color = CyberCyan)
                            }
                        }
                        Switch(
                            checked = stn.isActive,
                            onCheckedChange = { viewModel.togglePickupStationActive(stn.id) },
                            modifier = Modifier.testTag("admin_toggle_pickup_station_${stn.id}")
                        )
                        IconButton(
                            onClick = {
                                inlineEditingStationId = if (isEditingThis) null else stn.id
                            },
                            modifier = Modifier.testTag("admin_edit_pickup_station_${stn.id}")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit station", tint = CyberCyan)
                        }
                        IconButton(
                            onClick = { viewModel.deletePickupStation(stn.id) },
                            modifier = Modifier.testTag("admin_delete_pickup_station_${stn.id}")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete station", tint = Color(0xFFEF4444))
                        }
                    }

                    if (isEditingThis) {
                        HorizontalDivider(color = CyberCyan.copy(alpha = 0.25f))
                        Text(
                            text = "EDIT STATION DETAILS",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = CyberCyan
                        )
                        ExposedDropdownMenuBox(
                            expanded = editStateExpanded,
                            onExpandedChange = { editStateExpanded = !editStateExpanded }
                        ) {
                            OutlinedTextField(
                                value = "$editState (${DeliveryZoneHelper.regionForState(editState)})",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Nigerian State / Region") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = editStateExpanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                                    .fillMaxWidth()
                                    .testTag("admin_edit_station_state_${stn.id}")
                            )
                            ExposedDropdownMenu(
                                expanded = editStateExpanded,
                                onDismissRequest = { editStateExpanded = false }
                            ) {
                                DeliveryZoneHelper.allNigeriaStates.forEach { st ->
                                    DropdownMenuItem(
                                        text = { Text("$st • ${DeliveryZoneHelper.regionForState(st)}") },
                                        onClick = {
                                            editState = st
                                            editStateExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        ExposedDropdownMenuBox(
                            expanded = editTierExpanded,
                            onExpandedChange = { editTierExpanded = !editTierExpanded }
                        ) {
                            OutlinedTextField(
                                value = editTier,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Zone Tier") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = editTierExpanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = editTierExpanded,
                                onDismissRequest = { editTierExpanded = false }
                            ) {
                                DeliveryZoneHelper.areaTiers.forEach { tier ->
                                    DropdownMenuItem(
                                        text = { Text(tier) },
                                        onClick = {
                                            editTier = tier
                                            editTierExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = editName,
                            onValueChange = { editName = it },
                            label = { Text("Station Name *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("admin_edit_station_name_${stn.id}")
                        )
                        OutlinedTextField(
                            value = editAddress,
                            onValueChange = { editAddress = it },
                            label = { Text("Station Street Address *") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth().testTag("admin_edit_station_address_${stn.id}")
                        )
                        OutlinedTextField(
                            value = editPhone,
                            onValueChange = { editPhone = it },
                            label = { Text("Agent Phone Number") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("admin_edit_station_phone_${stn.id}")
                        )
                        OutlinedTextField(
                            value = editHours,
                            onValueChange = { editHours = it },
                            label = { Text("Working Days & Hours") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("admin_edit_station_hours_${stn.id}")
                        )
                        OutlinedTextField(
                            value = editHoliday,
                            onValueChange = { editHoliday = it },
                            label = { Text("Public Holiday Status") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    if (editName.isBlank() || editAddress.isBlank()) {
                                        Toast.makeText(context, "Enter station name and address", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    viewModel.addOrUpdatePickupStation(
                                        id = stn.id,
                                        state = editState,
                                        stationName = editName,
                                        address = editAddress,
                                        contactPhone = editPhone,
                                        zoneTier = editTier,
                                        workingDaysHours = editHours,
                                        publicHolidayStatus = editHoliday
                                    )
                                    Toast.makeText(context, "Updated ${editName.trim()}!", Toast.LENGTH_SHORT).show()
                                    inlineEditingStationId = null
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_save_inline_station_${stn.id}")
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Save Station", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { inlineEditingStationId = null },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Cancel")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminOrderPickupBatchControlsCard(
    order: Order,
    batches: List<OrderPickupBatch>,
    selectedPickupStation: PickupStation,
    lateFeeNaira: Double,
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    val nairaFmt = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply { maximumFractionDigits = 0 }
    }
    var splitItemSummary by remember(order.orderId) { mutableStateOf("") }
    var splitAmountInput by remember(order.orderId) { mutableStateOf("") }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = PaystackTeal.copy(alpha = 0.08f)),
        border = BorderStroke(1.dp, PaystackTeal.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_order_pickup_controls_${order.orderId}")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PICKUP STATION LOGISTICS & BATCHES (${batches.size})",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = PaystackTeal
                )
                TextButton(
                    onClick = {
                        val amt = splitAmountInput.toDoubleOrNull()?.takeIf { it > 0.0 } ?: order.totalAmount
                        val desc = splitItemSummary.trim().ifBlank { order.itemsSummary }
                        val created = viewModel.createOrSplitOrderPickupBatch(
                            parentOrder = order,
                            itemSummary = desc,
                            amountNaira = amt,
                            station = selectedPickupStation
                        )
                        splitItemSummary = ""
                        splitAmountInput = ""
                        Toast.makeText(context, "Created Batch ${created.batchOrderId} (${selectedPickupStation.stationName})", Toast.LENGTH_SHORT).show()
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("admin_add_pickup_batch_${order.orderId}")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("+ Add Arrival Batch", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (batches.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = splitItemSummary,
                        onValueChange = { splitItemSummary = it },
                        label = { Text("Next Batch Items", fontSize = 10.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                    OutlinedTextField(
                        value = splitAmountInput,
                        onValueChange = { splitAmountInput = it.filter { c -> c.isDigit() } },
                        label = { Text("Batch ₦", fontSize = 10.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            batches.forEach { batch ->
                val isPoaOrder = remember(order, order.chosenPaymentGroup) {
                    viewModel.isOrderPaymentOnArrival(order)
                }
                val eval = remember(batch, lateFeeNaira, isPoaOrder) {
                    PickupStationPolicy.evaluateDeadline(
                        batch = batch,
                        nowMillis = System.currentTimeMillis(),
                        adminLateFeeNaira = lateFeeNaira,
                        isPaymentOnArrival = isPoaOrder
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${batch.batchOrderId} • ${batch.milestoneStage.label}",
                            fontWeight = FontWeight.Black,
                            fontSize = 11.5.sp,
                            color = CyberCyan
                        )
                        Text(
                            text = "${batch.stationName} (${batch.stationState}) • Due: ${nairaFmt.format(batch.totalDueWithLateFeeNaira)} • ${eval.summaryText}",
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (batch.holdingFeeCaptured && batch.lateFeeAppliedNaira > 0.0) {
                            Text(
                                text = "Holding Fee Auto-Captured (POA): ${nairaFmt.format(batch.lateFeeAppliedNaira)}",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black,
                                color = AccentGold
                            )
                        }
                        if (batch.paystackOneTimeAccountNumber.isNotBlank()) {
                            Text(
                                text = "One-Time Paystack Acct: ${batch.paystackOneTimeAccountNumber} (${batch.paystackOneTimeBankName})",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                color = PaystackTeal
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                PickupMilestoneStage.ORDERED_RECEIVED to "1.Received",
                                PickupMilestoneStage.ARRIVED_AIRPORT to "2.Airport",
                                PickupMilestoneStage.PICKED_UP_BY_COURIER to "3.Courier",
                                PickupMilestoneStage.ARRIVED_WAREHOUSE_SORTING to "4.Warehouse",
                                PickupMilestoneStage.ARRIVED_PICKUP_STATION to "5.At Station",
                                PickupMilestoneStage.READY_FOR_PICKUP to "6.Ready Pickup"
                            ).forEach { (stage, shortLabel) ->
                                FilterChip(
                                    selected = batch.milestoneStage == stage,
                                    onClick = {
                                        viewModel.advancePickupBatchMilestone(batch.batchOrderId, stage) { _, msg ->
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    label = { Text(shortLabel, fontSize = 9.5.sp, fontWeight = FontWeight.Bold) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SuccessGreen,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier.height(28.dp)
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.generatePaystackOneTimeAccountForBatch(batch.batchOrderId) { _, msg ->
                                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_gen_one_time_acct_${batch.batchOrderId}")
                            ) {
                                Text("Paystack 1-Time Acct", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                enabled = !batch.isPaystackConfirmedByAgent && batch.milestoneStage != PickupMilestoneStage.CANCELLED_UNCOLLECTED,
                                onClick = {
                                    viewModel.confirmPickupBatchPaymentByAgent(batch.batchOrderId) { _, msg ->
                                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_confirm_pickup_paid_${batch.batchOrderId}")
                            ) {
                                Text(
                                    text = if (batch.isPaystackConfirmedByAgent) "Paid & Released ✓" else "Agent Confirm Paid",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NearestPickupStationDropdown(
    stations: List<PickupStation>,
    selectedStation: PickupStation?,
    onSelectStation: (PickupStation) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Nearest Shoppapp Pickup Station",
    dropdownTestTag: String = "nearest_pickup_station_dropdown"
) {
    val activeStations = remember(stations) {
        stations.filter { it.isActive }
            .ifEmpty { DeliveryZoneHelper.defaultPickupStations }
            .sortedWith(compareBy({ it.state.lowercase() }, { it.stationName.lowercase() }))
    }
    var expanded by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded }
        ) {
            OutlinedTextField(
                value = if (selectedStation != null) {
                    "${selectedStation.stationName} (${selectedStation.state})"
                } else {
                    ""
                },
                onValueChange = {},
                readOnly = true,
                label = { Text(label) },
                placeholder = { Text("Select nearest Shoppapp Pickup Station") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Store,
                        contentDescription = null,
                        tint = SuccessGreen,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                    .fillMaxWidth()
                    .testTag(dropdownTestTag)
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.heightIn(max = 320.dp)
            ) {
                activeStations.forEach { stn ->
                    val isSelected = selectedStation?.id == stn.id
                    DropdownMenuItem(
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${stn.state} — ${stn.stationName}",
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Black else FontWeight.Bold,
                                    color = if (isSelected) SuccessGreen else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${stn.address} (${stn.regionName})",
                                    fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = if (isSelected) SuccessGreen else CyberCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            onSelectStation(stn)
                            expanded = false
                        },
                        modifier = Modifier.testTag("${dropdownTestTag}_item_${stn.id}")
                    )
                }
            }
        }

        if (selectedStation != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SuccessGreen.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Selected Hub: ${selectedStation.stationName} (${selectedStation.state})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = SuccessGreen
                    )
                    Text(
                        text = selectedStation.address,
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (selectedStation.contactPhone.isNotBlank()) {
                        Text(
                            text = "Station Phone: ${selectedStation.contactPhone}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CyberCyan
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ChangeDeliveryAndPickupStationDialog(
    initialFullName: String,
    initialPhone: String,
    initialAddress: String,
    stations: List<PickupStation>,
    initialStation: PickupStation,
    onDismiss: () -> Unit,
    onConfirmRelocation: (fullName: String, phone: String, newAddress: String, newStation: PickupStation) -> Unit
) {
    val context = LocalContext.current
    var nameInput by remember(initialFullName) { mutableStateOf(initialFullName) }
    var phoneInput by remember(initialPhone) { mutableStateOf(initialPhone) }
    var addressInput by remember(initialAddress) { mutableStateOf(initialAddress) }
    var chosenStation by remember(initialStation) { mutableStateOf(initialStation) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = SuccessGreen,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Change Delivery / Pickup Station",
                    fontWeight = FontWeight.Black,
                    fontSize = 16.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .testTag("relocation_delivery_pickup_dialog"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Relocated to a new area or state? Update your delivery address and choose your nearest Shoppapp pickup station in your new location.",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Recipient Full Name") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("relocation_name_input")
                )
                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = { phoneInput = it },
                    label = { Text("Phone Number") },
                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("relocation_phone_input")
                )
                OutlinedTextField(
                    value = addressInput,
                    onValueChange = { addressInput = it },
                    label = { Text("New Delivery Address *") },
                    placeholder = { Text("New street number, estate, landmark, city/state") },
                    leadingIcon = { Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    minLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("relocation_address_input")
                )
                NearestPickupStationDropdown(
                    stations = stations,
                    selectedStation = chosenStation,
                    onSelectStation = { chosenStation = it },
                    label = "New Nearest Shoppapp Pickup Station",
                    dropdownTestTag = "relocation_pickup_station_dropdown"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (addressInput.isBlank()) {
                        Toast.makeText(context, "Please enter your new delivery address.", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    onConfirmRelocation(
                        nameInput.trim(),
                        phoneInput.trim(),
                        addressInput.trim(),
                        chosenStation
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color(0xFF052E16)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_relocation_save_button")
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save New Location", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerLocationHierarchySelector(
    stations: List<PickupStation>,
    deliveryOptions: List<com.example.data.model.DeliveryOption>,
    selectedState: String,
    onSelectState: (String) -> Unit,
    selectedStation: PickupStation?,
    onSelectStation: (PickupStation?) -> Unit,
    selectedZoneTier: String,
    onSelectZoneTier: (String) -> Unit,
    streetAddress: String,
    onStreetAddressChange: (String) -> Unit,
    selectedDeliveryConditionId: String,
    onSelectDeliveryConditionId: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "location_hierarchy",
    showStreetAddress: Boolean = true,
    showDeliveryConditionDropdown: Boolean = true
) {
    val nairaFmt = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply { maximumFractionDigits = 0 }
    }
    val activeStations = remember(stations) {
        stations.filter { it.isActive }.ifEmpty { DeliveryZoneHelper.defaultPickupStations }
    }
    val stationsInState = remember(activeStations, selectedState) {
        DeliveryZoneHelper.stationsForState(activeStations, selectedState)
    }
    val availableStationsForDropdown = remember(stationsInState, activeStations) {
        stationsInState.ifEmpty { activeStations }
    }
    val resolvedStation = remember(selectedStation, stationsInState, availableStationsForDropdown) {
        selectedStation?.takeIf { st -> stationsInState.any { it.id == st.id } }
            ?: stationsInState.firstOrNull()
            ?: selectedStation
            ?: availableStationsForDropdown.firstOrNull()
    }
    val selectedCondition = remember(deliveryOptions, selectedDeliveryConditionId) {
        deliveryOptions.firstOrNull { it.id == selectedDeliveryConditionId } ?: deliveryOptions.firstOrNull()
    }

    var stateExpanded by remember { mutableStateOf(false) }
    var stationExpanded by remember { mutableStateOf(false) }
    var zoneExpanded by remember { mutableStateOf(false) }
    var conditionExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. All 36 Nigerian States + FCT (Abuja)
        ExposedDropdownMenuBox(
            expanded = stateExpanded,
            onExpandedChange = { stateExpanded = !stateExpanded }
        ) {
            OutlinedTextField(
                value = "$selectedState (${DeliveryZoneHelper.regionForState(selectedState)})",
                onValueChange = {},
                readOnly = true,
                label = { Text("State / FCT (36 States + Abuja)") },
                leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(18.dp)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = stateExpanded) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                    .fillMaxWidth()
                    .testTag("${testTagPrefix}_state_dropdown")
            )
            ExposedDropdownMenu(
                expanded = stateExpanded,
                onDismissRequest = { stateExpanded = false },
                modifier = Modifier.heightIn(max = 320.dp)
            ) {
                DeliveryZoneHelper.allNigeriaStates.forEach { stName ->
                    val countInSt = activeStations.count { it.state.equals(stName, ignoreCase = true) }
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (countInSt > 0) "$stName ($countInSt Hub${if (countInSt > 1) "s" else ""})" else "$stName (Regional Dispatch)",
                                fontWeight = if (stName.equals(selectedState, ignoreCase = true)) FontWeight.Black else FontWeight.Medium
                            )
                        },
                        onClick = {
                            onSelectState(stName)
                            val matching = DeliveryZoneHelper.stationsForState(activeStations, stName)
                            val nextStation = matching.firstOrNull() ?: activeStations.firstOrNull()
                            onSelectStation(nextStation)
                            if (nextStation != null && nextStation.zoneTier.isNotBlank()) {
                                onSelectZoneTier(nextStation.zoneTier)
                            }
                            stateExpanded = false
                        },
                        modifier = Modifier.testTag("${testTagPrefix}_state_${stName.lowercase().replace(" ", "_")}")
                    )
                }
            }
        }

        // 2. Dependent Nearest Pickup Station (filtered by State)
        ExposedDropdownMenuBox(
            expanded = stationExpanded,
            onExpandedChange = { stationExpanded = !stationExpanded }
        ) {
            OutlinedTextField(
                value = resolvedStation?.let { "${it.stationName} (${it.state})" } ?: "Select Pickup Station",
                onValueChange = {},
                readOnly = true,
                label = { Text("Nearest Pickup Station ($selectedState)") },
                leadingIcon = { Icon(Icons.Default.Store, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(18.dp)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = stationExpanded) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                    .fillMaxWidth()
                    .testTag("${testTagPrefix}_pickup_station_dropdown")
            )
            ExposedDropdownMenu(
                expanded = stationExpanded,
                onDismissRequest = { stationExpanded = false },
                modifier = Modifier.heightIn(max = 340.dp)
            ) {
                availableStationsForDropdown.forEach { stn ->
                    val chosen = resolvedStation?.id == stn.id
                    DropdownMenuItem(
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${stn.stationName} • ${stn.zoneTier}",
                                    fontSize = 12.sp,
                                    fontWeight = if (chosen) FontWeight.Black else FontWeight.Bold,
                                    color = if (chosen) SuccessGreen else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${stn.address} (${stn.state})",
                                    fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${stn.workingDaysHours} • ${stn.publicHolidayStatus}",
                                    fontSize = 10.sp,
                                    color = CyberCyan
                                )
                            }
                        },
                        onClick = {
                            onSelectStation(stn)
                            if (stn.zoneTier.isNotBlank()) {
                                onSelectZoneTier(stn.zoneTier)
                            }
                            stationExpanded = false
                        },
                        modifier = Modifier.testTag("${testTagPrefix}_station_${stn.id}")
                    )
                }
            }
        }

        if (resolvedStation != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SuccessGreen.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${testTagPrefix}_station_details_card")
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "${resolvedStation.stationName} (${resolvedStation.state}) • ${resolvedStation.zoneTier}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black,
                        color = SuccessGreen
                    )
                    Text(
                        text = resolvedStation.address,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${resolvedStation.workingDaysHours} | Holiday: ${resolvedStation.publicHolidayStatus}",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CyberCyan
                        )
                    }
                    if (stationsInState.isEmpty()) {
                        Text(
                            text = "Note: No intra-state hub yet in $selectedState — dispatches route via ${resolvedStation.stationName}.",
                            fontSize = 10.sp,
                            color = AccentGold
                        )
                    }
                }
            }
        }

        // 3. Dependent Delivery Zone / Area Tier
        ExposedDropdownMenuBox(
            expanded = zoneExpanded,
            onExpandedChange = { zoneExpanded = !zoneExpanded }
        ) {
            OutlinedTextField(
                value = selectedZoneTier.ifBlank { DeliveryZoneHelper.areaTiers.first() },
                onValueChange = {},
                readOnly = true,
                label = { Text("Delivery Zone / Area Tier") },
                leadingIcon = { Icon(Icons.Default.LocalShipping, contentDescription = null, tint = AccentGold, modifier = Modifier.size(18.dp)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = zoneExpanded) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                    .fillMaxWidth()
                    .testTag("${testTagPrefix}_zone_tier_dropdown")
            )
            ExposedDropdownMenu(
                expanded = zoneExpanded,
                onDismissRequest = { zoneExpanded = false }
            ) {
                DeliveryZoneHelper.areaTiers.forEach { tier ->
                    DropdownMenuItem(
                        text = { Text(tier, fontWeight = if (tier == selectedZoneTier) FontWeight.Black else FontWeight.Medium) },
                        onClick = {
                            onSelectZoneTier(tier)
                            zoneExpanded = false
                        }
                    )
                }
            }
        }

        // 4. Residential / Street Address
        if (showStreetAddress) {
            OutlinedTextField(
                value = streetAddress,
                onValueChange = onStreetAddressChange,
                label = { Text("Full Residential / Street Address") },
                placeholder = { Text("House/Plot number, Street, Bus stop / Landmark") },
                leadingIcon = { Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(18.dp)) },
                minLines = 2,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${testTagPrefix}_street_address_input")
            )
        }

        // 5. Delivery Condition / Method Dropdown
        if (showDeliveryConditionDropdown && deliveryOptions.isNotEmpty()) {
            ExposedDropdownMenuBox(
                expanded = conditionExpanded,
                onExpandedChange = { conditionExpanded = !conditionExpanded }
            ) {
                OutlinedTextField(
                    value = selectedCondition?.let { "${it.title} (${nairaFmt.format(it.price)})" } ?: "",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Preferred Delivery Condition / Method") },
                    leadingIcon = { Icon(Icons.Default.Verified, contentDescription = null, tint = PaystackTeal, modifier = Modifier.size(18.dp)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = conditionExpanded) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                        .fillMaxWidth()
                        .testTag("${testTagPrefix}_delivery_condition_dropdown")
                )
                ExposedDropdownMenu(
                    expanded = conditionExpanded,
                    onDismissRequest = { conditionExpanded = false }
                ) {
                    deliveryOptions.forEach { opt ->
                        val active = opt.id == selectedCondition?.id
                        DropdownMenuItem(
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${opt.title} — ${nairaFmt.format(opt.price)}",
                                        fontSize = 12.sp,
                                        fontWeight = if (active) FontWeight.Black else FontWeight.Bold,
                                        color = if (active) PaystackTeal else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (opt.rules.isNotBlank()) {
                                        Text(
                                            text = opt.rules,
                                            fontSize = 10.sp,
                                            color = AccentGold
                                        )
                                    }
                                }
                            },
                            onClick = {
                                onSelectDeliveryConditionId(opt.id)
                                conditionExpanded = false
                            },
                            modifier = Modifier.testTag("${testTagPrefix}_cond_${opt.id}")
                        )
                    }
                }
            }
            if (selectedCondition != null && selectedCondition.rules.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AccentGold.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${selectedCondition.title}: ${selectedCondition.rules}",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AccentGold,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}


