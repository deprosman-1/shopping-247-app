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
import com.example.ui.components.DualAxisScrollContainer
import com.example.ui.components.OrderOneHourActionWindowCard
import com.example.ui.components.OrderPodPaystackAccountCard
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
    var selectedDeliveryOption by remember { mutableStateOf<com.example.data.model.DeliveryOption?>(null) }

    LaunchedEffect(deliveryOptions) {
        if (selectedDeliveryOption == null && deliveryOptions.isNotEmpty()) {
            selectedDeliveryOption = deliveryOptions.first()
        }
    }

    val baseOptionFee = selectedDeliveryOption?.price ?: 0.0
    val zoneFee = selectedDeliveryZone.fee
    val deliveryFee = if (flatShippingConfig.isActive) flatShippingConfig.amount else (baseOptionFee + zoneFee)
    val vatAmount = if (vatPercent > 0.0) (subtotal * (vatPercent / 100.0)) else 0.0
    val total = subtotal + deliveryFee + vatAmount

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
    val initMethod = remember {
        PaymentMethod.entries.firstOrNull {
            it.name == checkoutSnapshot.paymentMethodName && it.isPaystackCompatibleOption
        } ?: PaymentMethod.PAYSTACK
    }
    var selectedPaymentMethod by remember { mutableStateOf(initMethod) }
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
    var receiptImageUriString by rememberSaveable { mutableStateOf(checkoutSnapshot.receiptUri) }
    val receiptImageUri = remember(receiptImageUriString) {
        receiptImageUriString.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
    }
    val pendingSharedReceipt by viewModel.pendingSharedReceipt.collectAsState()
    val topPaystackUiState by viewModel.paystackCheckoutState.collectAsState()
    val checkoutOneTimeAccount by viewModel.checkoutOneTimeAccount.collectAsState()
    val isGeneratingCheckoutOneTime by viewModel.isGeneratingCheckoutOneTimeAccount.collectAsState()
    val checkoutOneTimeError by viewModel.checkoutOneTimeAccountError.collectAsState()
    val checkoutSessionNonce by viewModel.checkoutSessionNonce.collectAsState()
    var lastConsumedCheckoutNonce by rememberSaveable { mutableStateOf(checkoutSessionNonce) }
    var lastAppliedSharedTimestamp by rememberSaveable { mutableStateOf(0L) }

    val initStepName = remember {
        CheckoutStep.entries.firstOrNull { it.name == checkoutSnapshot.stepName }?.name
            ?: if (checkoutSnapshot.pendingOrderId.isNotBlank() || checkoutSnapshot.receiptUri.isNotBlank()) {
                CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL.name
            } else {
                CheckoutStep.SELECT_DELIVERY_CONDITION.name
            }
    }
    var currentStepName by rememberSaveable { mutableStateOf(initStepName) }
    val currentStep = CheckoutStep.entries.firstOrNull { it.name == currentStepName } ?: CheckoutStep.SELECT_DELIVERY_CONDITION
    var isPlacingOrder by remember { mutableStateOf(false) }
    var showNoReceiptDialog by remember { mutableStateOf(false) }
    var activeDirectPortalMethod by remember { mutableStateOf<PaymentMethod?>(null) }
    var activePaystackPortalSession by remember { mutableStateOf<Pair<String, String>?>(null) }
    var selectedPaystackChannelMode by rememberSaveable { mutableStateOf(PaystackPaymentChannelMode.ALL_CHANNELS) }
    var pendingScrollToReceiptBox by remember { mutableStateOf(false) }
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
        receiptImageUriString,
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
                    receiptUri = receiptImageUriString,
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
            receiptImageUriString = ""
            paymentReference = "REF-${System.currentTimeMillis().toString().takeLast(6)}"
            isPlacingOrder = false
            activeDirectPortalMethod = null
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

    LaunchedEffect(pendingSharedReceipt) {
        val shared = pendingSharedReceipt ?: return@LaunchedEffect
        if (shared.receivedAtMillis != lastAppliedSharedTimestamp) {
            lastAppliedSharedTimestamp = shared.receivedAtMillis
            if (shared.receiptUri.isNotBlank()) {
                receiptImageUriString = shared.receiptUri
            }
            shared.detectedPaymentMethod?.let { method ->
                selectedPaymentMethod = method
                if (method != PaymentMethod.PAYSTACK) {
                    viewModel.dismissPaystackPendingState()
                }
            }
            if (shared.extractedReference.isNotBlank()) {
                paymentReference = shared.extractedReference
            }
            if (shared.extractedSender.isNotBlank()) {
                senderName = shared.extractedSender
            }
            if (activeDirectPortalMethod != null) {
                com.example.util.MerchantPaymentOverlayManager.clearOverlay(context)
                activeDirectPortalMethod = null
            }
            if (currentStep != CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL) {
                currentStepName = CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL.name
            }
            pendingScrollToReceiptBox = true
            val label = shared.detectedPaymentMethod?.title ?: shared.sourceAppLabel.ifBlank { "OPay / Moniepoint" }
            Toast.makeText(
                context,
                "✅ $label receipt automatically pasted — tap Submit Order and Payment Receipt!",
                Toast.LENGTH_LONG
            ).show()
        }
    }
    var appliedCheckoutBargainPrice by remember { mutableStateOf<Double?>(null) }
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
    val liveOrder = remember(placedOrderId, placedOrderSnapshot, allOrders) {
        placedOrderId?.let { id -> allOrders.find { it.orderId == id } } ?: placedOrderSnapshot
    }
    val activePendingOrder = remember(liveOrder, topPaystackUiState.orderId, checkoutSnapshot.pendingOrderId, allOrders) {
        liveOrder ?: topPaystackUiState.orderId.takeIf { it.isNotBlank() }?.let { id ->
            allOrders.find { it.orderId == id }
        } ?: checkoutSnapshot.pendingOrderId.takeIf { it.isNotBlank() }?.let { id ->
            allOrders.find { it.orderId == id }
        }
    }

    val checkoutCoroutineScope = rememberCoroutineScope()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            receiptImageUriString = uri.toString()
            Toast.makeText(context, "Payment Receipt Selected!", Toast.LENGTH_SHORT).show()
        }
    }

    val documentReceiptLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.attachPickedOrDownloadedReceipt(
                context = context,
                sourceUri = uri,
                fallbackMethod = activeDirectPortalMethod ?: selectedPaymentMethod
            ) { ok, msg ->
                if (!ok) {
                    receiptImageUriString = uri.toString()
                }
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    LaunchedEffect(currentCustomer, savedDeliveryInfo, savedSenderName) {
        val autoName = currentCustomer?.fullName?.takeIf { it.isNotBlank() } ?: savedDeliveryInfo.fullName
        val autoPhone = currentCustomer?.phoneNumber?.takeIf { it.isNotBlank() } ?: savedDeliveryInfo.phoneNumber
        val autoAddress = currentCustomer?.deliveryAddress?.takeIf { it.isNotBlank() } ?: savedDeliveryInfo.deliveryAddress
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
        receiptImageUriString = ""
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
                            onSelectOption = { selectedDeliveryOption = it },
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
                            onContinue = { currentStepName = CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL.name },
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
                            onOpenChangeLocation = { showRelocationDialog = true }
                        )
                    }

                    CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL -> {
                        UploadPaymentReceiptOrderConfirmationAndTotalStep(
                            cartItems = cartItems,
                            subtotal = subtotal,
                            selectedDeliveryOption = selectedDeliveryOption,
                            deliveryFee = deliveryFee,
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
                            selectedPaymentMethod = selectedPaymentMethod,
                            onSelectPaymentMethod = { method ->
                                selectedPaymentMethod = method
                                if (method != PaymentMethod.PAYSTACK) {
                                    viewModel.dismissPaystackPendingState()
                                }
                            },
                            senderName = senderName,
                            onSenderNameChange = {
                                senderName = it
                                viewModel.persistDeliveryInfoLocally(senderName = it)
                            },
                            paymentReference = paymentReference,
                            onPaymentReferenceChange = { paymentReference = it },
                            receiptImageUri = receiptImageUri,
                            onChooseReceipt = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onChooseDocumentReceipt = {
                                documentReceiptLauncher.launch(
                                    arrayOf(
                                        "image/*",
                                        "application/pdf",
                                        "application/msword",
                                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                        "text/html"
                                    )
                                )
                            },
                            onPasteCopiedReceipt = {
                                viewModel.checkClipboardForMerchantReceiptOnReturn(
                                    context = context,
                                    forceCheck = true,
                                    expectedMethod = selectedPaymentMethod
                                ) { _, msg ->
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                }
                            },
                            scrollToReceiptTrigger = pendingScrollToReceiptBox,
                            onReceiptScrolledIntoView = { pendingScrollToReceiptBox = false },
                            currentCustomer = currentCustomer,
                            hasSavedDelivery = (currentCustomer != null) || savedDeliveryInfo.fullName.isNotBlank() || savedDeliveryInfo.phoneNumber.isNotBlank() || savedDeliveryInfo.deliveryAddress.isNotBlank(),
                            nairaFormat = nairaFormat,
                            onSubmitOrder = {
                                if (isPlacingOrder) return@UploadPaymentReceiptOrderConfirmationAndTotalStep

                                if (fullName.isBlank() || phone.isBlank() || address.isBlank()) {
                                    Toast.makeText(context, "Please enter your Name, Phone and Delivery Address", Toast.LENGTH_SHORT).show()
                                    return@UploadPaymentReceiptOrderConfirmationAndTotalStep
                                }
                                val payableBeforeWallet = appliedCheckoutBargainPrice ?: (total - couponDiscountAmount - combinedLoyaltyDiscountAmount).coerceAtLeast(0.0)
                                val walletAppliedAmt = if (useWalletBalance || selectedPaymentMethod == PaymentMethod.WALLET) {
                                    minOf(userWallet.balanceNaira, payableBeforeWallet).coerceAtLeast(0.0)
                                } else 0.0
                                val walletCoversFullOrder = walletAppliedAmt >= payableBeforeWallet - 0.5 && payableBeforeWallet > 0.0
                                val isReceiptRequired = !walletCoversFullOrder &&
                                    selectedPaymentMethod != PaymentMethod.POS_TRANSFER &&
                                    selectedPaymentMethod != PaymentMethod.CASH_ON_DELIVERY &&
                                    selectedPaymentMethod != PaymentMethod.SAVED_CARD &&
                                    selectedPaymentMethod != PaymentMethod.WALLET
                                if (receiptImageUri == null && isReceiptRequired) {
                                    showNoReceiptDialog = true
                                    return@UploadPaymentReceiptOrderConfirmationAndTotalStep
                                }

                                val restoredItems = viewModel.reloadPersistedCartIfEmpty()
                                if (restoredItems.isEmpty() && activePendingOrder == null) {
                                    Toast.makeText(context, "Your cart is empty", Toast.LENGTH_SHORT).show()
                                    return@UploadPaymentReceiptOrderConfirmationAndTotalStep
                                }

                                val opayNum = activePartnerFolder?.opayAccountNumber?.takeIf { it.isNotBlank() }
                                    ?: storeProfile.opayAccountNumber.ifBlank { "Contact Store for Account" }
                                val opayName = activePartnerFolder?.opayAccountName?.takeIf { it.isNotBlank() }
                                    ?: storeProfile.opayAccountName.ifBlank { storeProfile.storeName }
                                val posId = storeProfile.posTerminalId.ifBlank { storeProfile.storeName }
                                val folderTag = if (activePartnerFolder != null) " [Folder: ${activePartnerFolder.businessName}]" else ""
                                val oneTimeTag = checkoutOneTimeAccount?.takeIf { it.accountNumber.isNotBlank() }?.let {
                                    "Paystack 1-Time (${it.bankName}: ${it.accountNumber})"
                                }
                                val accountOrTerminal = when (selectedPaymentMethod) {
                                    PaymentMethod.PAYSTACK -> oneTimeTag?.plus(folderTag) ?: "Paystack Merchant (${storeProfile.storeName})$folderTag"
                                    PaymentMethod.SAVED_CARD -> "Paystack 1-Click Saved Card (${storeProfile.storeName})$folderTag"
                                    PaymentMethod.WALLET -> "Shoppapp In-App Wallet"
                                    PaymentMethod.OPAY -> oneTimeTag?.let { "OPay via $it$folderTag" } ?: "OPay: $opayNum ($opayName)$folderTag"
                                    PaymentMethod.MONIEPOINT, PaymentMethod.PALMPAY -> oneTimeTag?.plus(folderTag) ?: "Paystack 1-Time Account (${storeProfile.storeName})$folderTag"
                                    PaymentMethod.POS_TRANSFER -> "POS Terminal: $posId"
                                    PaymentMethod.CASH_ON_DELIVERY -> "Paystack One-Time Account (Sent to App Inbox — Dispatch Rider / Agent Confirms)"
                                }

                                val receiptUrl = receiptImageUri?.toString() ?: ""

                                isPlacingOrder = true
                                viewModel.submitOrderAndPaymentReceiptAtomically(
                                    customerName = fullName,
                                    customerEmail = currentCustomer?.email?.takeIf { it.isNotBlank() }
                                        ?: com.example.data.remote.PaystackGatewayService.formatOdiyaCustomerEmail(phone),
                                    customerPhone = phone,
                                    deliveryAddress = address,
                                    paymentMethod = selectedPaymentMethod,
                                    paymentAccountOrTerminal = accountOrTerminal,
                                    paymentReference = paymentReference,
                                    senderName = senderName.ifBlank { fullName },
                                    deliveryConditionTitle = "${selectedDeliveryOption?.title ?: "Standard Delivery"} (${selectedDeliveryZone.zoneName} • ${selectedDeliveryZone.etaLabel})",
                                    deliveryFeeAmount = deliveryFee,
                                    receiptImageUrl = receiptUrl,
                                    customBargainTotal = appliedCheckoutBargainPrice,
                                    appliedCouponCode = appliedCouponCode,
                                    couponDiscountAmount = couponDiscountAmount,
                                    loyaltyPointsRedeemed = appliedLoyaltyPoints,
                                    loyaltyDiscountAmount = combinedLoyaltyDiscountAmount,
                                    specialLoyaltyOfferClaimed = effectiveSpecialLoyaltyClaimed,
                                    specialLoyaltyPriorOrderIds = specialLoyaltyPriorOrderIds,
                                    useWalletBalance = useWalletBalance || selectedPaymentMethod == PaymentMethod.WALLET,
                                    walletAppliedNaira = walletAppliedAmt
                                ) { confirmed, submittedOrder, statusMsg ->
                                    isPlacingOrder = false
                                    if (submittedOrder != null) {
                                        placedOrderSnapshot = submittedOrder
                                        placedOrderId = submittedOrder.orderId
                                        currentStepName = CheckoutStep.PAYMENT_CONFIRMED_STATUS.name
                                        Toast.makeText(context, statusMsg, Toast.LENGTH_LONG).show()
                                    } else {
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
                            appliedBargainPrice = appliedCheckoutBargainPrice,
                            onBargainPriceApplied = { approved, msg, isCapped ->
                                appliedCheckoutBargainPrice = approved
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
                            onOpenDirectPortal = { portalMethod ->
                                selectedPaymentMethod = portalMethod
                                if (portalMethod != PaymentMethod.PAYSTACK) {
                                    viewModel.dismissPaystackPendingState()
                                }
                                activeDirectPortalMethod = portalMethod
                                val payableBeforeWallet = appliedCheckoutBargainPrice ?: (total - couponDiscountAmount - combinedLoyaltyDiscountAmount).coerceAtLeast(0.0)
                                val walletAppliedAmt = if (useWalletBalance || portalMethod == PaymentMethod.WALLET) {
                                    minOf(userWallet.balanceNaira, payableBeforeWallet).coerceAtLeast(0.0)
                                } else 0.0
                                val payableAfterWallet = (payableBeforeWallet - walletAppliedAmt).coerceAtLeast(100.0)
                                val existingValidOneTime = checkoutOneTimeAccount?.takeIf {
                                    MerchantAppLauncher.isValidTransferAccountNumber(it.accountNumber)
                                }
                                if (existingValidOneTime != null) {
                                    paymentReference = existingValidOneTime.reference.ifBlank { paymentReference }
                                    MerchantAppLauncher.copyAccountToClipboard(
                                        context = context,
                                        accountNumber = existingValidOneTime.accountNumber,
                                        plainAmount = String.format(Locale.US, "%.2f", payableAfterWallet)
                                    )
                                } else if (!isGeneratingCheckoutOneTime) {
                                    viewModel.initiateCheckoutPayNowWithOneTimeAccount(
                                        context = context,
                                        paymentMethod = portalMethod,
                                        customerName = fullName,
                                        customerPhone = phone,
                                        deliveryFeeAmount = deliveryFee,
                                        customBargainTotal = appliedCheckoutBargainPrice,
                                        couponDiscountAmount = couponDiscountAmount,
                                        loyaltyDiscountAmount = combinedLoyaltyDiscountAmount,
                                        walletAppliedNaira = walletAppliedAmt,
                                        onGenerated = { oneTimeAcct, payableNow ->
                                            paymentReference = oneTimeAcct.reference
                                            checkoutCoroutineScope.launch {
                                                delay(180)
                                                val launchResult = MerchantAppLauncher.launchInstalledMerchantApp(
                                                    context = context,
                                                    method = portalMethod,
                                                    accountNumber = oneTimeAcct.accountNumber,
                                                    accountName = "${oneTimeAcct.bankName} • ${oneTimeAcct.accountName}",
                                                    storeName = storeProfile.storeName,
                                                    payableAmount = payableNow
                                                )
                                                if (launchResult.launchedInstalledApp) {
                                                    Toast.makeText(
                                                        context,
                                                        "Copied 10-digit Acct ${oneTimeAcct.accountNumber}. In ${portalMethod.title} use 'To Bank' -> ${oneTimeAcct.bankName}!",
                                                        Toast.LENGTH_LONG
                                                    ).show()
                                                }
                                            }
                                        },
                                        onFailure = { errMsg ->
                                            Toast.makeText(context, errMsg, Toast.LENGTH_LONG).show()
                                        }
                                    )
                                }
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
                                val pTotal = appliedCheckoutBargainPrice ?: (total - couponDiscountAmount - combinedLoyaltyDiscountAmount).coerceAtLeast(0.0)
                                val wAmt = if (useWalletBalance) minOf(userWallet.balanceNaira, pTotal).coerceAtLeast(0.0) else 0.0
                                viewModel.payWithSavedCardOneClick(
                                    savedCard = card,
                                    customerName = fullName,
                                    customerPhone = phone,
                                    deliveryAddress = address,
                                    deliveryConditionTitle = "${selectedDeliveryOption?.title ?: "Standard Delivery"} (${selectedDeliveryZone.zoneName} • ${selectedDeliveryZone.etaLabel})",
                                    deliveryFeeAmount = deliveryFee,
                                    customBargainTotal = appliedCheckoutBargainPrice,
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
                            },
                            onOpenChangeLocation = { showRelocationDialog = true },
                            viewModel = viewModel
                        )
                    }

                    CheckoutStep.PAYMENT_CONFIRMED_STATUS -> {
                        PaymentConfirmedStatusStep(
                            order = liveOrder,
                            receiptImageUri = receiptImageUri,
                            storeProfile = storeProfile,
                            savedDeliveryInfo = savedDeliveryInfo,
                            currentCustomer = currentCustomer,
                            nairaFormat = nairaFormat,
                            dateFormat = dateFormat,
                            viewModel = viewModel,
                            onDone = {
                                placedOrderId = null
                                placedOrderSnapshot = null
                                receiptImageUriString = ""
                                currentStepName = CheckoutStep.SELECT_DELIVERY_CONDITION.name
                                viewModel.finishCheckoutAndOpenOrders()
                            },
                            onContinueShopping = {
                                exitReceiptToHome()
                            },
                            onReturnToCheckout = {
                                placedOrderId = null
                                placedOrderSnapshot = null
                                currentStepName = CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL.name
                            }
                        )
                    }
                }
            }
        }
    }

    if (showNoReceiptDialog) {
        AlertDialog(
            onDismissRequest = { showNoReceiptDialog = false },
            title = {
                Text(
                    text = "ORDER DECLINED",
                    fontWeight = FontWeight.Black,
                    color = Color(0xFFDC2626)
                )
            },
            text = {
                Text(
                    text = "attach payment receipt to complete order process",
                    color = Color(0xFFDC2626),
                    fontWeight = FontWeight.Bold
                )
            },
            confirmButton = {
                TextButton(onClick = { showNoReceiptDialog = false }) {
                    Text("OK", fontWeight = FontWeight.Bold)
                }
            },
            shape = RoundedCornerShape(16.dp),
            containerColor = Color.White
        )
    }

    activeDirectPortalMethod?.let { portalMethod ->
        val payableNow = appliedCheckoutBargainPrice ?: (total - couponDiscountAmount - combinedLoyaltyDiscountAmount).coerceAtLeast(0.0)
        val uniformOneTime = checkoutOneTimeAccount?.takeIf {
            MerchantAppLauncher.isValidTransferAccountNumber(it.accountNumber)
        }
        val fallbackConfiguredAcct = MerchantAppLauncher.sanitizeAccountNumberForClipboard(
            activePartnerFolder?.opayAccountNumber?.takeIf { it.isNotBlank() }
                ?: storeProfile.opayAccountNumber
        )
        val portalAcctNum = uniformOneTime?.accountNumber ?: fallbackConfiguredAcct
        val portalBankName = uniformOneTime?.bankName?.takeIf { it.isNotBlank() }
            ?: if (fallbackConfiguredAcct.isNotBlank()) "OPay Wallet (Paycom)" else "Paystack-Titan / Wema Bank"
        val portalAcctName = uniformOneTime?.accountName?.takeIf { it.isNotBlank() }
            ?: activePartnerFolder?.opayAccountName?.takeIf { it.isNotBlank() }
            ?: storeProfile.opayAccountName.ifBlank { storeProfile.storeName }
        DirectPortalCheckoutDialog(
            paymentMethod = portalMethod,
            accountNumber = portalAcctNum,
            bankName = portalBankName,
            accountName = portalAcctName,
            storeName = storeProfile.storeName,
            payableAmount = payableNow,
            nairaFormat = nairaFormat,
            customerName = fullName,
            customerPhone = phone,
            customerAddress = address,
            receiptImageUri = receiptImageUri,
            isPaystackOneTimeAccount = uniformOneTime != null,
            isGeneratingAccount = isGeneratingCheckoutOneTime,
            accountGenerationError = checkoutOneTimeError,
            onRetryGenerateAccount = {
                val wAmt = if (useWalletBalance || portalMethod == PaymentMethod.WALLET) {
                    minOf(userWallet.balanceNaira, payableNow).coerceAtLeast(0.0)
                } else 0.0
                viewModel.initiateCheckoutPayNowWithOneTimeAccount(
                    context = context,
                    paymentMethod = portalMethod,
                    customerName = fullName,
                    customerPhone = phone,
                    deliveryFeeAmount = deliveryFee,
                    customBargainTotal = appliedCheckoutBargainPrice,
                    couponDiscountAmount = couponDiscountAmount,
                    loyaltyDiscountAmount = combinedLoyaltyDiscountAmount,
                    walletAppliedNaira = wAmt,
                    onGenerated = { oneTimeAcct, amtNow ->
                        paymentReference = oneTimeAcct.reference
                        Toast.makeText(
                            context,
                            "Ready: ${oneTimeAcct.accountNumber} (${oneTimeAcct.bankName}) • ${nairaFormat.format(amtNow)}",
                            Toast.LENGTH_LONG
                        ).show()
                    },
                    onFailure = { errMsg ->
                        Toast.makeText(context, errMsg, Toast.LENGTH_LONG).show()
                    }
                )
            },
            onOpenPaystackWebPortal = {
                val zoneDesc = "${selectedDeliveryZone.zoneName} • ${selectedDeliveryZone.etaLabel}"
                viewModel.initiatePaystackCheckout(
                    customerName = fullName.ifBlank { "Customer" },
                    customerPhone = phone,
                    deliveryAddress = address.ifBlank { "Delivery Address" },
                    senderName = senderName.ifBlank { fullName.ifBlank { "Customer" } },
                    deliveryConditionTitle = "${selectedDeliveryOption?.title ?: "Standard Delivery"} ($zoneDesc)",
                    deliveryFeeAmount = deliveryFee,
                    customBargainTotal = appliedCheckoutBargainPrice,
                    appliedCouponCode = appliedCouponCode,
                    couponDiscountAmount = couponDiscountAmount,
                    loyaltyPointsRedeemed = appliedLoyaltyPoints,
                    loyaltyDiscountAmount = combinedLoyaltyDiscountAmount,
                    specialLoyaltyOfferClaimed = effectiveSpecialLoyaltyClaimed,
                    specialLoyaltyPriorOrderIds = specialLoyaltyPriorOrderIds,
                    receiptImageUrl = receiptImageUri?.toString().orEmpty(),
                    paymentChannelMode = selectedPaystackChannelMode,
                    onReadyToOpenUrl = { authUrl, _, ref ->
                        activeDirectPortalMethod = null
                        activePaystackPortalSession = authUrl to ref
                    },
                    onFailure = { errMsg ->
                        Toast.makeText(context, errMsg, Toast.LENGTH_LONG).show()
                    }
                )
            },
            onChooseReceipt = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onChooseDocumentReceipt = {
                documentReceiptLauncher.launch(
                    arrayOf(
                        "image/*",
                        "application/pdf",
                        "application/msword",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                        "text/html"
                    )
                )
            },
            onSendReceiptAsPdf = {
                viewModel.generateAndAttachMerchantPortalReceipt(
                    context = context,
                    format = "PDF",
                    paymentMethod = portalMethod,
                    accountNumber = portalAcctNum,
                    accountName = portalAcctName,
                    customerName = fullName,
                    customerPhone = phone,
                    deliveryAddress = address,
                    deliveryConditionTitle = "${selectedDeliveryOption?.title ?: "Standard Delivery"} (${selectedDeliveryZone.zoneName} • ${selectedDeliveryZone.etaLabel})",
                    deliveryFeeAmount = deliveryFee,
                    payableAmount = payableNow,
                    senderName = senderName.ifBlank { fullName },
                    paymentReference = paymentReference
                ) { ok, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    if (ok) {
                        com.example.util.MerchantPaymentOverlayManager.clearOverlay(context)
                        activeDirectPortalMethod = null
                        if (currentStep != CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL) {
                            currentStepName = CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL.name
                        }
                        pendingScrollToReceiptBox = true
                    }
                }
            },
            onSendReceiptAsWord = {
                viewModel.generateAndAttachMerchantPortalReceipt(
                    context = context,
                    format = "WORD",
                    paymentMethod = portalMethod,
                    accountNumber = portalAcctNum,
                    accountName = portalAcctName,
                    customerName = fullName,
                    customerPhone = phone,
                    deliveryAddress = address,
                    deliveryConditionTitle = "${selectedDeliveryOption?.title ?: "Standard Delivery"} (${selectedDeliveryZone.zoneName} • ${selectedDeliveryZone.etaLabel})",
                    deliveryFeeAmount = deliveryFee,
                    payableAmount = payableNow,
                    senderName = senderName.ifBlank { fullName },
                    paymentReference = paymentReference
                ) { ok, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    if (ok) {
                        com.example.util.MerchantPaymentOverlayManager.clearOverlay(context)
                        activeDirectPortalMethod = null
                        if (currentStep != CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL) {
                            currentStepName = CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL.name
                        }
                        pendingScrollToReceiptBox = true
                    }
                }
            },
            onWebViewReceiptDownload = { downloadUrl, mimeHint, _ ->
                checkoutCoroutineScope.launch {
                    val tempFileUri = withContext(Dispatchers.IO) {
                        runCatching {
                            val dir = java.io.File(context.cacheDir, "portal_downloads").apply { mkdirs() }
                            val lowerMime = mimeHint.lowercase()
                            val ext = when {
                                lowerMime.contains("pdf") || downloadUrl.endsWith(".pdf", ignoreCase = true) -> "pdf"
                                lowerMime.contains("wordprocessingml") || downloadUrl.endsWith(".docx", ignoreCase = true) -> "docx"
                                lowerMime.contains("msword") || lowerMime.contains("word") || downloadUrl.endsWith(".doc", ignoreCase = true) -> "doc"
                                else -> "jpg"
                            }
                            val outFile = java.io.File(dir, "portal_receipt_${System.currentTimeMillis()}.$ext")
                            if (downloadUrl.startsWith("data:", ignoreCase = true)) {
                                val commaIdx = downloadUrl.indexOf(',')
                                if (commaIdx > 0) {
                                    val meta = downloadUrl.substring(5, commaIdx)
                                    val body = downloadUrl.substring(commaIdx + 1)
                                    val bytes = if (meta.contains(";base64", ignoreCase = true)) {
                                        android.util.Base64.decode(body, android.util.Base64.DEFAULT)
                                    } else {
                                        java.net.URLDecoder.decode(body, "UTF-8").toByteArray(Charsets.UTF_8)
                                    }
                                    outFile.writeBytes(bytes)
                                    Uri.fromFile(outFile)
                                } else null
                            } else if (downloadUrl.startsWith("http://", ignoreCase = true) || downloadUrl.startsWith("https://", ignoreCase = true)) {
                                val conn = (java.net.URL(downloadUrl).openConnection() as java.net.HttpURLConnection).apply {
                                    connectTimeout = 10000
                                    readTimeout = 15000
                                    instanceFollowRedirects = true
                                }
                                conn.inputStream.use { input ->
                                    outFile.outputStream().use { output -> input.copyTo(output) }
                                }
                                if (outFile.exists() && outFile.length() > 0L) Uri.fromFile(outFile) else null
                            } else null
                        }.getOrNull()
                    }
                    if (tempFileUri != null) {
                        viewModel.attachPickedOrDownloadedReceipt(
                            context = context,
                            sourceUri = tempFileUri,
                            mimeTypeHint = mimeHint.ifBlank { null },
                            fallbackMethod = portalMethod
                        ) { ok, msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            if (ok) {
                                com.example.util.MerchantPaymentOverlayManager.clearOverlay(context)
                                activeDirectPortalMethod = null
                            }
                        }
                    } else {
                        Toast.makeText(
                            context,
                            "Tap 'Send Receipt as PDF' or 'Send Receipt as Word' above to attach directly to Checkout.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            },
            onPasteCopiedReceipt = {
                viewModel.checkClipboardForMerchantReceiptOnReturn(
                    context = context,
                    forceCheck = true,
                    expectedMethod = portalMethod
                ) { _, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
            },
            isProcessing = isPlacingOrder,
            onDismiss = {
                viewModel.checkClipboardForMerchantReceiptOnReturn(
                    context = context,
                    forceCheck = false,
                    expectedMethod = portalMethod
                )
                com.example.util.MerchantPaymentOverlayManager.clearOverlay(context)
                activeDirectPortalMethod = null
            },
            onPayNow = { simulateCredited, simulateNetDelay ->
                if (fullName.isBlank() || phone.isBlank() || address.isBlank()) {
                    Toast.makeText(context, "Please fill Customer Delivery Information below first!", Toast.LENGTH_LONG).show()
                    return@DirectPortalCheckoutDialog
                }
                val restoredPortalItems = viewModel.reloadPersistedCartIfEmpty()
                if (restoredPortalItems.isEmpty() && activePendingOrder == null) {
                    Toast.makeText(context, "Your cart is empty", Toast.LENGTH_SHORT).show()
                    return@DirectPortalCheckoutDialog
                }
                isPlacingOrder = true
                if (!simulateCredited && !simulateNetDelay && receiptImageUri != null) {
                    val acctLabel = "${portalMethod.title}: $portalAcctNum ($portalAcctName)"
                    val payableBeforeWallet = appliedCheckoutBargainPrice ?: (total - couponDiscountAmount - combinedLoyaltyDiscountAmount).coerceAtLeast(0.0)
                    val wAmt = if (useWalletBalance) minOf(userWallet.balanceNaira, payableBeforeWallet).coerceAtLeast(0.0) else 0.0
                    viewModel.submitOrderAndPaymentReceiptAtomically(
                        customerName = fullName,
                        customerEmail = currentCustomer?.email?.takeIf { it.isNotBlank() }
                            ?: com.example.data.remote.PaystackGatewayService.formatOdiyaCustomerEmail(phone),
                        customerPhone = phone,
                        deliveryAddress = address,
                        paymentMethod = portalMethod,
                        paymentAccountOrTerminal = acctLabel,
                        paymentReference = paymentReference,
                        senderName = senderName.ifBlank { fullName },
                        deliveryConditionTitle = "${selectedDeliveryOption?.title ?: "Standard Delivery"} (${selectedDeliveryZone.zoneName} • ${selectedDeliveryZone.etaLabel})",
                        deliveryFeeAmount = deliveryFee,
                        receiptImageUrl = receiptImageUri.toString(),
                        customBargainTotal = appliedCheckoutBargainPrice,
                        appliedCouponCode = appliedCouponCode,
                        couponDiscountAmount = couponDiscountAmount,
                        loyaltyPointsRedeemed = appliedLoyaltyPoints,
                        loyaltyDiscountAmount = combinedLoyaltyDiscountAmount,
                        specialLoyaltyOfferClaimed = effectiveSpecialLoyaltyClaimed,
                        specialLoyaltyPriorOrderIds = specialLoyaltyPriorOrderIds,
                        useWalletBalance = useWalletBalance,
                        walletAppliedNaira = wAmt
                    ) { _, order, statusMsg ->
                        isPlacingOrder = false
                        com.example.util.MerchantPaymentOverlayManager.clearOverlay(context)
                        activeDirectPortalMethod = null
                        if (order != null) {
                            placedOrderSnapshot = order
                            placedOrderId = order.orderId
                            currentStepName = CheckoutStep.PAYMENT_CONFIRMED_STATUS.name
                        }
                        Toast.makeText(context, statusMsg, Toast.LENGTH_LONG).show()
                    }
                } else {
                    viewModel.processDirectPortalPayment(
                        customerName = fullName,
                        customerEmail = "",
                        customerPhone = phone,
                        deliveryAddress = address,
                        paymentMethod = portalMethod,
                        portalAccountNumber = portalAcctNum,
                        portalAccountName = portalAcctName,
                        senderName = senderName.ifBlank { fullName },
                        deliveryConditionTitle = "${selectedDeliveryOption?.title ?: "Standard Delivery"} (${selectedDeliveryZone.zoneName} • ${selectedDeliveryZone.etaLabel})",
                        deliveryFeeAmount = deliveryFee,
                        simulateCreditAlertReceived = simulateCredited,
                        simulateNetworkDelay = simulateNetDelay,
                        receiptImageUrl = receiptImageUri?.toString().orEmpty(),
                        customBargainTotal = appliedCheckoutBargainPrice,
                        appliedCouponCode = appliedCouponCode,
                        couponDiscountAmount = couponDiscountAmount,
                        loyaltyPointsRedeemed = appliedLoyaltyPoints,
                        loyaltyDiscountAmount = combinedLoyaltyDiscountAmount,
                        specialLoyaltyOfferClaimed = effectiveSpecialLoyaltyClaimed,
                        specialLoyaltyPriorOrderIds = specialLoyaltyPriorOrderIds,
                        onSuccess = { order ->
                            isPlacingOrder = false
                            com.example.util.MerchantPaymentOverlayManager.clearOverlay(context)
                            activeDirectPortalMethod = null
                            placedOrderSnapshot = order
                            placedOrderId = order.orderId
                            currentStepName = CheckoutStep.PAYMENT_CONFIRMED_STATUS.name
                            val statusMsg = when (order.creditVerificationStatus) {
                                CreditVerificationStatus.CONFIRMED_CREDITED ->
                                    "✅ ORDER & PAYMENT CONFIRMATION RECEIPT generated! Shoppapp credited & protected in 24h Escrow."
                                CreditVerificationStatus.NETWORK_DELAYED_PENDING ->
                                    "⏳ Network delay queued — transfer cures automatically within 1 hour when network restores."
                                else ->
                                    "⚠️ ORDER & PAYMENT FAILED/DECLINED: Shoppapp has not received credit alert yet (not held in Escrow)."
                            }
                            Toast.makeText(context, statusMsg, Toast.LENGTH_LONG).show()
                        },
                        onFailure = { err ->
                            isPlacingOrder = false
                            Toast.makeText(context, "Portal error: $err", Toast.LENGTH_LONG).show()
                        }
                    )
                }
            }
        )
    }

    activePaystackPortalSession?.let { (portalAuthUrl, portalReference) ->
        PaystackPortalWebViewDialog(
            authUrl = portalAuthUrl,
            reference = portalReference,
            onDismissReturnToCheckout = {
                activePaystackPortalSession = null
            },
            onCallbackDetectedAndVerify = { detectedRef ->
                activePaystackPortalSession = null
                viewModel.verifyPaystackPayment(
                    reference = detectedRef.ifBlank { portalReference },
                    orderId = topPaystackUiState.orderId.ifBlank { null }
                ) { ok, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    if (ok && topPaystackUiState.orderId.isNotBlank()) {
                        placedOrderId = topPaystackUiState.orderId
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
    onOpenChangeLocation: () -> Unit = {}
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = option.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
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
                text = "Proceed with Delivery (${if (combinedDeliveryFee == 0.0) "FREE" else nairaFormat.format(combinedDeliveryFee)} • ${selectedZone.etaLabel})",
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
// STEP 3: PAYMENT RECEIPT UPLOAD & ORDER INFORMATION
// ==============================================================
@Composable
private fun PaymentReceiptUploadStep(
    order: Order?,
    selectedPaymentMethod: PaymentMethod,
    onSelectPaymentMethod: (PaymentMethod) -> Unit,
    senderName: String,
    onSenderNameChange: (String) -> Unit,
    paymentReference: String,
    onPaymentReferenceChange: (String) -> Unit,
    receiptImageUri: Uri?,
    onChooseReceipt: () -> Unit,
    onSendPaymentReceipt: () -> Unit,
    nairaFormat: NumberFormat,
    storeProfile: StoreProfileConfig = StoreProfileConfig()
) {
    // Top banner
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CyberCyan.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = CyberCyan)
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "Order Logged: ${order?.orderId ?: "ORD-PENDING"}",
                    fontWeight = FontWeight.Bold,
                    color = CyberCyan
                )
                Text(
                    text = "Upload your proof of payment so admin can process delivery dispatch.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // Order Information Recap
    Text("Order Information & Total", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Spacer(modifier = Modifier.height(6.dp))
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Recipient:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(order?.customerName ?: "Customer", fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Items:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val cleanShortSummary = order?.itemsSummary?.replace(Regex("""\s*\[Sold:[^\]]+\]"""), "")?.trim()
                Text(cleanShortSummary?.take(30) ?: "Products", fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total Payable:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(nairaFormat.format(order?.totalAmount ?: 0.0), fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
            }
        }
    }

    Spacer(modifier = Modifier.height(18.dp))

    // Payment Channel Details
    Text("Payment Account Transfer Information", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Spacer(modifier = Modifier.height(8.dp))

    // Payment Option 0: PAYSTACK
    PaymentOptionCard(
        title = "Paystack Checkout (Cards • Transfer • USSD)",
        subtitle = "Official Nigeria gateway — Debit Cards, Bank Transfer, USSD & OPay",
        brandColor = PaystackTeal,
        icon = Icons.Default.CreditCard,
        isSelected = selectedPaymentMethod == PaymentMethod.PAYSTACK,
        onSelect = { onSelectPaymentMethod(PaymentMethod.PAYSTACK) }
    ) {
        Text(
            text = "Accepts Mastercard, Verve, Visa, instant Bank Transfer, USSD & OPay via Paystack HTTPS Checkout (1.5% + ₦100 capped at ₦2,000; ₦100 waived under ₦2,500).",
            fontSize = 11.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Payment Option 1: OPAY
    PaymentOptionCard(
        title = "OPay Transfer",
        subtitle = "Instant settlement via OPay App / USSD",
        brandColor = OPayGreen,
        icon = Icons.Default.PhoneAndroid,
        isSelected = selectedPaymentMethod == PaymentMethod.OPAY,
        onSelect = { onSelectPaymentMethod(PaymentMethod.OPAY) }
    ) {
        BankTransferDetailsBox(
            bankName = "OPay (Paycom)",
            accountNumber = storeProfile.opayAccountNumber.ifBlank { "Contact Store for Account" },
            accountName = storeProfile.opayAccountName.ifBlank { storeProfile.storeName },
            brandColor = OPayGreen
        )
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Payment Option 2: POS TRANSFER (Legacy fallback — Moniepoint & PalmPay removed from active Paystack-compatible selection)
    PaymentOptionCard(
        title = "POS Terminal Transfer",
        subtitle = "Terminal debit swipe or agent slip transfer",
        brandColor = PosPurple,
        icon = Icons.Default.CreditCard,
        isSelected = selectedPaymentMethod == PaymentMethod.POS_TRANSFER,
        onSelect = { onSelectPaymentMethod(PaymentMethod.POS_TRANSFER) }
    ) {
        PosTransferDetailsBox(storeProfile = storeProfile)
    }

    Spacer(modifier = Modifier.height(16.dp))

    // UPLOAD PAYMENT RECEIPT BOX
    Text("Upload Payment Receipt Slip / Screenshot", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Text("Select photo or screenshot of your successful transaction", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

    Spacer(modifier = Modifier.height(10.dp))

    var previewZoomOpen by remember { mutableStateOf(false) }
    val previewCtx = LocalContext.current

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
        border = BorderStroke(1.5.dp, if (receiptImageUri != null) SuccessGreen else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (receiptImageUri != null) {
                // Image preview (tap to zoom)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.05f))
                        .clickable { previewZoomOpen = true }
                ) {
                    AsyncImage(
                        model = ProductImageHelper.buildImageRequest(
                            context = previewCtx,
                            imageUrl = receiptImageUri.toString(),
                            title = "Uploaded Payment Receipt",
                            highRes = true
                        ),
                        contentDescription = "Uploaded Receipt Preview (Tap to zoom)",
                        contentScale = ContentScale.Fit,
                        filterQuality = FilterQuality.High,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (previewZoomOpen) {
                    ZoomableImageDialog(
                        imageUrl = receiptImageUri.toString(),
                        title = "Uploaded Payment Receipt",
                        onDismiss = { previewZoomOpen = false }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Payment Receipt Attached & Visible", fontWeight = FontWeight.Bold, color = SuccessGreen, fontSize = 12.sp)
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = onChooseReceipt, shape = RoundedCornerShape(10.dp)) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Change Receipt Photo")
                }
            } else {
                // Empty state prompt to choose photo
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                    modifier = Modifier.size(54.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("No receipt selected yet", fontWeight = FontWeight.Bold)
                Text("Tap button below to select receipt from gallery/files", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onChooseReceipt,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("upload_receipt_picker_button")
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Select Payment Receipt Image")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = senderName,
                onValueChange = onSenderNameChange,
                label = { Text("Sender / Account Holder Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("receipt_sender_name_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = paymentReference,
                onValueChange = onPaymentReferenceChange,
                label = { Text("Payment Session ID / STAN / Reference") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("receipt_reference_input")
            )
        }
    }

    Spacer(modifier = Modifier.height(20.dp))

    // BUTTON: SEND PAYMENT RECEIPT TO ADMIN
    Button(
        onClick = onSendPaymentReceipt,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("send_payment_receipt_button"),
        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
    ) {
        Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Send Payment Receipt", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
    }

    Spacer(modifier = Modifier.height(30.dp))
}

// ==============================================================
// STEP 3: PAYMENT CONFIRMATION & OFFICIAL RECORD (TWO-PHASE LIVE)
// ==============================================================
@Composable
private fun PaymentConfirmedStatusStep(
    order: Order?,
    receiptImageUri: Uri?,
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
    var viewingSlipZoom by remember { mutableStateOf(false) }
    val slipModel = receiptImageUri ?: order?.receiptImageUrl?.takeIf { it.isNotBlank() }

    val creditStatus = order?.creditVerificationStatus ?: CreditVerificationStatus.PENDING_CREDIT
    val isConfirmed = (order?.isCreditAlertConfirmed == true) ||
            creditStatus == CreditVerificationStatus.CONFIRMED_CREDITED ||
            order?.status == OrderStatus.VERIFIED ||
            order?.status == OrderStatus.CONFIRMED ||
            order?.status == OrderStatus.OUT_FOR_DELIVERY ||
            order?.status == OrderStatus.DELIVERED
    val isFailedUncredited = creditStatus == CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED && !isConfirmed
    val isNetworkDelayed = creditStatus == CreditVerificationStatus.NETWORK_DELAYED_PENDING && !isConfirmed

    val themeColor = when {
        isConfirmed -> SuccessGreen
        isFailedUncredited -> Color(0xFFDC2626)
        else -> Color(0xFFD97706)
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
            // Clickable Shoppapp Official Target Recipient Logo
            Surface(
                onClick = {
                    targetRecipientSelected = true
                    Toast.makeText(context, "✓ ${storeProfile.storeName} Official Target Recipient Selected", Toast.LENGTH_SHORT).show()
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
                                text = "${storeProfile.storeName} • TARGET RECIPIENT",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.4.sp
                            )
                            Text(
                                text = "Click logo to confirm official store recipient",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (targetRecipientSelected) SuccessGreen else AccentGold
                    ) {
                        Text(
                            text = if (targetRecipientSelected) "SELECTED ✓" else "SELECT",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Status Icon Circle
            Surface(
                shape = CircleShape,
                color = statusBg,
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when {
                            isConfirmed -> Icons.Default.Verified
                            isFailedUncredited -> Icons.Default.Warning
                            else -> Icons.Default.Schedule
                        },
                        contentDescription = null,
                        tint = themeColor,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Automatic Credit-Alert Verification Title
            Text(
                text = when {
                    isConfirmed -> "ORDER & PAYMENT CONFIRMATION RECEIPT"
                    isFailedUncredited -> "PAYMENT FAILED OR UNCONFIRMED"
                    isNetworkDelayed -> "PAYMENT PENDING — AWAITING CONFIRMATION"
                    else -> "Payment Receipt Sent — Pending Credit Confirmation"
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
                color = themeColor
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = when {
                    isConfirmed ->
                        "Shoppapp account credit verified! Your payment is protected in 24-hour Escrow and your receipt is confirmed."
                    isFailedUncredited ->
                        "Payment Failed or Declined — NOT held in Escrow unless network cures it within 1 hour of order creation. Please retry or use a Paystack-compatible option."
                    isNetworkDelayed ->
                        "Your payment is currently pending gateway confirmation. If confirmed within 1 hour, it moves into 24-hour Shoppapp Escrow and updates automatically."
                    else ->
                        "Your order/receipt is logged. Once Paystack or Supabase verifies credit, Shoppapp locks your payment in 24-hour Escrow and sends ORDER & PAYMENT CONFIRMED."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Delivery & Credit Status Badge
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = statusBg,
                border = BorderStroke(1.dp, statusBorder)
            ) {
                Text(
                    text = when {
                        isConfirmed -> "● ORDER & PAYMENT CONFIRMED ✓"
                        isFailedUncredited -> "● FAILED OR DECLINED (EXCLUDED FROM ESCROW)"
                        isNetworkDelayed -> "● PENDING GATEWAY CONFIRMATION (1h CURE WINDOW)"
                        else -> "● PENDING — AWAITING SHOPPAPP CREDIT CONFIRMATION"
                    },
                    color = themeColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            if ((isFailedUncredited || isNetworkDelayed) && order != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (order.paymentMethod == PaymentMethod.PAYSTACK && order.paymentReference.isNotBlank()) {
                            viewModel.verifyPaystackPayment(order.paymentReference, order.orderId) { _, msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        } else {
                            viewModel.retryFailedOrderCreditCheck(order.orderId) { _, msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isFailedUncredited) Color(0xFFDC2626) else AccentGold,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("checkout_retry_credit_check_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (order.paymentMethod == PaymentMethod.PAYSTACK) "Re-Check Paystack Payment" else if (isNetworkDelayed) "Re-Check Credit Status" else "Verify Credit Alert to Shoppapp",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            if (!isConfirmed) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        if (order?.paymentMethod == PaymentMethod.PAYSTACK && order.paymentReference.isNotBlank()) {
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
                        text = "Try Again or Use Another Payment Gateway",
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

            if (!isConfirmed) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = themeColor.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, themeColor.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Schedule, contentDescription = null, tint = themeColor, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isFailedUncredited) "Pending — Retry or Switch Payment Method" else "Awaiting Automatic Gateway / Credit Confirmation",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = themeColor
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Your order stays Pending until Paystack or Supabase confirms ${storeProfile.storeName} has been credited. Once confirmed, Admin's 'Payment Confirmed' button turns ON automatically and your confirmation receipt notification is sent.",
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (order?.verificationNote.isNullOrBlank().not()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SuccessGreen.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = order?.verificationNote ?: "Verified by Admin Cashier",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SuccessGreen
                        )
                    }
                }
            }

            val isCloudConnected by viewModel.isSupabaseConnected.collectAsState()
            val isCloudBusy by viewModel.isSupabaseBusy.collectAsState()
            val needsCloudLink = remember(isCloudConnected, order) {
                viewModel.repository.supabaseSync.isPlaceholderConfig()
            }
            var checkoutSyncLink by remember { mutableStateOf("") }
            if (needsCloudLink) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFEF4444).copy(alpha = 0.08f),
                    border = BorderStroke(1.5.dp, Color(0xFFEF4444).copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "⚠️ Saved Locally — Phone Not Linked to Store Cloud",
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            color = Color(0xFFB91C1C)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Paste the Seller's Store Sync Link below (or open their depros://connect link) to upload this order & your sign-up straight to the Admin Control Room.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = checkoutSyncLink,
                            onValueChange = { checkoutSyncLink = it },
                            label = { Text("Paste Store Link or Full WhatsApp Invite") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            enabled = !isCloudBusy && checkoutSyncLink.isNotBlank(),
                            onClick = {
                                viewModel.applyStoreSyncLinkOrCredentials(checkoutSyncLink) { _, msg ->
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isCloudBusy) "Uploading Order to Admin..." else "Connect & Send Order to Admin Now", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // ==============================================================
            // TRANSFERRED INVOICE DATA: ORDER DETAILS & TIMESTAMP
            // ==============================================================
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

            // ==============================================================
            // TRANSFERRED INVOICE DATA: CUSTOMER PROFILE & SHIPPING
            // ==============================================================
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
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = SuccessGreen.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "SAVED",
                                color = SuccessGreen,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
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
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Estimated Timeline", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = if (isConfirmed) "24 - 48 Hours Express Dispatch" else "Starts once payment is confirmed credited",
                            fontWeight = FontWeight.Bold,
                            color = if (isConfirmed) SuccessGreen else themeColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // ==============================================================
            // OFFICIAL PAYMENT SETTLEMENT DETAILS
            // ==============================================================
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Payment & Settlement Details", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Payment Channel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(order?.paymentMethod?.title ?: "OPay Transfer", fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Destination Account", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(order?.paymentAccount ?: storeProfile.storeName, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Sender Account Name", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(order?.senderName ?: "Customer", fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Session / STAN / Ref", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(order?.paymentReference ?: "REF-OFFICIAL", fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    }
                    if (!order?.partnerName.isNullOrBlank()) {
                        val partnersList by viewModel.partnerOrganizations.collectAsState()
                        val orderPartner = partnersList.find { it.id == order?.partnerId }
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = AccentGold.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "Automated Payment Alerts Issued (${order?.partnerName})",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.5.sp,
                                    color = AccentGold
                                )
                                Text(
                                    text = "Shoppapp & ${order?.partnerName} received automated alert logs for this order.",
                                    fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (orderPartner != null && orderPartner.ownerPhone.isNotBlank() && order != null) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    OutlinedButton(
                                        onClick = {
                                            WhatsAppHelper.sendPartnerPaymentAlert(
                                                context = context,
                                                recipientPhone = orderPartner.ownerPhone,
                                                partnerName = orderPartner.businessName,
                                                orderId = order.orderId,
                                                customerName = order.customerName,
                                                customerPhone = order.customerPhone,
                                                productDetails = order.itemsSummary,
                                                grossAmount = order.totalAmount,
                                                commissionPercent = orderPartner.stipulatedCommissionPercent,
                                                commissionProfit = order.partnerCommissionAmount,
                                                partnerNetPayout = order.partnerNetPayout,
                                                paymentMethodLabel = order.paymentMethod.title,
                                                paymentAccount = order.paymentAccount,
                                                paymentRef = order.paymentReference,
                                                storeProfile = storeProfile
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Send Automated Alert Copy via WhatsApp", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // ==============================================================
            // TRANSFERRED INVOICE DATA: ORDERED ITEMS BREAKDOWN
            // ==============================================================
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
                                    if (line.lineTotalText.isNotBlank() || line.unitPriceText.isNotBlank()) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(horizontalAlignment = Alignment.End) {
                                            if (line.lineTotalText.isNotBlank()) {
                                                Text(
                                                    text = line.lineTotalText,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Black,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            if (line.unitPriceText.isNotBlank()) {
                                                Text(
                                                    text = "@ ${line.unitPriceText}",
                                                    fontSize = 10.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                                if (idx < parsedSlip.items.size - 1) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                                }
                            }
                            if (parsedSlip.deliveryConditionAndFee.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                Text(
                                    text = "Shipping / Delivery: ${parsedSlip.deliveryConditionAndFee}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = CyberCyan
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Registered in order archive.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // ==============================================================
            // TRANSFERRED INVOICE DATA: FINANCIAL TOTAL BREAKDOWN
            // ==============================================================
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
                                text = if (isConfirmed) "SUM TOTAL PAID" else "ORDER TOTAL (PENDING PAYMENT CONFIRMATION)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = if (isConfirmed) MaterialTheme.colorScheme.primary else themeColor
                            )
                            Text("Official Payable Amount", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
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

            if (order != null && order.escrowStatus != EscrowStatus.NONE) {
                Spacer(modifier = Modifier.height(12.dp))
                val isHeld = order.escrowStatus == EscrowStatus.HELD
                val escrowAccent = when (order.escrowStatus) {
                    EscrowStatus.HELD -> CyberCyan
                    EscrowStatus.RELEASED -> SuccessGreen
                    EscrowStatus.REFUNDED -> AccentGold
                    else -> MaterialTheme.colorScheme.primary
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = escrowAccent.copy(alpha = 0.12f),
                    border = BorderStroke(1.2.dp, escrowAccent.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth().testTag("checkout_escrow_status_card")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = escrowAccent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Shoppapp Escrow: ${order.escrowStatus.label}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                color = escrowAccent
                            )
                        }
                        if (isHeld) {
                            Text(
                                text = "Your payment is protected in Shoppapp Escrow (24h hold) before release to Shoppapp's main account.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    viewModel.confirmOrderDeliveryAndReleaseEscrow(order.orderId) { _, msg ->
                                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color.White),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .testTag("checkout_confirm_delivery_release_escrow_button")
                            ) {
                                Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Confirm Delivery & Release Escrow", fontSize = 11.5.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }

            if (order != null) {
                val checkoutCatalog by viewModel.allProducts.collectAsState()
                val podAccountsMap by viewModel.podGeneratedAccounts.collectAsState()
                if (order.paymentMethod == PaymentMethod.CASH_ON_DELIVERY) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OrderPodPaystackAccountCard(
                        order = order,
                        generatedAccount = podAccountsMap[order.orderId],
                        onGenerateOneTimeAccount = {
                            viewModel.generatePaystackOneTimeAccountForOrder(order.orderId) { _, msg, _ ->
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        }
                    )
                }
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

            // ==============================================================
            // UPLOADED PAYMENT RECEIPT SLIP PREVIEW
            // ==============================================================
            if (slipModel != null) {
                Spacer(modifier = Modifier.height(14.dp))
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
                            Text("Uploaded Payment Receipt Slip", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = (if (isConfirmed) SuccessGreen else themeColor).copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = if (isConfirmed) "VERIFIED & CONFIRMED ✓" else "ATTACHED • PENDING CONFIRMATION",
                                    color = if (isConfirmed) SuccessGreen else themeColor,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.Black.copy(alpha = 0.06f))
                                .clickable { viewingSlipZoom = true }
                        ) {
                            AsyncImage(
                                model = slipModel,
                                contentDescription = "Uploaded Receipt Slip",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tap image to view full receipt slip",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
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
                            viewModel.recordForwardedReceiptToOdiya(order, "WORD")
                            viewModel.stageGeneratedOrderReceiptForCheckout(context, order, "WORD")
                            WordInvoiceExporter.forwardWordReceiptToOdiya(context, order, storeProfile)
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
                            viewModel.recordForwardedReceiptToOdiya(order, "PDF")
                            viewModel.stageGeneratedOrderReceiptForCheckout(context, order, "PDF")
                            PdfInvoiceExporter.forwardPdfReceiptToOdiya(context, order, storeProfile)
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

    // Modal to zoom uploaded slip with pinch-to-zoom & high resolution
    if (viewingSlipZoom && slipModel != null) {
        ZoomableImageDialog(
            imageUrl = slipModel.toString(),
            title = "Payment Slip • ${order?.orderId ?: ""}".trimEnd(' ', '•'),
            onDismiss = { viewingSlipZoom = false }
        )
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

@Composable
private fun BankTransferDetailsBox(
    bankName: String,
    accountNumber: String,
    accountName: String,
    brandColor: Color,
    payableAmount: Double? = null
) {
    val context = LocalContext.current
    val nairaFormat = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply {
            maximumFractionDigits = 2
        }
    }
    val plainAmt = remember(payableAmount) {
        payableAmount?.let { String.format(Locale.US, "%.2f", it) }.orEmpty()
    }
    val copyableAccount = remember(accountNumber) {
        MerchantAppLauncher.sanitizeAccountNumberForClipboard(accountNumber)
    }
    var clipboardCopiedNotice by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Receiving Bank Name", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(bankName, fontWeight = FontWeight.Bold, color = brandColor)
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = brandColor.copy(alpha = 0.15f)
                ) {
                    Text("OFFICIAL MERCH", color = brandColor, fontSize = 9.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                }
            }

            if (copyableAccount.isNotBlank() && !bankName.contains("Paycom", ignoreCase = true)) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "In OPay: tap 'To Bank' → select '$bankName' → paste 10-digit account below (do NOT paste into 'To OPay Account').",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = brandColor
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Single-click Account Number Box
            Surface(
                onClick = {
                    if (copyableAccount.isBlank()) {
                        Toast.makeText(
                            context,
                            "Tap 'Pay Now' below to generate a valid 10-digit Paystack One-Time Account first.",
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                        MerchantAppLauncher.copyAccountToClipboard(
                            context = context,
                            accountNumber = copyableAccount,
                            plainAmount = plainAmt
                        )
                        clipboardCopiedNotice = true
                        Toast.makeText(
                            context,
                            if (plainAmt.isNotBlank()) "Copied 10-Digit Account ($copyableAccount) & Total ($plainAmt)!" else "Copied 10-Digit Account: $copyableAccount",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                shape = RoundedCornerShape(10.dp),
                color = brandColor.copy(alpha = 0.06f),
                border = BorderStroke(1.dp, brandColor.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bank_box_copy_account_box")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (copyableAccount.isNotBlank()) "Shoppapp 10-Digit Account (Tap to Copy)" else "Shoppapp Paystack 1-Time Account",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = copyableAccount.ifBlank { "Tap 'Pay Now' below to generate 10-digit NUBAN" },
                            fontWeight = FontWeight.Black,
                            fontSize = if (copyableAccount.isNotBlank()) 18.sp else 12.5.sp,
                            fontFamily = if (copyableAccount.isNotBlank()) FontFamily.Monospace else FontFamily.Default
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Tap to paste shoppapp account number and total amount",
                        tint = brandColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (payableAmount != null) {
                Spacer(modifier = Modifier.height(8.dp))
                // Single-click Total Payable Amount Box
                Surface(
                    onClick = {
                        if (copyableAccount.isNotBlank()) {
                            MerchantAppLauncher.copyAccountToClipboard(
                                context = context,
                                accountNumber = copyableAccount,
                                plainAmount = plainAmt
                            )
                            clipboardCopiedNotice = true
                            Toast.makeText(context, "Copied Account ($copyableAccount) & Amount ($plainAmt)!", Toast.LENGTH_SHORT).show()
                        } else {
                            MerchantAppLauncher.copyAmountToClipboard(context, plainAmt)
                            clipboardCopiedNotice = true
                            Toast.makeText(context, "Copied Total Amount ($plainAmt). Tap Pay Now to generate 10-digit account!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = brandColor.copy(alpha = 0.06f),
                    border = BorderStroke(1.dp, brandColor.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bank_box_copy_amount_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Total Payable Amount (Tap to Copy in Figures)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = nairaFormat.format(payableAmount),
                                fontWeight = FontWeight.Black,
                                fontSize = 17.sp,
                                color = brandColor
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy Amount", tint = brandColor, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy Amt", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = brandColor)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Single-Click Clipboard Icon with Clear Instruction Message
            Surface(
                onClick = {
                    if (copyableAccount.isBlank()) {
                        Toast.makeText(
                            context,
                            "Tap 'Pay Now' below to generate a valid 10-digit Paystack One-Time Account first.",
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                        MerchantAppLauncher.copyAccountToClipboard(
                            context = context,
                            accountNumber = copyableAccount,
                            plainAmount = plainAmt
                        )
                        clipboardCopiedNotice = true
                        Toast.makeText(
                            context,
                            "Clipboard ready: 10-Digit Account ($copyableAccount) & Amount ($plainAmt)!",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                },
                shape = RoundedCornerShape(10.dp),
                color = if (clipboardCopiedNotice) SuccessGreen.copy(alpha = 0.14f) else brandColor.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, if (clipboardCopiedNotice) SuccessGreen else brandColor.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bank_box_clipboard_paste_hint")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (clipboardCopiedNotice) Icons.Default.CheckCircle else Icons.Default.ContentCopy,
                        contentDescription = "Tap to paste shoppapp account number and total amount",
                        tint = if (clipboardCopiedNotice) SuccessGreen else brandColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (clipboardCopiedNotice) {
                            "Copied Account & Total Amount! Tap to paste shoppapp account number and total amount"
                        } else {
                            "Tap to paste shoppapp account number and total amount"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = if (clipboardCopiedNotice) SuccessGreen else brandColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text("Beneficiary: $accountName", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PosTransferDetailsBox(storeProfile: StoreProfileConfig = StoreProfileConfig()) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text("POS Terminal Merchant", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = "Terminal ID: ${storeProfile.posTerminalId.ifBlank { "Ask Store for Terminal ID" }}",
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Location: ${storeProfile.posTerminalName.ifBlank { storeProfile.storeAddress.ifBlank { storeProfile.storeName } }}",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text("After transfer, attach slip screenshot or enter 6-digit RRN reference.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UploadPaymentReceiptOrderConfirmationAndTotalStep(
    cartItems: List<com.example.data.model.CartItem>,
    subtotal: Double,
    selectedDeliveryOption: com.example.data.model.DeliveryOption?,
    deliveryFee: Double,
    flatShippingConfig: FlatShippingFeeConfig = FlatShippingFeeConfig(),
    total: Double,
    fullName: String,
    onFullNameChange: (String) -> Unit,
    phone: String,
    onPhoneChange: (String) -> Unit,
    address: String,
    onAddressChange: (String) -> Unit,
    selectedPaymentMethod: PaymentMethod,
    onSelectPaymentMethod: (PaymentMethod) -> Unit,
    senderName: String,
    onSenderNameChange: (String) -> Unit,
    paymentReference: String,
    onPaymentReferenceChange: (String) -> Unit,
    receiptImageUri: Uri?,
    onChooseReceipt: () -> Unit,
    onChooseDocumentReceipt: () -> Unit = onChooseReceipt,
    onPasteCopiedReceipt: () -> Unit = {},
    scrollToReceiptTrigger: Boolean = false,
    onReceiptScrolledIntoView: () -> Unit = {},
    currentCustomer: com.example.data.model.Customer?,
    hasSavedDelivery: Boolean,
    nairaFormat: NumberFormat,
    onSubmitOrder: () -> Unit,
    onAutofill: () -> Unit,
    onSavePermanent: () -> Unit = {},
    isPlacingOrder: Boolean,
    appliedBargainPrice: Double?,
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
    onOpenDirectPortal: (PaymentMethod) -> Unit = {},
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
    val effectivePayableTotal = (total - couponDiscountAmount - loyaltyDiscountAmount).coerceAtLeast(0.0)
    val pointsOnlyDiscountAmount = (loyaltyDiscountAmount - specialLoyaltyDiscountAmount).coerceAtLeast(0.0)
    val stageCtx = LocalContext.current
    val stageAmountNow = appliedBargainPrice ?: effectivePayableTotal
    @OptIn(ExperimentalFoundationApi::class)
    val receiptBoxBringIntoViewRequester = remember { BringIntoViewRequester() }
    LaunchedEffect(scrollToReceiptTrigger, receiptImageUri) {
        if (scrollToReceiptTrigger && receiptImageUri != null) {
            delay(250L)
            runCatching { receiptBoxBringIntoViewRequester.bringIntoView() }
            onReceiptScrolledIntoView()
        }
    }
    val currentOneTimeAcctForEffect by viewModel.checkoutOneTimeAccount.collectAsState()
    LaunchedEffect(stageAmountNow) {
        if (stageAmountNow > 0.0 && receiptImageUri == null && currentOneTimeAcctForEffect == null) {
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

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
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
                        text = if (deliveryFee == 0.0) "FREE" else nairaFormat.format(deliveryFee),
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
                        Text(nairaFormat.format(vatAmount), fontWeight = FontWeight.Bold)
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
                    val defaultDiscountedTotal = (total - bargainConfig.defaultBargainAmount).coerceAtLeast(total * 0.10)
                    Button(
                        onClick = {
                            onProposedBargainInputChange(defaultDiscountedTotal.toLong().toString())
                            val res = viewModel.evaluateBargain(total, defaultDiscountedTotal)
                            localBargainMsg = res.message
                            localIsCapped = res.isCappedAtMax
                            onBargainPriceApplied(res.approvedPrice, res.message, res.isCappedAtMax)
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
                            text = "⚡ Apply Default Offer: Save ${nairaFormat.format(bargainConfig.defaultBargainAmount)} (Pay ${nairaFormat.format(defaultDiscountedTotal)})",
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
                                val res = viewModel.evaluateBargain(total, proposed)
                                localBargainMsg = res.message
                                localIsCapped = res.isCappedAtMax
                                onBargainPriceApplied(res.approvedPrice, res.message, res.isCappedAtMax)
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
                            text = if (appliedBargainPrice != null) "BARGAINED TOTAL" else "CHECKOUT TOTAL",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = if (appliedBargainPrice != null) SuccessGreen else MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Final Payable Amount",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        if (appliedBargainPrice != null || couponDiscountAmount > 0.0 || loyaltyDiscountAmount > 0.0) {
                            Text(
                                text = nairaFormat.format(total),
                                style = MaterialTheme.typography.bodySmall,
                                textDecoration = TextDecoration.LineThrough,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        }
                        Text(
                            text = nairaFormat.format(appliedBargainPrice ?: effectivePayableTotal),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black,
                            color = if (appliedBargainPrice != null || couponDiscountAmount > 0.0 || loyaltyDiscountAmount > 0.0) SuccessGreen else MaterialTheme.colorScheme.primary
                        )
                        if (selectedCurrency != StoreCurrency.NGN) {
                            Text(
                                text = "≈ ${viewModel.formatDisplayPrice(appliedBargainPrice ?: effectivePayableTotal)} (${selectedCurrency.code})",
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
        val partnerSplitBreakdown = remember(partnerCartItems, subtotal, effectivePayableTotal, appliedBargainPrice, deliveryFee, couponDiscountAmount, loyaltyDiscountAmount) {
            if (partnerCartItems.isEmpty()) null
            else {
                val effMerch = appliedBargainPrice?.let { (it - deliveryFee).coerceAtLeast(0.0) }
                    ?: (subtotal - couponDiscountAmount - loyaltyDiscountAmount).coerceAtLeast(0.0)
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
            val hostStoreAcct = storeProfile.opayAccountNumber.ifBlank { storeProfile.moniepointAccountNumber }.ifBlank { storeProfile.storeName }
            val partnerDestAcct = partnerFolder?.let {
                it.opayAccountNumber.ifBlank { it.moniepointAccountNumber }.ifBlank { it.businessName }
            } ?: (partnerCartItems.firstOrNull()?.product?.partnerName ?: "Partner Account")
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
                            text = "• Auto-Deducted to ${storeProfile.storeName} Account ($hostStoreAcct): ${nairaFormat.format(pShare247)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = SuccessGreen
                        )
                        Text(
                            text = "• Remaining Balance to Partner Account ($partnerDestAcct): ${nairaFormat.format(pNet)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = CyberCyan
                        )
                    }
                    Text(
                        text = "Automated payment alerts notify both ${storeProfile.storeName} & the Partner upon payment.",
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
                    text = "PAYSTACK ONE-TIME ACCOUNT & COMPATIBLE CHANNELS (PAYSTACK • CARDS • TRANSFER • USSD • OPAY)",
                    fontWeight = FontWeight.Black,
                    fontSize = 11.5.sp,
                    color = CyberCyan
                )
                Text(
                    text = "Tapping \"Pay Now\" signals Paystack to generate a uniform Paystack One-Time Account Number and automatically pastes BOTH the account number and total Naira amount into your merchant bank portal. Debit/Credit Cards (${storeProfile.paystackAcceptedCardBrands}), Bank Transfer, USSD, OPay, and POD/Pickup Station are supported.",
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        val effectiveOpayNum = MerchantAppLauncher.sanitizeAccountNumberForClipboard(
            partnerFolder?.opayAccountNumber?.takeIf { it.isNotBlank() }
                ?: storeProfile.opayAccountNumber
        )
        val effectiveOpayName = partnerFolder?.opayAccountName?.takeIf { it.isNotBlank() }
            ?: storeProfile.opayAccountName.ifBlank { storeProfile.storeName }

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
        var lastSyncedPaystackReceiptKey by remember { mutableStateOf("") }
        LaunchedEffect(receiptImageUri, paystackUiState.orderId, selectedPaymentMethod) {
            val activeOrderId = paystackUiState.orderId
            val currentUriStr = receiptImageUri?.toString().orEmpty()
            val syncKey = "$activeOrderId|$currentUriStr"
            if (selectedPaymentMethod == PaymentMethod.PAYSTACK &&
                activeOrderId.isNotBlank() &&
                currentUriStr.isNotBlank() &&
                syncKey != lastSyncedPaystackReceiptKey
            ) {
                lastSyncedPaystackReceiptKey = syncKey
                viewModel.attachReceiptToPaystackOrder(
                    orderId = activeOrderId,
                    receiptImageUrl = currentUriStr,
                    senderName = senderName.ifBlank { fullName },
                    paymentReference = paystackUiState.reference
                )
            }
        }

        // JUMIAPAY ESCROW PROTECTION SHIELD, IN-APP WALLET & SAVED CARDS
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
                        text = "SHOPPAPP 24-HOUR BUYER-PROTECTION ESCROW",
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp,
                        color = SuccessGreen
                    )
                    Text(
                        text = "All confirmed payments (Online Prepaid, Home POD, and Pickup Station) stay locked in Escrow for 24 hours before release to Shoppapp's main account. Failed or declined payments are NOT held unless network cures them within 1 hour.",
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

        PaymentOptionCard(
            title = if (paystackSplitPlan.hasActiveSubaccountSplit) {
                "Paystack Split Checkout (Auto Partner Payout)"
            } else {
                "Paystack Checkout (Cards • Bank • USSD • OPay)"
            },
            subtitle = "Nigeria #1 Automated Gateway • Pay even WITHOUT a debit card via Bank Transfer or USSD",
            brandColor = PaystackTeal,
            icon = Icons.Default.CreditCard,
            isSelected = selectedPaymentMethod == PaymentMethod.PAYSTACK,
            onSelect = { onSelectPaymentMethod(PaymentMethod.PAYSTACK) },
            modifier = Modifier.testTag("checkout_paystack_card")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = PaystackTeal.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, PaystackTeal.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = "TIER 1 • INSTANT AUTOMATED CHECKOUT (CARDS • USSD • TRANSFER)",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black,
                        color = PaystackTeal,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = "Pay with Debit/Credit Card (${storeProfile.paystackAcceptedCardBrands}), Bank Transfer, USSD, or OPay on Paystack. Tap Verify Payment for instant auto-confirmation — or attach your Paystack receipt image/PDF below or in Section 3 to submit order & receipt together.",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val availablePaystackModes = if (storeProfile.paystackCardPaymentEnabled) {
                    PaystackPaymentChannelMode.entries
                } else {
                    listOf(PaystackPaymentChannelMode.ALL_CHANNELS)
                }
                if (storeProfile.paystackCardPaymentEnabled) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Paystack Payment Mode (${storeProfile.paystackAcceptedCardBrands})",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = PaystackTeal
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            availablePaystackModes.forEach { mode ->
                                FilterChip(
                                    selected = selectedPaystackChannelMode == mode,
                                    onClick = {
                                        onSelectPaymentMethod(PaymentMethod.PAYSTACK)
                                        onSelectPaystackChannelMode(mode)
                                    },
                                    label = { Text(mode.shortTitle, fontSize = 10.5.sp, fontWeight = FontWeight.Bold) },
                                    modifier = Modifier.testTag("paystack_channel_chip_${mode.name.lowercase()}")
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Save card token via Paystack for 1-click checkout (no PAN/CVV stored)",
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
                    }
                }
                if (paystackSplitPlan.hasPartnerItems) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (paystackSplitPlan.hasActiveSubaccountSplit) PaystackTeal.copy(alpha = 0.12f) else AccentGold.copy(alpha = 0.12f),
                        border = BorderStroke(
                            1.dp,
                            if (paystackSplitPlan.hasActiveSubaccountSplit) PaystackTeal.copy(alpha = 0.55f) else AccentGold.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("paystack_split_breakdown_card")
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (paystackSplitPlan.hasActiveSubaccountSplit) {
                                    "⚡ LIVE PAYSTACK AUTO-SPLIT ACTIVE (${paystackSplitPlan.splitMode.replace('_', ' ')})"
                                } else {
                                    "PAYSTACK SPLIT SUMMARY (Register ACCT_ Subaccount in Admin Partner Hub for auto bank routing)"
                                },
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black,
                                color = if (paystackSplitPlan.hasActiveSubaccountSplit) PaystackTeal else AccentGold
                            )
                            Text(
                                text = "• ${storeProfile.storeName} Account Share: ${nairaFormat.format(paystackSplitPlan.odiyaTotalShareNaira)} " +
                                    "(% Commission ${nairaFormat.format(paystackSplitPlan.odiyaCommissionNaira)}" +
                                    (if (paystackSplitPlan.hostingOffsetNaira > 0.0) " + Due Hosting Offset ${nairaFormat.format(paystackSplitPlan.hostingOffsetNaira)}" else "") +
                                    ")",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = SuccessGreen
                            )
                            paystackSplitPlan.allocations.forEach { alloc ->
                                val acctTag = if (alloc.subaccountCode.startsWith("ACCT_")) alloc.subaccountCode else "Pending ACCT_ Subaccount"
                                Text(
                                    text = "• ${alloc.partnerName} Net (${String.format(java.util.Locale.US, "%.1f", 100.0 - alloc.commissionPercent)}%): ${nairaFormat.format(alloc.partnerNetNaira)} [$acctTag]",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CyberCyan
                                )
                            }
                        }
                    }
                }
                Button(
                    enabled = !paystackUiState.isLoading && !isGeneratingOneTimeAccount && !isPlacingOrder,
                    onClick = {
                        if (fullName.isBlank() || phone.isBlank() || address.isBlank()) {
                            Toast.makeText(paystackContext, "Please enter Customer Delivery Information below first!", Toast.LENGTH_LONG).show()
                            return@Button
                        }
                        if (cartItems.isEmpty()) {
                            Toast.makeText(paystackContext, "Your cart is empty", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        onSelectPaymentMethod(PaymentMethod.PAYSTACK)
                        if (selectedPaystackChannelMode == PaystackPaymentChannelMode.CARD_ONLY) {
                            val zoneDesc = selectedDeliveryZone?.let { "${it.zoneName} • ${it.etaLabel}" } ?: "Standard Zone"
                            viewModel.initiatePaystackCheckout(
                                customerName = fullName,
                                customerPhone = phone,
                                deliveryAddress = address,
                                senderName = senderName.ifBlank { fullName },
                                deliveryConditionTitle = "${selectedDeliveryOption?.title ?: "Standard Delivery"} ($zoneDesc)",
                                deliveryFeeAmount = deliveryFee,
                                customBargainTotal = appliedBargainPrice,
                                appliedCouponCode = appliedCouponCode,
                                couponDiscountAmount = couponDiscountAmount,
                                loyaltyPointsRedeemed = loyaltyPointsRedeemed,
                                loyaltyDiscountAmount = loyaltyDiscountAmount,
                                specialLoyaltyOfferClaimed = specialLoyaltyDiscountAmount > 0.0,
                                specialLoyaltyPriorOrderIds = specialLoyaltyPriorOrderIds,
                                receiptImageUrl = receiptImageUri?.toString().orEmpty(),
                                paymentChannelMode = selectedPaystackChannelMode,
                                onReadyToOpenUrl = { authUrl, _, ref ->
                                    Toast.makeText(paystackContext, "Opening Paystack Portal ($ref)...", Toast.LENGTH_LONG).show()
                                    onLaunchPaystackPortal(authUrl, ref)
                                },
                                onFailure = { errMsg ->
                                    Toast.makeText(paystackContext, errMsg, Toast.LENGTH_LONG).show()
                                }
                            )
                        } else {
                            val grossPay = appliedBargainPrice ?: effectivePayableTotal
                            val wAmt = if (useWalletBalance) minOf(userWallet.balanceNaira, grossPay).coerceAtLeast(0.0) else 0.0
                            viewModel.initiateCheckoutPayNowWithOneTimeAccount(
                                context = paystackContext,
                                paymentMethod = PaymentMethod.PAYSTACK,
                                customerName = fullName,
                                customerPhone = phone,
                                deliveryFeeAmount = deliveryFee,
                                customBargainTotal = appliedBargainPrice,
                                couponDiscountAmount = couponDiscountAmount,
                                loyaltyDiscountAmount = loyaltyDiscountAmount,
                                walletAppliedNaira = wAmt,
                                onGenerated = { oneTimeAcct, payableNow ->
                                    onPaymentReferenceChange(oneTimeAcct.reference)
                                    Toast.makeText(
                                        paystackContext,
                                        "Paystack 1-Time Acct ${oneTimeAcct.accountNumber} & ${nairaFormat.format(payableNow)} ready & auto-copied!",
                                        Toast.LENGTH_LONG
                                    ).show()
                                    onOpenDirectPortal(PaymentMethod.OPAY)
                                },
                                onFailure = { errMsg ->
                                    Toast.makeText(paystackContext, errMsg, Toast.LENGTH_LONG).show()
                                }
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PaystackTeal, contentColor = PaystackNavy),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("paystack_checkout_launch_button")
                ) {
                    if (paystackUiState.isLoading || isGeneratingOneTimeAccount) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = PaystackNavy, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("GENERATING PAYSTACK 1-TIME ACCT...", fontSize = 11.5.sp, fontWeight = FontWeight.Black)
                    } else {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (selectedPaystackChannelMode == PaystackPaymentChannelMode.CARD_ONLY) {
                                "Pay by Card via Paystack (${nairaFormat.format(appliedBargainPrice ?: effectivePayableTotal)})"
                            } else {
                                "Pay Now — Paystack 1-Time Acct (${nairaFormat.format(appliedBargainPrice ?: effectivePayableTotal)})"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }

                if (selectedPaystackChannelMode != PaystackPaymentChannelMode.CARD_ONLY) {
                    OutlinedButton(
                        enabled = !paystackUiState.isLoading && !isPlacingOrder,
                        onClick = {
                            if (fullName.isBlank() || phone.isBlank() || address.isBlank()) {
                                Toast.makeText(paystackContext, "Please enter Customer Delivery Information below first!", Toast.LENGTH_LONG).show()
                                return@OutlinedButton
                            }
                            val zoneDesc = selectedDeliveryZone?.let { "${it.zoneName} • ${it.etaLabel}" } ?: "Standard Zone"
                            viewModel.initiatePaystackCheckout(
                                customerName = fullName,
                                customerPhone = phone,
                                deliveryAddress = address,
                                senderName = senderName.ifBlank { fullName },
                                deliveryConditionTitle = "${selectedDeliveryOption?.title ?: "Standard Delivery"} ($zoneDesc)",
                                deliveryFeeAmount = deliveryFee,
                                customBargainTotal = appliedBargainPrice,
                                appliedCouponCode = appliedCouponCode,
                                couponDiscountAmount = couponDiscountAmount,
                                loyaltyPointsRedeemed = loyaltyPointsRedeemed,
                                loyaltyDiscountAmount = loyaltyDiscountAmount,
                                specialLoyaltyOfferClaimed = specialLoyaltyDiscountAmount > 0.0,
                                specialLoyaltyPriorOrderIds = specialLoyaltyPriorOrderIds,
                                receiptImageUrl = receiptImageUri?.toString().orEmpty(),
                                paymentChannelMode = selectedPaystackChannelMode,
                                onReadyToOpenUrl = { authUrl, _, ref ->
                                    onLaunchPaystackPortal(authUrl, ref)
                                },
                                onFailure = { errMsg ->
                                    Toast.makeText(paystackContext, errMsg, Toast.LENGTH_LONG).show()
                                }
                            )
                        },
                        border = BorderStroke(1.dp, PaystackTeal),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("paystack_web_gateway_button")
                    ) {
                        Text("Open Paystack Card / USSD / Bank Web Portal", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaystackTeal)
                    }
                }

                checkoutOneTimeAccount?.takeIf { it.accountNumber.isNotBlank() }?.let { oneTime ->
                    val netPayableNow = ((appliedBargainPrice ?: effectivePayableTotal) -
                        (if (useWalletBalance) minOf(userWallet.balanceNaira, appliedBargainPrice ?: effectivePayableTotal).coerceAtLeast(0.0) else 0.0))
                        .coerceAtLeast(100.0)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SuccessGreen.copy(alpha = 0.10f),
                        border = BorderStroke(1.5.dp, SuccessGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("checkout_paystack_one_time_ready_card")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "UNIFORM PAYSTACK ONE-TIME ACCOUNT GENERATED",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = SuccessGreen
                            )
                            Text(
                                text = "${oneTime.bankName}: ${oneTime.accountNumber}",
                                fontSize = 16.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "${oneTime.accountName} • Total Payable: ${nairaFormat.format(netPayableNow)}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = PaystackTeal
                            )
                            Text(
                                text = "Account number & exact Naira total are auto-copied for your merchant bank portal.",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val otScope = rememberCoroutineScope()
                            Button(
                                onClick = {
                                    onPaymentReferenceChange(oneTime.reference)
                                    viewModel.generateAndAttachMerchantPortalReceipt(
                                        context = paystackContext,
                                        format = "PDF",
                                        paymentMethod = PaymentMethod.PAYSTACK,
                                        accountNumber = oneTime.accountNumber,
                                        accountName = "${oneTime.bankName} • ${oneTime.accountName}",
                                        customerName = fullName.ifBlank { "Customer" },
                                        customerPhone = phone,
                                        deliveryAddress = address,
                                        deliveryConditionTitle = selectedDeliveryOption?.title ?: "Standard Delivery",
                                        deliveryFeeAmount = deliveryFee,
                                        payableAmount = netPayableNow,
                                        senderName = senderName.ifBlank { fullName },
                                        paymentReference = oneTime.reference
                                    ) { ok, msg ->
                                        Toast.makeText(paystackContext, msg, Toast.LENGTH_LONG).show()
                                        if (ok) {
                                            otScope.launch {
                                                receiptBoxBringIntoViewRequester.bringIntoView()
                                            }
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color(0xFF052E16)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("checkout_confirm_paid_attach_receipt_button")
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("I Have Confirmed & Paid — Attach Receipt", fontSize = 11.5.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }

                if (paystackUiState.reference.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = PaystackTeal.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, PaystackTeal.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Paystack Ref: ${paystackUiState.reference}",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                color = PaystackTeal
                            )
                            if (paystackUiState.statusMessage.isNotBlank()) {
                                Text(
                                    text = paystackUiState.statusMessage,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    enabled = !paystackUiState.isLoading,
                                    onClick = {
                                        viewModel.verifyPaystackPayment(
                                            reference = paystackUiState.reference,
                                            orderId = paystackUiState.orderId.ifBlank { null }
                                        ) { _, msg ->
                                            Toast.makeText(paystackContext, msg, Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("verify_paystack_payment_button")
                                ) {
                                    Text("Verify Payment", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                                if (paystackUiState.authorizationUrl.isNotBlank()) {
                                    Button(
                                        onClick = {
                                            onLaunchPaystackPortal(paystackUiState.authorizationUrl, paystackUiState.reference)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = PaystackNavy, contentColor = Color.White),
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Text("Re-Open Portal", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            HorizontalDivider(color = PaystackTeal.copy(alpha = 0.25f))
                            Text(
                                text = "Downloaded or screenshotted a Paystack receipt? Attach it directly to this order:",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        onSelectPaymentMethod(PaymentMethod.PAYSTACK)
                                        onChooseReceipt()
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("paystack_attach_receipt_button")
                                ) {
                                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Attach Receipt", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        onSelectPaymentMethod(PaymentMethod.PAYSTACK)
                                        onChooseDocumentReceipt()
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("paystack_attach_pdf_button")
                                ) {
                                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Attach PDF", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (receiptImageUri != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (paystackUiState.orderId.isNotBlank()) {
                                            "Paystack Receipt Attached to Order ${paystackUiState.orderId}"
                                        } else {
                                            "Paystack Receipt Selected — Ready to Submit!"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SuccessGreen
                                    )
                                }
                            }
                        }
                    }
                }
                val isPaystackErrorOrCancelled = !paystackUiState.isVerifiedPaid &&
                    !paystackUiState.isLoading &&
                    paystackUiState.statusMessage.isNotBlank() &&
                    (paystackUiState.statusMessage.contains("fail", ignoreCase = true) ||
                        paystackUiState.statusMessage.contains("cancel", ignoreCase = true) ||
                        paystackUiState.statusMessage.contains("error", ignoreCase = true) ||
                        paystackUiState.statusMessage.contains("missing", ignoreCase = true) ||
                        paystackUiState.statusMessage.contains("not configured", ignoreCase = true) ||
                        paystackUiState.statusMessage.contains("unable", ignoreCase = true) ||
                        paystackUiState.statusMessage.contains("not yet", ignoreCase = true))

                if (isPaystackErrorOrCancelled) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = AccentGold.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("paystack_fallback_transfer_card")
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Cart & Delivery Saved — Switch Paystack-Compatible Option?",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black,
                                color = AccentGold
                            )
                            Text(
                                text = "Generate a Paystack One-Time Account directly via OPay Portal or select Payment on Delivery without re-entering your cart:",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        onSelectPaymentMethod(PaymentMethod.OPAY)
                                        onOpenDirectPortal(PaymentMethod.OPAY)
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Text("Use OPay (Paystack 1-Time)", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = OPayGreen)
                                }
                                OutlinedButton(
                                    onClick = {
                                        onSelectPaymentMethod(PaymentMethod.CASH_ON_DELIVERY)
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Text("Use POD 1-Time Acct", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = SuccessGreen)
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // TIER 2 TRANSFER HOLD TIMER (30:00 countdown + quick "I Have Sent the Money" receipt jump)
        var transferHoldSecondsLeft by remember { mutableIntStateOf(30 * 60) }
        LaunchedEffect(Unit) {
            while (transferHoldSecondsLeft > 0) {
                kotlinx.coroutines.delay(1000L)
                transferHoldSecondsLeft -= 1
            }
        }
        val holdMinutes = transferHoldSecondsLeft / 60
        val holdSeconds = transferHoldSecondsLeft % 60
        val transferScope = rememberCoroutineScope()
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, OPayGreen.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tier2_transfer_countdown_banner")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TIER 2 • DIRECT WALLET TRANSFER & POD",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black,
                        color = OPayGreen
                    )
                    Text(
                        text = String.format(Locale.US, "Order rate & stock held for %02d:%02d", holdMinutes, holdSeconds),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                OutlinedButton(
                    onClick = {
                        transferScope.launch {
                            receiptBoxBringIntoViewRequester.bringIntoView()
                        }
                        if (paystackUiState.reference.isNotBlank() && selectedPaymentMethod == PaymentMethod.PAYSTACK) {
                            viewModel.verifyPaystackPayment(
                                reference = paystackUiState.reference,
                                orderId = paystackUiState.orderId.ifBlank { null }
                            ) { _, msg ->
                                Toast.makeText(paystackContext, msg, Toast.LENGTH_LONG).show()
                            }
                        } else {
                            Toast.makeText(
                                paystackContext,
                                "Great! Attach or auto-paste your transfer receipt below and tap Submit Order.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("i_have_sent_money_button")
                ) {
                    Text("I Have Sent the Money", fontSize = 10.5.sp, fontWeight = FontWeight.Black)
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        PaymentOptionCard(
            title = "OPay (via Paystack One-Time Account)",
            subtitle = if (partnerFolder?.opayAccountNumber?.isNotBlank() == true)
                "Partner OPay + Paystack 1-Time Acct (${partnerFolder.businessName})"
            else
                "Tap Pay Now to generate Paystack One-Time Acct & auto-paste into OPay app",
            brandColor = OPayGreen,
            icon = Icons.Default.PhoneAndroid,
            isSelected = selectedPaymentMethod == PaymentMethod.OPAY,
            onSelect = {
                onSelectPaymentMethod(PaymentMethod.OPAY)
                onOpenDirectPortal(PaymentMethod.OPAY)
            }
        ) {
            val validOneTime = checkoutOneTimeAccount?.takeIf {
                MerchantAppLauncher.isValidTransferAccountNumber(it.accountNumber)
            }
            BankTransferDetailsBox(
                bankName = validOneTime?.bankName?.takeIf { it.isNotBlank() }
                    ?: if (effectiveOpayNum.isNotBlank()) "OPay Wallet (Paycom)" else "Paystack-Titan / Wema Bank",
                accountNumber = validOneTime?.accountNumber ?: effectiveOpayNum,
                accountName = validOneTime?.accountName?.takeIf { it.isNotBlank() } ?: effectiveOpayName,
                brandColor = OPayGreen,
                payableAmount = appliedBargainPrice ?: effectivePayableTotal
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = { onOpenDirectPortal(PaymentMethod.OPAY) },
                colors = ButtonDefaults.buttonColors(containerColor = OPayGreen, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("direct_portal_opay_button")
            ) {
                Icon(Icons.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Pay Now with OPay / Paystack 1-Time (${nairaFormat.format(appliedBargainPrice ?: effectivePayableTotal)})",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }

        if (storeProfile.extraBankAccountNumber.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            BankTransferDetailsBox(
                bankName = storeProfile.extraBankName.ifBlank { "Additional Bank Transfer" },
                accountNumber = storeProfile.extraBankAccountNumber,
                accountName = storeProfile.extraBankAccountName.ifBlank { storeProfile.storeName },
                brandColor = CyberCyan
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        PaymentOptionCard(
            title = "POS Terminal Transfer",
            subtitle = "Terminal debit swipe or agent slip transfer",
            brandColor = PosPurple,
            icon = Icons.Default.CreditCard,
            isSelected = selectedPaymentMethod == PaymentMethod.POS_TRANSFER,
            onSelect = { onSelectPaymentMethod(PaymentMethod.POS_TRANSFER) }
        ) {
            PosTransferDetailsBox(storeProfile = storeProfile)
        }

        Spacer(modifier = Modifier.height(8.dp))

        PaymentOptionCard(
            title = "Payment on Delivery (Home POD / Pickup Station • Paystack 1-Time Acct)",
            subtitle = "Send Order Only — Paystack One-Time Acct sent to App Inbox (+24-Hr Escrow)",
            brandColor = SuccessGreen,
            icon = Icons.Default.LocalShipping,
            isSelected = selectedPaymentMethod == PaymentMethod.CASH_ON_DELIVERY,
            onSelect = { onSelectPaymentMethod(PaymentMethod.CASH_ON_DELIVERY) },
            modifier = Modifier.testTag("checkout_pod_card")
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Order-Only Confirmation + App Inbox Paystack 1-Time Account",
                        fontWeight = FontWeight.Bold,
                        color = SuccessGreen,
                        fontSize = 12.5.sp
                    )
                    Text(
                        text = "Send your order without pre-transferring. You receive an instant Order Confirmation and your Paystack One-Time Account in your App Inbox (plus Pickup Station arrival notice when applicable). On delivery/pickup, our rider or Shoppapp agent confirms credit, hands over the order, and holds funds in 24-hour Escrow before release to Shoppapp's main account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // 3. UPLOAD PAYMENT RECEIPT SLIP / SCREENSHOT
        val isPosTransferSelected = selectedPaymentMethod == PaymentMethod.POS_TRANSFER
        val isPodSelected = selectedPaymentMethod == PaymentMethod.CASH_ON_DELIVERY
        Text(
            text = when {
                isPosTransferSelected -> "3. Upload Payment Receipt (Optional for POS Machine)"
                isPodSelected -> "3. Order-Only POD — Paystack 1-Time Acct Sent to App Inbox"
                else -> "3. Upload Payment Receipt (Paystack 1-Time Acct / Cards / OPay)"
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = when {
                isPosTransferSelected -> "POS receipt upload is optional — submit directly or upload your receipt from Phone Inbox or Gallery below."
                isPodSelected -> "Payment on Delivery / Pickup Station selected — tap \"Send Order Only\" below to receive Order Confirmation and your Paystack One-Time Account in your App Inbox (24h Escrow)."
                else -> "Clicking \"Pay Now\" auto-attaches your Paystack receipt here automatically — or tap Share -> Shoppapp logo / upload from Gallery or Inbox, then tap Submit Order and Payment Receipt."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))

        var receiptPreviewZoomOpen by remember { mutableStateOf(false) }

        @OptIn(ExperimentalFoundationApi::class)
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
            border = BorderStroke(1.5.dp, if (receiptImageUri != null) SuccessGreen else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewRequester(receiptBoxBringIntoViewRequester)
                .testTag("checkout_upload_receipt_box")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (receiptImageUri != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = 0.05f))
                            .clickable { receiptPreviewZoomOpen = true }
                    ) {
                        AsyncImage(
                            model = ProductImageHelper.buildImageRequest(
                                context = context,
                                imageUrl = receiptImageUri.toString(),
                                title = "Uploaded Receipt Preview",
                                highRes = true
                            ),
                            contentDescription = "Uploaded Receipt Preview (Tap to zoom)",
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.High,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    if (receiptPreviewZoomOpen) {
                        ZoomableImageDialog(
                            imageUrl = receiptImageUri.toString(),
                            title = "Uploaded Payment Receipt",
                            onDismiss = { receiptPreviewZoomOpen = false }
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val activeSharedReceipt by viewModel.pendingSharedReceipt.collectAsState()
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (activeSharedReceipt?.receiptUri == receiptImageUri?.toString()) {
                                "Merchant Payment Receipt Automatically Pasted — Ready to Submit!"
                            } else {
                                "Payment Receipt Uploaded & Ready to Submit Together"
                            },
                            fontWeight = FontWeight.Bold,
                            color = SuccessGreen,
                            fontSize = 12.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onChooseReceipt,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Phone Gallery", fontSize = 11.5.sp)
                        }
                        OutlinedButton(
                            onClick = onChooseDocumentReceipt,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("upload_receipt_pdf_button")
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Inbox / PDF File", fontSize = 11.5.sp)
                        }
                    }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                        modifier = Modifier.size(54.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    if (isPosTransferSelected) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = SuccessGreen.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .padding(bottom = 8.dp)
                                .testTag("pos_optional_receipt_badge")
                        ) {
                            Text(
                                text = "POS Machine: Receipt Optional — Submit Directly or Upload from Inbox/Gallery",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                color = SuccessGreen,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    } else {
                        Text("No receipt selected yet", fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = if (isPosTransferSelected) {
                            "Received your POS bank payment receipt in your phone Inbox or Gallery? Upload it directly here, or skip receipt upload and tap Submit Order and Payment Receipt."
                        } else {
                            "In Paystack or OPay: click Share Receipts -> tap the Shoppapp logo (or click 'I Have Confirmed & Paid' above) to auto-attach directly here, or upload below."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onPasteCopiedReceipt,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("paste_copied_receipt_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp), tint = CyberCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Paste Copied Merchant Receipt", fontWeight = FontWeight.Bold, color = CyberCyan)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onChooseReceipt,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("upload_receipt_picker_button")
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Upload Receipt from Phone Gallery")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onChooseDocumentReceipt,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("upload_receipt_pdf_button")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Upload Receipt from Phone Inbox / Files", fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = senderName,
                    onValueChange = onSenderNameChange,
                    label = { Text("Sender / Account Holder Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("receipt_sender_name_input")
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = paymentReference,
                    onValueChange = onPaymentReferenceChange,
                    label = { Text("Payment Session ID / STAN / Reference") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("receipt_reference_input")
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
                        text = "Active Order ${activePendingOrder.orderId} • Ready for Receipt & Credit Verification",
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

        // 6. ACTION BUTTON: SUBMIT ORDER AND PAYMENT RECEIPT TOGETHER (OR ORDER ONLY FOR POD)
        Button(
            onClick = {
                if (!isPlacingOrder) {
                    onSubmitOrder()
                }
            },
            enabled = !isPlacingOrder,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("send_orders_and_receipt_button"),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isPlacingOrder) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else MaterialTheme.colorScheme.primary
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
                    text = if (selectedPaymentMethod == PaymentMethod.CASH_ON_DELIVERY) {
                        "SENDING ORDER..."
                    } else {
                        "SUBMITTING ORDER & RECEIPT..."
                    },
                    fontWeight = FontWeight.Black
                )
            } else {
                Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (selectedPaymentMethod == PaymentMethod.CASH_ON_DELIVERY) {
                        "Send Order Only — Get Paystack 1-Time Acct (${nairaFormat.format(appliedBargainPrice ?: effectivePayableTotal)})"
                    } else {
                        "Submit Order and Payment Receipt (${nairaFormat.format(appliedBargainPrice ?: effectivePayableTotal)})"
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

@Composable
private fun DirectPortalCheckoutDialog(
    paymentMethod: PaymentMethod,
    accountNumber: String,
    bankName: String = "",
    accountName: String,
    storeName: String,
    payableAmount: Double,
    nairaFormat: NumberFormat,
    customerName: String,
    customerPhone: String,
    customerAddress: String,
    receiptImageUri: Uri? = null,
    isPaystackOneTimeAccount: Boolean = false,
    isGeneratingAccount: Boolean = false,
    accountGenerationError: String? = null,
    onRetryGenerateAccount: () -> Unit = {},
    onOpenPaystackWebPortal: () -> Unit = {},
    onChooseReceipt: () -> Unit = {},
    onChooseDocumentReceipt: () -> Unit = {},
    onSendReceiptAsPdf: () -> Unit = {},
    onSendReceiptAsWord: () -> Unit = {},
    onWebViewReceiptDownload: (url: String, mimeType: String, contentDisposition: String) -> Unit = { _, _, _ -> },
    onPasteCopiedReceipt: () -> Unit = {},
    isProcessing: Boolean,
    onDismiss: () -> Unit,
    onPayNow: (simulateCredited: Boolean, simulateNetworkDelay: Boolean) -> Unit
) {
    val context = LocalContext.current
    val portalCoroutineScope = rememberCoroutineScope()
    val copyableAccount = remember(accountNumber) {
        MerchantAppLauncher.sanitizeAccountNumberForClipboard(accountNumber)
    }
    val resolvedBankName = remember(bankName, isPaystackOneTimeAccount, paymentMethod) {
        bankName.ifBlank {
            if (isPaystackOneTimeAccount) "Paystack-Titan / Wema Bank" else paymentMethod.title
        }
    }
    val requiresOtherBankRoutingInOpay = isPaystackOneTimeAccount ||
        !resolvedBankName.contains("Paycom", ignoreCase = true)
    val portalColor = when (paymentMethod) {
        PaymentMethod.PAYSTACK -> PaystackTeal
        PaymentMethod.OPAY -> OPayGreen
        PaymentMethod.MONIEPOINT -> MoniepointBlue
        PaymentMethod.PALMPAY -> PalmPayPurple
        else -> SuccessGreen
    }
    val merchantPortalUrl = when (paymentMethod) {
        PaymentMethod.OPAY -> "https://www.opayweb.com/"
        PaymentMethod.MONIEPOINT -> "https://moniepoint.com/"
        PaymentMethod.PALMPAY -> "https://www.palmpay.com/"
        PaymentMethod.PAYSTACK -> "https://paystack.com/"
        else -> "https://www.opayweb.com/"
    }
    var targetLogoSelected by remember { mutableStateOf(true) }
    var simulateNetworkDelay by remember { mutableStateOf(false) }
    var simulateCreditAlert by remember { mutableStateOf(false) }
    var showLivePortalWebView by remember { mutableStateOf(false) }
    var webPageLoading by remember { mutableStateOf(true) }
    var webViewUnavailable by remember { mutableStateOf(false) }
    val installedAppPackage = remember(paymentMethod) {
        MerchantAppLauncher.findInstalledMerchantPackage(context, paymentMethod)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(2.dp, portalColor),
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.92f)
                .testTag("direct_portal_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isPaystackOneTimeAccount) "PAYSTACK 1-TIME TRANSFER PORTAL" else "${paymentMethod.title.uppercase()} MERCHANT CHECKOUT",
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp,
                            color = portalColor
                        )
                        Text(
                            text = if (copyableAccount.isNotBlank()) {
                                "10-digit NUBAN ($copyableAccount) & exact amount copied for Bank Transfer"
                            } else {
                                "Generating verified 10-digit Paystack One-Time Account..."
                            },
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("direct_portal_return_to_app_button")
                    ) {
                        Text("Return to Complete Payment", fontWeight = FontWeight.Black, fontSize = 11.sp)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close Portal")
                    }
                }

                // OPay -> Paystack Bank Transfer Routing Alert & Generation Status
                if (isGeneratingAccount && copyableAccount.isBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = PaystackTeal.copy(alpha = 0.12f),
                        border = BorderStroke(1.2.dp, PaystackTeal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("direct_portal_generating_banner")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LinearProgressIndicator(color = PaystackTeal, modifier = Modifier.fillMaxWidth())
                            Text(
                                text = "Generating 10-digit Paystack One-Time Account... Please wait before copying to OPay.",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = PaystackTeal
                            )
                        }
                    }
                } else if (!accountGenerationError.isNullOrBlank() && copyableAccount.isBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFDC2626).copy(alpha = 0.10f),
                        border = BorderStroke(1.2.dp, Color(0xFFDC2626).copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("direct_portal_error_banner")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "10-Digit One-Time Account Unavailable",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFFDC2626)
                            )
                            Text(
                                text = accountGenerationError,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = onRetryGenerateAccount,
                                    modifier = Modifier.weight(1f).heightIn(min = 44.dp).testTag("direct_portal_retry_account_button")
                                ) {
                                    Text("Retry 1-Time Acct", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = onOpenPaystackWebPortal,
                                    colors = ButtonDefaults.buttonColors(containerColor = PaystackTeal, contentColor = PaystackNavy),
                                    modifier = Modifier.weight(1f).heightIn(min = 44.dp).testTag("direct_portal_paystack_web_button")
                                ) {
                                    Text("Open Paystack Web", fontSize = 11.sp, fontWeight = FontWeight.Black)
                                }
                            }
                        }
                    }
                }

                // Installed Native App Launch Card vs New-Customer Google Play Install (Strictly Gated)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (installedAppPackage != null) SuccessGreen.copy(alpha = 0.12f) else AccentGold.copy(alpha = 0.12f),
                    border = BorderStroke(1.2.dp, if (installedAppPackage != null) SuccessGreen else AccentGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("direct_portal_app_redirect_card")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (installedAppPackage != null) {
                            Text(
                                text = "✅ ${paymentMethod.title} App Installed ($installedAppPackage)",
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp,
                                color = SuccessGreen
                            )
                            Text(
                                text = if (copyableAccount.isNotBlank()) {
                                    if (requiresOtherBankRoutingInOpay) {
                                        "10-Digit Acct ($copyableAccount) & Amount (${nairaFormat.format(payableAmount)}) are copied. IN ${paymentMethod.title.uppercase()}: tap 'To Bank' (Other Banks) -> select '$resolvedBankName' -> paste account. Do NOT paste into 'To OPay Account' (that box rejects non-OPay bank accounts)."
                                    } else {
                                        "Both Shoppapp Account ($copyableAccount) and Payable Amount (${nairaFormat.format(payableAmount)}) are auto-copied when ${paymentMethod.title} opens."
                                    }
                                } else {
                                    "Wait for your 10-digit Paystack account to finish generating above, or open Paystack Web Portal to pay directly with ${paymentMethod.title} / Bank / Card."
                                },
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Button(
                                enabled = copyableAccount.isNotBlank() && !isGeneratingAccount,
                                onClick = {
                                    val res = MerchantAppLauncher.launchInstalledMerchantApp(
                                        context = context,
                                        method = paymentMethod,
                                        accountNumber = copyableAccount,
                                        accountName = "$resolvedBankName • $accountName",
                                        storeName = storeName,
                                        payableAmount = payableAmount
                                    )
                                    val plainAmt = String.format(Locale.US, "%.2f", payableAmount)
                                    Toast.makeText(
                                        context,
                                        if (res.launchedInstalledApp) {
                                            if (requiresOtherBankRoutingInOpay) {
                                                "Copied $copyableAccount! In ${paymentMethod.title}, tap 'To Bank' -> '$resolvedBankName' (Amt: $plainAmt)"
                                            } else {
                                                "Opening ${paymentMethod.title} with Account ($copyableAccount) & Amount ($plainAmt) copied!"
                                            }
                                        } else {
                                            "Shoppapp account ($copyableAccount) & amount copied!"
                                        },
                                        Toast.LENGTH_LONG
                                    ).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = portalColor, contentColor = Color.White),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                                    .testTag("direct_portal_launch_installed_app_button")
                            ) {
                                Icon(Icons.Default.PhoneAndroid, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (copyableAccount.isNotBlank()) "Open Installed ${paymentMethod.title} App" else "Awaiting 10-Digit Account...",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp
                                )
                            }
                        } else {
                            Text(
                                text = "New to ${paymentMethod.title}? App Not Installed",
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp,
                                color = AccentGold
                            )
                            Text(
                                text = "Transfer from any Nigerian bank/wallet app using the Receiving Bank ($resolvedBankName) and 10-digit Account below, or pay directly in Paystack Web Portal.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            OutlinedButton(
                                onClick = { MerchantAppLauncher.openGooglePlayForNewCustomer(context, paymentMethod) },
                                border = BorderStroke(1.dp, AccentGold),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .testTag("direct_portal_google_play_install_button")
                            ) {
                                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp), tint = AccentGold)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "No Account Yet? Download ${paymentMethod.title} on Google Play",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AccentGold
                                )
                            }
                        }
                    }
                }

                // Embedded Shoppapp Paystack One-Time Account Number & Exact Payable Amount in Figures
                val portalAmtPlain = remember(payableAmount) { String.format(Locale.US, "%.2f", payableAmount) }
                var portalCopiedBoth by remember { mutableStateOf(false) }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, portalColor.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("PAYSTACK ONE-TIME BANK & ACCOUNT", fontSize = 10.sp, fontWeight = FontWeight.Black, color = portalColor)
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = portalColor.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = resolvedBankName.uppercase(),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = portalColor,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }

                        if (requiresOtherBankRoutingInOpay) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = AccentGold.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics(mergeDescendants = true) {}
                                    .testTag("direct_portal_bank_routing_hint")
                            ) {
                                Text(
                                    text = "OPAY TRANSFER STEP: Use 'To Bank' (Other Banks) and choose Bank '$resolvedBankName'. Do NOT paste into 'To OPay Account' box!",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFB45309),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                if (copyableAccount.isBlank()) {
                                    Toast.makeText(
                                        context,
                                        "No valid 10-digit account ready yet — tap Retry or Open Paystack Web.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                } else {
                                    MerchantAppLauncher.copyAccountToClipboard(context, copyableAccount, portalAmtPlain)
                                    portalCopiedBoth = true
                                    Toast.makeText(
                                        context,
                                        "Copied 10-Digit Acct ($copyableAccount) for $resolvedBankName & Amt ($portalAmtPlain)!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, portalColor.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("direct_portal_account_box")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (copyableAccount.isNotBlank()) copyableAccount else if (isGeneratingAccount) "Generating 10-digit account..." else "Account unavailable — tap Retry above",
                                        fontSize = if (copyableAccount.isNotBlank()) 22.sp else 13.sp,
                                        fontWeight = FontWeight.Black,
                                        fontFamily = if (copyableAccount.isNotBlank()) FontFamily.Monospace else FontFamily.Default
                                    )
                                    Text("Bank: $resolvedBankName", fontSize = 11.5.sp, fontWeight = FontWeight.Black, color = portalColor)
                                    Text("Account Name: $accountName", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy Account", tint = portalColor)
                            }
                        }

                        Text("AMOUNT TO PAY (IN FIGURES)", fontSize = 10.sp, fontWeight = FontWeight.Black, color = portalColor)
                        Surface(
                            onClick = {
                                if (copyableAccount.isNotBlank()) {
                                    MerchantAppLauncher.copyAccountToClipboard(context, copyableAccount, portalAmtPlain)
                                    portalCopiedBoth = true
                                    Toast.makeText(context, "Copied Account ($copyableAccount) & Amount ($portalAmtPlain)!", Toast.LENGTH_SHORT).show()
                                } else {
                                    MerchantAppLauncher.copyAmountToClipboard(context, portalAmtPlain)
                                    portalCopiedBoth = true
                                    Toast.makeText(context, "Amount copied in figures: $portalAmtPlain", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, portalColor.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("direct_portal_amount_box")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = nairaFormat.format(payableAmount),
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Black,
                                    color = portalColor
                                )
                                OutlinedButton(
                                    onClick = {
                                        MerchantAppLauncher.copyAmountToClipboard(context, portalAmtPlain)
                                        portalCopiedBoth = true
                                        Toast.makeText(context, "Amount copied in figures: $portalAmtPlain", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.testTag("direct_portal_copy_amount_button")
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Copy Amount", fontSize = 11.sp)
                                }
                            }
                        }

                        Surface(
                            onClick = {
                                if (copyableAccount.isBlank()) {
                                    Toast.makeText(
                                        context,
                                        "Wait for 10-digit account generation or tap Open Paystack Web.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                } else {
                                    MerchantAppLauncher.copyAccountToClipboard(context, copyableAccount, portalAmtPlain)
                                    portalCopiedBoth = true
                                    Toast.makeText(context, "Copied 10-Digit Acct ($copyableAccount) & Amount ($portalAmtPlain)!", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (portalCopiedBoth) SuccessGreen.copy(alpha = 0.14f) else portalColor.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, if (portalCopiedBoth) SuccessGreen else portalColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("direct_portal_copy_both_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (portalCopiedBoth) Icons.Default.CheckCircle else Icons.Default.ContentCopy,
                                    contentDescription = "Tap to copy Shoppapp account number and total amount",
                                    tint = if (portalCopiedBoth) SuccessGreen else portalColor,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Tap to copy Shoppapp account number and total amount",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (portalCopiedBoth) SuccessGreen else portalColor
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onOpenPaystackWebPortal,
                            border = BorderStroke(1.dp, PaystackTeal),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 42.dp)
                                .testTag("direct_portal_switch_paystack_web_button")
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(15.dp), tint = PaystackTeal)
                            Spacer(Modifier.width(6.dp))
                            Text("Or Pay Directly in Paystack Web Portal (OPay / Bank / Card)", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = PaystackTeal)
                        }
                    }
                }

                // Upload Merchant Bank Receipt Directly into Checkout's "Upload Payment Receipt" Box
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (receiptImageUri != null) SuccessGreen.copy(alpha = 0.12f) else portalColor.copy(alpha = 0.08f),
                    border = BorderStroke(1.5.dp, if (receiptImageUri != null) SuccessGreen else portalColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("direct_portal_receipt_upload_card")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (receiptImageUri != null) {
                                "✅ BANK PAYMENT RECEIPT UPLOADED TO CHECKOUT BOX"
                            } else {
                                "STEP AFTER PAYING: UPLOAD BANK RECEIPT"
                            },
                            fontWeight = FontWeight.Black,
                            fontSize = 11.5.sp,
                            color = if (receiptImageUri != null) SuccessGreen else portalColor
                        )
                            Text(
                                text = if (receiptImageUri != null) {
                                    "Your ${paymentMethod.title} payment receipt is pasted in Checkout's 'Upload Payment Receipt' box. Tap Return to Complete Payment, then tap Submit Order and Payment Receipt."
                                } else {
                                    "Send your ${paymentMethod.title} receipt directly into Checkout's 'Upload Payment Receipt' box as PDF or Word below, or share/copy from ${paymentMethod.title}."
                                },
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "AUTO-UPLOAD GENERATED RECEIPT TO CHECKOUT BOX",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = portalColor
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onSendReceiptAsPdf,
                                    colors = ButtonDefaults.buttonColors(containerColor = portalColor, contentColor = Color.White),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("merchant_portal_send_pdf_receipt_button")
                                ) {
                                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Send Receipt as PDF", fontSize = 11.sp, fontWeight = FontWeight.Black, maxLines = 2)
                                }
                                Button(
                                    onClick = onSendReceiptAsWord,
                                    colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("merchant_portal_send_word_receipt_button")
                                ) {
                                    Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Send Receipt as Word", fontSize = 11.sp, fontWeight = FontWeight.Black, maxLines = 2)
                                }
                            }
                            if (receiptImageUri == null) {
                                OutlinedButton(
                                    onClick = onPasteCopiedReceipt,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(40.dp)
                                        .testTag("direct_portal_paste_receipt_button")
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Paste Copied Receipt", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onChooseReceipt,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("direct_portal_attach_receipt_image_button")
                                ) {
                                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (receiptImageUri != null) "Change Image" else "Attach Image", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = onChooseDocumentReceipt,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("direct_portal_attach_receipt_pdf_button")
                                ) {
                                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Attach PDF/Word", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                // Customer verification summary
                Text(
                    text = "Payer: ${customerName.ifBlank { "Enter Name Below" }} • ${customerPhone.ifBlank { "Phone Needed" }}\nDestination: ${customerAddress.ifBlank { "Address Needed" }}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Credit-Alert & Network Transmission Condition Selector
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Settlement Verification Mode", fontSize = 10.5.sp, fontWeight = FontWeight.Black)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Instant Credit Alert to Shoppapp Account", fontSize = 11.sp, modifier = Modifier.weight(1f))
                            Switch(
                                checked = simulateCreditAlert && !simulateNetworkDelay,
                                onCheckedChange = {
                                    simulateCreditAlert = it
                                    if (it) simulateNetworkDelay = false
                                }
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Simulate Network Delay (Auto-Confirm on Restore)", fontSize = 11.sp, modifier = Modifier.weight(1f))
                            Switch(
                                checked = simulateNetworkDelay,
                                onCheckedChange = { simulateNetworkDelay = it }
                            )
                        }
                    }
                }

                // Optional Merchant Web Portal Preview
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, portalColor.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Language, contentDescription = null, tint = portalColor, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Optional ${paymentMethod.title} Web Page",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp
                                )
                            }
                            OutlinedButton(
                                onClick = { showLivePortalWebView = !showLivePortalWebView },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text(if (showLivePortalWebView) "Hide Page" else "Open Web Page", fontSize = 10.5.sp)
                            }
                        }

                        if (showLivePortalWebView) {
                            if (webViewUnavailable) {
                                Text(
                                    text = "Web portal ready at $merchantPortalUrl — complete payment directly above.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                if (webPageLoading) {
                                    LinearProgressIndicator(
                                        color = portalColor,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                AndroidView(
                                    factory = { ctx ->
                                        try {
                                            WebView(ctx).apply {
                                                settings.javaScriptEnabled = true
                                                settings.domStorageEnabled = true
                                                webViewClient = object : WebViewClient() {
                                                    override fun shouldOverrideUrlLoading(
                                                        view: WebView?,
                                                        request: WebResourceRequest?
                                                    ): Boolean {
                                                        val target = request?.url?.toString().orEmpty()
                                                        return target.startsWith("market://") ||
                                                            target.startsWith("intent://") ||
                                                            target.contains("play.google.com")
                                                    }

                                                    override fun onPageFinished(view: WebView?, url: String?) {
                                                        webPageLoading = false
                                                    }
                                                }
                                                setDownloadListener { dlUrl, _, contentDisposition, mimeType, _ ->
                                                    if (!dlUrl.isNullOrBlank()) {
                                                        onWebViewReceiptDownload(
                                                            dlUrl,
                                                            mimeType.orEmpty(),
                                                            contentDisposition.orEmpty()
                                                        )
                                                    }
                                                }
                                                loadUrl(merchantPortalUrl)
                                            }
                                        } catch (_: Throwable) {
                                            webViewUnavailable = true
                                            webPageLoading = false
                                            android.view.View(ctx)
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(190.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .testTag("direct_portal_webview")
                                )
                            }
                        }
                    }
                }

                // Primary Return to Complete Payment Button (takes customer straight back with receipt attached to submit Order + Receipt together)
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = portalColor, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("direct_portal_bottom_return_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Return to Complete Payment", fontWeight = FontWeight.Black, fontSize = 13.sp)
                }

                OutlinedButton(
                    enabled = !isProcessing && targetLogoSelected,
                    onClick = { onPayNow(simulateCreditAlert, simulateNetworkDelay) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("direct_portal_pay_now_button")
                ) {
                    if (isProcessing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("COMPLETING PAYMENT...", fontWeight = FontWeight.Black)
                    } else {
                        Text(
                            text = "INSTANT PORTAL PAY ${nairaFormat.format(payableAmount)} (AUTO-VERIFY)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp
                        )
                    }
                }
            }
        }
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

