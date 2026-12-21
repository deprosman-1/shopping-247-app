package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AssignmentReturn
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Sync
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.MainViewModel
import com.example.OrderTrackingFilter
import com.example.data.model.CashlessEscrowState
import com.example.data.model.CashlessPaymentMode
import com.example.data.model.CheckoutPaymentGroup
import com.example.data.model.CreditVerificationStatus
import com.example.data.model.EscrowStatus
import com.example.data.model.Order
import com.example.data.model.OrderArrivalEstimator
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.StatusUpdate
import com.example.data.model.OrderPickupBatch
import com.example.data.model.PickupStationPolicy
import com.example.data.model.Product
import com.example.data.model.ReturnRefundRequest
import com.example.data.model.StoreProfileConfig
import com.example.data.remote.PaystackOneTimeAccountResult
import com.example.ui.components.CustomerActivePickupBatchesSection
import com.example.ui.components.CustomerDeliveryOtpBanner
import com.example.ui.components.DoorstepCashlessPaymentSheet
import com.example.ui.components.OneHourInspectionCountdownCard
import com.example.ui.components.OrderOneHourActionWindowCard
import com.example.ui.components.OrderProgressStepper
import com.example.ui.components.PickupStationConditionsAndReturnPolicyCard
import com.example.ui.components.RequestRefundClaimDialog
import com.example.ui.components.SynchronizedDisputeResolutionPanel
import com.example.ui.theme.AccentGold
import com.example.ui.theme.CodOrange
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.MoniepointBlue
import com.example.ui.theme.OPayGreen
import com.example.ui.theme.PalmPayPurple
import com.example.ui.theme.PaystackTeal
import com.example.ui.theme.PosPurple
import com.example.ui.theme.SuccessGreen
import com.example.util.OrderSlipFormatter
import com.example.util.ProductImageHelper
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CustomerOrderTrackingPage(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val trackingState by viewModel.orderTrackingState.collectAsState()
    val scopedOrders by viewModel.customerScopedOrders.collectAsState()
    val isSupabaseConnected by viewModel.isSupabaseConnected.collectAsState()
    val orderPickupBatches by viewModel.orderPickupBatches.collectAsState()
    val pickupLateFeeNaira by viewModel.pickupLateFeeNaira.collectAsState()
    val currentCustomer by viewModel.currentCustomer.collectAsState()
    val catalogProducts by viewModel.allProducts.collectAsState()
    val podGeneratedAccounts by viewModel.podGeneratedAccounts.collectAsState()
    val savedPaymentCards by viewModel.savedPaymentCards.collectAsState()
    val storeProfile by viewModel.storeProfile.collectAsState()
    val allReturnRequests by viewModel.returnRequests.collectAsState()
    val scopedPickupBatches = remember(orderPickupBatches, scopedOrders, currentCustomer?.id) {
        val scopedIds = scopedOrders.map { it.orderId }.toSet()
        if (scopedIds.isNotEmpty()) {
            orderPickupBatches.filter { it.parentOrderId in scopedIds }
        } else if (currentCustomer == null) {
            orderPickupBatches
        } else {
            emptyList()
        }
    }
    val customerDisputes = remember(allReturnRequests, scopedOrders, currentCustomer?.id) {
        val cid = currentCustomer?.id.orEmpty()
        val orderIds = scopedOrders.map { it.orderId }.toSet()
        allReturnRequests.filter { req ->
            req.orderId in orderIds || (cid.isNotBlank() && req.customerId == cid)
        }
    }

    val trafficEventsMap by viewModel.orderTrafficEventsMap.collectAsState()
    val partnerOrgs by viewModel.partnerOrganizations.collectAsState()
    val allTrafficEventsByOrder = remember(scopedOrders, trafficEventsMap, catalogProducts, partnerOrgs) {
        scopedOrders.associate { ord ->
            ord.orderId to viewModel.resolveOrderTrafficEvents(ord)
        }
    }
    val allPartnerBadgesByOrder = remember(scopedOrders, catalogProducts, partnerOrgs) {
        scopedOrders.associate { ord ->
            ord.orderId to viewModel.resolveOrderPartnerBadges(ord)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.evaluatePickupStationCountdownsNow()
        if (!trackingState.hasActiveSearch) {
            viewModel.refreshCustomerOrderTracking()
        }
    }

    var activeDoorstepPortalSession by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var refundClaimOrderTarget by remember { mutableStateOf<Order?>(null) }

    CustomerOrderTrackingContent(
        trackingState = trackingState,
        scopedOrders = scopedOrders,
        isSupabaseConnected = isSupabaseConnected,
        onQueryChange = { viewModel.updateOrderTrackingQuery(it) },
        onSearch = { viewModel.searchAndTrackOrderFromSupabase() },
        onClearSearch = { viewModel.clearOrderTrackingSearch() },
        onSelectFilter = { viewModel.setOrderTrackingFilter(it) },
        onRefreshAll = {
            if (trackingState.hasActiveSearch) {
                viewModel.searchAndTrackOrderFromSupabase()
            } else {
                viewModel.refreshCustomerOrderTracking()
            }
        },
        onRefreshOrder = { orderId ->
            viewModel.refreshSingleOrderTracking(orderId) { _, msg ->
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        },
        onViewReceipt = { viewModel.showReceipt(it) },
        onBrowseStore = { viewModel.navigateToHome() },
        onVerifyReleaseEarly = { orderId ->
            viewModel.verifyProductAndReleaseEscrowEarly(orderId) { _, msg ->
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        },
        onFreezeDisputeWithPhoto = { orderId, category, reason, photoUri ->
            viewModel.freezeEscrowDisputeWithinOneHour(
                orderId = orderId,
                faultCategory = category,
                reason = reason,
                photoUri = photoUri
            ) { _, msg ->
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        },
        onGenerateDoorstepChannel = { orderId, mode ->
            viewModel.generateDoorstepPaystackPayment(orderId, mode) { _, _, msg ->
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        },
        onCheckPaymentStatus = { orderId, ref ->
            if (ref.isNotBlank()) {
                viewModel.verifyPaystackPayment(ref, orderId) { _, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
            } else {
                viewModel.refreshSingleOrderTracking(orderId) { _, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            }
        },
        onOpenPaystackUrl = { orderId, url, ref ->
            activeDoorstepPortalSession = Triple(orderId, url, ref)
        },
        pickupBatches = scopedPickupBatches,
        pickupLateFeeNaira = pickupLateFeeNaira,
        catalogProducts = catalogProducts,
        onSubstituteOrder = { orderId, product, note ->
            viewModel.substituteOrModifyOrderWithinOneHour(
                orderId = orderId,
                substituteProduct = product,
                note = note
            ) { _, msg -> Toast.makeText(context, msg, Toast.LENGTH_LONG).show() }
        },
        onSubstituteOrderItems = { orderId, items, note ->
            viewModel.substituteOrModifyOrderWithinOneHour(
                orderId = orderId,
                substituteItems = items,
                note = note
            ) { _, msg -> Toast.makeText(context, msg, Toast.LENGTH_LONG).show() }
        },
        onEditOrderDetails = { orderId, address, note ->
            viewModel.substituteOrModifyOrderWithinOneHour(
                orderId = orderId,
                deliveryAddressOverride = address,
                note = note
            ) { _, msg -> Toast.makeText(context, msg, Toast.LENGTH_LONG).show() }
        },
        onCancelOrder = { orderId, reason ->
            viewModel.cancelCustomerOrder(orderId, reason) { _, msg ->
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        },
        savedPaymentCards = savedPaymentCards,
        onPayWithSavedCard = { orderId, card ->
            viewModel.resumeSavedCardPaymentForSubmittedOrder(orderId, card) { _, _, msg ->
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        },
        isPaymentOnArrivalLookup = { orderId ->
            scopedOrders.find { it.orderId == orderId }?.let { viewModel.isOrderPaymentOnArrival(it) } ?: true
        },
        storeProfile = storeProfile,
        returnRequests = customerDisputes,
        onOpenRequestRefund = { target -> refundClaimOrderTarget = target },
        onLaunchActivatedCardUssdPortal = { orderId ->
            viewModel.launchActivatedArrivalCardUssdPortal(orderId) { ok, url, ref, msg ->
                if (ok && url.isNotBlank()) {
                    activeDoorstepPortalSession = Triple(orderId, url, ref)
                } else {
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
            }
        },
        trafficEventsByOrder = allTrafficEventsByOrder,
        partnerBadgesByOrder = allPartnerBadgesByOrder,
        modifier = modifier
    )

    refundClaimOrderTarget?.let { targetOrder ->
        val prevBankReq = customerDisputes.firstOrNull { it.bankName.isNotBlank() && it.accountNumber.isNotBlank() }
        val activeReqForOrder = customerDisputes.firstOrNull {
            it.orderId == targetOrder.orderId && it.status != com.example.data.model.ReturnRefundStatus.REFUNDED
        }
        RequestRefundClaimDialog(
            order = targetOrder,
            defaultBankName = prevBankReq?.bankName.orEmpty(),
            defaultAccountNumber = prevBankReq?.accountNumber.orEmpty(),
            defaultAccountName = prevBankReq?.accountName.orEmpty().ifBlank { targetOrder.customerName },
            existingReturnRequest = activeReqForOrder,
            onVerifyEvidenceUri = { uri, media ->
                viewModel.verifyDeliveredProductEvidenceUri(targetOrder, uri, media)
            },
            onRequestUnfreezePin = { onResult ->
                viewModel.requestCustomerUnfreezeReleasePin(orderId = targetOrder.orderId, onResult = onResult)
            },
            onConfirmUnfreezePin = { pinInput, onResult ->
                viewModel.confirmCustomerUnfreezePinWithPaystack(orderId = targetOrder.orderId, pinInput = pinInput) { ok, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    onResult(ok, msg)
                    if (ok) refundClaimOrderTarget = null
                }
            },
            onDismiss = { refundClaimOrderTarget = null },
            onSubmitClaim = { reasons, details, proofUri, mediaType, choice, bankName, acctNum, acctName ->
                viewModel.submitCustomerRefundDisputeFreeze(
                    orderId = targetOrder.orderId,
                    selectedReasons = reasons,
                    additionalDetails = details,
                    proofUri = proofUri,
                    proofMediaType = mediaType,
                    refundChoice = choice,
                    bankName = bankName,
                    accountNumber = acctNum,
                    accountName = acctName,
                    requireProofImage = true
                ) { ok, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    if (ok) refundClaimOrderTarget = null
                }
            }
        )
    }

    activeDoorstepPortalSession?.let { (ordId, portalUrl, portalRef) ->
        PaystackPortalWebViewDialog(
            authUrl = portalUrl,
            reference = portalRef,
            onDismissReturnToCheckout = { activeDoorstepPortalSession = null },
            onCallbackDetectedAndVerify = { detectedRef ->
                activeDoorstepPortalSession = null
                viewModel.verifyPaystackPayment(detectedRef.ifBlank { portalRef }, ordId) { _, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
            },
            onOpenInBrowserFallback = { fallbackUrl ->
                activeDoorstepPortalSession = null
                com.example.util.WebPortalExporter.openExternalUrl(context, fallbackUrl)
            }
        )
    }
}

@Composable
fun CustomerOrderTrackingContent(
    trackingState: com.example.OrderTrackingUiState,
    scopedOrders: List<Order>,
    isSupabaseConnected: Boolean,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClearSearch: () -> Unit,
    onSelectFilter: (OrderTrackingFilter) -> Unit,
    onRefreshAll: () -> Unit,
    onRefreshOrder: (String) -> Unit,
    onViewReceipt: (Order) -> Unit,
    onBrowseStore: () -> Unit,
    modifier: Modifier = Modifier,
    onVerifyReleaseEarly: (String) -> Unit = {},
    onFreezeDisputeWithPhoto: (orderId: String, category: String, reason: String, photoUri: String) -> Unit = { _, _, _, _ -> },
    onGenerateDoorstepChannel: (orderId: String, mode: CashlessPaymentMode) -> Unit = { _, _ -> },
    onCheckPaymentStatus: (orderId: String, reference: String) -> Unit = { _, _ -> },
    onOpenPaystackUrl: (orderId: String, url: String, ref: String) -> Unit = { _, _, _ -> },
    pickupBatches: List<OrderPickupBatch> = emptyList(),
    pickupLateFeeNaira: Double = PickupStationPolicy.DEFAULT_LATE_PICKUP_FEE_NAIRA,
    catalogProducts: List<Product> = emptyList(),
    onSubstituteOrder: (orderId: String, product: Product, note: String) -> Unit = { _, _, _ -> },
    onSubstituteOrderItems: (orderId: String, items: List<com.example.data.model.SubstitutedOrderItem>, note: String) -> Unit = { oid, items, note ->
        items.firstOrNull()?.let { onSubstituteOrder(oid, it.product, note) }
    },
    onEditOrderDetails: (orderId: String, address: String, note: String) -> Unit = { _, _, _ -> },
    onCancelOrder: (orderId: String, reason: String) -> Unit = { _, _ -> },
    savedPaymentCards: List<com.example.data.model.SavedPaymentCard> = emptyList(),
    onPayWithSavedCard: (orderId: String, card: com.example.data.model.SavedPaymentCard) -> Unit = { _, _ -> },
    isPaymentOnArrivalLookup: (String) -> Boolean = { true },
    storeProfile: StoreProfileConfig = StoreProfileConfig(),
    returnRequests: List<ReturnRefundRequest> = emptyList(),
    onOpenRequestRefund: (Order) -> Unit = {},
    onLaunchActivatedCardUssdPortal: (String) -> Unit = {},
    trafficEventsByOrder: Map<String, List<com.example.data.model.OrderTrafficEvent>> = emptyMap(),
    partnerBadgesByOrder: Map<String, List<com.example.data.model.OrderPartnerBadgeInfo>> = emptyMap()
) {
    val nairaFormat = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply {
            maximumFractionDigits = 0
        }
    }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

    val baseOrders = remember(trackingState.hasActiveSearch, trackingState.searchedOrders, scopedOrders) {
        if (trackingState.hasActiveSearch) trackingState.searchedOrders else scopedOrders
    }

    val displayedOrders = remember(baseOrders, trackingState.selectedFilter) {
        when (trackingState.selectedFilter) {
            OrderTrackingFilter.ALL -> baseOrders
            OrderTrackingFilter.ACTIVE -> baseOrders.filter {
                it.status == OrderStatus.PENDING_VERIFICATION ||
                    it.status == OrderStatus.CONFIRMED ||
                    it.status == OrderStatus.VERIFIED ||
                    it.status == OrderStatus.OUT_FOR_DELIVERY
            }
            OrderTrackingFilter.DELIVERED -> baseOrders.filter { it.status == OrderStatus.DELIVERED }
            OrderTrackingFilter.CANCELLED -> baseOrders.filter { it.status == OrderStatus.CANCELLED }
        }
    }

    val activeCount = remember(baseOrders) {
        baseOrders.count {
            it.status != OrderStatus.DELIVERED && it.status != OrderStatus.CANCELLED
        }
    }
    val deliveredCount = remember(baseOrders) {
        baseOrders.count { it.status == OrderStatus.DELIVERED }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("account_order_tracking_page")
    ) {
        // Hero Header Card showing Live Encrypted Order Sync Status
        Surface(
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.2.dp, AccentGold.copy(alpha = 0.65f)),
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("order_tracking_hero_card")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF022C22),
                                Color(0xFF052E16),
                                Color(0xFF064E3B)
                            )
                        )
                    )
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = CircleShape,
                                color = AccentGold.copy(alpha = 0.2f),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.LocalShipping,
                                        contentDescription = "Order Tracking",
                                        tint = AccentGold,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "LIVE ORDER TRACKING",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.sp,
                                    color = AccentGold
                                )
                                Text(
                                    text = "Real-time encrypted delivery milestones",
                                    fontSize = 11.5.sp,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TrackingStatPill(
                            label = "Tracked",
                            value = baseOrders.size.toString(),
                            accent = CyberCyan,
                            modifier = Modifier.weight(1f)
                        )
                        TrackingStatPill(
                            label = "In Transit",
                            value = activeCount.toString(),
                            accent = AccentGold,
                            modifier = Modifier.weight(1f)
                        )
                        TrackingStatPill(
                            label = "Delivered",
                            value = deliveredCount.toString(),
                            accent = SuccessGreen,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (trackingState.lastSyncedAtMillis > 0L) {
                                "Updated ${dateFormat.format(Date(trackingState.lastSyncedAtMillis))}"
                            } else {
                                "Tap refresh for live order delivery updates"
                            },
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.78f),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = onRefreshAll,
                            enabled = !trackingState.isLoading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentGold,
                                contentColor = Color(0xFF052E16)
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("order_tracking_refresh_button")
                        ) {
                            if (trackingState.isLoading) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = Color(0xFF052E16),
                                    modifier = Modifier.size(15.dp)
                                )
                            } else {
                                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (trackingState.isLoading) "Syncing..." else "Refresh Status",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }

                    AnimatedVisibility(visible = trackingState.statusBanner.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Black.copy(alpha = 0.25f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = trackingState.statusBanner,
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.92f),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // Track by Order ID / Phone / Reference Search Row
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "TRACK ANY ORDER BY ID, PHONE OR PAYMENT REF",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = CyberCyan
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = trackingState.query,
                        onValueChange = onQueryChange,
                        placeholder = { Text("e.g. ORD-1234567 or 080...", fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = CyberCyan) },
                        trailingIcon = {
                            if (trackingState.query.isNotBlank() || trackingState.hasActiveSearch) {
                                IconButton(
                                    onClick = onClearSearch,
                                    modifier = Modifier.testTag("order_tracking_clear_button")
                                ) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear Search")
                                }
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("order_tracking_query_input")
                    )
                    Button(
                        onClick = onSearch,
                        enabled = !trackingState.isLoading,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("order_tracking_search_button")
                    ) {
                        Text("Track", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OrderTrackingFilter.entries.forEach { filter ->
                val selected = trackingState.selectedFilter == filter
                FilterChip(
                    selected = selected,
                    onClick = { onSelectFilter(filter) },
                    label = {
                        Text(
                            text = filter.label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Black else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AccentGold.copy(alpha = 0.2f),
                        selectedLabelColor = AccentGold
                    ),
                    modifier = Modifier.testTag("order_tracking_filter_${filter.name.lowercase()}")
                )
            }
        }

        if (pickupBatches.isNotEmpty()) {
            CustomerActivePickupBatchesSection(
                batches = pickupBatches,
                lateFeeNaira = pickupLateFeeNaira,
                isPaymentOnArrivalLookup = isPaymentOnArrivalLookup
            )
        }

        PickupStationConditionsAndReturnPolicyCard(
            lateFeeNaira = pickupLateFeeNaira,
            initiallyExpanded = false
        )

        if (returnRequests.isNotEmpty()) {
            val ordersMap = remember(scopedOrders) { scopedOrders.associateBy { it.orderId } }
            SynchronizedDisputeResolutionPanel(
                role = "CUSTOMER",
                requests = returnRequests,
                ordersById = ordersMap
            )
        }

        if (displayedOrders.isEmpty()) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("order_tracking_empty_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalShipping,
                        contentDescription = null,
                        tint = CyberCyan.copy(alpha = 0.6f),
                        modifier = Modifier.size(46.dp)
                    )
                    Text(
                        text = if (trackingState.hasActiveSearch) {
                            "No Matching Order Found"
                        } else {
                            "No Orders to Track Yet"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (trackingState.hasActiveSearch) {
                            "Double-check the Order ID (e.g. ORD-1234567), payment reference, or phone number and tap Track."
                        } else {
                            "Orders placed from your account or tracked by ID appear here with live encrypted delivery milestones."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (trackingState.hasActiveSearch) {
                            OutlinedButton(
                                onClick = onClearSearch,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Show All My Orders", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Button(
                                onClick = onBrowseStore,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.ShoppingBag, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Browse Catalog", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        } else {
            displayedOrders.forEach { order ->
                TrackedOrderDetailCard(
                    order = order,
                    isHighlighted = trackingState.focusedOrderId == order.orderId,
                    isRefreshing = trackingState.isLoading && trackingState.focusedOrderId == order.orderId,
                    nairaFormat = nairaFormat,
                    dateFormat = dateFormat,
                    catalogProducts = catalogProducts,
                    onRefreshOrder = { onRefreshOrder(order.orderId) },
                    onViewReceipt = { onViewReceipt(order) },
                    onVerifyReleaseEarly = { onVerifyReleaseEarly(order.orderId) },
                    onFreezeDisputeWithPhoto = { cat, reason, photoUri ->
                        onFreezeDisputeWithPhoto(order.orderId, cat, reason, photoUri)
                    },
                    onGenerateDoorstepChannel = { mode -> onGenerateDoorstepChannel(order.orderId, mode) },
                    onCheckPaymentStatus = { onCheckPaymentStatus(order.orderId, order.paymentReference) },
                    onOpenPaystackUrl = { url, ref -> onOpenPaystackUrl(order.orderId, url, ref) },
                    onSubstituteOrder = { prod, note -> onSubstituteOrder(order.orderId, prod, note) },
                    onSubstituteOrderItems = { items, note -> onSubstituteOrderItems(order.orderId, items, note) },
                    onEditOrderDetails = { addr, note -> onEditOrderDetails(order.orderId, addr, note) },
                    onCancelOrder = { reason -> onCancelOrder(order.orderId, reason) },
                    savedPaymentCards = savedPaymentCards,
                    onPayWithSavedCard = { card -> onPayWithSavedCard(order.orderId, card) },
                    onLaunchActivatedCardUssdPortal = { onLaunchActivatedCardUssdPortal(order.orderId) },
                    storeProfile = storeProfile,
                    hasExistingRefundClaim = returnRequests.any { it.orderId == order.orderId },
                    onOpenRequestRefund = { onOpenRequestRefund(order) },
                    trafficEvents = trafficEventsByOrder[order.orderId].orEmpty(),
                    partnerBadges = partnerBadgesByOrder[order.orderId].orEmpty()
                )
            }
        }
    }
}

@Composable
private fun TrackingStatPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontSize = 17.sp,
                fontWeight = FontWeight.Black,
                color = accent
            )
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
private fun TrackedOrderDetailCard(
    order: Order,
    isHighlighted: Boolean,
    isRefreshing: Boolean,
    nairaFormat: NumberFormat,
    dateFormat: SimpleDateFormat,
    catalogProducts: List<Product> = emptyList(),
    onRefreshOrder: () -> Unit,
    onViewReceipt: () -> Unit,
    onVerifyReleaseEarly: () -> Unit = {},
    onFreezeDisputeWithPhoto: (category: String, reason: String, photoUri: String) -> Unit = { _, _, _ -> },
    onGenerateDoorstepChannel: (CashlessPaymentMode) -> Unit = {},
    onCheckPaymentStatus: () -> Unit = {},
    onOpenPaystackUrl: (String, String) -> Unit = { _, _ -> },
    onSubstituteOrder: (Product, String) -> Unit = { _, _ -> },
    onSubstituteOrderItems: (List<com.example.data.model.SubstitutedOrderItem>, String) -> Unit = { items, note ->
        items.firstOrNull()?.let { onSubstituteOrder(it.product, note) }
    },
    onEditOrderDetails: (String, String) -> Unit = { _, _ -> },
    onCancelOrder: (String) -> Unit = {},
    savedPaymentCards: List<com.example.data.model.SavedPaymentCard> = emptyList(),
    onPayWithSavedCard: (com.example.data.model.SavedPaymentCard) -> Unit = {},
    storeProfile: StoreProfileConfig = StoreProfileConfig(),
    hasExistingRefundClaim: Boolean = false,
    onOpenRequestRefund: () -> Unit = {},
    onLaunchActivatedCardUssdPortal: () -> Unit = {},
    trafficEvents: List<com.example.data.model.OrderTrafficEvent> = emptyList(),
    partnerBadges: List<com.example.data.model.OrderPartnerBadgeInfo> = emptyList()
) {
    val context = LocalContext.current
    val packagingItems = remember(order.orderId, order.itemsSummary, catalogProducts) {
        OrderSlipFormatter.resolveOrderPackagingItems(order, catalogProducts)
    }
    val arrivalEstimate = remember(order.orderId, order.sourcingOrigin, order.itemsSummary, order.createdAt, catalogProducts) {
        OrderArrivalEstimator.resolveArrivalEstimate(order, catalogProducts)
    }
    val isPoaOrder = order.paymentMethod == PaymentMethod.CASH_ON_DELIVERY ||
        order.chosenPaymentGroup.equals(CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL.name, ignoreCase = true) ||
        order.cashlessPaymentMode.isDoorstep
    val statusColor = when (order.status) {
        OrderStatus.PENDING_VERIFICATION -> AccentGold
        OrderStatus.CONFIRMED, OrderStatus.VERIFIED -> CyberCyan
        OrderStatus.OUT_FOR_DELIVERY -> MoniepointBlue
        OrderStatus.DELIVERED -> SuccessGreen
        OrderStatus.CANCELLED -> Color(0xFFDC2626)
    }
    val paymentColor = when (order.paymentMethod) {
        PaymentMethod.PAYSTACK -> PaystackTeal
        PaymentMethod.SAVED_CARD -> PaystackTeal
        PaymentMethod.WALLET -> CyberCyan
        PaymentMethod.OPAY -> OPayGreen
        PaymentMethod.MONIEPOINT -> MoniepointBlue
        PaymentMethod.PALMPAY -> PalmPayPurple
        PaymentMethod.POS_TRANSFER -> PosPurple
        PaymentMethod.CASH_ON_DELIVERY -> CodOrange
    }

    val timeline = remember(order.statusUpdates, order.status, order.verificationNote, order.createdAt) {
        val base = order.statusUpdates.sortedBy { it.timestamp }.toMutableList()
        if (base.none { it.status == OrderStatus.PENDING_VERIFICATION } && order.createdAt > 0L) {
            base.add(
                0,
                StatusUpdate(
                    status = OrderStatus.PENDING_VERIFICATION,
                    timestamp = order.createdAt,
                    note = "Order placed & submitted to Shoppapp"
                )
            )
        }
        if (base.none { it.status == order.status }) {
            base.add(
                StatusUpdate(
                    status = order.status,
                    timestamp = System.currentTimeMillis(),
                    note = order.verificationNote.ifBlank { order.status.label }
                )
            )
        }
        base.distinctBy { "${it.status.name}|${it.note}" }
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f)
        ),
        border = BorderStroke(
            width = if (isHighlighted) 1.8.dp else 1.dp,
            color = if (isHighlighted) AccentGold else statusColor.copy(alpha = 0.45f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tracked_order_card_${order.orderId}")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = order.orderId,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = dateFormat.format(Date(order.createdAt)),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = order.status.label,
                        color = statusColor,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = nairaFormat.format(order.totalAmount),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = paymentColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = order.paymentMethod.title,
                        color = paymentColor,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Full Order Information & Product Images
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tracked_order_items_with_images_${order.orderId}")
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "FULL ORDER DETAILS & PRODUCT ITEMS",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = CyberCyan
                    )
                    Text(
                        text = buildString {
                            append("Customer: ${order.customerName.ifBlank { "Customer" }}")
                            if (order.customerPhone.isNotBlank()) append(" • ${order.customerPhone}")
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (order.customerEmail.isNotBlank() || order.customerId.isNotBlank()) {
                        Text(
                            text = listOfNotNull(
                                order.customerEmail.takeIf { it.isNotBlank() },
                                order.customerId.takeIf { it.isNotBlank() }?.let { "ID: $it" }
                            ).joinToString(" • "),
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val deliveryChannelLabel = when {
                        order.chosenDeliveryChannel.contains("PICKUP", ignoreCase = true) ||
                            order.deliveryAddress.contains("Pickup Station", ignoreCase = true) -> "Pickup Station"
                        else -> "Doorstep Delivery"
                    }
                    Text(
                        text = "Channel: $deliveryChannelLabel • Mode: ${order.cashlessPaymentMode.title} • Ref: ${order.paymentReference.ifBlank { "Pending" }}",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (partnerBadges.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            partnerBadges.forEach { badge ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFF7C3AED).copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, Color(0xFF7C3AED).copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = "${badge.badgeIcon} ${badge.badgeLabel} • ${badge.businessName}",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFF7C3AED),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = CyberCyan.copy(alpha = 0.1f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tracked_order_arrival_estimate_${order.orderId}")
                    ) {
                        Text(
                            text = "Order Arrival Date (${arrivalEstimate.sourcingLabel}): ${arrivalEstimate.arrivalWindowSummary}",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = CyberCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                    if (packagingItems.isNotEmpty()) {
                        packagingItems.forEach { pkg ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AsyncImage(
                                    model = ProductImageHelper.buildImageRequest(
                                        context = context,
                                        imageUrl = pkg.imageUrl,
                                        category = pkg.category,
                                        title = pkg.productTitle,
                                        highRes = false
                                    ),
                                    contentDescription = pkg.productTitle,
                                    contentScale = ContentScale.Crop,
                                    filterQuality = FilterQuality.Medium,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                                        .testTag("tracked_order_product_image_${order.orderId}_${pkg.index}")
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${pkg.quantity}x ${pkg.productTitle}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val specs = listOf(pkg.brand, pkg.size, pkg.colorName).filter { it.isNotBlank() }.joinToString(" • ")
                                    if (specs.isNotBlank()) {
                                        Text(
                                            text = specs,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    val priceDesc = listOf(pkg.unitPriceText.takeIf { it.isNotBlank() }?.let { "$it ea" }, pkg.lineTotalText)
                                        .filterNotNull()
                                        .filter { it.isNotBlank() }
                                        .joinToString(" -> ")
                                    if (priceDesc.isNotBlank()) {
                                        Text(
                                            text = priceDesc,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Black,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    } else if (order.itemsSummary.isNotBlank()) {
                        Text(
                            text = order.itemsSummary,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (order.creditVerificationStatus != CreditVerificationStatus.PENDING_CREDIT) {
                val creditColor = when (order.creditVerificationStatus) {
                    CreditVerificationStatus.CONFIRMED_CREDITED -> SuccessGreen
                    CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED -> Color(0xFFDC2626)
                    CreditVerificationStatus.NETWORK_DELAYED_PENDING -> AccentGold
                    CreditVerificationStatus.PENDING_CREDIT -> CyberCyan
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = creditColor.copy(alpha = 0.12f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = creditColor, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = order.creditVerificationStatus.label,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = creditColor
                        )
                    }
                }
            }

            if (order.escrowStatus != EscrowStatus.NONE) {
                val escrowColor = when (order.escrowStatus) {
                    EscrowStatus.HELD -> AccentGold
                    EscrowStatus.DELIVERY_CONFIRMED, EscrowStatus.RELEASED -> SuccessGreen
                    EscrowStatus.REFUNDED -> CyberCyan
                    EscrowStatus.DISPUTED -> Color(0xFFDC2626)
                    EscrowStatus.NONE -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = escrowColor.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, escrowColor.copy(alpha = 0.4f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = escrowColor, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Escrow: ${order.escrowStatus.label}",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = escrowColor
                        )
                    }
                }
            }

            OrderProgressStepper(
                status = order.status,
                creditVerificationStatus = order.creditVerificationStatus
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            Text(
                text = "LIVE DELIVERY TIMELINE",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.8.sp,
                color = CyberCyan
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                timeline.forEachIndexed { idx, step ->
                    val isLatest = idx == timeline.lastIndex
                    val nodeColor = when (step.status) {
                        OrderStatus.DELIVERED -> SuccessGreen
                        OrderStatus.CANCELLED -> Color(0xFFDC2626)
                        OrderStatus.OUT_FOR_DELIVERY -> MoniepointBlue
                        OrderStatus.CONFIRMED, OrderStatus.VERIFIED -> CyberCyan
                        OrderStatus.PENDING_VERIFICATION -> AccentGold
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(20.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isLatest) 12.dp else 9.dp)
                                    .clip(CircleShape)
                                    .background(if (isLatest) nodeColor else nodeColor.copy(alpha = 0.65f))
                            )
                            if (idx < timeline.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .height(22.dp)
                                        .background(nodeColor.copy(alpha = 0.35f))
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = step.status.label,
                                    fontSize = 12.sp,
                                    fontWeight = if (isLatest) FontWeight.Black else FontWeight.Bold,
                                    color = if (isLatest) nodeColor else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = dateFormat.format(Date(step.timestamp)),
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (step.note.isNotBlank()) {
                                Text(
                                    text = step.note,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (trafficEvents.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CyberCyan.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tracked_order_central_milestones_${order.orderId}")
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "VERIFIED DISPATCH & ESCROW MILESTONES",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                            color = CyberCyan
                        )
                        trafficEvents.forEach { ev ->
                            Text(
                                text = "• ${ev.stage.title} — ${com.example.data.model.formatDayDateTimeSeconds(ev.timestampMillis)}",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (order.deliveryAddress.isNotBlank()) {
                val cleanAddr = order.deliveryAddress.replace(Regex("""\s*\[Delivery:[^\]]*\]"""), "").trim()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = cleanAddr,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (order.dispatchRiderWhatsapp.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SuccessGreen.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Dispatch Rider Assigned", fontSize = 11.sp, fontWeight = FontWeight.Black, color = SuccessGreen)
                            Text(order.dispatchRiderWhatsapp, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    try {
                                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${order.dispatchRiderWhatsapp}")))
                                    } catch (_: Exception) {
                                        Toast.makeText(context, "Dialer unavailable", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Call, contentDescription = "Call Rider", modifier = Modifier.size(15.dp))
                            }
                            OutlinedButton(
                                onClick = {
                                    try {
                                        val cleanWa = order.dispatchRiderWhatsapp.replace("+", "").replace(" ", "").replace("-", "")
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp.com/send?phone=$cleanWa")))
                                    } catch (_: Exception) {
                                        Toast.makeText(context, "WhatsApp unavailable", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Chat, contentDescription = "WhatsApp Rider", tint = SuccessGreen, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }

            if (isPoaOrder) {
                DoorstepCashlessPaymentSheet(
                    order = order,
                    onGenerateDoorstepChannel = onGenerateDoorstepChannel,
                    onCheckPaymentStatus = onCheckPaymentStatus,
                    onOpenPaystackUrl = onOpenPaystackUrl,
                    storeProfile = storeProfile,
                    savedPaymentCards = savedPaymentCards,
                    onPayWithSavedCard = onPayWithSavedCard,
                    onLaunchCardUssdPortal = onLaunchActivatedCardUssdPortal
                )
            }

            CustomerDeliveryOtpBanner(order = order)

            OneHourInspectionCountdownCard(
                order = order,
                onVerifyReleaseEarly = onVerifyReleaseEarly,
                onFreezeDisputeWithPhoto = onFreezeDisputeWithPhoto
            )

            OrderOneHourActionWindowCard(
                order = order,
                catalogProducts = catalogProducts,
                onSubstituteOrder = onSubstituteOrder,
                onSubstituteOrderItems = onSubstituteOrderItems,
                onEditOrderDetails = onEditOrderDetails,
                onCancelOrder = onCancelOrder
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onRefreshOrder,
                    enabled = !isRefreshing,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("refresh_tracked_order_${order.orderId}")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isRefreshing) "Checking..." else "Refresh Order", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onViewReceipt,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("tracked_order_receipt_${order.orderId}")
                ) {
                    Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("View Receipt", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            val canOpenRefundOrUnfreeze = (
                (!hasExistingRefundClaim && (
                    order.status == OrderStatus.DELIVERED ||
                        order.escrowStatus == EscrowStatus.HELD ||
                        order.escrowStatus == EscrowStatus.DELIVERY_CONFIRMED
                    )) || order.escrowStatus == EscrowStatus.DISPUTED
                ) && order.escrowStatus != EscrowStatus.REFUNDED && order.status != OrderStatus.CANCELLED
            if (canOpenRefundOrUnfreeze) {
                OutlinedButton(
                    onClick = onOpenRequestRefund,
                    border = BorderStroke(1.2.dp, AccentGold.copy(alpha = 0.75f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("tracking_request_refund_button_${order.orderId}")
                ) {
                    Icon(Icons.Default.AssignmentReturn, contentDescription = null, tint = AccentGold, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (hasExistingRefundClaim) "Manage Refund / Unfreeze Escrow (Section b)" else "Request Refund (Freeze Paystack Escrow)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        color = AccentGold
                    )
                }
            }
        }
    }
}
