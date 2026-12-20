package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ActiveWorkspace
import com.example.MainViewModel
import com.example.data.model.ArrivalPaymentChannel
import com.example.data.model.CashlessEscrowState
import com.example.data.model.CashlessPaymentMode
import com.example.data.model.EscrowStatus
import com.example.data.model.Order
import com.example.data.model.OrderPickupBatch
import com.example.data.model.OrderStatus
import com.example.data.model.PickupMilestoneStage
import com.example.ui.components.FullScreenPaymentActivationDialog
import com.example.ui.theme.AccentGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.SuccessGreen

@Composable
fun WorkspaceSwitcherBar(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val activeWorkspace by viewModel.activeWorkspace.collectAsState()
    val isAdminUnlocked by viewModel.isAdminUnlocked.collectAsState()
    val isAdminDeviceAuthorized by viewModel.isAdminDeviceAuthorized.collectAsState()
    val currentCustomer by viewModel.currentCustomer.collectAsState()
    val showAdminOption = isAdminUnlocked || isAdminDeviceAuthorized || (currentCustomer?.isAdmin == true)

    val workspaces = remember(showAdminOption) {
        ActiveWorkspace.entries.filter { ws ->
            ws != ActiveWorkspace.ADMIN || showAdminOption
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(workspaces, key = { it.name }) { ws ->
                val isSelected = activeWorkspace == ws
                FilterChip(
                    selected = isSelected,
                    onClick = { viewModel.switchWorkspace(ws) },
                    label = {
                        Text(
                            text = ws.label,
                            fontSize = 11.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = when (ws) {
                                ActiveWorkspace.CUSTOMER -> Icons.Default.Storefront
                                ActiveWorkspace.PARTNER -> Icons.Default.VerifiedUser
                                ActiveWorkspace.STAFF_POS -> Icons.Default.PointOfSale
                                ActiveWorkspace.ADMIN -> Icons.Default.AdminPanelSettings
                            },
                            contentDescription = ws.label,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("workspace_switch_${ws.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
fun StaffPosWorkspaceScreen(viewModel: MainViewModel) {
    BackHandler { viewModel.navigateBack() }

    val allOrders by viewModel.allOrders.collectAsState()
    val pickupBatches by viewModel.orderPickupBatches.collectAsState()
    val pickupStations by viewModel.pickupStations.collectAsState()
    val currentCustomer by viewModel.currentCustomer.collectAsState()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf("ALL") } // ALL, AWAITING_POS, OTP_HANDOVER, PICKUP_HUBS
    var visibleLimit by rememberSaveable { mutableIntStateOf(15) }
    var staffNameInput by rememberSaveable { mutableStateOf(currentCustomer?.fullName ?: "Hub / Dispatch Staff") }
    var arrivalOrderIdInput by rememberSaveable { mutableStateOf("") }
    var selectedActivationModeName by rememberSaveable { mutableStateOf("AUTO") } // AUTO, PICKUP_STATION, DOORSTEP_DELIVERY
    var feedbackMessage by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val activeOrders = remember(allOrders, searchQuery, selectedFilter) {
        val q = searchQuery.trim().lowercase()
        allOrders
            .filter { it.status != OrderStatus.CANCELLED }
            .filter { ord ->
                when (selectedFilter) {
                    "AWAITING_POS" -> !ord.isCreditAlertConfirmed && ord.cashlessState == CashlessEscrowState.UNPAID
                    "OTP_HANDOVER" -> ord.isCreditAlertConfirmed &&
                        ord.escrowStatus != EscrowStatus.RELEASED &&
                        ord.cashlessState != CashlessEscrowState.RELEASED
                    else -> true
                }
            }
            .filter { ord ->
                if (q.isBlank()) true
                else ord.orderId.lowercase().contains(q) ||
                    ord.customerName.lowercase().contains(q) ||
                    ord.customerPhone.lowercase().contains(q) ||
                    ord.paymentReference.lowercase().contains(q) ||
                    ord.deliveryAddress.lowercase().contains(q)
            }
            .sortedByDescending { it.createdAt }
    }

    val displayedOrders = remember(activeOrders, visibleLimit) {
        activeOrders.take(visibleLimit)
    }

    val filteredBatches = remember(pickupBatches, searchQuery) {
        val q = searchQuery.trim().lowercase()
        pickupBatches.filter { batch ->
            if (q.isBlank()) true
            else batch.batchOrderId.lowercase().contains(q) ||
                batch.parentOrderId.lowercase().contains(q) ||
                batch.stationName.lowercase().contains(q) ||
                batch.stationState.lowercase().contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("staff_pos_workspace_screen")
    ) {
        // Header
        Surface(
            color = Color(0xFF0F172A),
            shadowElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { viewModel.navigateBack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Staff & Rider POS Terminal",
                            color = AccentGold,
                            fontWeight = FontWeight.Black,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "Uniform Paystack Cashless POS, 1-Time Accounts, Pickup Hubs & 4-Digit OTP",
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 11.sp
                        )
                    }
                }
                WorkspaceSwitcherBar(viewModel = viewModel)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = staffNameInput,
                    onValueChange = { staffNameInput = it },
                    label = { Text("Staff / Rider Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                var showStaffFullScreenActivation by rememberSaveable { mutableStateOf(false) }
                val matchedActivationOrder = remember(arrivalOrderIdInput, allOrders, pickupBatches) {
                    if (arrivalOrderIdInput.isBlank()) null else viewModel.findOrderForArrivalActivation(arrivalOrderIdInput)
                }
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = CyberCyan.copy(alpha = 0.08f)),
                    border = BorderStroke(1.2.dp, CyberCyan.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_arrival_order_activation_card")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ACTIVATE PAYMENT ON ARRIVAL (UNIQUE ORDER ID ONLY)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black,
                                color = CyberCyan,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = { showStaffFullScreenActivation = true },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("staff_open_fullscreen_payment_activation")
                            ) {
                                Icon(Icons.Default.Fullscreen, contentDescription = "Open Full-Screen Activation", modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Full Screen", fontSize = 10.5.sp, fontWeight = FontWeight.Black)
                            }
                        }
                        Text(
                            text = "Enter exact Unique Order ID or Batch ID only (customer names rejected). Customer name appears after entering a valid Order ID and activates 1-Time Account, QR/SMS & Saved Card on Customer Order Tracking.",
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = arrivalOrderIdInput,
                            onValueChange = { arrivalOrderIdInput = it },
                            label = { Text("Enter Unique Order ID or Batch ID Only") },
                            placeholder = { Text("e.g. ORD-1234567 or ORD-1234567-B1") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("staff_activation_order_id_input")
                        )
                        if (arrivalOrderIdInput.isNotBlank() && matchedActivationOrder == null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFDC2626).copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, Color(0xFFDC2626)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("staff_invalid_id_rejection")
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "REJECTED: '${arrivalOrderIdInput.trim()}' is not a valid Unique Order ID or Batch ID. Customer names cannot activate payment.",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFDC2626)
                                    )
                                }
                            }
                        } else if (matchedActivationOrder != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SuccessGreen.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("staff_activation_matched_customer")
                            ) {
                                Text(
                                    text = "Verified: ${matchedActivationOrder.orderId} • ${matchedActivationOrder.customerName} • ${viewModel.formatDisplayPrice(matchedActivationOrder.totalAmount)}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SuccessGreen,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val options = listOf(
                                "AUTO" to "Auto (Customer Choice)",
                                "PICKUP_STATION" to "Pickup Station",
                                "DOORSTEP_DELIVERY" to "Doorstep Delivery"
                            )
                            items(options, key = { it.first }) { (key, label) ->
                                FilterChip(
                                    selected = selectedActivationModeName == key,
                                    onClick = { selectedActivationModeName = key },
                                    label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("staff_activation_channel_${key.lowercase()}")
                                )
                            }
                        }
                        Button(
                            onClick = {
                                val overrideChannel = when (selectedActivationModeName) {
                                    "PICKUP_STATION" -> ArrivalPaymentChannel.PICKUP_STATION
                                    "DOORSTEP_DELIVERY" -> ArrivalPaymentChannel.DOORSTEP_DELIVERY
                                    else -> null
                                }
                                val actor = when (overrideChannel) {
                                    ArrivalPaymentChannel.PICKUP_STATION -> "PICKUP_STATION"
                                    ArrivalPaymentChannel.DOORSTEP_DELIVERY -> "DOORSTEP_RIDER"
                                    null -> "STAFF_POS"
                                }
                                viewModel.activateArrivalPaymentByOrderIdOrCustomer(
                                    orderIdOrCustomerQuery = arrivalOrderIdInput,
                                    channelOverride = overrideChannel,
                                    actorRole = actor
                                ) { ok, _, _, msg ->
                                    feedbackMessage = ok to msg
                                }
                            },
                            enabled = arrivalOrderIdInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color.Black),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("staff_activate_order_id_button")
                        ) {
                            Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Activate Batch: 1-Time Acct + QR/SMS + Saved Card", fontWeight = FontWeight.Black, fontSize = 11.5.sp)
                        }
                    }
                }
                if (showStaffFullScreenActivation) {
                    val overrideChannel = when (selectedActivationModeName) {
                        "PICKUP_STATION" -> ArrivalPaymentChannel.PICKUP_STATION
                        "DOORSTEP_DELIVERY" -> ArrivalPaymentChannel.DOORSTEP_DELIVERY
                        else -> null
                    }
                    FullScreenPaymentActivationDialog(
                        viewModel = viewModel,
                        initialOrderQuery = arrivalOrderIdInput,
                        initialChannelOverride = overrideChannel,
                        actorRole = "STAFF_POS",
                        onDismiss = { showStaffFullScreenActivation = false }
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        visibleLimit = 15
                    },
                    label = { Text("Search order ID, customer name, phone, pickup batch or hub...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_pos_search_input")
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val chips = listOf(
                        "ALL" to "All Active (${allOrders.count { it.status != OrderStatus.CANCELLED }})",
                        "AWAITING_POS" to "Awaiting POS Payment",
                        "OTP_HANDOVER" to "OTP Handover Ready",
                        "PICKUP_HUBS" to "Pickup Station Batches (${pickupBatches.size})"
                    )
                    items(chips, key = { it.first }) { (key, label) ->
                        FilterChip(
                            selected = selectedFilter == key,
                            onClick = {
                                selectedFilter = key
                                visibleLimit = 15
                            },
                            label = { Text(label, fontSize = 11.5.sp) }
                        )
                    }
                }
            }

            feedbackMessage?.let { (ok, msg) ->
                item {
                    Surface(
                        color = if (ok) SuccessGreen.copy(alpha = 0.14f) else MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (ok) SuccessGreen else MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            color = if (ok) SuccessGreen else MaterialTheme.colorScheme.error,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }

            if (selectedFilter == "PICKUP_HUBS") {
                if (filteredBatches.isEmpty()) {
                    item {
                        Text(
                            text = "No pickup station parcel batches found across ${pickupStations.size} hubs.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                } else {
                    items(filteredBatches.take(visibleLimit), key = { it.batchOrderId }) { batch ->
                        StaffPickupBatchCard(
                            viewModel = viewModel,
                            batch = batch,
                            onFeedback = { ok, msg -> feedbackMessage = ok to msg }
                        )
                    }
                }
            } else {
                if (displayedOrders.isEmpty()) {
                    item {
                        Text(
                            text = "No matching orders in this POS terminal queue.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                    }
                } else {
                    items(displayedOrders, key = { it.orderId }) { order ->
                        StaffPosOrderCard(
                            viewModel = viewModel,
                            order = order,
                            staffName = staffNameInput,
                            onFeedback = { ok, msg -> feedbackMessage = ok to msg }
                        )
                    }
                    if (activeOrders.size > displayedOrders.size) {
                        item {
                            OutlinedButton(
                                onClick = { visibleLimit += 15 },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("staff_pos_load_more_button")
                            ) {
                                Text("Load More Orders (${activeOrders.size - displayedOrders.size} remaining)")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StaffPosOrderCard(
    viewModel: MainViewModel,
    order: Order,
    staffName: String,
    onFeedback: (Boolean, String) -> Unit
) {
    var otpInput by remember(order.orderId) { mutableStateOf("") }
    var otpErrorMessage by remember(order.orderId) { mutableStateOf("") }
    var posRefInput by remember(order.orderId) { mutableStateOf(order.paymentReference) }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${order.orderId} • ${order.customerName}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "${viewModel.formatYmdHm(order.createdAt)} • ${order.customerPhone}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.5.sp
                    )
                }
                Text(
                    text = viewModel.formatDisplayPrice(order.totalAmount),
                    fontWeight = FontWeight.Black,
                    color = PrimaryBlue,
                    fontSize = 14.sp
                )
            }

            Text(
                text = "Status: ${order.status.label} | Escrow: ${order.cashlessState.label} | ${order.paymentMethod.title}",
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (order.deliveryAddress.isNotBlank()) {
                Text(
                    text = "Destination: ${order.deliveryAddress}",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!order.isCreditAlertConfirmed && order.cashlessState == CashlessEscrowState.UNPAID) {
                val deliveryLabel = viewModel.resolveOrderDeliveryMethodLabel(order)
                val arrivalChannel = viewModel.resolveOrderArrivalChannel(order)
                Text(
                    text = "Delivery: $deliveryLabel • Saved Card: ${if (order.arrivalSavedCardUnlocked) "UNLOCKED (Batch #${order.arrivalActivationBatchCount.coerceAtLeast(1)})" else "LOCKED"}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (order.arrivalSavedCardUnlocked) SuccessGreen else AccentGold
                )
                OutlinedTextField(
                    value = posRefInput,
                    onValueChange = { posRefInput = it },
                    label = { Text("Paystack POS / Virtual Acct Ref") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        val role = if (arrivalChannel == ArrivalPaymentChannel.PICKUP_STATION) "PICKUP_STATION" else "DOORSTEP_RIDER"
                        viewModel.activateArrivalPaymentByOrderIdOrCustomer(
                            orderIdOrCustomerQuery = order.orderId,
                            channelOverride = arrivalChannel,
                            actorRole = role
                        ) { ok, updatedOrd, res, msg ->
                            if (res?.reference?.isNotBlank() == true) {
                                posRefInput = res.reference
                            } else if (updatedOrd?.paymentReference?.isNotBlank() == true) {
                                posRefInput = updatedOrd.paymentReference
                            }
                            onFeedback(ok, msg)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("staff_activate_card_batch_${order.orderId}")
                ) {
                    Icon(Icons.Default.CreditCard, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (order.arrivalPaymentActivated) {
                            "Generate Next Batch (#${order.arrivalActivationBatchCount + 1}) • ${arrivalChannel.label}"
                        } else {
                            "Activate ${arrivalChannel.label} Batch & Unlock Saved Card"
                        },
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            viewModel.generateDoorstepPaystackPayment(
                                orderId = order.orderId,
                                doorstepMode = CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK,
                                bypassActivationLock = true
                            ) { _, res, msg ->
                                if (res?.reference?.isNotBlank() == true) {
                                    posRefInput = res.reference
                                }
                                onFeedback(true, msg)
                            }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Paystack 1-Time / QR", fontSize = 11.5.sp)
                    }
                    Button(
                        onClick = {
                            viewModel.confirmStaffPosPaymentAndLockEscrow(
                                orderId = order.orderId,
                                staffName = staffName,
                                channelUsed = "Paystack POS Terminal",
                                referenceOverride = posRefInput
                            ) { ok, _, msg ->
                                onFeedback(ok, msg)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Confirm & Lock Escrow", fontSize = 11.5.sp)
                    }
                }
            } else if (order.escrowStatus != EscrowStatus.RELEASED && order.cashlessState != CashlessEscrowState.RELEASED) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = otpInput,
                            onValueChange = { input ->
                                otpInput = input.filter { it.isDigit() }.take(4)
                                if (otpErrorMessage.isNotBlank()) otpErrorMessage = ""
                            },
                            isError = otpErrorMessage.isNotBlank(),
                            label = { Text("Customer 4-Digit OTP") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            leadingIcon = { Icon(Icons.Default.Pin, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                otpErrorMessage = ""
                                viewModel.submitRiderDeliveryOtp(
                                    orderId = order.orderId,
                                    otpInput = otpInput
                                ) { ok, msg ->
                                    if (ok) {
                                        otpInput = ""
                                        otpErrorMessage = ""
                                    } else {
                                        otpErrorMessage = if (msg.contains("WRONG NUMBER", ignoreCase = true)) {
                                            msg
                                        } else {
                                            "WRONG NUMBER — enter the verified number."
                                        }
                                    }
                                    onFeedback(ok, msg)
                                }
                            },
                            enabled = otpInput.length == 4,
                            modifier = Modifier.height(50.dp)
                        ) {
                            Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Handover OTP", fontSize = 11.5.sp)
                        }
                    }
                    if (otpErrorMessage.isNotBlank()) {
                        Text(
                            text = otpErrorMessage,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.testTag("staff_pos_otp_error_${order.orderId}")
                        )
                    }
                }
            } else {
                Text(
                    text = "✅ Handed Over & Escrow Settled via Paystack Split",
                    color = SuccessGreen,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun StaffPickupBatchCard(
    viewModel: MainViewModel,
    batch: OrderPickupBatch,
    onFeedback: (Boolean, String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Batch ${batch.batchOrderId} • ${batch.stationName} (${batch.stationState})",
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp
            )
            Text(
                text = "Stage: ${batch.milestoneStage.customerNoticeTitle} • Due: ${viewModel.formatDisplayPrice(batch.totalDueWithLateFeeNaira)}",
                fontSize = 11.5.sp,
                color = AccentGold
            )
            OutlinedButton(
                onClick = {
                    viewModel.activateArrivalPaymentByOrderIdOrCustomer(
                        orderIdOrCustomerQuery = batch.parentOrderId,
                        channelOverride = ArrivalPaymentChannel.PICKUP_STATION,
                        actorRole = "PICKUP_STATION"
                    ) { ok, _, _, msg ->
                        onFeedback(ok, msg)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("staff_pickup_activate_${batch.batchOrderId}")
            ) {
                Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Activate Pickup Account, QR/SMS & Unlock Saved Card", fontSize = 11.sp, fontWeight = FontWeight.Black)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val nextStage = when (batch.milestoneStage) {
                            PickupMilestoneStage.ORDERED_RECEIVED -> PickupMilestoneStage.ARRIVED_AIRPORT
                            PickupMilestoneStage.ARRIVED_AIRPORT -> PickupMilestoneStage.PICKED_UP_BY_COURIER
                            PickupMilestoneStage.PICKED_UP_BY_COURIER -> PickupMilestoneStage.ARRIVED_WAREHOUSE_SORTING
                            PickupMilestoneStage.ARRIVED_WAREHOUSE_SORTING -> PickupMilestoneStage.ARRIVED_PICKUP_STATION
                            PickupMilestoneStage.ARRIVED_PICKUP_STATION -> PickupMilestoneStage.READY_FOR_PICKUP
                            else -> PickupMilestoneStage.READY_FOR_PICKUP
                        }
                        viewModel.advancePickupBatchMilestone(batch.batchOrderId, nextStage) { ok, msg ->
                            onFeedback(ok, msg)
                        }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text("Advance Hub Stage", fontSize = 11.5.sp)
                }
                if (!batch.isPaystackConfirmedByAgent) {
                    Button(
                        onClick = {
                            viewModel.confirmPickupBatchPaymentByAgent(batch.batchOrderId) { ok, msg ->
                                onFeedback(ok, msg)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("Confirm Paystack POS", fontSize = 11.5.sp)
                    }
                }
            }
        }
    }
}
