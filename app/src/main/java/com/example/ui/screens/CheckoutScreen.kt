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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.window.Dialog
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.ui.draw.alpha
import com.example.R
import com.example.AppScreen
import com.example.MainViewModel
import com.example.data.model.ArrivalPaymentChannel
import com.example.data.model.CashlessEscrowState
import com.example.data.model.CashlessPaymentMode
import com.example.data.model.CheckoutPaymentGroup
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
import com.example.data.model.PayOnArrivalEligibilityConfig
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
    val deliveryZones by viewModel.deliveryZones.collectAsState()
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
    var selectedPaymentGroup by rememberSaveable { mutableStateOf(CheckoutPaymentGroup.PAY_NOW_ONLINE) }
    var selectedArrivalChannel by rememberSaveable { mutableStateOf(ArrivalPaymentChannel.DOORSTEP_DELIVERY) }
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
            ?: if (checkoutSnapshot.pendingOrderId.isNotBlank() && checkoutSnapshot.isSubmissionFailedOrInterrupted) {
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
    var step1OrderConfirmed by rememberSaveable { mutableStateOf(false) }
    var showRelocationDialog by rememberSaveable { mutableStateOf(false) }
    var skippedStepNotice by rememberSaveable { mutableStateOf<String?>(null) }
    var skippedStepActionTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var focusAddressRequestCount by rememberSaveable { mutableIntStateOf(0) }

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
            step1OrderConfirmed = false
            skippedStepNotice = null
            skippedStepActionTarget = null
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

    var appliedCheckoutBargainDiscount by rememberSaveable { mutableStateOf(0.0) }
    var proposedCheckoutBargainInput by rememberSaveable { mutableStateOf("") }
    var hasAppliedCheckoutBargainOnce by rememberSaveable { mutableStateOf(false) }
    var checkoutBargainOutcomeMessage by rememberSaveable { mutableStateOf("") }
    var checkoutBargainIsKindOffer by rememberSaveable { mutableStateOf(false) }
    var couponCodeInput by rememberSaveable { mutableStateOf("") }
    var appliedCouponCode by rememberSaveable { mutableStateOf("") }
    var couponDiscountAmount by remember { mutableStateOf(0.0) }
    val appliedLoyaltyPoints = 0
    val loyaltyDiscountAmount = 0.0
    val allOrders by viewModel.allOrders.collectAsState()
    val loyaltyOfferConfig by viewModel.adminLoyaltyOfferConfig.collectAsState()
    var claimSpecialLoyaltyOffer by rememberSaveable { mutableStateOf(false) }
    val preSpecialLoyaltySubtotal = (subtotal - couponDiscountAmount).coerceAtLeast(0.0)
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
    val combinedLoyaltyDiscountAmount = specialLoyaltyDiscountAmount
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
    val isResumingSubmittedOrder = remember(cartItems, activePendingOrder, checkoutSnapshot.isSubmissionFailedOrInterrupted) {
        cartItems.isEmpty() &&
            checkoutSnapshot.isSubmissionFailedOrInterrupted &&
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

    LaunchedEffect(checkoutSnapshot.pendingOrderId, checkoutSnapshot.isSubmissionFailedOrInterrupted) {
        if (checkoutSnapshot.pendingOrderId.isNotBlank() &&
            checkoutSnapshot.isSubmissionFailedOrInterrupted &&
            cartItems.isEmpty() &&
            currentStep != CheckoutStep.PAYMENT_CONFIRMED_STATUS
        ) {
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
                            CheckoutStep.SELECT_DELIVERY_CONDITION -> "Checkout • Delivery"
                            CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL -> "Checkout • Review & Pay"
                            CheckoutStep.PAYMENT_CONFIRMED_STATUS -> "Order & Payment Status"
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
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                val canJumpToReview = isResumingSubmittedOrder || (step1OrderConfirmed && deliveryAmountsRevealed)
                val canJumpToStatus = (placedOrderId != null && !checkoutSnapshot.isSubmissionFailedOrInterrupted) ||
                    (activePendingOrder?.isCreditAlertConfirmed == true)
                CheckoutProgressStepperBar(
                    currentStep = currentStep,
                    canJumpToReview = canJumpToReview,
                    canJumpToStatus = canJumpToStatus,
                    onSelectStep = { target ->
                        when (target) {
                            CheckoutStep.SELECT_DELIVERY_CONDITION -> {
                                skippedStepNotice = null
                                skippedStepActionTarget = null
                                currentStepName = target.name
                            }
                            CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL -> {
                                if (!isResumingSubmittedOrder && cartItems.isEmpty()) {
                                    val msg = "Skipped Step: Add at least one item to your cart before proceeding to Review & Pay."
                                    skippedStepNotice = msg
                                    skippedStepActionTarget = "STEP1"
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                } else if (!isResumingSubmittedOrder && !step1OrderConfirmed) {
                                    val msg = "Skipped Step: Execute Step 1 ('Confirm Order') and then tap 'Proceed with Delivery' before opening Review & Pay."
                                    skippedStepNotice = msg
                                    skippedStepActionTarget = "CONFIRM_ORDER"
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                } else if (!isResumingSubmittedOrder && !deliveryAmountsRevealed) {
                                    val msg = "Skipped Step: Tap 'Proceed with Delivery' below 'Confirm Order' before opening Review & Pay."
                                    skippedStepNotice = msg
                                    skippedStepActionTarget = "PROCEED_DELIVERY"
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                } else {
                                    skippedStepNotice = null
                                    skippedStepActionTarget = null
                                    currentStepName = target.name
                                }
                            }
                            CheckoutStep.PAYMENT_CONFIRMED_STATUS -> {
                                if (canJumpToStatus) {
                                    skippedStepNotice = null
                                    skippedStepActionTarget = null
                                    currentStepName = target.name
                                } else if (!isResumingSubmittedOrder && (!step1OrderConfirmed || !deliveryAmountsRevealed)) {
                                    val msg = "Skipped Step: Complete Step 1 ('Confirm Order' & 'Proceed with Delivery') and submit your order/payment in Step 2 before viewing Order & Payment Status."
                                    skippedStepNotice = msg
                                    skippedStepActionTarget = "STEP1"
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                } else {
                                    val msg = "Skipped Step: Complete your Delivery Details and submit Order / Payment in Step 2 before viewing Order & Payment Status."
                                    skippedStepNotice = msg
                                    skippedStepActionTarget = "SUBMIT_ORDER"
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    }
                )

                skippedStepNotice?.takeIf { it.isNotBlank() }?.let { noticeMsg ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFDC2626).copy(alpha = 0.10f)),
                        border = BorderStroke(1.5.dp, Color(0xFFDC2626).copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("checkout_skipped_step_callout")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = "Skipped Step Required",
                                    tint = Color(0xFFDC2626),
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "SKIPPED STEP REQUIRED",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFF991B1B)
                                    )
                                    Text(
                                        text = noticeMsg,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF7F1D1D),
                                        modifier = Modifier.testTag("checkout_skipped_step_message")
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (skippedStepActionTarget == "STEP1" && currentStep != CheckoutStep.SELECT_DELIVERY_CONDITION) {
                                    OutlinedButton(
                                        onClick = {
                                            currentStepName = CheckoutStep.SELECT_DELIVERY_CONDITION.name
                                            skippedStepActionTarget = "CONFIRM_ORDER"
                                        },
                                        border = BorderStroke(1.dp, Color(0xFFDC2626)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF991B1B)),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("checkout_return_to_step1_button")
                                    ) {
                                        Text("Return to Step 1", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                TextButton(
                                    onClick = {
                                        skippedStepNotice = null
                                        skippedStepActionTarget = null
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("checkout_dismiss_skipped_step_button")
                                ) {
                                    Text("Dismiss", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF991B1B))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                when (currentStep) {
                    CheckoutStep.SELECT_DELIVERY_CONDITION -> {
                        SelectDeliveryConditionStep(
                            deliveryOptions = deliveryOptions,
                            selectedOption = selectedDeliveryOption,
                            onSelectOption = {
                                if (selectedDeliveryOption?.id != it.id && step1OrderConfirmed) {
                                    step1OrderConfirmed = false
                                    deliveryAmountsRevealed = false
                                }
                                selectedDeliveryOption = it
                                viewModel.selectDeliveryCondition(it.id)
                            },
                            deliveryZones = deliveryZones,
                            selectedZone = selectedDeliveryZone,
                            onSelectZone = { newZone ->
                                if (selectedDeliveryZone.id != newZone.id && step1OrderConfirmed) {
                                    step1OrderConfirmed = false
                                    deliveryAmountsRevealed = false
                                }
                                viewModel.selectDeliveryZone(newZone)
                                val newZoneLabel = listOf(newZone.zoneName, newZone.statesSummary)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                                val doorstepOk = newZone.isPayOnArrivalCovered && viewModel.isDoorstepDeliveryEligibleForZone(newZoneLabel)
                                if (!doorstepOk && selectedDeliveryOption != null &&
                                    !PayOnArrivalEligibilityConfig.isDeliveryOptionAllowedForZone(selectedDeliveryOption!!.id, false)
                                ) {
                                    val fallback = deliveryOptions.firstOrNull {
                                        it.id in PayOnArrivalEligibilityConfig.NON_POA_ELIGIBLE_DELIVERY_OPTION_IDS
                                    }
                                    if (fallback != null) {
                                        selectedDeliveryOption = fallback
                                        viewModel.selectDeliveryCondition(fallback.id)
                                        Toast.makeText(
                                            context,
                                            "Doorstep Delivery is unavailable for ${newZone.zoneName}. Switched to ${fallback.title}.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            },
                            savedAddresses = savedAddresses,
                            onQuickPickAddress = { addr ->
                                hasManuallyEditedDelivery = true
                                fullName = addr.recipientName
                                phone = addr.phoneNumber
                                address = addr.streetAddress
                                val pickedZone = DeliveryZoneHelper.findByName(addr.stateZone, deliveryZones)
                                viewModel.selectDeliveryZone(pickedZone)
                                val pickedZoneLabel = listOf(pickedZone.zoneName, pickedZone.statesSummary)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                                    .ifBlank { addr.stateZone }
                                val doorstepOk = pickedZone.isPayOnArrivalCovered && viewModel.isDoorstepDeliveryEligibleForZone(pickedZoneLabel)
                                if (!doorstepOk && selectedDeliveryOption != null &&
                                    !PayOnArrivalEligibilityConfig.isDeliveryOptionAllowedForZone(selectedDeliveryOption!!.id, false)
                                ) {
                                    deliveryOptions.firstOrNull {
                                        it.id in PayOnArrivalEligibilityConfig.NON_POA_ELIGIBLE_DELIVERY_OPTION_IDS
                                    }?.let { fallback ->
                                        selectedDeliveryOption = fallback
                                        viewModel.selectDeliveryCondition(fallback.id)
                                    }
                                }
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
                            isOrderConfirmed = step1OrderConfirmed,
                            onConfirmOrder = {
                                if (cartItems.isEmpty() && !isResumingSubmittedOrder) {
                                    val msg = "Skipped Step: Add at least one item to your cart before confirming your order."
                                    skippedStepNotice = msg
                                    skippedStepActionTarget = "STEP1"
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    return@SelectDeliveryConditionStep
                                }
                                val chosenOpt = selectedDeliveryOption
                                if (chosenOpt == null) {
                                    val msg = "Skipped Step: Select a Delivery Speed & Service Condition before confirming your order."
                                    skippedStepNotice = msg
                                    skippedStepActionTarget = "CONFIRM_ORDER"
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    return@SelectDeliveryConditionStep
                                }
                                val step1ZoneLabel = listOf(selectedDeliveryZone.zoneName, selectedDeliveryZone.statesSummary)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                                    .ifBlank { address }
                                val doorstepOk = selectedDeliveryZone.isPayOnArrivalCovered &&
                                    viewModel.isDoorstepDeliveryEligibleForZone(step1ZoneLabel)
                                if (!PayOnArrivalEligibilityConfig.isDeliveryOptionAllowedForZone(chosenOpt.id, doorstepOk)) {
                                    val msg = "Skipped Step: Select an eligible Delivery Speed & Service Condition for ${selectedDeliveryZone.zoneName} before confirming your order."
                                    skippedStepNotice = msg
                                    skippedStepActionTarget = "CONFIRM_ORDER"
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    return@SelectDeliveryConditionStep
                                }
                                if (selectedDeliveryZone.id == "zone_pickup" && selectedPickupStation.id.isBlank()) {
                                    val msg = "Skipped Step: Select a Pickup Station hub before confirming your order."
                                    skippedStepNotice = msg
                                    skippedStepActionTarget = "CONFIRM_ORDER"
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    return@SelectDeliveryConditionStep
                                }
                                viewModel.persistDeliveryInfoLocally(
                                    fullName = fullName,
                                    phoneNumber = phone,
                                    deliveryAddress = address,
                                    senderName = senderName
                                )
                                step1OrderConfirmed = true
                                skippedStepNotice = null
                                skippedStepActionTarget = null
                                Toast.makeText(context, "Order & delivery conditions confirmed. Tap Proceed below.", Toast.LENGTH_SHORT).show()
                            },
                            onContinue = {
                                if (!step1OrderConfirmed) {
                                    val msg = "Order Step Skipped: Tap 'Confirm Order' above first to confirm your order & delivery conditions before proceeding to Review & Pay."
                                    skippedStepNotice = msg
                                    skippedStepActionTarget = "CONFIRM_ORDER"
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    return@SelectDeliveryConditionStep
                                }
                                skippedStepNotice = null
                                skippedStepActionTarget = null
                                deliveryAmountsRevealed = true
                                currentStepName = CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL.name
                            },
                            subtotal = subtotal,
                            totalItemsCount = cartItems.sumOf { it.quantity },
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
                            onSelectPickupStation = {
                                if (selectedPickupStation.id != it.id && step1OrderConfirmed) {
                                    step1OrderConfirmed = false
                                    deliveryAmountsRevealed = false
                                }
                                viewModel.selectPickupStation(it)
                            },
                            onOpenChangeLocation = { showRelocationDialog = true },
                            deliveryAmountsRevealed = deliveryAmountsRevealed,
                            poaEligible = run {
                                val step1ZoneLabel = listOf(selectedDeliveryZone.zoneName, selectedDeliveryZone.statesSummary)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                                    .ifBlank { address }
                                viewModel.checkPayOnArrivalEligibility(total, step1ZoneLabel).first
                            },
                            poaEligibilityMsg = run {
                                val step1ZoneLabel = listOf(selectedDeliveryZone.zoneName, selectedDeliveryZone.statesSummary)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                                    .ifBlank { address }
                                viewModel.checkPayOnArrivalEligibility(total, step1ZoneLabel).second
                            },
                            isDoorstepDeliveryEligible = run {
                                val step1ZoneLabel = listOf(selectedDeliveryZone.zoneName, selectedDeliveryZone.statesSummary)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                                    .ifBlank { address }
                                selectedDeliveryZone.isPayOnArrivalCovered && viewModel.isDoorstepDeliveryEligibleForZone(step1ZoneLabel)
                            }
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
                            selectedPaymentGroup = selectedPaymentGroup,
                            onSelectPaymentGroup = { group ->
                                selectedPaymentGroup = group
                                when (group) {
                                    CheckoutPaymentGroup.PAY_NOW_ONLINE -> {
                                        if (!selectedCashlessMode.isAllowedForGroup(CheckoutPaymentGroup.PAY_NOW_ONLINE)) {
                                            selectedCashlessMode = CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT
                                        }
                                    }
                                    CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL -> {
                                        useWalletBalance = false
                                        selectedArrivalChannel = if (
                                            selectedDeliveryOption?.id == "cond_pickup" ||
                                            selectedDeliveryZone.id == "zone_pickup"
                                        ) {
                                            ArrivalPaymentChannel.PICKUP_STATION
                                        } else {
                                            ArrivalPaymentChannel.DOORSTEP_DELIVERY
                                        }
                                        if (!selectedCashlessMode.isAllowedForGroup(CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL)) {
                                            selectedCashlessMode = CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT
                                        }
                                    }
                                }
                            },
                            selectedArrivalChannel = selectedArrivalChannel,
                            onSelectArrivalChannel = { selectedArrivalChannel = it },
                            selectedCashlessMode = selectedCashlessMode,
                            onSelectCashlessMode = { mode ->
                                if (mode.isAllowedForGroup(selectedPaymentGroup)) {
                                    selectedCashlessMode = mode
                                } else {
                                    Toast.makeText(
                                        context,
                                        "${mode.title} is restricted while ${selectedPaymentGroup.title} is selected.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            selectedPaymentMethod = selectedPaymentMethod,
                            onSelectPaymentMethod = { method ->
                                val mapped = when (method) {
                                    PaymentMethod.WALLET -> CashlessPaymentMode.WALLET
                                    PaymentMethod.SAVED_CARD -> CashlessPaymentMode.SAVED_CARD
                                    PaymentMethod.CASH_ON_DELIVERY -> CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT
                                    else -> CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT
                                }
                                if (mapped.isAllowedForGroup(selectedPaymentGroup)) {
                                    selectedCashlessMode = mapped
                                } else {
                                    Toast.makeText(
                                        context,
                                        "${mapped.title} is restricted while ${selectedPaymentGroup.title} is selected.",
                                        Toast.LENGTH_SHORT
                                    ).show()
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

                                if (!step1OrderConfirmed && !isResumingSubmittedOrder) {
                                    val msg = "Order Step Skipped: Complete Step 1 ('Confirm Order' & 'Proceed with Delivery') before submitting your order or payment."
                                    skippedStepNotice = msg
                                    skippedStepActionTarget = "STEP1"
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    return@UploadPaymentReceiptOrderConfirmationAndTotalStep
                                }

                                if (fullName.isBlank() || phone.isBlank() || address.isBlank()) {
                                    val msg = "Delivery Step Skipped: Enter your Full Name, Phone Number, and Delivery Address before paying or submitting your order."
                                    skippedStepNotice = msg
                                    skippedStepActionTarget = "ADDRESS"
                                    focusAddressRequestCount += 1
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    return@UploadPaymentReceiptOrderConfirmationAndTotalStep
                                }

                                if (!selectedCashlessMode.isAllowedForGroup(selectedPaymentGroup)) {
                                    val msg = "Payment Step Skipped: ${selectedCashlessMode.title} is restricted for ${selectedPaymentGroup.title}. Please select an eligible option."
                                    skippedStepNotice = msg
                                    skippedStepActionTarget = "PAYMENT"
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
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
                                skippedStepNotice = null
                                skippedStepActionTarget = null

                                val isArrivalGroup = selectedPaymentGroup == CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL
                                val effectiveUseWallet = !isArrivalGroup && (useWalletBalance || selectedCashlessMode == CashlessPaymentMode.WALLET)

                                isPlacingOrder = true
                                if (restoredItems.isEmpty() && pendingForResume != null) {
                                    val pendingIsPoA = pendingForResume.paymentMethod == PaymentMethod.CASH_ON_DELIVERY ||
                                        pendingForResume.cashlessPaymentMode.isDoorstep ||
                                        pendingForResume.chosenPaymentGroup.equals(CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL.name, ignoreCase = true)
                                    if (pendingIsPoA && !pendingForResume.arrivalPaymentActivated) {
                                        isPlacingOrder = false
                                        val msg = "All payment methods are locked for Order ${pendingForResume.orderId}. Present your Order ID at ${selectedArrivalChannel.label} so Pickup Station Staff or Doorstep Rider can activate payment."
                                        skippedStepNotice = msg
                                        skippedStepActionTarget = "PAYMENT"
                                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                        return@UploadPaymentReceiptOrderConfirmationAndTotalStep
                                    }
                                    viewModel.resumePaymentForSubmittedOrder(
                                        orderId = pendingForResume.orderId,
                                        cashlessMode = selectedCashlessMode,
                                        customerName = fullName,
                                        customerPhone = phone,
                                        deliveryAddress = address,
                                        deliveryZoneLabel = selectedDeliveryZone.zoneName,
                                        useWalletBalance = effectiveUseWallet,
                                        expectedPaymentGroup = selectedPaymentGroup
                                    ) { ok, mergedOrder, psResult, statusMsg ->
                                        isPlacingOrder = false
                                        if (mergedOrder != null) {
                                            placedOrderSnapshot = mergedOrder
                                            placedOrderId = mergedOrder.orderId
                                            if (psResult != null && psResult.reference.isNotBlank()) {
                                                paymentReference = psResult.reference
                                            }
                                            val paymentFailed = viewModel.checkoutSnapshot.value.isSubmissionFailedOrInterrupted
                                            if (paymentFailed) {
                                                currentStepName = CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL.name
                                            } else if (selectedCashlessMode == CashlessPaymentMode.ONLINE_CARD_USSD &&
                                                psResult?.authorizationUrl?.isNotBlank() == true
                                            ) {
                                                activePaystackPortalSession = psResult.authorizationUrl to psResult.reference
                                            } else {
                                                viewModel.updateCheckoutSnapshot { snap ->
                                                    snap.copy(isSubmissionFailedOrInterrupted = false)
                                                }
                                                currentStepName = CheckoutStep.PAYMENT_CONFIRMED_STATUS.name
                                            }
                                        }
                                        Toast.makeText(context, statusMsg, Toast.LENGTH_LONG).show()
                                    }
                                } else {
                                    val payableBeforeWallet = finalPayableTotal
                                    val walletAppliedAmt = if (effectiveUseWallet) {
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
                                        deliveryConditionTitle = if (isArrivalGroup) {
                                            "${selectedArrivalChannel.label} — ${selectedDeliveryOption?.title ?: "Standard Delivery"} (${selectedDeliveryZone.zoneName} • ${selectedDeliveryZone.etaLabel})"
                                        } else {
                                            "${selectedDeliveryOption?.title ?: "Standard Delivery"} (${selectedDeliveryZone.zoneName} • ${selectedDeliveryZone.etaLabel})"
                                        },
                                        deliveryFeeAmount = deliveryFee,
                                        vatAmount = vatAmount,
                                        customBargainTotal = customBargainTotalForSubmission,
                                        appliedCouponCode = appliedCouponCode,
                                        couponDiscountAmount = couponDiscountAmount,
                                        loyaltyPointsRedeemed = appliedLoyaltyPoints,
                                        loyaltyDiscountAmount = combinedLoyaltyDiscountAmount,
                                        specialLoyaltyOfferClaimed = effectiveSpecialLoyaltyClaimed,
                                        specialLoyaltyPriorOrderIds = specialLoyaltyPriorOrderIds,
                                        useWalletBalance = effectiveUseWallet,
                                        walletAppliedNaira = walletAppliedAmt,
                                        expectedPaymentGroup = selectedPaymentGroup,
                                        arrivalChannel = if (isArrivalGroup) selectedArrivalChannel else null
                                    ) { ok, createdOrder, psResult, statusMsg ->
                                        isPlacingOrder = false
                                        if (createdOrder != null) {
                                            placedOrderSnapshot = createdOrder
                                            placedOrderId = createdOrder.orderId
                                            if (psResult != null && psResult.reference.isNotBlank()) {
                                                paymentReference = psResult.reference
                                            }
                                            val paymentFailed = viewModel.checkoutSnapshot.value.isSubmissionFailedOrInterrupted
                                            if (paymentFailed) {
                                                currentStepName = CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL.name
                                            } else if (selectedCashlessMode == CashlessPaymentMode.ONLINE_CARD_USSD &&
                                                psResult?.authorizationUrl?.isNotBlank() == true
                                            ) {
                                                activePaystackPortalSession = psResult.authorizationUrl to psResult.reference
                                            } else {
                                                viewModel.updateCheckoutSnapshot { snap ->
                                                    snap.copy(isSubmissionFailedOrInterrupted = false)
                                                }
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
                            onBargainPriceApplied = { discountAmt, msg, isKind ->
                                if (!hasAppliedCheckoutBargainOnce) {
                                    hasAppliedCheckoutBargainOnce = true
                                    appliedCheckoutBargainDiscount = discountAmt.coerceAtLeast(0.0)
                                    checkoutBargainOutcomeMessage = msg
                                    checkoutBargainIsKindOffer = isKind
                                }
                            },
                            proposedBargainInput = proposedCheckoutBargainInput,
                            onProposedBargainInputChange = {
                                if (!hasAppliedCheckoutBargainOnce) {
                                    proposedCheckoutBargainInput = it
                                }
                            },
                            isBargainLocked = hasAppliedCheckoutBargainOnce || appliedCheckoutBargainDiscount > 0.0,
                            appliedBargainMessage = checkoutBargainOutcomeMessage,
                            appliedBargainIsKindOffer = checkoutBargainIsKindOffer,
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
                            loyaltyPointsBalance = 0,
                            redeemLoyaltyPoints = false,
                            onToggleRedeemLoyalty = {},
                            loyaltyPointsRedeemed = 0,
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
                                val pickedZone = DeliveryZoneHelper.findByName(addr.stateZone, deliveryZones)
                                viewModel.selectDeliveryZone(pickedZone)
                                val pickedZoneLabel = listOf(pickedZone.zoneName, pickedZone.statesSummary)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                                    .ifBlank { addr.stateZone }
                                val doorstepOk = pickedZone.isPayOnArrivalCovered && viewModel.isDoorstepDeliveryEligibleForZone(pickedZoneLabel)
                                if (!doorstepOk && selectedDeliveryOption != null &&
                                    !PayOnArrivalEligibilityConfig.isDeliveryOptionAllowedForZone(selectedDeliveryOption!!.id, false)
                                ) {
                                    deliveryOptions.firstOrNull {
                                        it.id in PayOnArrivalEligibilityConfig.NON_POA_ELIGIBLE_DELIVERY_OPTION_IDS
                                    }?.let { fallback ->
                                        selectedDeliveryOption = fallback
                                        viewModel.selectDeliveryCondition(fallback.id)
                                    }
                                }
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
                            isResumingFailedOrder = isResumingSubmittedOrder,
                            focusAddressRequestCount = focusAddressRequestCount,
                            onPayWithSavedCard = { card ->
                                if (isPlacingOrder) return@UploadPaymentReceiptOrderConfirmationAndTotalStep
                                if (!step1OrderConfirmed && !isResumingSubmittedOrder) {
                                    val msg = "Order Step Skipped: Complete Step 1 ('Confirm Order' & 'Proceed with Delivery') before paying with Saved Card."
                                    skippedStepNotice = msg
                                    skippedStepActionTarget = "STEP1"
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    return@UploadPaymentReceiptOrderConfirmationAndTotalStep
                                }
                                if (fullName.isBlank() || phone.isBlank() || address.isBlank()) {
                                    val msg = "Delivery Step Skipped: Enter your Full Name, Phone Number, and Delivery Address before paying with Saved Card."
                                    skippedStepNotice = msg
                                    skippedStepActionTarget = "ADDRESS"
                                    focusAddressRequestCount += 1
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    return@UploadPaymentReceiptOrderConfirmationAndTotalStep
                                }
                                val isArrivalGroupSelected = selectedPaymentGroup == CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL
                                val restoredItems = viewModel.reloadPersistedCartIfEmpty()
                                val pendingForResume = activePendingOrder?.takeIf {
                                    !it.isCreditAlertConfirmed &&
                                        it.creditVerificationStatus != CreditVerificationStatus.CONFIRMED_CREDITED &&
                                        it.status != OrderStatus.CANCELLED
                                }
                                if (isArrivalGroupSelected && !(pendingForResume != null && pendingForResume.arrivalPaymentActivated && pendingForResume.arrivalSavedCardUnlocked)) {
                                    val msg = "Arrival Activation Step Skipped: Submit your order first — staff at Pickup Station, rider at Doorstep, or Admin must enter your Order ID to unlock Saved Card."
                                    skippedStepNotice = msg
                                    skippedStepActionTarget = "PAYMENT"
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    return@UploadPaymentReceiptOrderConfirmationAndTotalStep
                                }
                                skippedStepNotice = null
                                skippedStepActionTarget = null
                                isPlacingOrder = true
                                if (restoredItems.isEmpty() && pendingForResume != null) {
                                    viewModel.resumeSavedCardPaymentForSubmittedOrder(
                                        orderId = pendingForResume.orderId,
                                        savedCard = card,
                                        useWalletBalance = !isArrivalGroupSelected && useWalletBalance
                                    ) { ok, cardOrder, cardMsg ->
                                        isPlacingOrder = false
                                        if (cardOrder != null) {
                                            placedOrderSnapshot = cardOrder
                                            placedOrderId = cardOrder.orderId
                                            if (ok) {
                                                currentStepName = CheckoutStep.PAYMENT_CONFIRMED_STATUS.name
                                            } else {
                                                currentStepName = CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL.name
                                            }
                                        }
                                        Toast.makeText(context, cardMsg, Toast.LENGTH_LONG).show()
                                    }
                                } else {
                                    val pTotal = finalPayableTotal
                                    val wAmt = if (!isArrivalGroupSelected && useWalletBalance) minOf(userWallet.balanceNaira, pTotal).coerceAtLeast(0.0) else 0.0
                                    val condTitle = "${selectedDeliveryOption?.title ?: "Standard Delivery"} (${selectedDeliveryZone.zoneName} • ${selectedDeliveryZone.etaLabel})"
                                    viewModel.payWithSavedCardOneClick(
                                        savedCard = card,
                                        customerName = fullName,
                                        customerPhone = phone,
                                        deliveryAddress = address,
                                        deliveryConditionTitle = condTitle,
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
                                        walletAppliedNaira = wAmt,
                                        expectedPaymentGroup = selectedPaymentGroup
                                    ) { ok, cardOrder, cardMsg ->
                                        isPlacingOrder = false
                                        if (cardOrder != null) {
                                            placedOrderSnapshot = cardOrder
                                            placedOrderId = cardOrder.orderId
                                            if (ok) {
                                                currentStepName = CheckoutStep.PAYMENT_CONFIRMED_STATUS.name
                                            } else {
                                                currentStepName = CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL.name
                                            }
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
                                            isSubmissionFailedOrInterrupted = true,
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
                            isSubmissionFailedOrInterrupted = true,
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
                ) { ok, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    if (!targetOrdId.isNullOrBlank()) {
                        placedOrderId = targetOrdId
                        if (ok) {
                            viewModel.updateCheckoutSnapshot { snap ->
                                snap.copy(isSubmissionFailedOrInterrupted = false)
                            }
                            currentStepName = CheckoutStep.PAYMENT_CONFIRMED_STATUS.name
                        } else {
                            viewModel.updateCheckoutSnapshot { snap ->
                                snap.copy(
                                    pendingOrderId = targetOrdId,
                                    isSubmissionFailedOrInterrupted = true,
                                    stepName = CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL.name
                                )
                            }
                            currentStepName = CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL.name
                        }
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
// CHECKOUT TOP PROGRESS STEPPER (SIMPLE 3-STEP NAVIGATION)
// ==============================================================
@Composable
private fun CheckoutProgressStepperBar(
    currentStep: CheckoutStep,
    canJumpToReview: Boolean,
    canJumpToStatus: Boolean,
    onSelectStep: (CheckoutStep) -> Unit
) {
    val steps = listOf(
        Triple(CheckoutStep.SELECT_DELIVERY_CONDITION, "1. Delivery", true),
        Triple(CheckoutStep.UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL, "2. Review & Pay", canJumpToReview),
        Triple(CheckoutStep.PAYMENT_CONFIRMED_STATUS, "3. Status", canJumpToStatus)
    )
    val currentIndex = steps.indexOfFirst { it.first == currentStep }.coerceAtLeast(0)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("checkout_step_navigation_bar"),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        steps.forEachIndexed { idx, (step, label, isUnlocked) ->
            val isActive = step == currentStep
            val isCompleted = idx < currentIndex
            val bgColor = when {
                isActive -> MaterialTheme.colorScheme.primary
                isCompleted -> SuccessGreen.copy(alpha = 0.14f)
                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            }
            val textColor = when {
                isActive -> Color.White
                isCompleted -> SuccessGreen
                isUnlocked -> MaterialTheme.colorScheme.onSurface
                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            }
            Surface(
                onClick = { onSelectStep(step) },
                enabled = true,
                shape = RoundedCornerShape(10.dp),
                color = bgColor,
                border = if (isCompleted && !isActive) BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.5f)) else null,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("checkout_stepper_${step.name}")
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                    Text(
                        text = if (isCompleted) "✓ $label" else label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

// ==============================================================
// STEP 1: SELECT DELIVERY CONDITION (CONCISE + DROPDOWN + CONFIRM)
// ==============================================================
@OptIn(ExperimentalMaterial3Api::class)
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
    isOrderConfirmed: Boolean = false,
    onConfirmOrder: () -> Unit = {},
    onContinue: () -> Unit,
    subtotal: Double,
    totalItemsCount: Int = 0,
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
    deliveryAmountsRevealed: Boolean = false,
    poaEligible: Boolean = true,
    poaEligibilityMsg: String = "",
    isDoorstepDeliveryEligible: Boolean = true
) {
    var zoneDropdownExpanded by remember { mutableStateOf(false) }
    val combinedDeliveryFee = if (flatShippingConfig.isActive) {
        flatShippingConfig.amount
    } else {
        (selectedOption?.price ?: 0.0) + selectedZone.fee
    }
    val estimatedTotal = subtotal + combinedDeliveryFee

    LaunchedEffect(isDoorstepDeliveryEligible, selectedOption?.id, deliveryOptions) {
        if (!isDoorstepDeliveryEligible && selectedOption != null &&
            !PayOnArrivalEligibilityConfig.isDeliveryOptionAllowedForZone(selectedOption.id, false)
        ) {
            deliveryOptions.firstOrNull {
                it.id in PayOnArrivalEligibilityConfig.NON_POA_ELIGIBLE_DELIVERY_OPTION_IDS
            }?.let { onSelectOption(it) }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. COMPACT RECIPIENT & PICKUP HUB SUMMARY CARD
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (autoFullName.isNotBlank() || autoAddress.isNotBlank()) {
                    SuccessGreen.copy(alpha = 0.08f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                }
            ),
            border = BorderStroke(
                1.dp,
                if (autoFullName.isNotBlank() || autoAddress.isNotBlank()) {
                    SuccessGreen.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("auto_customer_delivery_info_card")
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = SuccessGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (autoFullName.isNotBlank()) "$autoFullName • $autoPhone" else "Delivery Recipient & Hub",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenChangeLocation,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CyberCyan),
                        border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.65f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("checkout_step1_change_delivery_pickup_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.EditLocationAlt,
                            contentDescription = "Change Delivery or Pickup Station",
                            tint = CyberCyan,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Change", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (autoAddress.isNotBlank()) {
                    Text(
                        text = autoAddress,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "Pickup Hub: ${selectedPickupStation.stationName} (${selectedPickupStation.state})",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = CyberCyan
                )
                if (savedAddresses.isNotEmpty()) {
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
                                leadingIcon = { Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                label = { Text("${addr.label} • ${addr.stateZone}", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. DELIVERY ZONE & ETA CALCULATOR DROPDOWN
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CyberCyan.copy(alpha = 0.08f),
            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = SuccessGreen.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = selectedZone.etaLabel,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = SuccessGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = zoneDropdownExpanded,
                    onExpandedChange = { zoneDropdownExpanded = !zoneDropdownExpanded },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("delivery_zone_dropdown")
                ) {
                    val zoneFeeText = if (selectedZone.fee == 0.0) "FREE" else nairaFormat.format(selectedZone.fee)
                    OutlinedTextField(
                        value = "${selectedZone.zoneName} ($zoneFeeText) • ${selectedZone.etaLabel}",
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text("Select Delivery Zone & ETA") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = zoneDropdownExpanded) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = zoneDropdownExpanded,
                        onDismissRequest = { zoneDropdownExpanded = false }
                    ) {
                        deliveryZones.forEach { zone ->
                            val itemFeeText = if (zone.fee == 0.0) "FREE" else nairaFormat.format(zone.fee)
                            DropdownMenuItem(
                                text = {
                                    Column(modifier = Modifier.padding(vertical = 2.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = zone.zoneName,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = itemFeeText,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 12.sp,
                                                color = if (zone.fee == 0.0) SuccessGreen else CyberCyan
                                            )
                                        }
                                        Text(
                                            text = "${zone.statesSummary} • ETA: ${zone.etaLabel}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = if (zone.isPayOnArrivalCovered) "Pay on Arrival: Covered ✓" else "Pay on Arrival: Pay Now Only",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (zone.isPayOnArrivalCovered) SuccessGreen else AccentGold
                                        )
                                    }
                                },
                                onClick = {
                                    onSelectZone(zone)
                                    zoneDropdownExpanded = false
                                },
                                modifier = Modifier.testTag("delivery_zone_${zone.id}")
                            )
                        }
                    }
                }

                Text(
                    text = "Coverage: ${selectedZone.statesSummary} • Arrival: ${selectedZone.etaLabel}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (poaEligibilityMsg.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (poaEligible) SuccessGreen.copy(alpha = 0.11f) else Color(0xFFDC2626).copy(alpha = 0.09f),
                        border = BorderStroke(
                            1.dp,
                            if (poaEligible) SuccessGreen.copy(alpha = 0.45f) else Color(0xFFDC2626).copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("step1_poa_eligibility_status")
                    ) {
                        Text(
                            text = if (poaEligible) "✓ $poaEligibilityMsg" else poaEligibilityMsg,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (poaEligible) SuccessGreen else Color(0xFFDC2626),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        if (selectedZone.id == "zone_pickup") {
            PickupStationSelectorSection(
                stations = pickupStations,
                selectedState = selectedPickupState,
                selectedStation = selectedPickupStation,
                onSelectState = onSelectPickupState,
                onSelectStation = onSelectPickupStation
            )
        }

        // 3. DELIVERY SPEED / CONDITION CARDS (CONCISE)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Delivery Speed & Service Condition",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            if (!isDoorstepDeliveryEligible) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFDC2626).copy(alpha = 0.09f),
                    border = BorderStroke(1.dp, Color(0xFFDC2626).copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("step1_doorstep_ineligible_notice")
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Doorstep delivery unavailable",
                            tint = Color(0xFFDC2626),
                            modifier = Modifier.size(16.dp).padding(top = 1.dp)
                        )
                        Text(
                            text = "Doorstep Delivery is unavailable for '${selectedZone.zoneName}' (not covered for Pay on Arrival). Eligible options: Pickup Station Delivery, Express Same-Day Delivery & VIP Special Package (Gifts & Souvenirs).",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF991B1B)
                        )
                    }
                }
            }
            deliveryOptions.forEach { option ->
                val isOptionAllowed = PayOnArrivalEligibilityConfig.isDeliveryOptionAllowedForZone(
                    optionId = option.id,
                    isZonePayOnArrivalCovered = isDoorstepDeliveryEligible
                )
                val isSelected = selectedOption?.id == option.id && isOptionAllowed
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = when {
                            !isOptionAllowed -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                            else -> MaterialTheme.colorScheme.surface
                        }
                    ),
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = when {
                            !isOptionAllowed -> Color(0xFFDC2626).copy(alpha = 0.35f)
                            isSelected -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (isOptionAllowed) 1f else 0.62f)
                        .clickable(enabled = isOptionAllowed) { onSelectOption(option) }
                        .testTag("delivery_option_${option.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = if (isOptionAllowed) ({ onSelectOption(option) }) else null,
                            enabled = isOptionAllowed
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (!isOptionAllowed) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = "Unavailable delivery option",
                                        tint = Color(0xFFDC2626),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text(
                                    text = option.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isOptionAllowed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!isOptionAllowed) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFFDC2626).copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, Color(0xFFDC2626).copy(alpha = 0.4f))
                                ) {
                                    Text(
                                        text = "UNAVAILABLE • Not covered for Pay on Arrival",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFFDC2626),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            val subSummary = listOf(option.description, option.rules.takeIf { it.isNotBlank() }?.let { "Rule: $it" })
                                .filterNotNull()
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")
                            if (subSummary.isNotBlank()) {
                                Text(
                                    text = subSummary,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (!isOptionAllowed) "LOCKED" else if (option.price == 0.0) "FREE" else nairaFormat.format(option.price),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Black,
                            color = when {
                                !isOptionAllowed -> Color(0xFFDC2626)
                                option.price == 0.0 -> SuccessGreen
                                else -> MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                }
            }
        }

        if (flatShippingConfig.isActive && flatShippingConfig.amount > 0.0) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SuccessGreen.copy(alpha = 0.12f),
                border = BorderStroke(1.2.dp, SuccessGreen),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_flat_shipping_active_banner")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Flat Shipping Active (Admin rate)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = SuccessGreen
                    )
                    Text(
                        text = nairaFormat.format(flatShippingConfig.amount),
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        color = SuccessGreen
                    )
                }
            }
        }

        PickupStationConditionsAndReturnPolicyCard(
            lateFeeNaira = pickupLateFeeNaira,
            initiallyExpanded = false
        )

        // 4. ORDER RECAP + CONFIRM ORDER BUTTON BEFORE PROCEED WITH DELIVERY AMOUNT
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isOrderConfirmed) SuccessGreen.copy(alpha = 0.09f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            ),
            border = BorderStroke(
                1.2.dp,
                if (isOrderConfirmed) SuccessGreen else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("step1_order_confirm_card")
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Order Summary (${if (totalItemsCount > 0) "$totalItemsCount item(s)" else "Active Cart"})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isOrderConfirmed) SuccessGreen.copy(alpha = 0.16f) else CyberCyan.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = if (isOrderConfirmed) "Confirmed ✓" else "Ready",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isOrderConfirmed) SuccessGreen else CyberCyan,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("step1_order_summary_horizontal_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Subtotal",
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = nairaFormat.format(subtotal),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (combinedDeliveryFee > 0.0) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(30.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                        )
                        Column(modifier = Modifier.weight(1.1f)) {
                            Text(
                                text = "Delivery (${selectedZone.zoneName})",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "+${nairaFormat.format(combinedDeliveryFee)}",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(30.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = if (combinedDeliveryFee > 0.0) "Order Total" else "Total",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = nairaFormat.format(estimatedTotal),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // CONFIRM ORDER BUTTON (BEFORE PROCEED WITH DELIVERY AMOUNT BUTTON)
        OutlinedButton(
            onClick = onConfirmOrder,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, if (isOrderConfirmed) SuccessGreen else MaterialTheme.colorScheme.primary),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (isOrderConfirmed) SuccessGreen.copy(alpha = 0.14f) else Color.Transparent,
                contentColor = if (isOrderConfirmed) SuccessGreen else MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("step1_confirm_order_button")
        ) {
            Icon(
                imageVector = if (isOrderConfirmed) Icons.Default.CheckCircle else Icons.Default.Check,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isOrderConfirmed) "Order Confirmed ✓" else "Confirm Order",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp
            )
        }

        Button(
            onClick = onContinue,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("continue_to_summary_button"),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Text(
                text = if (combinedDeliveryFee > 0.0) {
                    "Proceed with Delivery Amount (${nairaFormat.format(combinedDeliveryFee)} • ${selectedZone.etaLabel})"
                } else {
                    "Proceed with Delivery (${selectedZone.etaLabel})"
                },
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

        Spacer(modifier = Modifier.height(16.dp))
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

            // Dedicated Outcome Page Banner: Payment Completed vs Awaiting Arrival Payment vs Failed Transaction
            val isPickupOrder = remember(order) {
                MainViewModel.isPickupStationDelivery(order)
            }
            val isOrderSubstitutedBanner = remember(order) {
                MainViewModel.isOrderSubstitutedState(order)
            }
            val arrivalDestinationLabel = if (isPickupOrder) "Pickup Station" else "Doorstep Delivery"
            val outcomeBannerTag = when (paymentOutcome.outcome) {
                CheckoutPaymentOutcome.PAYMENT_COMPLETED -> "payment_completed_page"
                CheckoutPaymentOutcome.PAYMENT_INCONCLUSIVE -> "payment_inconclusive_page"
                CheckoutPaymentOutcome.FAILED_TRANSACTION -> "payment_failed_transaction_page"
                CheckoutPaymentOutcome.AWAITING_PAYMENT -> "payment_awaiting_page"
            }
            val formattedOutcomeTotal = nairaFormat.format(
                (order?.totalAmount ?: paymentOutcome.expectedNaira).coerceAtLeast(0.0)
            )
            val awaitingArrivalStatusMessage = MainViewModel.buildSubmissionStatusCaption(
                order = order,
                isPickupOverride = isPickupOrder,
                isSubstitutedOverride = isOrderSubstitutedBanner,
                formattedAmount = formattedOutcomeTotal
            ) + "."
            val outcomeHeaderTitle = when {
                isConfirmed -> "ORDER AND PAYMENT CONFIRMED"
                isDoorstep && !isFailedOutcome && !isInconclusiveOutcome -> awaitingArrivalStatusMessage
                paymentOutcome.outcome == CheckoutPaymentOutcome.PAYMENT_INCONCLUSIVE -> awaitingArrivalStatusMessage
                paymentOutcome.outcome == CheckoutPaymentOutcome.FAILED_TRANSACTION -> "Failed Transaction"
                else -> "Order Submitted — Awaiting Paystack Payment"
            }
            val outcomeSubHeadline = when {
                isConfirmed -> "Paystack has received and confirmed both your order and payment."
                isDoorstep && !isFailedOutcome && !isInconclusiveOutcome ->
                    "(Awaiting digital payment at $arrivalDestinationLabel)"
                paymentOutcome.outcome == CheckoutPaymentOutcome.PAYMENT_INCONCLUSIVE ->
                    "Order ${order?.orderId.orEmpty()} is saved — awaiting ${if (isPickupOrder) "pickup station" else "doorstep"} payment of $formattedOutcomeTotal."
                else -> paymentOutcome.headline
            }
            if (paymentOutcome.outcome == CheckoutPaymentOutcome.PAYMENT_INCONCLUSIVE) {
                Text(
                    text = awaitingArrivalStatusMessage,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .testTag("confirmation_categorical_title")
                )
            } else {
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
                                    isConfirmed || (isDoorstep && !isFailedOutcome && !isInconclusiveOutcome) -> Icons.Default.Verified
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
                        color = themeColor,
                        modifier = Modifier.testTag("confirmation_categorical_title")
                    )

                    Text(
                        text = outcomeSubHeadline,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("confirmation_categorical_subtitle")
                    )

                    Text(
                        text = when {
                            isConfirmed ->
                                "ORDER AND PAYMENT CONFIRMED: Paystack & ${storeProfile.storeName} have received both your order and exact payment (${nairaFormat.format(order?.totalAmount ?: paymentOutcome.expectedNaira)}). Funds are locked in 1-Hour Product Inspection Escrow."
                            paymentOutcome.outcome == CheckoutPaymentOutcome.FAILED_TRANSACTION ->
                                paymentOutcome.detailMessage.ifBlank {
                                    if (paymentOutcome.isNetworkDisruption) {
                                        "Network delays or disruption prevented Paystack from completing your transaction. No goods have been dispatched; tap Retry Payment or switch channels."
                                    } else {
                                        "Transaction declined (gateway decline or paid amount did not equal exact stated payable of ${nairaFormat.format(order?.totalAmount ?: paymentOutcome.expectedNaira)})."
                                    }
                                }
                            isDoorstep ->
                                "$awaitingArrivalStatusMessage (Order Only — No Money Sent Yet). Awaiting digital payment at $arrivalDestinationLabel via Paystack One-Time Account or QR / SMS Link once staff/rider inputs your Order ID (${order?.orderId.orEmpty()}) to generate a fresh batch & unlock Saved Card."
                            else ->
                                "Transfer the exact Naira amount (${nairaFormat.format(order?.totalAmount ?: 0.0)}) into the 1-Time Paystack Account within 30:00. Once Paystack receives both your order and payment, this page updates to ORDER AND PAYMENT CONFIRMED."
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
                val savedCardsForArrival by viewModel.savedPaymentCards.collectAsState()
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
                    storeProfile = storeProfile,
                    savedPaymentCards = savedCardsForArrival,
                    onPayWithSavedCard = { card ->
                        viewModel.resumeSavedCardPaymentForSubmittedOrder(
                            orderId = order.orderId,
                            savedCard = card
                        ) { _, _, msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    }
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
                val isArrivalPaymentLocked = (isDoorstep || order?.chosenPaymentGroup.equals(CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL.name, ignoreCase = true)) &&
                    !(order?.arrivalPaymentActivated == true)
                val arrivalLockLabel = if (order?.chosenDeliveryChannel?.contains("PICKUP", ignoreCase = true) == true ||
                    order?.deliveryAddress?.contains("Pickup Station", ignoreCase = true) == true
                ) {
                    "Admin Staff at Pickup Station"
                } else {
                    "Dispatch Rider at Doorstep"
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        if (isArrivalPaymentLocked) {
                            Toast.makeText(
                                context,
                                "Locked: Payment methods remain inactive until activated by $arrivalLockLabel with your Order ID.",
                                Toast.LENGTH_LONG
                            ).show()
                            return@OutlinedButton
                        }
                        if (order?.paymentReference?.isNotBlank() == true) {
                            viewModel.dismissPaystackPendingState()
                        }
                        onReturnToCheckout()
                    },
                    enabled = !isArrivalPaymentLocked,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isArrivalPaymentLocked) MaterialTheme.colorScheme.outlineVariant else themeColor
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("checkout_try_another_gateway_button")
                ) {
                    if (isArrivalPaymentLocked) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Payment method switch locked until arrival activation",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = if (isArrivalPaymentLocked) "Try Another Payment Mode (LOCKED)" else "Try Another Payment Mode",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isArrivalPaymentLocked) MaterialTheme.colorScheme.onSurfaceVariant else themeColor
                    )
                }
                if (isArrivalPaymentLocked) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Inactive until activated with Order ID ${order?.orderId.orEmpty()} by $arrivalLockLabel.",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("checkout_try_another_gateway_locked_note")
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

                    if (order != null) {
                        val checkoutCatalogForArrival by viewModel.allProducts.collectAsState()
                        val arrivalEstimate = remember(order, checkoutCatalogForArrival) {
                            com.example.data.model.OrderArrivalEstimator.resolveArrivalEstimate(
                                order = order,
                                catalogProducts = checkoutCatalogForArrival
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("checkout_order_arrival_date_row"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(0.9f)) {
                                Text("Order Arrival Date", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = arrivalEstimate.sourcingLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = CyberCyan
                                )
                            }
                            Text(
                                text = arrivalEstimate.arrivalWindowSummary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1.3f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val displayCustomerName = order?.customerName?.takeIf { it.isNotBlank() }
                ?: currentCustomer?.fullName?.takeIf { it.isNotBlank() }
                ?: savedDeliveryInfo.fullName.ifBlank { "Customer" }
            val displayCustomerId = order?.customerId?.takeIf { it.isNotBlank() }
                ?: currentCustomer?.id.orEmpty()
            val displayCustomerEmail = order?.customerEmail?.takeIf { it.isNotBlank() }
                ?: currentCustomer?.email.orEmpty()
            val displayCustomerPhone = order?.customerPhone?.takeIf { it.isNotBlank() }
                ?: currentCustomer?.phoneNumber?.takeIf { it.isNotBlank() }
                ?: savedDeliveryInfo.phoneNumber.ifBlank { "Verified Phone" }
            val displaySenderName = order?.senderName?.takeIf { it.isNotBlank() }
                ?: currentCustomer?.fullName.orEmpty()
            val rawCustomerAddress = order?.deliveryAddress?.takeIf { it.isNotBlank() }
                ?: currentCustomer?.deliveryAddress?.takeIf { it.isNotBlank() }
                ?: savedDeliveryInfo.deliveryAddress.ifBlank { "Address" }
            val parsedSlipForProfile = remember(order, rawCustomerAddress) {
                order?.let { OrderSlipFormatter.parseOrderSlipDetails(it) }
            }
            val displayCleanAddress = parsedSlipForProfile?.cleanDeliveryAddress
                ?.takeIf { it.isNotBlank() }
                ?: rawCustomerAddress
            val displayDeliveryCondition = parsedSlipForProfile?.deliveryConditionAndFee.orEmpty()
            val displayDeliveryChannel = when {
                order?.chosenDeliveryChannel?.contains("PICKUP", ignoreCase = true) == true ||
                    rawCustomerAddress.contains("Pickup Station", ignoreCase = true) -> "Pickup Station"
                order?.chosenDeliveryChannel?.contains("EXPRESS", ignoreCase = true) == true -> "Express Same-Day"
                order?.chosenDeliveryChannel?.contains("VIP", ignoreCase = true) == true -> "VIP Special Package"
                order?.chosenDeliveryChannel?.contains("DOORSTEP", ignoreCase = true) == true -> "Doorstep Delivery"
                else -> order?.chosenDeliveryChannel.orEmpty().replace("_", " ")
            }
            val displayPaymentGroup = when {
                order?.chosenPaymentGroup.equals(com.example.data.model.CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL.name, ignoreCase = true) ||
                    order?.paymentMethod == PaymentMethod.CASH_ON_DELIVERY -> "Payment on Arrival"
                order?.chosenPaymentGroup.equals(com.example.data.model.CheckoutPaymentGroup.PAY_NOW_ONLINE.name, ignoreCase = true) -> "Pay Now Online"
                else -> ""
            }
            val displayCustomerState = currentCustomer?.state.orEmpty()
            val displayDeliveryZone = currentCustomer?.deliveryZoneTier.orEmpty()
            val displayRiderContact = order?.dispatchRiderWhatsapp.orEmpty()
            val displayOrderNote = order?.verificationNote.orEmpty().trim()

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_customer_profile_delivery_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Customer Profile & Delivery Details",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = SuccessGreen.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "FULL DETAILS",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                color = SuccessGreen,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    @Composable
                    fun ProfileDetailRow(
                        label: String,
                        value: String,
                        valueTag: String = "",
                        monospace: Boolean = false
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(0.42f)
                            )
                            Text(
                                text = value,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
                                textAlign = TextAlign.End,
                                modifier = Modifier
                                    .weight(0.58f)
                                    .let { mod -> if (valueTag.isNotBlank()) mod.testTag(valueTag) else mod }
                            )
                        }
                    }

                    ProfileDetailRow("Customer Name", displayCustomerName, "checkout_customer_name_value")
                    if (displayCustomerId.isNotBlank()) {
                        ProfileDetailRow("Customer ID", displayCustomerId, "checkout_customer_id_value", monospace = true)
                    }
                    if (displayCustomerEmail.isNotBlank()) {
                        ProfileDetailRow("Email Address", displayCustomerEmail, "checkout_customer_email_value")
                    }
                    ProfileDetailRow("Contact Phone", displayCustomerPhone, "checkout_customer_phone_value")
                    if (displaySenderName.isNotBlank() && !displaySenderName.equals(displayCustomerName, ignoreCase = true)) {
                        ProfileDetailRow("Sender / Account Name", displaySenderName, "checkout_customer_sender_value")
                    }
                    if (displayCustomerState.isNotBlank()) {
                        ProfileDetailRow("State / Region", displayCustomerState, "checkout_customer_state_value")
                    }
                    if (displayDeliveryZone.isNotBlank()) {
                        ProfileDetailRow("Delivery Zone", displayDeliveryZone, "checkout_customer_zone_value")
                    }
                    if (displayDeliveryChannel.isNotBlank()) {
                        ProfileDetailRow("Delivery Method", displayDeliveryChannel, "checkout_delivery_method_value")
                    }
                    if (displayDeliveryCondition.isNotBlank()) {
                        ProfileDetailRow("Delivery Option & Fee", displayDeliveryCondition, "checkout_delivery_condition_value")
                    }
                    if (displayPaymentGroup.isNotBlank()) {
                        ProfileDetailRow("Payment Choice", displayPaymentGroup, "checkout_payment_group_value")
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Full Delivery Address / Station",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = displayCleanAddress,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("checkout_customer_address_value")
                        )
                    }
                    if (displayRiderContact.isNotBlank()) {
                        ProfileDetailRow("Dispatch Rider Contact", displayRiderContact, "checkout_rider_contact_value")
                    }
                    if (displayOrderNote.isNotBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Order Note / Status Details",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = displayOrderNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("checkout_order_note_value")
                            )
                        }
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

            // ORDERED / SUBSTITUTED ITEMS BREAKDOWN (FULL PRODUCT METADATA & IMAGE)
            val checkoutCatalogForItems by viewModel.allProducts.collectAsState()
            val isOrderSubstituted = order?.isSubstituted == true ||
                order?.itemsSummary?.contains("[Substituted", ignoreCase = true) == true
            val lineSnapshots = remember(order, checkoutCatalogForItems) {
                if (order == null) {
                    emptyList()
                } else if (order.orderLineSnapshots.isNotEmpty()) {
                    order.orderLineSnapshots
                } else {
                    OrderSlipFormatter.resolveOrderPackagingItems(order, checkoutCatalogForItems).map { pkg ->
                        val matched = checkoutCatalogForItems.find { it.id == pkg.matchedProductId }
                        val parsedUnit = pkg.unitPriceText.replace("₦", "").replace(",", "").trim().toDoubleOrNull()
                        val parsedLine = pkg.lineTotalText.replace("₦", "").replace(",", "").trim().toDoubleOrNull()
                        val resolvedUnit = parsedUnit ?: ((parsedLine ?: 0.0) / pkg.quantity.coerceAtLeast(1))
                        val origUnit = matched?.calculateUndiscountedPrice(
                            selectedBrand = pkg.brand.ifBlank { matched.brand },
                            selectedSize = pkg.size.ifBlank { matched.availableSizes.firstOrNull() ?: "Standard" },
                            selectedColor = pkg.colorName.ifBlank { matched.availableColors.firstOrNull()?.name ?: "Default" }
                        )?.coerceAtLeast(resolvedUnit) ?: resolvedUnit
                        com.example.data.model.SubstitutedItemSnapshot(
                            productId = pkg.matchedProductId,
                            title = pkg.productTitle,
                            brand = pkg.brand,
                            size = pkg.size,
                            colorName = pkg.colorName,
                            colorHex = pkg.colorHex?.let { String.format("#%06X", 0xFFFFFF and it.toInt()) }.orEmpty(),
                            imageUrl = pkg.imageUrl,
                            quantity = pkg.quantity,
                            originalUnitPrice = origUnit,
                            unitPrice = resolvedUnit,
                            discountPercent = matched?.discountPercent ?: 0,
                            sku = pkg.sku,
                            category = pkg.category,
                            isSubstituted = isOrderSubstituted
                        )
                    }
                }
            }
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = if (isOrderSubstituted) BorderStroke(1.2.dp, CyberCyan.copy(alpha = 0.65f)) else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_purchased_items_card")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.ShoppingBag, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isOrderSubstituted) "Substituted Items Summary" else "Purchased Items Summary",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (isOrderSubstituted) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = CyberCyan.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.6f)),
                                modifier = Modifier.testTag("checkout_order_substituted_badge")
                            ) {
                                Text(
                                    text = "SUBSTITUTED (1HR)",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = CyberCyan,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Spacer(modifier = Modifier.height(8.dp))

                    if (lineSnapshots.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            lineSnapshots.forEachIndexed { idx, snap ->
                                val itemImgModel = ProductImageHelper.rememberImageRequest(
                                    imageUrl = snap.imageUrl,
                                    category = snap.category,
                                    title = snap.title
                                )
                                val swatchColor = remember(snap.colorHex) {
                                    try {
                                        if (snap.colorHex.isNotBlank()) Color(android.graphics.Color.parseColor(snap.colorHex)) else Color(0xFF6B7280)
                                    } catch (_: Exception) {
                                        Color(0xFF6B7280)
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("checkout_order_line_item_$idx"),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    AsyncImage(
                                        model = itemImgModel,
                                        contentDescription = snap.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(60.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Text(
                                                text = snap.title,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Black,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (snap.isSubstituted || isOrderSubstituted) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = AccentGold.copy(alpha = 0.2f)
                                                ) {
                                                    Text(
                                                        text = "NEW",
                                                        fontSize = 8.5.sp,
                                                        fontWeight = FontWeight.Black,
                                                        color = Color(0xFFB45309),
                                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                        // Brand • Size • Colour • Quantity pills
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (snap.brand.isNotBlank()) {
                                                Surface(
                                                    shape = RoundedCornerShape(5.dp),
                                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                                ) {
                                                    Text(
                                                        text = "Brand: ${snap.brand}",
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            if (snap.size.isNotBlank()) {
                                                Surface(
                                                    shape = RoundedCornerShape(5.dp),
                                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                                ) {
                                                    Text(
                                                        text = "Size: ${snap.size}",
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            if (snap.colorName.isNotBlank()) {
                                                Surface(
                                                    shape = RoundedCornerShape(5.dp),
                                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(8.dp)
                                                                .clip(CircleShape)
                                                                .background(swatchColor)
                                                        )
                                                        Text(
                                                            text = snap.colorName,
                                                            fontSize = 9.5.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(5.dp),
                                                color = CyberCyan.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = "Qty: ${snap.quantity}",
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = CyberCyan,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        // Unit Price, Promo Discount & Line Total
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                if (snap.unitPrice > 0.0) {
                                                    Text(
                                                        text = "${nairaFormat.format(snap.unitPrice)} ea",
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                if (snap.effectiveOriginalUnitPrice > snap.unitPrice + 0.5) {
                                                    Text(
                                                        text = nairaFormat.format(snap.effectiveOriginalUnitPrice),
                                                        fontSize = 10.sp,
                                                        textDecoration = TextDecoration.LineThrough,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                if (snap.discountPercent > 0) {
                                                    Surface(
                                                        shape = RoundedCornerShape(4.dp),
                                                        color = Color(0xFFDC2626).copy(alpha = 0.14f)
                                                    ) {
                                                        Text(
                                                            text = "-${snap.discountPercent}%",
                                                            fontSize = 8.5.sp,
                                                            fontWeight = FontWeight.Black,
                                                            color = Color(0xFFDC2626),
                                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            if (snap.lineTotal > 0.0) {
                                                Text(
                                                    text = nairaFormat.format(snap.lineTotal),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Black,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                                if (idx < lineSnapshots.lastIndex) {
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

            // FINANCIAL TOTAL BREAKDOWN (WITH PRESERVED PROMO, DISCOUNT, LOYALTY & BARGAIN EARNINGS)
            val orderSavings = remember(order) {
                if (order == null) com.example.data.model.OrderSavingsBreakdown()
                else order.savingsBreakdown.takeIf { it.hasAnySavings || it.deliveryFeeAmount > 0.0 || it.vatAmount > 0.0 }
                    ?: com.example.data.model.OrderSavingsBreakdown.parseLegacyFromText(order.verificationNote, order.itemsSummary)
            }
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_financial_total_card")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (orderSavings.hasAnySavings || orderSavings.deliveryFeeAmount > 0.0 || orderSavings.vatAmount > 0.0) {
                        if (orderSavings.initialSubtotalBeforeDiscounts > 0.0) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Items Subtotal", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(nairaFormat.format(orderSavings.initialSubtotalBeforeDiscounts), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (orderSavings.productPromoDiscountAmount > 0.0) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Product Promo / Discount", fontSize = 11.sp, color = SuccessGreen, fontWeight = FontWeight.SemiBold)
                                Text("-${nairaFormat.format(orderSavings.productPromoDiscountAmount)}", fontSize = 11.sp, color = SuccessGreen, fontWeight = FontWeight.Black)
                            }
                        }
                        if (orderSavings.couponDiscountAmount > 0.0) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Promo Code (${orderSavings.appliedCouponCode.ifBlank { "COUPON" }})", fontSize = 11.sp, color = SuccessGreen, fontWeight = FontWeight.SemiBold)
                                Text("-${nairaFormat.format(orderSavings.couponDiscountAmount)}", fontSize = 11.sp, color = SuccessGreen, fontWeight = FontWeight.Black)
                            }
                        }
                        if (orderSavings.loyaltyDiscountAmount > 0.0) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(orderSavings.loyaltyOfferLabel.ifBlank { "Loyalty Offer" }, fontSize = 11.sp, color = SuccessGreen, fontWeight = FontWeight.SemiBold)
                                Text("-${nairaFormat.format(orderSavings.loyaltyDiscountAmount)}", fontSize = 11.sp, color = SuccessGreen, fontWeight = FontWeight.Black)
                            }
                        }
                        if (orderSavings.bargainDiscountAmount > 0.0) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Bargain Earnings", fontSize = 11.sp, color = SuccessGreen, fontWeight = FontWeight.SemiBold)
                                Text("-${nairaFormat.format(orderSavings.bargainDiscountAmount)}", fontSize = 11.sp, color = SuccessGreen, fontWeight = FontWeight.Black)
                            }
                        }
                        if (orderSavings.deliveryFeeAmount > 0.0) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Delivery Fee", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(nairaFormat.format(orderSavings.deliveryFeeAmount), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (orderSavings.vatAmount > 0.0) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("VAT", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(nairaFormat.format(orderSavings.vatAmount), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (orderSavings.totalAllSavings > 0.0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SuccessGreen.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("checkout_order_total_savings_badge")
                            ) {
                                Text(
                                    text = "Total Savings & Earnings Preserved: -${nairaFormat.format(orderSavings.totalAllSavings)}",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = SuccessGreen,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("checkout_order_final_total_row"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val settlementTitle = if (isConfirmed) "SUM TOTAL PAID" else "ORDER TOTAL"
                        val settlementSubtitle = if (isOrderSubstituted) {
                            "Updated Settlement Amount (After Substitution)"
                        } else {
                            "Official Settlement Amount"
                        }
                        Text(
                            text = buildAnnotatedString {
                                withStyle(
                                    SpanStyle(
                                        fontWeight = FontWeight.Black,
                                        color = if (isConfirmed) MaterialTheme.colorScheme.primary else themeColor,
                                        fontSize = 12.sp
                                    )
                                ) {
                                    append(settlementTitle)
                                }
                                withStyle(
                                    SpanStyle(
                                        fontWeight = FontWeight.Normal,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp
                                    )
                                ) {
                                    append(" - $settlementSubtitle")
                                }
                            },
                            lineHeight = 15.sp,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp)
                                .testTag("checkout_order_final_total_label")
                        )
                        Text(
                            text = nairaFormat.format(order?.totalAmount ?: 0.0),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black,
                            color = if (isConfirmed) SuccessGreen else themeColor,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.testTag("checkout_order_final_total_text")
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
                    onSubstituteOrderItems = { items, note ->
                        viewModel.substituteOrModifyOrderWithinOneHour(
                            orderId = order.orderId,
                            substituteItems = items,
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
    isEnabled: Boolean = true,
    restrictedBadgeText: String? = null,
    content: @Composable () -> Unit
) {
    val effectiveColor = if (isEnabled) brandColor else MaterialTheme.colorScheme.outline
    Card(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (isEnabled) 1f else 0.52f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = isEnabled, onClick = onSelect)
            .border(
                width = if (isSelected && isEnabled) 2.dp else 1.dp,
                color = if (isSelected && isEnabled) brandColor else if (!isEnabled) MaterialTheme.colorScheme.outlineVariant else Color.Transparent,
                shape = RoundedCornerShape(16.dp)
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected && isEnabled) brandColor.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isEnabled) 0.45f else 0.28f)
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = effectiveColor.copy(alpha = if (isEnabled) 0.2f else 0.14f),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isEnabled) icon else Icons.Default.Lock,
                            contentDescription = if (isEnabled) null else "Restricted payment option",
                            tint = effectiveColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!isEnabled && !restrictedBadgeText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFFDC2626).copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, Color(0xFFDC2626).copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = restrictedBadgeText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFFDC2626),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                RadioButton(
                    selected = isSelected && isEnabled,
                    onClick = if (isEnabled) onSelect else null,
                    enabled = isEnabled
                )
            }

            if (isSelected && isEnabled) {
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
    selectedPaymentGroup: CheckoutPaymentGroup = CheckoutPaymentGroup.PAY_NOW_ONLINE,
    onSelectPaymentGroup: (CheckoutPaymentGroup) -> Unit = {},
    selectedArrivalChannel: ArrivalPaymentChannel = ArrivalPaymentChannel.DOORSTEP_DELIVERY,
    onSelectArrivalChannel: (ArrivalPaymentChannel) -> Unit = {},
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
    isBargainLocked: Boolean = false,
    appliedBargainMessage: String = "",
    appliedBargainIsKindOffer: Boolean = false,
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
    isResumingFailedOrder: Boolean = false,
    onPayWithSavedCard: (SavedPaymentCard) -> Unit = {},
    onOpenChangeLocation: () -> Unit = {},
    focusAddressRequestCount: Int = 0,
    viewModel: MainViewModel
) {
    val isResumingSubmittedOrder = isResumingFailedOrder &&
        cartItems.isEmpty() &&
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
    val scope = rememberCoroutineScope()
    val summarySectionRequester = remember { BringIntoViewRequester() }
    val itemsSectionRequester = remember { BringIntoViewRequester() }
    val offersSectionRequester = remember { BringIntoViewRequester() }
    val paySectionRequester = remember { BringIntoViewRequester() }
    val addressSectionRequester = remember { BringIntoViewRequester() }

    var showAllOrderItems by rememberSaveable { mutableStateOf(false) }
    var showDeliveryBreakdownDetails by rememberSaveable { mutableStateOf(false) }
    var showCustomerEditor by rememberSaveable {
        mutableStateOf(fullName.isBlank() || phone.isBlank() || address.isBlank())
    }
    LaunchedEffect(focusAddressRequestCount) {
        if (focusAddressRequestCount > 0) {
            showCustomerEditor = true
            addressSectionRequester.bringIntoView()
        }
    }

    val paystackUiState by viewModel.paystackCheckoutState.collectAsState()
    val checkoutOneTimeAccount by viewModel.checkoutOneTimeAccount.collectAsState()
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

    val grossPayableBeforeWallet = appliedBargainPrice ?: effectivePayableTotal
    val walletCreditAppliedNow = if (useWalletBalance || selectedPaymentMethod == PaymentMethod.WALLET) {
        minOf(userWallet.balanceNaira, grossPayableBeforeWallet).coerceAtLeast(0.0)
    } else 0.0
    val remainingDueAfterWallet = (grossPayableBeforeWallet - walletCreditAppliedNow).coerceAtLeast(0.0)

    val zoneCheckLabel = selectedDeliveryZone?.let {
        listOf(it.zoneName, it.statesSummary).filter { s -> s.isNotBlank() }.joinToString(" • ")
    }?.takeIf { it.isNotBlank() } ?: address
    val (podEligible, podEligibilityMsg) = remember(grossPayableBeforeWallet, zoneCheckLabel, storeProfile, selectedDeliveryZone) {
        viewModel.checkPayOnArrivalEligibility(grossPayableBeforeWallet, zoneCheckLabel)
    }
    val isDoorstepZoneEligible = remember(zoneCheckLabel, storeProfile, selectedDeliveryZone) {
        (selectedDeliveryZone?.isPayOnArrivalCovered != false) &&
            viewModel.isDoorstepDeliveryEligibleForZone(zoneCheckLabel)
    }
    val isOnlineGroupActive = selectedPaymentGroup == CheckoutPaymentGroup.PAY_NOW_ONLINE
    val isArrivalGroupActive = selectedPaymentGroup == CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL && podEligible
    LaunchedEffect(podEligible, isDoorstepZoneEligible, selectedPaymentGroup, selectedCashlessMode, selectedArrivalChannel) {
        if (!isDoorstepZoneEligible && selectedArrivalChannel == ArrivalPaymentChannel.DOORSTEP_DELIVERY) {
            onSelectArrivalChannel(ArrivalPaymentChannel.PICKUP_STATION)
        }
        if (!podEligible && (selectedPaymentGroup == CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL || selectedCashlessMode.isDoorstep)) {
            onSelectPaymentGroup(CheckoutPaymentGroup.PAY_NOW_ONLINE)
            onSelectCashlessMode(CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT)
        } else if (!selectedCashlessMode.isAllowedForGroup(selectedPaymentGroup)) {
            onSelectCashlessMode(
                if (selectedPaymentGroup == CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL && podEligible) {
                    CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT
                } else {
                    CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT
                }
            )
        }
    }

    val pendingSlipItems = remember(cartItems, activePendingOrder) {
        if (cartItems.isEmpty() && activePendingOrder != null) {
            OrderSlipFormatter.parseOrderSlipDetails(activePendingOrder).items
        } else {
            emptyList()
        }
    }
    val effectiveItemsCount = if (cartItems.isNotEmpty()) cartItems.sumOf { it.quantity } else pendingSlipItems.size

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // QUICK-JUMP NAVIGATION PILLS FOR EASY STEP-2 NAVIGATION
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag("checkout_quick_nav_bar"),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val navTargets = listOf(
                "Summary" to summarySectionRequester,
                "Items ($effectiveItemsCount)" to itemsSectionRequester,
                "Offers" to offersSectionRequester,
                "Address" to addressSectionRequester,
                "Pay" to paySectionRequester
            )
            navTargets.forEach { (label, requester) ->
                Surface(
                    onClick = { scope.launch { requester.bringIntoView() } },
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }

        if (isResumingSubmittedOrder && activePendingOrder != null) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = AccentGold.copy(alpha = 0.14f)),
                border = BorderStroke(1.5.dp, AccentGold),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_resuming_submitted_order_banner")
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "RESUMING CHECKOUT FOR ORDER ${activePendingOrder.orderId}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black,
                        color = AccentGold
                    )
                    Text(
                        text = "Original total (${nairaFormat.format(activePendingOrder.totalAmount)}) & items preserved. Pick any 2nd payment method below to complete only the remaining balance.",
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // ============================================================
        // 1. CONCISE TOTAL & DELIVERY BREAKDOWN HERO CARD
        // ============================================================
        Column(modifier = Modifier.bringIntoViewRequester(summarySectionRequester), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (deliveryFee > 0.0 && (deliveryAmountsRevealed || deliveryOptions.isNotEmpty() || selectedDeliveryOption != null)) {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = CyberCyan.copy(alpha = 0.08f)),
                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDeliveryBreakdownDetails = !showDeliveryBreakdownDetails }
                        .testTag("delivery_amount_revealed_banner")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "DELIVERY CONDITION AMOUNTS APPLIED",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = CyberCyan
                                )
                                Text(
                                    text = "${selectedDeliveryOption?.title ?: "Standard"} • ${selectedDeliveryZone?.zoneName ?: "Standard"} (${selectedDeliveryZone?.etaLabel ?: "Fast"})",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (deliveryFee == 0.0) "FREE" else "+${nairaFormat.format(deliveryFee)}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (deliveryFee == 0.0) SuccessGreen else CyberCyan
                                )
                                Icon(
                                    imageVector = if (showDeliveryBreakdownDetails) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = "Toggle delivery details",
                                    tint = CyberCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        AnimatedVisibility(visible = showDeliveryBreakdownDetails) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(top = 4.dp)) {
                                if (!flatShippingConfig.isActive) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Service Condition (${selectedDeliveryOption?.title ?: "Standard"})", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(if (baseConditionFee == 0.0) "FREE" else nairaFormat.format(baseConditionFee), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Zone ETA Fee (${selectedDeliveryZone?.zoneName ?: "Standard"})", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(if (zoneFee == 0.0) "FREE" else "+${nairaFormat.format(zoneFee)}", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    Text(
                                        text = "Flat Shipping Override Active: ${if (flatShippingConfig.amount == 0.0) "FREE" else nairaFormat.format(flatShippingConfig.amount)}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SuccessGreen
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_final_payable_breakdown_card")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (isResumingSubmittedOrder && activePendingOrder != null) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Submitted Order Total ($effectiveItemsCount item line(s))", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(nairaFormat.format(activePendingOrder.totalAmount), fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                        if (activePendingOrder.walletAmountUsed > 0.0) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Wallet Applied", fontSize = 12.sp, color = SuccessGreen, fontWeight = FontWeight.Bold)
                                Text("-${nairaFormat.format(activePendingOrder.walletAmountUsed)}", fontWeight = FontWeight.Black, color = SuccessGreen, fontSize = 12.sp)
                            }
                        }
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Products Subtotal ($effectiveItemsCount items)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(nairaFormat.format(subtotal), fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                        if (couponDiscountAmount > 0.0 && appliedCouponCode.isNotBlank()) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Promo ($appliedCouponCode)", fontSize = 12.sp, color = SuccessGreen, fontWeight = FontWeight.Bold)
                                Text("-${nairaFormat.format(couponDiscountAmount)}", fontWeight = FontWeight.Black, color = SuccessGreen, fontSize = 12.sp)
                            }
                        }
                        if (specialLoyaltyDiscountAmount > 0.0) {
                            val offerVisitCount = specialLoyaltyStatus?.config?.minPatronages ?: 5
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = "Regular Customer Loyalty (${offerVisitCount}x Offer)",
                                    fontSize = 12.sp,
                                    color = SuccessGreen,
                                    fontWeight = FontWeight.Bold
                                )
                                Text("-${nairaFormat.format(specialLoyaltyDiscountAmount)}", fontWeight = FontWeight.Black, color = SuccessGreen, fontSize = 12.sp)
                            }
                        }
                        if (safeBargainDiscount > 0.0) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Bargain Approved", fontSize = 12.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
                                Text("-${nairaFormat.format(safeBargainDiscount)}", fontWeight = FontWeight.Black, color = CyberCyan, fontSize = 12.sp)
                            }
                        }
                        if (deliveryFee > 0.0) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = if (flatShippingConfig.isActive) "Flat Shipping (${selectedDeliveryZone?.etaLabel ?: "Fast"})" else "Delivery (${selectedDeliveryZone?.zoneName ?: "Standard"})",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "+${nairaFormat.format(deliveryFee)}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (vatPercent > 0.0 && vatAmount > 0.0) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("VAT (${String.format(Locale.US, "%.1f", vatPercent)}%)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("+${nairaFormat.format(vatAmount)}", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isResumingSubmittedOrder) "Remaining Payable:" else "Final Payable:",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            if (!isResumingSubmittedOrder && (safeBargainDiscount > 0.0 || couponDiscountAmount > 0.0 || loyaltyDiscountAmount > 0.0)) {
                                Text(
                                    text = nairaFormat.format(total),
                                    style = MaterialTheme.typography.bodySmall,
                                    textDecoration = TextDecoration.LineThrough,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                            }
                            Text(
                                text = nairaFormat.format(effectivePayableTotal),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Black,
                                color = if (safeBargainDiscount > 0.0 || couponDiscountAmount > 0.0 || loyaltyDiscountAmount > 0.0) SuccessGreen else MaterialTheme.colorScheme.primary
                            )
                            if (selectedCurrency != StoreCurrency.NGN) {
                                Text(
                                    text = "≈ ${viewModel.formatDisplayPrice(effectivePayableTotal)} (${selectedCurrency.code})",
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

        // ============================================================
        // 2. ORDERED ITEMS (CONCISE WITH EXPAND TOGGLE)
        // ============================================================
        Column(modifier = Modifier.bringIntoViewRequester(itemsSectionRequester), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ordered Items ($effectiveItemsCount)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("checkout_ordered_items_header")
                )
                if (cartItems.size > 2 || pendingSlipItems.size > 2) {
                    TextButton(
                        onClick = { showAllOrderItems = !showAllOrderItems },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(if (showAllOrderItems) "Show fewer" else "Show all", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth().testTag("checkout_ordered_items_card")
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (cartItems.isNotEmpty()) {
                        val visibleItems = if (showAllOrderItems) cartItems else cartItems.take(2)
                        visibleItems.forEachIndexed { index, item ->
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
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
                                    Text(item.product.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.5.sp)
                                    Text("${item.quantity}x • ${item.selectedBrand} • ${item.selectedSize}", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(nairaFormat.format(item.unitPrice * item.quantity), fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            }
                            if (index < visibleItems.size - 1) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                            }
                        }
                        if (!showAllOrderItems && cartItems.size > 2) {
                            Text(
                                text = "+${cartItems.size - 2} more item(s)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CyberCyan
                            )
                        }
                    } else if (activePendingOrder != null) {
                        Text(
                            text = "Order ${activePendingOrder.orderId} • Ready for Cashless Settlement",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = CyberCyan
                        )
                        val visibleSlip = if (showAllOrderItems) pendingSlipItems else pendingSlipItems.take(2)
                        if (visibleSlip.isNotEmpty()) {
                            visibleSlip.forEach { line ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(line.titleAndSpecs, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
                                    if (line.lineTotalText.isNotBlank()) {
                                        Text(line.lineTotalText, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        } else {
                            Text(activePendingOrder.itemsSummary, style = MaterialTheme.typography.bodySmall)
                        }
                    } else {
                        Text("No items in cart.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // ============================================================
        // 3. OFFERS, PROMO CODE, LOYALTY & BARGAIN (COMPACT)
        // ============================================================
        Column(modifier = Modifier.bringIntoViewRequester(offersSectionRequester), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Offers, Rewards & Bargain",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            // Promo / Coupon Code Input Card (Compact 1-row)
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                border = BorderStroke(1.dp, if (appliedCouponCode.isNotBlank()) SuccessGreen else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth().testTag("checkout_coupon_card")
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = couponCodeInput,
                            onValueChange = onCouponCodeInputChange,
                            label = { Text("Promo / Coupon Code") },
                            placeholder = { Text("Enter promo code") },
                            leadingIcon = { Icon(Icons.Default.LocalOffer, contentDescription = null, tint = AccentGold, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).testTag("checkout_coupon_input")
                        )
                        if (appliedCouponCode.isNotBlank()) {
                            OutlinedButton(onClick = onClearCoupon, modifier = Modifier.heightIn(min = 50.dp)) {
                                Text("Remove", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        } else {
                            Button(
                                onClick = { onApplyCoupon(couponCodeInput) },
                                enabled = couponCodeInput.isNotBlank(),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.heightIn(min = 50.dp).testTag("checkout_apply_coupon_button")
                            ) {
                                Text("APPLY", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    if (appliedCouponCode.isNotBlank() && couponDiscountAmount > 0.0) {
                        Text(
                            text = "✓ $appliedCouponCode active — Saved ${nairaFormat.format(couponDiscountAmount)}",
                            color = SuccessGreen,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (specialLoyaltyStatus != null && specialLoyaltyStatus.config.isActive) {
                val cfg = specialLoyaltyStatus.config
                val scopeLabel = if (cfg.designatedCategory.equals("All", ignoreCase = true)) {
                    "All Categories"
                } else {
                    cfg.designatedCategory
                }
                val loyaltyCtx = LocalContext.current
                val visitsCountingCurrent = specialLoyaltyStatus.qualifyingPriorVisitsInWindow +
                    if (specialLoyaltyStatus.currentCartEligibleForVisit) 1 else 0
                val cappedVisits = visitsCountingCurrent.coerceAtMost(cfg.minPatronages)
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (specialLoyaltyStatus.isClaimBoxActivated) AccentGold.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (claimSpecialLoyaltyOffer && specialLoyaltyStatus.isClaimBoxActivated) SuccessGreen else AccentGold.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("checkout_special_loyalty_offer_card")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Loyalty, contentDescription = null, tint = AccentGold, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = cfg.title.ifBlank { "Regular Customer Loyalty Offer" },
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.5.sp,
                                    color = if (specialLoyaltyStatus.isClaimBoxActivated) AccentGold else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${nairaFormat.format(specialLoyaltyStatus.earnedProgressAmount)} / ${nairaFormat.format(cfg.claimableTotalReward)}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = AccentGold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth().testTag("checkout_loyalty_rules_breakdown")
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "Admin Loyalty Rule: ${nairaFormat.format(cfg.rewardPerPatronage)}/visit (${cfg.minPatronages}x in ${cfg.windowDays}d = ${nairaFormat.format(cfg.claimableTotalReward)})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Min Checkout: ${nairaFormat.format(cfg.minRecurrentCheckoutAmount)} • Category: $scopeLabel",
                                    fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Progress: $cappedVisits / ${cfg.minPatronages} visits × ${nairaFormat.format(cfg.rewardPerPatronage)} = ${nairaFormat.format(specialLoyaltyStatus.earnedProgressAmount)}",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (specialLoyaltyStatus.isClaimBoxActivated) SuccessGreen else AccentGold
                                )
                            }
                        }
                        com.example.ui.components.LoyaltyVisitProgressBar(
                            status = specialLoyaltyStatus,
                            currentCheckoutSubtotal = (subtotal - couponDiscountAmount).coerceAtLeast(0.0),
                            nairaFormat = nairaFormat
                        )
                        if (specialLoyaltyStatus.isClaimBoxActivated) {
                            Button(
                                onClick = {
                                    val nextClaim = !claimSpecialLoyaltyOffer
                                    onToggleClaimSpecialLoyalty(nextClaim)
                                    Toast.makeText(
                                        loyaltyCtx,
                                        if (nextClaim) "Claimed ${nairaFormat.format(specialLoyaltyStatus.claimableAmount)} reward!" else "Removed loyalty reward.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (claimSpecialLoyaltyOffer) SuccessGreen else AccentGold,
                                    contentColor = if (claimSpecialLoyaltyOffer) Color.White else Color.Black
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("checkout_claim_special_loyalty_button")
                            ) {
                                Text(
                                    text = if (claimSpecialLoyaltyOffer) "✅ LOYALTY CLAIMED (-${nairaFormat.format(specialLoyaltyDiscountAmount)})" else "🎁 CLAIM LOYALTY (-${nairaFormat.format(specialLoyaltyStatus.claimableAmount)})",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.5.sp
                                )
                            }
                        } else {
                            Text(
                                text = specialLoyaltyStatus.statusDetail,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // COMPACT CHECKOUT PRICE BARGAIN BOX (CUSTOMER INPUT + APPLY + OUTCOME ONLY)
            val bargainConfig by viewModel.adminBargainConfig.collectAsState()
            val preBargainMerchandiseForCheck = (subtotal - couponDiscountAmount - loyaltyDiscountAmount).coerceAtLeast(0.0)
            val preBargainPayableForCheck = (preBargainMerchandiseForCheck + deliveryFee + vatAmount).coerceAtLeast(0.0)
            val isEligible = bargainConfig.isActive && (bargainConfig.minCheckoutThreshold <= 0.0 || preBargainPayableForCheck >= bargainConfig.minCheckoutThreshold)
            var localBargainLocked by rememberSaveable { mutableStateOf(false) }
            var localBargainMsg by rememberSaveable { mutableStateOf("") }
            var localIsKindOfferFallback by rememberSaveable { mutableStateOf(false) }
            val bargainCtx = LocalContext.current
            val resolvedBargainMsg = localBargainMsg.ifBlank { appliedBargainMessage }
            val resolvedIsKindOffer = if (localBargainMsg.isNotBlank()) localIsKindOfferFallback else appliedBargainIsKindOffer
            val isBargainSingleUseLocked = isBargainLocked || localBargainLocked || safeBargainDiscount > 0.0 || resolvedBargainMsg.isNotBlank()

            if (bargainConfig.isActive) {
                val categoryRuleLabel = if (!bargainConfig.designatedCategory.equals("All", ignoreCase = true)) {
                    " on ${bargainConfig.designatedCategory} items"
                } else {
                    ""
                }
                val unlockRuleSummary = when {
                    isBargainSingleUseLocked -> "Single bargain entry already applied for this checkout. Price Bargain Box is now NOT ACTIVE."
                    bargainConfig.minCheckoutThreshold > 0.0 && isEligible ->
                        "Rule to Unlock: Minimum ${nairaFormat.format(bargainConfig.minCheckoutThreshold)} checkout total$categoryRuleLabel met — Bargain Box UNLOCKED. Enter your choice Naira deduction once & tap APPLY."
                    bargainConfig.minCheckoutThreshold > 0.0 ->
                        "Rule to Unlock: Reach ${nairaFormat.format(bargainConfig.minCheckoutThreshold)} checkout total$categoryRuleLabel (or tap Add Qty below) to unlock Bargain Box."
                    else ->
                        "Rule to Unlock: Open for eligible checkouts$categoryRuleLabel — enter your choice Naira deduction once & tap APPLY."
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PRICE BARGAIN BOX",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.7.sp,
                            color = if (isBargainSingleUseLocked) MaterialTheme.colorScheme.onSurfaceVariant else CyberCyan,
                            modifier = Modifier.testTag("checkout_bargain_box_header")
                        )
                        if (isBargainSingleUseLocked) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.testTag("checkout_bargain_not_active_badge")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = "Bargain Box not active",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "NOT ACTIVE",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = unlockRuleSummary,
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("checkout_bargain_unlock_rule_summary")
                    )
                }
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = when {
                            isBargainSingleUseLocked -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            isEligible -> CyberCyan.copy(alpha = 0.08f)
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        }
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isEligible && !isBargainSingleUseLocked) CyberCyan else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("checkout_bargain_box")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!isEligible && !isBargainSingleUseLocked) {
                            val remainingAmount = (bargainConfig.minCheckoutThreshold - preBargainPayableForCheck).coerceAtLeast(0.0)
                            OutlinedButton(
                                onClick = {
                                    viewModel.autoUnlockBargainByBoostingQuantity()
                                    Toast.makeText(bargainCtx, "Added remaining quantity! Bargain Offer UNLOCKED!", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, CyberCyan),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("checkout_add_quantity_unlock_bargain_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Add ${nairaFormat.format(remainingAmount)} Qty to Unlock",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp,
                                    color = CyberCyan
                                )
                            }
                        } else {
                            val preBargainPayable = preBargainPayableForCheck

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = proposedBargainInput,
                                    onValueChange = {
                                        if (isBargainSingleUseLocked) {
                                            Toast.makeText(
                                                bargainCtx,
                                                "NOT ACTIVE — Only one bargain amount entry is allowed.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        } else {
                                            onProposedBargainInputChange(it.filter { ch -> ch.isDigit() || ch == '.' })
                                        }
                                    },
                                    enabled = !isBargainSingleUseLocked,
                                    readOnly = isBargainSingleUseLocked,
                                    label = {
                                        Text(
                                            if (isBargainSingleUseLocked) "Deduct Amount (NOT ACTIVE)" else "Deduct Amount (Naira)"
                                        )
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f).testTag("checkout_bargain_input")
                                )
                                Button(
                                    onClick = {
                                        if (isBargainSingleUseLocked) {
                                            Toast.makeText(
                                                bargainCtx,
                                                "NOT ACTIVE — Only one bargain attempt is allowed.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            return@Button
                                        }
                                        val proposedDeduction = proposedBargainInput.toDoubleOrNull()
                                        if (proposedDeduction == null || proposedDeduction < 0.0) {
                                            Toast.makeText(bargainCtx, "Enter a valid deductible amount in Naira", Toast.LENGTH_SHORT).show()
                                            return@Button
                                        }
                                        val res = viewModel.evaluateBargainDeduction(preBargainPayable, proposedDeduction)
                                        localBargainLocked = true
                                        localBargainMsg = res.message
                                        localIsKindOfferFallback = res.isKindOfferFallback
                                        onBargainPriceApplied(res.approvedDeductionAmount, res.message, res.isKindOfferFallback)
                                        Toast.makeText(
                                            bargainCtx,
                                            if (res.isKindOfferFallback) {
                                                "Kind Offer Applied: -${nairaFormat.format(res.approvedDeductionAmount)}"
                                            } else {
                                                "Instant Approval: -${nairaFormat.format(res.approvedDeductionAmount)}"
                                            },
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    enabled = !isBargainSingleUseLocked,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CyberCyan,
                                        contentColor = Color.Black,
                                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.heightIn(min = 50.dp).testTag("apply_checkout_bargain_button")
                                ) {
                                    if (isBargainSingleUseLocked) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = "Apply button not active",
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("NOT ACTIVE", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    } else {
                                        Text("APPLY", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            if (isBargainSingleUseLocked) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clickable {
                                            Toast.makeText(
                                                bargainCtx,
                                                "Bargain Box is NOT ACTIVE — single entry already applied.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                        .testTag("checkout_bargain_not_active_text")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = "Locked",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "NOT ACTIVE — One-time bargain entry used. Re-entry is disabled.",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (safeBargainDiscount > 0.0 || resolvedBargainMsg.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (resolvedIsKindOffer) AccentGold.copy(alpha = 0.14f) else SuccessGreen.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, if (resolvedIsKindOffer) AccentGold else SuccessGreen),
                                    modifier = Modifier.fillMaxWidth().testTag("checkout_bargain_result_banner")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = if (resolvedIsKindOffer) "KIND OFFER APPLIED (-${nairaFormat.format(safeBargainDiscount)})" else "INSTANT APPROVAL (-${nairaFormat.format(safeBargainDiscount)})",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Black,
                                            color = if (resolvedIsKindOffer) AccentGold else SuccessGreen
                                        )
                                        if (resolvedBargainMsg.isNotBlank()) {
                                            Text(
                                                text = resolvedBargainMsg,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Original: ${nairaFormat.format(preBargainPayable)}",
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "New Payable: ${nairaFormat.format(effectivePayableTotal)}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Black,
                                                color = SuccessGreen,
                                                modifier = Modifier.testTag("checkout_bargain_new_payable_text")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // ============================================================
        // 4. CUSTOMER DELIVERY DETAILS (COMPACT WITH 1-TAP EDIT)
        // ============================================================
        Column(modifier = Modifier.bringIntoViewRequester(addressSectionRequester), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Delivery Details",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = { showCustomerEditor = !showCustomerEditor },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("checkout_toggle_edit_customer_details")
                    ) {
                        Text(if (showCustomerEditor) "Done" else "Edit Details", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onOpenChangeLocation,
                        border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.65f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("checkout_change_delivery_pickup_button")
                    ) {
                        Text("Pickup Hub", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = CyberCyan)
                    }
                }
            }

            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!showCustomerEditor && fullName.isNotBlank() && phone.isNotBlank() && address.isNotBlank()) {
                        Text("$fullName • $phone", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(address, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        text = "Pickup Hub: ${selectedPickupStation.stationName} (${selectedPickupStation.state})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = SuccessGreen,
                        modifier = Modifier.testTag("checkout_customer_pickup_station_label")
                    )

                    AnimatedVisibility(visible = showCustomerEditor || fullName.isBlank() || phone.isBlank() || address.isBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                            if (savedAddresses.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    savedAddresses.forEach { addr ->
                                        FilterChip(
                                            selected = address.equals(addr.streetAddress, ignoreCase = true),
                                            onClick = { onQuickPickAddress(addr) },
                                            label = { Text("${addr.label} • ${addr.stateZone}", fontSize = 11.sp) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = fullName,
                                onValueChange = onFullNameChange,
                                label = { Text("Full Name") },
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().testTag("checkout_name_input")
                            )
                            OutlinedTextField(
                                value = phone,
                                onValueChange = onPhoneChange,
                                label = { Text("Phone Number") },
                                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().testTag("checkout_phone_input")
                            )
                            OutlinedTextField(
                                value = address,
                                onValueChange = onAddressChange,
                                label = { Text("Complete Delivery Address") },
                                leadingIcon = { Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                minLines = 2,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().testTag("checkout_address_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (hasSavedDelivery) {
                                    AssistChip(
                                        onClick = onAutofill,
                                        label = { Text("Refresh", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                                if (fullName.isNotBlank() || phone.isNotBlank() || address.isNotBlank()) {
                                    AssistChip(
                                        onClick = onSavePermanent,
                                        label = { Text("Save Info", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SuccessGreen) },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("save_customer_info_chip")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ============================================================
        // 5. PAYMENT OPTIONS & PAY BUTTON (SINGLE CLEAN ESCROW SECTION)
        // ============================================================
        Column(modifier = Modifier.bringIntoViewRequester(paySectionRequester), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Payment Method",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            // STRICT TOP-LEVEL CHOICE: PAY NOW ONLINE vs PAYMENT ON ARRIVAL (PICKUP STATION & DOORSTEP)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_payment_group_selector"),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isOnlineGroupActive) PaystackTeal.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(
                        width = if (isOnlineGroupActive) 2.dp else 1.dp,
                        color = if (isOnlineGroupActive) PaystackTeal else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectPaymentGroup(CheckoutPaymentGroup.PAY_NOW_ONLINE) }
                        .testTag("checkout_payment_group_online")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CreditCard,
                            contentDescription = null,
                            tint = if (isOnlineGroupActive) PaystackTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pay Now Online",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isOnlineGroupActive) PaystackTeal else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Saved Card • Acct • USSD",
                                fontSize = 9.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isArrivalGroupActive) SuccessGreen.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(
                        width = if (isArrivalGroupActive) 2.dp else 1.dp,
                        color = if (isArrivalGroupActive) SuccessGreen else if (!podEligible) Color(0xFFDC2626).copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .alpha(if (podEligible) 1f else 0.55f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            if (podEligible) {
                                onSelectPaymentGroup(CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL)
                            } else {
                                Toast.makeText(paystackContext, podEligibilityMsg, Toast.LENGTH_LONG).show()
                            }
                        }
                        .testTag("checkout_payment_group_arrival")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (podEligible) Icons.Default.LocalShipping else Icons.Default.Lock,
                            contentDescription = null,
                            tint = if (isArrivalGroupActive) SuccessGreen else if (!podEligible) Color(0xFFDC2626) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Payment on Arrival",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isArrivalGroupActive) SuccessGreen else if (!podEligible) Color(0xFFDC2626) else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (podEligible) "Pickup • Doorstep" else "Not eligible",
                                fontSize = 9.5.sp,
                                color = if (podEligible) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFFDC2626),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (isOnlineGroupActive) {
                // ==========================================================
                // INSTANT (PAY NOW ONLINE) — ONLY ONLINE BOXES VISIBLE
                // ==========================================================
                if (userWallet.balanceNaira > 0.0 || userWallet.lockedEscrowNaira > 0.0) {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (useWalletBalance) CyberCyan.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        ),
                        border = BorderStroke(1.dp, if (useWalletBalance) CyberCyan else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth().testTag("checkout_wallet_balance_card")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Shoppapp Wallet (${nairaFormat.format(userWallet.balanceNaira)} avail)", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = CyberCyan)
                                    if (useWalletBalance) {
                                        Text(
                                            text = "Applied: -${nairaFormat.format(walletCreditAppliedNow)} • Due: ${nairaFormat.format(remainingDueAfterWallet)}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SuccessGreen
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
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("checkout_pay_with_wallet_button")
                                ) {
                                    Text("1-Click Pay ${nairaFormat.format(grossPayableBeforeWallet)} with Wallet", fontWeight = FontWeight.Black, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "PAY NOW ONLINE • CHOOSE ONE OPTION",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = PaystackTeal,
                    modifier = Modifier.testTag("checkout_mode_a_section")
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = PaystackTeal.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, PaystackTeal.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("checkout_online_pin_handoff_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = PaystackTeal, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Pays & submits BOTH order and payment immediately via Paystack. At Pickup Station or Doorstep, only give your Order ID & 4-Digit PIN to Staff/Rider so they send the PIN back to Paystack to start the 1-hour Escrow countdown.",
                            fontSize = 10.sp,
                            lineHeight = 13.5.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // 3 RECTANGULAR BOXES ARRANGED SIDE BY SIDE (ONE-CLICK OPEN)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("checkout_online_boxes_row"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val savedSelected = selectedCashlessMode == CashlessPaymentMode.SAVED_CARD
                    val virtualSelected = selectedCashlessMode == CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT
                    val cardUssdSelected = selectedCashlessMode == CashlessPaymentMode.ONLINE_CARD_USSD

                    // (1) SAVED CARDS (1-CLICK PAYSTACK)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (savedSelected) AccentGold.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(
                            width = if (savedSelected) 2.dp else 1.dp,
                            color = if (savedSelected) AccentGold else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 84.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectCashlessMode(CashlessPaymentMode.SAVED_CARD) }
                            .testTag("checkout_online_box_saved_cards")
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.CreditCard,
                                contentDescription = "Saved Cards 1-Click Paystack",
                                tint = if (savedSelected) AccentGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Saved Cards",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                lineHeight = 12.sp,
                                color = if (savedSelected) AccentGold else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "1-Click Paystack",
                                fontSize = 9.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                lineHeight = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // (2) PAYSTACK ONE-TIME VIRTUAL ACCOUNT
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (virtualSelected) PaystackTeal.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(
                            width = if (virtualSelected) 2.dp else 1.dp,
                            color = if (virtualSelected) PaystackTeal else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 84.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectCashlessMode(CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT) }
                            .testTag("checkout_mode_a_virtual_account")
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalance,
                                contentDescription = "Paystack One-Time Virtual Account",
                                tint = if (virtualSelected) PaystackTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "One-Time Virtual Acct",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                lineHeight = 12.sp,
                                color = if (virtualSelected) PaystackTeal else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Paystack Transfer",
                                fontSize = 9.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                lineHeight = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // (3) PAYSTACK CARD / BANK / USSD
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (cardUssdSelected) CyberCyan.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(
                            width = if (cardUssdSelected) 2.dp else 1.dp,
                            color = if (cardUssdSelected) CyberCyan else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 84.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectCashlessMode(CashlessPaymentMode.ONLINE_CARD_USSD) }
                            .testTag("checkout_mode_a_card_ussd")
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhoneAndroid,
                                contentDescription = "Paystack Card Bank USSD",
                                tint = if (cardUssdSelected) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Card / Bank / USSD",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                lineHeight = 12.sp,
                                color = if (cardUssdSelected) CyberCyan else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Paystack Portal",
                                fontSize = 9.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                lineHeight = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // ONE-CLICK OPENED DETAILS FOR THE SELECTED PAY NOW ONLINE BOX
                when (selectedCashlessMode) {
                    CashlessPaymentMode.SAVED_CARD -> {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = AccentGold.copy(alpha = 0.08f)),
                            border = BorderStroke(1.2.dp, AccentGold.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth().testTag("checkout_saved_cards_section")
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "SAVED CARDS (1-CLICK PAYSTACK)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    color = AccentGold
                                )
                                if (savedPaymentCards.isEmpty()) {
                                    Text(
                                        text = "No saved card yet. Pay once with Paystack Card / Bank / USSD and toggle 'Save card token' to unlock 1-click Paystack checkout here.",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    savedPaymentCards.forEach { card ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("${card.cardBrand.uppercase()} •••• ${card.last4}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                if (card.bankName.isNotBlank()) {
                                                    Text(card.bankName, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                            Button(
                                                enabled = !isPlacingOrder,
                                                onClick = { onPayWithSavedCard(card) },
                                                colors = ButtonDefaults.buttonColors(containerColor = PaystackTeal, contentColor = PaystackNavy),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.heightIn(min = 48.dp).testTag("saved_card_one_click_${card.id}")
                                            ) {
                                                Text("Pay ${nairaFormat.format(remainingDueAfterWallet)}", fontSize = 11.sp, fontWeight = FontWeight.Black)
                                            }
                                            IconButton(
                                                onClick = { viewModel.deleteSavedPaymentCard(card.id) },
                                                modifier = Modifier.testTag("delete_saved_card_${card.id}")
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = "Remove saved card", tint = Color(0xFFDC2626), modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    CashlessPaymentMode.ONLINE_CARD_USSD -> {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = CyberCyan.copy(alpha = 0.08f)),
                            border = BorderStroke(1.2.dp, CyberCyan.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth().testTag("checkout_online_card_ussd_detail")
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "PAYSTACK CARD / BANK / USSD",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    color = CyberCyan
                                )
                                Text(
                                    text = "Visa • Mastercard • Verve • Bank Transfer • USSD via hosted 2FA Paystack Checkout.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Save card token via Paystack for 1-click checkout",
                                        fontSize = 11.sp,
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
                                    Text(
                                        text = "Auto-Split: Admin ${nairaFormat.format(paystackSplitPlan.shoppappTotalShareNaira)} • Partner ${nairaFormat.format(paystackSplitPlan.allocations.sumOf { it.partnerNetNaira })}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PaystackTeal,
                                        modifier = Modifier.testTag("paystack_split_breakdown_card")
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = PaystackTeal.copy(alpha = 0.08f)),
                            border = BorderStroke(1.2.dp, PaystackTeal.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth().testTag("checkout_online_virtual_acct_detail")
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "PAYSTACK ONE-TIME VIRTUAL ACCOUNT",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    color = PaystackTeal
                                )
                                Text(
                                    text = "Generates a single-use Paystack virtual NUBAN with exact amount lock & 1-hour inspection escrow.",
                                    fontSize = 11.sp,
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
                    }
                }
            } else {
                // =========================================================================
                // PAYMENT ON ARRIVAL (PICKUP STATION & DOORSTEP) — ONLY ARRIVAL BOXES VISIBLE
                // =========================================================================
                Text(
                    text = "PAYMENT ON ARRIVAL (PICKUP STATION & DOORSTEP)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = SuccessGreen,
                    modifier = Modifier.testTag("checkout_mode_b_section")
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (podEligible) SuccessGreen.copy(alpha = 0.09f) else Color(0xFFDC2626).copy(alpha = 0.09f),
                    border = BorderStroke(1.dp, if (podEligible) SuccessGreen.copy(alpha = 0.5f) else Color(0xFFDC2626).copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth().testTag("pay_on_arrival_eligibility_banner")
                ) {
                    Text(
                        text = podEligibilityMsg,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (podEligible) SuccessGreen else Color(0xFFDC2626),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                // 2 RECTANGULAR BOXES ARRANGED HORIZONTALLY SIDE BY SIDE
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("checkout_arrival_boxes_row"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val pickupSelected = selectedArrivalChannel == ArrivalPaymentChannel.PICKUP_STATION
                    val doorstepSelected = selectedArrivalChannel == ArrivalPaymentChannel.DOORSTEP_DELIVERY

                    // (1) PICKUP STATION
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (pickupSelected) CyberCyan.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(
                            width = if (pickupSelected) 2.dp else 1.dp,
                            color = if (pickupSelected) CyberCyan else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 90.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectArrivalChannel(ArrivalPaymentChannel.PICKUP_STATION) }
                            .testTag("checkout_arrival_box_pickup_station")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = "Pickup Station Payment on Arrival",
                                    tint = if (pickupSelected) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Pickup Station",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (pickupSelected) CyberCyan else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "(a) Paystack 1-Time Acct & QR/SMS Link",
                                fontSize = 9.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "(b) Saved Card unlocks on Order ID arrival",
                                fontSize = 9.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // (2) DOORSTEP DELIVERY PAYMENT
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            !isDoorstepZoneEligible -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
                            doorstepSelected -> SuccessGreen.copy(alpha = 0.14f)
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        border = BorderStroke(
                            width = if (doorstepSelected && isDoorstepZoneEligible) 2.dp else 1.dp,
                            color = when {
                                !isDoorstepZoneEligible -> Color(0xFFDC2626).copy(alpha = 0.35f)
                                doorstepSelected -> SuccessGreen
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 90.dp)
                            .alpha(if (isDoorstepZoneEligible) 1f else 0.55f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = isDoorstepZoneEligible) {
                                onSelectArrivalChannel(ArrivalPaymentChannel.DOORSTEP_DELIVERY)
                            }
                            .testTag("checkout_arrival_box_doorstep")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (isDoorstepZoneEligible) Icons.Default.LocalShipping else Icons.Default.Lock,
                                    contentDescription = if (isDoorstepZoneEligible) "Doorstep Delivery Payment on Arrival" else "Doorstep Delivery unavailable for this zone",
                                    tint = when {
                                        !isDoorstepZoneEligible -> Color(0xFFDC2626)
                                        doorstepSelected -> SuccessGreen
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Doorstep Delivery",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = when {
                                        !isDoorstepZoneEligible -> MaterialTheme.colorScheme.onSurfaceVariant
                                        doorstepSelected -> SuccessGreen
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                            if (isDoorstepZoneEligible) {
                                Text(
                                    text = "(a) Paystack 1-Time Acct & QR/SMS Link",
                                    fontSize = 9.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "(b) Saved Card unlocks on Order ID arrival",
                                    fontSize = 9.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Text(
                                    text = "Unavailable — zone not covered for Pay on Arrival",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFDC2626)
                                )
                            }
                        }
                    }
                }

                // ONE-CLICK OPENED SUB-OPTIONS (a) & (b) FOR SELECTED ARRIVAL BOX
                val isResumedOrderArrivalUnlocked = isResumingSubmittedOrder &&
                    activePendingOrder?.let { it.arrivalPaymentActivated && it.arrivalSavedCardUnlocked } == true
                val arrivalAccent = if (selectedArrivalChannel == ArrivalPaymentChannel.PICKUP_STATION) CyberCyan else SuccessGreen
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = arrivalAccent.copy(alpha = 0.08f)),
                    border = BorderStroke(1.2.dp, arrivalAccent.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth().testTag("checkout_arrival_selected_options_card")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "${selectedArrivalChannel.label.uppercase()} • PAYMENT OPTIONS",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = arrivalAccent
                        )
                        if (!isResumedOrderArrivalUnlocked) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFDC2626).copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, Color(0xFFDC2626).copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("checkout_arrival_all_methods_locked_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = "All payment methods locked", tint = Color(0xFFDC2626), modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "ALL PAYMENT METHODS LOCKED — ORDER ONLY. No money is charged now. All payment options stay locked until Pickup Station Staff or Doorstep Rider activates them using your Order ID.",
                                        fontSize = 10.sp,
                                        lineHeight = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFDC2626)
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (isResumedOrderArrivalUnlocked) {
                                "(a) Paystack One-Time Account & QR / SMS Link (ACTIVATED)"
                            } else {
                                "(a) Preferred Arrival Method — LOCKED UNTIL STAFF/RIDER ACTIVATION"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val acctSelected = selectedCashlessMode == CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT
                            val qrSelected = selectedCashlessMode == CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (acctSelected) SuccessGreen.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(if (acctSelected) 2.dp else 1.dp, if (acctSelected) SuccessGreen else MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSelectCashlessMode(CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT) }
                                    .testTag("checkout_mode_b_virtual_account")
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        if (!isResumedOrderArrivalUnlocked) {
                                            Icon(Icons.Default.Lock, contentDescription = "Locked until arrival", tint = Color(0xFFDC2626), modifier = Modifier.size(12.dp))
                                        }
                                        Text(
                                            text = "1-Time Paystack Acct",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Black,
                                            color = if (acctSelected) SuccessGreen else MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                    Text(
                                        text = if (isResumedOrderArrivalUnlocked) "Transfer digitally before inspection" else "LOCKED UNTIL ARRIVAL",
                                        fontSize = 8.5.sp,
                                        fontWeight = if (isResumedOrderArrivalUnlocked) FontWeight.Normal else FontWeight.Black,
                                        color = if (isResumedOrderArrivalUnlocked) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFFDC2626),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (qrSelected) AccentGold.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(if (qrSelected) 2.dp else 1.dp, if (qrSelected) AccentGold else MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSelectCashlessMode(CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK) }
                                    .testTag("checkout_mode_b_qr_link")
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        if (!isResumedOrderArrivalUnlocked) {
                                            Icon(Icons.Default.Lock, contentDescription = "Locked until arrival", tint = Color(0xFFDC2626), modifier = Modifier.size(12.dp))
                                        }
                                        Text(
                                            text = "QR / SMS Paystack Link",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Black,
                                            color = if (qrSelected) AccentGold else MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                    Text(
                                        text = if (isResumedOrderArrivalUnlocked) "Scan QR or tap SMS link on arrival" else "LOCKED UNTIL ARRIVAL",
                                        fontSize = 8.5.sp,
                                        fontWeight = if (isResumedOrderArrivalUnlocked) FontWeight.Normal else FontWeight.Black,
                                        color = if (isResumedOrderArrivalUnlocked) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFFDC2626),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        // (b) SAVED CARD (1-CLICK PAYSTACK) — LOCKED UNTIL ORDER ID ARRIVAL ACTIVATION
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isResumedOrderArrivalUnlocked) AccentGold.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(
                                1.dp,
                                if (isResumedOrderArrivalUnlocked) AccentGold.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("checkout_arrival_saved_card_fallback")
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isResumedOrderArrivalUnlocked) Icons.Default.CreditCard else Icons.Default.Lock,
                                        contentDescription = if (isResumedOrderArrivalUnlocked) "Saved Card Unlocked on Arrival" else "Saved Card Locked Until Arrival",
                                        tint = if (isResumedOrderArrivalUnlocked) AccentGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isResumedOrderArrivalUnlocked) {
                                            "(b) Saved Card (1-Click Paystack) — UNLOCKED FOR ARRIVAL ORDER ${activePendingOrder?.orderId.orEmpty()}"
                                        } else {
                                            "(b) Saved Card (1-Click Paystack) — LOCKED UNTIL ARRIVAL"
                                        },
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (isResumedOrderArrivalUnlocked) AccentGold else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = if (isResumedOrderArrivalUnlocked) {
                                        "Arrival payment activated via Order ID. You may complete payment with your Saved Card or Paystack 1-Time Account / QR-SMS Link."
                                    } else {
                                        "Payment on Arrival submits your ORDER ONLY (no money is deducted now). Saved Card 1-Click is disabled here and will only unlock when you arrive at ${selectedArrivalChannel.label} and staff, rider, or admin enters your Order ID to activate a fresh Paystack 1-Time Account & QR/SMS batch."
                                    },
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (savedPaymentCards.isNotEmpty()) {
                                    savedPaymentCards.forEach { card ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("${card.cardBrand.uppercase()} •••• ${card.last4}", fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                                                if (card.bankName.isNotBlank()) {
                                                    Text(card.bankName, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                            if (isResumedOrderArrivalUnlocked) {
                                                Button(
                                                    enabled = !isPlacingOrder,
                                                    onClick = { onPayWithSavedCard(card) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = PaystackTeal, contentColor = PaystackNavy),
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.heightIn(min = 48.dp).testTag("arrival_saved_card_unlocked_pay_${card.id}")
                                                ) {
                                                    Text("Pay ${nairaFormat.format(remainingDueAfterWallet)}", fontSize = 10.5.sp, fontWeight = FontWeight.Black)
                                                }
                                            } else {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = MaterialTheme.colorScheme.surface,
                                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                    modifier = Modifier.testTag("arrival_saved_card_locked_${card.id}")
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Icon(Icons.Default.Lock, contentDescription = "Locked until arrival", modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        Text("LOCKED UNTIL ARRIVAL", fontSize = 9.5.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ONE CONCISE ESCROW & WEBHOOK VERIFICATION CARD
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                border = BorderStroke(1.dp, PaystackTeal.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth().testTag("checkout_cashless_summary_card")
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "NO MANUAL RECEIPT UPLOAD REQUIRED",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = PaystackTeal
                        )
                        Text(
                            text = "${selectedCashlessMode.title} • Automated Paystack Webhook + 4-Digit OTP + 1-Hour Escrow Protection",
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // PRIMARY PAY CTA BUTTON
            val isSelectionAllowedForGroup = selectedCashlessMode.isAllowedForGroup(selectedPaymentGroup)
            val isDoorstepBlocked = selectedCashlessMode.isDoorstep && !podEligible
            val isSubmitBlocked = isPlacingOrder || isDoorstepBlocked || !isSelectionAllowedForGroup
            Button(
                onClick = {
                    if (!isSubmitBlocked) {
                        onSubmitOrder()
                    }
                },
                enabled = !isSubmitBlocked,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("send_orders_and_receipt_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isSubmitBlocked) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            ) {
                if (isPlacingOrder) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = when {
                            selectedCashlessMode.isDoorstep -> "RESERVING PAY-ON-ARRIVAL ORDER..."
                            selectedCashlessMode == CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT -> "GENERATING 1-TIME VIRTUAL ACCOUNT..."
                            else -> "REDIRECTING TO PAYSTACK..."
                        },
                        fontWeight = FontWeight.Black
                    )
                } else {
                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    val formattedTotal = nairaFormat.format(if (isResumingSubmittedOrder) effectivePayableTotal else (appliedBargainPrice ?: effectivePayableTotal))
                    Text(
                        text = if (isResumingSubmittedOrder && activePendingOrder != null) {
                            "Complete Order ${activePendingOrder.orderId} via ${selectedCashlessMode.title} ($formattedTotal)"
                        } else {
                            when (selectedCashlessMode) {
                                CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT ->
                                    "Submit Order Only — ${selectedArrivalChannel.label} 1-Time Acct (Locked • $formattedTotal)"
                                CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK ->
                                    "Submit Order Only — ${selectedArrivalChannel.label} QR / SMS Link (Locked • $formattedTotal)"
                                CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT ->
                                    "Get 1-Time Paystack Account & Pay $formattedTotal"
                                CashlessPaymentMode.ONLINE_CARD_USSD ->
                                    "Pay Card / Bank / USSD via Paystack ($formattedTotal)"
                                CashlessPaymentMode.SAVED_CARD ->
                                    "Pay with Saved Card (1-Click Paystack • $formattedTotal)"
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
        }

        Spacer(modifier = Modifier.height(20.dp))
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

