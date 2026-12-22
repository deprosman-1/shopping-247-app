package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import coil.compose.AsyncImage
import com.example.MainViewModel
import com.example.data.model.ArrivalPaymentChannel
import com.example.data.model.CheckoutPaymentGroup
import com.example.data.model.CustomerDeliveryPaymentFlow
import com.example.data.model.Order
import com.example.data.model.OrderPartnerBadgeInfo
import com.example.data.model.OrderStatus
import com.example.data.model.OrderTrafficEvent
import com.example.data.model.OrderTrafficStage
import com.example.data.model.PickupStationPolicy
import com.example.data.model.Product
import com.example.data.model.ReturnRefundRequest
import com.example.data.model.ReturnRefundStatus
import com.example.data.model.UnfreezeReleaseBasis
import com.example.data.model.formatDayDateTimeSeconds
import com.example.ui.theme.AccentGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.PaystackNavy
import com.example.ui.theme.PaystackTeal
import com.example.ui.theme.SuccessGreen
import com.example.util.OrderSlipFormatter
import com.example.util.ProductImageHelper
import java.text.NumberFormat
import java.util.Locale

private data class CustomerTrackingFolder(
    val folderKey: String,
    val folderTag: String,
    val customerId: String,
    val customerName: String,
    val customerPhone: String,
    val customerEmail: String,
    val primaryAddress: String,
    val ordersOldestToLatest: List<Order>,
    val orderPartnerBadgesById: Map<String, List<OrderPartnerBadgeInfo>>,
    val orderTrafficEventsById: Map<String, List<OrderTrafficEvent>>,
    val isIdentityUnlocked: Boolean,
    val totalVolumeNaira: Double,
    val partnerBadges: List<OrderPartnerBadgeInfo>
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminCentralizedCustomerTrackingDashboard(
    viewModel: MainViewModel,
    orders: List<Order>,
    unlockedOrderId: String = "",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val catalogProducts by viewModel.allProducts.collectAsState()
    val partnerOrganizations by viewModel.partnerOrganizations.collectAsState()
    val trafficEventsMap by viewModel.orderTrafficEventsMap.collectAsState()
    val returnRequests by viewModel.returnRequests.collectAsState()
    val storeProfile by viewModel.storeProfile.collectAsState()
    val storeName = storeProfile.storeName.ifBlank { "Shoppapp" }
    val nairaFormat = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply { maximumFractionDigits = 0 }
    }

    var flowFilter by rememberSaveable { mutableStateOf("ALL") }
    var visibleFolderLimit by remember(flowFilter) { mutableStateOf(15) }
    var actionFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    val expandedFolders = remember { mutableStateMapOf<String, Boolean>() }

    val activeDisputeByOrderId = remember(returnRequests) {
        returnRequests
            .filter { it.status != ReturnRefundStatus.REFUNDED }
            .associateBy { it.orderId }
    }

    val customerFolders = remember(orders, flowFilter, unlockedOrderId, partnerOrganizations, catalogProducts, trafficEventsMap) {
        val activeOrders = orders.filter { it.status != OrderStatus.CANCELLED || it.disputeFlag }
            .distinctBy { it.orderId }
            .filter { ord ->
                when (flowFilter) {
                    "ONLINE_INSTANT" -> viewModel.resolveCustomerDeliveryPaymentFlow(ord) == CustomerDeliveryPaymentFlow.ONLINE_INSTANT_PAYMENT
                    "POA_PICKUP" -> viewModel.resolveCustomerDeliveryPaymentFlow(ord) == CustomerDeliveryPaymentFlow.POA_PICKUP_STATION
                    "POA_DOORSTEP" -> viewModel.resolveCustomerDeliveryPaymentFlow(ord) == CustomerDeliveryPaymentFlow.POA_DOORSTEP_DELIVERY
                    else -> true
                }
            }

        activeOrders
            .groupBy { ord ->
                val rawKey = ord.customerId.ifBlank {
                    ord.customerPhone.ifBlank {
                        ord.customerEmail.ifBlank { ord.customerName.ifBlank { ord.orderId } }
                    }
                }
                rawKey.trim().lowercase(Locale.US)
            }
            .map { (key, custOrders) ->
                // Chronological queueing: Previous -> Latest
                val queued = custOrders.sortedBy { it.createdAt }
                val latestOrd = queued.last()
                val safeTag = key.replace(Regex("[^a-z0-9]"), "_").take(28).ifBlank { "cust" }
                val isUnlocked = queued.any { o ->
                    viewModel.resolveOrderPaymentGroup(o) == CheckoutPaymentGroup.PAY_NOW_ONLINE ||
                        o.arrivalPaymentActivated ||
                        o.isCreditAlertConfirmed ||
                        (unlockedOrderId.isNotBlank() && unlockedOrderId.equals(o.orderId, ignoreCase = true))
                }
                val badgesByOrderId = queued.associate { o ->
                    o.orderId to runCatching { viewModel.resolveOrderPartnerBadges(o) }.getOrDefault(emptyList())
                }
                val eventsByOrderId = queued.associate { o ->
                    o.orderId to runCatching { viewModel.resolveOrderTrafficEvents(o) }.getOrDefault(emptyList())
                }
                val badges = badgesByOrderId.values.flatten().distinctBy { it.partnerId }
                CustomerTrackingFolder(
                    folderKey = key,
                    folderTag = safeTag,
                    customerId = latestOrd.customerId,
                    customerName = latestOrd.customerName.ifBlank { "Customer" },
                    customerPhone = latestOrd.customerPhone,
                    customerEmail = latestOrd.customerEmail,
                    primaryAddress = latestOrd.deliveryAddress,
                    ordersOldestToLatest = queued,
                    orderPartnerBadgesById = badgesByOrderId,
                    orderTrafficEventsById = eventsByOrderId,
                    isIdentityUnlocked = isUnlocked,
                    totalVolumeNaira = queued.sumOf { it.totalAmount },
                    partnerBadges = badges
                )
            }
            .sortedByDescending { it.ordersOldestToLatest.maxOfOrNull { o -> o.createdAt } ?: 0L }
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, CyberCyan.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("centralized_customer_tracking_dashboard")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "CENTRALIZED CUSTOMER ORDER TRAFFIC & FOLDER TRACKER",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        color = CyberCyan
                    )
                    Text(
                        text = "Monitor & control every step per customer folder (queued Previous -> Latest with Day, Date, Hour:Min:Sec), tailored to Online Instant, PoA Pickup Station, and PoA Doorstep Delivery.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CyberCyan.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "${customerFolders.size} Folder(s)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = CyberCyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val flowFilters = listOf(
                    "ALL" to "All Delivery Flows",
                    "ONLINE_INSTANT" to "1. Online Instant Payment",
                    "POA_PICKUP" to "2a. PoA Pickup Station",
                    "POA_DOORSTEP" to "2b. PoA Doorstep Delivery"
                )
                flowFilters.forEach { (key, label) ->
                    FilterChip(
                        selected = flowFilter == key,
                        onClick = { flowFilter = key },
                        label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("central_flow_filter_${key.lowercase()}")
                    )
                }
            }

            actionFeedback?.let { (ok, msg) ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (ok) SuccessGreen.copy(alpha = 0.12f) else Color(0xFFDC2626).copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, if (ok) SuccessGreen else Color(0xFFDC2626)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {}
                        .testTag("central_dashboard_feedback_banner")
                ) {
                    Text(
                        text = msg,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (ok) SuccessGreen else Color(0xFFDC2626),
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (customerFolders.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No customer folders match this flow filter yet.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    val autoExpandUnlocked = customerFolders.size <= 3
                    val streamedFolders = customerFolders.take(visibleFolderLimit)
                    streamedFolders.forEach { folder ->
                        val hasUnlockedOrder = unlockedOrderId.isNotBlank() &&
                            folder.ordersOldestToLatest.any { it.orderId.equals(unlockedOrderId, ignoreCase = true) }
                        // Performance + privacy guard: on larger queues keep folders collapsed by default until tapped or matched by Order ID
                        val defaultOpen = hasUnlockedOrder || (autoExpandUnlocked && folder.isIdentityUnlocked)
                        val isExpanded = expandedFolders[folder.folderKey] ?: defaultOpen
                        val borderColor = if (folder.isIdentityUnlocked) PaystackTeal else AccentGold

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                            ),
                            border = BorderStroke(1.5.dp, borderColor.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("central_customer_folder_${folder.folderTag}")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Clear Expandable Folder Header
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(borderColor.copy(alpha = 0.12f))
                                        .heightIn(min = 52.dp)
                                        .clickable {
                                            expandedFolders[folder.folderKey] = !isExpanded
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                        .testTag("central_customer_folder_toggle_${folder.folderTag}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isExpanded) Icons.Default.FolderOpen else Icons.Default.Folder,
                                            contentDescription = if (isExpanded) "Collapse Customer Folder" else "Expand Customer Folder",
                                            tint = borderColor,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (folder.isIdentityUnlocked) {
                                                    "CUSTOMER FOLDER: ${folder.customerName}"
                                                } else {
                                                    "LOCKED PoA FOLDER • ${folder.ordersOldestToLatest.first().orderId}"
                                                },
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Black,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val metaSub = if (folder.isIdentityUnlocked) {
                                                listOfNotNull(
                                                    folder.customerPhone.takeIf { it.isNotBlank() },
                                                    folder.customerId.takeIf { it.isNotBlank() }?.let { "ID: $it" },
                                                    "${folder.ordersOldestToLatest.size} Order(s) • ${nairaFormat.format(folder.totalVolumeNaira)}"
                                                ).joinToString(" • ")
                                            } else {
                                                "Input Order ID or Activate Payment to reveal profile • ${folder.ordersOldestToLatest.size} Order(s)"
                                            }
                                            Text(
                                                text = metaSub,
                                                fontSize = 10.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surface
                                        ) {
                                            Text(
                                                text = if (isExpanded) "EXPANDED" else "CLOSED",
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Black,
                                                color = borderColor,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = if (isExpanded) "Collapse" else "Expand",
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }

                                // Partner Badges Row on Customer Folder
                                if (folder.partnerBadges.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        folder.partnerBadges.forEach { badge ->
                                            PartnerIdentityChip(
                                                badge = badge,
                                                tag = "central_folder_partner_${folder.folderTag}_${badge.partnerId}"
                                            )
                                        }
                                    }
                                }

                                if (isExpanded) {
                                    folder.ordersOldestToLatest.forEachIndexed { queueIdx, ord ->
                                        val isOrderUnlocked = folder.isIdentityUnlocked ||
                                            ord.arrivalPaymentActivated ||
                                            ord.isCreditAlertConfirmed ||
                                            (unlockedOrderId.isNotBlank() && unlockedOrderId.equals(ord.orderId, ignoreCase = true))

                                        CentralCustomerQueuedOrderCard(
                                            viewModel = viewModel,
                                            order = ord,
                                            queuePosition = queueIdx + 1,
                                            totalInQueue = folder.ordersOldestToLatest.size,
                                            catalogProducts = catalogProducts,
                                            partnerOrganizations = partnerOrganizations,
                                            storeName = storeName,
                                            trafficEvents = folder.orderTrafficEventsById[ord.orderId].orEmpty(),
                                            partnerBadges = folder.orderPartnerBadgesById[ord.orderId].orEmpty(),
                                            activeDisputeReq = activeDisputeByOrderId[ord.orderId],
                                            revealCustomerProfile = isOrderUnlocked,
                                            nairaFormat = nairaFormat,
                                            onActionResult = { ok, msg ->
                                                actionFeedback = ok to msg
                                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (customerFolders.size > visibleFolderLimit) {
                        OutlinedButton(
                            onClick = { visibleFolderLimit += 15 },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("central_folders_load_more_btn")
                        ) {
                            Text(
                                text = "Load More Customer Folders (${customerFolders.size - visibleFolderLimit} remaining)",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CentralCustomerQueuedOrderCard(
    viewModel: MainViewModel,
    order: Order,
    queuePosition: Int,
    totalInQueue: Int,
    catalogProducts: List<Product>,
    partnerOrganizations: List<com.example.data.model.PartnerOrganization>,
    storeName: String,
    trafficEvents: List<OrderTrafficEvent>,
    partnerBadges: List<OrderPartnerBadgeInfo>,
    activeDisputeReq: ReturnRefundRequest?,
    revealCustomerProfile: Boolean,
    nairaFormat: NumberFormat,
    onActionResult: (Boolean, String) -> Unit
) {
    val flow = remember(order.orderId, order.paymentMethod, order.cashlessPaymentMode, order.chosenPaymentGroup, order.chosenDeliveryChannel) {
        viewModel.resolveCustomerDeliveryPaymentFlow(order)
    }
    val arrivalChannel = remember(order.orderId, order.chosenDeliveryChannel, order.deliveryAddress) {
        viewModel.resolveOrderArrivalChannel(order)
    }
    val isOnlinePickupStation = flow == CustomerDeliveryPaymentFlow.ONLINE_INSTANT_PAYMENT &&
        arrivalChannel == ArrivalPaymentChannel.PICKUP_STATION
    val stages = remember(flow, isOnlinePickupStation) {
        OrderTrafficStage.stagesForFlow(flow, isOnlinePickupStation)
    }
    val eventsByStage = remember(trafficEvents) {
        trafficEvents.associateBy { it.stage }
    }
    val latestProcessedMillis = remember(trafficEvents, order.createdAt) {
        trafficEvents.maxOfOrNull { it.timestampMillis } ?: order.createdAt
    }

    var pinBoxInput by rememberSaveable(order.orderId) { mutableStateOf("") }
    var pinBoxError by rememberSaveable(order.orderId) { mutableStateOf("") }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("central_queued_order_card_${order.orderId}")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Queue Header (Previous -> Latest with Date, Day, Hour:Minute:Seconds)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = CyberCyan.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "QUEUE #$queuePosition of $totalInQueue (Prev -> Latest)",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black,
                                color = CyberCyan,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = order.orderId,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                        Text(
                            text = "Received: ${formatDayDateTimeSeconds(order.createdAt)}",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "Last Processed: ${formatDayDateTimeSeconds(latestProcessedMillis)}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = PaystackTeal
                    )
                }
                Text(
                    text = nairaFormat.format(order.totalAmount),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    color = PaystackTeal
                )
            }

            // Flow + Partner Badges Row
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = when (flow) {
                        CustomerDeliveryPaymentFlow.ONLINE_INSTANT_PAYMENT -> PaystackTeal.copy(alpha = 0.14f)
                        CustomerDeliveryPaymentFlow.POA_PICKUP_STATION -> CyberCyan.copy(alpha = 0.14f)
                        CustomerDeliveryPaymentFlow.POA_DOORSTEP_DELIVERY -> AccentGold.copy(alpha = 0.16f)
                    },
                    border = BorderStroke(
                        1.dp,
                        when (flow) {
                            CustomerDeliveryPaymentFlow.ONLINE_INSTANT_PAYMENT -> PaystackTeal.copy(alpha = 0.5f)
                            CustomerDeliveryPaymentFlow.POA_PICKUP_STATION -> CyberCyan.copy(alpha = 0.5f)
                            CustomerDeliveryPaymentFlow.POA_DOORSTEP_DELIVERY -> AccentGold.copy(alpha = 0.5f)
                        }
                    ),
                    modifier = Modifier.testTag("central_flow_badge_${order.orderId}")
                ) {
                    Text(
                        text = flow.title,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = when (flow) {
                            CustomerDeliveryPaymentFlow.ONLINE_INSTANT_PAYMENT -> PaystackTeal
                            CustomerDeliveryPaymentFlow.POA_PICKUP_STATION -> CyberCyan
                            CustomerDeliveryPaymentFlow.POA_DOORSTEP_DELIVERY -> Color(0xFFB45309)
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                partnerBadges.forEach { badge ->
                    PartnerIdentityChip(
                        badge = badge,
                        tag = "central_partner_badge_${order.orderId}_${badge.partnerId}"
                    )
                }
            }

            // Partner MOU Split Notice per order (visible to Admin & Partners for every customer order)
            val nonOfficialPartnerBadges = remember(partnerBadges) {
                partnerBadges.filter { !it.isOfficialStorefront }
            }
            if (order.partnerSplits.isNotEmpty() || nonOfficialPartnerBadges.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AccentGold.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("central_order_partner_mou_split_${order.orderId}")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (order.partnerSplits.isNotEmpty()) {
                            order.partnerSplits.forEach { split ->
                                val resolvedName = split.partnerName.ifBlank {
                                    partnerOrganizations.firstOrNull { it.id == split.partnerId }?.businessName
                                        ?: nonOfficialPartnerBadges.firstOrNull { it.partnerId == split.partnerId }?.businessName
                                        ?: "Partner"
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Partner MOU Split ($resolvedName)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        color = AccentGold
                                    )
                                    Text(
                                        text = "$storeName: ${nairaFormat.format(split.adminCommissionAmount)} • Partner Net: ${nairaFormat.format(split.partnerNetAmount)}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        } else {
                            nonOfficialPartnerBadges.forEach { badge ->
                                val org = partnerOrganizations.firstOrNull { it.id == badge.partnerId }
                                val partnerName = org?.businessName?.ifBlank { badge.businessName } ?: badge.businessName.ifBlank { "Partner" }
                                val commPct = org?.stipulatedCommissionPercent?.coerceIn(0.0, 95.0)
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Partner MOU Split ($partnerName)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        color = AccentGold
                                    )
                                    if (commPct != null) {
                                        val shareAmt = order.totalAmount * (commPct / 100.0)
                                        val partnerNet = (order.totalAmount - shareAmt).coerceAtLeast(0.0)
                                        Text(
                                            text = "$storeName (${commPct.toInt()}%): ${nairaFormat.format(shareAmt)} • Partner Net: ${nairaFormat.format(partnerNet)}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    } else {
                                        Text(
                                            text = "$storeName & Partner MOU revenue split applies to this order.",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            // Customer Profile & Order Details alongside Traffic Action Buttons
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isWide = maxWidth >= 680.dp
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        CentralProfileAndOrderDetailsPane(
                            order = order,
                            catalogProducts = catalogProducts,
                            revealCustomerProfile = revealCustomerProfile,
                            trafficEvents = trafficEvents,
                            nairaFormat = nairaFormat,
                            modifier = Modifier.weight(0.43f)
                        )
                        CentralTrafficStepButtonsPane(
                            viewModel = viewModel,
                            order = order,
                            flow = flow,
                            stages = stages,
                            eventsByStage = eventsByStage,
                            activeDisputeReq = activeDisputeReq,
                            pinBoxInput = pinBoxInput,
                            onPinBoxChange = {
                                pinBoxInput = it.filter { c -> c.isDigit() }.take(4)
                                if (pinBoxError.isNotBlank()) pinBoxError = ""
                            },
                            pinBoxError = pinBoxError,
                            onPinBoxError = { pinBoxError = it },
                            onClearPinInput = { pinBoxInput = "" },
                            onActionResult = onActionResult,
                            modifier = Modifier.weight(0.57f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CentralProfileAndOrderDetailsPane(
                            order = order,
                            catalogProducts = catalogProducts,
                            revealCustomerProfile = revealCustomerProfile,
                            trafficEvents = trafficEvents,
                            nairaFormat = nairaFormat,
                            modifier = Modifier.fillMaxWidth()
                        )
                        CentralTrafficStepButtonsPane(
                            viewModel = viewModel,
                            order = order,
                            flow = flow,
                            stages = stages,
                            eventsByStage = eventsByStage,
                            activeDisputeReq = activeDisputeReq,
                            pinBoxInput = pinBoxInput,
                            onPinBoxChange = {
                                pinBoxInput = it.filter { c -> c.isDigit() }.take(4)
                                if (pinBoxError.isNotBlank()) pinBoxError = ""
                            },
                            pinBoxError = pinBoxError,
                            onPinBoxError = { pinBoxError = it },
                            onClearPinInput = { pinBoxInput = "" },
                            onActionResult = onActionResult,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CentralProfileAndOrderDetailsPane(
    order: Order,
    catalogProducts: List<Product>,
    revealCustomerProfile: Boolean,
    trafficEvents: List<OrderTrafficEvent>,
    nairaFormat: NumberFormat,
    modifier: Modifier = Modifier
) {
    val items = remember(order.orderId, order.itemsSummary, catalogProducts) {
        runCatching { OrderSlipFormatter.resolveOrderPackagingItems(order, catalogProducts) }.getOrDefault(emptyList())
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = modifier.testTag("central_order_profile_pane_${order.orderId}")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Person, contentDescription = "Customer Profile", tint = CyberCyan, modifier = Modifier.size(16.dp))
                Text(
                    text = "CUSTOMER PROFILE & ORDER DETAILS",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Black,
                    color = CyberCyan
                )
            }
            if (revealCustomerProfile) {
                Text(
                    text = "Name: ${order.customerName.ifBlank { "Customer" }}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black
                )
                if (order.customerId.isNotBlank()) {
                    Text(
                        text = "Customer ID: ${order.customerId}",
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (order.customerPhone.isNotBlank()) {
                    Text(
                        text = "Phone: ${order.customerPhone}",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (order.customerEmail.isNotBlank()) {
                    Text(
                        text = "Email: ${order.customerEmail}",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Text(
                    text = "Profile Locked • Enter Order ID (${order.orderId}) or Activate Payment",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = AccentGold
                )
            }

            if (order.deliveryAddress.isNotBlank()) {
                Text(
                    text = "Delivery Address / Station: ${order.deliveryAddress}",
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "Order Total: ${nairaFormat.format(order.totalAmount)} • Escrow: ${order.escrowStatus.label}",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = PaystackTeal
            )
            Text(
                text = "Cashless State: ${order.cashlessState.label}",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            Text(
                text = "ORDER ITEMS",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (items.isNotEmpty()) {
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
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${pkg.quantity}x ${pkg.productTitle}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val lineMeta = listOf(pkg.brand, pkg.size, pkg.colorName, pkg.lineTotalText)
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")
                            if (lineMeta.isNotBlank()) {
                                Text(
                                    text = lineMeta,
                                    fontSize = 9.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            } else if (order.itemsSummary.isNotBlank()) {
                Text(
                    text = order.itemsSummary,
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (trafficEvents.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                Text(
                    text = "PROCESSED LOG (PREVIOUS -> LATEST)",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Black,
                    color = CyberCyan
                )
                trafficEvents.forEach { ev ->
                    Text(
                        text = "• ${ev.stage.shortLabel}: ${formatDayDateTimeSeconds(ev.timestampMillis)}",
                        fontSize = 9.5.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CentralTrafficStepButtonsPane(
    viewModel: MainViewModel,
    order: Order,
    flow: CustomerDeliveryPaymentFlow,
    stages: List<OrderTrafficStage>,
    eventsByStage: Map<OrderTrafficStage, OrderTrafficEvent>,
    activeDisputeReq: ReturnRefundRequest?,
    pinBoxInput: String,
    onPinBoxChange: (String) -> Unit,
    pinBoxError: String,
    onPinBoxError: (String) -> Unit,
    onClearPinInput: () -> Unit,
    onActionResult: (Boolean, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val transitStages = remember(stages) { stages.filter { it.sectionLabel == "TRANSIT" } }
    val paymentPinEscrowStages = remember(stages) {
        stages.filter {
            it.sectionLabel == "PAYMENT" ||
                it.sectionLabel == "PIN" ||
                it.sectionLabel == "DELIVERY" ||
                it == OrderTrafficStage.ESCROW_LOCKED
        }
    }
    val releaseDisputeStages = remember(stages) {
        stages.filter {
            it == OrderTrafficStage.ESCROW_RELEASED_CUSTOMER ||
                it == OrderTrafficStage.ESCROW_RELEASED_ADMIN ||
                it == OrderTrafficStage.ESCROW_RELEASED_PAYSTACK ||
                it == OrderTrafficStage.DISPUTE_REPORTED_REFUND ||
                it == OrderTrafficStage.ESCROW_FROZEN ||
                it == OrderTrafficStage.DISPUTE_SETTLED
        }
    }

    Column(
        modifier = modifier.testTag("central_traffic_controls_pane_${order.orderId}"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Section 1: Transit & Logistics Step Buttons
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.LocalShipping, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
            Text(
                text = "LOGISTICS & TRANSIT CONTROLS (${flow.shortBadge})",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Black,
                color = CyberCyan
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            transitStages.forEach { stage ->
                StageControlButton(
                    orderId = order.orderId,
                    stage = stage,
                    recordedEvent = eventsByStage[stage],
                    accentColor = CyberCyan,
                    onClick = {
                        viewModel.advanceOrderTrafficStage(
                            orderId = order.orderId,
                            stage = stage,
                            actorRole = "ADMIN"
                        ) { ok, msg -> onActionResult(ok, msg) }
                    }
                )
            }
        }

        // Section 2: Payment Activation -> Paystack 4-Digit PIN -> Customer Release PIN -> Paystack -> Escrow Locked
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.Pin, contentDescription = null, tint = PaystackTeal, modifier = Modifier.size(16.dp))
            Text(
                text = "PAYMENT ACTIVATION, VERIFIED 4-DIGIT PIN & ESCROW LOCK",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Black,
                color = PaystackTeal
            )
        }

        // Strict Verified Paystack 4-Digit PIN Entry Box
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = AccentGold.copy(alpha = 0.10f),
            border = BorderStroke(1.dp, if (pinBoxError.isNotBlank()) Color(0xFFDC2626) else AccentGold.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Only the Paystack-verified 4-digit PIN issued to the customer is accepted when Staff/Rider enters it below to lock escrow.",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = pinBoxInput,
                        onValueChange = onPinBoxChange,
                        label = { Text("Verified 4-Digit PIN") },
                        placeholder = { Text("0000") },
                        isError = pinBoxError.isNotBlank(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("central_pin_input_${order.orderId}")
                    )
                    Button(
                        enabled = pinBoxInput.length == 4,
                        onClick = {
                            viewModel.advanceOrderTrafficStage(
                                orderId = order.orderId,
                                stage = OrderTrafficStage.PIN_SENT_TO_PAYSTACK,
                                actorRole = "ADMIN",
                                pinInput = pinBoxInput
                            ) { ok, msg ->
                                if (ok) {
                                    onClearPinInput()
                                    onPinBoxError("")
                                } else {
                                    onPinBoxError(
                                        if (msg.contains("WRONG NUMBER", ignoreCase = true)) msg
                                        else "WRONG NUMBER — enter the verified number."
                                    )
                                }
                                onActionResult(ok, msg)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = PaystackNavy),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 50.dp)
                            .testTag("central_pin_send_btn_${order.orderId}")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send PIN to Paystack", modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Send PIN to Paystack", fontSize = 10.5.sp, fontWeight = FontWeight.Black)
                    }
                }
                if (pinBoxError.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFDC2626).copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, Color(0xFFDC2626)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {}
                            .testTag("central_pin_error_${order.orderId}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = "Wrong PIN", tint = Color(0xFFDC2626), modifier = Modifier.size(15.dp))
                            Text(
                                text = pinBoxError,
                                color = Color(0xFFDC2626),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            paymentPinEscrowStages.forEach { stage ->
                val accent = when (stage) {
                    OrderTrafficStage.ESCROW_LOCKED,
                    OrderTrafficStage.DELIVERED_PIN_CONFIRMED -> SuccessGreen
                    OrderTrafficStage.PAYMENT_ACTIVATION,
                    OrderTrafficStage.PAYSTACK_RELEASE_PIN -> PaystackTeal
                    else -> Color(0xFFB45309)
                }
                StageControlButton(
                    orderId = order.orderId,
                    stage = stage,
                    recordedEvent = eventsByStage[stage],
                    accentColor = accent,
                    onClick = {
                        viewModel.advanceOrderTrafficStage(
                            orderId = order.orderId,
                            stage = stage,
                            actorRole = "ADMIN",
                            pinInput = pinBoxInput
                        ) { ok, msg ->
                            if (stage.sectionLabel == "PIN" || stage == OrderTrafficStage.DELIVERED_PIN_CONFIRMED) {
                                if (ok) {
                                    onClearPinInput()
                                    onPinBoxError("")
                                } else if (msg.contains("WRONG NUMBER", ignoreCase = true)) {
                                    onPinBoxError(msg)
                                }
                            }
                            onActionResult(ok, msg)
                        }
                    }
                )
            }
        }

        // Section 3: Escrow Release (Customer / Admin / Paystack) & Dispute Reported / Frozen / Settled
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.Gavel, contentDescription = null, tint = Color(0xFF7C3AED), modifier = Modifier.size(16.dp))
            Text(
                text = "ESCROW RELEASE & DISPUTE SETTLEMENT CONTROLS",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Black,
                color = Color(0xFF7C3AED)
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            releaseDisputeStages.forEach { stage ->
                val accent = when (stage) {
                    OrderTrafficStage.DISPUTE_REPORTED_REFUND,
                    OrderTrafficStage.ESCROW_FROZEN -> Color(0xFFDC2626)
                    OrderTrafficStage.DISPUTE_SETTLED -> CyberCyan
                    else -> SuccessGreen
                }
                StageControlButton(
                    orderId = order.orderId,
                    stage = stage,
                    recordedEvent = eventsByStage[stage],
                    accentColor = accent,
                    onClick = {
                        viewModel.advanceOrderTrafficStage(
                            orderId = order.orderId,
                            stage = stage,
                            actorRole = "ADMIN"
                        ) { ok, msg -> onActionResult(ok, msg) }
                    }
                )
            }
        }

        // Section 4: Admin Policy-Breach Decline -> UNFREEZE/RELEASE + Live Paystack 4-Digit Confirmation PIN
        val isDisputedOrFrozen = activeDisputeReq != null ||
            order.disputeFlag ||
            order.escrowStatus == com.example.data.model.EscrowStatus.DISPUTED ||
            order.cashlessState == com.example.data.model.CashlessEscrowState.DISPUTED_HOLD
        var selectedBreachBasis by remember(order.orderId) {
            mutableStateOf<UnfreezeReleaseBasis?>(null)
        }
        var adminUnfreezeNote by remember(order.orderId) { mutableStateOf("") }
        var issuedAdminPin by remember(order.orderId, activeDisputeReq?.unfreezePinIssued) {
            mutableStateOf(
                if (activeDisputeReq?.unfreezeRequestedBy == "ADMIN") activeDisputeReq.unfreezePinIssued else ""
            )
        }
        var adminPinInput by remember(order.orderId) { mutableStateOf("") }
        var adminUnfreezeError by remember(order.orderId) { mutableStateOf("") }
        val isAlreadyUnfrozenAndReleased = activeDisputeReq?.status == ReturnRefundStatus.DECLINED &&
            (activeDisputeReq.unfreezePinConfirmedAt > 0L || order.escrowStatus == com.example.data.model.EscrowStatus.RELEASED)

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF7C3AED).copy(alpha = 0.08f),
            border = BorderStroke(1.dp, Color(0xFF7C3AED).copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("central_admin_unfreeze_panel_${order.orderId}")
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.LockOpen, contentDescription = null, tint = Color(0xFF7C3AED), modifier = Modifier.size(16.dp))
                    Text(
                        text = "ADMIN DECLINE & UNFREEZE/RELEASE (POLICY BREACH / SECTION b ONLY)",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF7C3AED)
                    )
                }
                Text(
                    text = PickupStationPolicy.RETURN_POLICY_ENFORCEMENT_MANDATE,
                    fontSize = 9.2.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    UnfreezeReleaseBasis.entries.forEach { basis ->
                        val selected = selectedBreachBasis == basis
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedBreachBasis = if (selected) null else basis
                                adminUnfreezeError = ""
                            },
                            label = { Text(basis.code, fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("central_breach_chip_${order.orderId}_${basis.name}")
                        )
                    }
                }
                selectedBreachBasis?.let { basis ->
                    Text(
                        text = basis.label,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CyberCyan
                    )
                }

                OutlinedTextField(
                    value = adminUnfreezeNote,
                    onValueChange = { adminUnfreezeNote = it },
                    label = { Text("Admin Verification Finding (Damage / Wrong Usage / >24h)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("central_unfreeze_note_${order.orderId}")
                )

                Button(
                    enabled = isDisputedOrFrozen && !isAlreadyUnfrozenAndReleased,
                    onClick = {
                        viewModel.requestAdminDeclineUnfreezePin(
                            orderId = order.orderId,
                            breachBasis = selectedBreachBasis,
                            adminNote = adminUnfreezeNote
                        ) { ok, pin, msg ->
                            if (ok) {
                                issuedAdminPin = pin
                                adminUnfreezeError = ""
                            } else {
                                adminUnfreezeError = msg
                            }
                            onActionResult(ok, msg)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF7C3AED),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("central_unfreeze_release_btn_${order.orderId}")
                ) {
                    Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("UNFREEZE/RELEASE", fontSize = 11.5.sp, fontWeight = FontWeight.Black)
                }

                if (issuedAdminPin.length == 4 && !isAlreadyUnfrozenAndReleased) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = PaystackTeal.copy(alpha = 0.14f),
                        border = BorderStroke(1.2.dp, PaystackTeal),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Paystack 4-Digit UNFREEZE/RELEASE Confirmation PIN: $issuedAdminPin",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                color = PaystackTeal,
                                modifier = Modifier.testTag("central_unfreeze_pin_display_${order.orderId}")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = adminPinInput,
                                    onValueChange = {
                                        adminPinInput = it.filter { c -> c.isDigit() }.take(4)
                                        if (adminUnfreezeError.isNotBlank()) adminUnfreezeError = ""
                                    },
                                    label = { Text("Admin Unfreeze PIN") },
                                    placeholder = { Text(issuedAdminPin) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("central_unfreeze_pin_input_${order.orderId}")
                                )
                                Button(
                                    enabled = issuedAdminPin.length == 4 && adminPinInput.length == 4,
                                    onClick = {
                                        viewModel.confirmAdminUnfreezePinWithPaystack(
                                            orderId = order.orderId,
                                            pinInput = adminPinInput
                                        ) { ok, msg ->
                                            if (ok) {
                                                adminPinInput = ""
                                                adminUnfreezeError = ""
                                            } else {
                                                adminUnfreezeError = msg
                                            }
                                            onActionResult(ok, msg)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SuccessGreen,
                                        contentColor = PaystackNavy
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 50.dp)
                                        .testTag("central_unfreeze_pin_send_btn_${order.orderId}")
                                ) {
                                    Text("Send PIN ($issuedAdminPin)", fontSize = 10.5.sp, fontWeight = FontWeight.Black)
                                }
                            }
                        }
                    }
                }

                if (isAlreadyUnfrozenAndReleased) {
                    Text(
                        text = "✓ Unfreeze/Release Settled (${activeDisputeReq?.unfreezePayoutRef.orEmpty()}) — Shoppapp/Partner split completed.",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        color = SuccessGreen,
                        modifier = Modifier.testTag("central_unfreeze_settled_${order.orderId}")
                    )
                }

                if (adminUnfreezeError.isNotBlank()) {
                    Text(
                        text = adminUnfreezeError,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFFDC2626),
                        modifier = Modifier.testTag("central_unfreeze_pin_error_${order.orderId}")
                    )
                }
            }
        }
    }
}

@Composable
private fun StageControlButton(
    orderId: String,
    stage: OrderTrafficStage,
    recordedEvent: OrderTrafficEvent?,
    accentColor: Color,
    onClick: () -> Unit
) {
    val isDone = recordedEvent != null
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (isDone) 1.5.dp else 1.dp,
            color = if (isDone) accentColor else accentColor.copy(alpha = 0.5f)
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (isDone) accentColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
            contentColor = if (isDone) accentColor else MaterialTheme.colorScheme.onSurface
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("central_stage_btn_${orderId}_${stage.name}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isDone) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Stage Completed",
                        tint = accentColor,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = stage.title,
                    fontSize = 10.sp,
                    fontWeight = if (isDone) FontWeight.Black else FontWeight.Bold,
                    color = if (isDone) accentColor else MaterialTheme.colorScheme.onSurface
                )
            }
            if (recordedEvent != null) {
                Text(
                    text = formatDayDateTimeSeconds(recordedEvent.timestampMillis),
                    fontSize = 8.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PartnerIdentityChip(
    badge: OrderPartnerBadgeInfo,
    tag: String
) {
    val chipColor = if (badge.isOfficialStorefront) PaystackTeal else Color(0xFF7C3AED)
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = chipColor.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, chipColor.copy(alpha = 0.5f)),
        modifier = Modifier
            .semantics(mergeDescendants = true) {}
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Badge,
                contentDescription = "Partner Badge",
                tint = chipColor,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = "${badge.badgeIcon} ${badge.badgeLabel} • ${badge.businessName}",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Black,
                color = chipColor
            )
        }
    }
}
