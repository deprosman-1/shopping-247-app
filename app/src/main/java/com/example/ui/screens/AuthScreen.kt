package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.CustomerAccountDestination
import com.example.MainViewModel
import com.example.data.model.OrderStatus
import com.example.data.model.SavedAddress
import com.example.ui.components.ChangeDeliveryAndPickupStationDialog
import com.example.ui.components.CustomerActivePickupBatchesSection
import com.example.ui.components.CustomerLocationHierarchySelector
import com.example.ui.components.DualAxisScrollContainer
import com.example.ui.components.NearestPickupStationDropdown
import com.example.ui.components.PickupStationConditionsAndReturnPolicyCard
import com.example.ui.components.ShareAppDialog
import com.example.ui.theme.AccentGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.SuccessGreen
import com.example.util.DeliveryZoneHelper
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentCustomer by viewModel.currentCustomer.collectAsState()
    val savedDeliveryInfo by viewModel.savedDeliveryInfo.collectAsState()
    val accountDestination by viewModel.customerAccountDestination.collectAsState()
    val initialAuthTab by viewModel.authTab.collectAsState()
    val isWideDualAxisMode by viewModel.isWideDualAxisMode.collectAsState()
    val allOrders by viewModel.allOrders.collectAsState()
    val scopedOrders by viewModel.customerScopedOrders.collectAsState()
    val customerNotificationCount by viewModel.customerNotificationCount.collectAsState()
    val allProducts by viewModel.allProducts.collectAsState()
    val wishlistCount by viewModel.wishlistCount.collectAsState()
    val preOrders by viewModel.preOrderRequests.collectAsState()
    val supportTickets by viewModel.supportTickets.collectAsState()
    val promoCoupons by viewModel.promoCoupons.collectAsState()
    val loyaltyAccount by viewModel.loyaltyAccount.collectAsState()
    val savedAddresses by viewModel.savedAddresses.collectAsState()
    val pickupStations by viewModel.pickupStations.collectAsState()
    val selectedPickupState by viewModel.selectedPickupState.collectAsState()
    val selectedPickupStation by viewModel.selectedPickupStation.collectAsState()
    val deliveryOptions by viewModel.deliveryOptions.collectAsState()
    val isFollowingStore by viewModel.isFollowingStore.collectAsState()
    val userWallet by viewModel.userWallet.collectAsState()
    val walletNairaFormat = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply {
            maximumFractionDigits = 0
        }
    }

    var selectedTab by remember(initialAuthTab) { mutableIntStateOf(initialAuthTab) }
    var signInPhone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    var signUpFullName by remember { mutableStateOf("") }
    var signUpPhone by remember { mutableStateOf("") }
    var signUpPassword by remember { mutableStateOf("") }
    var signUpAddress by remember { mutableStateOf("") }
    var signUpState by remember(selectedPickupState) { mutableStateOf(selectedPickupState) }
    var signUpPickupStation by remember(selectedPickupStation) { mutableStateOf<com.example.data.model.PickupStation?>(selectedPickupStation) }
    var signUpZoneTier by remember(selectedPickupStation) {
        mutableStateOf(selectedPickupStation.zoneTier.ifBlank { DeliveryZoneHelper.areaTiers.first() })
    }
    var signUpDeliveryCondId by remember { mutableStateOf(viewModel.selectedDeliveryConditionId.value) }
    var showAddAddressDialog by remember { mutableStateOf(false) }
    var showChangeLocationDialog by remember { mutableStateOf(false) }
    var showQrDialog by remember { mutableStateOf(false) }
    val pendingPostSignUpPolicyPrompt by viewModel.pendingPostSignUpPolicyPrompt.collectAsState()
    val hasAcceptedGeneralPolicy by viewModel.hasAcceptedGeneralPolicy.collectAsState()

    val deliveredOrderedCount = remember(allOrders, allProducts) {
        val delivered = allOrders.filter { it.status == OrderStatus.DELIVERED }
        if (delivered.isEmpty()) 0
        else allProducts.count { prod ->
            prod.title.isNotBlank() && delivered.any { ord ->
                ord.itemsSummary.contains(prod.title, ignoreCase = true)
            }
        }
    }

    val topTitle = when (accountDestination) {
        CustomerAccountDestination.MENU -> "Customer Account"
        CustomerAccountDestination.WELCOME_PROFILE -> "WELCOME"
        CustomerAccountDestination.WALLET -> "SHOPPAPP WALLET & ESCROW"
        CustomerAccountDestination.INBOX -> "INBOX"
        CustomerAccountDestination.PRE_ORDER -> "PRE-ORDER"
        CustomerAccountDestination.ORDER_TRACKING -> "ORDER TRACKING"
        CustomerAccountDestination.RATINGS_AND_REVIEWS -> "RATINGS AND REVIEWS"
        CustomerAccountDestination.VOUCHERS -> "VOUCHERS"
        CustomerAccountDestination.PARTNERSHIP -> "PARTNERSHIP"
        CustomerAccountDestination.PARTNER_ESCROW_DASHBOARD -> "PARTNER ESCROW DASHBOARD"
        CustomerAccountDestination.FOLLOW_STORE -> "FOLLOW SHOPPAPP"
    }

    BackHandler {
        if (accountDestination != CustomerAccountDestination.MENU) {
            viewModel.selectCustomerAccountDestination(CustomerAccountDestination.MENU)
        } else {
            viewModel.navigateBack()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(topTitle, fontWeight = FontWeight.Black) },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (accountDestination != CustomerAccountDestination.MENU) {
                                viewModel.selectCustomerAccountDestination(CustomerAccountDestination.MENU)
                            } else {
                                viewModel.navigateBack()
                            }
                        },
                        modifier = Modifier.testTag("auth_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.navigateToHome() },
                        modifier = Modifier.testTag("auth_home_button")
                    ) {
                        Icon(Icons.Default.Home, contentDescription = "Back to Home Page", tint = CyberCyan)
                    }
                    if (currentCustomer == null) {
                        IconButton(
                            onClick = {
                                selectedTab = 1
                                viewModel.selectCustomerAccountDestination(CustomerAccountDestination.WELCOME_PROFILE)
                            },
                            modifier = Modifier.testTag("auth_signup_shortcut_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PersonAdd,
                                contentDescription = "New Customer Sign Up Shortcut",
                                tint = CyberCyan
                            )
                        }
                    }
                    IconButton(
                        onClick = { showQrDialog = true },
                        modifier = Modifier.testTag("auth_qr_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCode2,
                            contentDescription = "Share App & QR Code",
                            tint = AccentGold
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        modifier = modifier
    ) { innerPadding ->
        DualAxisScrollContainer(
            wideMode = isWideDualAxisMode,
            minWideWidth = 680.dp,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { _, _ ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (isWideDualAxisMode) Modifier else Modifier.widthIn(max = 520.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (accountDestination) {
                    CustomerAccountDestination.MENU -> {
                        val resolvedName = currentCustomer?.fullName?.takeIf { it.isNotBlank() } ?: savedDeliveryInfo.fullName.trim()
                        val resolvedPhone = currentCustomer?.phoneNumber?.takeIf { it.isNotBlank() } ?: savedDeliveryInfo.phoneNumber.trim()
                        val resolvedAddress = currentCustomer?.deliveryAddress?.takeIf { it.isNotBlank() } ?: savedDeliveryInfo.deliveryAddress.trim()

                        // Permanent Customer Credentials Summary (Name, Phone & Delivery Address — No Email/Gmail)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF052E16),
                            border = BorderStroke(1.2.dp, AccentGold.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_menu_credentials_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(AccentGold.copy(alpha = 0.2f))
                                ) {
                                    Icon(Icons.Default.Person, contentDescription = null, tint = AccentGold, modifier = Modifier.size(26.dp))
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = resolvedName.ifBlank { "Shoppapp Customer" },
                                        fontWeight = FontWeight.Black,
                                        fontSize = 15.sp,
                                        color = Color.White,
                                        modifier = Modifier.testTag("auth_menu_credentials_name")
                                    )
                                    Text(
                                        text = resolvedPhone.ifBlank { "Tap WELCOME below to Sign In or Sign Up" },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = AccentGold,
                                        modifier = Modifier.testTag("auth_menu_credentials_phone")
                                    )
                                    if (resolvedAddress.isNotBlank()) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.LocationOn,
                                                contentDescription = "Customer Delivery Address",
                                                tint = CyberCyan,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = resolvedAddress,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = CyberCyan,
                                                modifier = Modifier.testTag("auth_menu_credentials_address")
                                            )
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Store,
                                            contentDescription = "Nearest Shoppapp Pickup Station",
                                            tint = SuccessGreen,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Pickup Hub: ${selectedPickupStation.stationName} (${selectedPickupStation.state})",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = SuccessGreen,
                                            modifier = Modifier.testTag("auth_menu_credentials_pickup_station")
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    OutlinedButton(
                                        onClick = { showChangeLocationDialog = true },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AccentGold),
                                        border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.7f)),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("auth_menu_change_delivery_pickup_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.EditLocationAlt,
                                            contentDescription = "Change Delivery or Pickup Station",
                                            tint = AccentGold,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Change Delivery / Pickup Station",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = AccentGold
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = { viewModel.navigateToHome() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SuccessGreen,
                                contentColor = Color(0xFF052E16)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("account_menu_start_shopping_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Storefront,
                                contentDescription = "Start Shopping",
                                tint = Color(0xFF052E16),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Start Shopping",
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp,
                                color = Color(0xFF052E16)
                            )
                        }

                        // Required Exact Vertical List Arrangement
                        CustomerAccountMenuItem(
                            title = "WELCOME",
                            subtitle = if (currentCustomer != null) {
                                "${currentCustomer!!.fullName} • ${currentCustomer!!.phoneNumber}"
                            } else if (resolvedName.isNotBlank() || resolvedPhone.isNotBlank()) {
                                "Saved: ${listOfNotNull(resolvedName.ifBlank { null }, resolvedPhone.ifBlank { null }).joinToString(" • ")} • Tap to Sign In"
                            } else {
                                "Sign In / Sign Up (Name & Phone Number)"
                            },
                            icon = Icons.Default.Person,
                            accentColor = AccentGold,
                            onClick = { viewModel.selectCustomerAccountDestination(CustomerAccountDestination.WELCOME_PROFILE) },
                            testTag = "account_menu_welcome"
                        )

                        val inboxCount = customerNotificationCount + allOrders.size + preOrders.size + supportTickets.size
                        CustomerAccountMenuItem(
                            title = "INBOX",
                            subtitle = when {
                                customerNotificationCount > 0 -> "✓ $customerNotificationCount unread notification(s) • Tap to view"
                                inboxCount > 0 -> "$inboxCount notification(s) & order/ticket updates"
                                else -> "Store alerts, order updates & messages"
                            },
                            icon = Icons.Default.Inbox,
                            accentColor = CyberCyan,
                            onClick = { viewModel.selectCustomerAccountDestination(CustomerAccountDestination.INBOX) },
                            testTag = "account_menu_inbox",
                            badgeCount = customerNotificationCount
                        )

                        CustomerAccountMenuItem(
                            title = "ORDERS",
                            subtitle = "${allOrders.size} order(s) • Receipts & Invoices",
                            icon = Icons.Default.ReceiptLong,
                            accentColor = SuccessGreen,
                            onClick = { viewModel.navigateTo(AppScreen.ORDERS) },
                            testTag = "account_menu_orders"
                        )

                        CustomerAccountMenuItem(
                            title = "SHOPPAPP WALLET & ESCROW",
                            subtitle = "Balance: ${walletNairaFormat.format(userWallet.balanceNaira)} • Escrow: ${walletNairaFormat.format(userWallet.lockedEscrowNaira)}",
                            icon = Icons.Default.AccountBalanceWallet,
                            accentColor = CyberCyan,
                            onClick = { viewModel.selectCustomerAccountDestination(CustomerAccountDestination.WALLET) },
                            testTag = "account_menu_wallet"
                        )

                        CustomerAccountMenuItem(
                            title = "PRE-ORDER",
                            subtitle = if (preOrders.isNotEmpty()) {
                                "${preOrders.size} custom pre-order request(s) • Tap to submit or track"
                            } else {
                                "Request rare items, custom sizes & upcoming arrivals"
                            },
                            icon = Icons.Default.NewReleases,
                            accentColor = CyberCyan,
                            onClick = { viewModel.selectCustomerAccountDestination(CustomerAccountDestination.PRE_ORDER) },
                            testTag = "account_menu_pre_order"
                        )

                        val activeOrdersCount = allOrders.count {
                            it.status != OrderStatus.DELIVERED && it.status != OrderStatus.CANCELLED
                        }
                        CustomerAccountMenuItem(
                            title = "ORDER TRACKING",
                            subtitle = if (activeOrdersCount > 0) {
                                "$activeOrdersCount active order(s) • Live encrypted delivery updates"
                            } else {
                                "Track live delivery status & real-time milestones"
                            },
                            icon = Icons.Default.LocalShipping,
                            accentColor = CyberCyan,
                            onClick = { viewModel.openOrderTracking() },
                            testTag = "account_menu_order_tracking"
                        )

                        CustomerAccountMenuItem(
                            title = "WISHLIST",
                            subtitle = "$wishlistCount saved product(s)",
                            icon = Icons.Default.Favorite,
                            accentColor = Color(0xFFEF4444),
                            onClick = { viewModel.navigateTo(AppScreen.WISHLIST) },
                            testTag = "account_menu_wishlist"
                        )

                        CustomerAccountMenuItem(
                            title = "RATINGS AND REVIEWS",
                            subtitle = if (deliveredOrderedCount > 0) {
                                "$deliveredOrderedCount delivered item(s) active for rating & reviews"
                            } else {
                                "Active ONLY on delivered ordered products"
                            },
                            icon = Icons.Default.Star,
                            accentColor = AccentGold,
                            onClick = { viewModel.selectCustomerAccountDestination(CustomerAccountDestination.RATINGS_AND_REVIEWS) },
                            testTag = "account_menu_ratings_reviews"
                        )

                        val activeCouponCount = promoCoupons.count { it.isActive }
                        CustomerAccountMenuItem(
                            title = "VOUCHERS",
                            subtitle = "$activeCouponCount active voucher(s) • ${loyaltyAccount.pointsBalance} loyalty pts",
                            icon = Icons.Default.ConfirmationNumber,
                            accentColor = CyberCyan,
                            onClick = { viewModel.selectCustomerAccountDestination(CustomerAccountDestination.VOUCHERS) },
                            testTag = "account_menu_vouchers"
                        )

                        val myPartnershipOffers by viewModel.partnershipInterestRequests.collectAsState()
                        val acceptedPartnerOffersCount = myPartnershipOffers.count {
                            it.status == com.example.data.model.PartnershipInterestStatus.ACCEPTED
                        }
                        CustomerAccountMenuItem(
                            title = "PARTNERSHIP",
                            subtitle = when {
                                acceptedPartnerOffersCount > 0 -> "Accepted! Tap to complete MOU & signatures"
                                myPartnershipOffers.isNotEmpty() -> "${myPartnershipOffers.size} partnership offer(s) sent • View status"
                                else -> "Tap Am Interested to partner & sell with Shoppapp"
                            },
                            icon = Icons.Default.Handshake,
                            accentColor = AccentGold,
                            onClick = { viewModel.selectCustomerAccountDestination(CustomerAccountDestination.PARTNERSHIP) },
                            testTag = "account_menu_partnership"
                        )

                        val mouActivationState by viewModel.partnerMouActivationState.collectAsState()
                        CustomerAccountMenuItem(
                            title = "PARTNER ESCROW DASHBOARD",
                            subtitle = if (mouActivationState.isActive) {
                                "${mouActivationState.matchedPartner?.businessName ?: "Partner"} • Sales, Locked Escrow & Payouts"
                            } else {
                                "Inactive • Complete & sign Partnership MOU to activate"
                            },
                            icon = if (mouActivationState.isActive) Icons.Default.Storefront else Icons.Default.Lock,
                            accentColor = if (mouActivationState.isActive) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                            onClick = { viewModel.selectCustomerAccountDestination(CustomerAccountDestination.PARTNER_ESCROW_DASHBOARD) },
                            testTag = "account_menu_partner_escrow_dashboard",
                            statusBadgeText = if (mouActivationState.isActive) "ACTIVE" else "INACTIVE",
                            statusBadgeColor = if (mouActivationState.isActive) SuccessGreen else AccentGold,
                            isInactive = !mouActivationState.isActive
                        )

                        CustomerAccountMenuItem(
                            title = "FOLLOW SHOPPAPP",
                            subtitle = if (isFollowingStore) "Following Shoppapp ✓" else "Follow official channels & updates",
                            icon = if (isFollowingStore) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            accentColor = SuccessGreen,
                            onClick = { viewModel.selectCustomerAccountDestination(CustomerAccountDestination.FOLLOW_STORE) },
                            testTag = "account_menu_follow"
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        Spacer(modifier = Modifier.height(4.dp))

                        // Secondary Tools below the 7 primary items
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.45f)),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_saved_addresses_card")
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Saved Delivery Addresses (${savedAddresses.size})", fontWeight = FontWeight.Black, fontSize = 13.sp, color = CyberCyan)
                                    }
                                    AssistChip(
                                        onClick = { showAddAddressDialog = true },
                                        leadingIcon = { Icon(Icons.Default.AddLocationAlt, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                        label = { Text("Add", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                        modifier = Modifier.testTag("add_saved_address_button")
                                    )
                                }
                                if (savedAddresses.isEmpty()) {
                                    Text(
                                        text = "Save Home or Office addresses for 1-tap checkout autofill.",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    savedAddresses.forEach { addr ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, if (addr.isDefault) SuccessGreen else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { viewModel.setDefaultSavedAddress(addr.id) }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Text(addr.label, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                        if (addr.isDefault) {
                                                            Spacer(modifier = Modifier.width(6.dp))
                                                            Text("DEFAULT", fontSize = 9.5.sp, fontWeight = FontWeight.Black, color = SuccessGreen)
                                                        }
                                                    }
                                                    Text("${addr.recipientName} • ${addr.phoneNumber}", fontSize = 11.sp)
                                                    Text("${addr.streetAddress} (${addr.stateZone})", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    if (addr.pickupStationName.isNotBlank()) {
                                                        Text(
                                                            text = "Pickup Hub: ${addr.pickupStationName} (${addr.pickupStationState})",
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = SuccessGreen
                                                        )
                                                    }
                                                }
                                                IconButton(onClick = { viewModel.deleteSavedAddress(addr.id) }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete Address", tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        val orderPickupBatches by viewModel.orderPickupBatches.collectAsState()
                        val pickupLateFeeNaira by viewModel.pickupLateFeeNaira.collectAsState()
                        val customerPickupBatches = remember(orderPickupBatches, scopedOrders, currentCustomer?.id) {
                            val scopedIds = scopedOrders.map { it.orderId }.toSet()
                            if (scopedIds.isNotEmpty()) {
                                orderPickupBatches.filter { it.parentOrderId in scopedIds }
                            } else if (currentCustomer == null) {
                                orderPickupBatches
                            } else {
                                emptyList()
                            }
                        }

                        if (customerPickupBatches.isNotEmpty()) {
                            CustomerActivePickupBatchesSection(
                                batches = customerPickupBatches,
                                lateFeeNaira = pickupLateFeeNaira,
                                isPaymentOnArrivalLookup = { orderId ->
                                    scopedOrders.find { it.orderId == orderId }?.let { viewModel.isOrderPaymentOnArrival(it) } ?: true
                                }
                            )
                        }

                        PickupStationConditionsAndReturnPolicyCard(
                            lateFeeNaira = pickupLateFeeNaira,
                            initiallyExpanded = false
                        )

                        Card(
                            onClick = { viewModel.navigateTo(AppScreen.PARTNER_PORTAL) },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.2.dp, AccentGold.copy(alpha = 0.6f)),
                            colors = CardDefaults.cardColors(containerColor = AccentGold.copy(alpha = 0.1f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_partner_portal_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Handshake, contentDescription = null, tint = AccentGold, modifier = Modifier.size(24.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Business Partner Portal (MOU)", fontWeight = FontWeight.Black, fontSize = 13.sp, color = AccentGold)
                                    Text("Sign hosting MOU & upload categorized products to Admin", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }

                        Card(
                            onClick = { viewModel.switchWorkspace(com.example.ActiveWorkspace.STAFF_POS) },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.2.dp, SuccessGreen.copy(alpha = 0.6f)),
                            colors = CardDefaults.cardColors(containerColor = SuccessGreen.copy(alpha = 0.09f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_staff_pos_portal_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.LocalShipping, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(24.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Staff / Rider POS Terminal", fontWeight = FontWeight.Black, fontSize = 13.sp, color = SuccessGreen)
                                    Text("Generate Paystack NUBAN / QR, verify Arrival Payment & Handover OTP", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }

                        Card(
                            onClick = { viewModel.navigateTo(AppScreen.HELP_SUPPORT) },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.2.dp, CyberCyan.copy(alpha = 0.55f)),
                            colors = CardDefaults.cardColors(containerColor = CyberCyan.copy(alpha = 0.08f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_help_legal_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.HelpOutline, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(24.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Help Center, Privacy Policy & Terms", fontWeight = FontWeight.Black, fontSize = 13.sp, color = CyberCyan)
                                    Text("FAQs, Support Tickets, Delivery Policy & Data Privacy", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }

                        val installedVersionInfo = remember(viewModel) { viewModel.getInstalledAppVersion() }
                        @OptIn(ExperimentalFoundationApi::class)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .combinedClickable(
                                    onClick = { showQrDialog = true },
                                    onLongClick = { viewModel.openAdminControlRoom() }
                                )
                                .testTag("auth_installed_version_badge")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Shoppapp App Version",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "v${installedVersionInfo.second} (Build ${installedVersionInfo.first})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = SuccessGreen
                                )
                            }
                        }
                    }

                    CustomerAccountDestination.WELCOME_PROFILE -> {
                        if (currentCustomer != null) {
                            WelcomeCustomerOnlyPage(
                                customer = currentCustomer!!,
                                viewModel = viewModel,
                                onShowQr = { showQrDialog = true }
                            )
                        } else {
                            TabRow(
                                selectedTabIndex = selectedTab,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.clip(RoundedCornerShape(14.dp))
                            ) {
                                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Sign In", fontWeight = FontWeight.Bold) })
                                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Sign Up", fontWeight = FontWeight.Bold) })
                            }

                            if (selectedTab == 0) {
                                Text("Welcome Back", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Sign in with your phone number and password.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = signInPhone,
                                    onValueChange = { signInPhone = it },
                                    label = { Text("Phone Number or Admin ID") },
                                    placeholder = { Text("e.g. +234 800 000 0000 or shoppapp-admin") },
                                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                                    modifier = Modifier.fillMaxWidth().testTag("auth_signin_phone_input")
                                )
                                OutlinedTextField(
                                    value = password,
                                    onValueChange = { password = it },
                                    label = { Text("Password") },
                                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                    trailingIcon = {
                                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                            Icon(if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = "Toggle Password Visibility")
                                        }
                                    },
                                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    modifier = Modifier.fillMaxWidth().testTag("auth_signin_password_input")
                                )
                                Button(
                                    onClick = {
                                        if (signInPhone.isBlank() || password.isBlank()) {
                                            Toast.makeText(context, "Please enter phone number and password", Toast.LENGTH_SHORT).show()
                                            return@Button
                                        }
                                        viewModel.signIn(
                                            phoneOrEmail = signInPhone,
                                            pass = password,
                                            onSuccess = { Toast.makeText(context, "Welcome back!", Toast.LENGTH_SHORT).show() },
                                            onError = { err -> Toast.makeText(context, err, Toast.LENGTH_LONG).show() }
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("auth_signin_submit_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text("Sign In", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                }

                                var showForgotPassDialog by remember { mutableStateOf(false) }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = { viewModel.openAdminControlRoom() },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("auth_admin_vault_button")
                                    ) {
                                        Icon(Icons.Default.AdminPanelSettings, contentDescription = "Admin Control Room", modifier = Modifier.size(16.dp), tint = CyberCyan)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Admin Control Room", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = CyberCyan)
                                    }
                                    TextButton(
                                        onClick = { showForgotPassDialog = true },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("auth_forgot_password_button")
                                    ) {
                                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(15.dp), tint = AccentGold)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Forgot / Change Password?", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = AccentGold)
                                    }
                                }

                                if (showForgotPassDialog) {
                                    var fpPhone by remember { mutableStateOf(signInPhone) }
                                    var fpName by remember { mutableStateOf("") }
                                    var fpNewPass by remember { mutableStateOf("") }
                                    var fpConfirmPass by remember { mutableStateOf("") }
                                    AlertDialog(
                                        onDismissRequest = { showForgotPassDialog = false },
                                        title = { Text("Change Forgotten Password", fontWeight = FontWeight.Black) },
                                        text = {
                                            Column(
                                                modifier = Modifier
                                                    .verticalScroll(rememberScrollState())
                                                    .testTag("auth_forgot_password_dialog"),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = "Enter the phone line you signed up with and set a new sign-in password.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                OutlinedTextField(
                                                    value = fpPhone,
                                                    onValueChange = { fpPhone = it },
                                                    label = { Text("Registered Phone Number *") },
                                                    placeholder = { Text("e.g. 08012345678") },
                                                    singleLine = true,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                                    modifier = Modifier.fillMaxWidth().testTag("forgot_password_phone_input")
                                                )
                                                OutlinedTextField(
                                                    value = fpName,
                                                    onValueChange = { fpName = it },
                                                    label = { Text("Full Name Verification (Optional)") },
                                                    singleLine = true,
                                                    modifier = Modifier.fillMaxWidth().testTag("forgot_password_name_input")
                                                )
                                                OutlinedTextField(
                                                    value = fpNewPass,
                                                    onValueChange = { fpNewPass = it },
                                                    label = { Text("New Password *") },
                                                    visualTransformation = PasswordVisualTransformation(),
                                                    singleLine = true,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                                    modifier = Modifier.fillMaxWidth().testTag("forgot_password_new_pass_input")
                                                )
                                                OutlinedTextField(
                                                    value = fpConfirmPass,
                                                    onValueChange = { fpConfirmPass = it },
                                                    label = { Text("Confirm New Password *") },
                                                    visualTransformation = PasswordVisualTransformation(),
                                                    singleLine = true,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                                    modifier = Modifier.fillMaxWidth().testTag("forgot_password_confirm_pass_input")
                                                )
                                            }
                                        },
                                        confirmButton = {
                                            Button(
                                                onClick = {
                                                    if (fpPhone.isBlank() || fpNewPass.isBlank()) {
                                                        Toast.makeText(context, "Enter phone number and new password.", Toast.LENGTH_SHORT).show()
                                                        return@Button
                                                    }
                                                    if (fpNewPass != fpConfirmPass) {
                                                        Toast.makeText(context, "New passwords do not match.", Toast.LENGTH_SHORT).show()
                                                        return@Button
                                                    }
                                                    viewModel.resetCustomerPasswordByPhone(
                                                        phone = fpPhone,
                                                        fullName = fpName,
                                                        newPassword = fpNewPass
                                                    ) { ok, msg ->
                                                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                                        if (ok) {
                                                            signInPhone = fpPhone.trim()
                                                            password = ""
                                                            showForgotPassDialog = false
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.testTag("forgot_password_submit_button")
                                            ) {
                                                Text("Update Password", fontWeight = FontWeight.Bold)
                                            }
                                        },
                                        dismissButton = {
                                            TextButton(onClick = { showForgotPassDialog = false }) { Text("Cancel") }
                                        }
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = SuccessGreen.copy(alpha = 0.09f),
                                    border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_security_shield_note")
                                ) {
                                    Text(
                                        text = "Protected by Encrypted Security & Hardware Keystore Vault — all customer data collected is well secured.",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SuccessGreen,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            } else {
                                Text("Create Customer Account", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Register with your name, phone number, and password.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = signUpFullName,
                                    onValueChange = { signUpFullName = it },
                                    label = { Text("Full Name") },
                                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("auth_signup_name_input")
                                )
                                OutlinedTextField(
                                    value = signUpPhone,
                                    onValueChange = { signUpPhone = it },
                                    label = { Text("Phone Number") },
                                    placeholder = { Text("e.g. +234 800 000 0000") },
                                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier.fillMaxWidth().testTag("auth_signup_phone_input")
                                )
                                OutlinedTextField(
                                    value = signUpPassword,
                                    onValueChange = { signUpPassword = it },
                                    label = { Text("Create Password") },
                                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                    visualTransformation = PasswordVisualTransformation(),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    modifier = Modifier.fillMaxWidth().testTag("auth_signup_password_input")
                                )
                                CustomerLocationHierarchySelector(
                                    stations = pickupStations,
                                    deliveryOptions = deliveryOptions,
                                    selectedState = signUpState,
                                    onSelectState = { signUpState = it },
                                    selectedStation = signUpPickupStation,
                                    onSelectStation = { signUpPickupStation = it },
                                    selectedZoneTier = signUpZoneTier,
                                    onSelectZoneTier = { signUpZoneTier = it },
                                    streetAddress = signUpAddress,
                                    onStreetAddressChange = { signUpAddress = it },
                                    selectedDeliveryConditionId = signUpDeliveryCondId,
                                    onSelectDeliveryConditionId = { signUpDeliveryCondId = it },
                                    testTagPrefix = "auth_signup"
                                )
                                Button(
                                    onClick = {
                                        if (signUpFullName.isBlank() || signUpPhone.isBlank() || signUpPassword.isBlank()) {
                                            Toast.makeText(context, "Please enter Name, Phone Number, and Password", Toast.LENGTH_SHORT).show()
                                            return@Button
                                        }
                                        viewModel.signUp(
                                            name = signUpFullName,
                                            pass = signUpPassword,
                                            phone = signUpPhone,
                                            address = signUpAddress,
                                            email = "",
                                            preferredPickupStation = signUpPickupStation,
                                            state = signUpState,
                                            deliveryZoneTier = signUpZoneTier,
                                            deliveryConditionId = signUpDeliveryCondId,
                                            onSuccess = {
                                                Toast.makeText(context, "✅ Account Created!", Toast.LENGTH_LONG).show()
                                            },
                                            onError = { err -> Toast.makeText(context, err, Toast.LENGTH_LONG).show() }
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("auth_signup_submit_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text("Create Account", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                }
                                OutlinedButton(
                                    onClick = { viewModel.openGeneralPolicyAcceptancePrompt() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("auth_view_general_policy_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Read General Shoppapp & Return Policy", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            OutlinedButton(
                                onClick = { viewModel.navigateToHome() },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = SuccessGreen),
                                border = BorderStroke(1.2.dp, SuccessGreen.copy(alpha = 0.7f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("welcome_guest_start_shopping_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Storefront,
                                    contentDescription = "Start Shopping",
                                    tint = SuccessGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Start Shopping",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.sp,
                                    color = SuccessGreen
                                )
                            }
                        }
                    }

                    CustomerAccountDestination.WALLET -> CustomerWalletPage(viewModel = viewModel)
                    CustomerAccountDestination.INBOX -> CustomerInboxPage(viewModel = viewModel)
                    CustomerAccountDestination.PRE_ORDER -> CustomerPreOrderPage(viewModel = viewModel)
                    CustomerAccountDestination.ORDER_TRACKING -> CustomerOrderTrackingPage(viewModel = viewModel)
                    CustomerAccountDestination.RATINGS_AND_REVIEWS -> DeliveredRatingsAndReviewsPage(viewModel = viewModel)
                    CustomerAccountDestination.VOUCHERS -> CustomerVouchersPage(viewModel = viewModel)
                    CustomerAccountDestination.PARTNERSHIP -> CustomerPartnershipPage(viewModel = viewModel)
                    CustomerAccountDestination.PARTNER_ESCROW_DASHBOARD -> PartnerEscrowDashboardPage(viewModel = viewModel)
                    CustomerAccountDestination.FOLLOW_STORE -> FollowStorePage(viewModel = viewModel, onShowQr = { showQrDialog = true })
                }
            }

            if (showAddAddressDialog) {
                var addrLabel by remember { mutableStateOf("Home") }
                var addrRecipient by remember { mutableStateOf(currentCustomer?.fullName.orEmpty().ifBlank { savedDeliveryInfo.fullName }) }
                var addrPhone by remember { mutableStateOf(currentCustomer?.phoneNumber.orEmpty().ifBlank { savedDeliveryInfo.phoneNumber }) }
                var addrStreet by remember { mutableStateOf("") }
                val liveDeliveryZones by viewModel.deliveryZones.collectAsState()
                var addrZone by remember { mutableStateOf(liveDeliveryZones.getOrElse(1) { liveDeliveryZones.first() }.zoneName) }
                var addrPickupStation by remember(selectedPickupStation) { mutableStateOf(selectedPickupStation) }

                AlertDialog(
                    onDismissRequest = { showAddAddressDialog = false },
                    title = { Text("Add Delivery Address", fontWeight = FontWeight.Bold) },
                    text = {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(value = addrLabel, onValueChange = { addrLabel = it }, label = { Text("Label (Home / Work)") }, singleLine = true)
                            OutlinedTextField(value = addrRecipient, onValueChange = { addrRecipient = it }, label = { Text("Recipient Name") }, singleLine = true)
                            OutlinedTextField(value = addrPhone, onValueChange = { addrPhone = it }, label = { Text("Phone Number") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                            OutlinedTextField(value = addrStreet, onValueChange = { addrStreet = it }, label = { Text("Street / Area Address") }, minLines = 2)
                            NearestPickupStationDropdown(
                                stations = pickupStations,
                                selectedStation = addrPickupStation,
                                onSelectStation = { addrPickupStation = it },
                                label = "Nearest Shoppapp Pickup Station",
                                dropdownTestTag = "add_address_pickup_station_dropdown"
                            )
                            Text("Delivery Zone:", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                liveDeliveryZones.forEach { z ->
                                    FilterChip(
                                        selected = addrZone == z.zoneName,
                                        onClick = { addrZone = z.zoneName },
                                        label = { Text(z.zoneName, fontSize = 10.sp) }
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        Button(onClick = {
                            if (addrRecipient.isBlank() || addrPhone.isBlank() || addrStreet.isBlank()) {
                                Toast.makeText(context, "Please complete recipient, phone and address", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            viewModel.saveSavedAddress(
                                SavedAddress(
                                    label = addrLabel.trim().ifBlank { "Home" },
                                    recipientName = addrRecipient.trim(),
                                    phoneNumber = addrPhone.trim(),
                                    streetAddress = addrStreet.trim(),
                                    stateZone = addrZone,
                                    isDefault = savedAddresses.isEmpty(),
                                    pickupStationId = addrPickupStation.id,
                                    pickupStationName = addrPickupStation.stationName,
                                    pickupStationState = addrPickupStation.state
                                )
                            )
                            showAddAddressDialog = false
                            Toast.makeText(context, "Delivery address & pickup station saved!", Toast.LENGTH_SHORT).show()
                        }) { Text("Save") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAddAddressDialog = false }) { Text("Cancel") }
                    }
                )
            }

            if (showChangeLocationDialog) {
                val initName = currentCustomer?.fullName?.takeIf { it.isNotBlank() } ?: savedDeliveryInfo.fullName
                val initPhone = currentCustomer?.phoneNumber?.takeIf { it.isNotBlank() } ?: savedDeliveryInfo.phoneNumber
                val initAddr = currentCustomer?.deliveryAddress?.takeIf { it.isNotBlank() } ?: savedDeliveryInfo.deliveryAddress
                ChangeDeliveryAndPickupStationDialog(
                    initialFullName = initName,
                    initialPhone = initPhone,
                    initialAddress = initAddr,
                    stations = pickupStations,
                    initialStation = selectedPickupStation,
                    onDismiss = { showChangeLocationDialog = false },
                    onConfirmRelocation = { newName, newPhone, newAddress, newStation ->
                        viewModel.updateDeliveryAddressAndPickupStationForRelocation(
                            fullName = newName,
                            phoneNumber = newPhone,
                            newDeliveryAddress = newAddress,
                            newPickupStation = newStation
                        ) { ok, msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            if (ok) showChangeLocationDialog = false
                        }
                    }
                )
            }

            if (showQrDialog) {
                ShareAppDialog(
                    onDismiss = { showQrDialog = false },
                    viewModel = viewModel
                )
            }

            if (pendingPostSignUpPolicyPrompt) {
                AlertDialog(
                    onDismissRequest = {},
                    title = {
                        Text(
                            text = "Shoppapp General Policy & Updated Return Policy",
                            fontWeight = FontWeight.Black,
                            fontSize = 16.sp
                        )
                    },
                    text = {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .testTag("post_signup_policy_dialog"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Please read Shoppapp's General Policy and Updated Return & Refund Policy carefully and click \"I READ AND ACCEPT\" below to complete your sign-up onboarding.",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider()
                            Text(
                                text = "GENERAL SHOPPAPP POLICY",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.primary
                            )
                            com.example.data.model.PickupStationPolicy.GENERAL_POLICY_CLAUSES.forEach { clause ->
                                Text(text = clause, fontSize = 11.sp, lineHeight = 15.sp)
                            }
                            HorizontalDivider()
                            Text(
                                text = "UPDATED RETURN & REFUND POLICY (7-DAY REFUND • 24H RETURN)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                color = AccentGold
                            )
                            com.example.data.model.PickupStationPolicy.RETURN_POLICY_RULES.forEach { rule ->
                                val isMandate = rule == com.example.data.model.PickupStationPolicy.RETURN_POLICY_ENFORCEMENT_MANDATE
                                Text(
                                    text = if (isMandate) rule else "• $rule",
                                    fontSize = 10.5.sp,
                                    lineHeight = 14.5.sp,
                                    fontWeight = if (isMandate) FontWeight.Black else FontWeight.Normal,
                                    color = if (isMandate) Color(0xFFDC2626) else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                viewModel.acceptGeneralAndReturnPolicyAfterSignUp {
                                    Toast.makeText(context, "✅ Shoppapp General & Return Policy accepted!", Toast.LENGTH_LONG).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SuccessGreen,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("policy_i_read_and_accept_button")
                        ) {
                            Text("I READ AND ACCEPT", fontWeight = FontWeight.Black, fontSize = 13.sp)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun CustomerAccountMenuItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    badgeCount: Int = 0,
    statusBadgeText: String? = null,
    statusBadgeColor: Color = SuccessGreen,
    isInactive: Boolean = false
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isInactive) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            }
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isInactive) MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f) else accentColor.copy(alpha = 0.4f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = if (isInactive) 0.10f else 0.16f))
            ) {
                Icon(icon, contentDescription = title, tint = accentColor, modifier = Modifier.size(21.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp,
                    color = if (isInactive) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            if (!statusBadgeText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusBadgeColor.copy(alpha = 0.18f),
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    Text(
                        text = statusBadgeText,
                        color = statusBadgeColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            if (badgeCount > 0) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = SuccessGreen,
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    Text(
                        text = "✓ ${if (badgeCount > 99) "99+" else badgeCount}",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
