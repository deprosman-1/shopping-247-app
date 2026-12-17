package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.FlatShippingFeeConfig
import com.example.util.OrderSlipFormatter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalAtm
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Loyalty
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Share
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.window.Dialog
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.AppScreen
import com.example.MainViewModel
import com.example.data.model.CashlessEscrowState
import com.example.data.model.CashlessPaymentMode
import com.example.data.model.CheckoutPaymentOutcome
import com.example.data.model.CheckoutPaymentOutcomeState
import com.example.data.model.CreditVerificationStatus
import com.example.data.model.Customer
import com.example.data.model.CustomerDeliveryInfo
import com.example.data.model.DeliveryZoneOption
import com.example.data.model.EscrowStatus
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PartnerOrganization
import com.example.data.model.PaymentMethod
import com.example.data.model.SavedAddress
import com.example.data.model.SavedPaymentCard
import com.example.data.model.StoreProfileConfig
import com.example.data.model.UserWallet
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Checkbox
import com.example.ui.components.ChangeDeliveryAndPickupStationDialog
import com.example.ui.components.CustomerDeliveryOtpBanner
import com.example.ui.components.CustomerOneTimeVirtualAccountCard
import com.example.ui.components.DoorstepCashlessPaymentSheet
import com.example.ui.components.DualAxisScrollContainer
import com.example.ui.components.OneHourInspectionCountdownCard
import com.example.ui.components.OrderOneHourActionWindowCard
import com.example.ui.components.OrderProgressStepper
import com.example.ui.components.ZoomableImageDialog
import com.example.ui.theme.AccentGold
import com.example.ui.theme.CodOrange
import com.example.ui.theme.CyberCyan
import com.example.util.DeliveryZoneHelper
import com.example.util.MerchantAppLauncher
import com.example.util.PdfInvoiceExporter
import com.example.util.ProductImageHelper
import com.example.util.WhatsAppHelper
import com.example.util.WordInvoiceExporter
import android.content.Intent
import android.os.Message
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.OrderPickupBatch
import com.example.data.model.PaystackPaymentChannelMode
import com.example.data.model.PickupStation
import com.example.ui.components.PickupStationConditionsAndReturnPolicyCard
import com.example.ui.components.PickupStationSelectorSection
import com.example.ui.theme.MoniepointBlue
import com.example.ui.theme.OPayGreen
import com.example.ui.theme.PalmPayPurple
import com.example.ui.theme.PaystackNavy
import com.example.ui.theme.PaystackTeal
import com.example.ui.theme.PosPurple
import com.example.ui.theme.SuccessGreen
import com.example.util.StoreCurrency
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class CheckoutStep {
    SELECT_DELIVERY_CONDITION,                          // Step 1: SELECT DELIVERY CONDITIONS
    UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL,// Step 2: UPLOAD PAYMENT RECEIPT ORDER CONFIRMATION AND TOTAL
    PAYMENT_CONFIRMED_STATUS                            // Step 3: Payment Confirmed & Delivery Status (Then, appears the next page)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckoutScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentCustomer by viewModel.currentCustomer.collectAsState()
    val cartItems by viewModel.cartItems.collectAsState()
    val subtotal by viewModel.cartSubtotal.collectAsState()
    
    val deliveryOptions by viewModel.deliveryOptions.collectAsState()
    val storeProfile by viewModel.storeProfile.collectAsState()
    val partnerOrganizations by viewModel.partnerOrganizations.collectAsState()
    val activePartnerFolder = remember(cartItems, partnerOrganizations) {
        viewModel.resolvePartnerFolderForCart(cartItems)
    }
    val savedDeliveryInfo by viewModel.savedDeliveryInfo.collectAsState()
    val savedSenderName by viewModel.savedSenderName.collectAsState()
    val selectedDeliveryZone by viewModel.selectedDeliveryZone.collectAsState()
    val savedAddresses by viewModel.savedAddresses.collectAsState()
    val loyaltyAccount by viewModel.loyaltyAccount.collectAsState()
    val flatShippingConfig by viewModel.flatShippingFeeConfig.collectAsState()
    val isWideDualAxisMode by viewModel.isWideDualAxisMode.collectAsState()
    val pickupStations by viewModel.pickupStations.collectAsState()
    val selectedPickupState by viewModel.selectedPickupState.collectAsState()
    val selectedPickupStation by viewModel.selectedPickupStation.collectAsState()
    val pickupLateFeeNaira by viewModel.pickupLateFeeNaira.collectAsState()
    val vatPercent by viewModel.vatPercent.collectAsState()
    val selectedCurrency by viewModel.selectedCurrency.collectAsState()
    val selectedConditionId by viewModel.selectedDeliveryConditionId.collectAsState()
    var selectedDeliveryOption by remember { mutableStateOf<com.example.data.model.DeliveryOption?>(null) }

    LaunchedEffect(deliveryOptions, selectedConditionId) {
        if (deliveryOptions.isNotEmpty()) {
            val matched = deliveryOptions.firstOrNull { it.id == selectedConditionId }
            if (selectedDeliveryOption == null || matched != null) {
                selectedDeliveryOption = matched ?: deliveryOptions.first()
            }
        }
    }

    val baseOptionFee = selectedDeliveryOption?.price ?: 0.0
    val zoneFee = selectedDeliveryZone.fee
    val deliveryFee = if (flatShippingConfig.isActive) flatShippingConfig.amount else (baseOptionFee + zoneFee)
    val vatAmount = if (vatPercent > 0.0) (subtotal * (vatPercent / 100.0)) else 0.0
    val total = subtotal + deliveryFee + vatAmount
    var deliveryAmountsRevealed by rememberSaveable { mutableStateOf(false) }

    var hasManuallyEditedDelivery by rememberSaveable { mutableStateOf(false) }
    var fullName by remember {
        mutableStateOf(currentCustomer?.fullName?.takeIf { it.isNotBlank() } ?: savedDeliveryInfo.fullName)
    }
    var phone by remember {
        mutableStateOf(currentCustomer?.phoneNumber?.takeIf { it.isNotBlank() } ?: savedDeliveryInfo.phoneNumber)
    }
    var address by remember {
        mutableStateOf(currentCustomer?.deliveryAddress?.takeIf { it.isNotBlank() } ?: savedDeliveryInfo.deliveryAddress)
    }

    val checkoutSnapshot by viewModel.checkoutSnapshot.collectAsState()
    val userWallet by viewModel.userWallet.collectAsState()
    val savedPaymentCards by viewModel.savedPaymentCards.collectAsState()
    var selectedCashlessMode by rememberSaveable { mutableStateOf(CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT) }
    val selectedPaymentMethod = remember(selectedCashlessMode) {
        when (selectedCashlessMode) {
            CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT -> PaymentMethod.PAYSTACK
            CashlessPaymentMode.ONLINE_CARD_USSD, CashlessPaymentMode.SAVED_CARD -> PaymentMethod.SAVED_CARD
            CashlessPaymentMode.WALLET -> PaymentMethod.WALLET
            CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT, CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK -> PaymentMethod.CASH_ON_DELIVERY
        }
    }
    var useWalletBalance by rememberSaveable { mutableStateOf(checkoutSnapshot.useWalletBalance) }
    var saveCardForFuture by rememberSaveable { mutableStateOf(checkoutSnapshot.saveCardForFuture) }
    var senderName by remember {
        mutableStateOf(
            checkoutSnapshot.senderName.ifBlank {
                savedSenderName.ifBlank {
                    currentCustomer?.fullName?.takeIf { it.isNotBlank() } ?: savedDeliveryInfo.fullName
                }
            }
        )
    }
    var paymentReference by rememberSaveable {
        mutableStateOf(
            checkoutSnapshot.paymentReference.ifBlank {
                "REF-${System.currentTimeMillis().toString().takeLast(6)}"
            }
        )
    }
    val topPaystackUiState by viewModel.paystackCheckoutState.collectAsState()
    val checkoutOneTimeAccount by viewModel.checkoutOneTimeAccount.collectAsState()
    val checkoutSessionNonce by viewModel.checkoutSessionNonce.collectAsState()
    var lastConsumedCheckoutNonce by rememberSaveable { mutableStateOf(checkoutSessionNonce) }

    val initStepName = remember {
        CheckoutStep.entries.firstOrNull { it.name == checkoutSnapshot.stepName }?.name
            ?: if (checkoutSnapshot.pendingOrderId.isNotBlank()) {
                CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL.name
            } else {
                CheckoutStep.SELECT_DELIVERY_CONDITION.name
            }
    }
    var currentStepName by rememberSaveable { mutableStateOf(initStepName) }
    val currentStep = CheckoutStep.entries.firstOrNull { it.name == currentStepName } ?: CheckoutStep.SELECT_DELIVERY_CONDITION
    var isPlacingOrder by remember { mutableStateOf(false) }
    var activePaystackPortalSession by remember { mutableStateOf<Pair<String, String>?>(null) }
    var selectedPaystackChannelMode by rememberSaveable { mutableStateOf(PaystackPaymentChannelMode.ALL_CHANNELS) }
    var placedOrderId by rememberSaveable { mutableStateOf<String?>(null) }
    var placedOrderSnapshot by remember { mutableStateOf<Order?>(null) }
    var showRelocationDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.reloadPersistedCartIfEmpty()
        viewModel.resolveOrLinkCheckoutCustomerProfile(
            name = fullName,
            phone = phone,
            email = currentCustomer?.email.orEmpty()
        )
    }

    LaunchedEffect(
        currentStepName,
        selectedPaymentMethod,
        paymentReference,
        senderName,
        useWalletBalance,
        saveCardForFuture
    ) {
        if (currentStep != CheckoutStep.PAYMENT_CONFIRMED_STATUS) {
            viewModel.updateCheckoutSnapshot { snap ->
                snap.copy(
                    stepName = currentStepName,
                    paymentMethodName = selectedPaymentMethod.name,
                    paymentReference = paymentReference,
                    senderName = senderName,
                    receiptUri = "",
                    useWalletBalance = useWalletBalance,
                    saveCardForFuture = saveCardForFuture
                )
            }
        }
    }

    LaunchedEffect(checkoutSessionNonce, cartItems.size, placedOrderId, currentStepName) {
        val nonceChanged = checkoutSessionNonce != lastConsumedCheckoutNonce
        val hasNewCartItemsOnOldReceipt = cartItems.isNotEmpty() &&
            (placedOrderId != null || currentStep == CheckoutStep.PAYMENT_CONFIRMED_STATUS)
        if (nonceChanged || hasNewCartItemsOnOldReceipt) {
            lastConsumedCheckoutNonce = checkoutSessionNonce
            placedOrderId = null
            placedOrderSnapshot = null
            paymentReference = "REF-${System.currentTimeMillis().toString().takeLast(6)}"
            isPlacingOrder = false
            activePaystackPortalSession = null
            if (currentStep == CheckoutStep.PAYMENT_CONFIRMED_STATUS || nonceChanged) {
                currentStepName = CheckoutStep.SELECT_DELIVERY_CONDITION.name
            }
        }
    }

    LaunchedEffect(
        topPaystackUiState.isVerifiedPaid,
        topPaystackUiState.orderId,
        topPaystackUiState.purpose,
        cartItems.isEmpty()
    ) {
        if (topPaystackUiState.purpose == "ORDER_CHECKOUT" &&
            topPaystackUiState.isVerifiedPaid &&
            topPaystackUiState.orderId.isNotBlank() &&
            cartItems.isEmpty()
        ) {
            activePaystackPortalSession = null
            placedOrderId = topPaystackUiState.orderId
            currentStepName = CheckoutStep.PAYMENT_CONFIRMED_STATUS.name
        }
    }

    var appliedCheckoutBargainDiscount by remember { mutableStateOf(0.0) }
    var proposedCheckoutBargainInput by remember { mutableStateOf("") }
    var couponCodeInput by rememberSaveable { mutableStateOf("") }
    var appliedCouponCode by rememberSaveable { mutableStateOf("") }
    var couponDiscountAmount by remember { mutableStateOf(0.0) }
    var redeemLoyaltyPoints by rememberSaveable { mutableStateOf(false) }
    val maxRedeemablePts = remember(loyaltyAccount.pointsBalance, subtotal, couponDiscountAmount) {
        val remainingSub = (subtotal - couponDiscountAmount).coerceAtLeast(0.0)
        kotlin.math.floor(remainingSub / 50.0).toInt().coerceAtMost(loyaltyAccount.pointsBalance).coerceAtLeast(0)
    }
    val appliedLoyaltyPoints = if (redeemLoyaltyPoints) maxRedeemablePts else 0
    val loyaltyDiscountAmount = appliedLoyaltyPoints * 50.0
    val allOrders by viewModel.allOrders.collectAsState()
    val loyaltyOfferConfig by viewModel.adminLoyaltyOfferConfig.collectAsState()
    var claimSpecialLoyaltyOffer by rememberSaveable { mutableStateOf(false) }
    val preSpecialLoyaltySubtotal = (subtotal - couponDiscountAmount - loyaltyDiscountAmount).coerceAtLeast(0.0)
    val specialLoyaltyStatus = remember(
        loyaltyOfferConfig,
        allOrders,
        cartItems,
        phone,
        fullName,
        currentCustomer,
        preSpecialLoyaltySubtotal
    ) {
        viewModel.evaluateCustomerLoyaltyOffer(
            customerPhone = phone,
            customerName = fullName,
            cartItems = cartItems,
            currentCheckoutSubtotalBeforeLoyalty = preSpecialLoyaltySubtotal
        )
    }
    LaunchedEffect(specialLoyaltyStatus.isClaimBoxActivated) {
        if (!specialLoyaltyStatus.isClaimBoxActivated && claimSpecialLoyaltyOffer) {
            claimSpecialLoyaltyOffer = false
        }
    }
    val specialLoyaltyDiscountAmount = if (claimSpecialLoyaltyOffer && specialLoyaltyStatus.isClaimBoxActivated) {
        specialLoyaltyStatus.claimableAmount.coerceAtMost(preSpecialLoyaltySubtotal)
    } else 0.0
    val combinedLoyaltyDiscountAmount = loyaltyDiscountAmount + specialLoyaltyDiscountAmount
    val effectiveSpecialLoyaltyClaimed = specialLoyaltyDiscountAmount > 0.0
    val specialLoyaltyPriorOrderIds = if (effectiveSpecialLoyaltyClaimed) {
        specialLoyaltyStatus.qualifyingPriorOrderIds
    } else emptyList()
    val effectiveMerchandiseAfterPromoAndLoyalty = (subtotal - couponDiscountAmount - combinedLoyaltyDiscountAmount).coerceAtLeast(0.0)
    val effectiveBargainDiscount = appliedCheckoutBargainDiscount.coerceIn(0.0, effectiveMerchandiseAfterPromoAndLoyalty)
    val liveOrder = remember(placedOrderId, placedOrderSnapshot, allOrders) {
        placedOrderId?.let { id -> allOrders.find { it.orderId == id } } ?: placedOrderSnapshot
    }
    val activePendingOrder = remember(liveOrder, topPaystackUiState.orderId, checkoutSnapshot.pendingOrderId, allOrders) {
        val candidate = liveOrder ?: topPaystackUiState.orderId.takeIf { it.isNotBlank() }?.let { id ->
            allOrders.find { it.orderId == id }
        } ?: checkoutSnapshot.pendingOrderId.takeIf { it.isNotBlank() }?.let { id ->
            allOrders.find { it.orderId == id }
        }
        candidate?.takeIf { it.status != OrderStatus.CANCELLED }
    }
    val isResumingSubmittedOrder = remember(cartItems, activePendingOrder) {
        cartItems.isEmpty() &&
            activePendingOrder != null &&
            !activePendingOrder.isCreditAlertConfirmed &&
            activePendingOrder.creditVerificationStatus != CreditVerificationStatus.CONFIRMED_CREDITED
    }
    val finalPayableTotal = if (isResumingSubmittedOrder && activePendingOrder != null) {
        (activePendingOrder.totalAmount - activePendingOrder.walletAmountUsed).coerceAtLeast(0.0)
    } else {
        (effectiveMerchandiseAfterPromoAndLoyalty - effectiveBargainDiscount + deliveryFee + vatAmount).coerceAtLeast(0.0)
    }
    val customBargainTotalForSubmission: Double? = if (!isResumingSubmittedOrder && effectiveBargainDiscount > 0.0) finalPayableTotal else null

    LaunchedEffect(checkoutSnapshot.pendingOrderId) {
        if (checkoutSnapshot.pendingOrderId.isNotBlank() && cartItems.isEmpty()) {
            placedOrderId = checkoutSnapshot.pendingOrderId
            currentStepName = CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL.name
        }
    }

    LaunchedEffect(currentCustomer, savedDeliveryInfo, savedSenderName, activePendingOrder) {
        val pendingOrd = activePendingOrder?.takeIf { cartItems.isEmpty() }
        val autoName = pendingOrd?.customerName?.takeIf { it.isNotBlank() }
            ?: currentCustomer?.fullName?.takeIf { it.isNotBlank() }
            ?: savedDeliveryInfo.fullName
        val autoPhone = pendingOrd?.customerPhone?.takeIf { it.isNotBlank() }
            ?: currentCustomer?.phoneNumber?.takeIf { it.isNotBlank() }
            ?: savedDeliveryInfo.phoneNumber
        val autoAddress = pendingOrd?.deliveryAddress?.takeIf { it.isNotBlank() }
            ?: currentCustomer?.deliveryAddress?.takeIf { it.isNotBlank() }
            ?: savedDeliveryInfo.deliveryAddress
        val autoSender = savedSenderName.ifBlank { autoName }
        if (!hasManuallyEditedDelivery) {
            if (fullName.isBlank() && autoName.isNotBlank()) fullName = autoName
            if (phone.isBlank() && autoPhone.isNotBlank()) phone = autoPhone
            if (address.isBlank() && autoAddress.isNotBlank()) address = autoAddress
            if (senderName.isBlank() && autoSender.isNotBlank()) senderName = autoSender
        }
    }

    val nairaFormat = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply {
            maximumFractionDigits = 0
        }
    }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

    fun exitReceiptToHome() {
        placedOrderId = null
        placedOrderSnapshot = null
        currentStepName = CheckoutStep.SELECT_DELIVERY_CONDITION.name
        viewModel.completeAndResetCheckoutReceiptSession()
    }

    BackHandler {
        if (currentStep == CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL) {
            currentStepName = CheckoutStep.SELECT_DELIVERY_CONDITION.name
        } else if (currentStep == CheckoutStep.PAYMENT_CONFIRMED_STATUS) {
            exitReceiptToHome()
        } else {
            viewModel.navigateBack()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when (currentStep) {
                            CheckoutStep.SELECT_DELIVERY_CONDITION -> "SELECT DELIVERY CONDITIONS"
                            CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL -> "Order Confirmation & Total"
                            CheckoutStep.PAYMENT_CONFIRMED_STATUS -> "Payment & Delivery Status"
                        },
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (currentStep == CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL) {
                                currentStepName = CheckoutStep.SELECT_DELIVERY_CONDITION.name
                            } else if (currentStep == CheckoutStep.PAYMENT_CONFIRMED_STATUS) {
                                exitReceiptToHome()
                            } else {
                                viewModel.navigateBack()
                            }
                        },
                        modifier = Modifier.testTag("checkout_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (currentStep == CheckoutStep.PAYMENT_CONFIRMED_STATUS) {
                                exitReceiptToHome()
                            } else {
                                viewModel.navigateToHome()
                            }
                        },
                        modifier = Modifier.testTag("checkout_home_button")
                    ) {
                        Icon(Icons.Default.Home, contentDescription = "Home", tint = CyberCyan)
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
                    .then(if (isWideDualAxisMode) Modifier else Modifier.widthIn(max = 500.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                when (currentStep) {
                    CheckoutStep.SELECT_DELIVERY_CONDITION -> {
                        SelectDeliveryConditionStep(
                            deliveryOptions = deliveryOptions,
                            selectedOption = selectedDeliveryOption,
                            onSelectOption = {
                                selectedDeliveryOption = it
                                viewModel.selectDeliveryCondition(it.id)
                            },
                            deliveryZones = DeliveryZoneHelper.zones,
                            selectedZone = selectedDeliveryZone,
                            onSelectZone = { viewModel.selectDeliveryZone(it) },
                            savedAddresses = savedAddresses,
                            onQuickPickAddress = { addr ->
                                hasManuallyEditedDelivery = true
                                fullName = addr.recipientName
                                phone = addr.phoneNumber
                                address = addr.streetAddress
                                viewModel.selectDeliveryZone(DeliveryZoneHelper.findByName(addr.stateZone))
                                if (addr.pickupStationId.isNotBlank()) {
                                    pickupStations.firstOrNull { it.id == addr.pickupStationId && it.isActive }?.let {
                                        viewModel.selectPickupStation(it)
                                    }
                                }
                                viewModel.persistDeliveryInfoLocally(
                                    fullName = addr.recipientName,
                                    phoneNumber = addr.phoneNumber,
                                    deliveryAddress = addr.streetAddress
                                )
                                Toast.makeText(context, "Loaded ${addr.label} address & pickup hub!", Toast.LENGTH_SHORT).show()
                            },
                            onContinue = {
                                deliveryAmountsRevealed = true
                                currentStepName = CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL.name
                            },
                            subtotal = subtotal,
                            nairaFormat = nairaFormat,
                            autoFullName = fullName,
                            autoPhone = phone,
                            autoAddress = address,
                            flatShippingConfig = flatShippingConfig,
                            pickupStations = pickupStations,
                            selectedPickupState = selectedPickupState,
                            selectedPickupStation = selectedPickupStation,
                            pickupLateFeeNaira = pickupLateFeeNaira,
                            onSelectPickupState = { viewModel.selectPickupState(it) },
                            onSelectPickupStation = { viewModel.selectPickupStation(it) },
                            onOpenChangeLocation = { showRelocationDialog = true },
                            deliveryAmountsRevealed = deliveryAmountsRevealed
                        )
                    }

                    CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL -> {
                        UploadPaymentReceiptOrderConfirmationAndTotalStep(
                            cartItems = cartItems,
                            subtotal = subtotal,
                            deliveryOptions = deliveryOptions,
                            selectedDeliveryOption = selectedDeliveryOption,
                            deliveryFee = deliveryFee,
                            deliveryAmountsRevealed = deliveryAmountsRevealed,
                            flatShippingConfig = flatShippingConfig,
                            total = total,
                            fullName = fullName,
                            onFullNameChange = {
                                hasManuallyEditedDelivery = true
                                fullName = it
                                viewModel.persistDeliveryInfoLocally(fullName = it)
                            },
                            phone = phone,
                            onPhoneChange = {
                                hasManuallyEditedDelivery = true
                                phone = it
                                viewModel.persistDeliveryInfoLocally(phoneNumber = it)
                            },
                            address = address,
                            onAddressChange = {
                                hasManuallyEditedDelivery = true
                                address = it
                                viewModel.persistDeliveryInfoLocally(deliveryAddress = it)
                            },
                            selectedCashlessMode = selectedCashlessMode,
                            onSelectCashlessMode = { selectedCashlessMode = it },
                            selectedPaymentMethod = selectedPaymentMethod,
                            onSelectPaymentMethod = { method ->
                                selectedCashlessMode = when (method) {
                                    PaymentMethod.WALLET -> CashlessPaymentMode.WALLET
                                    PaymentMethod.SAVED_CARD -> CashlessPaymentMode.SAVED_CARD
                                    PaymentMethod.CASH_ON_DELIVERY -> CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT
                                    else -> CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT
                                }
                            },
                            senderName = senderName,
                            onSenderNameChange = {
                                senderName = it
                                viewModel.persistDeliveryInfoLocally(senderName = it)
                            },
                            paymentReference = paymentReference,
                            onPaymentReferenceChange = { paymentReference = it },
                            currentCustomer = currentCustomer,
                            hasSavedDelivery = (currentCustomer != null) || savedDeliveryInfo.fullName.isNotBlank() || savedDeliveryInfo.phoneNumber.isNotBlank() || savedDeliveryInfo.deliveryAddress.isNotBlank(),
                            nairaFormat = nairaFormat,
                            onSubmitOrder = {
                                if (isPlacingOrder) return@UploadPaymentReceiptOrderConfirmationAndTotalStep

                                if (fullName.isBlank() || phone.isBlank() || address.isBlank()) {
                                    Toast.makeText(context, "Please enter your Name, Phone and Delivery Address", Toast.LENGTH_SHORT).show()
                                    return@UploadPaymentReceiptOrderConfirmationAndTotalStep
                                }
                                val restoredItems = viewModel.reloadPersistedCartIfEmpty()
                                val pendingForResume = activePendingOrder?.takeIf {
                                    !it.isCreditAlertConfirmed &&
                                        it.creditVerificationStatus != CreditVerificationStatus.CONFIRMED_CREDITED &&
                                        it.status != OrderStatus.CANCELLED
                                }
                                if (restoredItems.isEmpty() && pendingForResume == null) {
                                    Toast.makeText(context, "Your cart is empty", Toast.LENGTH_SHORT).show()
                                    return@UploadPaymentReceiptOrderConfirmationAndTotalStep
                                }

                                isPlacingOrder = true
                                if (restoredItems.isEmpty() && pendingForResume != null) {
                                    viewModel.resumePaymentForSubmittedOrder(
                                        orderId = pendingForResume.orderId,
                                        cashlessMode = selectedCashlessMode,
                                        customerName = fullName,
                                        customerPhone = phone,
                                        deliveryAddress = address,
                                        deliveryZoneLabel = selectedDeliveryZone.zoneName,
                                        useWalletBalance = useWalletBalance || selectedCashlessMode == CashlessPaymentMode.WALLET
                                    ) { _, mergedOrder, psResult, statusMsg ->
                                        isPlacingOrder = false
                                        if (mergedOrder != null) {
                                            placedOrderSnapshot = mergedOrder
                                            placedOrderId = mergedOrder.orderId
                                            if (psResult != null && psResult.reference.isNotBlank()) {
                                                paymentReference = psResult.reference
                                            }
                                            if (selectedCashlessMode == CashlessPaymentMode.ONLINE_CARD_USSD &&
                                                psResult?.authorizationUrl?.isNotBlank() == true
                                            ) {
                                                activePaystackPortalSession = psResult.authorizationUrl to psResult.reference
                                            } else {
                                                currentStepName = CheckoutStep.PAYMENT_CONFIRMED_STATUS.name
                                            }
                                        }
                                        Toast.makeText(context, statusMsg, Toast.LENGTH_LONG).show()
                                    }
                                } else {
                                    val payableBeforeWallet = finalPayableTotal
                                    val walletAppliedAmt = if (useWalletBalance || selectedCashlessMode == CashlessPaymentMode.WALLET) {
                                        minOf(userWallet.balanceNaira, payableBeforeWallet).coerceAtLeast(0.0)
                                    } else 0.0

                                    viewModel.startCashlessPaystackOrder(
                                        customerName = fullName,
                                        customerEmail = currentCustomer?.email?.takeIf { it.isNotBlank() }
                                            ?: com.example.data.remote.PaystackGatewayService.formatShoppappCustomerEmail(phone),
                                        customerPhone = phone,
                                        deliveryAddress = address,
                                        deliveryZoneLabel = selectedDeliveryZone.zoneName,
                                        cashlessMode = selectedCashlessMode,
                                        deliveryConditionTitle = "${selectedDeliveryOption?.title ?: "Standard Delivery"} (${selectedDeliveryZone.zoneName} • ${selectedDeliveryZone.etaLabel})",
                                        deliveryFeeAmount = deliveryFee,
                                        vatAmount = vatAmount,
                                        customBargainTotal = customBargainTotalForSubmission,
                                        appliedCouponCode = appliedCouponCode,
                                        couponDiscountAmount = couponDiscountAmount,
                                        loyaltyPointsRedeemed = appliedLoyaltyPoints,
                                        loyaltyDiscountAmount = combinedLoyaltyDiscountAmount,
                                        specialLoyaltyOfferClaimed = effectiveSpecialLoyaltyClaimed,
                                        specialLoyaltyPriorOrderIds = specialLoyaltyPriorOrderIds,
                                        useWalletBalance = useWalletBalance || selectedCashlessMode == CashlessPaymentMode.WALLET,
                                        walletAppliedNaira = walletAppliedAmt
                                    ) { _, createdOrder, psResult, statusMsg ->
                                        isPlacingOrder = false
                                        if (createdOrder != null) {
                                            placedOrderSnapshot = createdOrder
                                            placedOrderId = createdOrder.orderId
                                            if (psResult != null && psResult.reference.isNotBlank()) {
                                                paymentReference = psResult.reference
                                            }
                                            if (selectedCashlessMode == CashlessPaymentMode.ONLINE_CARD_USSD &&
                                                psResult?.authorizationUrl?.isNotBlank() == true
                                            ) {
                                                activePaystackPortalSession = psResult.authorizationUrl to psResult.reference
                                            } else {
                                                currentStepName = CheckoutStep.PAYMENT_CONFIRMED_STATUS.name
                                            }
                                        }
                                        Toast.makeText(context, statusMsg, Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            onAutofill = {
                                val autoName = currentCustomer?.fullName?.takeIf { it.isNotBlank() } ?: savedDeliveryInfo.fullName
                                val autoPhone = currentCustomer?.phoneNumber?.takeIf { it.isNotBlank() } ?: savedDeliveryInfo.phoneNumber
                                val autoAddress = currentCustomer?.deliveryAddress?.takeIf { it.isNotBlank() } ?: savedDeliveryInfo.deliveryAddress
                                val autoSender = savedSenderName.ifBlank { autoName }
                                fullName = autoName
                                phone = autoPhone
                                address = autoAddress
                                if (senderName.isBlank() && autoSender.isNotBlank()) senderName = autoSender
                                hasManuallyEditedDelivery = false
                                viewModel.persistDeliveryInfoLocally(
                                    fullName = autoName,
                                    phoneNumber = autoPhone,
                                    deliveryAddress = autoAddress,
                                    senderName = autoSender
                                )
                                Toast.makeText(context, "Delivery information auto-filled!", Toast.LENGTH_SHORT).show()
                            },
                            onSavePermanent = {
                                viewModel.persistDeliveryInfoLocally(
                                    fullName = fullName,
                                    phoneNumber = phone,
                                    deliveryAddress = address,
                                    senderName = senderName
                                )
                                viewModel.saveCustomerDeliveryInfo(fullName, phone, address)
                                Toast.makeText(context, "Customer delivery details permanently saved!", Toast.LENGTH_SHORT).show()
                            },
                            isPlacingOrder = isPlacingOrder,
                            appliedBargainPrice = customBargainTotalForSubmission,
                            appliedBargainDiscount = effectiveBargainDiscount,
                            onBargainPriceApplied = { discountAmt, _, _ ->
                                appliedCheckoutBargainDiscount = discountAmt.coerceAtLeast(0.0)
                            },
                            proposedBargainInput = proposedCheckoutBargainInput,
                            onProposedBargainInputChange = { proposedCheckoutBargainInput = it },
                            couponCodeInput = couponCodeInput,
                            onCouponCodeInputChange = { couponCodeInput = it },
                            appliedCouponCode = appliedCouponCode,
                            couponDiscountAmount = couponDiscountAmount,
                            onApplyCoupon = { rawCode ->
                                val (coupon, feedback) = viewModel.validateCoupon(rawCode, subtotal)
                                if (coupon != null) {
                                    appliedCouponCode = coupon.code
                                    couponDiscountAmount = subtotal * (coupon.discountPercent / 100.0)
                                } else {
                                    appliedCouponCode = ""
                                    couponDiscountAmount = 0.0
                                }
                                Toast.makeText(context, feedback, Toast.LENGTH_LONG).show()
                            },
                            onClearCoupon = {
                                couponCodeInput = ""
                                appliedCouponCode = ""
                                couponDiscountAmount = 0.0
                            },
                            loyaltyPointsBalance = loyaltyAccount.pointsBalance,
                            redeemLoyaltyPoints = redeemLoyaltyPoints,
                            onToggleRedeemLoyalty = { redeemLoyaltyPoints = it },
                            loyaltyPointsRedeemed = appliedLoyaltyPoints,
                            loyaltyDiscountAmount = combinedLoyaltyDiscountAmount,
                            specialLoyaltyStatus = specialLoyaltyStatus,
                            claimSpecialLoyaltyOffer = claimSpecialLoyaltyOffer,
                            onToggleClaimSpecialLoyalty = { shouldClaim -> claimSpecialLoyaltyOffer = shouldClaim },
                            specialLoyaltyDiscountAmount = specialLoyaltyDiscountAmount,
                            specialLoyaltyPriorOrderIds = specialLoyaltyPriorOrderIds,
                            selectedDeliveryZone = selectedDeliveryZone,
                            savedAddresses = savedAddresses,
                            onQuickPickAddress = { addr ->
                                hasManuallyEditedDelivery = true
                                fullName = addr.recipientName
                                phone = addr.phoneNumber
                                address = addr.streetAddress
                                viewModel.selectDeliveryZone(DeliveryZoneHelper.findByName(addr.stateZone))
                                if (addr.pickupStationId.isNotBlank()) {
                                    pickupStations.firstOrNull { it.id == addr.pickupStationId && it.isActive }?.let {
                                        viewModel.selectPickupStation(it)
                                    }
                                }
                                viewModel.persistDeliveryInfoLocally(
                                    fullName = addr.recipientName,
                                    phoneNumber = addr.phoneNumber,
                                    deliveryAddress = addr.streetAddress
                                )
                                Toast.makeText(context, "Loaded ${addr.label} address & pickup hub!", Toast.LENGTH_SHORT).show()
                            },
                            storeProfile = storeProfile,
                            partnerFolder = activePartnerFolder,
                            selectedPaystackChannelMode = selectedPaystackChannelMode,
                            onSelectPaystackChannelMode = { selectedPaystackChannelMode = it },
                            onLaunchPaystackPortal = { authUrl, ref ->
                                activePaystackPortalSession = authUrl to ref
                            },
                            selectedCurrency = selectedCurrency,
                            vatPercent = vatPercent,
                            vatAmount = vatAmount,
                            selectedPickupStation = selectedPickupStation,
                            pickupLateFeeNaira = pickupLateFeeNaira,
                            userWallet = userWallet,
                            savedPaymentCards = savedPaymentCards,
                            useWalletBalance = useWalletBalance,
                            onToggleUseWalletBalance = { useWalletBalance = it },
                            saveCardForFuture = saveCardForFuture,
                            onToggleSaveCardForFuture = { saveCardForFuture = it },
                            activePendingOrder = activePendingOrder,
                            onPayWithSavedCard = { card ->
                                if (isPlacingOrder) return@UploadPaymentReceiptOrderConfirmationAndTotalStep
                                if (fullName.isBlank() || phone.isBlank() || address.isBlank()) {
                                    Toast.makeText(context, "Please enter Name, Phone & Delivery Address below first!", Toast.LENGTH_SHORT).show()
                                    return@UploadPaymentReceiptOrderConfirmationAndTotalStep
                                }
                                isPlacingOrder = true
                                val restoredItems = viewModel.reloadPersistedCartIfEmpty()
                                val pendingForResume = activePendingOrder?.takeIf {
                                    !it.isCreditAlertConfirmed &&
                                        it.creditVerificationStatus != CreditVerificationStatus.CONFIRMED_CREDITED &&
                                        it.status != OrderStatus.CANCELLED
                                }
                                if (restoredItems.isEmpty() && pendingForResume != null) {
                                    viewModel.resumeSavedCardPaymentForSubmittedOrder(
                                        orderId = pendingForResume.orderId,
                                        savedCard = card,
                                        useWalletBalance = useWalletBalance
                                    ) { _, cardOrder, cardMsg ->
                                        isPlacingOrder = false
                                        if (cardOrder != null) {
                                            placedOrderSnapshot = cardOrder
                                            placedOrderId = cardOrder.orderId
                                            currentStepName = CheckoutStep.PAYMENT_CONFIRMED_STATUS.name
                                        }
                                        Toast.makeText(context, cardMsg, Toast.LENGTH_LONG).show()
                                    }
                                } else {
                                    val pTotal = finalPayableTotal
                                    val wAmt = if (useWalletBalance) minOf(userWallet.balanceNaira, pTotal).coerceAtLeast(0.0) else 0.0
                                    viewModel.payWithSavedCardOneClick(
                                        savedCard = card,
                                        customerName = fullName,
                                        customerPhone = phone,
                                        deliveryAddress = address,
                                        deliveryConditionTitle = "${selectedDeliveryOption?.title ?: "Standard Delivery"} (${selectedDeliveryZone.zoneName} • ${selectedDeliveryZone.etaLabel})",
                                        deliveryFeeAmount = deliveryFee,
                                        vatAmount = vatAmount,
                                        customBargainTotal = customBargainTotalForSubmission,
                                        appliedCouponCode = appliedCouponCode,
                                        couponDiscountAmount = couponDiscountAmount,
                                        loyaltyPointsRedeemed = appliedLoyaltyPoints,
                                        loyaltyDiscountAmount = combinedLoyaltyDiscountAmount,
                                        specialLoyaltyOfferClaimed = effectiveSpecialLoyaltyClaimed,
                                        specialLoyaltyPriorOrderIds = specialLoyaltyPriorOrderIds,
                                        useWalletBalance = useWalletBalance,
                                        walletAppliedNaira = wAmt
                                    ) { _, cardOrder, cardMsg ->
                                        isPlacingOrder = false
                                        if (cardOrder != null) {
                                            placedOrderSnapshot = cardOrder
                                            placedOrderId = cardOrder.orderId
                                            currentStepName = CheckoutStep.PAYMENT_CONFIRMED_STATUS.name
                                        }
                                        Toast.makeText(context, cardMsg, Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            onOpenChangeLocation = { showRelocationDialog = true },
                            viewModel = viewModel
                        )
                    }

                    CheckoutStep.PAYMENT_CONFIRMED_STATUS -> {
                        PaymentConfirmedStatusStep(
                            order = liveOrder,
                            storeProfile = storeProfile,
                            savedDeliveryInfo = savedDeliveryInfo,
                            currentCustomer = currentCustomer,
                            nairaFormat = nairaFormat,
                            dateFormat = dateFormat,
                            viewModel = viewModel,
                            onDone = {
                                placedOrderId = null
                                placedOrderSnapshot = null
                                currentStepName = CheckoutStep.SELECT_DELIVERY_CONDITION.name
                                viewModel.finishCheckoutAndOpenOrders()
                            },
                            onContinueShopping = {
                                exitReceiptToHome()
                            },
                            onReturnToCheckout = {
                                val pendingId = liveOrder?.orderId ?: placedOrderId ?: placedOrderSnapshot?.orderId
                                if (!pendingId.isNullOrBlank()) {
                                    placedOrderId = pendingId
                                    viewModel.updateCheckoutSnapshot { snap ->
                                        snap.copy(
                                            pendingOrderId = pendingId,
                                            stepName = CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL.name
                                        )
                                    }
                                }
                                currentStepName = CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL.name
                            }
                        )
                    }
                }
            }
        }
    }

    activePaystackPortalSession?.let { (portalAuthUrl, portalReference) ->
        PaystackPortalWebViewDialog(
            authUrl = portalAuthUrl,
            reference = portalReference,
            onDismissReturnToCheckout = {
                activePaystackPortalSession = null
                val pendingId = placedOrderId ?: placedOrderSnapshot?.orderId ?: topPaystackUiState.orderId.takeIf { it.isNotBlank() }
                if (!pendingId.isNullOrBlank()) {
                    placedOrderId = pendingId
                    viewModel.updateCheckoutSnapshot { snap ->
                        snap.copy(
                            pendingOrderId = pendingId,
                            stepName = CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL.name
                        )
                    }
                }
                currentStepName = CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL.name
            },
            onCallbackDetectedAndVerify = { detectedRef ->
                activePaystackPortalSession = null
                val targetOrdId = placedOrderId ?: topPaystackUiState.orderId.ifBlank { null }
                viewModel.verifyPaystackPayment(
                    reference = detectedRef.ifBlank { portalReference },
                    orderId = targetOrdId
                ) { _, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    if (!targetOrdId.isNullOrBlank()) {
                        placedOrderId = targetOrdId
                        currentStepName = CheckoutStep.PAYMENT_CONFIRMED_STATUS.name
                    }
                }
            },
            onOpenInBrowserFallback = { fallbackUrl ->
                activePaystackPortalSession = null
                com.example.util.WebPortalExporter.openExternalUrl(context, fallbackUrl)
            }
        )
    }

    if (showRelocationDialog) {
        ChangeDeliveryAndPickupStationDialog(
            initialFullName = fullName,
            initialPhone = phone,
            initialAddress = address,
            stations = pickupStations,
            initialStation = selectedPickupStation,
            onDismiss = { showRelocationDialog = false },
            onConfirmRelocation = { updatedName, updatedPhone, newAddress, newStation ->
                val resolvedName = updatedName.ifBlank { fullName }
                val resolvedPhone = updatedPhone.ifBlank { phone }
                viewModel.updateDeliveryAddressAndPickupStationForRelocation(
                    fullName = resolvedName,
                    phoneNumber = resolvedPhone,
                    newDeliveryAddress = newAddress,
                    newPickupStation = newStation,
                    keepPickupDeliveryZone = (selectedDeliveryZone.id == "zone_pickup")
                ) { _, msg ->
                    hasManuallyEditedDelivery = true
                    fullName = resolvedName
                    phone = resolvedPhone
                    address = newAddress
                    showRelocationDialog = false
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
            }
        )
    }
}

// ==============================================================
// STEP 0: SELECT DELIVERY CONDITION
// ==============================================================
@Composable
private fun SelectDeliveryConditionStep(
    deliveryOptions: List<com.example.data.model.DeliveryOption>,
    selectedOption: com.example.data.model.DeliveryOption?,
    onSelectOption: (com.example.data.model.DeliveryOption) -> Unit,
    deliveryZones: List<DeliveryZoneOption>,
    selectedZone: DeliveryZoneOption,
    onSelectZone: (DeliveryZoneOption) -> Unit,
    savedAddresses: List<SavedAddress> = emptyList(),
    onQuickPickAddress: (SavedAddress) -> Unit = {},
    onContinue: () -> Unit,
    subtotal: Double,
    nairaFormat: NumberFormat,
    autoFullName: String = "",
    autoPhone: String = "",
    autoAddress: String = "",
    flatShippingConfig: FlatShippingFeeConfig = FlatShippingFeeConfig(),
    pickupStations: List<PickupStation> = emptyList(),
    selectedPickupState: String = "Lagos",
    selectedPickupStation: PickupStation = DeliveryZoneHelper.defaultPickupStations.first(),
    pickupLateFeeNaira: Double = com.example.data.model.PickupStationPolicy.DEFAULT_LATE_PICKUP_FEE_NAIRA,
    onSelectPickupState: (String) -> Unit = {},
    onSelectPickupStation: (PickupStation) -> Unit = {},
    onOpenChangeLocation: () -> Unit = {},
    deliveryAmountsRevealed: Boolean = false
) {
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.LocalShipping, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "SELECT DELIVERY CONDITIONS",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Choose your preferred delivery location or VIP package option. The fee will be added to your order subtotal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Automatically display saved Customer Delivery Information on the delivery page
        if (autoFullName.isNotBlank() || autoPhone.isNotBlank() || autoAddress.isNotBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = SuccessGreen.copy(alpha = 0.08f)),
                border = BorderStroke(1.2.dp, SuccessGreen.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auto_customer_delivery_info_card")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "CUSTOMER DELIVERY INFORMATION (AUTO-FILLED)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Black,
                            color = SuccessGreen
                        )
                    }
                    if (autoFullName.isNotBlank()) {
                        Text(text = "Recipient: $autoFullName", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    }
                    if (autoPhone.isNotBlank()) {
                        Text(text = "Phone: $autoPhone", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                    if (autoAddress.isNotBlank()) {
                        Text(text = "Address: $autoAddress", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        text = "Nearest Pickup Hub: ${selectedPickupStation.stationName} (${selectedPickupStation.state})",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = CyberCyan
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = onOpenChangeLocation,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CyberCyan),
                        border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.65f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("checkout_step1_change_delivery_pickup_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.EditLocationAlt,
                            contentDescription = "Change Delivery or Pickup Station",
                            tint = CyberCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Change Delivery / Pickup Station",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = CyberCyan
                        )
                    }
                }
            }
        } else {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpenChangeLocation,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CyberCyan),
                border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.65f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("checkout_step1_change_delivery_pickup_button")
            ) {
                Icon(
                    imageVector = Icons.Default.EditLocationAlt,
                    contentDescription = "Change Delivery or Pickup Station",
                    tint = CyberCyan,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Change Delivery / Pickup Station",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = CyberCyan
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        deliveryOptions.forEach { option ->
            val isSelected = selectedOption?.id == option.id
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f) else MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .clickable { onSelectOption(option) }
                    .testTag("delivery_option_${option.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = isSelected,
                        onClick = { onSelectOption(option) }
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = option.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (option.description.isNotBlank()) {
                            Text(
                                text = option.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (option.rules.isNotBlank()) {
                            Text(
                                text = "Rules: ${option.rules}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AccentGold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (option.price == 0.0) "FREE" else nairaFormat.format(option.price),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Black,
                        color = if (option.price == 0.0) SuccessGreen else MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (savedAddresses.isNotEmpty()) {
            Text(
                text = "Quick-Pick Saved Address:",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = CyberCyan
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                savedAddresses.forEach { addr ->
                    FilterChip(
                        selected = autoAddress.equals(addr.streetAddress, ignoreCase = true),
                        onClick = { onQuickPickAddress(addr) },
                        leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("${addr.label} (${addr.stateZone})", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CyberCyan.copy(alpha = 0.08f),
            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DELIVERY ZONE & ETA CALCULATOR",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Black,
                        color = CyberCyan
                    )
                    Text(
                        text = selectedZone.etaLabel,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = SuccessGreen
                    )
                }
                deliveryZones.forEach { zone ->
                    val zoneSelected = selectedZone.id == zone.id
                    Surface(
                        onClick = { onSelectZone(zone) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (zoneSelected) CyberCyan.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(if (zoneSelected) 1.5.dp else 1.dp, if (zoneSelected) CyberCyan else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delivery_zone_${zone.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = zoneSelected, onClick = { onSelectZone(zone) })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(zone.zoneName, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text("${zone.statesSummary} • ETA: ${zone.etaLabel}", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = if (zone.fee == 0.0) "FREE" else nairaFormat.format(zone.fee),
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp,
                                color = if (zone.fee == 0.0) SuccessGreen else CyberCyan
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (selectedZone.id == "zone_pickup") {
            PickupStationSelectorSection(
                stations = pickupStations,
                selectedState = selectedPickupState,
                selectedStation = selectedPickupStation,
                onSelectState = onSelectPickupState,
                onSelectStation = onSelectPickupStation
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        PickupStationConditionsAndReturnPolicyCard(
            lateFeeNaira = pickupLateFeeNaira,
            initiallyExpanded = selectedZone.id == "zone_pickup"
        )

        Spacer(modifier = Modifier.height(16.dp))

        if (flatShippingConfig.isActive) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SuccessGreen.copy(alpha = 0.12f),
                border = BorderStroke(1.5.dp, SuccessGreen),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .testTag("checkout_flat_shipping_active_banner")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "FLAT SHIPPING FEE ACTIVE",
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            color = SuccessGreen
                        )
                        Text(
                            text = "Admin has activated a unified flat shipping rate across your order.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = if (flatShippingConfig.amount == 0.0) "FREE" else nairaFormat.format(flatShippingConfig.amount),
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp,
                        color = SuccessGreen
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        val combinedDeliveryFee = if (flatShippingConfig.isActive) {
            flatShippingConfig.amount
        } else {
            (selectedOption?.price ?: 0.0) + selectedZone.fee
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = CyberCyan.copy(alpha = 0.08f),
            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
                .testTag("step1_delivery_proceed_hint")
        ) {
            Text(
                text = "Tap below to reveal itemized delivery fees attached to each shipping condition and combine them with promo, bargain, and loyalty offers at checkout.",
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(10.dp)
            )
        }
        Button(
            onClick = onContinue,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("continue_to_summary_button"),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Text(
                text = "Proceed with Delivery Amount (${if (combinedDeliveryFee == 0.0) "FREE" else nairaFormat.format(combinedDeliveryFee)} • ${selectedZone.etaLabel})",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(Icons.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
        }

        Spacer(modifier = Modifier.height(30.dp))
    }
}




// ==============================================================
// STEP 3: PAYMENT CONFIRMATION & OFFICIAL RECORD (TWO-PHASE LIVE)
// ==============================================================
@Composable
private fun PaymentConfirmedStatusStep(
    order: Order?,
    storeProfile: StoreProfileConfig = StoreProfileConfig(),
    savedDeliveryInfo: CustomerDeliveryInfo = CustomerDeliveryInfo(),
    currentCustomer: Customer? = null,
    nairaFormat: NumberFormat,
    dateFormat: SimpleDateFormat,
    viewModel: MainViewModel,
    onDone: () -> Unit,
    onContinueShopping: () -> Unit,
    onReturnToCheckout: () -> Unit = onContinueShopping
) {
    val context = LocalContext.current
    val checkoutOneTimeAcct by viewModel.checkoutOneTimeAccount.collectAsState()
    val checkoutPaymentOutcomes by viewModel.checkoutPaymentOutcomes.collectAsState()
    val topPaystackState by viewModel.paystackCheckoutState.collectAsState()
    var activeDoorstepPortalSession by remember { mutableStateOf<Pair<String, String>?>(null) }

    val creditStatus = order?.creditVerificationStatus ?: CreditVerificationStatus.PENDING_CREDIT
    val paymentOutcome = remember(order, topPaystackState, checkoutPaymentOutcomes) {
        viewModel.resolveOrderPaymentOutcome(order, topPaystackState)
    }
    val isConfirmed = paymentOutcome.outcome == CheckoutPaymentOutcome.PAYMENT_COMPLETED ||
        (order?.isCreditAlertConfirmed == true) ||
        creditStatus == CreditVerificationStatus.CONFIRMED_CREDITED ||
        order?.status == OrderStatus.VERIFIED ||
        order?.status == OrderStatus.CONFIRMED ||
        order?.status == OrderStatus.OUT_FOR_DELIVERY ||
        order?.status == OrderStatus.DELIVERED
    val isDoorstep = order?.paymentMethod == PaymentMethod.CASH_ON_DELIVERY
    val isFailedOutcome = paymentOutcome.outcome == CheckoutPaymentOutcome.FAILED_TRANSACTION
    val isInconclusiveOutcome = paymentOutcome.outcome == CheckoutPaymentOutcome.PAYMENT_INCONCLUSIVE
    val isFailedUncredited = (creditStatus == CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED && !isConfirmed) || isFailedOutcome
    val isNetworkDelayed = (creditStatus == CreditVerificationStatus.NETWORK_DELAYED_PENDING && !isConfirmed) || isInconclusiveOutcome

    val themeColor = when {
        isConfirmed -> SuccessGreen
        isFailedOutcome || isFailedUncredited -> Color(0xFFDC2626)
        isInconclusiveOutcome || isNetworkDelayed -> AccentGold
        else -> PaystackTeal
    }
    val statusBg = themeColor.copy(alpha = 0.12f)
    val statusBorder = themeColor.copy(alpha = 0.55f)
    var targetRecipientSelected by remember { mutableStateOf(true) }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        border = BorderStroke(1.5.dp, statusBorder),
        modifier = Modifier.fillMaxWidth().testTag("payment_confirmed_status_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                onClick = {
                    targetRecipientSelected = true
                    Toast.makeText(context, "✓ ${storeProfile.storeName} Official Settlement Merchant", Toast.LENGTH_SHORT).show()
                },
                shape = RoundedCornerShape(14.dp),
                color = if (targetRecipientSelected) SuccessGreen.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.5.dp, if (targetRecipientSelected) SuccessGreen else AccentGold),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .testTag("checkout_target_recipient_logo")
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Image(
                            painter = painterResource(id = R.drawable.shopping_logo_icon_1794752250458),
                            contentDescription = "Shoppapp Official Recipient Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "${storeProfile.storeName} • PAYSTACK ESCROW MERCHANT",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.4.sp
                            )
                            Text(
                                text = "100% Cashless Automated Webhook & Split Settlement",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SuccessGreen
                    ) {
                        Text(
                            text = "VERIFIED ✓",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Dedicated Outcome Page Banner: Payment Completed vs Payment Inconclusive vs Failed Transaction
            val outcomeBannerTag = when (paymentOutcome.outcome) {
                CheckoutPaymentOutcome.PAYMENT_COMPLETED -> "payment_completed_page"
                CheckoutPaymentOutcome.PAYMENT_INCONCLUSIVE -> "payment_inconclusive_page"
                CheckoutPaymentOutcome.FAILED_TRANSACTION -> "payment_failed_transaction_page"
                CheckoutPaymentOutcome.AWAITING_PAYMENT -> "payment_awaiting_page"
            }
            val outcomeHeaderTitle = when (paymentOutcome.outcome) {
                CheckoutPaymentOutcome.PAYMENT_COMPLETED -> "Payment Completed"
                CheckoutPaymentOutcome.PAYMENT_INCONCLUSIVE -> "Payment Inconclusive"
                CheckoutPaymentOutcome.FAILED_TRANSACTION -> "Failed Transaction"
                CheckoutPaymentOutcome.AWAITING_PAYMENT -> when {
                    isDoorstep -> "Pay on Arrival — Awaiting Doorstep Payment"
                    else -> "Awaiting Paystack Instant Transfer"
                }
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = statusBg,
                border = BorderStroke(1.5.dp, statusBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(outcomeBannerTag)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = themeColor.copy(alpha = 0.18f),
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = when {
                                    isConfirmed -> Icons.Default.Verified
                                    isFailedOutcome || isFailedUncredited -> Icons.Default.Warning
                                    else -> Icons.Default.Schedule
                                },
                                contentDescription = outcomeHeaderTitle,
                                tint = themeColor,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }

                    Text(
                        text = outcomeHeaderTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center,
                        color = themeColor
                    )

                    Text(
                        text = paymentOutcome.headline,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = when {
                            isConfirmed ->
                                "Paystack & ${storeProfile.storeName} have received and processed both your order and exact payment (${nairaFormat.format(order?.totalAmount ?: paymentOutcome.expectedNaira)}). Funds are locked in 1-Hour Product Inspection Escrow."
                            paymentOutcome.outcome == CheckoutPaymentOutcome.FAILED_TRANSACTION ->
                                paymentOutcome.detailMessage.ifBlank {
                                    if (paymentOutcome.isNetworkDisruption) {
                                        "Network delays or disruption prevented Paystack from completing your transaction. No goods have been dispatched; tap Retry Payment or switch channels."
                                    } else {
                                        "Transaction declined (gateway decline or paid amount did not equal exact stated payable of ${nairaFormat.format(order?.totalAmount ?: paymentOutcome.expectedNaira)})."
                                    }
                                }
                            paymentOutcome.outcome == CheckoutPaymentOutcome.PAYMENT_INCONCLUSIVE ->
                                paymentOutcome.detailMessage.ifBlank {
                                    "Paystack has received your order request and payment confirmation is still processing / inconclusive. Tap 'Re-Verify Paystack Payment' below to check live gateway confirmation."
                                }
                            isDoorstep ->
                                "Order reserved as awaiting_arrival_payment. When your rider arrives, inspect the sealed parcel and pay the exact amount via 1-Time Virtual Account or Doorstep QR / SMS Link."
                            else ->
                                "Transfer the exact Naira amount (${nairaFormat.format(order?.totalAmount ?: 0.0)}) into the 1-Time Paystack Account within 30:00. Payments below or above the stated payable amount are automatically declined."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    val isMismatch = paymentOutcome.outcome == CheckoutPaymentOutcome.FAILED_TRANSACTION &&
                        (
                            paymentOutcome.isAmountMismatch ||
                                (paymentOutcome.paidNaira > 0.0 && kotlin.math.abs(paymentOutcome.paidNaira - paymentOutcome.expectedNaira) > 0.5)
                            )
                    if (isMismatch) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFDC2626).copy(alpha = 0.14f),
                            border = BorderStroke(1.5.dp, Color(0xFFDC2626)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("payment_restricted_alert")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "PAYMENT RESTRICTED",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFDC2626),
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "PAY COMPLETE AMOUNT (${nairaFormat.format(paymentOutcome.expectedNaira)})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFB91C1C),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.testTag("pay_complete_amount_alert")
                                )
                                Text(
                                    text = "Exact Payable Enforcement: Expected ${nairaFormat.format(paymentOutcome.expectedNaira)} vs Received ${nairaFormat.format(paymentOutcome.paidNaira)}. Underpayments & overpayments are declined and auto-reversed by Paystack.",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFDC2626),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    if (paymentOutcome.outcome == CheckoutPaymentOutcome.PAYMENT_INCONCLUSIVE && order != null && order.paymentReference.isNotBlank()) {
                        Button(
                            onClick = {
                                viewModel.verifyPaystackPayment(order.paymentReference, order.orderId) { _, msg ->
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = Color.Black),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("reverify_inconclusive_payment_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Re-Verify Paystack Payment", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Re-Verify Paystack Payment", fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }

                    if (paymentOutcome.outcome == CheckoutPaymentOutcome.FAILED_TRANSACTION) {
                        Button(
                            onClick = {
                                viewModel.dismissPaystackPendingState()
                                onReturnToCheckout()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("retry_failed_transaction_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Retry Failed Transaction", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry Payment / Switch Network Channel", fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (order != null && !isConfirmed && !isDoorstep) {
                val acctNum = order.virtualAccountNumber.ifBlank { checkoutOneTimeAcct?.accountNumber.orEmpty() }
                if (acctNum.isNotBlank()) {
                    CustomerOneTimeVirtualAccountCard(
                        bankName = order.virtualBankName.ifBlank { checkoutOneTimeAcct?.bankName ?: "Paystack-Titan" },
                        accountNumber = acctNum,
                        accountName = order.virtualAccountName.ifBlank { checkoutOneTimeAcct?.accountName ?: storeProfile.storeName },
                        amountNaira = order.totalAmount,
                        expiresAtMs = order.virtualAccountExpiresAtMs.takeIf { it > 0L }
                            ?: checkoutOneTimeAcct?.expiresAtMs?.takeIf { it > 0L }
                            ?: (System.currentTimeMillis() + MainViewModel.ONE_TIME_VIRTUAL_ACCOUNT_MS),
                        reference = order.paymentReference,
                        isPaymentConfirmed = false,
                        storeName = storeProfile.storeName,
                        onCheckStatus = {
                            if (order.paymentReference.isNotBlank()) {
                                viewModel.verifyPaystackPayment(order.paymentReference, order.orderId) { _, msg ->
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            if (order != null && isDoorstep) {
                DoorstepCashlessPaymentSheet(
                    order = order,
                    onGenerateDoorstepChannel = { mode ->
                        viewModel.generateDoorstepPaystackPayment(order.orderId, mode) { _, _, msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    },
                    onCheckPaymentStatus = {
                        if (order.paymentReference.isNotBlank()) {
                            viewModel.verifyPaystackPayment(order.paymentReference, order.orderId) { _, msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    onOpenPaystackUrl = { url, ref ->
                        activeDoorstepPortalSession = url to ref
                    },
                    storeProfile = storeProfile
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (order != null) {
                CustomerDeliveryOtpBanner(order = order)
                if (order.cashlessState == CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY && order.customerDeliveryOtpPlain.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                }
                OneHourInspectionCountdownCard(
                    order = order,
                    onVerifyReleaseEarly = {
                        viewModel.verifyProductAndReleaseEscrowEarly(order.orderId) { _, msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    },
                    onFreezeDisputeWithPhoto = { cat, reason, photoUri ->
                        viewModel.freezeEscrowDisputeWithinOneHour(
                            orderId = order.orderId,
                            faultCategory = cat,
                            reason = reason,
                            photoUri = photoUri
                        ) { _, msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = statusBg,
                border = BorderStroke(1.dp, statusBorder)
            ) {
                Text(
                    text = when {
                        isConfirmed -> "● ${order?.cashlessState?.label ?: "PAYMENT CONFIRMED — LOCKED IN ESCROW"} ✓"
                        isFailedUncredited -> "● FAILED OR EXPIRED"
                        isDoorstep -> "● AWAITING DOORSTEP DIGITAL SETTLEMENT"
                        else -> "● WAITING FOR PAYSTACK TRANSFER..."
                    },
                    color = themeColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            if (!isConfirmed) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        if (order?.paymentReference?.isNotBlank() == true) {
                            viewModel.dismissPaystackPendingState()
                        }
                        onReturnToCheckout()
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, themeColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("checkout_try_another_gateway_button")
                ) {
                    Text(
                        text = "Try Another Payment Mode",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = themeColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            OrderProgressStepper(
                status = order?.status ?: OrderStatus.PENDING_VERIFICATION,
                creditVerificationStatus = creditStatus
            )

            Spacer(modifier = Modifier.height(18.dp))

            // TRANSFERRED INVOICE DATA: ORDER DETAILS & TIMESTAMP
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Order Reference Number", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(order?.orderId ?: "ORD-SUCCESS", fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                            IconButton(
                                onClick = {
                                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cb.setPrimaryClip(ClipData.newPlainText("Order ID", order?.orderId ?: ""))
                                    Toast.makeText(context, "Copied Order Number!", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.size(24.dp).padding(start = 4.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy Order ID", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Order Date & Time", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(dateFormat.format(Date(order?.createdAt ?: System.currentTimeMillis())), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val displayCustomerName = order?.customerName?.takeIf { it.isNotBlank() }
                ?: currentCustomer?.fullName?.takeIf { it.isNotBlank() }
                ?: savedDeliveryInfo.fullName.ifBlank { "Customer" }
            val displayCustomerPhone = order?.customerPhone?.takeIf { it.isNotBlank() }
                ?: currentCustomer?.phoneNumber?.takeIf { it.isNotBlank() }
                ?: savedDeliveryInfo.phoneNumber.ifBlank { "Verified Phone" }
            val displayCustomerAddress = order?.deliveryAddress?.takeIf { it.isNotBlank() }
                ?: currentCustomer?.deliveryAddress?.takeIf { it.isNotBlank() }
                ?: savedDeliveryInfo.deliveryAddress.ifBlank { "Address" }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Customer Profile & Delivery Details", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Customer Name", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(displayCustomerName, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Contact Phone", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(displayCustomerPhone, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Delivery Destination", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = displayCustomerAddress,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            modifier = Modifier.widthIn(max = 220.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // OFFICIAL PAYMENT SETTLEMENT DETAILS
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Payment & Escrow Settlement", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Cashless Channel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(order?.cashlessPaymentMode?.title ?: order?.paymentMethod?.title ?: "Paystack", fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Paystack Reference", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(order?.paymentReference ?: "REF-OFFICIAL", fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // ORDERED ITEMS BREAKDOWN
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ShoppingBag, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Purchased Items Summary", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Spacer(modifier = Modifier.height(8.dp))

                    val parsedSlip = remember(order) { order?.let { OrderSlipFormatter.parseOrderSlipDetails(it) } }
                    if (parsedSlip != null && parsedSlip.items.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            parsedSlip.items.forEachIndexed { idx, line ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        text = "${idx + 1}. ${line.titleAndSpecs}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (line.lineTotalText.isNotBlank()) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = line.lineTotalText,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Black,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                if (idx < parsedSlip.items.size - 1) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                                }
                            }
                        }
                    } else {
                        Text(
                            text = order?.itemsSummary?.ifBlank { "Registered in order archive." } ?: "Registered in order archive.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // FINANCIAL TOTAL BREAKDOWN
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (isConfirmed) "SUM TOTAL PAID" else "ORDER TOTAL",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = if (isConfirmed) MaterialTheme.colorScheme.primary else themeColor
                            )
                            Text("Official Settlement Amount", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                        }
                        Text(
                            text = nairaFormat.format(order?.totalAmount ?: 0.0),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black,
                            color = if (isConfirmed) SuccessGreen else themeColor
                        )
                    }
                }
            }

            if (order != null) {
                val checkoutCatalog by viewModel.allProducts.collectAsState()
                Spacer(modifier = Modifier.height(12.dp))
                OrderOneHourActionWindowCard(
                    order = order,
                    catalogProducts = checkoutCatalog,
                    onSubstituteOrder = { prod, note ->
                        viewModel.substituteOrModifyOrderWithinOneHour(
                            orderId = order.orderId,
                            substituteProduct = prod,
                            note = note
                        ) { _, msg -> Toast.makeText(context, msg, Toast.LENGTH_LONG).show() }
                    },
                    onEditOrderDetails = { addr, note ->
                        viewModel.substituteOrModifyOrderWithinOneHour(
                            orderId = order.orderId,
                            deliveryAddressOverride = addr,
                            note = note
                        ) { _, msg -> Toast.makeText(context, msg, Toast.LENGTH_LONG).show() }
                    },
                    onCancelOrder = { reason ->
                        viewModel.cancelCustomerOrder(order.orderId, reason) { _, msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    }
                )
            }

            activeDoorstepPortalSession?.let { (portalUrl, portalRef) ->
                PaystackPortalWebViewDialog(
                    authUrl = portalUrl,
                    reference = portalRef,
                    onDismissReturnToCheckout = { activeDoorstepPortalSession = null },
                    onCallbackDetectedAndVerify = { detectedRef ->
                        activeDoorstepPortalSession = null
                        if (order != null) {
                            viewModel.verifyPaystackPayment(detectedRef.ifBlank { portalRef }, order.orderId) { _, msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    onOpenInBrowserFallback = { fallbackUrl ->
                        activeDoorstepPortalSession = null
                        com.example.util.WebPortalExporter.openExternalUrl(context, fallbackUrl)
                    }
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            val saveWordLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/msword")
            ) { targetUri ->
                val targetOrder = order
                if (targetUri != null && targetOrder != null) {
                    val saved = WordInvoiceExporter.writeToUri(context, targetUri, targetOrder, storeProfile)
                    Toast.makeText(
                        context,
                        if (saved) "Word Receipt (.doc) saved with Shoppapp recipient!" else "Could not save Word receipt",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

            val savePdfLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/pdf")
            ) { targetUri ->
                val targetOrder = order
                if (targetUri != null && targetOrder != null) {
                    val saved = PdfInvoiceExporter.writeToUri(context, targetUri, targetOrder, storeProfile)
                    Toast.makeText(
                        context,
                        if (saved) "PDF Invoice saved to device!" else "Could not save PDF invoice",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

            if (order != null) {
                Text(
                    text = "Forward Payment Receipt Directly to Shoppapp (Word or PDF)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            viewModel.recordForwardedReceiptToShoppapp(order, "WORD")
                            viewModel.stageGeneratedOrderReceiptForCheckout(context, order, "WORD")
                            WordInvoiceExporter.forwardWordReceiptToShoppapp(context, order, storeProfile)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MoniepointBlue, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("checkout_word_share_button")
                    ) {
                        Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Forward Word (.doc)", fontSize = 11.5.sp, fontWeight = FontWeight.Black)
                    }
                    OutlinedButton(
                        onClick = { saveWordLauncher.launch("${order.orderId}_247_Receipt.doc") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("checkout_word_save_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Word (.doc)", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            viewModel.recordForwardedReceiptToShoppapp(order, "PDF")
                            viewModel.stageGeneratedOrderReceiptForCheckout(context, order, "PDF")
                            PdfInvoiceExporter.forwardPdfReceiptToShoppapp(context, order, storeProfile)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB91C1C), contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("checkout_share_pdf_button")
                    ) {
                        Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Forward PDF (.pdf)", fontSize = 11.5.sp, fontWeight = FontWeight.Black)
                    }

                    OutlinedButton(
                        onClick = { savePdfLauncher.launch("${order.orderId}_247_Invoice.pdf") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("checkout_save_pdf_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save PDF (.pdf)", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = { WhatsAppHelper.sendCustomerOrderReceiptToStore(context, order, storeProfile) },
                    colors = ButtonDefaults.buttonColors(containerColor = OPayGreen, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("checkout_whatsapp_receipt_button")
                ) {
                    Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Send Receipt via WhatsApp", fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(10.dp))
            }

            // Action Buttons
            Button(
                onClick = onDone,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("view_orders_status_button")
            ) {
                Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("View All My Orders & Receipts", fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = onReturnToCheckout,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.5.dp, CyberCyan),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("payment_confirmation_return_to_checkout_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Return to Checkout Page", fontWeight = FontWeight.ExtraBold, color = CyberCyan)
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = onContinueShopping,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("payment_confirmation_continue_shopping_button")
            ) {
                Icon(Icons.Default.Home, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Return to App (Continue Shopping)", fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

// ==============================================================
// HELPER PAYMENT UI COMPONENTS
// ==============================================================
@Composable
private fun PaymentOptionCard(
    title: String,
    subtitle: String,
    brandColor: Color,
    icon: ImageVector,
    isSelected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onSelect)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) brandColor else Color.Transparent,
                shape = RoundedCornerShape(16.dp)
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) brandColor.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = brandColor.copy(alpha = 0.2f),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(imageVector = icon, contentDescription = null, tint = brandColor, modifier = Modifier.size(20.dp))
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                RadioButton(
                    selected = isSelected,
                    onClick = onSelect
                )
            }

            if (isSelected) {
                Spacer(modifier = Modifier.height(10.dp))
                content()
            }
        }
    }
}


@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UploadPaymentReceiptOrderConfirmationAndTotalStep(
    cartItems: List<com.example.data.model.CartItem>,
    subtotal: Double,
    deliveryOptions: List<com.example.data.model.DeliveryOption> = emptyList(),
    selectedDeliveryOption: com.example.data.model.DeliveryOption?,
    deliveryFee: Double,
    deliveryAmountsRevealed: Boolean = false,
    flatShippingConfig: FlatShippingFeeConfig = FlatShippingFeeConfig(),
    total: Double,
    fullName: String,
    onFullNameChange: (String) -> Unit,
    phone: String,
    onPhoneChange: (String) -> Unit,
    address: String,
    onAddressChange: (String) -> Unit,
    selectedCashlessMode: CashlessPaymentMode = CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT,
    onSelectCashlessMode: (CashlessPaymentMode) -> Unit = {},
    selectedPaymentMethod: PaymentMethod,
    onSelectPaymentMethod: (PaymentMethod) -> Unit,
    senderName: String,
    onSenderNameChange: (String) -> Unit,
    paymentReference: String,
    onPaymentReferenceChange: (String) -> Unit,
    currentCustomer: com.example.data.model.Customer?,
    hasSavedDelivery: Boolean,
    nairaFormat: NumberFormat,
    onSubmitOrder: () -> Unit,
    onAutofill: () -> Unit,
    onSavePermanent: () -> Unit = {},
    isPlacingOrder: Boolean,
    appliedBargainPrice: Double?,
    appliedBargainDiscount: Double = 0.0,
    onBargainPriceApplied: (Double, String, Boolean) -> Unit,
    proposedBargainInput: String,
    onProposedBargainInputChange: (String) -> Unit,
    couponCodeInput: String = "",
    onCouponCodeInputChange: (String) -> Unit = {},
    appliedCouponCode: String = "",
    couponDiscountAmount: Double = 0.0,
    onApplyCoupon: (String) -> Unit = {},
    onClearCoupon: () -> Unit = {},
    loyaltyPointsBalance: Int = 0,
    redeemLoyaltyPoints: Boolean = false,
    onToggleRedeemLoyalty: (Boolean) -> Unit = {},
    loyaltyPointsRedeemed: Int = 0,
    loyaltyDiscountAmount: Double = 0.0,
    specialLoyaltyStatus: com.example.CustomerLoyaltyOfferStatus? = null,
    claimSpecialLoyaltyOffer: Boolean = false,
    onToggleClaimSpecialLoyalty: (Boolean) -> Unit = {},
    specialLoyaltyDiscountAmount: Double = 0.0,
    specialLoyaltyPriorOrderIds: List<String> = emptyList(),
    selectedDeliveryZone: DeliveryZoneOption? = null,
    savedAddresses: List<SavedAddress> = emptyList(),
    onQuickPickAddress: (SavedAddress) -> Unit = {},
    storeProfile: StoreProfileConfig = StoreProfileConfig(),
    partnerFolder: PartnerOrganization? = null,
    selectedPaystackChannelMode: PaystackPaymentChannelMode = PaystackPaymentChannelMode.ALL_CHANNELS,
    onSelectPaystackChannelMode: (PaystackPaymentChannelMode) -> Unit = {},
    onLaunchPaystackPortal: (authUrl: String, reference: String) -> Unit = { _, _ -> },
    selectedCurrency: StoreCurrency = StoreCurrency.NGN,
    vatPercent: Double = 0.0,
    vatAmount: Double = 0.0,
    selectedPickupStation: PickupStation = DeliveryZoneHelper.defaultPickupStations.first(),
    pickupLateFeeNaira: Double = com.example.data.model.PickupStationPolicy.DEFAULT_LATE_PICKUP_FEE_NAIRA,
    userWallet: UserWallet = UserWallet(),
    savedPaymentCards: List<SavedPaymentCard> = emptyList(),
    useWalletBalance: Boolean = false,
    onToggleUseWalletBalance: (Boolean) -> Unit = {},
    saveCardForFuture: Boolean = true,
    onToggleSaveCardForFuture: (Boolean) -> Unit = {},
    activePendingOrder: Order? = null,
    onPayWithSavedCard: (SavedPaymentCard) -> Unit = {},
    onOpenChangeLocation: () -> Unit = {},
    viewModel: MainViewModel
) {
    val isResumingSubmittedOrder = cartItems.isEmpty() &&
        activePendingOrder != null &&
        !activePendingOrder.isCreditAlertConfirmed &&
        activePendingOrder.creditVerificationStatus != CreditVerificationStatus.CONFIRMED_CREDITED
    val effectiveMerchandiseAfterPromoAndLoyalty = (subtotal - couponDiscountAmount - loyaltyDiscountAmount).coerceAtLeast(0.0)
    val safeBargainDiscount = appliedBargainDiscount.coerceIn(0.0, effectiveMerchandiseAfterPromoAndLoyalty)
    val effectivePayableTotal = if (isResumingSubmittedOrder && activePendingOrder != null) {
        (activePendingOrder.totalAmount - activePendingOrder.walletAmountUsed).coerceAtLeast(0.0)
    } else {
        (effectiveMerchandiseAfterPromoAndLoyalty - safeBargainDiscount + deliveryFee + vatAmount).coerceAtLeast(0.0)
    }
    val pointsOnlyDiscountAmount = (loyaltyDiscountAmount - specialLoyaltyDiscountAmount).coerceAtLeast(0.0)
    val baseConditionFee = selectedDeliveryOption?.price ?: 0.0
    val zoneFee = selectedDeliveryZone?.fee ?: 0.0
    val stageCtx = LocalContext.current
    val stageAmountNow = effectivePayableTotal
    val currentOneTimeAcctForEffect by viewModel.checkoutOneTimeAccount.collectAsState()
    LaunchedEffect(stageAmountNow) {
        if (stageAmountNow > 0.0 && currentOneTimeAcctForEffect == null) {
            MerchantAppLauncher.copyAmountToClipboard(
                stageCtx,
                String.format(Locale.US, "%.2f", stageAmountNow)
            )
        }
    }
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        // 1. SUM PAYABLE AMOUNT & CHECKOUT TOTAL BREAKDOWN
        Text(
            text = "1. Sum Payable Amount & Breakdown",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))

        // REVEALED ATTACHED DELIVERY CONDITION & ZONE AMOUNTS BANNER
        if (deliveryAmountsRevealed || deliveryOptions.isNotEmpty() || selectedDeliveryOption != null) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CyberCyan.copy(alpha = 0.08f)),
                border = BorderStroke(1.2.dp, CyberCyan.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .testTag("delivery_amount_revealed_banner")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "DELIVERY CONDITION AMOUNTS APPLIED",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = CyberCyan
                        )
                        Text(
                            text = if (deliveryFee == 0.0) "FREE" else "+${nairaFormat.format(deliveryFee)}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            color = if (deliveryFee == 0.0) SuccessGreen else CyberCyan
                        )
                    }
                    deliveryOptions.forEach { opt ->
                        val isChosen = opt.id == selectedDeliveryOption?.id
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isChosen) "✓ ${opt.title} (Selected)" else "• ${opt.title}",
                                fontSize = 11.sp,
                                fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Normal,
                                color = if (isChosen) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (opt.price == 0.0) "FREE" else nairaFormat.format(opt.price),
                                fontSize = 11.sp,
                                fontWeight = if (isChosen) FontWeight.Black else FontWeight.SemiBold,
                                color = if (isChosen) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!flatShippingConfig.isActive) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Zone ETA Fee (${selectedDeliveryZone?.zoneName ?: "Standard"}):",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (zoneFee == 0.0) "FREE" else "+${nairaFormat.format(zoneFee)}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (zoneFee == 0.0) SuccessGreen else MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        Text(
                            text = "Flat Shipping Override Active: ${if (flatShippingConfig.amount == 0.0) "FREE" else nairaFormat.format(flatShippingConfig.amount)} (Condition ${nairaFormat.format(baseConditionFee)} + Zone ${nairaFormat.format(zoneFee)} waived)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = SuccessGreen
                        )
                    }
                }
            }
        }

        if (isResumingSubmittedOrder && activePendingOrder != null) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = AccentGold.copy(alpha = 0.14f)),
                border = BorderStroke(1.5.dp, AccentGold),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .testTag("checkout_resuming_submitted_order_banner")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "RESUMING CHECKOUT FOR ORDER ${activePendingOrder.orderId}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black,
                        color = AccentGold
                    )
                    Text(
                        text = "Your initial order total (${nairaFormat.format(activePendingOrder.totalAmount)}) and submitted items are preserved. Choose any 2nd payment option below to complete ONLY the remaining balance and merge onto ${activePendingOrder.orderId} without placing a duplicate order.",
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("checkout_final_payable_breakdown_card")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                if (isResumingSubmittedOrder && activePendingOrder != null) {
                    val resumeLinesCount = OrderSlipFormatter.parseOrderSlipDetails(activePendingOrder).items.size.coerceAtLeast(1)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Submitted Order Total ($resumeLinesCount item line(s)):", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(nairaFormat.format(activePendingOrder.totalAmount), fontWeight = FontWeight.Bold)
                    }
                    if (activePendingOrder.walletAmountUsed > 0.0) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Wallet Already Applied:", style = MaterialTheme.typography.bodySmall, color = SuccessGreen, fontWeight = FontWeight.Bold)
                            Text("-${nairaFormat.format(activePendingOrder.walletAmountUsed)}", fontWeight = FontWeight.Black, color = SuccessGreen)
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Remaining Payable (Merged 2nd Payment):",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = nairaFormat.format(effectivePayableTotal),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Products Subtotal (${cartItems.sumOf { it.quantity }} items):", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(nairaFormat.format(subtotal), fontWeight = FontWeight.Bold)
                    }
                    if (couponDiscountAmount > 0.0 && appliedCouponCode.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Promo Coupon ($appliedCouponCode):", style = MaterialTheme.typography.bodySmall, color = SuccessGreen, fontWeight = FontWeight.Bold)
                            Text("-${nairaFormat.format(couponDiscountAmount)}", fontWeight = FontWeight.Black, color = SuccessGreen)
                        }
                    }
                    if (pointsOnlyDiscountAmount > 0.0 && loyaltyPointsRedeemed > 0) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Loyalty Points ($loyaltyPointsRedeemed pts):", style = MaterialTheme.typography.bodySmall, color = AccentGold, fontWeight = FontWeight.Bold)
                            Text("-${nairaFormat.format(pointsOnlyDiscountAmount)}", fontWeight = FontWeight.Black, color = AccentGold)
                        }
                    }
                    if (specialLoyaltyDiscountAmount > 0.0) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("🎁 Regular Customer Loyalty Reward:", style = MaterialTheme.typography.bodySmall, color = SuccessGreen, fontWeight = FontWeight.Bold)
                            Text("-${nairaFormat.format(specialLoyaltyDiscountAmount)}", fontWeight = FontWeight.Black, color = SuccessGreen)
                        }
                    }
                    if (safeBargainDiscount > 0.0) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Checkout Bargain Offer Approved:", style = MaterialTheme.typography.bodySmall, color = CyberCyan, fontWeight = FontWeight.Bold)
                            Text("-${nairaFormat.format(safeBargainDiscount)}", fontWeight = FontWeight.Black, color = CyberCyan)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (flatShippingConfig.isActive) "Flat Shipping Fee (Active):" else "Delivery & Zone ETA:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (flatShippingConfig.isActive) {
                                    "Flat Rate • ${selectedDeliveryZone?.zoneName ?: "Standard"} (${selectedDeliveryZone?.etaLabel ?: "Fast Dispatch"})"
                                } else {
                                    buildString {
                                        append(selectedDeliveryOption?.title ?: "Standard Delivery")
                                        if (selectedDeliveryZone != null) {
                                            append(" • ${selectedDeliveryZone.zoneName} (${selectedDeliveryZone.etaLabel})")
                                        }
                                    }
                                },
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = if (deliveryFee == 0.0) "FREE" else "+${nairaFormat.format(deliveryFee)}",
                            fontWeight = FontWeight.Bold,
                            color = if (deliveryFee == 0.0) SuccessGreen else MaterialTheme.colorScheme.primary
                        )
                    }
                    if (vatPercent > 0.0 && vatAmount > 0.0) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "VAT (${String.format(Locale.US, "%.1f", vatPercent)}%):",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text("+${nairaFormat.format(vatAmount)}", fontWeight = FontWeight.Bold)
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Final Payable:",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = nairaFormat.format(effectivePayableTotal),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        if (loyaltyPointsBalance > 0) {
            Spacer(modifier = Modifier.height(12.dp))
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = AccentGold.copy(alpha = 0.08f)),
                border = BorderStroke(1.dp, if (redeemLoyaltyPoints) SuccessGreen else AccentGold.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_loyalty_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Loyalty, contentDescription = null, tint = AccentGold, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Redeem Loyalty Points", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AccentGold)
                            Text(
                                text = "Balance: $loyaltyPointsBalance pts (Value: ${nairaFormat.format(loyaltyPointsBalance * 50.0)})",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = redeemLoyaltyPoints,
                        onCheckedChange = onToggleRedeemLoyalty
                    )
                }
            }
        }

        if (specialLoyaltyStatus != null && specialLoyaltyStatus.config.isActive) {
            Spacer(modifier = Modifier.height(12.dp))
            val cfg = specialLoyaltyStatus.config
            val progressFraction = if (cfg.claimableTotalReward > 0.0) {
                (specialLoyaltyStatus.earnedProgressAmount / cfg.claimableTotalReward).toFloat().coerceIn(0f, 1f)
            } else 0f
            val loyaltyCtx = LocalContext.current
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        claimSpecialLoyaltyOffer && specialLoyaltyStatus.isClaimBoxActivated -> SuccessGreen.copy(alpha = 0.14f)
                        specialLoyaltyStatus.isClaimBoxActivated -> AccentGold.copy(alpha = 0.14f)
                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    }
                ),
                border = BorderStroke(
                    width = 1.5.dp,
                    color = when {
                        claimSpecialLoyaltyOffer && specialLoyaltyStatus.isClaimBoxActivated -> SuccessGreen
                        specialLoyaltyStatus.isClaimBoxActivated -> AccentGold
                        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_special_loyalty_offer_card")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = if (specialLoyaltyStatus.isClaimBoxActivated) Icons.Default.CardGiftcard else Icons.Default.Loyalty,
                                contentDescription = null,
                                tint = if (specialLoyaltyStatus.isClaimBoxActivated) AccentGold else CyberCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = cfg.title.ifBlank { "Regular Customer Loyalty Offer" },
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp,
                                color = if (specialLoyaltyStatus.isClaimBoxActivated) AccentGold else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = CyberCyan.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = if (cfg.designatedCategory.equals("All", ignoreCase = true)) "All Categories" else cfg.designatedCategory,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = CyberCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = specialLoyaltyStatus.statusHeadline,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp,
                        color = if (specialLoyaltyStatus.isClaimBoxActivated) SuccessGreen else MaterialTheme.colorScheme.onSurface
                    )

                    LinearProgressIndicator(
                        progress = { progressFraction },
                        color = if (specialLoyaltyStatus.isClaimBoxActivated) SuccessGreen else AccentGold,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Earned: ${nairaFormat.format(specialLoyaltyStatus.earnedProgressAmount)} / ${nairaFormat.format(cfg.claimableTotalReward)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentGold
                        )
                        Text(
                            text = "${cfg.windowDays}d • Min ${nairaFormat.format(cfg.minRecurrentCheckoutAmount)}/visit",
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = specialLoyaltyStatus.statusDetail,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (specialLoyaltyStatus.isClaimBoxActivated) {
                        Button(
                            onClick = {
                                val nextClaim = !claimSpecialLoyaltyOffer
                                onToggleClaimSpecialLoyalty(nextClaim)
                                Toast.makeText(
                                    loyaltyCtx,
                                    if (nextClaim) {
                                        "🎁 Loyalty reward of ${nairaFormat.format(specialLoyaltyStatus.claimableAmount)} deducted from checkout payable total!"
                                    } else {
                                        "Removed loyalty reward deduction."
                                    },
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (claimSpecialLoyaltyOffer) SuccessGreen else AccentGold,
                                contentColor = if (claimSpecialLoyaltyOffer) Color.White else Color.Black
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("checkout_claim_special_loyalty_button")
                        ) {
                            Icon(
                                imageVector = if (claimSpecialLoyaltyOffer) Icons.Default.CheckCircle else Icons.Default.CardGiftcard,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (claimSpecialLoyaltyOffer) {
                                    "✅ CLAIMED -${nairaFormat.format(specialLoyaltyDiscountAmount)} (Tap to Cancel)"
                                } else {
                                    "🎁 CLICK & CLAIM -${nairaFormat.format(specialLoyaltyStatus.claimableAmount)} NOW"
                                },
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp
                            )
                        }
                    } else {
                        val visitsCountingCurrent = specialLoyaltyStatus.qualifyingPriorVisitsInWindow +
                            if (specialLoyaltyStatus.currentCartEligibleForVisit) 1 else 0
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Claim Box Unlocks on Visit ${cfg.minPatronages}: $visitsCountingCurrent/${cfg.minPatronages} qualifying checkouts completed",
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

        Spacer(modifier = Modifier.height(12.dp))

        // Promo / Coupon Code Input Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
            border = BorderStroke(1.dp, if (appliedCouponCode.isNotBlank()) SuccessGreen else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("checkout_coupon_card")
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.LocalOffer, contentDescription = null, tint = AccentGold, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Promo / Coupon Code", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = couponCodeInput,
                        onValueChange = onCouponCodeInputChange,
                        placeholder = { Text("Enter promo code") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("checkout_coupon_input")
                    )
                    if (appliedCouponCode.isNotBlank()) {
                        OutlinedButton(onClick = onClearCoupon, modifier = Modifier.height(52.dp)) {
                            Text("Remove", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = { onApplyCoupon(couponCodeInput) },
                            enabled = couponCodeInput.isNotBlank(),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("checkout_apply_coupon_button")
                        ) {
                            Text("APPLY", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (appliedCouponCode.isNotBlank() && couponDiscountAmount > 0.0) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "✓ Code $appliedCouponCode active — Saved ${nairaFormat.format(couponDiscountAmount)}!",
                        color = SuccessGreen,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // ==============================================================
        // CHECKOUT PRICE BARGAIN BOX (FOR HIGH-VALUE ORDERS >= ₦200,000)
        // ==============================================================
        val bargainConfig by viewModel.adminBargainConfig.collectAsState()
        val isEligible = bargainConfig.isActive && (bargainConfig.minCheckoutThreshold <= 0.0 || effectivePayableTotal >= bargainConfig.minCheckoutThreshold)
        
        var localBargainMsg by remember { mutableStateOf("") }
        var localIsCapped by remember { mutableStateOf(false) }
        val context = LocalContext.current

        Spacer(modifier = Modifier.height(16.dp))

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isEligible) CyberCyan.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            ),
            border = BorderStroke(
                width = 1.5.dp,
                color = if (isEligible) CyberCyan else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
            ),
            modifier = Modifier.fillMaxWidth().testTag("checkout_bargain_box")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = if (isEligible) CyberCyan.copy(alpha = 0.2f) else Color.Gray.copy(alpha = 0.2f),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isEligible) Icons.Default.Sell else Icons.Default.Lock,
                                contentDescription = null,
                                tint = if (isEligible) CyberCyan else Color.Gray,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "CHECKOUT PRICE BARGAIN",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isEligible) CyberCyan else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isEligible) "High-value order privilege UNLOCKED" else "Bargain privilege LOCKED (Min ${nairaFormat.format(bargainConfig.minCheckoutThreshold)})",
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.sp,
                            color = if (isEligible) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (!isEligible) {
                    val remainingAmount = (bargainConfig.minCheckoutThreshold - total).coerceAtLeast(0.0)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFFEF2F2),
                            border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = Color(0xFFDC2626),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Unlock the bargain offer by adding the remaining amount (${nairaFormat.format(remainingAmount)}) to unlock the offer!",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFDC2626),
                                    fontSize = 12.sp
                                )
                            }
                        }
                        Text(
                            text = "Price bargaining is exclusive to orders of ${nairaFormat.format(bargainConfig.minCheckoutThreshold)} and above. Add ${nairaFormat.format(remainingAmount)} more to your cart to unlock custom price bargaining!",
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = {
                                viewModel.autoUnlockBargainByBoostingQuantity()
                                Toast.makeText(context, "Added remaining quantity to Cart! Price Bargain Offer UNLOCKED!", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("checkout_add_quantity_unlock_bargain_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "➕ Add Quantity to Cart to Unlock Bargain Offer (${nairaFormat.format(remainingAmount)})",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = Color.Black
                            )
                        }
                    }
                } else {
                    val preBargainMerchandise = (subtotal - couponDiscountAmount - loyaltyDiscountAmount).coerceAtLeast(0.0)
                    val preBargainPayable = (preBargainMerchandise + deliveryFee + vatAmount).coerceAtLeast(0.0)
                    val defaultDiscountedMerch = (preBargainMerchandise - bargainConfig.defaultBargainAmount).coerceAtLeast(preBargainMerchandise * 0.10)
                    val defaultFinalAfterBargain = (defaultDiscountedMerch + deliveryFee + vatAmount).coerceAtLeast(0.0)
                    Button(
                        onClick = {
                            onProposedBargainInputChange(defaultFinalAfterBargain.toLong().toString())
                            val res = viewModel.evaluateBargain(preBargainMerchandise, defaultDiscountedMerch)
                            val discountAmt = (preBargainMerchandise - res.approvedPrice).coerceAtLeast(0.0)
                            localBargainMsg = res.message
                            localIsCapped = res.isCappedAtMax
                            onBargainPriceApplied(discountAmt, res.message, res.isCappedAtMax)
                            Toast.makeText(context, "Applied Admin Default Bargain Offer!", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = Color.Black),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("apply_default_bargain_checkout_button")
                    ) {
                        Icon(Icons.Default.Sell, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "⚡ Apply Default Offer: Save ${nairaFormat.format(bargainConfig.defaultBargainAmount)} (Pay ${nairaFormat.format(defaultFinalAfterBargain)})",
                            fontWeight = FontWeight.Black,
                            fontSize = 11.5.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Or propose your custom total amount (₦):",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = proposedBargainInput,
                            onValueChange = onProposedBargainInputChange,
                            placeholder = { Text("e.g. 190000") },
                            label = { Text("Choice Amount (₦)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).testTag("checkout_bargain_input")
                        )

                        Button(
                            onClick = {
                                val proposed = proposedBargainInput.toDoubleOrNull() ?: 0.0
                                if (proposed <= 0.0) {
                                    Toast.makeText(context, "Enter a valid amount", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                val res = viewModel.evaluateBargain(preBargainPayable, proposed)
                                val discountAmt = (preBargainPayable - res.approvedPrice).coerceAtLeast(0.0)
                                localBargainMsg = res.message
                                localIsCapped = res.isCappedAtMax
                                onBargainPriceApplied(discountAmt, res.message, res.isCappedAtMax)
                                Toast.makeText(context, if (res.isCappedAtMax) "Bargain Capped!" else "Bargain Applied!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(54.dp)
                        ) {
                            Text("APPLY", fontWeight = FontWeight.Bold)
                        }
                    }

                    if (localBargainMsg.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (localIsCapped) AccentGold.copy(alpha = 0.12f) else SuccessGreen.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, if (localIsCapped) AccentGold else SuccessGreen)
                        ) {
                            Text(
                                text = localBargainMsg,
                                modifier = Modifier.padding(10.dp),
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Updated Summary Card showing Bargained Total
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)),
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (safeBargainDiscount > 0.0) "BARGAIN + OFFERS TOTAL" else "CHECKOUT TOTAL",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = if (safeBargainDiscount > 0.0) SuccessGreen else MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Final Payable Amount",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        if (safeBargainDiscount > 0.0 || couponDiscountAmount > 0.0 || loyaltyDiscountAmount > 0.0) {
                            Text(
                                text = nairaFormat.format(total),
                                style = MaterialTheme.typography.bodySmall,
                                textDecoration = TextDecoration.LineThrough,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        }
                        Text(
                            text = nairaFormat.format(effectivePayableTotal),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black,
                            color = if (safeBargainDiscount > 0.0 || couponDiscountAmount > 0.0 || loyaltyDiscountAmount > 0.0) SuccessGreen else MaterialTheme.colorScheme.primary
                        )
                        if (selectedCurrency != StoreCurrency.NGN) {
                            Text(
                                text = "≈ ${viewModel.formatDisplayPrice(effectivePayableTotal)} (${selectedCurrency.code})",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = CyberCyan
                            )
                        }
                    }
                }
            }
        }

        if (selectedDeliveryZone?.id == "zone_pickup") {
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SuccessGreen.copy(alpha = 0.09f),
                border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_selected_pickup_station_summary")
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "SELECTED PICKUP STATION: ${selectedPickupStation.stationName}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black,
                        color = SuccessGreen
                    )
                    Text(
                        text = "${selectedPickupStation.address} • ${selectedPickupStation.state} (${selectedPickupStation.regionName})",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        PickupStationConditionsAndReturnPolicyCard(
            lateFeeNaira = pickupLateFeeNaira,
            initiallyExpanded = selectedDeliveryZone?.id == "zone_pickup"
        )

        Spacer(modifier = Modifier.height(20.dp))

        // 2. PAYMENT CHANNELS & OFFICIAL ACCOUNTS
        Text(
            text = "2. Official Payment Accounts",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        val partnerCartItems = remember(cartItems) { cartItems.filter { it.product.partnerId.isNotBlank() } }
        val partnerSplitBreakdown = remember(partnerCartItems, subtotal, effectivePayableTotal, deliveryFee, vatAmount, couponDiscountAmount, loyaltyDiscountAmount, safeBargainDiscount) {
            if (partnerCartItems.isEmpty()) null
            else {
                val effMerch = (effectivePayableTotal - deliveryFee - vatAmount).coerceAtLeast(0.0)
                val factor = if (subtotal > 0.0) (effMerch / subtotal).coerceIn(0.0, 1.0) else 1.0
                var gross = 0.0
                var share247 = 0.0
                var partnerNet = 0.0
                partnerCartItems.forEach { item ->
                    val itemGross = (item.unitPrice * item.quantity) * factor
                    val pct = item.product.partnerCommissionPercent.coerceIn(0.0, 95.0)
                    val cut = itemGross * (pct / 100.0)
                    gross += itemGross
                    share247 += cut
                    partnerNet += (itemGross - cut).coerceAtLeast(0.0)
                }
                Triple(gross, share247, partnerNet)
            }
        }
        if (partnerFolder != null || partnerSplitBreakdown != null) {
            val hostStoreAcct = storeProfile.storeName
            val partnerDestAcct = partnerFolder?.let {
                val bankLabel = com.example.data.remote.PaystackGatewayService.SUPPORTED_NIGERIAN_SETTLEMENT_BANKS
                    .firstOrNull { b -> b.code == it.paystackBankCode }?.name
                    ?: it.paystackAccountNumber
                it.paystackSubaccountCode.ifBlank { bankLabel }.ifBlank { it.businessName }
            } ?: (partnerCartItems.firstOrNull()?.product?.partnerName ?: "Partner Subaccount")
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = AccentGold.copy(alpha = 0.14f),
                border = BorderStroke(1.2.dp, AccentGold.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .testTag("checkout_partner_mou_split_card")
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "AUTOMATED MOU SPLIT SETTLEMENT (${partnerFolder?.businessName ?: partnerCartItems.firstOrNull()?.product?.partnerName ?: "Partner"})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = AccentGold
                    )
                    if (partnerSplitBreakdown != null) {
                        val (pGross, pShare247, pNet) = partnerSplitBreakdown
                        Text(
                            text = "Partner Items Gross: ${nairaFormat.format(pGross)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "• Auto-Deducted MOU Split to $hostStoreAcct: ${nairaFormat.format(pShare247)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = SuccessGreen
                        )
                        Text(
                            text = "• Remaining Balance to Partner Subaccount ($partnerDestAcct): ${nairaFormat.format(pNet)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = CyberCyan
                        )
                    }
                    Text(
                        text = "Settled uniformly via Paystack Split after 1-hour inspection escrow.",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = CyberCyan.copy(alpha = 0.12f)),
            border = BorderStroke(1.2.dp, CyberCyan.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("checkout_merchant_instruction_card")
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "UNIFORM PAYSTACK MERCHANT CHECKOUT & 1-HOUR ESCROW",
                    fontWeight = FontWeight.Black,
                    fontSize = 11.5.sp,
                    color = CyberCyan
                )
                Text(
                    text = "• Paystack One-Time Virtual Account: Instant automated NUBAN transfer with live webhook escrow lock.\n• Paystack Merchant Portal (Card / Bank / USSD): Direct redirect to Paystack's official hosted portal (${storeProfile.paystackAcceptedCardBrands}), returning automatically to callback verification.",
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        val paystackUiState by viewModel.paystackCheckoutState.collectAsState()
        val checkoutOneTimeAccount by viewModel.checkoutOneTimeAccount.collectAsState()
        val isGeneratingOneTimeAccount by viewModel.isGeneratingCheckoutOneTimeAccount.collectAsState()
        val partnerOrgsForSplit by viewModel.partnerOrganizations.collectAsState()
        val paystackSplitPlan = remember(
            cartItems,
            partnerOrgsForSplit,
            deliveryFee,
            couponDiscountAmount,
            loyaltyDiscountAmount,
            appliedBargainPrice
        ) {
            viewModel.calculateCartPaystackSplitPlan(
                deliveryFeeAmount = deliveryFee,
                couponDiscountAmount = couponDiscountAmount,
                loyaltyDiscountAmount = loyaltyDiscountAmount,
                customBargainTotal = appliedBargainPrice
            )
        }
        val paystackContext = LocalContext.current

        // 100% CASHLESS ESCROW PROTECTION, IN-APP WALLET & SAVED CARDS
        val grossPayableBeforeWallet = appliedBargainPrice ?: effectivePayableTotal
        val walletCreditAppliedNow = if (useWalletBalance || selectedPaymentMethod == PaymentMethod.WALLET) {
            minOf(userWallet.balanceNaira, grossPayableBeforeWallet).coerceAtLeast(0.0)
        } else 0.0
        val remainingDueAfterWallet = (grossPayableBeforeWallet - walletCreditAppliedNow).coerceAtLeast(0.0)

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = SuccessGreen.copy(alpha = 0.09f),
            border = BorderStroke(1.2.dp, SuccessGreen.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth().testTag("checkout_escrow_protection_banner")
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Security, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "100% CASHLESS • 1-HOUR INSPECTION ESCROW PROTECTION",
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp,
                        color = SuccessGreen
                    )
                    Text(
                        text = "Zero cash & zero manual receipt uploads. All online & doorstep payments settle via Paystack Webhook, issue a 4-digit Delivery OTP, and lock for 1 hour after handover so you can unbox & test before funds release.",
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (userWallet.balanceNaira > 0.0 || userWallet.lockedEscrowNaira > 0.0) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (useWalletBalance) CyberCyan.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ),
                border = BorderStroke(1.2.dp, if (useWalletBalance) CyberCyan else MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("checkout_wallet_balance_card")
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("Shoppapp In-App Wallet Balance", fontWeight = FontWeight.Black, fontSize = 12.sp, color = CyberCyan)
                                Text(
                                    text = "Available: ${nairaFormat.format(userWallet.balanceNaira)} • In Escrow: ${nairaFormat.format(userWallet.lockedEscrowNaira)}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (userWallet.balanceNaira > 0.0) {
                            Checkbox(
                                checked = useWalletBalance,
                                onCheckedChange = { checked ->
                                    onToggleUseWalletBalance(checked)
                                    if (checked && userWallet.balanceNaira >= grossPayableBeforeWallet - 0.5) {
                                        onSelectPaymentMethod(PaymentMethod.WALLET)
                                    }
                                },
                                modifier = Modifier.testTag("checkout_use_wallet_checkbox")
                            )
                        }
                    }
                    if (userWallet.balanceNaira > 0.0 && useWalletBalance) {
                        Text(
                            text = "Wallet Applied: -${nairaFormat.format(walletCreditAppliedNow)} • Remaining Due: ${nairaFormat.format(remainingDueAfterWallet)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = SuccessGreen
                        )
                    }
                    if (userWallet.balanceNaira >= grossPayableBeforeWallet - 0.5 && grossPayableBeforeWallet > 0.0) {
                        Button(
                            enabled = !isPlacingOrder,
                            onClick = {
                                onToggleUseWalletBalance(true)
                                onSelectPaymentMethod(PaymentMethod.WALLET)
                                onSubmitOrder()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().height(44.dp).testTag("checkout_pay_with_wallet_button")
                        ) {
                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "1-Click Pay ${nairaFormat.format(grossPayableBeforeWallet)} with Shoppapp Wallet",
                                fontWeight = FontWeight.Black,
                                fontSize = 11.5.sp
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (savedPaymentCards.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = PaystackTeal.copy(alpha = 0.08f)),
                border = BorderStroke(1.2.dp, PaystackTeal.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().testTag("checkout_saved_cards_section")
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CreditCard, contentDescription = null, tint = PaystackTeal, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "SAVED CARDS (1-CLICK PAYSTACK TOKENIZED CHECKOUT)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = PaystackTeal
                        )
                    }
                    Text(
                        text = "Secured by Paystack authorization tokens — zero card numbers or CVVs stored on device.",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    savedPaymentCards.forEach { card ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, PaystackTeal.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${card.cardBrand.uppercase()} •••• ${card.last4}",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 12.5.sp
                                    )
                                    Text(
                                        text = buildString {
                                            if (card.expMonth.isNotBlank() && card.expYear.isNotBlank()) {
                                                append("Exp ${card.expMonth}/${card.expYear}")
                                            }
                                            if (card.bankName.isNotBlank()) {
                                                if (isNotEmpty()) append(" • ")
                                                append(card.bankName)
                                            }
                                        }.ifBlank { "Tokenized Card" },
                                        fontSize = 10.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Button(
                                        enabled = !isPlacingOrder,
                                        onClick = { onPayWithSavedCard(card) },
                                        colors = ButtonDefaults.buttonColors(containerColor = PaystackTeal, contentColor = PaystackNavy),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.heightIn(min = 40.dp).testTag("saved_card_one_click_${card.id}")
                                    ) {
                                        Text("Pay ${nairaFormat.format(remainingDueAfterWallet)}", fontSize = 11.sp, fontWeight = FontWeight.Black)
                                    }
                                    IconButton(
                                        onClick = { viewModel.deleteSavedPaymentCard(card.id) },
                                        modifier = Modifier.size(36.dp).testTag("delete_saved_card_${card.id}")
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove saved card", tint = Color(0xFFDC2626), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        // MODE A: PAY NOW (ONLINE INSTANT CHECKOUT)
        Text(
            text = "MODE A • PAY NOW (ONLINE INSTANT CHECKOUT)",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Black,
            color = PaystackTeal,
            modifier = Modifier
                .padding(bottom = 6.dp)
                .testTag("checkout_mode_a_section")
        )

        PaymentOptionCard(
            title = "Paystack One-Time Virtual Account (Paystack-Titan / Wema)",
            subtitle = "Any Nigerian Bank App • Exact Naira Matching • Instant Webhook Escrow",
            brandColor = PaystackTeal,
            icon = Icons.Default.AccountBalance,
            isSelected = selectedCashlessMode == CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT,
            onSelect = { onSelectCashlessMode(CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT) },
            modifier = Modifier.testTag("checkout_mode_a_virtual_account")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Generates a unique Paystack-Titan / Wema virtual account with exact Naira matching and a 30:00 countdown. Transfers confirm via webhook and lock in 1-Hour Post-Delivery Escrow.",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                checkoutOneTimeAccount?.takeIf { it.accountNumber.isNotBlank() }?.let { oneTime ->
                    CustomerOneTimeVirtualAccountCard(
                        bankName = oneTime.bankName,
                        accountNumber = oneTime.accountNumber,
                        accountName = oneTime.accountName,
                        amountNaira = remainingDueAfterWallet,
                        expiresAtMs = oneTime.expiresAtMs.takeIf { it > 0L }
                            ?: (System.currentTimeMillis() + MainViewModel.ONE_TIME_VIRTUAL_ACCOUNT_MS),
                        reference = oneTime.reference,
                        isPaymentConfirmed = paystackUiState.isVerifiedPaid,
                        storeName = storeProfile.storeName,
                        onCheckStatus = {
                            if (oneTime.reference.isNotBlank()) {
                                viewModel.verifyPaystackPayment(oneTime.reference, activePendingOrder?.orderId) { _, msg ->
                                    Toast.makeText(paystackContext, msg, Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        PaymentOptionCard(
            title = if (paystackSplitPlan.hasActiveSubaccountSplit) {
                "Paystack Card / USSD → Admin (${storeProfile.storeName}) Escrow + Partner Split"
            } else {
                "Paystack Card / USSD → Admin (${storeProfile.storeName}) 1-Hr Escrow"
            },
            subtitle = "Visa • Mastercard • Verve • Bank 2FA/OTP — Paystack processes card, holds 1-hr after delivery, releases to Admin",
            brandColor = CyberCyan,
            icon = Icons.Default.CreditCard,
            isSelected = selectedCashlessMode == CashlessPaymentMode.ONLINE_CARD_USSD,
            onSelect = { onSelectCashlessMode(CashlessPaymentMode.ONLINE_CARD_USSD) },
            modifier = Modifier.testTag("checkout_mode_a_card_ussd")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Card users pay via Paystack into Admin (${storeProfile.storeName}) Escrow. Paystack holds the fund safely in escrow and releases settlement 1 hour after your 4-digit Delivery OTP is verified.",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Save card token via Paystack for 1-click checkout",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = saveCardForFuture,
                        onCheckedChange = onToggleSaveCardForFuture,
                        modifier = Modifier.testTag("paystack_save_card_switch")
                    )
                }
                if (paystackSplitPlan.hasPartnerItems) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PaystackTeal.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, PaystackTeal.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth().testTag("paystack_split_breakdown_card")
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "AUTOMATED ESCROW SPLIT (${storeProfile.storeName} & Partners)",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black,
                                color = PaystackTeal
                            )
                            Text(
                                text = "• Store Admin Share: ${nairaFormat.format(paystackSplitPlan.shoppappTotalShareNaira)}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = SuccessGreen
                            )
                            paystackSplitPlan.allocations.forEach { alloc ->
                                Text(
                                    text = "• ${alloc.partnerName}: ${nairaFormat.format(alloc.partnerNetNaira)} [${alloc.subaccountCode.ifBlank { "Pending ACCT_" }}]",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CyberCyan
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // MODE B: PAY ON ARRIVAL (CASHLESS DOORSTEP INSPECTION)
        val zoneCheckLabel = selectedDeliveryZone?.zoneName?.takeIf { it.isNotBlank() } ?: address
        val (podEligible, podEligibilityMsg) = remember(grossPayableBeforeWallet, zoneCheckLabel) {
            viewModel.checkPayOnArrivalEligibility(grossPayableBeforeWallet, zoneCheckLabel)
        }
        LaunchedEffect(podEligible, selectedCashlessMode) {
            if (!podEligible && selectedCashlessMode.isDoorstep) {
                onSelectCashlessMode(CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT)
            }
        }

        Text(
            text = "MODE B • PAY ON ARRIVAL (100% CASHLESS DOORSTEP)",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Black,
            color = if (podEligible) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(bottom = 6.dp)
                .testTag("checkout_mode_b_section")
        )

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (podEligible) SuccessGreen.copy(alpha = 0.10f) else Color(0xFFDC2626).copy(alpha = 0.09f),
            border = BorderStroke(1.dp, if (podEligible) SuccessGreen.copy(alpha = 0.55f) else Color(0xFFDC2626).copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .testTag("pay_on_arrival_eligibility_banner")
        ) {
            Text(
                text = podEligibilityMsg,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (podEligible) SuccessGreen else Color(0xFFDC2626),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        PaymentOptionCard(
            title = "Doorstep One-Time Paystack Account Number",
            subtitle = "Inspect sealed package on arrival, then transfer from your bank app (Zero Cash)",
            brandColor = SuccessGreen,
            icon = Icons.Default.LocalShipping,
            isSelected = selectedCashlessMode == CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT,
            onSelect = {
                if (podEligible) {
                    onSelectCashlessMode(CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT)
                } else {
                    Toast.makeText(paystackContext, podEligibilityMsg, Toast.LENGTH_LONG).show()
                }
            },
            modifier = Modifier.testTag("checkout_mode_b_virtual_account")
        ) {
            Text(
                text = "Order is reserved as awaiting_arrival_payment. At your doorstep, generate a single-use 10-digit Paystack NUBAN and transfer digitally; webhook settles & unlocks 4-digit OTP + 1-hour testing hold.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        PaymentOptionCard(
            title = "Doorstep QR Code / SMS Paystack Link",
            subtitle = "Scan rider's order QR or tap SMS link at your doorstep (Card / Transfer / USSD)",
            brandColor = AccentGold,
            icon = Icons.Default.PhoneAndroid,
            isSelected = selectedCashlessMode == CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK,
            onSelect = {
                if (podEligible) {
                    onSelectCashlessMode(CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK)
                } else {
                    Toast.makeText(paystackContext, podEligibilityMsg, Toast.LENGTH_LONG).show()
                }
            },
            modifier = Modifier.testTag("checkout_mode_b_qr_link")
        ) {
            Text(
                text = "Rider presents your Doorstep QR / SMS Paystack link upon arrival. Once webhook fires charge.success, verify your 4-digit Delivery OTP to start the 1-Hour Product Inspection clock.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // 3. AUTOMATED WEBHOOK & ESCROW VERIFICATION SUMMARY (ZERO RECEIPT UPLOADS)
        Text(
            text = "3. Automated Paystack Webhook & 1-Hour Escrow Verification",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
            border = BorderStroke(1.2.dp, PaystackTeal.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("checkout_cashless_summary_card")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "NO MANUAL RECEIPT UPLOAD REQUIRED",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = PaystackTeal
                )
                Text(
                    text = "• Selected Mode: ${selectedCashlessMode.title}\n" +
                        "• Webhook Security: HMAC-SHA512 signature + exact kobo & NGN verification\n" +
                        "• Delivery Handover: Hashed 4-Digit Customer OTP + 1-Hour Inspection Window",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // 4. CUSTOMER DELIVERY INFORMATION
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "4. Customer Delivery Information",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (fullName.isNotBlank() || phone.isNotBlank() || address.isNotBlank())
                        "✓ Permanently saved across all future orders"
                    else
                        "Enter details once — saved permanently for future orders",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (fullName.isNotBlank() || phone.isNotBlank() || address.isNotBlank()) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (hasSavedDelivery) {
                    AssistChip(
                        onClick = onAutofill,
                        label = { Text("Refresh", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    )
                }
                if (fullName.isNotBlank() || phone.isNotBlank() || address.isNotBlank()) {
                    AssistChip(
                        onClick = onSavePermanent,
                        leadingIcon = {
                            Icon(
                                Icons.Default.Lock,
                                contentDescription = "Save permanently",
                                modifier = Modifier.size(14.dp),
                                tint = SuccessGreen
                            )
                        },
                        label = { Text("Save Info", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SuccessGreen) },
                        modifier = Modifier.testTag("save_customer_info_chip")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (savedAddresses.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                savedAddresses.forEach { addr ->
                    FilterChip(
                        selected = address.equals(addr.streetAddress, ignoreCase = true),
                        onClick = { onQuickPickAddress(addr) },
                        leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        label = { Text("${addr.label} • ${addr.stateZone}", fontSize = 11.sp) }
                    )
                }
            }
        }

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = onFullNameChange,
                    label = { Text("Full Name") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("checkout_name_input")
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = phone,
                    onValueChange = onPhoneChange,
                    label = { Text("Phone Number") },
                    placeholder = { Text("e.g. +234 800 000 0000") },
                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("checkout_phone_input")
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = address,
                    onValueChange = onAddressChange,
                    label = { Text("Complete Delivery Address") },
                    placeholder = { Text("Street number, Area, Landmark, City/State") },
                    leadingIcon = { Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    minLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("checkout_address_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Store,
                        contentDescription = "Nearest Shoppapp Pickup Station",
                        tint = SuccessGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Nearest Pickup Hub: ${selectedPickupStation.stationName} (${selectedPickupStation.state})",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = SuccessGreen,
                        modifier = Modifier.testTag("checkout_customer_pickup_station_label")
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = onOpenChangeLocation,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CyberCyan),
                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("checkout_change_delivery_pickup_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.EditLocationAlt,
                        contentDescription = "Change Delivery or Pickup Station",
                        tint = CyberCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Change Delivery / Pickup Station",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = CyberCyan
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // 5. ORDERED ITEMS SUMMARY (Preserved across OPay/Moniepoint/PalmPay/Paystack switches)
        val pendingSlipItems = remember(cartItems, activePendingOrder) {
            if (cartItems.isEmpty() && activePendingOrder != null) {
                OrderSlipFormatter.parseOrderSlipDetails(activePendingOrder).items
            } else {
                emptyList()
            }
        }
        val effectiveItemsCount = if (cartItems.isNotEmpty()) {
            cartItems.sumOf { it.quantity }
        } else {
            pendingSlipItems.size
        }
        Text(
            text = "5. Ordered Items ($effectiveItemsCount items)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.testTag("checkout_ordered_items_header")
        )
        Spacer(modifier = Modifier.height(8.dp))

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().testTag("checkout_ordered_items_card")
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                if (cartItems.isNotEmpty()) {
                    cartItems.forEachIndexed { index, item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.Black.copy(alpha = 0.05f))
                            ) {
                                AsyncImage(
                                    model = ProductImageHelper.buildImageRequest(
                                        context = LocalContext.current,
                                        imageUrl = item.product.imageUrl,
                                        category = item.product.category,
                                        title = item.product.title
                                    ),
                                    contentDescription = item.product.title,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.product.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                                Text("${item.quantity}x • ${item.selectedBrand} • ${item.selectedSize} • ${item.selectedColor.name}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            }
                            Text(nairaFormat.format(item.unitPrice * item.quantity), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        if (index < cartItems.size - 1) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                        }
                    }
                } else if (activePendingOrder != null) {
                    Text(
                        text = "Active Order ${activePendingOrder.orderId} • Ready for Cashless Paystack Settlement",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black,
                        color = CyberCyan
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    if (pendingSlipItems.isNotEmpty()) {
                        pendingSlipItems.forEachIndexed { idx, line ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(line.titleAndSpecs, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                if (line.lineTotalText.isNotBlank()) {
                                    Text(line.lineTotalText, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            if (idx < pendingSlipItems.size - 1) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 3.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                            }
                        }
                    } else {
                        Text(activePendingOrder.itemsSummary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Text("No items in cart.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 6. PRIMARY CASHLESS CHECKOUT CTA BUTTON (ZERO CASH & ZERO RECEIPT UPLOAD)
        val isDoorstepBlocked = selectedCashlessMode.isDoorstep && !podEligible
        Button(
            onClick = {
                if (!isPlacingOrder && !isDoorstepBlocked) {
                    onSubmitOrder()
                }
            },
            enabled = !isPlacingOrder && !isDoorstepBlocked,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("send_orders_and_receipt_button"),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isPlacingOrder || isDoorstepBlocked) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
        ) {
            if (isPlacingOrder) {
                androidx.compose.material3.CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = Color.White,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = when {
                        selectedCashlessMode.isDoorstep -> "RESERVING PAY-ON-ARRIVAL ORDER..."
                        selectedCashlessMode == CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT -> "GENERATING 1-TIME VIRTUAL ACCOUNT..."
                        else -> "REDIRECTING TO PAYSTACK MERCHANT PORTAL..."
                    },
                    fontWeight = FontWeight.Black
                )
            } else {
                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                val formattedTotal = nairaFormat.format(if (isResumingSubmittedOrder) effectivePayableTotal else (appliedBargainPrice ?: effectivePayableTotal))
                Text(
                    text = if (isResumingSubmittedOrder && activePendingOrder != null) {
                        "Complete Order ${activePendingOrder.orderId} via ${selectedCashlessMode.title} ($formattedTotal)"
                    } else {
                        when (selectedCashlessMode) {
                            CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT ->
                                "Place Pay-on-Arrival Order — Doorstep 1-Time Acct ($formattedTotal)"
                            CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK ->
                                "Place Pay-on-Arrival Order — Doorstep QR / Link ($formattedTotal)"
                            CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT ->
                                "Get 1-Time Paystack Account & Pay $formattedTotal"
                            CashlessPaymentMode.ONLINE_CARD_USSD, CashlessPaymentMode.SAVED_CARD ->
                                "Pay Card / USSD via Paystack Portal → Escrow ($formattedTotal)"
                            CashlessPaymentMode.WALLET ->
                                "Pay $formattedTotal from Wallet (Escrow Locked)"
                        }
                    },
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(36.dp))
    }
}


private fun extractInterceptedPaystackCallbackRef(rawUrl: String, fallbackReference: String): String? {
    val trimmed = rawUrl.trim()
    if (trimmed.isBlank()) return null
    val lower = trimmed.lowercase(Locale.US)
    if (lower == "about:blank" || lower.startsWith("javascript:")) return null

    val isPaystackClose = lower.contains("paystack.co/close") || lower.contains("paystack.com/close")
    val isPaystackHost = (lower.contains("paystack.com") || lower.contains("paystack.co")) && !isPaystackClose
    val isAppScheme = lower.startsWith("depros://") || lower.startsWith("deprosboutique://")
    val isSupabaseHost = lower.contains(".supabase.co") ||
        lower.contains(".supabase.in") ||
        lower.contains("supabase.com/dashboard")
    val hasRefParam = lower.contains("reference=") ||
        lower.contains("trxref=") ||
        lower.contains("paystack_ref=")

    if (!isAppScheme && !isSupabaseHost && !isPaystackClose && (isPaystackHost || !hasRefParam)) {
        return null
    }

    val extracted = runCatching {
        val parsed = Uri.parse(trimmed)
        parsed.getQueryParameter("reference")
            ?: parsed.getQueryParameter("trxref")
            ?: parsed.getQueryParameter("paystack_ref")
    }.getOrNull()?.trim().orEmpty()

    return extracted.ifBlank { fallbackReference.trim().ifBlank { "CALLBACK" } }
}

private fun launchPaystackExternalIntentIfNeeded(view: WebView?, url: String?): Boolean {
    val raw = url?.trim().orEmpty()
    if (raw.isBlank()) return false
    val lower = raw.lowercase(Locale.US)
    if (lower.startsWith("http://") || lower.startsWith("https://") || lower == "about:blank" || lower.startsWith("javascript:")) {
        return false
    }
    val ctx = view?.context ?: return true
    try {
        if (lower.startsWith("intent://")) {
            val parsedIntent = Intent.parseUri(raw, Intent.URI_INTENT_SCHEME)
            parsedIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val fallback = parsedIntent.getStringExtra("browser_fallback_url")
            if (parsedIntent.resolveActivity(ctx.packageManager) != null) {
                ctx.startActivity(parsedIntent)
            } else if (!fallback.isNullOrBlank()) {
                view.loadUrl(fallback)
            } else {
                Toast.makeText(ctx, "No supported bank/wallet app found for this link; tap Verify or use Bank/Transfer inside Paystack.", Toast.LENGTH_LONG).show()
            }
            return true
        }
        val actionIntent = Intent(Intent.ACTION_VIEW, Uri.parse(raw)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(actionIntent)
    } catch (_: Throwable) {
        if (lower.startsWith("tel:")) {
            Toast.makeText(ctx, "Copy the USSD code on screen and dial it on your phone, then tap Verify.", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(ctx, "Continue inside Paystack portal or open in Browser to authorize.", Toast.LENGTH_SHORT).show()
        }
    }
    return true
}

@Composable
internal fun PaystackPortalWebViewDialog(
    authUrl: String,
    reference: String,
    onDismissReturnToCheckout: () -> Unit,
    onCallbackDetectedAndVerify: (String) -> Unit,
    onOpenInBrowserFallback: (String) -> Unit
) {
    var pageLoading by remember(authUrl) { mutableStateOf(true) }
    var webViewUnavailable by remember(authUrl) { mutableStateOf(false) }
    var handledCallback by remember(authUrl, reference) { mutableStateOf(false) }

    fun handlePotentialCallback(view: WebView?, url: String?): Boolean {
        val detected = extractInterceptedPaystackCallbackRef(url.orEmpty(), reference)
        if (detected != null) {
            view?.stopLoading()
            if (!handledCallback) {
                handledCallback = true
                onCallbackDetectedAndVerify(detected)
            }
            return true
        }
        return launchPaystackExternalIntentIfNeeded(view, url)
    }

    Dialog(
        onDismissRequest = onDismissReturnToCheckout,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.90f)
                .testTag("paystack_portal_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(
                    color = PaystackNavy,
                    contentColor = Color.White,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = PaystackTeal, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Paystack Secure Portal",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.5.sp,
                                    color = Color.White
                                )
                                Text(
                                    text = "Cards (MC/Verve/Visa) • OPay • Transfer • USSD • Ref $reference",
                                    fontSize = 10.sp,
                                    color = Color.White.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        TextButton(
                            onClick = { onOpenInBrowserFallback(authUrl) },
                            modifier = Modifier.testTag("paystack_portal_browser_fallback_button")
                        ) {
                            Text("Browser", color = PaystackTeal, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        IconButton(
                            onClick = onDismissReturnToCheckout,
                            modifier = Modifier.testTag("paystack_portal_close_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Return to Checkout", tint = Color.White)
                        }
                    }
                }

                if (pageLoading && !webViewUnavailable) {
                    LinearProgressIndicator(
                        color = PaystackTeal,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color.White)
                ) {
                    if (webViewUnavailable) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Paystack WebView is unavailable on this device.",
                                fontWeight = FontWeight.Bold,
                                color = PaystackNavy,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = { onOpenInBrowserFallback(authUrl) },
                                colors = ButtonDefaults.buttonColors(containerColor = PaystackTeal, contentColor = PaystackNavy)
                            ) {
                                Text("Open Paystack in Browser", fontWeight = FontWeight.Black)
                            }
                        }
                    } else {
                        AndroidView(
                            factory = { ctx ->
                                try {
                                    WebView(ctx).apply {
                                        settings.javaScriptEnabled = true
                                        settings.domStorageEnabled = true
                                        settings.javaScriptCanOpenWindowsAutomatically = true
                                        settings.setSupportMultipleWindows(true)
                                        settings.loadWithOverviewMode = true
                                        settings.useWideViewPort = true
                                        runCatching {
                                            CookieManager.getInstance().setAcceptCookie(true)
                                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                        }
                                        webChromeClient = object : WebChromeClient() {
                                            override fun onCreateWindow(
                                                view: WebView?,
                                                isDialog: Boolean,
                                                isUserGesture: Boolean,
                                                resultMsg: Message?
                                            ): Boolean {
                                                val parentWebView = view ?: return false
                                                val popupWebView = WebView(parentWebView.context)
                                                popupWebView.webViewClient = object : WebViewClient() {
                                                    override fun shouldOverrideUrlLoading(
                                                        pView: WebView?,
                                                        request: WebResourceRequest?
                                                    ): Boolean {
                                                        val targetUrl = request?.url?.toString().orEmpty()
                                                        if (targetUrl.isNotBlank()) {
                                                            if (!handlePotentialCallback(parentWebView, targetUrl)) {
                                                                parentWebView.loadUrl(targetUrl)
                                                            }
                                                        }
                                                        return true
                                                    }
                                                }
                                                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                                transport.webView = popupWebView
                                                resultMsg.sendToTarget()
                                                return true
                                            }
                                        }
                                        webViewClient = object : WebViewClient() {
                                            override fun shouldOverrideUrlLoading(
                                                view: WebView?,
                                                request: WebResourceRequest?
                                            ): Boolean {
                                                val target = request?.url?.toString().orEmpty()
                                                return handlePotentialCallback(view, target)
                                            }

                                            @Deprecated("Deprecated in Java")
                                            override fun shouldOverrideUrlLoading(
                                                view: WebView?,
                                                url: String?
                                            ): Boolean {
                                                return handlePotentialCallback(view, url)
                                            }

                                            override fun onPageStarted(
                                                view: WebView?,
                                                url: String?,
                                                favicon: android.graphics.Bitmap?
                                            ) {
                                                pageLoading = true
                                                handlePotentialCallback(view, url)
                                            }

                                            override fun doUpdateVisitedHistory(
                                                view: WebView?,
                                                url: String?,
                                                isReload: Boolean
                                            ) {
                                                handlePotentialCallback(view, url)
                                            }

                                            override fun onPageFinished(view: WebView?, url: String?) {
                                                pageLoading = false
                                                handlePotentialCallback(view, url)
                                            }
                                        }
                                        loadUrl(authUrl)
                                    }
                                } catch (_: Throwable) {
                                    webViewUnavailable = true
                                    pageLoading = false
                                    android.view.View(ctx)
                                }
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("paystack_portal_webview")
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismissReturnToCheckout,
                            modifier = Modifier
                                .weight(0.9f)
                                .height(48.dp)
                                .testTag("paystack_portal_return_checkout_button")
                        ) {
                            Text("Return to Checkout", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = {
                                if (!handledCallback) {
                                    handledCallback = true
                                    onCallbackDetectedAndVerify(reference)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PaystackTeal, contentColor = PaystackNavy),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(48.dp)
                                .testTag("paystack_portal_verify_and_return_button")
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("I Have Paid — Verify Now", fontSize = 11.5.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
    }
}

