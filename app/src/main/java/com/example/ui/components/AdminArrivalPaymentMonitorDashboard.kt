package com.example.ui.components

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.MainViewModel
import com.example.data.model.ArrivalPaymentChannel
import com.example.data.model.CashlessEscrowState
import com.example.data.model.CashlessPaymentMode
import com.example.data.model.CheckoutPaymentGroup
import com.example.data.model.Order
import com.example.data.model.OrderArrivalEstimator
import com.example.data.model.OrderPickupBatch
import com.example.data.model.OrderStatus
import com.example.data.model.Product
import com.example.ui.theme.AccentGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.PaystackNavy
import com.example.ui.theme.PaystackTeal
import com.example.ui.theme.SuccessGreen
import com.example.util.OrderSlipFormatter
import com.example.util.ProductImageHelper
import java.text.NumberFormat
import java.util.Locale

private data class MonitorKpiCounts(
    val totalArrival: Int,
    val totalOnline: Int,
    val pickupCount: Int,
    val doorstepCount: Int,
    val pendingActivation: Int,
    val unlockedSavedCards: Int
)

@Composable
fun AdminArrivalPaymentMonitorDashboard(
    viewModel: MainViewModel,
    orders: List<Order>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val podAccounts by viewModel.podGeneratedAccounts.collectAsState()
    val catalogProducts by viewModel.allProducts.collectAsState()
    val pickupBatches by viewModel.orderPickupBatches.collectAsState()
    val nairaFormat = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply { maximumFractionDigits = 0 }
    }

    var activationInput by rememberSaveable { mutableStateOf("") }
    var channelModeKey by rememberSaveable { mutableStateOf("AUTO") } // AUTO, PICKUP_STATION, DOORSTEP_DELIVERY
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf("ALL") }
    var monitorViewSection by rememberSaveable { mutableStateOf("UNIFIED") } // UNIFIED, CENTRALIZED_FOLDERS, PAYMENT_MONITOR
    var actionFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var showFullScreenActivation by rememberSaveable { mutableStateOf(false) }
    var fullScreenInitialOrderId by rememberSaveable { mutableStateOf("") }

    var visibleOrderLimit by remember(selectedFilter, searchQuery) { mutableStateOf(20) }

    val nonCancelledOrders = remember(orders) {
        orders.filter { it.status != OrderStatus.CANCELLED }
            .distinctBy { it.orderId }
            .sortedByDescending { it.createdAt }
    }

    val matchedPreviewOrder = remember(activationInput, nonCancelledOrders, pickupBatches) {
        if (activationInput.isBlank()) null else runCatching { viewModel.findOrderForArrivalActivation(activationInput) }.getOrNull()
    }
    val matchedPreviewBatch = remember(activationInput, pickupBatches) {
        if (activationInput.isBlank()) null else runCatching { viewModel.findBatchForArrivalActivation(activationInput) }.getOrNull()
    }

    // Single-pass computation of order classification & KPI counts
    val orderMetaById = remember(nonCancelledOrders, pickupBatches) {
        nonCancelledOrders.associate { ord ->
            val group = viewModel.resolveOrderPaymentGroup(ord)
            val channel = viewModel.resolveOrderArrivalChannel(ord)
            val label = viewModel.resolveOrderDeliveryMethodLabel(ord)
            ord.orderId to Triple(group, channel, label)
        }
    }

    val kpiCounts = remember(nonCancelledOrders, orderMetaById) {
        var arr = 0
        var online = 0
        var pickup = 0
        var doorstep = 0
        var pending = 0
        var unlocked = 0
        nonCancelledOrders.forEach { ord ->
            val meta = orderMetaById[ord.orderId]
            val group = meta?.first ?: CheckoutPaymentGroup.PAY_NOW_ONLINE
            val channel = meta?.second ?: ArrivalPaymentChannel.DOORSTEP_DELIVERY
            if (group == CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL) {
                arr++
                if (!ord.isCreditAlertConfirmed && !ord.arrivalPaymentActivated) pending++
            } else {
                online++
            }
            if (channel == ArrivalPaymentChannel.PICKUP_STATION) pickup++ else doorstep++
            if (ord.arrivalPaymentActivated && ord.arrivalSavedCardUnlocked) unlocked++
        }
        MonitorKpiCounts(
            totalArrival = arr,
            totalOnline = online,
            pickupCount = pickup,
            doorstepCount = doorstep,
            pendingActivation = pending,
            unlockedSavedCards = unlocked
        )
    }
    val totalArrivalOrders = kpiCounts.totalArrival
    val totalOnlineOrders = kpiCounts.totalOnline
    val pickupOrdersCount = kpiCounts.pickupCount
    val doorstepOrdersCount = kpiCounts.doorstepCount
    val pendingArrivalActivationCount = kpiCounts.pendingActivation
    val unlockedSavedCardCount = kpiCounts.unlockedSavedCards

    val filteredOrders = remember(nonCancelledOrders, orderMetaById, searchQuery, selectedFilter, matchedPreviewOrder) {
        val q = searchQuery.trim().lowercase(Locale.US)
        nonCancelledOrders.filter { ord ->
            val meta = orderMetaById[ord.orderId]
            val group = meta?.first ?: CheckoutPaymentGroup.PAY_NOW_ONLINE
            val channel = meta?.second ?: ArrivalPaymentChannel.DOORSTEP_DELIVERY
            val deliveryLabel = meta?.third.orEmpty()
            val matchesFilter = when (selectedFilter) {
                "PENDING_ACTIVATION" -> group == CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL && !ord.isCreditAlertConfirmed && !ord.arrivalPaymentActivated
                "ACTIVATED" -> ord.arrivalPaymentActivated || ord.arrivalSavedCardUnlocked
                "PICKUP_STATION" -> channel == ArrivalPaymentChannel.PICKUP_STATION
                "DOORSTEP_DELIVERY" -> channel == ArrivalPaymentChannel.DOORSTEP_DELIVERY
                "PAY_NOW_ONLINE" -> group == CheckoutPaymentGroup.PAY_NOW_ONLINE
                else -> true
            }
            val matchesQuery = q.isBlank() ||
                ord.orderId.lowercase(Locale.US).contains(q) ||
                ord.paymentReference.lowercase(Locale.US).contains(q) ||
                ord.deliveryAddress.lowercase(Locale.US).contains(q) ||
                deliveryLabel.lowercase(Locale.US).contains(q) ||
                ((ord.arrivalPaymentActivated || matchedPreviewOrder?.orderId == ord.orderId) &&
                    ord.customerName.lowercase(Locale.US).contains(q))
            matchesFilter && matchesQuery
        }
    }

    val streamedOrders = remember(filteredOrders, visibleOrderLimit) {
        filteredOrders.take(visibleOrderLimit)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("admin_arrival_payment_monitor_dashboard"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "monitor_header_kpi") {
        // Header + KPI Summary
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
            border = BorderStroke(1.2.dp, CyberCyan.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.LocalShipping, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "CUSTOMER DELIVERY, PAYMENT & ARRIVAL ACTIVATION MONITOR",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            color = CyberCyan
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            fullScreenInitialOrderId = activationInput
                            showFullScreenActivation = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("admin_open_fullscreen_payment_activation")
                    ) {
                        Icon(Icons.Default.Fullscreen, contentDescription = "Full-Screen Activation", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Full Screen", fontSize = 10.5.sp, fontWeight = FontWeight.Black)
                    }
                }
                Text(
                    text = "Track every customer's chosen Delivery Method & Payment Option. Saved Card 1-Click remains locked on Payment on Arrival until a valid Unique Order ID or Batch ID generates a fresh Paystack 1-Time Account & QR/SMS batch.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminMonitorKpiTile("Pay on Arrival", "$totalArrivalOrders", AccentGold, Modifier.weight(1f))
                    AdminMonitorKpiTile("Pay Now Online", "$totalOnlineOrders", PaystackTeal, Modifier.weight(1f))
                    AdminMonitorKpiTile("Pending Activation", "$pendingArrivalActivationCount", Color(0xFFF59E0B), Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminMonitorKpiTile("Pickup Station", "$pickupOrdersCount", CyberCyan, Modifier.weight(1f))
                    AdminMonitorKpiTile("Doorstep Delivery", "$doorstepOrdersCount", SuccessGreen, Modifier.weight(1f))
                    AdminMonitorKpiTile("Cards Unlocked", "$unlockedSavedCardCount", SuccessGreen, Modifier.weight(1f))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val sections = listOf(
                        "UNIFIED" to "All Sections (Unified)",
                        "CENTRALIZED_FOLDERS" to "Customer Tracking Folders",
                        "PAYMENT_MONITOR" to "Payment Activation & Feed"
                    )
                    sections.forEach { (secKey, secLabel) ->
                        FilterChip(
                            selected = monitorViewSection == secKey,
                            onClick = { monitorViewSection = secKey },
                            label = { Text(secLabel, fontSize = 11.sp, fontWeight = FontWeight.Black) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_monitor_section_${secKey.lowercase()}")
                        )
                    }
                }
            }
        }

        } // end monitor_header_kpi item

        if (monitorViewSection == "CENTRALIZED_FOLDERS") {
            item(key = "centralized_folders_only") {
                AdminCentralizedCustomerTrackingDashboard(
                    viewModel = viewModel,
                    orders = nonCancelledOrders,
                    unlockedOrderId = matchedPreviewOrder?.orderId.orEmpty()
                )
            }
        }

        if (monitorViewSection != "CENTRALIZED_FOLDERS") {
        item(key = "monitor_quick_activation_card") {
        // Strict Unique Order ID / Batch ID Quick Activation & Batch Control Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.3.dp, PaystackTeal.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_monitor_quick_activation_card")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "ACTIVATE PAYMENT ACCOUNT BY UNIQUE ORDER ID OR BATCH ID ONLY",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Black,
                    color = PaystackTeal
                )
                Text(
                    text = "Customer names and unverified numbers are rejected. Customer name and full order details unlock only after entering a valid Order ID or Batch ID.",
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = activationInput,
                    onValueChange = { activationInput = it },
                    label = { Text("Enter Unique Order ID or Batch ID Only") },
                    placeholder = { Text("e.g. ORD-1234567 or ORD-1234567-B1") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_monitor_order_or_customer_input")
                )

                if (activationInput.isNotBlank() && matchedPreviewOrder == null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFDC2626).copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, Color(0xFFDC2626)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_monitor_invalid_id_rejection")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = "Rejected Input", tint = Color(0xFFDC2626), modifier = Modifier.size(18.dp))
                            Text(
                                text = "REJECTED: '${activationInput.trim()}' is not a valid Unique Order ID or Batch ID. Customer names and other numbers are deactivated for payment activation.",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFDC2626)
                            )
                        }
                    }
                }

                if (matchedPreviewOrder != null) {
                    val matchedGroup = viewModel.resolveOrderPaymentGroup(matchedPreviewOrder)
                    val matchedDelivery = viewModel.resolveOrderDeliveryMethodLabel(matchedPreviewOrder)
                    val matchedArrival = OrderArrivalEstimator.resolveArrivalEstimate(matchedPreviewOrder, catalogProducts)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CyberCyan.copy(alpha = 0.09f),
                        border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_monitor_matched_preview")
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Matched: ${matchedPreviewOrder.orderId}" +
                                    (if (matchedPreviewBatch != null) " (Batch ${matchedPreviewBatch.batchOrderId})" else "") +
                                    " • ${matchedPreviewOrder.customerName} (${nairaFormat.format(matchedPreviewOrder.totalAmount)})",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "Phone: ${matchedPreviewOrder.customerPhone} • Delivery: $matchedDelivery • Payment: ${matchedGroup.title} (${matchedPreviewOrder.cashlessPaymentMode.title})",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Order Arrival (${matchedArrival.sourcingLabel}): ${matchedArrival.arrivalWindowSummary}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = CyberCyan
                            )
                            OrderItemsWithImagesStrip(
                                order = matchedPreviewOrder,
                                catalogProducts = catalogProducts,
                                tagPrefix = "admin_preview_item_${matchedPreviewOrder.orderId}"
                            )
                            val previewOverrideChannel = when (channelModeKey) {
                                "PICKUP_STATION" -> ArrivalPaymentChannel.PICKUP_STATION
                                "DOORSTEP_DELIVERY" -> ArrivalPaymentChannel.DOORSTEP_DELIVERY
                                else -> null
                            }
                            if (!matchedPreviewOrder.isCreditAlertConfirmed && matchedPreviewOrder.cashlessState == CashlessEscrowState.UNPAID) {
                                Button(
                                    onClick = {
                                        viewModel.activateArrivalPaymentByOrderIdOrCustomer(
                                            orderIdOrCustomerQuery = matchedPreviewOrder.orderId,
                                            channelOverride = previewOverrideChannel,
                                            actorRole = "ADMIN",
                                            doorstepMode = null
                                        ) { ok, updatedOrd, _, msg ->
                                            actionFeedback = ok to msg
                                            if (ok && updatedOrd != null && matchedPreviewBatch == null) {
                                                activationInput = updatedOrd.orderId
                                            }
                                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = PaystackTeal, contentColor = PaystackNavy),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_monitor_inline_activate_btn")
                                ) {
                                    Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (matchedPreviewOrder.arrivalPaymentActivated) {
                                            "Re-Send & Refresh Activated Payment Methods (Batch #${matchedPreviewOrder.arrivalActivationBatchCount + 1})"
                                        } else {
                                            "Payment Activation — Send All Methods to Customer"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                            AdminConfirmationPinVerificationBox(
                                order = matchedPreviewOrder,
                                viewModel = viewModel,
                                actorRole = "ADMIN",
                                onFeedback = { ok, msg ->
                                    actionFeedback = ok to msg
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val modes = listOf(
                        "AUTO" to "Auto (Customer's Choice)",
                        "PICKUP_STATION" to "Pickup Station Batch",
                        "DOORSTEP_DELIVERY" to "Doorstep Delivery Batch"
                    )
                    modes.forEach { (key, label) ->
                        FilterChip(
                            selected = channelModeKey == key,
                            onClick = { channelModeKey = key },
                            label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_monitor_channel_${key.lowercase()}")
                        )
                    }
                }

                val overrideChannel = when (channelModeKey) {
                    "PICKUP_STATION" -> ArrivalPaymentChannel.PICKUP_STATION
                    "DOORSTEP_DELIVERY" -> ArrivalPaymentChannel.DOORSTEP_DELIVERY
                    else -> null
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            viewModel.activateArrivalPaymentByOrderIdOrCustomer(
                                orderIdOrCustomerQuery = activationInput,
                                channelOverride = overrideChannel,
                                actorRole = "ADMIN",
                                doorstepMode = null
                            ) { ok, updatedOrd, _, msg ->
                                actionFeedback = ok to msg
                                if (ok && updatedOrd != null && matchedPreviewBatch == null) {
                                    activationInput = updatedOrd.orderId
                                }
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        },
                        enabled = activationInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = PaystackTeal, contentColor = PaystackNavy),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_monitor_activate_btn")
                    ) {
                        Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Activate Acct + QR/SMS + Card", fontSize = 11.sp, fontWeight = FontWeight.Black)
                    }

                    OutlinedButton(
                        onClick = {
                            viewModel.activateArrivalPaymentByOrderIdOrCustomer(
                                orderIdOrCustomerQuery = activationInput,
                                channelOverride = overrideChannel,
                                actorRole = "ADMIN",
                                doorstepMode = CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK
                            ) { ok, updatedOrd, _, msg ->
                                actionFeedback = ok to msg
                                if (ok && updatedOrd != null && matchedPreviewBatch == null) {
                                    activationInput = updatedOrd.orderId
                                }
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        },
                        enabled = activationInput.isNotBlank(),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_monitor_qr_batch_btn")
                    ) {
                        Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New QR / SMS Batch", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (matchedPreviewOrder != null && matchedPreviewOrder.arrivalSavedCardUnlocked && !matchedPreviewOrder.isCreditAlertConfirmed) {
                    OutlinedButton(
                        onClick = {
                            viewModel.revokeArrivalPaymentActivation(matchedPreviewOrder.orderId) { ok, msg ->
                                actionFeedback = ok to msg
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        },
                        border = BorderStroke(1.dp, Color(0xFFDC2626)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("admin_monitor_lock_btn")
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Lock Saved Card for ${matchedPreviewOrder.orderId}", color = Color(0xFFDC2626), fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                    }
                }

                actionFeedback?.let { (ok, msg) ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (ok) SuccessGreen.copy(alpha = 0.12f) else Color(0xFFDC2626).copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, if (ok) SuccessGreen else Color(0xFFDC2626)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_monitor_feedback_banner")
                    ) {
                        Text(
                            text = msg,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (ok) SuccessGreen else Color(0xFFDC2626),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        } // end monitor_quick_activation_card item

        item(key = "monitor_search_and_filters") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Monitoring Search & Filters
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text("Filter monitored orders by Order ID, Payment Ref, or Delivery Zone") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_monitor_search_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val filters = listOf(
                "ALL" to "All (${nonCancelledOrders.size})",
                "PENDING_ACTIVATION" to "Pending Arrival ($pendingArrivalActivationCount)",
                "ACTIVATED" to "Unlocked / Batch Ready ($unlockedSavedCardCount)",
                "PICKUP_STATION" to "Pickup Station ($pickupOrdersCount)",
                "DOORSTEP_DELIVERY" to "Doorstep ($doorstepOrdersCount)",
                "PAY_NOW_ONLINE" to "Pay Now Online ($totalOnlineOrders)"
            )
            filters.forEach { (key, label) ->
                FilterChip(
                    selected = selectedFilter == key,
                    onClick = { selectedFilter = key },
                    label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("admin_monitor_filter_${key.lowercase()}")
                )
            }
        }
        } // end search + filters Column
        } // end monitor_search_and_filters item

        if (filteredOrders.isEmpty()) {
            item(key = "monitor_orders_empty") {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No customer orders match the selected delivery / payment filter.",
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(streamedOrders, key = { "mon_ord_${it.orderId}" }) { ord ->
                val meta = orderMetaById[ord.orderId]
                val paymentGroup = meta?.first ?: viewModel.resolveOrderPaymentGroup(ord)
                val arrivalChannel = meta?.second ?: viewModel.resolveOrderArrivalChannel(ord)
                val deliveryLabel = meta?.third ?: viewModel.resolveOrderDeliveryMethodLabel(ord)
                val podAcct = podAccounts[ord.orderId]
                val acctNum = ord.virtualAccountNumber.ifBlank { podAcct?.accountNumber.orEmpty() }
                val bankName = ord.virtualBankName.ifBlank { podAcct?.bankName.orEmpty() }
                val qrOrLink = ord.doorstepPaymentUrl.ifBlank { ord.doorstepQrPayload.ifBlank { podAcct?.authorizationUrl.orEmpty() } }
                val revealCustomerName = ord.arrivalPaymentActivated ||
                    ord.isCreditAlertConfirmed ||
                    matchedPreviewOrder?.orderId == ord.orderId
                val arrivalEstimate = remember(ord.orderId, ord.sourcingOrigin, ord.itemsSummary, ord.createdAt, catalogProducts) {
                    runCatching { OrderArrivalEstimator.resolveArrivalEstimate(ord, catalogProducts) }.getOrNull()
                }

                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.2.dp,
                        when {
                            ord.isCreditAlertConfirmed -> SuccessGreen.copy(alpha = 0.55f)
                            ord.arrivalPaymentActivated -> PaystackTeal.copy(alpha = 0.65f)
                            paymentGroup == CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL -> AccentGold.copy(alpha = 0.6f)
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_monitor_order_card_${ord.orderId}")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (revealCustomerName) {
                                        "${ord.orderId} • ${ord.customerName}"
                                    } else {
                                        "${ord.orderId} • Customer locked (Input Order ID to reveal)"
                                    },
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (revealCustomerName) {
                                        "${ord.customerPhone} • ${viewModel.formatYmdHm(ord.createdAt)}"
                                    } else {
                                        viewModel.formatYmdHm(ord.createdAt)
                                    },
                                    fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = nairaFormat.format(ord.totalAmount),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                color = PaystackTeal
                            )
                        }

                        // Chosen Delivery & Payment Method Badges
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MonitorPill(
                                text = "Delivery: $deliveryLabel",
                                color = if (arrivalChannel == ArrivalPaymentChannel.PICKUP_STATION) CyberCyan else SuccessGreen
                            )
                            MonitorPill(
                                text = "Payment: ${paymentGroup.title}",
                                color = if (paymentGroup == CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL) AccentGold else PaystackTeal
                            )
                            MonitorPill(
                                text = if (ord.isCreditAlertConfirmed) {
                                    "Settled (${ord.cashlessState.label})"
                                } else if (paymentGroup == CheckoutPaymentGroup.PAY_NOW_ONLINE) {
                                    "1-Click Card: Online"
                                } else if (ord.arrivalSavedCardUnlocked) {
                                    "1-Click Card: UNLOCKED (Batch #${ord.arrivalActivationBatchCount.coerceAtLeast(1)})"
                                } else {
                                    "1-Click Card: LOCKED UNTIL ARRIVAL"
                                },
                                color = when {
                                    ord.isCreditAlertConfirmed -> SuccessGreen
                                    ord.arrivalSavedCardUnlocked -> SuccessGreen
                                    paymentGroup == CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL -> Color(0xFFDC2626)
                                    else -> CyberCyan
                                }
                            )
                        }

                        Text(
                            text = if (arrivalEstimate != null) {
                                "Channel Mode: ${ord.cashlessPaymentMode.title} • Arrival (${arrivalEstimate.sourcingLabel}): ${arrivalEstimate.formattedDeadlineDate}"
                            } else {
                                "Channel Mode: ${ord.cashlessPaymentMode.title}"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (ord.deliveryAddress.isNotBlank()) {
                            Text(
                                text = "Address / Station: ${ord.deliveryAddress}",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Full Order Info + Product Images on Admin Order Monitor Card
                        OrderItemsWithImagesStrip(
                            order = ord,
                            catalogProducts = catalogProducts,
                            tagPrefix = "admin_monitor_item_${ord.orderId}"
                        )

                        if (acctNum.isNotBlank() || qrOrLink.isNotBlank() || ord.arrivalPaymentActivated) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    if (ord.arrivalPaymentActivated) {
                                        Text(
                                            text = "Batch #${ord.arrivalActivationBatchCount.coerceAtLeast(1)} Activated by ${ord.arrivalActivatedByRole.ifBlank { "STAFF" }} • Ref: ${ord.paymentReference}",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace,
                                            color = PaystackTeal
                                        )
                                    }
                                    if (acctNum.isNotBlank()) {
                                        Text(
                                            text = "1-Time Account: $bankName $acctNum",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (qrOrLink.isNotBlank()) {
                                        Text(
                                            text = "QR / SMS Payload: ${qrOrLink.take(72)}",
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        if (!ord.isCreditAlertConfirmed && ord.cashlessState == CashlessEscrowState.UNPAID) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        activationInput = ord.orderId
                                        viewModel.activateArrivalPaymentByOrderIdOrCustomer(
                                            orderIdOrCustomerQuery = ord.orderId,
                                            channelOverride = arrivalChannel,
                                            actorRole = "ADMIN"
                                        ) { ok, _, _, msg ->
                                            actionFeedback = ok to msg
                                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = PaystackTeal, contentColor = PaystackNavy),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_monitor_activate_${ord.orderId}")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (ord.arrivalPaymentActivated) {
                                            "New Batch #${ord.arrivalActivationBatchCount + 1}"
                                        } else {
                                            "Activate ${arrivalChannel.label}"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        fullScreenInitialOrderId = ord.orderId
                                        showFullScreenActivation = true
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_monitor_fullscreen_${ord.orderId}")
                                ) {
                                    Icon(Icons.Default.Fullscreen, contentDescription = "Open Full-Screen Activation", modifier = Modifier.size(15.dp))
                                }

                                if (ord.arrivalSavedCardUnlocked) {
                                    OutlinedButton(
                                        onClick = {
                                            viewModel.revokeArrivalPaymentActivation(ord.orderId) { ok, msg ->
                                                actionFeedback = ok to msg
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        border = BorderStroke(1.dp, Color(0xFFDC2626)),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("admin_monitor_revoke_${ord.orderId}")
                                    ) {
                                        Icon(Icons.Default.Lock, contentDescription = "Lock Saved Card", tint = Color(0xFFDC2626), modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Lock Card", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFDC2626))
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        viewModel.confirmPaystackWebhookSettlement(
                                            orderId = ord.orderId,
                                            reference = ord.paymentReference,
                                            paidAmountNaira = ord.totalAmount,
                                            channelLabel = "admin_control_room"
                                        ) { ok, otp, msg ->
                                            val text = if (ok) "Escrow Confirmed ($otp) • $msg" else msg
                                            actionFeedback = ok to text
                                            Toast.makeText(context, text, Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_monitor_settle_${ord.orderId}")
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Confirm Settlement", tint = SuccessGreen, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Settle", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = SuccessGreen)
                                }
                            }
                        } else if (ord.isCreditAlertConfirmed) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.Verified, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(15.dp))
                                Text(
                                    text = "Settled & Locked in Escrow (${ord.cashlessState.label})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SuccessGreen
                                )
                            }
                            AdminConfirmationPinVerificationBox(
                                order = ord,
                                viewModel = viewModel,
                                actorRole = "ADMIN",
                                tagPrefix = "admin_card_pin",
                                onFeedback = { ok, msg ->
                                    actionFeedback = ok to msg
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                }
                            )
                        }
                    }
                }
            }
            if (filteredOrders.size > visibleOrderLimit) {
                item(key = "monitor_orders_load_more") {
                    OutlinedButton(
                        onClick = { visibleOrderLimit += 20 },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("admin_monitor_load_more_btn")
                    ) {
                        Text(
                            text = "Load More Orders (${filteredOrders.size - visibleOrderLimit} remaining)",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        } // end monitorViewSection != CENTRALIZED_FOLDERS

        if (monitorViewSection == "UNIFIED") {
            item(key = "unified_centralized_folders") {
                AdminCentralizedCustomerTrackingDashboard(
                    viewModel = viewModel,
                    orders = nonCancelledOrders,
                    unlockedOrderId = matchedPreviewOrder?.orderId.orEmpty()
                )
            }
        }
    }

    if (showFullScreenActivation) {
        FullScreenPaymentActivationDialog(
            viewModel = viewModel,
            initialOrderQuery = fullScreenInitialOrderId,
            actorRole = "ADMIN",
            onDismiss = { showFullScreenActivation = false }
        )
    }
}

@Composable
fun FullScreenPaymentActivationDialog(
    viewModel: MainViewModel,
    initialOrderQuery: String = "",
    initialChannelOverride: ArrivalPaymentChannel? = null,
    actorRole: String = "ADMIN",
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val allOrders by viewModel.allOrders.collectAsState()
    val catalogProducts by viewModel.allProducts.collectAsState()
    val pickupBatches by viewModel.orderPickupBatches.collectAsState()
    val podAccounts by viewModel.podGeneratedAccounts.collectAsState()
    val nairaFormat = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply { maximumFractionDigits = 0 }
    }

    var orderIdInput by rememberSaveable(initialOrderQuery) { mutableStateOf(initialOrderQuery) }
    var channelKey by rememberSaveable(initialChannelOverride) {
        mutableStateOf(
            when (initialChannelOverride) {
                ArrivalPaymentChannel.PICKUP_STATION -> "PICKUP_STATION"
                ArrivalPaymentChannel.DOORSTEP_DELIVERY -> "DOORSTEP_DELIVERY"
                null -> "AUTO"
            }
        )
    }
    var actionFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val matchedOrder = remember(orderIdInput, allOrders, pickupBatches) {
        if (orderIdInput.isBlank()) null else viewModel.findOrderForArrivalActivation(orderIdInput)
    }
    val matchedBatch: OrderPickupBatch? = remember(orderIdInput, pickupBatches) {
        if (orderIdInput.isBlank()) null else viewModel.findBatchForArrivalActivation(orderIdInput)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler { onDismiss() }
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .testTag("fullscreen_payment_activation_page")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Full-screen Top Bar
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    border = BorderStroke(1.dp, PaystackTeal.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("fullscreen_payment_activation_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Close Full-Screen Payment Activation",
                                tint = PaystackTeal
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "PAYMENT ACTIVATION & ORDER PORTAL",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                color = PaystackTeal
                            )
                            Text(
                                text = "Full-Screen Mode • Strict Unique Order ID / Batch ID Only ($actorRole)",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = orderIdInput,
                        onValueChange = { orderIdInput = it },
                        label = { Text("Enter Unique Order ID or Batch ID Only") },
                        placeholder = { Text("e.g. ORD-1234567 or ORD-1234567-B1") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("fullscreen_activation_order_id_input")
                    )

                    if (orderIdInput.isNotBlank() && matchedOrder == null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFDC2626).copy(alpha = 0.12f),
                            border = BorderStroke(1.2.dp, Color(0xFFDC2626)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("fullscreen_activation_rejection_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = Color(0xFFDC2626))
                                Text(
                                    text = "REJECTED: '${orderIdInput.trim()}' is not a valid Unique Order ID or Batch ID. Customer names & other numbers cannot activate payment.",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFDC2626)
                                )
                            }
                        }
                    }

                    if (matchedOrder != null) {
                        val paymentGroup = viewModel.resolveOrderPaymentGroup(matchedOrder)
                        val deliveryLabel = viewModel.resolveOrderDeliveryMethodLabel(matchedOrder)
                        val arrivalEstimate = OrderArrivalEstimator.resolveArrivalEstimate(matchedOrder, catalogProducts)
                        val podAcct = podAccounts[matchedOrder.orderId]
                        val acctNum = matchedOrder.virtualAccountNumber.ifBlank { podAcct?.accountNumber.orEmpty() }
                        val bankName = matchedOrder.virtualBankName.ifBlank { podAcct?.bankName.orEmpty() }

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.3.dp, CyberCyan.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("fullscreen_activation_order_details")
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "CUSTOMER VERIFIED BY ORDER ID",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = CyberCyan
                                )
                                Text(
                                    text = "${matchedOrder.customerName} • ${matchedOrder.customerPhone}",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.testTag("fullscreen_activation_revealed_customer")
                                )
                                Text(
                                    text = "Order: ${matchedOrder.orderId}" +
                                        (if (matchedBatch != null) " • Batch: ${matchedBatch.batchOrderId}" else "") +
                                        " • Payable: ${nairaFormat.format(matchedOrder.totalAmount)}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PaystackTeal
                                )
                                Text(
                                    text = "Delivery: $deliveryLabel • Payment: ${paymentGroup.title} (${matchedOrder.cashlessPaymentMode.title})",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Order Arrival Date (${arrivalEstimate.sourcingLabel}): ${arrivalEstimate.arrivalWindowSummary}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CyberCyan
                                )
                                if (matchedOrder.deliveryAddress.isNotBlank()) {
                                    Text(
                                        text = "Destination: ${matchedOrder.deliveryAddress}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                OrderItemsWithImagesStrip(
                                    order = matchedOrder,
                                    catalogProducts = catalogProducts,
                                    tagPrefix = "fullscreen_order_item_${matchedOrder.orderId}"
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val modes = listOf(
                                        "AUTO" to "Auto (Customer Choice)",
                                        "PICKUP_STATION" to "Pickup Station Batch",
                                        "DOORSTEP_DELIVERY" to "Doorstep Delivery Batch"
                                    )
                                    modes.forEach { (key, label) ->
                                        FilterChip(
                                            selected = channelKey == key,
                                            onClick = { channelKey = key },
                                            label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }

                                val overrideChannel = when (channelKey) {
                                    "PICKUP_STATION" -> ArrivalPaymentChannel.PICKUP_STATION
                                    "DOORSTEP_DELIVERY" -> ArrivalPaymentChannel.DOORSTEP_DELIVERY
                                    else -> null
                                }

                                Button(
                                    onClick = {
                                        viewModel.activateArrivalPaymentByOrderIdOrCustomer(
                                            orderIdOrCustomerQuery = orderIdInput,
                                            channelOverride = overrideChannel,
                                            actorRole = actorRole,
                                            doorstepMode = null
                                        ) { ok, _, _, msg ->
                                            actionFeedback = ok to msg
                                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    enabled = !matchedOrder.isCreditAlertConfirmed && matchedOrder.cashlessState == CashlessEscrowState.UNPAID,
                                    colors = ButtonDefaults.buttonColors(containerColor = PaystackTeal, contentColor = PaystackNavy),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 50.dp)
                                        .testTag("fullscreen_activation_submit_btn")
                                ) {
                                    Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (matchedOrder.arrivalPaymentActivated) {
                                            "Generate New Batch #${matchedOrder.arrivalActivationBatchCount + 1} Account & QR"
                                        } else {
                                            "Activate Payment Account + QR/SMS + Saved Card"
                                        },
                                        fontWeight = FontWeight.Black,
                                        fontSize = 12.sp
                                    )
                                }

                                if (matchedOrder.arrivalPaymentActivated) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = SuccessGreen.copy(alpha = 0.10f),
                                        border = BorderStroke(1.2.dp, SuccessGreen),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("fullscreen_activation_result_portal")
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = "ACTIVATED & AUTO-PASTED IN CUSTOMER ORDER TRACKING",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Black,
                                                color = SuccessGreen
                                            )
                                            Text(
                                                text = "Batch #${matchedOrder.arrivalActivationBatchCount.coerceAtLeast(1)} • Bank: ${bankName.ifBlank { "Paystack-Titan" }} ${acctNum.ifBlank { "(Ref ${matchedOrder.paymentReference})" }}",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = FontFamily.Monospace
                                            )
                                            Text(
                                                text = "Saved Card (1-Click): ${if (matchedOrder.arrivalSavedCardUnlocked) "UNLOCKED" else "LOCKED"} • Channel: ${matchedOrder.chosenDeliveryChannel}",
                                                fontSize = 10.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                AdminConfirmationPinVerificationBox(
                                    order = matchedOrder,
                                    viewModel = viewModel,
                                    actorRole = actorRole,
                                    tagPrefix = "fullscreen_pin",
                                    onFeedback = { ok, msg ->
                                        actionFeedback = ok to msg
                                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    }
                                )
                            }
                        }
                    }

                    actionFeedback?.let { (ok, msg) ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (ok) SuccessGreen.copy(alpha = 0.12f) else Color(0xFFDC2626).copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, if (ok) SuccessGreen else Color(0xFFDC2626)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = msg,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (ok) SuccessGreen else Color(0xFFDC2626),
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderItemsWithImagesStrip(
    order: Order,
    catalogProducts: List<Product>,
    tagPrefix: String
) {
    val items = remember(order.orderId, order.itemsSummary, catalogProducts) {
        runCatching { OrderSlipFormatter.resolveOrderPackagingItems(order, catalogProducts) }.getOrDefault(emptyList())
    }
    if (items.isEmpty()) {
        if (order.itemsSummary.isNotBlank()) {
            Text(
                text = order.itemsSummary,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { pkg ->
            val imgRequest = ProductImageHelper.rememberImageRequest(
                imageUrl = pkg.imageUrl,
                category = pkg.category,
                title = pkg.productTitle,
                highRes = false
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AsyncImage(
                    model = imgRequest,
                    contentDescription = pkg.productTitle,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.Medium,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                        .testTag("${tagPrefix}_image_${pkg.index}")
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${pkg.quantity}x ${pkg.productTitle}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val details = listOf(pkg.brand, pkg.size, pkg.colorName, pkg.lineTotalText)
                        .filter { it.isNotBlank() }
                        .joinToString(" • ")
                    if (details.isNotBlank()) {
                        Text(
                            text = details,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminMonitorKpiTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, fontSize = 16.sp, fontWeight = FontWeight.Black, color = accent)
            Text(label, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun MonitorPill(
    text: String,
    color: Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Text(
            text = text,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Black,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun AdminConfirmationPinVerificationBox(
    order: Order,
    viewModel: MainViewModel,
    actorRole: String,
    onFeedback: (Boolean, String) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "admin_pin"
) {
    val isAwaitingPin = order.isCreditAlertConfirmed &&
        order.cashlessState == CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY
    val isCountdownActive = order.cashlessState == CashlessEscrowState.IN_ESCROW_1HR_INSPECTION ||
        order.cashlessState == CashlessEscrowState.RELEASED
    if (!isAwaitingPin && !isCountdownActive) return

    if (isCountdownActive) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = SuccessGreen.copy(alpha = 0.14f),
            border = BorderStroke(1.2.dp, SuccessGreen),
            modifier = modifier
                .fillMaxWidth()
                .testTag("${tagPrefix}_verified_badge_${order.orderId}")
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Verified,
                    contentDescription = "PIN Verified",
                    tint = SuccessGreen,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (order.cashlessState == CashlessEscrowState.RELEASED) {
                            "4-DIGIT PIN VERIFIED • ESCROW RELEASED"
                        } else {
                            "4-DIGIT PIN SENT TO PAYSTACK • 1-HR ESCROW LOCK & COUNTDOWN ACTIVE"
                        },
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        color = SuccessGreen
                    )
                    Text(
                        text = "Payment confirmation completed via ${order.orderId}.",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    var pinInput by rememberSaveable(order.orderId) { mutableStateOf("") }
    var pinErrorMessage by rememberSaveable(order.orderId) { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = AccentGold.copy(alpha = 0.12f),
        border = BorderStroke(
            width = 1.3.dp,
            color = if (pinErrorMessage.isNotBlank()) Color(0xFFDC2626) else AccentGold
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("${tagPrefix}_verification_box_${order.orderId}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Pin,
                    contentDescription = "4-Digit Confirmation PIN",
                    tint = Color(0xFFB45309),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "4-DIGIT PAYMENT CONFIRMATION PIN (SEND TO PAYSTACK)",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFFB45309)
                )
            }
            Text(
                text = "Paystack confirmed payment and sent a verified 4-digit PIN to the customer's Order Tracking Page. Only that verified PIN will be accepted to resume the 1-hour escrow fund lock & countdown.",
                fontSize = 10.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = {
                        pinInput = it.filter { c -> c.isDigit() }.take(4)
                        if (pinErrorMessage.isNotBlank()) pinErrorMessage = ""
                    },
                    isError = pinErrorMessage.isNotBlank(),
                    label = { Text("4-Digit PIN") },
                    placeholder = { Text("0000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("${tagPrefix}_input_${order.orderId}")
                )
                Button(
                    enabled = pinInput.length == 4 && !isSubmitting,
                    onClick = {
                        isSubmitting = true
                        pinErrorMessage = ""
                        viewModel.submitRiderDeliveryOtp(
                            orderId = order.orderId,
                            otpInput = pinInput,
                            riderId = actorRole
                        ) { ok, msg ->
                            isSubmitting = false
                            if (ok) {
                                pinInput = ""
                                pinErrorMessage = ""
                            } else {
                                pinErrorMessage = if (msg.contains("WRONG NUMBER", ignoreCase = true)) {
                                    msg
                                } else {
                                    "WRONG NUMBER — enter the verified number."
                                }
                            }
                            onFeedback(ok, msg)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = PaystackNavy),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("${tagPrefix}_send_btn_${order.orderId}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send PIN to Paystack",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isSubmitting) "Sending..." else "Send to Paystack",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
            if (pinErrorMessage.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFDC2626).copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, Color(0xFFDC2626)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {}
                        .testTag("${tagPrefix}_error_${order.orderId}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = "Wrong PIN Number",
                            tint = Color(0xFFDC2626),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = pinErrorMessage,
                            color = Color(0xFFDC2626),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }
    }
}
