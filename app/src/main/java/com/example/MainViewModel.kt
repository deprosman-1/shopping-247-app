package com.example

import android.app.Application
import android.content.Context
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AdminBargainConfig
import com.example.data.model.AppUpdateManifest
import com.example.data.model.ArrivalPaymentChannel
import com.example.data.model.CartItem
import com.example.data.model.CashlessEscrowState
import com.example.data.model.CashlessPaymentMode
import com.example.data.model.CheckoutPaymentGroup
import com.example.data.model.CatalogBrowseMode
import com.example.data.model.CatalogSortOption
import com.example.data.model.CreditVerificationStatus
import com.example.data.model.Customer
import com.example.data.model.CustomerDeliveryInfo
import com.example.data.model.DeliveryOption
import com.example.data.model.DeliveryZoneOption
import com.example.data.model.EscrowAuditLogEntry
import com.example.data.model.EscrowLedgerEntry
import com.example.data.model.EscrowPayoutRecord
import com.example.data.model.EscrowStatus
import com.example.data.model.ForwardedReceiptLog
import com.example.data.model.HostingPeriodUnit
import com.example.data.model.LoyaltyAccount
import com.example.data.model.OfflineActionType
import com.example.data.model.OfflineQueuedAction
import com.example.data.model.Order
import com.example.data.model.OrderPickupBatch
import com.example.data.model.OrderStatus
import com.example.data.model.PartnerSubaccountRule
import com.example.data.model.PayOnArrivalEligibilityConfig
import com.example.data.model.PersistedCheckoutSnapshot
import com.example.data.model.SavedPaymentCard
import com.example.data.model.UserWallet
import com.example.data.model.WalletTransaction
import com.example.data.model.WalletTransactionType
import com.example.data.model.CheckoutPaymentOutcome
import com.example.data.model.CheckoutPaymentOutcomeState
import com.example.data.model.PartnerAgreementStatus
import com.example.data.model.PartnerEscrowDashboardSummary
import com.example.data.model.PartnerEscrowTransactionRow
import com.example.data.model.PartnerFolderTransaction
import com.example.data.model.PartnerMouActivationState
import com.example.data.model.PartnerMouActivationStatus
import com.example.data.model.PartnerOrderSplit
import com.example.data.model.PartnerOrganization
import com.example.data.model.PartnerProductSubmission
import com.example.data.model.PartnerSubmissionStatus
import com.example.data.model.PartnerTransactionType
import com.example.data.model.PartnershipChatMessage
import com.example.data.model.PartnershipInterestRequest
import com.example.data.model.PartnershipInterestStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PickupMilestoneStage
import com.example.data.model.PickupStation
import com.example.data.model.PickupStationPolicy
import com.example.data.model.PriceRangeFilter
import com.example.data.model.Product
import com.example.data.model.ProductColor
import com.example.data.model.ProductReview
import com.example.data.model.ProductSourcingOrigin
import com.example.data.model.PromoCoupon
import com.example.data.model.ReturnRefundRequest
import com.example.data.model.ReturnRefundStatus
import com.example.data.model.SavedAddress
import com.example.data.model.StatusUpdate
import com.example.data.model.StoreProfileConfig
import com.example.data.model.SubstitutedOrderItem
import com.example.data.model.SupabaseConfig
import com.example.data.model.SupportTicket
import com.example.data.model.SupportTicketStatus
import com.example.data.remote.CustomerOnlinePresence
import com.example.data.remote.LiveCallMessage
import com.example.data.remote.LiveCallMode
import com.example.data.remote.LiveCallPhase
import com.example.data.remote.LiveCallRequest
import com.example.data.remote.LiveCallSignalingClient
import com.example.data.remote.SupabasePushNotificationDto
import com.example.data.remote.LiveCallUiState
import com.example.data.repository.EcommerceRepository
import com.example.util.CatalogBackgroundSyncJobService
import com.example.util.DeliveryZoneHelper
import com.example.util.ExchangeRateService
import com.example.util.MerchantAppLauncher
import com.example.util.OfflineConnectivityManager
import com.example.util.PendingSharedReceipt
import com.example.util.PickupStationCountdownProcessor
import com.example.util.SharedReceiptHelper
import com.example.util.ShopNotificationHelper
import com.example.util.StoreCurrency
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import com.example.data.model.CartReservationLock
import com.example.data.model.CustomerEscrowSummaryRow
import com.example.data.model.CustomerEscrowTxSummary
import com.example.data.model.DailySalesAggregateReport
import com.example.data.model.DailySalesCustomerAggregate
import java.text.SimpleDateFormat
import java.util.Date
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID

enum class AppScreen {
    HOME,
    PRODUCT_DETAIL,
    CART,
    CHECKOUT,
    ORDERS,
    AUTH,
    WISHLIST,
    ADMIN_CONTROL_ROOM,
    PARTNER_PORTAL,
    STAFF_POS_TERMINAL,
    HELP_SUPPORT,
    LIVE_CALL,
    CATEGORIES
}

enum class ActiveWorkspace(val label: String) {
    CUSTOMER("Customer Store"),
    PARTNER("Partner Portal"),
    STAFF_POS("Staff / Rider POS"),
    ADMIN("Admin Control Room")
}

enum class CustomerAccountDestination {
    MENU,
    WELCOME_PROFILE,
    WALLET,
    INBOX,
    PRE_ORDER,
    ORDER_TRACKING,
    RATINGS_AND_REVIEWS,
    VOUCHERS,
    PARTNERSHIP,
    PARTNER_ESCROW_DASHBOARD,
    FOLLOW_STORE
}

typealias ForwardedReceiptLog = com.example.data.model.ForwardedReceiptLog

data class CustomerChatHistoryEntry(
    val id: String = UUID.randomUUID().toString().take(8),
    val roomId: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val senderName: String = "",
    val isFromAdmin: Boolean = false,
    val text: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

enum class OrderTrackingFilter(val label: String) {
    ALL("All"),
    ACTIVE("In Progress"),
    DELIVERED("Delivered"),
    CANCELLED("Cancelled")
}

data class OrderTrackingUiState(
    val query: String = "",
    val isLoading: Boolean = false,
    val isLiveSynced: Boolean = false,
    val lastSyncedAtMillis: Long = 0L,
    val statusBanner: String = "",
    val errorMessage: String? = null,
    val selectedFilter: OrderTrackingFilter = OrderTrackingFilter.ALL,
    val focusedOrderId: String? = null,
    val searchedOrders: List<Order> = emptyList(),
    val hasActiveSearch: Boolean = false
)

data class AdminPromoConfig(
    val isActive: Boolean = false,
    val discountPercent: Int = 10,
    val title: String = "Shoppapp Special Promo",
    val targetCategory: String? = null, // null indicates storewide across all categories
    val expiresAtMillis: Long = 0L
)

data class AdminLoyaltyOfferConfig(
    val isActive: Boolean = false,
    val title: String = "Shoppapp Regular Customer Loyalty Offer",
    val designatedCategory: String = "All", // "All" or ProductCategory.displayName
    val minPatronages: Int = 5,
    val windowDays: Int = 60,
    val minRecurrentCheckoutAmount: Double = 100_000.0,
    val rewardPerPatronage: Double = 500.0,
    val claimableTotalReward: Double = 2_500.0
)

data class CustomerLoyaltyOfferStatus(
    val config: AdminLoyaltyOfferConfig,
    val qualifyingPriorOrderIds: List<String>,
    val qualifyingPriorVisitsInWindow: Int,
    val earnedProgressAmount: Double,
    val remainingPatronagesToClaim: Int,
    val currentCartEligibleForVisit: Boolean,
    val categoryMatched: Boolean,
    val minAmountMet: Boolean,
    val isClaimBoxActivated: Boolean,
    val claimableAmount: Double,
    val statusHeadline: String,
    val statusDetail: String
)

data class FlatShippingFeeConfig(
    val amount: Double = 1500.0,
    val isActive: Boolean = false
)

enum class AdminAlertCategory(val label: String, val targetTab: Int) {
    ORDER("New Order", 2),
    LIVE_MESSAGE("Message", 11),
    PRE_ORDER("Pre-Order", 7),
    SUPPORT_TICKET("Support Msg", 10),
    RETURN_REQUEST("Return Req", 10),
    PRODUCT_REVIEW("Feedback", 10),
    PARTNERSHIP("Partner Msg", 9)
}

data class AdminHangingCustomerAlert(
    val alertKey: String,
    val customerName: String,
    val customerPhone: String = "",
    val category: AdminAlertCategory,
    val title: String,
    val messageBody: String,
    val referenceId: String,
    val createdAt: Long
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    val repository = EcommerceRepository(application, viewModelScope)
    val voiceManager = com.example.util.WelcomeVoiceManager(application)
    val paystackGateway = com.example.data.remote.PaystackGatewayService()
    private val adminPrefs = getApplication<Application>().getSharedPreferences("depros_admin_settings", Context.MODE_PRIVATE)
    private val _paystackCheckoutState = MutableStateFlow(com.example.data.remote.PaystackCheckoutUiState())
    val paystackCheckoutState: StateFlow<com.example.data.remote.PaystackCheckoutUiState> = _paystackCheckoutState.asStateFlow()

    private val _checkoutOneTimeAccount = MutableStateFlow<com.example.data.remote.PaystackOneTimeAccountResult?>(null)
    val checkoutOneTimeAccount: StateFlow<com.example.data.remote.PaystackOneTimeAccountResult?> = _checkoutOneTimeAccount.asStateFlow()

    private val _isGeneratingCheckoutOneTimeAccount = MutableStateFlow(false)
    val isGeneratingCheckoutOneTimeAccount: StateFlow<Boolean> = _isGeneratingCheckoutOneTimeAccount.asStateFlow()

    private val _checkoutOneTimeAccountError = MutableStateFlow<String?>(null)
    val checkoutOneTimeAccountError: StateFlow<String?> = _checkoutOneTimeAccountError.asStateFlow()

    fun clearCheckoutOneTimeAccount() {
        _checkoutOneTimeAccount.value = null
        _checkoutOneTimeAccountError.value = null
    }

    private val _checkoutSessionNonce = MutableStateFlow(0L)
    val checkoutSessionNonce: StateFlow<Long> = _checkoutSessionNonce.asStateFlow()

    private val confirmedCreditNotifiedOrderIds = java.util.Collections.synchronizedSet(mutableSetOf<String>())
    private val overriddenCancelOrderIds = java.util.Collections.synchronizedSet(mutableSetOf<String>())
    private val lastPaystackReconcileMs = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val creditedPartnerOrderKeys: MutableSet<String> by lazy {
        java.util.Collections.synchronizedSet(
            (adminPrefs.getStringSet("credited_partner_order_keys", emptySet()) ?: emptySet()).toMutableSet()
        )
    }

    private fun markPartnerOrderKeyCredited(orderId: String, partnerId: String): Boolean {
        if (orderId.isBlank() || partnerId.isBlank()) return false
        val key = "$orderId::$partnerId"
        val added = creditedPartnerOrderKeys.add(key)
        if (added) {
            adminPrefs.edit().putStringSet("credited_partner_order_keys", creditedPartnerOrderKeys.toSet()).apply()
        }
        return added
    }

    fun playWelcomeAudio() {
        voiceManager.speakAppWelcome()
    }

    fun playSignInAudio(customerName: String) {
        voiceManager.speakCustomerSignIn(customerName)
    }

    // Eye Care Protection & App Brightness Dimmer State (Persisted per device)
    private val _eyeCareEnabled = MutableStateFlow(adminPrefs.getBoolean("eye_care_enabled", false))
    val eyeCareEnabled: StateFlow<Boolean> = _eyeCareEnabled.asStateFlow()

    private val _eyeCareBrightness = MutableStateFlow(
        adminPrefs.getFloat("eye_care_brightness", 0.90f).coerceIn(0.25f, 1.0f)
    )
    val eyeCareBrightness: StateFlow<Float> = _eyeCareBrightness.asStateFlow()

    fun toggleEyeCare(enabled: Boolean = !_eyeCareEnabled.value) {
        _eyeCareEnabled.value = enabled
        adminPrefs.edit().putBoolean("eye_care_enabled", enabled).apply()
        if (enabled && _eyeCareBrightness.value >= 0.98f) {
            setEyeCareBrightness(0.75f)
        }
    }

    fun setEyeCareBrightness(brightness: Float) {
        val clamped = brightness.coerceIn(0.25f, 1.0f)
        _eyeCareBrightness.value = clamped
        adminPrefs.edit().putFloat("eye_care_brightness", clamped).apply()
    }

    // Auto USD -> NGN Live Exchange Rate (Persisted + Live HTTPS refresh via ExchangeRateService)
    private val _usdToNgnRate = MutableStateFlow(
        adminPrefs.getFloat("usd_to_ngn_rate", 1550.0f).toDouble().coerceAtLeast(100.0)
    )
    val usdToNgnRate: StateFlow<Double> = _usdToNgnRate.asStateFlow()

    private val _usdRateLastUpdated = MutableStateFlow(adminPrefs.getLong("usd_rate_updated_at", 0L))
    val usdRateLastUpdated: StateFlow<Long> = _usdRateLastUpdated.asStateFlow()

    private val _usdRateSource = MutableStateFlow(
        adminPrefs.getString("usd_rate_source", "Cached Market Rate") ?: "Cached Market Rate"
    )
    val usdRateSource: StateFlow<String> = _usdRateSource.asStateFlow()

    private val _selectedCurrency = MutableStateFlow(
        StoreCurrency.fromCode(adminPrefs.getString("selected_store_currency", StoreCurrency.NGN.code))
    )
    val selectedCurrency: StateFlow<StoreCurrency> = _selectedCurrency.asStateFlow()

    private val _gbpPerUsd = MutableStateFlow(
        adminPrefs.getFloat("fx_gbp_per_usd", 0.79f).toDouble().coerceAtLeast(0.1)
    )
    private val _eurPerUsd = MutableStateFlow(
        adminPrefs.getFloat("fx_eur_per_usd", 0.92f).toDouble().coerceAtLeast(0.1)
    )
    private val _cadPerUsd = MutableStateFlow(
        adminPrefs.getFloat("fx_cad_per_usd", 1.38f).toDouble().coerceAtLeast(0.1)
    )

    fun selectCurrency(currency: StoreCurrency) {
        _selectedCurrency.value = currency
        adminPrefs.edit().putString("selected_store_currency", currency.code).apply()
        if (currency != StoreCurrency.NGN) {
            refreshUsdToNgnRateIfStale()
        }
    }

    fun formatDisplayPrice(nairaAmount: Double, currencyOverride: StoreCurrency? = null): String {
        val target = currencyOverride ?: _selectedCurrency.value
        return ExchangeRateService.formatAmountInCurrency(
            nairaAmount = nairaAmount,
            targetCurrency = target,
            ngnPerUsd = _usdToNgnRate.value,
            gbpPerUsd = _gbpPerUsd.value,
            eurPerUsd = _eurPerUsd.value,
            cadPerUsd = _cadPerUsd.value
        )
    }

    private val _isFetchingUsdRate = MutableStateFlow(false)
    val isFetchingUsdRate: StateFlow<Boolean> = _isFetchingUsdRate.asStateFlow()

    fun refreshUsdToNgnRate(onResult: ((Boolean, String) -> Unit)? = null) {
        if (_isFetchingUsdRate.value) return
        _isFetchingUsdRate.value = true
        viewModelScope.launch(Dispatchers.IO) {
            val snapshot = ExchangeRateService.fetchLiveUsdToNgnRate()
            withContext(Dispatchers.Main) {
                _isFetchingUsdRate.value = false
                if (snapshot != null) {
                    val roundedRate = kotlin.math.round(snapshot.rateNgnPerUsd * 100.0) / 100.0
                    _usdToNgnRate.value = roundedRate
                    _gbpPerUsd.value = snapshot.gbpPerUsd
                    _eurPerUsd.value = snapshot.eurPerUsd
                    _cadPerUsd.value = snapshot.cadPerUsd
                    _usdRateLastUpdated.value = snapshot.fetchedAtMillis
                    _usdRateSource.value = snapshot.source
                    adminPrefs.edit()
                        .putFloat("usd_to_ngn_rate", roundedRate.toFloat())
                        .putFloat("fx_gbp_per_usd", snapshot.gbpPerUsd.toFloat())
                        .putFloat("fx_eur_per_usd", snapshot.eurPerUsd.toFloat())
                        .putFloat("fx_cad_per_usd", snapshot.cadPerUsd.toFloat())
                        .putLong("usd_rate_updated_at", snapshot.fetchedAtMillis)
                        .putString("usd_rate_source", snapshot.source)
                        .apply()
                    onResult?.invoke(true, "Live FX updated: $1 = ₦${String.format(Locale.US, "%,.2f", roundedRate)}")
                } else {
                    onResult?.invoke(false, "Offline or FX unreachable — retaining cached $1 = ₦${String.format(Locale.US, "%,.2f", _usdToNgnRate.value)}")
                }
            }
        }
    }

    fun refreshUsdToNgnRateIfStale(maxAgeMillis: Long = 5 * 60 * 1000L) {
        val age = System.currentTimeMillis() - _usdRateLastUpdated.value
        if (_usdRateLastUpdated.value == 0L || age >= maxAgeMillis) {
            refreshUsdToNgnRate()
        }
    }

    fun setManualUsdToNgnRate(rate: Double) {
        if (rate < 100.0 || rate > 100_000.0) return
        val now = System.currentTimeMillis()
        _usdToNgnRate.value = rate
        _usdRateLastUpdated.value = now
        _usdRateSource.value = "Admin Custom Rate"
        adminPrefs.edit()
            .putFloat("usd_to_ngn_rate", rate.toFloat())
            .putLong("usd_rate_updated_at", now)
            .putString("usd_rate_source", "Admin Custom Rate")
            .apply()
    }

    // Current Screen Navigation
    private val _currentScreen = MutableStateFlow(AppScreen.HOME)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _activeWorkspace = MutableStateFlow(ActiveWorkspace.CUSTOMER)
    val activeWorkspace: StateFlow<ActiveWorkspace> = _activeWorkspace.asStateFlow()

    private fun resolveWorkspaceForScreen(screen: AppScreen): ActiveWorkspace = when (screen) {
        AppScreen.ADMIN_CONTROL_ROOM -> ActiveWorkspace.ADMIN
        AppScreen.PARTNER_PORTAL -> ActiveWorkspace.PARTNER
        AppScreen.STAFF_POS_TERMINAL -> ActiveWorkspace.STAFF_POS
        else -> ActiveWorkspace.CUSTOMER
    }

    fun switchWorkspace(workspace: ActiveWorkspace) {
        _activeWorkspace.value = workspace
        when (workspace) {
            ActiveWorkspace.CUSTOMER -> navigateToHome()
            ActiveWorkspace.PARTNER -> navigateTo(AppScreen.PARTNER_PORTAL)
            ActiveWorkspace.STAFF_POS -> navigateTo(AppScreen.STAFF_POS_TERMINAL)
            ActiveWorkspace.ADMIN -> openAdminControlRoom(_adminSelectedTab.value)
        }
    }

    // Screen back stack
    private val screenStack = mutableListOf<AppScreen>()

    // Current logged-in Customer
    private val _currentCustomer = MutableStateFlow<Customer?>(null)
    val currentCustomer: StateFlow<Customer?> = _currentCustomer.asStateFlow()

    // Direct OPay / Moniepoint / Banking App Shared Invoice Receipt
    private val _pendingSharedReceipt = MutableStateFlow<PendingSharedReceipt?>(null)
    val pendingSharedReceipt: StateFlow<PendingSharedReceipt?> = _pendingSharedReceipt.asStateFlow()
    private var lastCapturedClipboardFingerprint: String = ""

    // Products & Filtering
    val allProducts: StateFlow<List<Product>> = repository.allProducts
        .map { list -> list.distinctBy { it.id } }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOption = MutableStateFlow(CatalogSortOption.FEATURED)
    val sortOption: StateFlow<CatalogSortOption> = _sortOption.asStateFlow()

    private val _priceRangeFilter = MutableStateFlow(PriceRangeFilter.ALL)
    val priceRangeFilter: StateFlow<PriceRangeFilter> = _priceRangeFilter.asStateFlow()

    private val _inStockOnly = MutableStateFlow(false)
    val inStockOnly: StateFlow<Boolean> = _inStockOnly.asStateFlow()

    private val _selectedBrandFilter = MutableStateFlow<String?>(null)
    val selectedBrandFilter: StateFlow<String?> = _selectedBrandFilter.asStateFlow()

    private val _minRatingFilter = MutableStateFlow(0.0)
    val minRatingFilter: StateFlow<Double> = _minRatingFilter.asStateFlow()

    fun setMinRatingFilter(minStars: Double) {
        _minRatingFilter.value = if (_minRatingFilter.value == minStars) 0.0 else minStars
    }

    private fun fuzzyTokenMatch(query: String, vararg fields: String): Boolean {
        val tokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return true
        val haystackWords = fields
            .flatMap { it.lowercase().split(Regex("[^a-z0-9]+")) }
            .filter { it.isNotBlank() }
        val combined = fields.joinToString(" ").lowercase()
        return tokens.all { token ->
            if (combined.contains(token)) return@all true
            if (token.length < 3) return@all false
            haystackWords.any { word ->
                if (kotlin.math.abs(word.length - token.length) > 1) return@any false
                var diffs = 0
                val minLen = minOf(word.length, token.length)
                for (idx in 0 until minLen) {
                    if (word[idx] != token[idx]) diffs++
                    if (diffs > 1) break
                }
                diffs + kotlin.math.abs(word.length - token.length) <= 1
            }
        }
    }

    private val _recentlyViewedProductIds = MutableStateFlow(
        adminPrefs.getString("recently_viewed_product_ids", "")
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?.distinct()
            .orEmpty()
    )

    val recentlyViewedProducts: StateFlow<List<Product>> = combine(allProducts, _recentlyViewedProductIds) { products, ids ->
        ids.distinct().mapNotNull { id -> products.find { it.id == id } }
    }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val availableBrandFilters: StateFlow<List<String>> = combine(allProducts, _selectedCategory) { products, cat ->
        products
            .filter { cat == null || it.category.equals(cat, ignoreCase = true) }
            .map { it.brand.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
            .take(16)
    }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val baseFilteredFlow = combine(
        allProducts,
        _selectedCategory,
        _searchQuery,
        _sortOption,
        _priceRangeFilter
    ) { products, cat, query, sortOpt, priceFilter ->
        Triple(products, Triple(cat, query, sortOpt), priceFilter)
    }

    val filteredProducts: StateFlow<List<Product>> = combine(
        baseFilteredFlow,
        _inStockOnly,
        _selectedBrandFilter,
        _minRatingFilter
    ) { base, inStock, brandFilter, minRating ->
        val products = base.first
        val (cat, query, sortOpt) = base.second
        val priceFilter = base.third
        val filtered = products.filter { product ->
            val matchesCategory = cat == null || product.category.equals(cat, ignoreCase = true)
            val matchesQuery = query.isBlank() ||
                fuzzyTokenMatch(query, product.title, product.brand, product.category, product.description)
            val matchesStock = !inStock || product.stockQuantity > 0
            val matchesBrand = brandFilter == null || product.brand.equals(brandFilter, ignoreCase = true) ||
                product.availableBrands.any { it.equals(brandFilter, ignoreCase = true) }
            val matchesRating = minRating <= 0.0 || product.rating >= minRating
            val effectiveDisc = getEffectiveDiscountPercent(product.category).let {
                if (it > 0) it else product.discountPercent
            }
            val effPrice = product.basePrice * (1.0 - (effectiveDisc / 100.0))
            val matchesMin = priceFilter.minPrice == null || effPrice >= priceFilter.minPrice
            val matchesMax = priceFilter.maxPrice == null || effPrice <= priceFilter.maxPrice
            matchesCategory && matchesQuery && matchesStock && matchesBrand && matchesRating && matchesMin && matchesMax
        }
        when (sortOpt) {
            CatalogSortOption.FEATURED -> filtered
            CatalogSortOption.NEWEST -> filtered.sortedByDescending { it.createdAt }
            CatalogSortOption.PRICE_LOW_HIGH -> filtered.sortedBy { p ->
                val d = getEffectiveDiscountPercent(p.category).let { if (it > 0) it else p.discountPercent }
                p.basePrice * (1.0 - (d / 100.0))
            }
            CatalogSortOption.PRICE_HIGH_LOW -> filtered.sortedByDescending { p ->
                val d = getEffectiveDiscountPercent(p.category).let { if (it > 0) it else p.discountPercent }
                p.basePrice * (1.0 - (d / 100.0))
            }
            CatalogSortOption.TOP_RATED -> filtered.sortedByDescending { it.rating }
            CatalogSortOption.ON_PROMO -> filtered.sortedByDescending { p ->
                val d = getEffectiveDiscountPercent(p.category).let { if (it > 0) it else p.discountPercent }
                d
            }
        }.distinctBy { it.id }
    }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Selected Product for single-click full view
    private val _selectedProduct = MutableStateFlow<Product?>(null)
    val selectedProduct: StateFlow<Product?> = _selectedProduct.asStateFlow()

    // Product detail configured variants
    private val _detailBrand = MutableStateFlow("")
    val detailBrand: StateFlow<String> = _detailBrand.asStateFlow()

    private val _detailSize = MutableStateFlow("")
    val detailSize: StateFlow<String> = _detailSize.asStateFlow()

    private val _detailColor = MutableStateFlow(ProductColor("Default", "#1E40AF"))
    val detailColor: StateFlow<ProductColor> = _detailColor.asStateFlow()

    // Durable Cart Persistence (survives OPay/Moniepoint/PalmPay app switches & ACTION_SEND cold-start)
    private fun loadPersistedCartItems(): List<CartItem> {
        val raw = adminPrefs.getString("persisted_cart_items_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val pObj = obj.optJSONObject("product") ?: return@mapNotNull null
                val colors = mutableListOf<ProductColor>()
                val colArr = pObj.optJSONArray("availableColors")
                if (colArr != null) {
                    for (ci in 0 until colArr.length()) {
                        val co = colArr.optJSONObject(ci) ?: continue
                        colors.add(ProductColor(co.optString("name", "Default"), co.optString("hex", co.optString("hexColor", "#1E40AF"))))
                    }
                }
                val product = Product(
                    id = pObj.optString("id", ""),
                    title = pObj.optString("title", "Shoppapp Product"),
                    category = pObj.optString("category", "General"),
                    brand = pObj.optString("brand", "Shoppapp"),
                    availableBrands = pObj.optString("availableBrands", "").split(",").map { it.trim() }.filter { it.isNotBlank() },
                    availableSizes = pObj.optString("availableSizes", "Standard").split(",").map { it.trim() }.filter { it.isNotBlank() },
                    availableColors = colors,
                    basePrice = pObj.optDouble("basePrice", 0.0),
                    costPrice = pObj.optDouble("costPrice", -1.0),
                    discountPercent = pObj.optInt("discountPercent", 0),
                    stockQuantity = pObj.optInt("stockQuantity", 10).coerceAtLeast(1),
                    imageUrl = pObj.optString("imageUrl", ""),
                    description = pObj.optString("description", ""),
                    partnerId = pObj.optString("partnerId", ""),
                    partnerName = pObj.optString("partnerName", ""),
                    partnerCommissionPercent = pObj.optDouble("partnerCommissionPercent", 0.0),
                    partnerBatchId = pObj.optString("partnerBatchId", ""),
                    isCatalogLocked = pObj.optBoolean("isCatalogLocked", false)
                )
                if (product.id.isBlank()) return@mapNotNull null
                val selColorObj = obj.optJSONObject("selectedColor")
                CartItem(
                    cartItemId = obj.optString("cartItemId", UUID.randomUUID().toString()),
                    product = product,
                    selectedBrand = obj.optString("selectedBrand", product.brand),
                    selectedSize = obj.optString("selectedSize", "Standard"),
                    selectedColor = ProductColor(
                        name = selColorObj?.optString("name", "Default") ?: "Default",
                        hex = selColorObj?.optString("hex", selColorObj.optString("hexColor", "#1E40AF")) ?: "#1E40AF"
                    ),
                    unitPrice = obj.optDouble("unitPrice", product.basePrice),
                    originalPrice = obj.optDouble("originalPrice", product.basePrice),
                    isBargained = obj.optBoolean("isBargained", false),
                    bargainNote = obj.optString("bargainNote", ""),
                    quantity = obj.optInt("quantity", 1).coerceAtLeast(1)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistCartItems(items: List<CartItem>) {
        if (items.isEmpty()) {
            adminPrefs.edit().remove("persisted_cart_items_json").apply()
            return
        }
        val arr = JSONArray()
        items.forEach { item ->
            val pObj = JSONObject().apply {
                put("id", item.product.id)
                put("title", item.product.title)
                put("category", item.product.category)
                put("brand", item.product.brand)
                put("availableBrands", item.product.availableBrands.joinToString(","))
                put("availableSizes", item.product.availableSizes.joinToString(","))
                val cArr = JSONArray()
                item.product.availableColors.forEach { c ->
                    cArr.put(JSONObject().apply {
                        put("name", c.name)
                        put("hex", c.hex)
                    })
                }
                put("availableColors", cArr)
                put("basePrice", item.product.basePrice)
                put("discountPercent", item.product.discountPercent)
                put("stockQuantity", item.product.stockQuantity)
                put("imageUrl", item.product.imageUrl)
                put("description", item.product.description)
                put("costPrice", item.product.costPrice)
                put("partnerId", item.product.partnerId)
                put("partnerName", item.product.partnerName)
                put("partnerCommissionPercent", item.product.partnerCommissionPercent)
                put("partnerBatchId", item.product.partnerBatchId)
                put("isCatalogLocked", item.product.isCatalogLocked)
            }
            arr.put(JSONObject().apply {
                put("cartItemId", item.cartItemId)
                put("product", pObj)
                put("selectedBrand", item.selectedBrand)
                put("selectedSize", item.selectedSize)
                put("selectedColor", JSONObject().apply {
                    put("name", item.selectedColor.name)
                    put("hex", item.selectedColor.hex)
                })
                put("unitPrice", item.unitPrice)
                put("originalPrice", item.originalPrice)
                put("isBargained", item.isBargained)
                put("bargainNote", item.bargainNote)
                put("quantity", item.quantity)
            })
        }
        adminPrefs.edit().putString("persisted_cart_items_json", arr.toString()).apply()
    }

    // Cart State (hydrated synchronously from persisted storage so returning from bank apps never shows 0 items)
    private val _cartItems = MutableStateFlow(loadPersistedCartItems())
    val cartItems: StateFlow<List<CartItem>> = _cartItems.asStateFlow()

    fun reloadPersistedCartIfEmpty(): List<CartItem> {
        if (_cartItems.value.isNotEmpty()) return _cartItems.value
        val restored = loadPersistedCartItems()
        if (restored.isNotEmpty()) {
            _cartItems.value = restored
        }
        return restored
    }

    val cartTotalCount: StateFlow<Int> = combine(_cartItems) { items ->
        items.first().sumOf { it.quantity }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, _cartItems.value.sumOf { it.quantity })

    val cartSubtotal: StateFlow<Double> = combine(_cartItems) { items ->
        items.first().sumOf { it.unitPrice * it.quantity }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, _cartItems.value.sumOf { it.unitPrice * it.quantity })

    // Active Checkout Snapshot Persistence (survives OPay/Moniepoint/PalmPay & Share->Shoppapp trips)
    private fun loadPersistedCheckoutSnapshot(): PersistedCheckoutSnapshot {
        val raw = adminPrefs.getString("checkout_snapshot_json", null) ?: return PersistedCheckoutSnapshot()
        return try {
            val obj = JSONObject(raw)
            PersistedCheckoutSnapshot(
                stepName = obj.optString("stepName", ""),
                paymentMethodName = obj.optString("paymentMethodName", PaymentMethod.PAYSTACK.name),
                paymentReference = obj.optString("paymentReference", ""),
                senderName = obj.optString("senderName", ""),
                pendingOrderId = obj.optString("pendingOrderId", ""),
                isSubmissionFailedOrInterrupted = obj.optBoolean("isSubmissionFailedOrInterrupted", false),
                deliveryConditionId = obj.optString("deliveryConditionId", ""),
                deliveryZoneId = obj.optString("deliveryZoneId", ""),
                receiptUri = obj.optString("receiptUri", ""),
                useWalletBalance = obj.optBoolean("useWalletBalance", false),
                walletAppliedNaira = obj.optDouble("walletAppliedNaira", 0.0),
                selectedSavedCardId = obj.optString("selectedSavedCardId", ""),
                saveCardForFuture = obj.optBoolean("saveCardForFuture", true),
                updatedAtMillis = obj.optLong("updatedAtMillis", 0L)
            )
        } catch (_: Exception) {
            PersistedCheckoutSnapshot()
        }
    }

    private fun persistCheckoutSnapshot(snapshot: PersistedCheckoutSnapshot) {
        val obj = JSONObject().apply {
            put("stepName", snapshot.stepName)
            put("paymentMethodName", snapshot.paymentMethodName)
            put("paymentReference", snapshot.paymentReference)
            put("senderName", snapshot.senderName)
            put("pendingOrderId", snapshot.pendingOrderId)
            put("isSubmissionFailedOrInterrupted", snapshot.isSubmissionFailedOrInterrupted)
            put("deliveryConditionId", snapshot.deliveryConditionId)
            put("deliveryZoneId", snapshot.deliveryZoneId)
            put("receiptUri", snapshot.receiptUri)
            put("useWalletBalance", snapshot.useWalletBalance)
            put("walletAppliedNaira", snapshot.walletAppliedNaira)
            put("selectedSavedCardId", snapshot.selectedSavedCardId)
            put("saveCardForFuture", snapshot.saveCardForFuture)
            put("updatedAtMillis", snapshot.updatedAtMillis)
        }
        adminPrefs.edit().putString("checkout_snapshot_json", obj.toString()).apply()
    }

    private val _checkoutSnapshot = MutableStateFlow(loadPersistedCheckoutSnapshot())
    val checkoutSnapshot: StateFlow<PersistedCheckoutSnapshot> = _checkoutSnapshot.asStateFlow()

    fun updateCheckoutSnapshot(transform: (PersistedCheckoutSnapshot) -> PersistedCheckoutSnapshot) {
        val updated = transform(_checkoutSnapshot.value).copy(updatedAtMillis = System.currentTimeMillis())
        _checkoutSnapshot.value = updated
        persistCheckoutSnapshot(updated)
    }

    fun clearCheckoutSnapshot() {
        val blank = PersistedCheckoutSnapshot()
        _checkoutSnapshot.value = blank
        adminPrefs.edit().remove("checkout_snapshot_json").apply()
    }

    // Per-Order Shoppapp Credit-Alert Verification States (Persisted locally & overlaid on Room orders)
    private fun loadOrderCreditStates(): Map<String, Pair<Boolean, CreditVerificationStatus>> {
        val raw = adminPrefs.getString("order_credit_states_json", null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, Pair<Boolean, CreditVerificationStatus>>()
            obj.keys().forEach { ordId ->
                val item = obj.optJSONObject(ordId) ?: return@forEach
                val confirmed = item.optBoolean("confirmed", false)
                val statusName = item.optString("status", CreditVerificationStatus.PENDING_CREDIT.name)
                val status = CreditVerificationStatus.entries.firstOrNull { it.name == statusName }
                    ?: if (confirmed) CreditVerificationStatus.CONFIRMED_CREDITED else CreditVerificationStatus.PENDING_CREDIT
                result[ordId] = confirmed to status
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun persistOrderCreditStates(map: Map<String, Pair<Boolean, CreditVerificationStatus>>) {
        val root = JSONObject()
        map.forEach { (ordId, state) ->
            root.put(ordId, JSONObject().apply {
                put("confirmed", state.first)
                put("status", state.second.name)
            })
        }
        adminPrefs.edit().putString("order_credit_states_json", root.toString()).apply()
    }

    private val _orderCreditStates = MutableStateFlow(loadOrderCreditStates())

    private fun setOrderCreditState(
        orderId: String,
        confirmed: Boolean,
        status: CreditVerificationStatus
    ) {
        val updated = _orderCreditStates.value.toMutableMap()
        updated[orderId] = confirmed to status
        _orderCreditStates.value = updated
        persistOrderCreditStates(updated)
    }

    // Durable Escrow, Wallet, OTP, Virtual Account & Dispute States (100% Cashless JumiaPay Architecture)
    private data class OrderEscrowMeta(
        val escrowStatus: EscrowStatus = EscrowStatus.NONE,
        val escrowAmount: Double = 0.0,
        val escrowReleaseAt: Long = 0L,
        val buyerConfirmedDeliveryAt: Long = 0L,
        val walletAmountUsed: Double = 0.0,
        val savedCardLast4: String = "",
        val cashlessState: CashlessEscrowState = CashlessEscrowState.UNPAID,
        val cashlessPaymentMode: CashlessPaymentMode = CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT,
        val virtualAccountNumber: String = "",
        val virtualBankName: String = "",
        val virtualAccountName: String = "",
        val virtualAccountExpiresAtMs: Long = 0L,
        val doorstepQrPayload: String = "",
        val doorstepPaymentUrl: String = "",
        val deliveryOtpHash: String = "",
        val customerDeliveryOtpPlain: String = "",
        val deliveredAtMs: Long = 0L,
        val escrowExpiresAtMs: Long = 0L,
        val otpVerifiedAtMs: Long = 0L,
        val otpGpsCoords: String = "",
        val disputeFlag: Boolean = false,
        val disputeCategory: String = "",
        val disputeReason: String = "",
        val disputePhotoUri: String = "",
        val partnerSplits: List<PartnerOrderSplit> = emptyList(),
        val chosenPaymentGroup: String = "",
        val chosenDeliveryChannel: String = "",
        val arrivalPaymentActivated: Boolean = false,
        val arrivalSavedCardUnlocked: Boolean = false,
        val arrivalActivationBatchCount: Int = 0,
        val arrivalActivatedByRole: String = "",
        val arrivalActivatedAtMs: Long = 0L
    )

    private fun loadOrderEscrowMetaMap(): Map<String, OrderEscrowMeta> {
        val raw = adminPrefs.getString("order_escrow_meta_json", null) ?: return emptyMap()
        return try {
            val root = JSONObject(raw)
            val out = mutableMapOf<String, OrderEscrowMeta>()
            root.keys().forEach { ordId ->
                val o = root.optJSONObject(ordId) ?: return@forEach
                val st = EscrowStatus.entries.firstOrNull { it.name == o.optString("escrowStatus", "NONE") }
                    ?: EscrowStatus.NONE
                val cState = CashlessEscrowState.fromDb(o.optString("cashlessState", "UNPAID"))
                val cMode = CashlessPaymentMode.entries.firstOrNull {
                    it.name == o.optString("cashlessPaymentMode", "ONLINE_ONE_TIME_ACCOUNT")
                } ?: CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT
                out[ordId] = OrderEscrowMeta(
                    escrowStatus = st,
                    escrowAmount = o.optDouble("escrowAmount", 0.0),
                    escrowReleaseAt = o.optLong("escrowReleaseAt", 0L),
                    buyerConfirmedDeliveryAt = o.optLong("buyerConfirmedDeliveryAt", 0L),
                    walletAmountUsed = o.optDouble("walletAmountUsed", 0.0),
                    savedCardLast4 = o.optString("savedCardLast4", ""),
                    cashlessState = cState,
                    cashlessPaymentMode = cMode,
                    virtualAccountNumber = o.optString("virtualAccountNumber", ""),
                    virtualBankName = o.optString("virtualBankName", ""),
                    virtualAccountName = o.optString("virtualAccountName", ""),
                    virtualAccountExpiresAtMs = o.optLong("virtualAccountExpiresAtMs", 0L),
                    doorstepQrPayload = o.optString("doorstepQrPayload", ""),
                    doorstepPaymentUrl = o.optString("doorstepPaymentUrl", ""),
                    deliveryOtpHash = o.optString("deliveryOtpHash", ""),
                    customerDeliveryOtpPlain = o.optString("customerDeliveryOtpPlain", ""),
                    deliveredAtMs = o.optLong("deliveredAtMs", 0L),
                    escrowExpiresAtMs = o.optLong("escrowExpiresAtMs", 0L),
                    otpVerifiedAtMs = o.optLong("otpVerifiedAtMs", 0L),
                    otpGpsCoords = o.optString("otpGpsCoords", ""),
                    disputeFlag = o.optBoolean("disputeFlag", false),
                    disputeCategory = o.optString("disputeCategory", ""),
                    disputeReason = o.optString("disputeReason", ""),
                    disputePhotoUri = o.optString("disputePhotoUri", ""),
                    partnerSplits = PartnerOrderSplit.listFromJsonString(o.optString("partnerSplitsJson", "")),
                    chosenPaymentGroup = o.optString("chosenPaymentGroup", ""),
                    chosenDeliveryChannel = o.optString("chosenDeliveryChannel", ""),
                    arrivalPaymentActivated = o.optBoolean("arrivalPaymentActivated", false),
                    arrivalSavedCardUnlocked = o.optBoolean("arrivalSavedCardUnlocked", false),
                    arrivalActivationBatchCount = o.optInt("arrivalActivationBatchCount", 0),
                    arrivalActivatedByRole = o.optString("arrivalActivatedByRole", ""),
                    arrivalActivatedAtMs = o.optLong("arrivalActivatedAtMs", 0L)
                )
            }
            out
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun persistOrderEscrowMetaMap(map: Map<String, OrderEscrowMeta>) {
        val root = JSONObject()
        map.forEach { (ordId, m) ->
            root.put(ordId, JSONObject().apply {
                put("escrowStatus", m.escrowStatus.name)
                put("escrowAmount", m.escrowAmount)
                put("escrowReleaseAt", m.escrowReleaseAt)
                put("buyerConfirmedDeliveryAt", m.buyerConfirmedDeliveryAt)
                put("walletAmountUsed", m.walletAmountUsed)
                put("savedCardLast4", m.savedCardLast4)
                put("cashlessState", m.cashlessState.name)
                put("cashlessPaymentMode", m.cashlessPaymentMode.name)
                put("virtualAccountNumber", m.virtualAccountNumber)
                put("virtualBankName", m.virtualBankName)
                put("virtualAccountName", m.virtualAccountName)
                put("virtualAccountExpiresAtMs", m.virtualAccountExpiresAtMs)
                put("doorstepQrPayload", m.doorstepQrPayload)
                put("doorstepPaymentUrl", m.doorstepPaymentUrl)
                put("deliveryOtpHash", m.deliveryOtpHash)
                put("customerDeliveryOtpPlain", m.customerDeliveryOtpPlain)
                put("deliveredAtMs", m.deliveredAtMs)
                put("escrowExpiresAtMs", m.escrowExpiresAtMs)
                put("otpVerifiedAtMs", m.otpVerifiedAtMs)
                put("otpGpsCoords", m.otpGpsCoords)
                put("disputeFlag", m.disputeFlag)
                put("disputeCategory", m.disputeCategory)
                put("disputeReason", m.disputeReason)
                put("disputePhotoUri", m.disputePhotoUri)
                if (m.partnerSplits.isNotEmpty()) {
                    put("partnerSplitsJson", PartnerOrderSplit.listToJsonString(m.partnerSplits))
                }
                put("chosenPaymentGroup", m.chosenPaymentGroup)
                put("chosenDeliveryChannel", m.chosenDeliveryChannel)
                put("arrivalPaymentActivated", m.arrivalPaymentActivated)
                put("arrivalSavedCardUnlocked", m.arrivalSavedCardUnlocked)
                put("arrivalActivationBatchCount", m.arrivalActivationBatchCount)
                put("arrivalActivatedByRole", m.arrivalActivatedByRole)
                put("arrivalActivatedAtMs", m.arrivalActivatedAtMs)
            })
        }
        adminPrefs.edit().putString("order_escrow_meta_json", root.toString()).apply()
    }

    private val _orderEscrowMetaMap = MutableStateFlow(loadOrderEscrowMetaMap())

    private fun setOrderEscrowMeta(orderId: String, meta: OrderEscrowMeta) {
        val next = _orderEscrowMetaMap.value.toMutableMap()
        next[orderId] = meta
        _orderEscrowMetaMap.value = next
        persistOrderEscrowMetaMap(next)
    }

    private val _checkoutPaymentOutcomes = MutableStateFlow<Map<String, CheckoutPaymentOutcomeState>>(emptyMap())
    val checkoutPaymentOutcomes: StateFlow<Map<String, CheckoutPaymentOutcomeState>> = _checkoutPaymentOutcomes.asStateFlow()

    fun setOrderPaymentOutcome(orderId: String, state: CheckoutPaymentOutcomeState) {
        if (orderId.isBlank()) return
        val next = _checkoutPaymentOutcomes.value.toMutableMap()
        next[orderId] = state.copy(orderId = orderId)
        _checkoutPaymentOutcomes.value = next
        if (state.outcome == CheckoutPaymentOutcome.PAYMENT_COMPLETED) {
            MerchantAppLauncher.clearSensitivePaymentClipboard(getApplication())
        }
    }

    fun clearPaymentClipboardOnSessionExpiry() {
        MerchantAppLauncher.clearSensitivePaymentClipboard(getApplication())
    }

    fun validateExactPayableAmount(expectedNaira: Double, paidNaira: Double): Pair<Boolean, String> {
        val expectedKobo = Math.round(expectedNaira * 100.0)
        val paidKobo = Math.round(paidNaira * 100.0)
        val fmtExpected = "₦${String.format(Locale.US, "%,.0f", expectedNaira)}"
        val fmtPaid = "₦${String.format(Locale.US, "%,.0f", paidNaira)}"
        return when {
            expectedKobo <= 0L -> true to "Payable validated"
            paidKobo < expectedKobo ->
                false to "Payment declined: paid $fmtPaid is LESS THAN the stated Final Payable $fmtExpected."
            paidKobo > expectedKobo ->
                false to "Payment declined: paid $fmtPaid is ABOVE the stated Final Payable $fmtExpected."
            else ->
                true to "Exact Final Payable $fmtExpected matched ($paidKobo kobo)."
        }
    }

    fun markCheckoutPaymentFailedForNetworkOrDecline(
        orderId: String,
        reason: String,
        isNetworkDisruption: Boolean = false,
        paidNaira: Double = 0.0,
        expectedNaira: Double = 0.0,
        reference: String = "",
        channel: String = ""
    ) {
        val ord = allOrders.value.find { it.orderId == orderId }
        val resolvedExpected = if (expectedNaira > 0.0) expectedNaira else (ord?.totalAmount ?: 0.0)
        if (orderId.isNotBlank()) {
            setOrderCreditState(
                orderId = orderId,
                confirmed = false,
                status = if (isNetworkDisruption) {
                    CreditVerificationStatus.NETWORK_DELAYED_PENDING
                } else {
                    CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED
                }
            )
            val isMismatch = paidNaira > 0.0 && resolvedExpected > 0.0 &&
                Math.round(paidNaira * 100.0) != Math.round(resolvedExpected * 100.0)
            setOrderPaymentOutcome(
                orderId,
                CheckoutPaymentOutcomeState(
                    orderId = orderId,
                    outcome = CheckoutPaymentOutcome.FAILED_TRANSACTION,
                    headline = if (isNetworkDisruption) {
                        "Failed Transaction — Network Disruption"
                    } else if (isMismatch) {
                        "Failed Transaction — Amount Mismatch Declined"
                    } else {
                        "Failed Transaction"
                    },
                    detailMessage = reason,
                    reference = reference.ifBlank { ord?.paymentReference.orEmpty() },
                    expectedNaira = resolvedExpected,
                    paidNaira = paidNaira,
                    channel = channel,
                    isAmountMismatch = isMismatch,
                    isNetworkDisruption = isNetworkDisruption
                )
            )
            updateCheckoutSnapshot { snap ->
                snap.copy(
                    pendingOrderId = orderId,
                    isSubmissionFailedOrInterrupted = true
                )
            }
        }
    }

    fun markCheckoutPaymentInconclusive(
        orderId: String,
        reason: String,
        reference: String = "",
        channel: String = ""
    ) {
        val ord = allOrders.value.find { it.orderId == orderId }
        if (orderId.isNotBlank()) {
            setOrderCreditState(
                orderId = orderId,
                confirmed = false,
                status = CreditVerificationStatus.NETWORK_DELAYED_PENDING
            )
            setOrderPaymentOutcome(
                orderId,
                CheckoutPaymentOutcomeState(
                    orderId = orderId,
                    outcome = CheckoutPaymentOutcome.PAYMENT_INCONCLUSIVE,
                    headline = "Payment Inconclusive — Awaiting Paystack Confirmation",
                    detailMessage = reason,
                    reference = reference.ifBlank { ord?.paymentReference.orEmpty() },
                    expectedNaira = ord?.totalAmount ?: 0.0,
                    channel = channel,
                    isNetworkDisruption = false
                )
            )
            updateCheckoutSnapshot { snap ->
                snap.copy(
                    pendingOrderId = orderId,
                    isSubmissionFailedOrInterrupted = true
                )
            }
        }
    }

    fun resolveOrderPaymentOutcome(
        order: Order?,
        paystackState: com.example.data.remote.PaystackCheckoutUiState = _paystackCheckoutState.value
    ): CheckoutPaymentOutcomeState {
        if (order == null) {
            return CheckoutPaymentOutcomeState(
                outcome = CheckoutPaymentOutcome.AWAITING_PAYMENT,
                headline = "Awaiting Payment",
                detailMessage = "Select your payment method to complete checkout."
            )
        }
        val isConfirmedInEscrow = order.isCreditAlertConfirmed ||
            order.cashlessState == CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY ||
            order.cashlessState == CashlessEscrowState.IN_ESCROW_1HR_INSPECTION ||
            order.cashlessState == CashlessEscrowState.RELEASED ||
            order.escrowStatus == EscrowStatus.HELD ||
            order.escrowStatus == EscrowStatus.DELIVERY_CONFIRMED ||
            order.escrowStatus == EscrowStatus.RELEASED
        if (isConfirmedInEscrow) {
            return CheckoutPaymentOutcomeState(
                orderId = order.orderId,
                outcome = CheckoutPaymentOutcome.PAYMENT_COMPLETED,
                headline = if (order.escrowStatus == EscrowStatus.RELEASED) {
                    "Payment Completed & Settled"
                } else {
                    "Payment Completed & Locked in Escrow"
                },
                detailMessage = "Paystack & Shoppapp received and processed order ${order.orderId} for ₦${String.format(Locale.US, "%,.0f", order.totalAmount)}.",
                reference = order.paymentReference,
                expectedNaira = order.totalAmount,
                paidNaira = order.totalAmount,
                channel = order.paymentMethod.title
            )
        }
        val explicit = _checkoutPaymentOutcomes.value[order.orderId]
        if (explicit != null && explicit.outcome != CheckoutPaymentOutcome.AWAITING_PAYMENT) {
            return explicit
        }
        return when (order.creditVerificationStatus) {
            CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED -> CheckoutPaymentOutcomeState(
                orderId = order.orderId,
                outcome = CheckoutPaymentOutcome.FAILED_TRANSACTION,
                headline = "Failed Transaction",
                detailMessage = paystackState.statusMessage.ifBlank {
                    order.verificationNote.ifBlank {
                        "Payment could not be completed or was declined by Paystack. Please retry."
                    }
                },
                reference = order.paymentReference,
                expectedNaira = order.totalAmount,
                channel = order.paymentMethod.title
            )
            CreditVerificationStatus.NETWORK_DELAYED_PENDING -> {
                val msg = paystackState.statusMessage
                val looksLikeNetworkDisruption = msg.contains("Network disrupted", ignoreCase = true) ||
                    msg.contains("timeout", ignoreCase = true) ||
                    msg.contains("disrupt", ignoreCase = true) ||
                    msg.contains("network_error", ignoreCase = true)
                if (looksLikeNetworkDisruption) {
                    CheckoutPaymentOutcomeState(
                        orderId = order.orderId,
                        outcome = CheckoutPaymentOutcome.FAILED_TRANSACTION,
                        headline = "Failed Transaction — Network Delay / Disruption",
                        detailMessage = msg,
                        reference = order.paymentReference,
                        expectedNaira = order.totalAmount,
                        isNetworkDisruption = true,
                        channel = order.paymentMethod.title
                    )
                } else {
                    CheckoutPaymentOutcomeState(
                        orderId = order.orderId,
                        outcome = CheckoutPaymentOutcome.PAYMENT_INCONCLUSIVE,
                        headline = "Payment Inconclusive — Processing",
                        detailMessage = msg.ifBlank {
                            "Your order ${order.orderId} is saved while Paystack finishes confirming your transfer/payment."
                        },
                        reference = order.paymentReference,
                        expectedNaira = order.totalAmount,
                        channel = order.paymentMethod.title
                    )
                }
            }
            CreditVerificationStatus.CONFIRMED_CREDITED -> CheckoutPaymentOutcomeState(
                orderId = order.orderId,
                outcome = CheckoutPaymentOutcome.PAYMENT_COMPLETED,
                headline = "Payment Completed & Locked in Escrow",
                detailMessage = "Paystack received & processed your payment.",
                reference = order.paymentReference,
                expectedNaira = order.totalAmount,
                paidNaira = order.totalAmount,
                channel = order.paymentMethod.title
            )
            CreditVerificationStatus.PENDING_CREDIT -> CheckoutPaymentOutcomeState(
                orderId = order.orderId,
                outcome = CheckoutPaymentOutcome.AWAITING_PAYMENT,
                headline = "Awaiting Payment Confirmation",
                detailMessage = paystackState.statusMessage.ifBlank {
                    "Complete payment and tap Verify Payment to lock funds in 1-Hour Escrow."
                },
                reference = order.paymentReference,
                expectedNaira = order.totalAmount,
                channel = order.paymentMethod.title
            )
        }
    }

    private fun resolveGuestStableId(): String {
        val existing = adminPrefs.getString("persistent_guest_customer_id", null)
        if (!existing.isNullOrBlank()) return existing
        val created = "guest-${UUID.randomUUID().toString().take(8)}"
        adminPrefs.edit().putString("persistent_guest_customer_id", created).apply()
        return created
    }

    fun resolveOrLinkCheckoutCustomerProfile(
        name: String = "",
        phone: String = "",
        email: String = ""
    ): Triple<String, String, String> {
        val cur = @Suppress("UNNECESSARY_SAFE_CALL") (_currentCustomer?.value)
        val savedPhonePref = adminPrefs.getString("saved_cust_phone", "") ?: ""
        val savedNamePref = adminPrefs.getString("saved_cust_name", "") ?: ""
        val savedPhone = @Suppress("UNNECESSARY_SAFE_CALL") (_savedDeliveryInfo?.value?.phoneNumber) ?: savedPhonePref
        val savedName = @Suppress("UNNECESSARY_SAFE_CALL") (_savedDeliveryInfo?.value?.fullName) ?: savedNamePref
        val cleanPhone = phone.trim().ifBlank { cur?.phoneNumber ?: savedPhone }.trim()
        val cleanName = name.trim().ifBlank { cur?.fullName ?: savedName }.trim()
        val cleanEmail = email.trim()
            .ifBlank { cur?.email.orEmpty() }
            .ifBlank {
                com.example.data.remote.PaystackGatewayService.formatShoppappCustomerEmail(
                    customerPhone = cleanPhone,
                    referenceOrFallback = cur?.id ?: resolveGuestStableId()
                )
            }
        val phoneDigits = cleanPhone.filter { it.isDigit() }
        val resolvedId = cur?.id?.takeIf { it.isNotBlank() }
            ?: if (phoneDigits.length >= 7) {
                "cust_${phoneDigits.takeLast(10)}"
            } else {
                resolveGuestStableId()
            }
        return Triple(resolvedId, cleanEmail, cleanPhone)
    }

    private fun loadSavedPaymentCards(): List<SavedPaymentCard> {
        val raw = adminPrefs.getString("saved_payment_cards_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val auth = o.optString("authorizationCode", "")
                if (auth.isBlank()) return@mapNotNull null
                SavedPaymentCard(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    customerId = o.optString("customerId", ""),
                    customerEmail = o.optString("customerEmail", ""),
                    customerPhone = o.optString("customerPhone", ""),
                    authorizationCode = auth,
                    cardBrand = o.optString("cardBrand", o.optString("brand", "Card")),
                    last4 = o.optString("last4", "0000"),
                    expMonth = o.optString("expMonth", "12"),
                    expYear = o.optString("expYear", "2029"),
                    bankName = o.optString("bankName", ""),
                    signature = o.optString("signature", ""),
                    isDefault = o.optBoolean("isDefault", false),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistSavedPaymentCards(list: List<SavedPaymentCard>) {
        val arr = JSONArray()
        list.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("customerId", c.customerId)
                put("customerEmail", c.customerEmail)
                put("customerPhone", c.customerPhone)
                put("authorizationCode", c.authorizationCode)
                put("cardBrand", c.cardBrand)
                put("last4", c.last4)
                put("expMonth", c.expMonth)
                put("expYear", c.expYear)
                put("bankName", c.bankName)
                put("signature", c.signature)
                put("isDefault", c.isDefault)
                put("createdAt", c.createdAt)
            })
        }
        adminPrefs.edit().putString("saved_payment_cards_json", arr.toString()).apply()
    }

    private val _savedPaymentCards = MutableStateFlow(loadSavedPaymentCards())
    val savedPaymentCards: StateFlow<List<SavedPaymentCard>> = _savedPaymentCards.asStateFlow()

    private fun loadUserWallet(): UserWallet {
        val raw = adminPrefs.getString("user_wallet_json", null)
        if (raw.isNullOrBlank()) {
            val (id, email, phone) = resolveOrLinkCheckoutCustomerProfile()
            return UserWallet(customerId = id, customerEmail = email, customerPhone = phone)
        }
        return try {
            val o = JSONObject(raw)
            UserWallet(
                customerId = o.optString("customerId", resolveGuestStableId()),
                customerEmail = o.optString("customerEmail", ""),
                customerPhone = o.optString("customerPhone", ""),
                balanceNaira = o.optDouble("balanceNaira", 0.0).coerceAtLeast(0.0),
                lockedEscrowNaira = o.optDouble("lockedEscrowNaira", 0.0).coerceAtLeast(0.0),
                totalRefundedNaira = o.optDouble("totalRefundedNaira", 0.0).coerceAtLeast(0.0),
                totalWithdrawnNaira = o.optDouble("totalWithdrawnNaira", 0.0).coerceAtLeast(0.0),
                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
            )
        } catch (_: Exception) {
            UserWallet(customerId = resolveGuestStableId())
        }
    }

    private fun persistUserWallet(w: UserWallet) {
        val o = JSONObject().apply {
            put("customerId", w.customerId)
            put("customerEmail", w.customerEmail)
            put("customerPhone", w.customerPhone)
            put("balanceNaira", w.balanceNaira)
            put("lockedEscrowNaira", w.lockedEscrowNaira)
            put("totalRefundedNaira", w.totalRefundedNaira)
            put("totalWithdrawnNaira", w.totalWithdrawnNaira)
            put("updatedAt", w.updatedAt)
        }
        adminPrefs.edit().putString("user_wallet_json", o.toString()).apply()
    }

    private val _userWallet = MutableStateFlow(loadUserWallet())
    val userWallet: StateFlow<UserWallet> = _userWallet.asStateFlow()

    private fun loadWalletTransactions(): List<WalletTransaction> {
        val raw = adminPrefs.getString("wallet_transactions_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val type = WalletTransactionType.entries.firstOrNull {
                    it.name == o.optString("type", WalletTransactionType.REFUND_CREDIT.name)
                } ?: WalletTransactionType.REFUND_CREDIT
                WalletTransaction(
                    id = o.optString("id", UUID.randomUUID().toString().take(8)),
                    customerId = o.optString("customerId", ""),
                    orderId = o.optString("orderId", ""),
                    type = type,
                    amountNaira = o.optDouble("amountNaira", 0.0),
                    reference = o.optString("reference", o.optString("referenceId", "")),
                    status = o.optString("status", "COMPLETED"),
                    bankName = o.optString("bankName", ""),
                    accountNumber = o.optString("accountNumber", ""),
                    accountName = o.optString("accountName", ""),
                    note = o.optString("note", o.optString("description", "")),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistWalletTransactions(list: List<WalletTransaction>) {
        val arr = JSONArray()
        list.take(150).forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("customerId", t.customerId)
                put("orderId", t.orderId)
                put("type", t.type.name)
                put("amountNaira", t.amountNaira)
                put("reference", t.reference)
                put("status", t.status)
                put("bankName", t.bankName)
                put("accountNumber", t.accountNumber)
                put("accountName", t.accountName)
                put("note", t.note)
                put("createdAt", t.createdAt)
            })
        }
        adminPrefs.edit().putString("wallet_transactions_json", arr.toString()).apply()
    }

    private val _walletTransactions = MutableStateFlow(loadWalletTransactions())
    val walletTransactions: StateFlow<List<WalletTransaction>> = _walletTransactions.asStateFlow()

    private fun loadEscrowLedger(): List<EscrowLedgerEntry> {
        val raw = adminPrefs.getString("escrow_ledger_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val st = EscrowStatus.entries.firstOrNull { it.name == o.optString("status", "HELD") } ?: EscrowStatus.HELD
                EscrowLedgerEntry(
                    id = o.optString("id", UUID.randomUUID().toString().take(8)),
                    orderId = o.optString("orderId", ""),
                    customerId = o.optString("customerId", ""),
                    customerPhone = o.optString("customerPhone", ""),
                    partnerId = o.optString("partnerId", o.optString("vendorPartnerId", "")),
                    partnerName = o.optString("partnerName", o.optString("vendorName", "")),
                    grossAmount = o.optDouble("grossAmount", o.optDouble("grossAmountNaira", 0.0)),
                    platformFeeAmount = o.optDouble("platformFeeAmount", o.optDouble("commissionAmountNaira", 0.0)),
                    vendorPayoutAmount = o.optDouble("vendorPayoutAmount", o.optDouble("vendorPayoutNaira", 0.0)),
                    paymentReference = o.optString("paymentReference", ""),
                    status = st,
                    heldAt = o.optLong("heldAt", o.optLong("createdAt", System.currentTimeMillis())),
                    releaseAfterAt = o.optLong("releaseAfterAt", 0L),
                    releasedAt = o.optLong("releasedAt", 0L),
                    refundedAt = o.optLong("refundedAt", 0L),
                    note = o.optString("note", o.optString("notes", "")),
                    partnerSplits = PartnerOrderSplit.listFromJsonString(o.optString("partnerSplitsJson", ""))
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistEscrowLedger(list: List<EscrowLedgerEntry>) {
        val arr = JSONArray()
        list.take(200).forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id)
                put("orderId", e.orderId)
                put("customerId", e.customerId)
                put("customerPhone", e.customerPhone)
                put("partnerId", e.partnerId)
                put("partnerName", e.partnerName)
                put("grossAmount", e.grossAmount)
                put("platformFeeAmount", e.platformFeeAmount)
                put("vendorPayoutAmount", e.vendorPayoutAmount)
                put("paymentReference", e.paymentReference)
                put("status", e.status.name)
                put("heldAt", e.heldAt)
                put("releaseAfterAt", e.releaseAfterAt)
                put("releasedAt", e.releasedAt)
                put("refundedAt", e.refundedAt)
                put("note", e.note)
                if (e.partnerSplits.isNotEmpty()) {
                    put("partnerSplitsJson", PartnerOrderSplit.listToJsonString(e.partnerSplits))
                }
            })
        }
        adminPrefs.edit().putString("escrow_ledger_json", arr.toString()).apply()
    }

    private val _escrowLedger = MutableStateFlow(loadEscrowLedger())
    val escrowLedger: StateFlow<List<EscrowLedgerEntry>> = _escrowLedger.asStateFlow()

    private fun enrichOrderWithCreditState(
        ord: Order,
        creditMap: Map<String, Pair<Boolean, CreditVerificationStatus>> = _orderCreditStates.value,
        escrowMap: Map<String, OrderEscrowMeta> = _orderEscrowMetaMap.value
    ): Order {
        val st = creditMap[ord.orderId]
        val esc = escrowMap[ord.orderId]
        val creditedOrd = when {
            ord.status == OrderStatus.CONFIRMED ||
                ord.status == OrderStatus.VERIFIED ||
                ord.status == OrderStatus.OUT_FOR_DELIVERY ||
                ord.status == OrderStatus.DELIVERED -> ord.copy(
                isCreditAlertConfirmed = true,
                creditVerificationStatus = CreditVerificationStatus.CONFIRMED_CREDITED
            )
            st != null -> ord.copy(
                isCreditAlertConfirmed = st.first,
                creditVerificationStatus = st.second
            )
            else -> ord
        }
        return if (esc != null) {
            creditedOrd.copy(
                escrowStatus = if (esc.escrowStatus != EscrowStatus.NONE) esc.escrowStatus else creditedOrd.escrowStatus,
                escrowAmount = if (esc.escrowAmount > 0.0) esc.escrowAmount else creditedOrd.escrowAmount,
                escrowReleaseAt = if (esc.escrowReleaseAt > 0L) esc.escrowReleaseAt else creditedOrd.escrowReleaseAt,
                buyerConfirmedDeliveryAt = if (esc.buyerConfirmedDeliveryAt > 0L) esc.buyerConfirmedDeliveryAt else creditedOrd.buyerConfirmedDeliveryAt,
                walletAmountUsed = if (esc.walletAmountUsed > 0.0) esc.walletAmountUsed else creditedOrd.walletAmountUsed,
                savedCardLast4 = esc.savedCardLast4.ifBlank { creditedOrd.savedCardLast4 },
                cashlessState = if (esc.cashlessState != CashlessEscrowState.UNPAID) esc.cashlessState else when {
                    creditedOrd.escrowStatus == EscrowStatus.RELEASED -> CashlessEscrowState.RELEASED
                    creditedOrd.escrowStatus == EscrowStatus.REFUNDED -> CashlessEscrowState.REFUNDED
                    creditedOrd.escrowStatus == EscrowStatus.DISPUTED -> CashlessEscrowState.DISPUTED_HOLD
                    creditedOrd.escrowStatus == EscrowStatus.DELIVERY_CONFIRMED -> CashlessEscrowState.IN_ESCROW_1HR_INSPECTION
                    creditedOrd.escrowStatus == EscrowStatus.HELD -> CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY
                    else -> creditedOrd.cashlessState
                },
                cashlessPaymentMode = esc.cashlessPaymentMode,
                virtualAccountNumber = esc.virtualAccountNumber.ifBlank { creditedOrd.virtualAccountNumber },
                virtualBankName = esc.virtualBankName.ifBlank { creditedOrd.virtualBankName },
                virtualAccountName = esc.virtualAccountName.ifBlank { creditedOrd.virtualAccountName },
                virtualAccountExpiresAtMs = if (esc.virtualAccountExpiresAtMs > 0L) esc.virtualAccountExpiresAtMs else creditedOrd.virtualAccountExpiresAtMs,
                doorstepQrPayload = esc.doorstepQrPayload.ifBlank { creditedOrd.doorstepQrPayload },
                doorstepPaymentUrl = esc.doorstepPaymentUrl.ifBlank { creditedOrd.doorstepPaymentUrl },
                deliveryOtpHash = esc.deliveryOtpHash.ifBlank { creditedOrd.deliveryOtpHash },
                customerDeliveryOtpPlain = esc.customerDeliveryOtpPlain.ifBlank { creditedOrd.customerDeliveryOtpPlain },
                deliveredAtMs = if (esc.deliveredAtMs > 0L) esc.deliveredAtMs else creditedOrd.deliveredAtMs,
                escrowExpiresAtMs = if (esc.escrowExpiresAtMs > 0L) esc.escrowExpiresAtMs else creditedOrd.escrowExpiresAtMs,
                otpVerifiedAtMs = if (esc.otpVerifiedAtMs > 0L) esc.otpVerifiedAtMs else creditedOrd.otpVerifiedAtMs,
                otpGpsCoords = esc.otpGpsCoords.ifBlank { creditedOrd.otpGpsCoords },
                disputeFlag = esc.disputeFlag || creditedOrd.disputeFlag,
                disputeCategory = esc.disputeCategory.ifBlank { creditedOrd.disputeCategory },
                disputeReason = esc.disputeReason.ifBlank { creditedOrd.disputeReason },
                disputePhotoUri = esc.disputePhotoUri.ifBlank { creditedOrd.disputePhotoUri },
                partnerSplits = esc.partnerSplits.ifEmpty { creditedOrd.partnerSplits },
                chosenPaymentGroup = esc.chosenPaymentGroup.ifBlank { creditedOrd.chosenPaymentGroup },
                chosenDeliveryChannel = esc.chosenDeliveryChannel.ifBlank { creditedOrd.chosenDeliveryChannel },
                arrivalPaymentActivated = esc.arrivalPaymentActivated || creditedOrd.arrivalPaymentActivated,
                arrivalSavedCardUnlocked = esc.arrivalSavedCardUnlocked || creditedOrd.arrivalSavedCardUnlocked,
                arrivalActivationBatchCount = maxOf(esc.arrivalActivationBatchCount, creditedOrd.arrivalActivationBatchCount),
                arrivalActivatedByRole = esc.arrivalActivatedByRole.ifBlank { creditedOrd.arrivalActivatedByRole },
                arrivalActivatedAtMs = if (esc.arrivalActivatedAtMs > 0L) esc.arrivalActivatedAtMs else creditedOrd.arrivalActivatedAtMs
            )
        } else {
            creditedOrd
        }
    }

    // Orders & Receipts (Enriched with Shoppapp Credit-Alert Verification + Escrow Metadata)
    val allOrders: StateFlow<List<Order>> = combine(
        repository.allOrders,
        _orderCreditStates,
        _orderEscrowMetaMap
    ) { orders, creditMap, escrowMap ->
        orders.map { ord -> enrichOrderWithCreditState(ord, creditMap, escrowMap) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allCustomers: StateFlow<List<Customer>> = repository.allCustomers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Currently viewed receipt dialog
    private val _activeReceipt = MutableStateFlow<Order?>(null)
    val activeReceipt: StateFlow<Order?> = _activeReceipt.asStateFlow()

    // Cloud status & busy/connection state
    private val _cloudStatusMessage = MutableStateFlow<String?>(null)
    val cloudStatusMessage: StateFlow<String?> = _cloudStatusMessage.asStateFlow()

    private val _isSupabaseBusy = MutableStateFlow(false)
    val isSupabaseBusy: StateFlow<Boolean> = _isSupabaseBusy.asStateFlow()

    private val _isSupabaseConnected = MutableStateFlow(false)
    val isSupabaseConnected: StateFlow<Boolean> = _isSupabaseConnected.asStateFlow()

    private val _supabaseConfigState = MutableStateFlow(SupabaseConfig())
    val supabaseConfigState: StateFlow<SupabaseConfig> = _supabaseConfigState.asStateFlow()

    // App Update Notice State & Methods
    private val _updateAvailable = MutableStateFlow(false)
    val updateAvailable: StateFlow<Boolean> = _updateAvailable.asStateFlow()

    private val _latestVersionName = MutableStateFlow("1.0")
    val latestVersionName: StateFlow<String> = _latestVersionName.asStateFlow()

    private val _releaseNotes = MutableStateFlow(
        "New layout upgrades, performance boosts, and instant encrypted sync enhancements."
    )
    val releaseNotes: StateFlow<String> = _releaseNotes.asStateFlow()

    private val _updateDownloadUrl = MutableStateFlow("")
    val updateDownloadUrl: StateFlow<String> = _updateDownloadUrl.asStateFlow()

    fun getInstalledAppVersion(): Pair<Int, String> {
        val ctx = getApplication<Application>()
        return try {
            val info = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
            @Suppress("DEPRECATION")
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode.toInt()
            } else {
                info.versionCode
            }
            val name = info.versionName?.ifBlank { BuildConfig.VERSION_NAME } ?: BuildConfig.VERSION_NAME
            code to name
        } catch (_: Exception) {
            BuildConfig.VERSION_CODE to BuildConfig.VERSION_NAME
        }
    }

    fun getEffectiveLatestAppVersion(): Pair<Int, String> {
        val (installedCode, installedName) = getInstalledAppVersion()
        val profile = _storeProfile.value
        val effectiveCode = maxOf(installedCode, profile.latestAppVersionCode)
        val effectiveName = if (installedCode >= profile.latestAppVersionCode) {
            installedName
        } else {
            profile.latestAppVersionName.ifBlank { installedName }
        }
        return effectiveCode to effectiveName
    }

    fun checkForAppUpdates() {
        checkForAppUpdates(onResult = null)
    }

    fun dismissUpdateDialog() {
        val code = _storeProfile.value.latestAppVersionCode.coerceAtLeast(1)
        val verName = _latestVersionName.value.ifBlank { _storeProfile.value.latestAppVersionName }
        adminPrefs.edit().putString("dismissed_update_sig", "$code:$verName").apply()
        _updateAvailable.value = false
    }

    internal fun isRemoteAppVersionNewer(
        remoteCode: Int,
        remoteName: String,
        installedCode: Int,
        installedName: String
    ): Boolean {
        if (remoteCode > installedCode) return true
        val cleanRemoteName = remoteName.trim()
        val cleanInstalledName = installedName.trim()
        return remoteCode >= installedCode &&
            cleanRemoteName.isNotBlank() &&
            !cleanRemoteName.equals(cleanInstalledName, ignoreCase = true)
    }

    internal fun evaluateAppUpdateStatusAndNotify(
        remoteManifest: AppUpdateManifest? = null,
        showPopupIfNew: Boolean = true,
        forcePopup: Boolean = false
    ): Boolean {
        val (installedCode, installedName) = getInstalledAppVersion()
        val profile = _storeProfile.value
        val portalUrl = com.example.util.WebPortalExporter.getSavedCustomPortalUrl(getApplication())

        val manifestBeatsProfile = remoteManifest != null && isRemoteAppVersionNewer(
            remoteCode = remoteManifest.versionCode,
            remoteName = remoteManifest.versionName,
            installedCode = profile.latestAppVersionCode,
            installedName = profile.latestAppVersionName
        )
        val effectiveRemoteCode = maxOf(
            remoteManifest?.versionCode ?: 1,
            profile.latestAppVersionCode
        )
        val effectiveRemoteName = if (manifestBeatsProfile) {
            remoteManifest?.versionName?.takeIf { it.isNotBlank() }
                ?: profile.latestAppVersionName.ifBlank { installedName }
        } else {
            profile.latestAppVersionName.takeIf { it.isNotBlank() }
                ?: remoteManifest?.versionName?.takeIf { it.isNotBlank() }
                ?: installedName
        }
        val effectiveNotes = if (manifestBeatsProfile) {
            remoteManifest?.releaseNotes?.takeIf { it.isNotBlank() } ?: profile.updateReleaseNotes
        } else {
            profile.updateReleaseNotes.takeIf { it.isNotBlank() } ?: remoteManifest?.releaseNotes.orEmpty()
        }
        val directManifestUrl = remoteManifest?.downloadUrl?.let {
            com.example.util.WebPortalExporter.normalizeApkOrPortalUrl(it)
        }.orEmpty().takeIf { com.example.util.WebPortalExporter.isDirectApkReleaseUrl(it) }
        val profileDirectApkUrl = com.example.util.WebPortalExporter.normalizeApkOrPortalUrl(profile.apkDownloadUrl)
            .takeIf { com.example.util.WebPortalExporter.isDirectApkReleaseUrl(it) }

        val effectiveDownloadUrl = listOfNotNull(
            if (manifestBeatsProfile) directManifestUrl else profileDirectApkUrl,
            if (manifestBeatsProfile) profileDirectApkUrl else directManifestUrl,
            com.example.util.WebPortalExporter.DEFAULT_GITHUB_APK_RELEASE_URL,
            remoteManifest?.downloadUrl,
            profile.apkDownloadUrl,
            portalUrl,
            com.example.util.WebPortalExporter.DEFAULT_LIVE_PORTAL_URL
        ).map { com.example.util.WebPortalExporter.normalizeApkOrPortalUrl(it) }
            .firstOrNull {
                it.isNotBlank() &&
                    !com.example.util.WebPortalExporter.isAiStudioPreviewHost(it) &&
                    !com.example.util.WebPortalExporter.isLegacyDeprecatedHost(it)
            }.orEmpty()

        val isNewer = isRemoteAppVersionNewer(
            remoteCode = effectiveRemoteCode,
            remoteName = effectiveRemoteName,
            installedCode = installedCode,
            installedName = installedName
        )

        if (isNewer) {
            _latestVersionName.value = effectiveRemoteName
            _releaseNotes.value = effectiveNotes
            _updateDownloadUrl.value = effectiveDownloadUrl

            val versionSig = "$effectiveRemoteCode:$effectiveRemoteName"
            val dismissedSig = adminPrefs.getString("dismissed_update_sig", "").orEmpty()
            if (showPopupIfNew && (forcePopup || dismissedSig != versionSig)) {
                _updateAvailable.value = true
            }

            val lastNotified = adminPrefs.getInt("last_notified_update_code", 0)
            val lastNotifiedSig = adminPrefs.getString("last_notified_update_sig", "").orEmpty()
            if (effectiveRemoteCode > lastNotified || lastNotifiedSig != versionSig) {
                adminPrefs.edit()
                    .putInt("last_notified_update_code", effectiveRemoteCode)
                    .putString("last_notified_update_sig", versionSig)
                    .apply()
                ShopNotificationHelper.notifyAppUpdateAvailable(
                    context = getApplication(),
                    versionName = effectiveRemoteName,
                    versionCode = effectiveRemoteCode,
                    notes = effectiveNotes
                )
            }
            return true
        }
        return false
    }

    fun simulateNewUpdateAvailable() {
        val (installedCode, installedName) = getInstalledAppVersion()
        _latestVersionName.value = _storeProfile.value.latestAppVersionName
            .takeIf { it.isNotBlank() && _storeProfile.value.latestAppVersionCode > installedCode }
            ?: "${installedName} (Update Preview)"
        _releaseNotes.value = _storeProfile.value.updateReleaseNotes.ifBlank {
            "Major performance upgrade, new design improvements, and real-time sync updates."
        }
        val configuredUrl = _storeProfile.value.apkDownloadUrl.ifBlank {
            com.example.util.WebPortalExporter.getSavedCustomPortalUrl(getApplication())
        }
        _updateDownloadUrl.value = configuredUrl
        _updateAvailable.value = true
    }

    fun publishAppUpdateNotice(
        versionCode: Int,
        versionName: String,
        releaseNotes: String,
        apkDownloadUrl: String,
        onComplete: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val cleanCode = versionCode.coerceAtLeast(1)
            val cleanName = versionName.trim().ifBlank { "1.0" }
            val cleanNotes = releaseNotes.trim().ifBlank {
                "New code & design updates for Shoppapp."
            }
            val cleanUrl = apkDownloadUrl.trim().let {
                if (it.isBlank()) "" else com.example.util.WebPortalExporter.normalizeApkOrPortalUrl(it)
            }
            val updatedProfile = _storeProfile.value.copy(
                apkDownloadUrl = cleanUrl,
                latestAppVersionCode = cleanCode,
                latestAppVersionName = cleanName,
                updateReleaseNotes = cleanNotes
            )
            persistStoreProfileLocally(updatedProfile, pendingPush = true)
            _latestVersionName.value = cleanName
            _releaseNotes.value = cleanNotes
            _updateDownloadUrl.value = cleanUrl

            val (installedCode, installedName) = getInstalledAppVersion()
            if (!isRemoteAppVersionNewer(cleanCode, cleanName, installedCode, installedName)) {
                val ownSig = "$cleanCode:$cleanName"
                adminPrefs.edit()
                    .putInt("last_notified_update_code", cleanCode)
                    .putString("last_notified_update_sig", ownSig)
                    .putString("dismissed_update_sig", ownSig)
                    .apply()
            }

            val profileSyncRes = syncStoreProfileWithCloudInternal(preferLocal = true)

            val manifest = AppUpdateManifest(
                versionCode = cleanCode,
                versionName = cleanName,
                releaseNotes = cleanNotes,
                downloadUrl = cleanUrl
            )
            val res = repository.supabaseSync.publishAppUpdateManifest(manifest)

            if (!repository.supabaseSync.isPlaceholderConfig()) {
                startLiveCallSignalingIfConfigured()
                val signalJson = JSONObject().apply {
                    put("versionCode", cleanCode)
                    put("versionName", cleanName)
                    put("releaseNotes", cleanNotes)
                    put("updateUrl", cleanUrl)
                }
                var sent = liveCallClient.sendSignal("APP_UPDATE", "global_updates", signalJson)
                if (!sent) {
                    var waitedMs = 0
                    while (!liveCallClient.isConnected.value && waitedMs < 1500) {
                        delay(150L)
                        waitedMs += 150
                    }
                    sent = liveCallClient.sendSignal("APP_UPDATE", "global_updates", signalJson)
                }
            }

            if (res.isSuccess || profileSyncRes.isSuccess) {
                _cloudStatusMessage.value = "✅ Published APK Update v$cleanName (Build $cleanCode) to Cloud & Live Customer Alerts!"
                onComplete(true, "✅ Published APK Update v$cleanName (Build $cleanCode)! All customer phones will receive the popup & update notification.")
            } else {
                val err = res.exceptionOrNull()?.message
                    ?: profileSyncRes.exceptionOrNull()?.message
                    ?: "Cloud not connected"
                onComplete(false, "Saved locally on this device, but cloud publish needs active Supabase: $err")
            }
        }
    }

    fun publishInstalledBuildAsUpdate(
        releaseNotes: String,
        apkDownloadUrl: String = "",
        onComplete: (Boolean, String) -> Unit
    ) {
        val (installedCode, installedName) = getInstalledAppVersion()
        val resolvedUrl = apkDownloadUrl.trim().ifBlank {
            _storeProfile.value.apkDownloadUrl.ifBlank {
                com.example.util.WebPortalExporter.DEFAULT_GITHUB_APK_RELEASE_URL
            }
        }
        publishAppUpdateNotice(
            versionCode = installedCode,
            versionName = installedName,
            releaseNotes = releaseNotes,
            apkDownloadUrl = resolvedUrl,
            onComplete = onComplete
        )
    }

    fun publishAppMaintenanceNotice(
        enabled: Boolean,
        message: String,
        isUpgradeNotice: Boolean = false,
        versionName: String = "",
        apkDownloadUrl: String = "",
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val cleanMsg = message.trim().ifBlank {
                "Shoppapp scheduled system maintenance & upgrade in progress. Shopping and pending transfers will auto-sync cleanly."
            }
            val nowMs = System.currentTimeMillis()
            val updatedProfile = _storeProfile.value.copy(
                isMaintenanceMode = enabled,
                maintenanceMessage = cleanMsg,
                maintenanceStartedAt = if (enabled) nowMs else 0L
            )
            updateStoreProfile(updatedProfile)

            val title = when {
                enabled && isUpgradeNotice -> "🔧 Scheduled Maintenance & App Upgrade"
                enabled -> "🛠️ Shoppapp App Maintenance Alert"
                else -> "✅ Shoppapp Maintenance Completed"
            }
            val body = if (enabled) cleanMsg else "App upgrade & maintenance completed! Storefront and instant portals are 100% live."
            ShopNotificationHelper.notifyAppMaintenance(
                context = getApplication(),
                title = title,
                message = body
            )
            voiceManager.speakText(if (enabled) "App maintenance and upgrade notice sent to all customers." else "Storefront maintenance mode cleared.")

            startLiveCallSignalingIfConfigured()
            liveCallClient.sendSignal(
                "APP_MAINTENANCE",
                "global_updates",
                JSONObject().apply {
                    put("enabled", enabled)
                    put("message", body)
                    put("isUpgradeNotice", isUpgradeNotice)
                    put("versionName", versionName.ifBlank { updatedProfile.latestAppVersionName })
                    put("updateUrl", apkDownloadUrl.ifBlank { updatedProfile.apkDownloadUrl })
                    put("timestamp", nowMs)
                }
            )
            dispatchSupabasePushNotification(
                title = title,
                body = body,
                category = "MAINTENANCE",
                dedupKey = "maint_${title.hashCode()}_${nowMs}",
                audience = "ALL"
            )
            if (isUpgradeNotice && versionName.isNotBlank()) {
                val (curCode, _) = getInstalledAppVersion()
                publishAppUpdateNotice(
                    versionCode = maxOf(curCode + 1, updatedProfile.latestAppVersionCode),
                    versionName = versionName,
                    releaseNotes = cleanMsg,
                    apkDownloadUrl = apkDownloadUrl.ifBlank { updatedProfile.apkDownloadUrl },
                    onComplete = { _, _ -> }
                )
            }
            _cloudStatusMessage.value = "✅ $title dispatched to customers!"
            onComplete(true, "✅ Automatic Maintenance & Upgrade notification sent to all customers!")
        }
    }

    // Pre-Order & Special Brand Requests State & Methods (Loaded in init after adminPrefs is constructed)
    private val _preOrderRequests = MutableStateFlow<List<com.example.data.model.PreOrderRequest>>(emptyList())
    val preOrderRequests: StateFlow<List<com.example.data.model.PreOrderRequest>> = _preOrderRequests.asStateFlow()

    private fun loadPreOrderRequests(): List<com.example.data.model.PreOrderRequest> {
        val raw = adminPrefs.getString("pre_order_requests_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = obj.optString("id", "").trim()
                if (id.isBlank()) return@mapNotNull null
                val statusName = obj.optString("status", com.example.data.model.PreOrderStatus.PENDING.name)
                val status = com.example.data.model.PreOrderStatus.entries.firstOrNull { it.name == statusName }
                    ?: com.example.data.model.PreOrderStatus.PENDING
                val fulfillmentStr = obj.optString("fulfillmentSource", com.example.data.model.PreOrderFulfillmentSource.ADMIN_DIRECT.name)
                val fulfillmentSource = com.example.data.model.PreOrderFulfillmentSource.entries.firstOrNull { it.name == fulfillmentStr }
                    ?: com.example.data.model.PreOrderFulfillmentSource.ADMIN_DIRECT
                val offlinePayStr = obj.optString("offlinePaymentStatus", com.example.data.model.OfflinePreOrderPaymentStatus.PENDING_OFFLINE.name)
                val offlinePay = com.example.data.model.OfflinePreOrderPaymentStatus.entries.firstOrNull { it.name == offlinePayStr }
                    ?: com.example.data.model.OfflinePreOrderPaymentStatus.PENDING_OFFLINE
                com.example.data.model.PreOrderRequest(
                    id = id,
                    customerId = obj.optString("customerId", "guest"),
                    customerName = obj.optString("customerName", "Valued Customer"),
                    customerPhone = obj.optString("customerPhone", ""),
                    productName = obj.optString("productName", ""),
                    brandName = obj.optString("brandName", ""),
                    category = obj.optString("category", "Clothes"),
                    preferredSize = obj.optString("preferredSize", "Standard"),
                    preferredColor = obj.optString("preferredColor", "Any"),
                    quantity = obj.optInt("quantity", 1).coerceAtLeast(1),
                    deliveryAddress = obj.optString("deliveryAddress", ""),
                    targetBudget = obj.optDouble("targetBudget", 0.0),
                    description = obj.optString("description", ""),
                    photoUrl = obj.optString("photoUrl", ""),
                    status = status,
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    adminResponse = obj.optString("adminResponse", ""),
                    adminQuotedPrice = obj.optDouble("adminQuotedPrice", 0.0),
                    customerReply = obj.optString("customerReply", ""),
                    fulfillmentSource = fulfillmentSource,
                    internalSourcedPartnerId = obj.optString("internalSourcedPartnerId", ""),
                    internalSourcedPartnerName = obj.optString("internalSourcedPartnerName", ""),
                    offlinePaymentStatus = offlinePay,
                    paymentChannel = obj.optString("paymentChannel", "OFFLINE_ONLY").ifBlank { "OFFLINE_ONLY" },
                    adminNotes = obj.optString("adminNotes", "")
                )
            }.sortedByDescending { it.createdAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistPreOrderRequests(list: List<com.example.data.model.PreOrderRequest>) {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("customerId", r.customerId)
                put("customerName", r.customerName)
                put("customerPhone", r.customerPhone)
                put("productName", r.productName)
                put("brandName", r.brandName)
                put("category", r.category)
                put("preferredSize", r.preferredSize)
                put("preferredColor", r.preferredColor)
                put("quantity", r.quantity.coerceAtLeast(1))
                put("deliveryAddress", r.deliveryAddress)
                put("targetBudget", r.targetBudget)
                put("description", r.description)
                put("photoUrl", r.photoUrl)
                put("status", r.status.name)
                put("createdAt", r.createdAt)
                put("adminResponse", r.adminResponse)
                put("adminQuotedPrice", r.adminQuotedPrice)
                put("customerReply", r.customerReply)
                put("fulfillmentSource", r.fulfillmentSource.name)
                put("internalSourcedPartnerId", r.internalSourcedPartnerId)
                put("internalSourcedPartnerName", r.internalSourcedPartnerName)
                put("offlinePaymentStatus", r.offlinePaymentStatus.name)
                put("paymentChannel", "OFFLINE_ONLY")
                put("adminNotes", r.adminNotes)
            })
        }
        adminPrefs.edit().putString("pre_order_requests_json", arr.toString()).apply()
    }

    private fun getNotifiedPreOrderIds(): MutableSet<String> =
        (adminPrefs.getStringSet("notified_preorder_ids", emptySet()) ?: emptySet()).toMutableSet()

    private fun markPreOrdersNotified(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val updated = getNotifiedPreOrderIds().apply { addAll(ids) }
        val trimmed = if (updated.size > 300) updated.toList().takeLast(300).toSet() else updated
        adminPrefs.edit().putStringSet("notified_preorder_ids", trimmed).apply()
    }

    private suspend fun syncPreOrdersWithCloudInternal(
        preferLocalIds: Set<String> = emptySet(),
        notifyOnNewRemote: Boolean = false
    ): Result<List<com.example.data.model.PreOrderRequest>> {
        if (repository.supabaseSync.isPlaceholderConfig()) {
            return Result.success(_preOrderRequests.value)
        }
        val beforeIds = _preOrderRequests.value.map { it.id }.toSet()
        val beforeSnapshot = _preOrderRequests.value.associateBy { it.id }
        val res = repository.supabaseSync.syncPreOrdersWithCloud(
            localList = _preOrderRequests.value,
            preferLocalIds = preferLocalIds
        )
        res.onSuccess { merged ->
            _preOrderRequests.value = merged
            persistPreOrderRequests(merged)
            val isAdminDevice = isKnownAdminDevice()
            if (notifyOnNewRemote) {
                val alreadyNotified = getNotifiedPreOrderIds()
                val hasPreviousSet = adminPrefs.contains("notified_preorder_ids")
                val newItems = merged.filter { req ->
                    req.status == com.example.data.model.PreOrderStatus.PENDING &&
                        req.id !in alreadyNotified &&
                        (req.id !in beforeIds || !hasPreviousSet)
                }
                if (newItems.isNotEmpty() && isAdminDevice) {
                    val latest = newItems.maxByOrNull { it.createdAt } ?: newItems.first()
                    ShopNotificationHelper.notifyAdminNewPreOrder(
                        context = getApplication(),
                        requestId = latest.id,
                        customerName = latest.customerName,
                        productName = latest.productName,
                        brandName = latest.brandName
                    )
                    voiceManager.speakText("New Pre-Order Request received from ${latest.customerName} for ${latest.productName}.")
                }
                if (isAdminDevice) {
                    markPreOrdersNotified(merged.map { it.id })
                }
                // Notify customer if Admin updated an existing request remotely
                val myCustId = _currentCustomer.value?.id
                merged.forEach { cur ->
                    val prev = beforeSnapshot[cur.id]
                    if (prev != null &&
                        (prev.status != cur.status || (prev.adminResponse != cur.adminResponse && cur.adminResponse.isNotBlank())) &&
                        (myCustId == null || cur.customerId == myCustId)
                    ) {
                        ShopNotificationHelper.notifyPreOrderReply(
                            context = getApplication(),
                            requestId = cur.id,
                            productName = cur.productName,
                            statusLabel = cur.status.label
                        )
                    }
                }
            } else if (isAdminDevice) {
                // When Admin manually pulls or opens Pre-Orders tab, mark already-fetched rows as seen
                markPreOrdersNotified(merged.map { it.id })
            }
        }
        return res
    }

    fun syncPreOrdersNow(onComplete: ((Boolean, String) -> Unit)? = null) {
        viewModelScope.launch {
            if (repository.supabaseSync.isPlaceholderConfig()) {
                onComplete?.invoke(
                    false,
                    "⚠️ Supabase not connected yet. Open Cloud Sync tab, connect Project URL & Key, then tap Refresh."
                )
                return@launch
            }
            _isRefreshing.value = true
            val pendingPreOrderIds = _offlineQueue.value
                .filter { it.type == OfflineActionType.PREORDER_SYNC }
                .map { it.referenceId }
                .toSet()
            val res = syncPreOrdersWithCloudInternal(
                preferLocalIds = pendingPreOrderIds,
                notifyOnNewRemote = false
            )
            _isRefreshing.value = false
            res.onSuccess { list ->
                if (pendingPreOrderIds.isNotEmpty()) {
                    val remaining = _offlineQueue.value.filterNot { it.type == OfflineActionType.PREORDER_SYNC }
                    _offlineQueue.value = remaining
                    persistOfflineQueue(remaining)
                }
                onComplete?.invoke(true, "✅ Refreshed ${list.size} Pre-Order request(s) from Cloud.")
            }.onFailure { err ->
                onComplete?.invoke(false, "Saved locally. Cloud sync note: ${err.message ?: "Connect Supabase first"}")
            }
        }
    }

    fun submitPreOrderRequest(
        productName: String,
        brandName: String,
        category: String = "Clothes",
        preferredSize: String = "Standard",
        preferredColor: String = "Any",
        targetBudget: Double = 0.0,
        description: String = "",
        photoUrl: String = "",
        customerNameOverride: String = "",
        customerPhoneOverride: String = "",
        quantity: Int = 1,
        deliveryAddress: String = ""
    ): Boolean {
        val currentCust = _currentCustomer.value
        val savedInfo = _savedDeliveryInfo.value
        val resolvedName = customerNameOverride.trim().ifBlank {
            currentCust?.fullName?.takeIf { it.isNotBlank() }
                ?: savedInfo.fullName.takeIf { it.isNotBlank() }
                ?: "Valued Customer"
        }
        val resolvedPhone = customerPhoneOverride.trim().ifBlank {
            currentCust?.phoneNumber?.takeIf { it.isNotBlank() }
                ?: savedInfo.phoneNumber.takeIf { it.isNotBlank() }
                ?: ""
        }
        val resolvedDeliveryAddress = deliveryAddress.trim().ifBlank {
            currentCust?.deliveryAddress?.takeIf { it.isNotBlank() }
                ?: savedInfo.deliveryAddress.takeIf { it.isNotBlank() }
                ?: ""
        }
        val resolvedDigits = resolvedPhone.filter { it.isDigit() }
        val matchedCustomerId = currentCust?.id ?: allCustomers.value.firstOrNull { c ->
            val cDigits = c.phoneNumber.filter { it.isDigit() }
            val phoneMatch = resolvedDigits.length >= 7 && cDigits.length >= 7 &&
                resolvedDigits.takeLast(minOf(10, resolvedDigits.length)) == cDigits.takeLast(minOf(10, cDigits.length))
            val nameMatch = resolvedName.isNotBlank() && resolvedName != "Valued Customer" &&
                c.fullName.equals(resolvedName, ignoreCase = true)
            phoneMatch || nameMatch
        }?.id ?: "guest"

        val req = com.example.data.model.PreOrderRequest(
            id = "REQ-${java.util.UUID.randomUUID().toString().take(6).uppercase()}",
            customerId = matchedCustomerId,
            customerName = resolvedName,
            customerPhone = resolvedPhone,
            productName = productName.trim(),
            brandName = brandName.trim(),
            category = category,
            preferredSize = preferredSize.ifBlank { "Standard" },
            preferredColor = preferredColor.ifBlank { "Any" },
            quantity = quantity.coerceAtLeast(1),
            deliveryAddress = resolvedDeliveryAddress,
            targetBudget = targetBudget,
            description = description.trim(),
            photoUrl = photoUrl,
            status = com.example.data.model.PreOrderStatus.PENDING,
            createdAt = System.currentTimeMillis(),
            fulfillmentSource = com.example.data.model.PreOrderFulfillmentSource.ADMIN_DIRECT,
            offlinePaymentStatus = com.example.data.model.OfflinePreOrderPaymentStatus.PENDING_OFFLINE,
            paymentChannel = "OFFLINE_ONLY"
        )
        val updated = (listOf(req) + _preOrderRequests.value).distinctBy { it.id }
        _preOrderRequests.value = updated
        persistPreOrderRequests(updated)
        if (savedInfo.phoneNumber.isBlank() && resolvedPhone.isNotBlank()) {
            persistDeliveryInfoLocally(
                fullName = resolvedName.takeIf { it != "Valued Customer" },
                phoneNumber = resolvedPhone
            )
        }
        voiceManager.speakText("Special Pre-Order Request submitted for ${productName.trim()} by ${brandName.trim()}.")

        viewModelScope.launch {
            var workingReq = req
            if (photoUrl.isNotBlank() && !photoUrl.startsWith("http", ignoreCase = true)) {
                val uploadedUrl = repository.persistReturnProofImage(req.id, photoUrl)
                if (uploadedUrl.isNotBlank() && uploadedUrl != photoUrl) {
                    workingReq = req.copy(photoUrl = uploadedUrl)
                    val refreshedList = _preOrderRequests.value.map { if (it.id == req.id) workingReq else it }
                    _preOrderRequests.value = refreshedList
                    persistPreOrderRequests(refreshedList)
                }
            }
            val isAdminLocal = isKnownAdminDevice()
            if (isAdminLocal) {
                markPreOrdersNotified(listOf(workingReq.id))
                ShopNotificationHelper.notifyAdminNewPreOrder(
                    context = getApplication(),
                    requestId = workingReq.id,
                    customerName = workingReq.customerName,
                    productName = workingReq.productName,
                    brandName = workingReq.brandName
                )
                voiceManager.speakText("Admin Alert: New Pre-Order request from ${workingReq.customerName} for ${workingReq.productName}.")
            }
            val isUnconfiguredCloud = repository.supabaseSync.isPlaceholderConfig()
            val syncRes = if (isUnconfiguredCloud) {
                Result.failure(Exception("Supabase not configured on this device yet"))
            } else {
                syncPreOrdersWithCloudInternal(
                    preferLocalIds = setOf(workingReq.id),
                    notifyOnNewRemote = false
                )
            }
            startLiveCallSignalingIfConfigured()
            liveCallClient.sendSignal(
                "PRE_ORDER",
                "global_preorders",
                JSONObject().apply {
                    put("id", workingReq.id)
                    put("customerName", workingReq.customerName)
                    put("customerPhone", workingReq.customerPhone)
                    put("productName", workingReq.productName)
                    put("brandName", workingReq.brandName)
                }
            )
            if (isUnconfiguredCloud || syncRes.isFailure || !isOnline.value) {
                enqueueOfflineAction(
                    type = OfflineActionType.PREORDER_SYNC,
                    referenceId = workingReq.id,
                    summary = "Pre-Order ${workingReq.id}: ${workingReq.productName}"
                )
            } else if (_offlineQueue.value.any { it.referenceId == workingReq.id && it.type == OfflineActionType.PREORDER_SYNC }) {
                val cleanedQueue = _offlineQueue.value.filterNot {
                    it.referenceId == workingReq.id && it.type == OfflineActionType.PREORDER_SYNC
                }
                _offlineQueue.value = cleanedQueue
                persistOfflineQueue(cleanedQueue)
            }
        }
        return true
    }

    fun updatePreOrderResponse(
        requestId: String,
        adminResponseText: String = "",
        quotedPrice: Double = 0.0,
        status: com.example.data.model.PreOrderStatus = com.example.data.model.PreOrderStatus.PROCESSING,
        fulfillmentSource: com.example.data.model.PreOrderFulfillmentSource? = null,
        internalSourcedPartnerId: String? = null,
        internalSourcedPartnerName: String? = null,
        offlinePaymentStatus: com.example.data.model.OfflinePreOrderPaymentStatus? = null,
        adminNotes: String? = null
    ) {
        var updatedProductName = ""
        val updated = _preOrderRequests.value.map { req ->
            if (req.id == requestId) {
                updatedProductName = req.productName
                val nextSource = fulfillmentSource ?: req.fulfillmentSource
                val nextPartnerId = if (nextSource == com.example.data.model.PreOrderFulfillmentSource.ADMIN_DIRECT) {
                    ""
                } else {
                    internalSourcedPartnerId ?: req.internalSourcedPartnerId
                }
                val nextPartnerName = if (nextSource == com.example.data.model.PreOrderFulfillmentSource.ADMIN_DIRECT) {
                    ""
                } else {
                    internalSourcedPartnerName ?: req.internalSourcedPartnerName
                }
                req.copy(
                    adminResponse = adminResponseText,
                    adminQuotedPrice = quotedPrice,
                    status = status,
                    fulfillmentSource = nextSource,
                    internalSourcedPartnerId = nextPartnerId,
                    internalSourcedPartnerName = nextPartnerName,
                    offlinePaymentStatus = offlinePaymentStatus ?: req.offlinePaymentStatus,
                    paymentChannel = "OFFLINE_ONLY",
                    adminNotes = adminNotes ?: req.adminNotes
                )
            } else req
        }
        _preOrderRequests.value = updated
        persistPreOrderRequests(updated)
        voiceManager.speakText("Pre-order request $requestId has been updated by Admin.")
        if (updatedProductName.isNotBlank()) {
            ShopNotificationHelper.notifyPreOrderReply(
                context = getApplication(),
                requestId = requestId,
                productName = updatedProductName,
                statusLabel = status.label
            )
            val preReq = updated.find { it.id == requestId }
            dispatchSupabasePushNotification(
                title = "Pre-Order Update: $updatedProductName",
                body = "Status updated to: ${status.label}${if (adminResponseText.isNotBlank()) " — $adminResponseText" else ""}",
                category = "PRE_ORDER",
                referenceId = requestId,
                dedupKey = "preorder_${requestId}_${status.label}",
                targetCustomerId = preReq?.customerId.orEmpty(),
                targetPhone = preReq?.customerPhone.orEmpty(),
                audience = "CUSTOMER"
            )
        }
        viewModelScope.launch {
            syncPreOrdersWithCloudInternal(preferLocalIds = setOf(requestId))
            startLiveCallSignalingIfConfigured()
            liveCallClient.sendSignal(
                "PRE_ORDER",
                "global_preorders",
                JSONObject().apply { put("id", requestId) }
            )
        }
    }

    fun submitCustomerPreOrderReply(requestId: String, replyText: String) {
        val updated = _preOrderRequests.value.map { req ->
            if (req.id == requestId) {
                req.copy(customerReply = replyText.trim())
            } else req
        }
        _preOrderRequests.value = updated
        persistPreOrderRequests(updated)
        voiceManager.speakText("New customer reply received for request $requestId.")
        viewModelScope.launch {
            syncPreOrdersWithCloudInternal(preferLocalIds = setOf(requestId))
            startLiveCallSignalingIfConfigured()
            liveCallClient.sendSignal(
                "PRE_ORDER",
                "global_preorders",
                JSONObject().apply { put("id", requestId) }
            )
        }
    }

    // Wishlist State (persisted in user profile within Supabase)
    private val _wishlistIds = MutableStateFlow<Set<String>>(emptySet())
    val wishlistIds: StateFlow<Set<String>> = _wishlistIds.asStateFlow()

    val wishlistProducts: StateFlow<List<Product>> = combine(allProducts, _wishlistIds) { products, ids ->
        products.filter { it.id in ids }.distinctBy { it.id }
    }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val wishlistCount: StateFlow<Int> = combine(_wishlistIds) { ids ->
        ids.first().size
    }.stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    private fun defaultDeliveryOptions(): List<DeliveryOption> {
        val vipPrice = adminPrefs.getFloat("store_vip_package_price", 5000.0f).toDouble().coerceAtLeast(0.0)
        val vipRules = adminPrefs.getString(
            "store_vip_package_rules",
            "Curated luxury gift wrapping, fragile-care handling & priority concierge delivery for special locations."
        ).orEmpty()
        return listOf(
            DeliveryOption(
                id = "cond_pickup",
                title = "Pickup Station Delivery",
                price = 1500.0,
                description = "Collect at your selected Nigerian State pickup hub (no home courier surcharge).",
                rules = "Valid ID & 4-digit Pickup OTP required at station."
            ),
            DeliveryOption(
                id = "cond_doorstep",
                title = "Standard Doorstep Delivery",
                price = 3000.0,
                description = "1–3 business days doorstep dispatch within your selected Zone Tier.",
                rules = "Rider verifies 4-digit Customer Delivery OTP upon handover."
            ),
            DeliveryOption(
                id = "cond_express",
                title = "Express Same-Day Delivery",
                price = 5000.0,
                description = "Priority same-day courier dispatch for urgent orders placed before 2:00 PM.",
                rules = "Subject to active Zone A/B dispatch slot availability."
            ),
            DeliveryOption(
                id = "cond_vip",
                title = "VIP Special Package (Gifts & Souvenirs for Special Locations)",
                price = vipPrice,
                description = "Admin-configured bespoke gift/souvenir concierge packaging & special venue delivery.",
                rules = vipRules
            )
        )
    }

    private fun loadPersistedDeliveryOptions(): List<DeliveryOption> {
        val defaults = defaultDeliveryOptions()
        val raw = adminPrefs.getString("delivery_options_json", null) ?: return defaults
        return try {
            val arr = JSONArray(raw)
            val parsed = (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val id = obj.optString("id", "").trim()
                val title = obj.optString("title", "").trim()
                if (id.isBlank() || title.isBlank()) return@mapNotNull null
                val defMatch = defaults.find { it.id == id }
                DeliveryOption(
                    id = id,
                    title = title,
                    price = obj.optDouble("price", 0.0).coerceAtLeast(0.0),
                    description = obj.optString("description", defMatch?.description.orEmpty()),
                    rules = obj.optString("rules", defMatch?.rules.orEmpty())
                )
            }
            if (parsed.none { it.id == "cond_pickup" }) {
                persistDeliveryOptions(defaults)
                defaults
            } else {
                val mergedDefaults = defaults.map { def -> parsed.find { it.id == def.id } ?: def }
                val defaultIds = defaults.map { it.id }.toSet()
                val customAdded = parsed.filter { it.id !in defaultIds }
                mergedDefaults + customAdded
            }
        } catch (_: Exception) {
            defaults
        }
    }

    private fun persistDeliveryOptions(list: List<DeliveryOption>) {
        val arr = JSONArray()
        list.forEach { opt ->
            arr.put(JSONObject().apply {
                put("id", opt.id)
                put("title", opt.title)
                put("price", opt.price)
                put("description", opt.description)
                put("rules", opt.rules)
            })
        }
        adminPrefs.edit().putString("delivery_options_json", arr.toString()).apply()
    }

    // Delivery Options / Conditions (4 Nigerian Delivery Conditions + Admin-Configurable VIP + Custom)
    private val _deliveryOptions = MutableStateFlow(loadPersistedDeliveryOptions())
    val deliveryOptions: StateFlow<List<DeliveryOption>> = _deliveryOptions.asStateFlow()

    private fun loadBooleanMapPrefs(key: String): Map<String, Boolean> {
        val raw = adminPrefs.getString(key, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { k -> put(k, obj.optBoolean(k, false)) }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun persistBooleanMapPrefs(key: String, map: Map<String, Boolean>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        adminPrefs.edit().putString(key, obj.toString()).apply()
    }

    private val _deliveryOptionFeeLocks = MutableStateFlow(loadBooleanMapPrefs("delivery_option_fee_locks_json"))
    val deliveryOptionFeeLocks: StateFlow<Map<String, Boolean>> = _deliveryOptionFeeLocks.asStateFlow()

    fun setDeliveryOptionFeeLocked(optionId: String, locked: Boolean) {
        val next = _deliveryOptionFeeLocks.value.toMutableMap().apply { put(optionId, locked) }
        _deliveryOptionFeeLocks.value = next
        persistBooleanMapPrefs("delivery_option_fee_locks_json", next)
    }

    fun toggleDeliveryOptionFeeLock(optionId: String): Boolean {
        val nextState = !(_deliveryOptionFeeLocks.value[optionId] ?: false)
        setDeliveryOptionFeeLocked(optionId, nextState)
        return nextState
    }

    private val _selectedDeliveryConditionId = MutableStateFlow(
        adminPrefs.getString("selected_delivery_condition_id", "cond_pickup") ?: "cond_pickup"
    )
    val selectedDeliveryConditionId: StateFlow<String> = _selectedDeliveryConditionId.asStateFlow()

    fun selectDeliveryCondition(conditionId: String) {
        val match = _deliveryOptions.value.firstOrNull { it.id == conditionId } ?: _deliveryOptions.value.first()
        _selectedDeliveryConditionId.value = match.id
        adminPrefs.edit().putString("selected_delivery_condition_id", match.id).apply()
        val zonePool = _deliveryZones.value
        val correspondingZone = if (match.id == "cond_pickup") {
            zonePool.firstOrNull { it.id == "zone_pickup" } ?: DeliveryZoneHelper.zones.first()
        } else {
            DeliveryZoneHelper.findZoneForStation(selectedPickupStation.value, zonePool)
        }
        selectDeliveryZone(correspondingZone)
    }

    fun updateDeliveryOption(
        id: String,
        newTitle: String,
        newPrice: Double,
        newRules: String? = null,
        newDescription: String? = null
    ) {
        val safePrice = newPrice.coerceAtLeast(0.0)
        val cleanRules = newRules?.trim()
        val cleanDesc = newDescription?.trim()
        val updated = _deliveryOptions.value.map { opt ->
            if (opt.id == id) {
                opt.copy(
                    title = newTitle.trim().ifBlank { opt.title },
                    price = safePrice,
                    description = cleanDesc ?: opt.description,
                    rules = cleanRules ?: opt.rules
                )
            } else opt
        }
        _deliveryOptions.value = updated
        persistDeliveryOptions(updated)
        if (id == "cond_vip") {
            adminPrefs.edit().putFloat("store_vip_package_price", safePrice.toFloat()).apply()
            if (cleanRules != null) {
                adminPrefs.edit().putString("store_vip_package_rules", cleanRules).apply()
            }
            updateStoreProfile(
                _storeProfile.value.copy(
                    vipPackagePriceNaira = safePrice,
                    vipPackageRules = cleanRules ?: _storeProfile.value.vipPackageRules
                ),
                syncToCloud = true
            )
        }
    }

    fun addDeliveryOption(
        title: String,
        price: Double,
        description: String = "",
        rules: String = ""
    ): DeliveryOption? {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return null
        val created = DeliveryOption(
            id = "cond_custom_${UUID.randomUUID().toString().take(6).lowercase()}",
            title = cleanTitle,
            price = price.coerceAtLeast(0.0),
            description = description.trim(),
            rules = rules.trim()
        )
        val updated = _deliveryOptions.value + created
        _deliveryOptions.value = updated
        persistDeliveryOptions(updated)
        return created
    }

    fun deleteDeliveryOption(id: String) {
        if (id == "cond_pickup") return
        val updated = _deliveryOptions.value.filterNot { it.id == id }
        if (updated.isNotEmpty()) {
            _deliveryOptions.value = updated
            persistDeliveryOptions(updated)
            if (_selectedDeliveryConditionId.value == id) {
                selectDeliveryCondition(updated.first().id)
            }
        }
    }

    fun updateVipPackageConfig(priceNaira: Double, rules: String) {
        val cleanPrice = priceNaira.coerceAtLeast(0.0)
        val cleanRules = rules.trim().ifBlank {
            "Admin-configurable VIP gift/souvenir wrapping, ribbon, and direct curated delivery to special locations."
        }
        adminPrefs.edit()
            .putFloat("store_vip_package_price", cleanPrice.toFloat())
            .putString("store_vip_package_rules", cleanRules)
            .apply()
        val updatedOpts = _deliveryOptions.value.map { opt ->
            if (opt.id == "cond_vip") opt.copy(price = cleanPrice, rules = cleanRules) else opt
        }
        _deliveryOptions.value = updatedOpts
        persistDeliveryOptions(updatedOpts)
        updateStoreProfile(
            _storeProfile.value.copy(
                vipPackagePriceNaira = cleanPrice,
                vipPackageRules = cleanRules
            ),
            syncToCloud = true
        )
    }

    // Admin Editable & Activatable Flat Shipping Fee
    private val _flatShippingFeeConfig = MutableStateFlow(
        FlatShippingFeeConfig(
            amount = adminPrefs.getFloat("flat_shipping_fee_amount", 0.0f).toDouble().coerceAtLeast(0.0),
            isActive = adminPrefs.getBoolean("flat_shipping_fee_active", false)
        )
    )
    val flatShippingFeeConfig: StateFlow<FlatShippingFeeConfig> = _flatShippingFeeConfig.asStateFlow()

    private val _isFlatShippingFeeLocked = MutableStateFlow(
        adminPrefs.getBoolean("lock_flat_shipping_fee", false)
    )
    val isFlatShippingFeeLocked: StateFlow<Boolean> = _isFlatShippingFeeLocked.asStateFlow()

    fun setFlatShippingFeeLocked(locked: Boolean) {
        _isFlatShippingFeeLocked.value = locked
        adminPrefs.edit().putBoolean("lock_flat_shipping_fee", locked).apply()
    }

    fun toggleFlatShippingFeeLock(): Boolean {
        val next = !_isFlatShippingFeeLocked.value
        setFlatShippingFeeLocked(next)
        return next
    }

    fun updateFlatShippingFee(amount: Double, isActive: Boolean) {
        val cleanAmount = amount.coerceAtLeast(0.0)
        val updated = FlatShippingFeeConfig(amount = cleanAmount, isActive = isActive)
        _flatShippingFeeConfig.value = updated
        adminPrefs.edit()
            .putFloat("flat_shipping_fee_amount", cleanAmount.toFloat())
            .putBoolean("flat_shipping_fee_active", isActive)
            .apply()
    }

    // Refresh / Syncing state
    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    // Full Screen Mode
    private val _isFullScreen = MutableStateFlow(false)
    val isFullScreen: StateFlow<Boolean> = _isFullScreen.asStateFlow()

    fun toggleFullScreen() {
        _isFullScreen.value = !_isFullScreen.value
    }

    fun setFullScreen(enabled: Boolean) {
        _isFullScreen.value = enabled
    }

    // Standard Vertical Scrolling Modes (Grid & Horizontal Shelves)
    private val _catalogBrowseMode = MutableStateFlow(CatalogBrowseMode.CAROUSEL_AND_GRID)
    val catalogBrowseMode: StateFlow<CatalogBrowseMode> = _catalogBrowseMode.asStateFlow()

    fun setCatalogBrowseMode(mode: CatalogBrowseMode) {
        _catalogBrowseMode.value = if (mode == CatalogBrowseMode.WIDE_MATRIX_2D) {
            CatalogBrowseMode.CAROUSEL_AND_GRID
        } else {
            mode
        }
        _isWideDualAxisMode.value = false
    }

    private val _isWideDualAxisMode = MutableStateFlow(false)
    val isWideDualAxisMode: StateFlow<Boolean> = _isWideDualAxisMode.asStateFlow()

    fun toggleWideDualAxisMode() {
        _isWideDualAxisMode.value = false
    }

    fun setWideDualAxisMode(enabled: Boolean) {
        _isWideDualAxisMode.value = false
    }

    // Customer Account Shortcut & Vertical Menu Destination
    private val _customerAccountDestination = MutableStateFlow(CustomerAccountDestination.MENU)
    val customerAccountDestination: StateFlow<CustomerAccountDestination> = _customerAccountDestination.asStateFlow()

    val customerNotifications: StateFlow<List<com.example.util.CustomerNotificationItem>> =
        ShopNotificationHelper.customerNotifications

    val customerNotificationCount: StateFlow<Int> =
        ShopNotificationHelper.unreadCustomerNotificationCount

    fun refreshCustomerNotifications() {
        ShopNotificationHelper.refreshCustomerNotifications(getApplication())
    }

    fun markAllCustomerNotificationsRead() {
        ShopNotificationHelper.markAllCustomerNotificationsRead(getApplication())
    }

    fun markCustomerNotificationRead(notificationId: String) {
        ShopNotificationHelper.markCustomerNotificationRead(getApplication(), notificationId)
    }

    fun clearCustomerNotifications() {
        ShopNotificationHelper.clearCustomerNotifications(getApplication())
    }

    private val _isSupabasePushRealtimeConnected = MutableStateFlow(false)
    val isSupabasePushRealtimeConnected: StateFlow<Boolean> = _isSupabasePushRealtimeConnected.asStateFlow()

    private val _lastSupabasePushSyncAt = MutableStateFlow(adminPrefs.getLong("last_supabase_push_sync_ms", 0L))
    val lastSupabasePushSyncAt: StateFlow<Long> = _lastSupabasePushSyncAt.asStateFlow()

    private fun isSupabasePushTargetedToThisDevice(
        audience: String,
        targetCustomerId: String,
        targetPhone: String,
        targetEmail: String
    ): Boolean {
        val isAdminDevice = _isAdminUnlocked.value || (_currentCustomer.value?.isAdmin == true) || isKnownAdminDevice()
        if (audience.equals("ADMIN", ignoreCase = true)) {
            return isAdminDevice
        }
        if (audience.equals("ALL", ignoreCase = true)) return true

        val myCust = _currentCustomer.value
        val myId = myCust?.id?.trim().orEmpty().ifBlank { adminPrefs.getString("saved_cust_id", "").orEmpty() }
        val myEmail = myCust?.email?.trim().orEmpty().ifBlank { adminPrefs.getString("saved_cust_email", "").orEmpty() }
        val myPhoneDigits = (myCust?.phoneNumber?.ifBlank { _savedDeliveryInfo.value.phoneNumber } ?: _savedDeliveryInfo.value.phoneNumber)
            .filter { it.isDigit() }
            .takeLast(10)
        val cleanTargetPhone = targetPhone.filter { it.isDigit() }.takeLast(10)
        val noExplicitTarget = targetCustomerId.isBlank() && cleanTargetPhone.isBlank() && targetEmail.isBlank()
        if (noExplicitTarget) return true
        return (myId.isNotBlank() && targetCustomerId.trim() == myId) ||
            (myPhoneDigits.length >= 7 && cleanTargetPhone == myPhoneDigits) ||
            (myEmail.isNotBlank() && targetEmail.trim().equals(myEmail, ignoreCase = true))
    }

    fun dispatchSupabasePushNotification(
        title: String,
        body: String,
        category: String = "GENERAL",
        referenceId: String = "",
        dedupKey: String = "",
        targetCustomerId: String = "",
        targetPhone: String = "",
        targetEmail: String = "",
        audience: String = "ALL"
    ) {
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        if (cleanTitle.isBlank()) return
        val nowMs = System.currentTimeMillis()
        val resolvedId = "sb_${nowMs}_${kotlin.math.abs((cleanTitle + referenceId + targetPhone).hashCode())}"
        val resolvedDedup = dedupKey.ifBlank { resolvedId }
        val dto = SupabasePushNotificationDto(
            id = resolvedId,
            targetCustomerId = targetCustomerId.trim(),
            targetPhone = targetPhone.trim(),
            targetEmail = targetEmail.trim(),
            audience = audience,
            category = category,
            title = cleanTitle,
            body = cleanBody,
            referenceId = referenceId.trim(),
            dedupKey = resolvedDedup,
            createdAt = nowMs
        )
        viewModelScope.launch {
            if (!repository.supabaseSync.isPlaceholderConfig()) {
                startLiveCallSignalingIfConfigured()
                liveCallClient.sendSignal(
                    "SUPABASE_PUSH",
                    "global_push",
                    JSONObject().apply {
                        put("id", dto.id)
                        put("targetCustomerId", dto.targetCustomerId)
                        put("targetPhone", dto.targetPhone)
                        put("targetEmail", dto.targetEmail)
                        put("audience", dto.audience)
                        put("category", dto.category)
                        put("title", dto.title)
                        put("body", dto.body)
                        put("referenceId", dto.referenceId)
                        put("dedupKey", dto.dedupKey)
                        put("createdAt", dto.createdAt)
                    }
                )
                repository.supabaseSync.pushNotificationToCloud(dto)
            }
        }
    }

    fun sendCustomSupabasePushBroadcast(
        title: String,
        message: String,
        targetPhone: String = "",
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val cleanTitle = title.trim()
        val cleanMsg = message.trim()
        if (cleanTitle.isBlank() || cleanMsg.isBlank()) {
            onComplete(false, "Please enter a push title and message.")
            return
        }
        val cleanPhone = targetPhone.trim()
        val audience = if (cleanPhone.isNotBlank()) "CUSTOMER" else "ALL"
        val nowMs = System.currentTimeMillis()
        if (audience == "ALL" || isSupabasePushTargetedToThisDevice(audience, "", cleanPhone, "")) {
            ShopNotificationHelper.deliverSupabasePushNotification(
                context = getApplication(),
                id = "custom_push_$nowMs",
                dedupKey = "custom_push_${cleanTitle.hashCode()}_${nowMs / 3000L}",
                title = cleanTitle,
                body = cleanMsg,
                category = "GENERAL"
            )
        }
        dispatchSupabasePushNotification(
            title = cleanTitle,
            body = cleanMsg,
            category = "GENERAL",
            dedupKey = "custom_push_${cleanTitle.hashCode()}_${nowMs / 3000L}",
            targetPhone = cleanPhone,
            audience = audience
        )
        onComplete(
            true,
            if (cleanPhone.isNotBlank()) "Sent Supabase Push Alert to $cleanPhone!"
            else "Sent Supabase Instant Push Broadcast to all active customer devices!"
        )
    }

    fun syncSupabasePushNotificationsNow(
        onComplete: ((Int, String) -> Unit)? = null
    ) {
        viewModelScope.launch {
            if (repository.supabaseSync.isPlaceholderConfig()) {
                onComplete?.invoke(0, "Supabase not linked yet.")
                return@launch
            }
            val since = _lastSupabasePushSyncAt.value.takeIf { it > 0L }
                ?: (System.currentTimeMillis() - 7 * 86_400_000L)
            val res = repository.supabaseSync.fetchNotificationsFromCloud(since)
            if (res.isSuccess) {
                val items = res.getOrDefault(emptyList())
                var delivered = 0
                var maxTs = since
                items.forEach { n ->
                    if (n.createdAt > maxTs) maxTs = n.createdAt
                    if (isSupabasePushTargetedToThisDevice(n.audience, n.targetCustomerId, n.targetPhone, n.targetEmail)) {
                        ShopNotificationHelper.deliverSupabasePushNotification(
                            context = getApplication(),
                            id = n.id,
                            dedupKey = n.dedupKey,
                            title = n.title,
                            body = n.body,
                            category = n.category,
                            referenceId = n.referenceId
                        )
                        delivered++
                    }
                }
                if (maxTs > since) {
                    adminPrefs.edit().putLong("last_supabase_push_sync_ms", maxTs).apply()
                    _lastSupabasePushSyncAt.value = maxTs
                }
                onComplete?.invoke(delivered, "Synced $delivered Supabase notification(s).")
            } else {
                onComplete?.invoke(0, res.exceptionOrNull()?.message ?: "Supabase push sync skipped.")
            }
        }
    }

    private val _orderTrackingState = MutableStateFlow(OrderTrackingUiState())
    val orderTrackingState: StateFlow<OrderTrackingUiState> = _orderTrackingState.asStateFlow()

    val customerScopedOrders: StateFlow<List<Order>> = combine(allOrders, _currentCustomer) { orders, customer ->
        if (customer == null) {
            orders
        } else {
            val custPhoneTail = customer.phoneNumber.filter { it.isDigit() }.let {
                if (it.length >= 10) it.takeLast(10) else it
            }
            val custEmail = customer.email.trim().lowercase()
            val matched = orders.filter { ord ->
                (customer.id.isNotBlank() && ord.customerId == customer.id) ||
                    (custPhoneTail.length >= 7 && ord.customerPhone.filter { it.isDigit() }.takeLast(10) == custPhoneTail) ||
                    (custEmail.isNotBlank() && !custEmail.endsWith("@247shopping.local") && !custEmail.endsWith("@ozich.local") && !custEmail.endsWith("@odiya.local") && !custEmail.endsWith("@shoppapp.local") && custEmail != "customer.guest@odiya.store" && custEmail != "customer.guest@shoppapp.store" && ord.customerEmail.trim().lowercase() == custEmail)
            }
            matched.ifEmpty { orders }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _isFollowingStore = MutableStateFlow(adminPrefs.getBoolean("is_following_store", false))
    val isFollowingStore: StateFlow<Boolean> = _isFollowingStore.asStateFlow()

    fun openCustomerAccountShortcut(destination: CustomerAccountDestination = CustomerAccountDestination.MENU) {
        _customerAccountDestination.value = destination
        navigateTo(AppScreen.AUTH)
    }

    fun selectCustomerAccountDestination(destination: CustomerAccountDestination) {
        _customerAccountDestination.value = destination
    }

    fun openOrderTracking(orderId: String? = null) {
        _customerAccountDestination.value = CustomerAccountDestination.ORDER_TRACKING
        if (!orderId.isNullOrBlank()) {
            _orderTrackingState.value = _orderTrackingState.value.copy(
                query = orderId.trim(),
                focusedOrderId = orderId.trim(),
                hasActiveSearch = true
            )
            navigateTo(AppScreen.AUTH)
            searchAndTrackOrderFromSupabase(orderId.trim())
        } else {
            _orderTrackingState.value = _orderTrackingState.value.copy(
                focusedOrderId = null
            )
            navigateTo(AppScreen.AUTH)
            refreshCustomerOrderTracking()
        }
    }

    fun updateOrderTrackingQuery(query: String) {
        _orderTrackingState.value = _orderTrackingState.value.copy(
            query = query,
            errorMessage = null
        )
    }

    fun setOrderTrackingFilter(filter: OrderTrackingFilter) {
        _orderTrackingState.value = _orderTrackingState.value.copy(selectedFilter = filter)
    }

    fun clearOrderTrackingSearch() {
        _orderTrackingState.value = _orderTrackingState.value.copy(
            query = "",
            focusedOrderId = null,
            searchedOrders = emptyList(),
            hasActiveSearch = false,
            errorMessage = null
        )
        refreshCustomerOrderTracking()
    }

    fun refreshCustomerOrderTracking(focusOrderId: String? = null) {
        viewModelScope.launch {
            _orderTrackingState.value = _orderTrackingState.value.copy(
                isLoading = true,
                errorMessage = null,
                focusedOrderId = focusOrderId ?: _orderTrackingState.value.focusedOrderId
            )
            val cust = _currentCustomer.value
            val phone = cust?.phoneNumber?.ifBlank { _savedDeliveryInfo.value.phoneNumber } ?: _savedDeliveryInfo.value.phoneNumber
            val result = repository.refreshCustomerOrdersFromSupabase(
                customerId = cust?.id.orEmpty(),
                customerPhone = phone,
                customerEmail = cust?.email.orEmpty()
            )
            val enriched = result.orders.map { enrichOrderWithCreditState(it) }
            if (result.syncedFromSupabase) {
                _isSupabaseConnected.value = true
                _lastSyncTimestamp.value = result.syncedAtMillis
            }
            val currentSearch = _orderTrackingState.value
            _orderTrackingState.value = currentSearch.copy(
                isLoading = false,
                isLiveSynced = result.syncedFromSupabase,
                lastSyncedAtMillis = result.syncedAtMillis,
                statusBanner = result.message,
                searchedOrders = if (currentSearch.hasActiveSearch) {
                    val q = currentSearch.query.trim().lowercase()
                    enriched.filter {
                        it.orderId.lowercase().contains(q) ||
                            it.paymentReference.lowercase().contains(q) ||
                            it.customerPhone.lowercase().contains(q)
                    }
                } else {
                    emptyList()
                }
            )
        }
    }

    fun searchAndTrackOrderFromSupabase(query: String = _orderTrackingState.value.query) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) {
            clearOrderTrackingSearch()
            return
        }
        viewModelScope.launch {
            _orderTrackingState.value = _orderTrackingState.value.copy(
                query = cleanQuery,
                isLoading = true,
                hasActiveSearch = true,
                errorMessage = null
            )
            val res = repository.trackOrdersByQueryFromSupabase(cleanQuery)
            val enriched = res.orders.map { enrichOrderWithCreditState(it) }
            if (res.syncedFromSupabase) {
                _isSupabaseConnected.value = true
                _lastSyncTimestamp.value = res.syncedAtMillis
            }
            _orderTrackingState.value = _orderTrackingState.value.copy(
                isLoading = false,
                isLiveSynced = res.syncedFromSupabase,
                lastSyncedAtMillis = res.syncedAtMillis,
                statusBanner = res.message,
                searchedOrders = enriched,
                focusedOrderId = enriched.firstOrNull()?.orderId
            )
        }
    }

    fun refreshSingleOrderTracking(orderId: String, onDone: ((Boolean, String) -> Unit)? = null) {
        viewModelScope.launch {
            _orderTrackingState.value = _orderTrackingState.value.copy(
                isLoading = true,
                focusedOrderId = orderId
            )
            val res = repository.refreshSingleOrderFromSupabase(orderId)
            val enriched = res.orders.map { enrichOrderWithCreditState(it) }
            if (res.syncedFromSupabase) {
                _isSupabaseConnected.value = true
                _lastSyncTimestamp.value = res.syncedAtMillis
            }
            val prevSearched = _orderTrackingState.value.searchedOrders
            val updatedSearched = if (enriched.isNotEmpty() && _orderTrackingState.value.hasActiveSearch) {
                val updatedOrder = enriched.first()
                if (prevSearched.any { it.orderId == updatedOrder.orderId }) {
                    prevSearched.map { if (it.orderId == updatedOrder.orderId) updatedOrder else it }
                } else {
                    listOf(updatedOrder) + prevSearched
                }
            } else {
                prevSearched
            }
            _orderTrackingState.value = _orderTrackingState.value.copy(
                isLoading = false,
                isLiveSynced = res.syncedFromSupabase,
                lastSyncedAtMillis = res.syncedAtMillis,
                statusBanner = res.message,
                searchedOrders = updatedSearched
            )
            onDone?.invoke(res.syncedFromSupabase, res.message)
        }
    }

    fun toggleFollowStore(): Boolean {
        val next = !_isFollowingStore.value
        _isFollowingStore.value = next
        adminPrefs.edit().putBoolean("is_following_store", next).apply()
        return next
    }

    // Admin Security Settings (Password protected access)
    private val _adminPassword = MutableStateFlow(
        adminPrefs.getString("admin_password", "admin123")?.ifBlank { "admin123" } ?: "admin123"
    )
    val adminPassword: StateFlow<String> = _adminPassword.asStateFlow()

    private val _isAdminUnlocked = MutableStateFlow(false)
    val isAdminUnlocked: StateFlow<Boolean> = _isAdminUnlocked.asStateFlow()

    private val _adminSelectedTab = MutableStateFlow(0)
    val adminSelectedTab: StateFlow<Int> = _adminSelectedTab.asStateFlow()

    // False on every app launch so unauthenticated users never see the Admin Control button
    private val _isAdminDeviceAuthorized = MutableStateFlow(false)
    val isAdminDeviceAuthorized: StateFlow<Boolean> = _isAdminDeviceAuthorized.asStateFlow()

    private fun isKnownAdminDevice(): Boolean =
        _isAdminUnlocked.value ||
            (_currentCustomer.value?.isAdmin == true) ||
            adminPrefs.getBoolean("is_known_admin_device", false)

    fun selectAdminTab(tabIndex: Int) {
        _adminSelectedTab.value = tabIndex.coerceIn(0, 14)
    }

    fun openAdminControlRoom(initialTab: Int = 0) {
        _adminSelectedTab.value = initialTab.coerceIn(0, 14)
        navigateTo(AppScreen.ADMIN_CONTROL_ROOM)
    }

    fun setAdminPassword(newPass: String) {
        if (newPass.isNotBlank()) {
            val clean = newPass.trim()
            adminPrefs.edit().putString("admin_password", clean).apply()
            _adminPassword.value = clean
        }
    }

    fun verifyAdminPassword(input: String): Boolean {
        val matches = input.trim() == _adminPassword.value
        if (matches) {
            _isAdminUnlocked.value = true
            _isAdminDeviceAuthorized.value = true
            adminPrefs.edit().putBoolean("is_known_admin_device", true).apply()
        }
        return matches
    }

    internal fun sha256Hex(raw: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun getOrInitAdminActionPinHash(): String {
        val stored = adminPrefs.getString("admin_action_pin_hash", null)?.trim()
        if (!stored.isNullOrBlank()) return stored
        val defaultHash = sha256Hex("2468")
        adminPrefs.edit().putString("admin_action_pin_hash", defaultHash).apply()
        return defaultHash
    }

    fun verifyAdminActionPin(pin: String): Boolean {
        val clean = pin.trim()
        if (clean.length < 4) return false
        return sha256Hex(clean) == getOrInitAdminActionPinHash()
    }

    fun updateAdminActionPin(
        currentPin: String,
        newPin: String,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val cleanNew = newPin.trim()
        if (!verifyAdminActionPin(currentPin)) {
            onResult(false, "Current Admin Override PIN is incorrect.")
            return
        }
        if (cleanNew.length < 4 || !cleanNew.all { it.isDigit() }) {
            onResult(false, "New Admin Override PIN must be 4–8 digits.")
            return
        }
        adminPrefs.edit().putString("admin_action_pin_hash", sha256Hex(cleanNew)).apply()
        recordEscrowAuditLog(
            orderId = "",
            actorRole = "ADMIN",
            actorId = "admin",
            action = "ADMIN_OVERRIDE_PIN_UPDATED",
            summary = "Admin secondary confirmation PIN updated."
        )
        onResult(true, "Admin Override PIN updated securely.")
    }

    fun unlockAdminWithBiometric() {
        _isAdminUnlocked.value = true
        _isAdminDeviceAuthorized.value = true
        adminPrefs.edit().putBoolean("is_known_admin_device", true).apply()
    }

    fun lockAdmin() {
        _isAdminUnlocked.value = false
        _isAdminDeviceAuthorized.value = false
        _isFullScreen.value = false
        adminPrefs.edit().putBoolean("is_admin_device_authorized", false).apply()
    }

    fun hideAdminControlForCustomerMode() {
        _isAdminUnlocked.value = false
        _isAdminDeviceAuthorized.value = false
        _isFullScreen.value = false
        adminPrefs.edit()
            .putBoolean("is_admin_device_authorized", false)
            .putBoolean("is_known_admin_device", false)
            .apply()
        if (_currentScreen.value == AppScreen.ADMIN_CONTROL_ROOM) {
            navigateToHome()
        }
    }

    private fun migrateLegacyStoreBrandPref(key: String): String {
        val raw = adminPrefs.getString(key, "Shoppapp")?.trim().orEmpty()
        val isLegacyBrand = raw.isBlank() ||
            raw.equals("ODIYA", ignoreCase = true) ||
            raw.equals("ODIYA MALL", ignoreCase = true) ||
            raw.equals("OZICH", ignoreCase = true) ||
            raw.equals("24/7 SHOPPING", ignoreCase = true) ||
            raw.equals("24/7 Smart Shop", ignoreCase = true) ||
            raw.equals("DEPROS 24/7 SMART SHOPPING MALL", ignoreCase = true) ||
            raw.equals("DEPROS BOUTIQUE", ignoreCase = true)
        return if (isLegacyBrand) {
            if (raw.isNotBlank() && !raw.equals("Shoppapp", ignoreCase = true)) {
                adminPrefs.edit().putString(key, "Shoppapp").apply()
            }
            "Shoppapp"
        } else {
            raw
        }
    }

    // Store Contact, App Email, Address & Official Payment Accounts (Editable by Admin, reflected app-wide)
    private val _storeProfile = MutableStateFlow(
        StoreProfileConfig(
            storeName = migrateLegacyStoreBrandPref("store_name"),
            tagline = adminPrefs.getString("store_tagline", "Shopping with ease and comfort")?.ifBlank { "Shopping with ease and comfort" } ?: "Shopping with ease and comfort",
            phoneNumber = adminPrefs.getString("store_phone", "") ?: "",
            secondaryPhoneNumber = adminPrefs.getString("store_secondary_phone", "") ?: "",
            whatsappNumber = adminPrefs.getString("store_whatsapp", "") ?: "",
            supportEmail = adminPrefs.getString("store_email", "")?.trim() ?: "",
            storeAddress = adminPrefs.getString("store_address", "") ?: "",
            opayAccountNumber = adminPrefs.getString("store_opay_number", "") ?: "",
            opayAccountName = migrateLegacyStoreBrandPref("store_opay_name"),
            moniepointAccountNumber = adminPrefs.getString("store_moniepoint_number", "") ?: "",
            moniepointAccountName = migrateLegacyStoreBrandPref("store_moniepoint_name"),
            palmpayAccountNumber = adminPrefs.getString("store_palmpay_number", "") ?: "",
            palmpayAccountName = migrateLegacyStoreBrandPref("store_palmpay_name"),
            posTerminalId = adminPrefs.getString("store_pos_terminal_id", "") ?: "",
            posTerminalName = adminPrefs.getString("store_pos_terminal_name", "") ?: "",
            extraBankName = adminPrefs.getString("store_extra_bank_name", "") ?: "",
            extraBankAccountNumber = adminPrefs.getString("store_extra_bank_number", "") ?: "",
            extraBankAccountName = adminPrefs.getString("store_extra_bank_holder", "") ?: "",
            apkDownloadUrl = com.example.util.WebPortalExporter.normalizeApkOrPortalUrl(
                adminPrefs.getString("apk_download_url", "") ?: ""
            ).also { cleanSavedUrl ->
                val rawSavedUrl = adminPrefs.getString("apk_download_url", "") ?: ""
                if (rawSavedUrl != cleanSavedUrl) {
                    adminPrefs.edit().putString("apk_download_url", cleanSavedUrl).apply()
                }
            },
            latestAppVersionCode = adminPrefs.getInt("latest_app_version_code", 1),
            latestAppVersionName = adminPrefs.getString("latest_app_version_name", "1.0")?.ifBlank { "1.0" } ?: "1.0",
            updateReleaseNotes = adminPrefs.getString("update_release_notes", "") ?: "",
            isMaintenanceMode = adminPrefs.getBoolean("store_maintenance_mode", false),
            maintenanceMessage = adminPrefs.getString("store_maintenance_message", "") ?: "",
            maintenanceStartedAt = adminPrefs.getLong("store_maintenance_started_at", 0L),
            paystackPublicKey = run {
                val appCtx = getApplication<Application>()
                val vaultKey = com.example.util.EncryptedKeystoreVault.getSecret(
                    appCtx,
                    "paystack_public_key",
                    adminPrefs.getString("store_paystack_public_key", "") ?: ""
                )
                if (vaultKey.isNotBlank()) vaultKey
                else runCatching { BuildConfig.PAYSTACK_PUBLIC_KEY }
                    .getOrDefault("")
                    .trim()
                    .takeUnless { it.contains("YOUR_PAYSTACK", ignoreCase = true) }
                    .orEmpty()
            },
            paystackCallbackUrl = com.example.data.remote.PaystackGatewayService.sanitizeAndroidCallbackUrl(
                adminPrefs.getString("store_paystack_callback_url", "depros://paystack-callback")
            ),
            paystackEdgeFunctionBaseUrl = adminPrefs.getString("store_paystack_edge_url", "") ?: "",
            paystackCardPaymentEnabled = adminPrefs.getBoolean("store_paystack_card_enabled", true),
            paystackAcceptedCardBrands = adminPrefs.getString("store_paystack_accepted_card_brands", "Mastercard, Verve, Visa")
                ?.ifBlank { "Mastercard, Verve, Visa" } ?: "Mastercard, Verve, Visa",
            paystackPreferredChannels = adminPrefs.getString("store_paystack_preferred_channels", "card,bank,bank_transfer,ussd,qr,payattitude")
                ?.ifBlank { "card,bank,bank_transfer,ussd,qr,payattitude" } ?: "card,bank,bank_transfer,ussd,qr,payattitude",
            payOnArrivalMinNaira = adminPrefs.getFloat("store_poa_min_naira", 2000.0f).toDouble().coerceAtLeast(0.0),
            payOnArrivalMaxNaira = adminPrefs.getFloat("store_poa_max_naira", 200000.0f).toDouble().coerceAtLeast(0.0),
            payOnArrivalEligibleZones = adminPrefs.getString(
                "store_poa_eligible_zones",
                PayOnArrivalEligibilityConfig.DEFAULT_ELIGIBLE_ZONES_CSV
            )?.takeUnless { it.trim().equals("Lagos,Abuja,Rivers,Ogun,Oyo,Kano,Enugu,Pickup Station", ignoreCase = true) }
                ?: PayOnArrivalEligibilityConfig.DEFAULT_ELIGIBLE_ZONES_CSV,
            vipPackagePriceNaira = adminPrefs.getFloat("store_vip_package_price", 5000.0f).toDouble().coerceAtLeast(0.0),
            vipPackageRules = adminPrefs.getString(
                "store_vip_package_rules",
                "Admin-configurable VIP gift/souvenir wrapping, ribbon, and direct curated delivery to special locations."
            )?.ifBlank { "Admin-configurable VIP gift/souvenir wrapping, ribbon, and direct curated delivery to special locations." }
                ?: "Admin-configurable VIP gift/souvenir wrapping, ribbon, and direct curated delivery to special locations.",
            updatedAt = adminPrefs.getLong("store_profile_updated_at", 0L)
        )
    )
    val storeProfile: StateFlow<StoreProfileConfig> = _storeProfile.asStateFlow()

    private val storeProfileSyncMutex = kotlinx.coroutines.sync.Mutex()
    private val forwardedReceiptsSyncMutex = kotlinx.coroutines.sync.Mutex()

    private fun persistStoreProfileLocally(clean: StoreProfileConfig, pendingPush: Boolean?) {
        com.example.util.EncryptedKeystoreVault.putSecret(
            getApplication(),
            "paystack_public_key",
            clean.paystackPublicKey
        )
        val editor = adminPrefs.edit()
            .putString("store_name", clean.storeName)
            .putString("store_tagline", clean.tagline)
            .putString("store_phone", clean.phoneNumber)
            .putString("store_secondary_phone", clean.secondaryPhoneNumber)
            .putString("store_whatsapp", clean.whatsappNumber)
            .putString("store_email", clean.supportEmail)
            .putString("store_address", clean.storeAddress)
            .remove("store_opay_number")
            .remove("store_opay_name")
            .remove("store_moniepoint_number")
            .remove("store_moniepoint_name")
            .remove("store_palmpay_number")
            .remove("store_palmpay_name")
            .putString("store_pos_terminal_id", clean.posTerminalId)
            .putString("store_pos_terminal_name", clean.posTerminalName)
            .putString("store_extra_bank_name", clean.extraBankName)
            .putString("store_extra_bank_number", clean.extraBankAccountNumber)
            .putString("store_extra_bank_holder", clean.extraBankAccountName)
            .putString("apk_download_url", clean.apkDownloadUrl)
            .putInt("latest_app_version_code", clean.latestAppVersionCode)
            .putString("latest_app_version_name", clean.latestAppVersionName)
            .putString("update_release_notes", clean.updateReleaseNotes)
            .putBoolean("store_maintenance_mode", clean.isMaintenanceMode)
            .putString("store_maintenance_message", clean.maintenanceMessage)
            .putLong("store_maintenance_started_at", clean.maintenanceStartedAt)
            .putString("store_paystack_callback_url", clean.paystackCallbackUrl)
            .putString("store_paystack_edge_url", clean.paystackEdgeFunctionBaseUrl)
            .putBoolean("store_paystack_card_enabled", clean.paystackCardPaymentEnabled)
            .putString("store_paystack_accepted_card_brands", clean.paystackAcceptedCardBrands)
            .putString("store_paystack_preferred_channels", clean.paystackPreferredChannels)
            .putFloat("store_poa_min_naira", clean.payOnArrivalMinNaira.toFloat())
            .putFloat("store_poa_max_naira", clean.payOnArrivalMaxNaira.toFloat())
            .putString("store_poa_eligible_zones", clean.payOnArrivalEligibleZones)
            .putFloat("store_vip_package_price", clean.vipPackagePriceNaira.toFloat())
            .putString("store_vip_package_rules", clean.vipPackageRules)
            .putLong("store_profile_updated_at", clean.updatedAt)
            .remove("store_paystack_public_key")
        if (pendingPush != null) {
            editor.putBoolean("store_profile_pending_push", pendingPush)
        }
        editor.apply()
        _storeProfile.value = clean
        val updatedOpts = _deliveryOptions.value.map { opt ->
            if (opt.id == "cond_vip") opt.copy(price = clean.vipPackagePriceNaira.coerceAtLeast(0.0)) else opt
        }
        if (updatedOpts != _deliveryOptions.value) {
            _deliveryOptions.value = updatedOpts
            persistDeliveryOptions(updatedOpts)
        }
        _latestVersionName.value = clean.latestAppVersionName
        _releaseNotes.value = clean.updateReleaseNotes
        _updateDownloadUrl.value = clean.apkDownloadUrl
        if (clean.apkDownloadUrl.isNotBlank() &&
            !com.example.util.WebPortalExporter.isDirectApkReleaseUrl(clean.apkDownloadUrl) &&
            com.example.util.WebPortalExporter.getSavedCustomPortalUrl(getApplication()).isBlank()
        ) {
            com.example.util.WebPortalExporter.saveCustomPortalUrl(getApplication(), clean.apkDownloadUrl)
        }
    }

    fun updateStoreProfile(config: StoreProfileConfig, syncToCloud: Boolean = true) {
        val cleanPaystackPublic = com.example.util.AppDefenseManager.sanitizeTextInput(config.paystackPublicKey, 120)
        val cleanPaystackCallback = com.example.data.remote.PaystackGatewayService.sanitizeAndroidCallbackUrl(
            config.paystackCallbackUrl
        )
        val cleanPaystackEdgeUrl = config.paystackEdgeFunctionBaseUrl.trim().trimEnd('/')
        val effectiveUpdatedAt = if (syncToCloud) {
            System.currentTimeMillis()
        } else {
            config.updatedAt.takeIf { it > 0L } ?: _storeProfile.value.updatedAt
        }
        val clean = config.copy(
            storeName = config.storeName.trim().let { if (it.isBlank() || it.equals("ODIYA", ignoreCase = true)) "Shoppapp" else it },
            tagline = config.tagline.trim().ifBlank { "Shopping with ease and comfort" },
            phoneNumber = config.phoneNumber.trim(),
            secondaryPhoneNumber = config.secondaryPhoneNumber.trim(),
            whatsappNumber = config.whatsappNumber.trim(),
            supportEmail = config.supportEmail.trim(),
            storeAddress = config.storeAddress.trim(),
            opayAccountNumber = "",
            opayAccountName = "Shoppapp",
            moniepointAccountNumber = "",
            moniepointAccountName = "Shoppapp",
            palmpayAccountNumber = "",
            palmpayAccountName = "Shoppapp",
            posTerminalId = config.posTerminalId.trim(),
            posTerminalName = config.posTerminalName.trim(),
            extraBankName = config.extraBankName.trim(),
            extraBankAccountNumber = config.extraBankAccountNumber.trim(),
            extraBankAccountName = config.extraBankAccountName.trim(),
            apkDownloadUrl = com.example.util.WebPortalExporter.normalizeApkOrPortalUrl(config.apkDownloadUrl),
            latestAppVersionCode = config.latestAppVersionCode.coerceAtLeast(1),
            latestAppVersionName = config.latestAppVersionName.trim().ifBlank { "1.0" },
            updateReleaseNotes = config.updateReleaseNotes.trim(),
            maintenanceMessage = config.maintenanceMessage.trim(),
            paystackPublicKey = cleanPaystackPublic,
            paystackCallbackUrl = cleanPaystackCallback,
            paystackEdgeFunctionBaseUrl = cleanPaystackEdgeUrl,
            paystackCardPaymentEnabled = config.paystackCardPaymentEnabled,
            paystackAcceptedCardBrands = config.paystackAcceptedCardBrands.trim().ifBlank { "Mastercard, Verve, Visa" },
            paystackPreferredChannels = config.paystackPreferredChannels.trim().ifBlank { "card,bank,bank_transfer,ussd,qr,payattitude" },
            vipPackagePriceNaira = config.vipPackagePriceNaira.coerceAtLeast(0.0),
            vipPackageRules = config.vipPackageRules.trim().ifBlank {
                "Admin-configurable VIP gift/souvenir wrapping, ribbon, and direct curated delivery to special locations."
            },
            updatedAt = effectiveUpdatedAt
        )
        persistStoreProfileLocally(clean, pendingPush = if (syncToCloud) true else null)
        if (syncToCloud && !repository.supabaseSync.isPlaceholderConfig()) {
            viewModelScope.launch {
                syncStoreProfileWithCloudInternal(preferLocal = true)
            }
        }
    }

    private suspend fun syncStoreProfileWithCloudInternal(preferLocal: Boolean = false): Result<StoreProfileConfig> {
        if (repository.supabaseSync.isPlaceholderConfig()) {
            return Result.success(_storeProfile.value)
        }
        return storeProfileSyncMutex.withLock {
            val pendingPush = adminPrefs.getBoolean("store_profile_pending_push", false)
            val res = repository.supabaseSync.syncStoreProfileWithCloud(
                localProfile = _storeProfile.value,
                preferLocal = preferLocal || pendingPush
            )
            res.onSuccess { synced ->
                val clean = synced.copy(
                    storeName = synced.storeName.trim().let { if (it.isBlank() || it.equals("ODIYA", ignoreCase = true)) "Shoppapp" else it },
                    tagline = synced.tagline.trim().ifBlank { "Shopping with ease and comfort" },
                    opayAccountNumber = "",
                    opayAccountName = "Shoppapp",
                    moniepointAccountNumber = "",
                    moniepointAccountName = "Shoppapp",
                    palmpayAccountNumber = "",
                    palmpayAccountName = "Shoppapp",
                    paystackCallbackUrl = com.example.data.remote.PaystackGatewayService.sanitizeAndroidCallbackUrl(
                        synced.paystackCallbackUrl
                    ),
                    paystackAcceptedCardBrands = synced.paystackAcceptedCardBrands.trim().ifBlank { "Mastercard, Verve, Visa" },
                    paystackPreferredChannels = synced.paystackPreferredChannels.trim().ifBlank { "card,bank,bank_transfer,ussd,qr,payattitude" },
                    vipPackagePriceNaira = synced.vipPackagePriceNaira.coerceAtLeast(0.0)
                )
                persistStoreProfileLocally(clean, pendingPush = false)
                if (!preferLocal) {
                    evaluateAppUpdateStatusAndNotify(showPopupIfNew = true)
                }
            }
            res
        }
    }

    fun savePermanentShareUrl(rawUrl: String): String {
        val ctx = getApplication<Application>()
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            com.example.util.WebPortalExporter.saveCustomPortalUrl(ctx, "")
            return ""
        }
        val cleanPortalUrl = com.example.util.WebPortalExporter.normalizePortalUrl(trimmed)
        val cleanApkOrPortal = com.example.util.WebPortalExporter.normalizeApkOrPortalUrl(trimmed)
        val isApkRelease = com.example.util.WebPortalExporter.isDirectApkReleaseUrl(cleanApkOrPortal)
        if (!isApkRelease && cleanPortalUrl.isNotBlank()) {
            com.example.util.WebPortalExporter.saveCustomPortalUrl(ctx, cleanPortalUrl)
        }
        val currentProfile = _storeProfile.value
        val currentCleanApk = com.example.util.WebPortalExporter.normalizeApkOrPortalUrl(currentProfile.apkDownloadUrl)
        val effectiveReturnUrl = if (isApkRelease) cleanApkOrPortal else cleanPortalUrl
        if (effectiveReturnUrl.isNotBlank() && (currentCleanApk.isBlank() || isApkRelease)) {
            val updated = currentProfile.copy(apkDownloadUrl = effectiveReturnUrl)
            updateStoreProfile(updated)
            viewModelScope.launch {
                val manifest = AppUpdateManifest(
                    versionCode = updated.latestAppVersionCode.coerceAtLeast(1),
                    versionName = updated.latestAppVersionName.ifBlank { "1.0" },
                    releaseNotes = updated.updateReleaseNotes.ifBlank {
                        "New code & design updates for Shoppapp."
                    },
                    downloadUrl = effectiveReturnUrl
                )
                repository.supabaseSync.publishAppUpdateManifest(manifest)
            }
        }
        return effectiveReturnUrl
    }

    // Automatically persisted customer delivery information so it stays permanent on the Order Confirmation page
    private val _savedDeliveryInfo = MutableStateFlow(
        CustomerDeliveryInfo(
            fullName = adminPrefs.getString("saved_cust_name", "") ?: "",
            phoneNumber = adminPrefs.getString("saved_cust_phone", "") ?: "",
            deliveryAddress = adminPrefs.getString("saved_cust_address", "") ?: ""
        )
    )
    val savedDeliveryInfo: StateFlow<CustomerDeliveryInfo> = _savedDeliveryInfo.asStateFlow()

    private val _savedSenderName = MutableStateFlow(
        adminPrefs.getString("saved_sender_name", "") ?: ""
    )
    val savedSenderName: StateFlow<String> = _savedSenderName.asStateFlow()

    fun persistDeliveryInfoLocally(
        fullName: String? = null,
        phoneNumber: String? = null,
        deliveryAddress: String? = null,
        senderName: String? = null
    ) {
        val prev = _savedDeliveryInfo.value
        val updated = CustomerDeliveryInfo(
            fullName = fullName?.trim()?.takeIf { it.isNotBlank() } ?: prev.fullName,
            phoneNumber = phoneNumber?.trim()?.takeIf { it.isNotBlank() } ?: prev.phoneNumber,
            deliveryAddress = deliveryAddress?.trim()?.takeIf { it.isNotBlank() } ?: prev.deliveryAddress
        )
        val cleanSender = senderName?.trim()?.takeIf { it.isNotBlank() } ?: _savedSenderName.value
        if (updated != prev || cleanSender != _savedSenderName.value) {
            _savedDeliveryInfo.value = updated
            _savedSenderName.value = cleanSender
            adminPrefs.edit()
                .putString("saved_cust_name", updated.fullName)
                .putString("saved_cust_phone", updated.phoneNumber)
                .putString("saved_cust_address", updated.deliveryAddress)
                .putString("saved_sender_name", cleanSender)
                .apply()
        }
    }

    fun saveCustomerDeliveryInfo(fullName: String, phoneNumber: String, deliveryAddress: String) {
        val prev = _savedDeliveryInfo.value
        val updated = CustomerDeliveryInfo(
            fullName = fullName.trim().ifBlank { prev.fullName },
            phoneNumber = phoneNumber.trim().ifBlank { prev.phoneNumber },
            deliveryAddress = deliveryAddress.trim().ifBlank { prev.deliveryAddress }
        )
        if (updated != prev) {
            _savedDeliveryInfo.value = updated
            adminPrefs.edit()
                .putString("saved_cust_name", updated.fullName)
                .putString("saved_cust_phone", updated.phoneNumber)
                .putString("saved_cust_address", updated.deliveryAddress)
                .apply()
        }
        _currentCustomer.value?.let { cust ->
            val updatedCust = cust.copy(
                fullName = updated.fullName.ifBlank { cust.fullName },
                phoneNumber = updated.phoneNumber.ifBlank { cust.phoneNumber },
                deliveryAddress = updated.deliveryAddress.ifBlank { cust.deliveryAddress }
            )
            if (updatedCust != cust) {
                _currentCustomer.value = updatedCust
                viewModelScope.launch {
                    repository.updateCustomerDeliveryDetails(
                        customerId = cust.id,
                        fullName = updatedCust.fullName,
                        phone = updatedCust.phoneNumber,
                        address = updatedCust.deliveryAddress
                    )
                }
            }
        }
    }

    // Admin Promo Activation State with Strong Persistence & Live Countdown Expiry
    private val _adminPromo = MutableStateFlow(
        AdminPromoConfig(
            isActive = adminPrefs.getBoolean("promo_is_active", false),
            discountPercent = adminPrefs.getInt("promo_discount_percent", 0),
            title = adminPrefs.getString("promo_title", "") ?: "",
            targetCategory = adminPrefs.getString("promo_target_category", null),
            expiresAtMillis = adminPrefs.getLong("promo_expires_at_ms", 0L)
        )
    )
    val adminPromo: StateFlow<AdminPromoConfig> = _adminPromo.asStateFlow()

    fun updatePromo(
        isActive: Boolean,
        discountPercent: Int,
        title: String,
        targetCategory: String? = null,
        durationHours: Int = 24
    ) {
        val cleanPercent = discountPercent.coerceIn(0, 90)
        val expiryMs = if (isActive && durationHours > 0) {
            System.currentTimeMillis() + (durationHours * 3_600_000L)
        } else 0L
        adminPrefs.edit()
            .putBoolean("promo_is_active", isActive)
            .putInt("promo_discount_percent", cleanPercent)
            .putString("promo_title", title)
            .putString("promo_target_category", targetCategory)
            .putLong("promo_expires_at_ms", expiryMs)
            .apply()

        _adminPromo.value = AdminPromoConfig(
            isActive = isActive,
            discountPercent = cleanPercent,
            title = title,
            targetCategory = targetCategory,
            expiresAtMillis = expiryMs
        )
        if (isActive) {
            ShopNotificationHelper.notifyPromoActivated(
                context = getApplication(),
                title = title,
                discountPercent = cleanPercent,
                category = targetCategory
            )
            val scopeLabel = targetCategory?.let { "on $it" } ?: "Storewide"
            dispatchSupabasePushNotification(
                title = "Flash Promo Live: $cleanPercent% OFF $scopeLabel!",
                body = title.ifBlank { "Shoppapp Promo Discount is active now." },
                category = "PROMO",
                referenceId = targetCategory.orEmpty(),
                dedupKey = "promo_${cleanPercent}_${targetCategory.orEmpty()}_${expiryMs}",
                audience = "ALL"
            )
        }
    }

    fun togglePromo(isActive: Boolean) {
        val current = _adminPromo.value
        val nextExpiry = if (isActive && current.expiresAtMillis <= System.currentTimeMillis()) {
            System.currentTimeMillis() + (24 * 3_600_000L)
        } else current.expiresAtMillis
        adminPrefs.edit()
            .putBoolean("promo_is_active", isActive)
            .putLong("promo_expires_at_ms", nextExpiry)
            .apply()
        val updated = current.copy(isActive = isActive, expiresAtMillis = nextExpiry)
        _adminPromo.value = updated
        if (isActive) {
            ShopNotificationHelper.notifyPromoActivated(
                context = getApplication(),
                title = updated.title,
                discountPercent = updated.discountPercent,
                category = updated.targetCategory
            )
            val scopeLabel = updated.targetCategory?.let { "on $it" } ?: "Storewide"
            dispatchSupabasePushNotification(
                title = "Flash Promo Live: ${updated.discountPercent}% OFF $scopeLabel!",
                body = updated.title.ifBlank { "Shoppapp Promo Discount is active now." },
                category = "PROMO",
                referenceId = updated.targetCategory.orEmpty(),
                dedupKey = "promo_toggle_${updated.discountPercent}_${nextExpiry}",
                audience = "ALL"
            )
        }
    }

    fun getEffectiveDiscountPercent(productCategory: String): Int {
        val promo = _adminPromo.value
        val notExpired = promo.expiresAtMillis <= 0L || promo.expiresAtMillis > System.currentTimeMillis()
        return if (promo.isActive && notExpired && (promo.targetCategory == null || promo.targetCategory.equals(productCategory, ignoreCase = true))) {
            promo.discountPercent
        } else {
            0
        }
    }

    // Promo Coupon Codes (Admin-created, persisted in SharedPreferences)
    private fun loadPromoCoupons(): List<PromoCoupon> {
        val raw = adminPrefs.getString("promo_coupons_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val code = obj.optString("code").trim().uppercase()
                if (code.isBlank()) return@mapNotNull null
                PromoCoupon(
                    code = code,
                    discountPercent = obj.optInt("discountPercent", 10).coerceIn(1, 90),
                    minOrderAmount = obj.optDouble("minOrderAmount", 0.0).coerceAtLeast(0.0),
                    isActive = obj.optBoolean("isActive", true),
                    description = obj.optString("description", "")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistPromoCoupons(list: List<PromoCoupon>) {
        val arr = JSONArray()
        list.forEach { c ->
            arr.put(
                JSONObject().apply {
                    put("code", c.code)
                    put("discountPercent", c.discountPercent)
                    put("minOrderAmount", c.minOrderAmount)
                    put("isActive", c.isActive)
                    put("description", c.description)
                }
            )
        }
        adminPrefs.edit().putString("promo_coupons_json", arr.toString()).apply()
    }

    private val _promoCoupons = MutableStateFlow(loadPromoCoupons())
    val promoCoupons: StateFlow<List<PromoCoupon>> = _promoCoupons.asStateFlow()

    fun savePromoCoupon(
        code: String,
        discountPercent: Int,
        minOrderAmount: Double = 0.0,
        description: String = ""
    ): Boolean {
        val cleanCode = code.trim().uppercase().replace(" ", "")
        if (cleanCode.length < 3) return false
        val coupon = PromoCoupon(
            code = cleanCode,
            discountPercent = discountPercent.coerceIn(1, 90),
            minOrderAmount = minOrderAmount.coerceAtLeast(0.0),
            isActive = true,
            description = description.trim()
        )
        val updated = (_promoCoupons.value.filterNot { it.code.equals(cleanCode, ignoreCase = true) } + coupon)
            .sortedByDescending { it.discountPercent }
        _promoCoupons.value = updated
        persistPromoCoupons(updated)
        return true
    }

    fun togglePromoCoupon(code: String, isActive: Boolean) {
        val updated = _promoCoupons.value.map {
            if (it.code.equals(code, ignoreCase = true)) it.copy(isActive = isActive) else it
        }
        _promoCoupons.value = updated
        persistPromoCoupons(updated)
    }

    fun deletePromoCoupon(code: String) {
        val updated = _promoCoupons.value.filterNot { it.code.equals(code, ignoreCase = true) }
        _promoCoupons.value = updated
        persistPromoCoupons(updated)
    }

    fun validateCoupon(rawCode: String, subtotal: Double): Pair<PromoCoupon?, String> {
        val clean = rawCode.trim().uppercase()
        if (clean.isBlank()) return null to "Enter a promo code."
        val matched = _promoCoupons.value.find { it.code.equals(clean, ignoreCase = true) }
            ?: return null to "Coupon code '$clean' not found."
        if (!matched.isActive) return null to "Coupon '$clean' is currently paused by Admin."
        if (subtotal < matched.minOrderAmount) {
            val naira = java.text.NumberFormat.getCurrencyInstance(java.util.Locale("en", "NG")).apply {
                maximumFractionDigits = 0
            }
            return null to "Minimum order of ${naira.format(matched.minOrderAmount)} required for '$clean'."
        }
        val saved = subtotal * (matched.discountPercent / 100.0)
        val naira = java.text.NumberFormat.getCurrencyInstance(java.util.Locale("en", "NG")).apply {
            maximumFractionDigits = 0
        }
        return matched to "Coupon '$clean' applied! ${matched.discountPercent}% OFF (-${naira.format(saved)})"
    }

    // Customer Product Reviews & Verified Purchase Ratings
    private fun loadProductReviews(): List<ProductReview> {
        val raw = adminPrefs.getString("product_reviews_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                ProductReview(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    productId = obj.optString("productId", ""),
                    productTitle = obj.optString("productTitle", ""),
                    customerId = obj.optString("customerId", ""),
                    customerName = obj.optString("customerName", "Customer"),
                    rating = obj.optInt("rating", 5).coerceIn(1, 5),
                    comment = obj.optString("comment", ""),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    isVerifiedPurchase = obj.optBoolean("isVerifiedPurchase", false),
                    adminReply = obj.optString("adminReply", ""),
                    adminRepliedAt = obj.optLong("adminRepliedAt", 0L)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistProductReviews(reviews: List<ProductReview>) {
        val arr = JSONArray()
        reviews.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("productId", r.productId)
                    put("productTitle", r.productTitle)
                    put("customerId", r.customerId)
                    put("customerName", r.customerName)
                    put("rating", r.rating)
                    put("comment", r.comment)
                    put("createdAt", r.createdAt)
                    put("isVerifiedPurchase", r.isVerifiedPurchase)
                    put("adminReply", r.adminReply)
                    put("adminRepliedAt", r.adminRepliedAt)
                }
            )
        }
        adminPrefs.edit().putString("product_reviews_json", arr.toString()).apply()
    }

    private val _productReviews = MutableStateFlow(loadProductReviews())
    val productReviews: StateFlow<List<ProductReview>> = _productReviews.asStateFlow()

    private fun summaryLineMatchesTitle(itemsSummary: String, productTitle: String): Boolean {
        val cleanTitle = productTitle.trim()
        if (cleanTitle.isBlank()) return false
        return itemsSummary
            .split(";", "\n", "|")
            .any { rawChunk ->
                val cleanedChunk = rawChunk
                    .replace(Regex("\\s*\\[Sold:[^\\]]+]"), "")
                    .trim()
                if (cleanedChunk.isBlank()) return@any false
                val withoutQty = cleanedChunk.replace(Regex("^\\d+\\s*[xX]\\s+"), "").trim()
                withoutQty.equals(cleanTitle, ignoreCase = true) ||
                    withoutQty.startsWith("$cleanTitle (", ignoreCase = true) ||
                    withoutQty.startsWith("$cleanTitle -", ignoreCase = true)
            }
    }

    private fun orderMatchesLoggedCustomerIfPresent(ord: Order): Boolean {
        val cust = _currentCustomer.value ?: return true
        val custIdMatch = cust.id.isNotBlank() && ord.customerId == cust.id
        val custPhone = normalizePhoneTail(cust.phoneNumber)
        val ordPhone = normalizePhoneTail(ord.customerPhone)
        val phoneMatch = custPhone.length >= 7 && ordPhone.length >= 7 && custPhone == ordPhone
        val nameMatch = cust.fullName.isNotBlank() && ord.customerName.equals(cust.fullName, ignoreCase = true)
        val orderHasNoIdentity = ord.customerId.isBlank() && ord.customerPhone.isBlank() && ord.customerName.isBlank()
        return custIdMatch || phoneMatch || nameMatch || orderHasNoIdentity
    }

    fun hasVerifiedDeliveredPurchase(productTitle: String): Boolean {
        val cleanTitle = productTitle.trim()
        if (cleanTitle.isBlank()) return false
        return allOrders.value.any { ord ->
            ord.status == OrderStatus.DELIVERED &&
                orderMatchesLoggedCustomerIfPresent(ord) &&
                summaryLineMatchesTitle(ord.itemsSummary, cleanTitle)
        }
    }

    fun hasVerifiedDeliveredPurchaseForProduct(product: Product): Boolean {
        return hasVerifiedDeliveredPurchase(product.title)
    }

    fun getDeliveredOrderedProducts(): List<Product> {
        val deliveredOrders = allOrders.value.filter {
            it.status == OrderStatus.DELIVERED && orderMatchesLoggedCustomerIfPresent(it)
        }
        if (deliveredOrders.isEmpty()) return emptyList()
        return allProducts.value.filter { prod ->
            prod.title.isNotBlank() && deliveredOrders.any { ord ->
                summaryLineMatchesTitle(ord.itemsSummary, prod.title)
            }
        }
    }

    fun submitProductReview(
        productId: String,
        rating: Int,
        comment: String,
        onResult: ((Boolean, String) -> Unit)? = null
    ) {
        val cleanComment = comment.trim()
        if (cleanComment.isBlank()) {
            onResult?.invoke(false, "Please write a short review comment.")
            return
        }
        val prod = allProducts.value.find { it.id == productId }
        if (prod == null || !hasVerifiedDeliveredPurchaseForProduct(prod)) {
            onResult?.invoke(false, "Ratings & reviews are active ONLY on delivered ordered products.")
            return
        }
        val cleanRating = rating.coerceIn(1, 5)
        val customer = _currentCustomer.value
        val reviewerName = customer?.fullName?.ifBlank { null }
            ?: _savedDeliveryInfo.value.fullName.ifBlank { "Verified Shopper" }
        val newReview = ProductReview(
            productId = productId,
            productTitle = prod.title,
            customerId = customer?.id ?: "guest",
            customerName = reviewerName,
            rating = cleanRating,
            comment = cleanComment,
            createdAt = System.currentTimeMillis(),
            isVerifiedPurchase = true
        )
        val updatedReviews = listOf(newReview) + _productReviews.value
        _productReviews.value = updatedReviews
        persistProductReviews(updatedReviews)

        val productRevList = updatedReviews.filter { it.productId == productId }
        val newReviewCount = prod.reviewCount + 1
        val combinedRating = if (prod.reviewCount > 0) {
            ((prod.rating * prod.reviewCount) + cleanRating.toDouble()) / newReviewCount
        } else {
            productRevList.map { it.rating }.average()
        }
        val roundedRating = Math.round(combinedRating * 10.0) / 10.0
        val updatedProd = prod.copy(rating = roundedRating, reviewCount = newReviewCount)
        if (_selectedProduct.value?.id == productId) {
            _selectedProduct.value = updatedProd
        }
        viewModelScope.launch {
            repository.saveProduct(updatedProd)
        }
        ShopNotificationHelper.notifyCustomerNewReviewToAdmin(
            context = getApplication(),
            reviewerName = reviewerName,
            productTitle = prod.title,
            rating = cleanRating
        )
        voiceManager.speakText("New $cleanRating star rating and feedback received from $reviewerName for ${prod.title}.")
        startLiveCallSignalingIfConfigured()
        liveCallClient.sendSignal(
            "CUSTOMER_REVIEW",
            "global_reviews",
            JSONObject().apply {
                put("id", newReview.id)
                put("productId", newReview.productId)
                put("productTitle", prod.title)
                put("customerId", newReview.customerId)
                put("customerName", reviewerName)
                put("rating", cleanRating)
                put("comment", cleanComment)
                put("createdAt", newReview.createdAt)
            }
        )
        onResult?.invoke(true, "Thank you! Your $cleanRating★ review has been sent to Admin & published.")
    }

    fun replyToProductReview(reviewId: String, replyText: String) {
        val clean = replyText.trim()
        if (clean.isBlank()) return
        val target = _productReviews.value.find { it.id == reviewId } ?: return
        val updated = _productReviews.value.map { rev ->
            if (rev.id == reviewId) {
                rev.copy(adminReply = clean, adminRepliedAt = System.currentTimeMillis())
            } else rev
        }
        _productReviews.value = updated
        persistProductReviews(updated)
        ShopNotificationHelper.notifySupportTicketReply(
            context = getApplication(),
            ticketId = target.productTitle.ifBlank { target.productId },
            subject = "Admin Reply on Your ${target.rating}★ Review",
            reply = clean
        )
        voiceManager.speakText("Admin reply saved on ${target.customerName}'s review.")
    }

    // Admin Price Bargain Config State & Methods with Strong Persistence
    // Admin Price Bargain Config State & Methods with Strong Persistence
    private val _adminBargainConfig = MutableStateFlow(
        run {
            val savedMin = adminPrefs.getFloat("bargain_min_deductible_amount", 10.0f).toDouble().coerceAtLeast(0.0)
            val savedMax = adminPrefs.getFloat("bargain_max_deductible_amount", 100.0f).toDouble().coerceAtLeast(savedMin)
            val savedStep = adminPrefs.getFloat("bargain_step_amount", 5.0f).toDouble().coerceAtLeast(1.0)
            AdminBargainConfig(
                isActive = adminPrefs.getBoolean("bargain_is_active", true),
                maxBargainDiscountPercent = adminPrefs.getFloat("bargain_max_discount_percent", 10.0f).toDouble(),
                defaultBargainAmount = adminPrefs.getFloat("bargain_default_amount", savedMin.toFloat()).toDouble(),
                designatedCategory = adminPrefs.getString("bargain_designated_category", "All") ?: "All",
                minCheckoutThreshold = adminPrefs.getFloat("bargain_min_checkout_threshold", 0.0f).toDouble(),
                categoryBargainAmounts = loadCategoryBargainAmounts(),
                minBargainDeductibleAmount = savedMin,
                maxBargainDeductibleAmount = savedMax,
                bargainStepAmount = savedStep
            )
        }
    )
    val adminBargainConfig: StateFlow<AdminBargainConfig> = _adminBargainConfig.asStateFlow()

    private fun loadCategoryBargainAmounts(): Map<String, Double> {
        val map = mutableMapOf<String, Double>()
        com.example.data.model.ProductCategory.values().forEach { cat ->
            val key = "bargain_cat_${cat.displayName}"
            if (adminPrefs.contains(key)) {
                map[cat.displayName] = adminPrefs.getFloat(key, 10.0f).toDouble()
            }
        }
        return map
    }

    fun updateBargainConfig(
        isActive: Boolean,
        maxDiscountPercent: Double = 10.0,
        defaultAmount: Double? = null,
        designatedCategory: String = "All",
        minThreshold: Double = 0.0,
        categoryAmounts: Map<String, Double> = emptyMap(),
        minDeductibleAmount: Double = _adminBargainConfig.value.minBargainDeductibleAmount,
        maxDeductibleAmount: Double = _adminBargainConfig.value.maxBargainDeductibleAmount,
        stepAmount: Double = _adminBargainConfig.value.bargainStepAmount
    ) {
        val safeMin = minOf(minDeductibleAmount, maxDeductibleAmount).coerceAtLeast(0.0)
        val safeMax = maxOf(minDeductibleAmount, maxDeductibleAmount).coerceAtLeast(safeMin)
        val safeStep = stepAmount.coerceAtLeast(1.0)
        val maxPct = maxDiscountPercent.coerceIn(0.1, 90.0)
        val defAmt = (defaultAmount ?: safeMin).coerceAtLeast(0.0)
        val threshold = minThreshold.coerceAtLeast(0.0)

        val editor = adminPrefs.edit()
            .putBoolean("bargain_is_active", isActive)
            .putFloat("bargain_max_discount_percent", maxPct.toFloat())
            .putFloat("bargain_default_amount", defAmt.toFloat())
            .putString("bargain_designated_category", designatedCategory)
            .putFloat("bargain_min_checkout_threshold", threshold.toFloat())
            .putFloat("bargain_min_deductible_amount", safeMin.toFloat())
            .putFloat("bargain_max_deductible_amount", safeMax.toFloat())
            .putFloat("bargain_step_amount", safeStep.toFloat())

        categoryAmounts.forEach { (cat, amt) ->
            editor.putFloat("bargain_cat_$cat", amt.toFloat())
        }
        editor.apply()

        _adminBargainConfig.value = AdminBargainConfig(
            isActive = isActive,
            maxBargainDiscountPercent = maxPct,
            defaultBargainAmount = defAmt,
            designatedCategory = designatedCategory,
            categoryBargainAmounts = categoryAmounts,
            minCheckoutThreshold = threshold,
            minBargainDeductibleAmount = safeMin,
            maxBargainDeductibleAmount = safeMax,
            bargainStepAmount = safeStep
        )
    }

    fun isCategoryEligibleForBargain(category: String): Boolean {
        val config = _adminBargainConfig.value
        if (!config.isActive) return false
        if (config.designatedCategory.equals("All", ignoreCase = true)) return true
        return config.designatedCategory.equals(category, ignoreCase = true)
    }

    fun getDefaultBargainAmountForCategory(category: String): Double {
        val config = _adminBargainConfig.value
        return config.categoryBargainAmounts[category] ?: config.defaultBargainAmount
    }

    fun toggleBargainActive(isActive: Boolean) {
        adminPrefs.edit().putBoolean("bargain_is_active", isActive).apply()
        _adminBargainConfig.value = _adminBargainConfig.value.copy(isActive = isActive)
    }

    // Admin Special Offer Loyalty Program (5 patronages in 60 days >= ₦100,000 => ₦500/visit = ₦2,500 claimable on 5th checkout)
    private fun loadAdminLoyaltyOfferConfig(): AdminLoyaltyOfferConfig {
        val minVisits = adminPrefs.getInt("loyalty_offer_min_patronages", 5).coerceAtLeast(1)
        val perVisit = adminPrefs.getFloat("loyalty_offer_reward_per_visit", 500.0f).toDouble().coerceAtLeast(0.0)
        val defaultTotal = perVisit * minVisits
        return AdminLoyaltyOfferConfig(
            isActive = adminPrefs.getBoolean("loyalty_offer_is_active", false),
            title = adminPrefs.getString("loyalty_offer_title", "Shoppapp Regular Customer Loyalty Offer")
                ?: "Shoppapp Regular Customer Loyalty Offer",
            designatedCategory = adminPrefs.getString("loyalty_offer_category", "All") ?: "All",
            minPatronages = minVisits,
            windowDays = adminPrefs.getInt("loyalty_offer_window_days", 60).coerceAtLeast(1),
            minRecurrentCheckoutAmount = adminPrefs.getFloat("loyalty_offer_min_checkout", 100_000.0f).toDouble().coerceAtLeast(0.0),
            rewardPerPatronage = perVisit,
            claimableTotalReward = adminPrefs.getFloat("loyalty_offer_claimable_total", defaultTotal.toFloat()).toDouble().coerceAtLeast(0.0)
        )
    }

    private val _adminLoyaltyOfferConfig = MutableStateFlow(loadAdminLoyaltyOfferConfig())
    val adminLoyaltyOfferConfig: StateFlow<AdminLoyaltyOfferConfig> = _adminLoyaltyOfferConfig.asStateFlow()

    private fun loadClaimedLoyaltyOfferOrderIds(): Set<String> {
        val raw = adminPrefs.getString("loyalty_offer_claimed_order_ids_json", null) ?: return emptySet()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { id -> id.isNotBlank() } }.toSet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    private fun persistClaimedLoyaltyOfferOrderIds(ids: Set<String>) {
        val arr = JSONArray().apply { ids.forEach { put(it) } }
        adminPrefs.edit().putString("loyalty_offer_claimed_order_ids_json", arr.toString()).apply()
    }

    fun updateAdminLoyaltyOfferConfig(
        isActive: Boolean,
        title: String,
        designatedCategory: String,
        minPatronages: Int,
        windowDays: Int,
        minRecurrentCheckoutAmount: Double,
        rewardPerPatronage: Double,
        claimableTotalReward: Double
    ) {
        val safeVisits = minPatronages.coerceIn(1, 30)
        val safeDays = windowDays.coerceIn(1, 365)
        val safeMinCheckout = minRecurrentCheckoutAmount.coerceAtLeast(0.0)
        val safePerVisit = rewardPerPatronage.coerceAtLeast(0.0)
        val safeTotal = claimableTotalReward.coerceAtLeast(0.0)
        val cleanTitle = title.trim().ifBlank { "Shoppapp Regular Customer Loyalty Offer" }
        val cleanCategory = designatedCategory.trim().ifBlank { "All" }

        adminPrefs.edit()
            .putBoolean("loyalty_offer_is_active", isActive)
            .putString("loyalty_offer_title", cleanTitle)
            .putString("loyalty_offer_category", cleanCategory)
            .putInt("loyalty_offer_min_patronages", safeVisits)
            .putInt("loyalty_offer_window_days", safeDays)
            .putFloat("loyalty_offer_min_checkout", safeMinCheckout.toFloat())
            .putFloat("loyalty_offer_reward_per_visit", safePerVisit.toFloat())
            .putFloat("loyalty_offer_claimable_total", safeTotal.toFloat())
            .apply()

        _adminLoyaltyOfferConfig.value = AdminLoyaltyOfferConfig(
            isActive = isActive,
            title = cleanTitle,
            designatedCategory = cleanCategory,
            minPatronages = safeVisits,
            windowDays = safeDays,
            minRecurrentCheckoutAmount = safeMinCheckout,
            rewardPerPatronage = safePerVisit,
            claimableTotalReward = safeTotal
        )
    }

    fun toggleAdminLoyaltyOfferActive(isActive: Boolean) {
        adminPrefs.edit().putBoolean("loyalty_offer_is_active", isActive).apply()
        _adminLoyaltyOfferConfig.value = _adminLoyaltyOfferConfig.value.copy(isActive = isActive)
    }

    private fun normalizePhoneTail(phone: String): String {
        val digits = phone.filter { it.isDigit() }
        return if (digits.length >= 10) digits.takeLast(10) else digits
    }

    private fun recordOrderCategoriesForLoyalty(orderId: String, categories: List<String>) {
        val cleanCats = categories.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (orderId.isBlank() || cleanCats.isEmpty()) return
        val existingRaw = adminPrefs.getString("loyalty_order_cats_map_json", "{}").orEmpty()
        val obj = runCatching { org.json.JSONObject(existingRaw) }.getOrElse { org.json.JSONObject() }
        obj.put(orderId, JSONArray().apply { cleanCats.forEach { put(it) } })
        adminPrefs.edit().putString("loyalty_order_cats_map_json", obj.toString()).apply()
    }

    private fun orderMatchesCategoryScope(order: Order, designatedCategory: String): Boolean {
        if (designatedCategory.equals("All", ignoreCase = true)) return true
        val existingRaw = adminPrefs.getString("loyalty_order_cats_map_json", "").orEmpty()
        if (existingRaw.isNotBlank()) {
            val recordedCats = runCatching {
                val obj = org.json.JSONObject(existingRaw)
                val arr = obj.optJSONArray(order.orderId)
                if (arr != null) (0 until arr.length()).map { arr.optString(it) } else emptyList()
            }.getOrDefault(emptyList())
            if (recordedCats.any { it.equals(designatedCategory, ignoreCase = true) }) {
                return true
            }
        }
        val summary = order.itemsSummary.lowercase()
        if (summary.contains(designatedCategory.lowercase())) return true
        val categoryProductTitles = allProducts.value
            .filter { it.category.equals(designatedCategory, ignoreCase = true) }
            .map { it.title.trim().lowercase() }
            .filter { it.isNotBlank() }
        return categoryProductTitles.any { summary.contains(it) }
    }

    fun evaluateCustomerLoyaltyOffer(
        customerPhone: String,
        customerName: String,
        cartItems: List<CartItem>,
        currentCheckoutSubtotalBeforeLoyalty: Double,
        nowMillis: Long = System.currentTimeMillis()
    ): CustomerLoyaltyOfferStatus {
        val cfg = _adminLoyaltyOfferConfig.value
        val phoneTail = normalizePhoneTail(customerPhone)
        val cleanName = customerName.trim().lowercase()
        val currentCustId = _currentCustomer.value?.id.orEmpty()
        val windowStart = nowMillis - (cfg.windowDays.toLong() * 86_400_000L)
        val claimedIds = loadClaimedLoyaltyOfferOrderIds()

        val categoryMatched = cfg.designatedCategory.equals("All", ignoreCase = true) ||
            cartItems.any { it.product.category.equals(cfg.designatedCategory, ignoreCase = true) }
        val minAmountMet = currentCheckoutSubtotalBeforeLoyalty >= cfg.minRecurrentCheckoutAmount
        val currentCartEligible = cfg.isActive && cartItems.isNotEmpty() && categoryMatched && minAmountMet

        val matchingPriorOrders = allOrders.value.filter { order ->
            if (order.status == OrderStatus.CANCELLED) return@filter false
            if (order.orderId in claimedIds) return@filter false
            if (order.createdAt < windowStart || order.createdAt > nowMillis) return@filter false
            if (order.totalAmount < cfg.minRecurrentCheckoutAmount) return@filter false
            if (!orderMatchesCategoryScope(order, cfg.designatedCategory)) return@filter false

            val ordPhoneTail = normalizePhoneTail(order.customerPhone)
            val phoneMatch = phoneTail.length >= 7 && ordPhoneTail.length >= 7 && phoneTail == ordPhoneTail
            val idMatch = currentCustId.isNotBlank() && order.customerId == currentCustId
            val nameMatch = cleanName.length >= 3 && order.customerName.trim().lowercase() == cleanName
            phoneMatch || idMatch || (phoneTail.isBlank() && nameMatch)
        }.sortedBy { it.createdAt }

        val priorVisits = matchingPriorOrders.size
        val visitsCountingCurrent = if (currentCartEligible) priorVisits + 1 else priorVisits
        val isClaimReady = cfg.isActive && currentCartEligible && visitsCountingCurrent >= cfg.minPatronages
        val cappedProgressVisits = visitsCountingCurrent.coerceAtMost(cfg.minPatronages)
        val earnedProgress = (cappedProgressVisits * cfg.rewardPerPatronage).coerceAtMost(cfg.claimableTotalReward)
        val remaining = (cfg.minPatronages - visitsCountingCurrent).coerceAtLeast(0)

        val scopeLabel = if (cfg.designatedCategory.equals("All", ignoreCase = true)) "All Store Categories" else "${cfg.designatedCategory} Category"
        val headline = when {
            !cfg.isActive -> "Regular Customer Loyalty Offer (Paused by Admin)"
            isClaimReady -> "🎁 REGULAR CUSTOMER OFFER ACTIVATED — Click & Claim -₦${cfg.claimableTotalReward.toInt()}!"
            else -> "🌟 Loyalty Offer Progress: $cappedProgressVisits / ${cfg.minPatronages} Patronages ($scopeLabel)"
        }
        val detail = when {
            !cfg.isActive -> "Offer currently inactive."
            isClaimReady -> "You completed ${cfg.minPatronages} qualifying checkouts (≥ ₦${cfg.minRecurrentCheckoutAmount.toInt()} each) within ${cfg.windowDays} days! Tap 'Click & Claim' to deduct ₦${cfg.claimableTotalReward.toInt()} from your payable checkout total."
            !categoryMatched -> "Applies to ${cfg.designatedCategory} items. Add any eligible item (≥ ₦${cfg.minRecurrentCheckoutAmount.toInt()}) to advance your ${cfg.windowDays}-day cycle."
            !minAmountMet -> "Checkout subtotal must be at least ₦${cfg.minRecurrentCheckoutAmount.toInt()} to earn ₦${cfg.rewardPerPatronage.toInt()} toward your ₦${cfg.claimableTotalReward.toInt()} (${cfg.minPatronages}-visit) claim."
            else -> "$remaining more qualifying checkout(s) of ≥ ₦${cfg.minRecurrentCheckoutAmount.toInt()} within ${cfg.windowDays} days to unlock the ₦${cfg.claimableTotalReward.toInt()} claim box."
        }

        return CustomerLoyaltyOfferStatus(
            config = cfg,
            qualifyingPriorOrderIds = matchingPriorOrders.map { it.orderId },
            qualifyingPriorVisitsInWindow = priorVisits,
            earnedProgressAmount = earnedProgress,
            remainingPatronagesToClaim = remaining,
            currentCartEligibleForVisit = currentCartEligible,
            categoryMatched = categoryMatched,
            minAmountMet = minAmountMet,
            isClaimBoxActivated = isClaimReady,
            claimableAmount = if (isClaimReady) cfg.claimableTotalReward else 0.0,
            statusHeadline = headline,
            statusDetail = detail
        )
    }

    private fun markSpecialLoyaltyOfferClaimed(priorOrderIds: List<String>, redeemedOrderId: String) {
        val current = loadClaimedLoyaltyOfferOrderIds().toMutableSet()
        current.addAll(priorOrderIds)
        current.add(redeemedOrderId)
        persistClaimedLoyaltyOfferOrderIds(current)
    }

    data class BargainEvaluationResult(
        val approvedPrice: Double,
        val approvedDiscountPercent: Double,
        val isCappedAtMax: Boolean,
        val message: String,
        val approvedDeductionAmount: Double = 0.0,
        val isKindOfferFallback: Boolean = false,
        val minBracketAmount: Double = 0.0,
        val maxBracketAmount: Double = 0.0
    )

    /**
     * Evaluates a customer's proposed Naira deductible amount against the admin-configured
     * minimum and maximum deductible bracket (e.g., ₦10 to ₦100, step ₦5).
     * - Inside [min, max] (inclusive): Instant Approval for the exact proposed deduction.
     * - Below min OR beyond max: Applies the lowest amount in the bracket (min) as a kind offer.
     */
    fun evaluateBargainDeduction(
        checkoutTotal: Double,
        proposedDeductionAmount: Double,
        category: String? = null
    ): BargainEvaluationResult {
        val config = _adminBargainConfig.value
        val nairaFormat = java.text.NumberFormat.getCurrencyInstance(java.util.Locale("en", "NG")).apply {
            maximumFractionDigits = 0
        }
        val safeTotal = checkoutTotal.coerceAtLeast(0.0)
        val minAmt = minOf(config.minBargainDeductibleAmount, config.maxBargainDeductibleAmount).coerceAtLeast(0.0)
        val maxAmt = maxOf(config.minBargainDeductibleAmount, config.maxBargainDeductibleAmount).coerceAtLeast(minAmt)

        if (!config.isActive || safeTotal <= 0.0) {
            return BargainEvaluationResult(
                approvedPrice = safeTotal,
                approvedDiscountPercent = 0.0,
                isCappedAtMax = false,
                message = if (!config.isActive) "Price bargaining is currently deactivated by Admin." else "Standard checkout total retained.",
                approvedDeductionAmount = 0.0,
                isKindOfferFallback = false,
                minBracketAmount = minAmt,
                maxBracketAmount = maxAmt
            )
        }

        if (category != null && !isCategoryEligibleForBargain(category)) {
            return BargainEvaluationResult(
                approvedPrice = safeTotal,
                approvedDiscountPercent = 0.0,
                isCappedAtMax = true,
                message = "Price bargaining is designated exclusively for '${config.designatedCategory}'. Standard catalog price applies for this item.",
                approvedDeductionAmount = 0.0,
                isKindOfferFallback = false,
                minBracketAmount = minAmt,
                maxBracketAmount = maxAmt
            )
        }

        val isWithinBracket = proposedDeductionAmount >= minAmt && proposedDeductionAmount <= maxAmt
        return if (isWithinBracket) {
            val approvedDeduction = proposedDeductionAmount.coerceIn(0.0, safeTotal)
            val newPayable = (safeTotal - approvedDeduction).coerceAtLeast(0.0)
            val pct = if (safeTotal > 0.0) (approvedDeduction / safeTotal) * 100.0 else 0.0
            BargainEvaluationResult(
                approvedPrice = newPayable,
                approvedDiscountPercent = Math.round(pct * 100.0) / 100.0,
                isCappedAtMax = false,
                message = "Instant Approval! Your deduction of ${nairaFormat.format(approvedDeduction)} has been applied. New payable balance: ${nairaFormat.format(newPayable)}.",
                approvedDeductionAmount = approvedDeduction,
                isKindOfferFallback = false,
                minBracketAmount = minAmt,
                maxBracketAmount = maxAmt
            )
        } else {
            val kindOfferDeduction = minAmt.coerceIn(0.0, safeTotal)
            val newPayable = (safeTotal - kindOfferDeduction).coerceAtLeast(0.0)
            val pct = if (safeTotal > 0.0) (kindOfferDeduction / safeTotal) * 100.0 else 0.0
            val positionLabel = if (proposedDeductionAmount < minAmt) "below" else "beyond"
            BargainEvaluationResult(
                approvedPrice = newPayable,
                approvedDiscountPercent = Math.round(pct * 100.0) / 100.0,
                isCappedAtMax = true,
                message = "Your proposed deduction of ${nairaFormat.format(proposedDeductionAmount.coerceAtLeast(0.0))} is $positionLabel our bargain threshold. As a kind offer, ${nairaFormat.format(kindOfferDeduction)} off has been applied! New payable balance: ${nairaFormat.format(newPayable)}.",
                approvedDeductionAmount = kindOfferDeduction,
                isKindOfferFallback = true,
                minBracketAmount = minAmt,
                maxBracketAmount = maxAmt
            )
        }
    }

    fun evaluateBargain(
        catalogPrice: Double,
        proposedPrice: Double,
        category: String? = null
    ): BargainEvaluationResult {
        if (catalogPrice <= 0.0 || proposedPrice <= 0.0) {
            return BargainEvaluationResult(
                approvedPrice = catalogPrice,
                approvedDiscountPercent = 0.0,
                isCappedAtMax = false,
                message = "Standard catalog price retained.",
                approvedDeductionAmount = 0.0,
                isKindOfferFallback = false,
                minBracketAmount = _adminBargainConfig.value.minBargainDeductibleAmount,
                maxBracketAmount = _adminBargainConfig.value.maxBargainDeductibleAmount
            )
        }
        val requestedDeduction = catalogPrice - proposedPrice
        return evaluateBargainDeduction(
            checkoutTotal = catalogPrice,
            proposedDeductionAmount = requestedDeduction,
            category = category
        )
    }

    private val appLaunchTimestampMs = System.currentTimeMillis()
    @Volatile
    private var hasCompletedInitialCloudPull = false

    private val _lastSyncTimestamp = MutableStateFlow(System.currentTimeMillis())
    val lastSyncTimestamp: StateFlow<Long> = _lastSyncTimestamp.asStateFlow()

    // Back-in-Stock Alerts (#7) — declared before init{} because allProducts collector reads it on launch
    private val _backInStockProductIds = MutableStateFlow(
        adminPrefs.getStringSet("back_in_stock_product_ids", emptySet())?.toSet() ?: emptySet()
    )
    val backInStockProductIds: StateFlow<Set<String>> = _backInStockProductIds.asStateFlow()

    // Offline Queue (#10) — declared before offlineConnectivityManager because reconnect callback can fire immediately
    private val _offlineQueue = MutableStateFlow(loadOfflineQueue())
    val offlineQueue: StateFlow<List<OfflineQueuedAction>> = _offlineQueue.asStateFlow()

    private val offlineConnectivityManager = OfflineConnectivityManager(application) {
        viewModelScope.launch {
            flushOfflineQueue()
            reportCustomerOnlineHeartbeat(isOnlineNow = true)
            refreshUsdToNgnRateIfStale()
        }
    }
    val isOnline: StateFlow<Boolean> = offlineConnectivityManager.isOnline

    init {
        ShopNotificationHelper.refreshCustomerNotifications(application)
        _preOrderRequests.value = loadPreOrderRequests()
        _latestVersionName.value = _storeProfile.value.latestAppVersionName
        if (_storeProfile.value.updateReleaseNotes.isNotBlank()) {
            _releaseNotes.value = _storeProfile.value.updateReleaseNotes
        }
        com.example.util.WebPortalExporter.purgeLegacyApkUrlPref(application)
        _updateDownloadUrl.value = _storeProfile.value.apkDownloadUrl
        if (_storeProfile.value.apkDownloadUrl.isNotBlank() &&
            !com.example.util.WebPortalExporter.isDirectApkReleaseUrl(_storeProfile.value.apkDownloadUrl) &&
            com.example.util.WebPortalExporter.getSavedCustomPortalUrl(application).isBlank()
        ) {
            com.example.util.WebPortalExporter.saveCustomPortalUrl(application, _storeProfile.value.apkDownloadUrl)
        }
        CatalogBackgroundSyncJobService.schedulePeriodicSync(application)
        viewModelScope.launch(Dispatchers.IO) {
            PickupStationCountdownProcessor.evaluateAndNotifyAll(application)
            withContext(Dispatchers.Main) {
                refreshPickupStateFromPrefs()
            }
        }
        if (isOnline.value) {
            refreshUsdToNgnRate()
        }
        viewModelScope.launch {
            while (isActive) {
                delay(30_000L)
                sweepExpiredCartLocks()
            }
        }

        // Monitor restocked items for any customer Back-in-Stock Watch alerts
        viewModelScope.launch {
            allProducts.collect { products ->
                val watched = _backInStockProductIds.value
                if (watched.isNotEmpty() && products.isNotEmpty()) {
                    val restocked = products.filter { it.id in watched && it.stockQuantity > 0 }
                    if (restocked.isNotEmpty()) {
                        restocked.forEach { p ->
                            ShopNotificationHelper.notifyBackInStock(getApplication(), p.id, p.title)
                        }
                        val remaining = watched - restocked.map { it.id }.toSet()
                        _backInStockProductIds.value = remaining
                        adminPrefs.edit().putStringSet("back_in_stock_product_ids", remaining).apply()
                    }
                }
            }
        }

        // Restore persisted Supabase URL & Publishable/Anon Key if valid, or pre-load from BuildConfig Secrets
        val prefUrl = adminPrefs.getString("supabase_url", null).orEmpty()
        val prefKey = adminPrefs.getString("supabase_anon_key", null).orEmpty()
        val buildCfgUrl = runCatching { BuildConfig.SUPABASE_URL }.getOrDefault("").trim()
        val buildCfgKey = runCatching { BuildConfig.SUPABASE_ANON_KEY }.getOrDefault("").trim()

        val (resolvedUrl, resolvedKey) = when {
            prefUrl.isNotBlank() && prefKey.isNotBlank() &&
                !repository.supabaseSync.isPlaceholderConfig(prefUrl, prefKey) -> prefUrl to prefKey
            buildCfgUrl.isNotBlank() && buildCfgKey.isNotBlank() &&
                !repository.supabaseSync.isPlaceholderConfig(buildCfgUrl, buildCfgKey) -> {
                val cleanBu = repository.supabaseSync.cleanUrl(buildCfgUrl)
                val cleanBk = repository.supabaseSync.sanitizeKey(buildCfgKey)
                adminPrefs.edit()
                    .putString("supabase_url", cleanBu)
                    .putString("supabase_anon_key", cleanBk)
                    .apply()
                cleanBu to cleanBk
            }
            else -> "" to ""
        }

        if (resolvedUrl.isNotBlank() && resolvedKey.isNotBlank() &&
            !repository.supabaseSync.isPlaceholderConfig(resolvedUrl, resolvedKey)
        ) {
            repository.supabaseSync.updateConfig(
                SupabaseConfig(url = resolvedUrl, anonKey = resolvedKey, isConnected = false)
            )
            _supabaseConfigState.value = repository.supabaseSync.getConfig()
            _cloudStatusMessage.value = "Saved Supabase URL loaded. Connecting live..."
            viewModelScope.launch {
                val testRes = repository.supabaseSync.testConnection()
                if (testRes.isSuccess) {
                    _isSupabaseConnected.value = true
                    val connectedCfg = repository.supabaseSync.getConfig().copy(isConnected = true)
                    repository.supabaseSync.updateConfig(connectedCfg)
                    _supabaseConfigState.value = repository.supabaseSync.getConfig()
                    val syncRes = repository.fetchAndSyncAllFromCloudDetailed()
                    val queuedPreIds = _offlineQueue.value
                        .filter { it.type == OfflineActionType.PREORDER_SYNC }
                        .map { it.referenceId }
                        .toSet()
                    val preStartupRes = syncPreOrdersWithCloudInternal(
                        preferLocalIds = queuedPreIds,
                        notifyOnNewRemote = isKnownAdminDevice()
                    )
                    if (preStartupRes.isSuccess && queuedPreIds.isNotEmpty()) {
                        val remaining = _offlineQueue.value.filterNot { it.type == OfflineActionType.PREORDER_SYNC }
                        _offlineQueue.value = remaining
                        persistOfflineQueue(remaining)
                    }
                    syncPartnerLedgerWithCloudInternal()
                    syncStoreProfileWithCloudInternal()
                    syncForwardedReceiptsWithCloudInternal()
                    runAutomatic30DayHostingBilling()
                    syncPaymentEscrowAndWalletWithCloudInternal()
                    processExpiredEscrowReleasesLocalAndCloud()
                    hasCompletedInitialCloudPull = true
                    if (syncRes.isSuccess) {
                        val s = syncRes.getOrThrow()
                        _lastSyncTimestamp.value = System.currentTimeMillis()
                        _cloudStatusMessage.value = if (s.errors.isEmpty()) {
                            "✅ Connected! Synced ${s.syncedProducts} products (${s.customCloudProducts} uploaded), ${s.syncedCustomers} customers & ${s.syncedOrders} orders."
                        } else {
                            "⚠️ Connected with sync warnings: ${s.errors.joinToString("; ")}"
                        }
                    } else {
                        _cloudStatusMessage.value = testRes.getOrThrow()
                    }
                    checkForAppUpdates(showPopupIfFound = true, onResult = null)
                    startLiveCallSignalingIfConfigured()
                }
            }
        } else {
            // Clear any legacy placeholder values from SharedPreferences so UI starts clean
            adminPrefs.edit().remove("supabase_url").remove("supabase_anon_key").apply()
            _supabaseConfigState.value = SupabaseConfig()
        }

        // Background 60-second ticker mirroring pg_cron 1-hour inspection escrow expiry releases
        viewModelScope.launch {
            while (isActive) {
                delay(60_000L)
                processExpiredEscrowReleasesLocalAndCloud()
            }
        }

        // Restore ONLY the customer explicitly signed in on THIS device (never auto-seed or hijack demo accounts)
        viewModelScope.launch {
            repository.allCustomers.collect { customers ->
                val savedLoggedInId = adminPrefs.getString("logged_in_customer_id", null)
                if (!savedLoggedInId.isNullOrBlank() && customers.isNotEmpty()) {
                    val matched = customers.find { it.id == savedLoggedInId }
                    if (matched != null && (_currentCustomer.value == null || _currentCustomer.value?.id == matched.id)) {
                        _currentCustomer.value = matched
                        _wishlistIds.value = matched.wishlistProductIds.toSet()
                        adminPrefs.edit()
                            .putString("saved_cust_id", matched.id)
                            .putString("saved_cust_email", matched.email)
                            .apply()
                        saveCustomerDeliveryInfo(matched.fullName, matched.phoneNumber, matched.deliveryAddress)
                    }
                }
            }
        }

        // Backfill permanent delivery info & notify Admin/Customer automatically ONLY when real-time order confirmation or dispatch/delivery occurs
        viewModelScope.launch {
            val previousStatuses = mutableMapOf<String, OrderStatus>()
            var seededStatuses = false
            repository.allOrders.collect { orders ->
                if (!seededStatuses) {
                    orders.forEach { previousStatuses[it.orderId] = it.status }
                    seededStatuses = true
                } else {
                    orders.forEach { ord ->
                        val prev = previousStatuses[ord.orderId]
                        if (prev != null && prev != ord.status) {
                            if (ord.status == OrderStatus.CONFIRMED || ord.status == OrderStatus.VERIFIED) {
                                // Automatically turn ON Admin's Payment Confirmed state when Paystack/Supabase promotes the order
                                setOrderCreditState(ord.orderId, true, CreditVerificationStatus.CONFIRMED_CREDITED)
                                if (confirmedCreditNotifiedOrderIds.add(ord.orderId)) {
                                    ShopNotificationHelper.notifyPaymentConfirmedReceipt(
                                        context = getApplication(),
                                        orderId = ord.orderId,
                                        portalTitle = ord.paymentMethod.title,
                                        amountText = "₦${String.format(java.util.Locale.US, "%,.0f", ord.totalAmount)}"
                                    )
                                    voiceManager.speakText("Order and payment confirmed for ${ord.orderId}. Ready for dispatch.")
                                }
                            } else if (!(ord.status == OrderStatus.CANCELLED && ord.orderId in overriddenCancelOrderIds)) {
                                ShopNotificationHelper.notifyOrderStatusChange(
                                    context = getApplication(),
                                    orderId = ord.orderId,
                                    newStatus = ord.status,
                                    note = ord.verificationNote
                                )
                            }
                        }
                        previousStatuses[ord.orderId] = ord.status
                    }
                }

                val cur = _savedDeliveryInfo.value
                if (cur.fullName.isBlank() && cur.phoneNumber.isBlank() && cur.deliveryAddress.isBlank() && orders.isNotEmpty()) {
                    val latest = orders.first()
                    val cleanAddr = latest.deliveryAddress.replace(Regex("""\s*\[Delivery:[^\]]*\]"""), "").trim()
                    persistDeliveryInfoLocally(
                        fullName = latest.customerName,
                        phoneNumber = latest.customerPhone,
                        deliveryAddress = cleanAddr,
                        senderName = latest.senderName
                    )
                }
            }
        }

        // Real-Time Live Background Sync across all installed devices (every 10s)
        viewModelScope.launch {
            var pollCycleCount = 0
            while (isActive) {
                delay(if (hasCompletedInitialCloudPull) 10000 else 3000)
                try {
                    if (!repository.supabaseSync.isPlaceholderConfig()) {
                        pollCycleCount++
                        val wasBaselineEstablished = hasCompletedInitialCloudPull
                        val syncRes = repository.fetchAndSyncAllFromCloudDetailed()
                        reconcilePendingPaystackOrdersFromCloudInternal()
                        val queuedPreIds = _offlineQueue.value
                            .filter { it.type == OfflineActionType.PREORDER_SYNC }
                            .map { it.referenceId }
                            .toSet()
                        val prePollRes = syncPreOrdersWithCloudInternal(
                            preferLocalIds = queuedPreIds,
                            notifyOnNewRemote = wasBaselineEstablished || isKnownAdminDevice()
                        )
                        if (prePollRes.isSuccess && queuedPreIds.isNotEmpty()) {
                            val remaining = _offlineQueue.value.filterNot { it.type == OfflineActionType.PREORDER_SYNC }
                            _offlineQueue.value = remaining
                            persistOfflineQueue(remaining)
                        }
                        syncPartnerLedgerWithCloudInternal()
                        syncStoreProfileWithCloudInternal()
                        if (pollCycleCount % 3 == 1) {
                            val portalUrl = com.example.util.WebPortalExporter.getSavedCustomPortalUrl(getApplication())
                            val remoteManifest = repository.supabaseSync.fetchAppUpdateManifest(portalUrl).getOrNull()
                            evaluateAppUpdateStatusAndNotify(
                                remoteManifest = remoteManifest,
                                showPopupIfNew = true
                            )
                        }
                        syncForwardedReceiptsWithCloudInternal()
                        runAutomatic30DayHostingBilling()
                        if (syncRes.isSuccess) {
                            val summary = syncRes.getOrThrow()
                            hasCompletedInitialCloudPull = true
                            if (summary.errors.isEmpty()) {
                                _isSupabaseConnected.value = true
                            }
                            _lastSyncTimestamp.value = System.currentTimeMillis()
                            if (wasBaselineEstablished) {
                                val recentCutoffMs = appLaunchTimestampMs - 300_000L
                                val newOrd = summary.latestNewOrder
                                if (summary.newRemoteOrders > 0 && newOrd != null && newOrd.createdAt >= recentCutoffMs) {
                                    voiceManager.speakNewOrderAlert(
                                        customerName = newOrd.customerName.ifBlank { "A shopper" },
                                        totalAmountText = "${newOrd.totalAmount.toInt()} Naira",
                                        orderId = newOrd.orderId
                                    )
                                    _cloudStatusMessage.value = "✅ New Order ${newOrd.orderId} received from ${newOrd.customerName}!"
                                } else if (summary.newRemoteCustomers > 0 && summary.latestNewCustomerCreatedAt >= recentCutoffMs) {
                                    val custName = summary.latestNewCustomerName ?: "New Customer"
                                    voiceManager.speakText("New customer sign up received! $custName just joined Shoppapp.")
                                    _cloudStatusMessage.value = "✅ New customer registration synced: $custName"
                                }
                            }
                        }
                    }
                } catch (_: Exception) {
                    // ignore transient network glitches during background polling
                }
            }
        }
    }

    fun refreshData(onComplete: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch {
            _isRefreshing.value = true
            val res = repository.fetchAndSyncAllFromCloudDetailed()
            val queuedPreIds = _offlineQueue.value
                .filter { it.type == OfflineActionType.PREORDER_SYNC }
                .map { it.referenceId }
                .toSet()
            val preRes = syncPreOrdersWithCloudInternal(
                preferLocalIds = queuedPreIds,
                notifyOnNewRemote = isKnownAdminDevice()
            )
            if (preRes.isSuccess && queuedPreIds.isNotEmpty()) {
                val remaining = _offlineQueue.value.filterNot { it.type == OfflineActionType.PREORDER_SYNC }
                _offlineQueue.value = remaining
                persistOfflineQueue(remaining)
            }
            syncPartnerLedgerWithCloudInternal()
            syncStoreProfileWithCloudInternal()
            syncForwardedReceiptsWithCloudInternal()
            runAutomatic30DayHostingBilling()
            _isRefreshing.value = false
            _lastSyncTimestamp.value = System.currentTimeMillis()
            res.onSuccess { summary ->
                if (summary.errors.isEmpty()) {
                    _isSupabaseConnected.value = true
                    _cloudStatusMessage.value = "✅ Synced: ${summary.syncedProducts} products (${summary.customCloudProducts} custom), ${summary.syncedCustomers} customers, ${summary.syncedOrders} orders & ${_preOrderRequests.value.size} pre-orders."
                } else {
                    _cloudStatusMessage.value = "⚠️ Partial sync: ${summary.errors.joinToString("; ")}"
                }
            }.onFailure { err ->
                if (!repository.supabaseSync.isPlaceholderConfig()) {
                    _cloudStatusMessage.value = "❌ Sync failed: ${err.message}"
                }
            }
            onComplete?.invoke(res.isSuccess)
        }
    }

    fun syncAllCloudRecordsNow(onComplete: ((String) -> Unit)? = null) {
        viewModelScope.launch {
            _isSupabaseBusy.value = true
            _isRefreshing.value = true
            _cloudStatusMessage.value = "🔄 Syncing catalog, customers, orders, pre-orders & receipts with Supabase..."
            val res = repository.fetchAndSyncAllFromCloudDetailed()
            reconcilePendingPaystackOrdersFromCloudInternal()
            val queuedPreIds = _offlineQueue.value
                .filter { it.type == OfflineActionType.PREORDER_SYNC }
                .map { it.referenceId }
                .toSet()
            val preRes = syncPreOrdersWithCloudInternal(
                preferLocalIds = queuedPreIds,
                notifyOnNewRemote = isKnownAdminDevice()
            )
            if (preRes.isSuccess && queuedPreIds.isNotEmpty()) {
                val remaining = _offlineQueue.value.filterNot { it.type == OfflineActionType.PREORDER_SYNC }
                _offlineQueue.value = remaining
                persistOfflineQueue(remaining)
            }
            syncPartnerLedgerWithCloudInternal()
            syncStoreProfileWithCloudInternal()
            syncForwardedReceiptsWithCloudInternal()
            runAutomatic30DayHostingBilling()
            syncPaymentEscrowAndWalletWithCloudInternal()
            processExpiredEscrowReleasesLocalAndCloud()
            _isSupabaseBusy.value = false
            _isRefreshing.value = false
            _lastSyncTimestamp.value = System.currentTimeMillis()
            val msg = if (res.isSuccess) {
                val s = res.getOrThrow()
                if (s.errors.isEmpty()) {
                    _isSupabaseConnected.value = true
                    "✅ Live Sync Complete! Cloud: ${s.syncedProducts} products (${s.customCloudProducts} uploaded), ${s.syncedCustomers} customers (+${s.newRemoteCustomers} new), ${s.syncedOrders} orders (+${s.newRemoteOrders} new), ${_preOrderRequests.value.size} pre-orders | Pushed local: ${s.pushedLocalProducts} prod, ${s.pushedLocalCustomers} cust, ${s.pushedLocalOrders} ord."
                } else {
                    "⚠️ Sync completed with table warnings: ${s.errors.joinToString("; ")}"
                }
            } else {
                "❌ ${res.exceptionOrNull()?.message ?: "Supabase not connected on this device."}"
            }
            _cloudStatusMessage.value = msg
            onComplete?.invoke(msg)
        }
    }

    fun checkForAppUpdates(
        showPopupIfFound: Boolean = true,
        onResult: ((isLatest: Boolean, message: String) -> Unit)? = null
    ) {
        val isPassiveCheck = onResult == null
        if (isPassiveCheck && (_isRefreshing.value || (System.currentTimeMillis() - _lastSyncTimestamp.value) < 60_000L)) {
            return
        }
        viewModelScope.launch {
            if (!isPassiveCheck) {
                _isRefreshing.value = true
                _cloudStatusMessage.value = "🔄 Checking for app updates..."
            }
            val syncRes = if (isPassiveCheck) Result.success(0) else repository.fetchAndSyncAllFromCloud()
            if (!isPassiveCheck) {
                syncStoreProfileWithCloudInternal()
            }
            val portalUrl = com.example.util.WebPortalExporter.getSavedCustomPortalUrl(getApplication())
            val remoteManifest = repository.supabaseSync.fetchAppUpdateManifest(portalUrl).getOrNull()
            if (!isPassiveCheck) {
                _isRefreshing.value = false
                _lastSyncTimestamp.value = System.currentTimeMillis()
            }

            val (installedCode, installedName) = getInstalledAppVersion()
            val profile = _storeProfile.value
            val effectiveRemoteCode = maxOf(
                remoteManifest?.versionCode ?: 1,
                profile.latestAppVersionCode
            )
            val effectiveRemoteName = remoteManifest?.versionName?.takeIf { it.isNotBlank() }
                ?: profile.latestAppVersionName.ifBlank { installedName }
            val directManifestUrl = remoteManifest?.downloadUrl?.let {
                com.example.util.WebPortalExporter.normalizeApkOrPortalUrl(it)
            }.orEmpty().takeIf { com.example.util.WebPortalExporter.isDirectApkReleaseUrl(it) }
            val profileDirectApkUrl = com.example.util.WebPortalExporter.normalizeApkOrPortalUrl(profile.apkDownloadUrl)
                .takeIf { com.example.util.WebPortalExporter.isDirectApkReleaseUrl(it) }

            val effectiveDownloadUrl = listOfNotNull(
                directManifestUrl,
                profileDirectApkUrl,
                com.example.util.WebPortalExporter.DEFAULT_GITHUB_APK_RELEASE_URL,
                remoteManifest?.downloadUrl,
                profile.apkDownloadUrl,
                portalUrl,
                com.example.util.WebPortalExporter.DEFAULT_LIVE_PORTAL_URL
            ).map { com.example.util.WebPortalExporter.normalizeApkOrPortalUrl(it) }
                .firstOrNull {
                    it.isNotBlank() &&
                        !com.example.util.WebPortalExporter.isAiStudioPreviewHost(it) &&
                        !com.example.util.WebPortalExporter.isLegacyDeprecatedHost(it)
                }.orEmpty()

            if (effectiveDownloadUrl.isNotBlank()) {
                val remoteOrPortal = com.example.util.WebPortalExporter.normalizePortalUrl(portalUrl)
                if (remoteOrPortal.isNotBlank() &&
                    com.example.util.WebPortalExporter.getSavedCustomPortalUrl(getApplication()).isBlank()
                ) {
                    com.example.util.WebPortalExporter.saveCustomPortalUrl(getApplication(), remoteOrPortal)
                }
                val cleanCurrentApk = com.example.util.WebPortalExporter.normalizeApkOrPortalUrl(profile.apkDownloadUrl)
                if (cleanCurrentApk.isBlank() ||
                    (!com.example.util.WebPortalExporter.isDirectApkReleaseUrl(cleanCurrentApk) &&
                        com.example.util.WebPortalExporter.isDirectApkReleaseUrl(effectiveDownloadUrl))
                ) {
                    updateStoreProfile(profile.copy(apkDownloadUrl = effectiveDownloadUrl), syncToCloud = false)
                }
            }

            val forcePopupOnManual = showPopupIfFound && onResult != null
            val foundUpdate = evaluateAppUpdateStatusAndNotify(
                remoteManifest = remoteManifest,
                showPopupIfNew = showPopupIfFound,
                forcePopup = forcePopupOnManual
            )
            if (foundUpdate) {
                val shownVer = _latestVersionName.value.ifBlank { effectiveRemoteName }
                val msg = "🚀 New update v$shownVer (Build $effectiveRemoteCode) available!"
                _cloudStatusMessage.value = msg
                onResult?.invoke(false, msg)
            } else {
                val msg = if (syncRes.isSuccess) {
                    "✅ App v$installedName (Build $installedCode) is up to date & live cloud synced."
                } else {
                    "✅ Installed App v$installedName (Build $installedCode) is on the latest build."
                }
                _cloudStatusMessage.value = msg
                onResult?.invoke(true, msg)
            }
        }
    }

    // Auth Screen Tab State (0 = Sign In, 1 = Sign Up)
    private val _authTab = MutableStateFlow(0)
    val authTab: StateFlow<Int> = _authTab.asStateFlow()

    fun resetCheckoutSessionForNewOrder() {
        _activeReceipt.value = null
        _pendingSharedReceipt.value = null
        if (_paystackCheckoutState.value.purpose != "PARTNER_HOSTING_FEE" ||
            _paystackCheckoutState.value.isVerifiedPaid
        ) {
            _paystackCheckoutState.value = com.example.data.remote.PaystackCheckoutUiState()
        }
        clearCheckoutSnapshot()
        clearCheckoutOneTimeAccount()
        screenStack.removeAll { it == AppScreen.CHECKOUT }
        _checkoutSessionNonce.value = _checkoutSessionNonce.value + 1L
    }

    fun completeAndResetCheckoutReceiptSession() {
        resetCheckoutSessionForNewOrder()
        navigateToHome()
    }

    fun finishCheckoutAndOpenOrders() {
        resetCheckoutSessionForNewOrder()
        _isFullScreen.value = false
        _currentScreen.value = AppScreen.ORDERS
        reportCustomerOnlineHeartbeat(screenName = AppScreen.ORDERS.name)
    }

    fun openCheckoutToResumeOrder(orderId: String) {
        val ord = allOrders.value.find { it.orderId == orderId } ?: return
        _checkoutSnapshot.value = _checkoutSnapshot.value.copy(
            pendingOrderId = ord.orderId,
            isSubmissionFailedOrInterrupted = true,
            stepName = "UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL",
            paymentReference = ord.paymentReference,
            useWalletBalance = ord.walletAmountUsed > 0.0
        )
        _paystackCheckoutState.value = com.example.data.remote.PaystackCheckoutUiState(
            orderId = ord.orderId,
            reference = ord.paymentReference,
            purpose = "ORDER_CHECKOUT",
            statusMessage = "Resume or switch payment option for Order ${ord.orderId}"
        )
        screenStack.removeAll { it == AppScreen.CHECKOUT }
        _isFullScreen.value = false
        _currentScreen.value = AppScreen.CHECKOUT
        _activeWorkspace.value = resolveWorkspaceForScreen(AppScreen.CHECKOUT)
        reportCustomerOnlineHeartbeat(screenName = AppScreen.CHECKOUT.name)
    }

    // Navigation Methods
    fun navigateTo(screen: AppScreen) {
        if (_currentScreen.value != screen) {
            val leavingCheckout = _currentScreen.value == AppScreen.CHECKOUT
            if (_currentScreen.value == AppScreen.ADMIN_CONTROL_ROOM && screen != AppScreen.ADMIN_CONTROL_ROOM) {
                _isFullScreen.value = false
            }
            val keepCheckoutInStack = if (leavingCheckout) {
                val ps = _paystackCheckoutState.value
                val pendingOrdId = _checkoutSnapshot.value.pendingOrderId
                val pendingOrd = pendingOrdId.takeIf { it.isNotBlank() }?.let { pid ->
                    allOrders.value.find { it.orderId == pid }
                }
                val hasUnpaidPendingOrder = pendingOrd != null &&
                    !pendingOrd.isCreditAlertConfirmed &&
                    pendingOrd.cashlessState == CashlessEscrowState.UNPAID
                val checkoutDone = (ps.isVerifiedPaid && ps.purpose != "PARTNER_HOSTING_FEE") ||
                    (_cartItems.value.isEmpty() && !hasUnpaidPendingOrder)
                if (checkoutDone) {
                    resetCheckoutSessionForNewOrder()
                    false
                } else {
                    true
                }
            } else {
                true
            }
            if (screen == AppScreen.CHECKOUT && _cartItems.value.isNotEmpty()) {
                val ps = _paystackCheckoutState.value
                if (ps.purpose != "PARTNER_HOSTING_FEE" && ps.isVerifiedPaid) {
                    _paystackCheckoutState.value = com.example.data.remote.PaystackCheckoutUiState()
                    _checkoutSessionNonce.value = _checkoutSessionNonce.value + 1L
                }
            }
            if (keepCheckoutInStack) {
                screenStack.add(_currentScreen.value)
            }
            _currentScreen.value = screen
            _activeWorkspace.value = resolveWorkspaceForScreen(screen)
            if (screen != AppScreen.ADMIN_CONTROL_ROOM && !(screen == AppScreen.AUTH && _currentCustomer.value == null)) {
                reportCustomerOnlineHeartbeat(screenName = screen.name)
            }
        }
    }

    fun navigateToSignUp() {
        _authTab.value = 1
        navigateTo(AppScreen.AUTH)
    }

    fun navigateToSignIn() {
        _authTab.value = 0
        navigateTo(AppScreen.AUTH)
    }

    fun navigateBack(): Boolean {
        val leavingCheckout = _currentScreen.value == AppScreen.CHECKOUT
        if (leavingCheckout) {
            val ps = _paystackCheckoutState.value
            if ((ps.isVerifiedPaid && ps.purpose != "PARTNER_HOSTING_FEE") || _cartItems.value.isEmpty()) {
                resetCheckoutSessionForNewOrder()
            }
        }
        if (screenStack.isNotEmpty()) {
            val dest = screenStack.removeAt(screenStack.size - 1)
            if (_currentScreen.value == AppScreen.ADMIN_CONTROL_ROOM && dest != AppScreen.ADMIN_CONTROL_ROOM) {
                _isFullScreen.value = false
            }
            _currentScreen.value = dest
            _activeWorkspace.value = resolveWorkspaceForScreen(dest)
            if (dest != AppScreen.ADMIN_CONTROL_ROOM) {
                reportCustomerOnlineHeartbeat(screenName = dest.name)
            }
            return true
        }
        if (_currentScreen.value != AppScreen.HOME) {
            _isFullScreen.value = false
            _currentScreen.value = AppScreen.HOME
            _activeWorkspace.value = ActiveWorkspace.CUSTOMER
            reportCustomerOnlineHeartbeat(screenName = AppScreen.HOME.name)
            return true
        }
        return false
    }

    fun navigateToHome() {
        if (_currentScreen.value == AppScreen.CHECKOUT) {
            val ps = _paystackCheckoutState.value
            if ((ps.isVerifiedPaid && ps.purpose != "PARTNER_HOSTING_FEE") || _cartItems.value.isEmpty()) {
                resetCheckoutSessionForNewOrder()
            }
        }
        screenStack.clear()
        _isFullScreen.value = false
        _currentScreen.value = AppScreen.HOME
        _activeWorkspace.value = ActiveWorkspace.CUSTOMER
        reportCustomerOnlineHeartbeat(screenName = AppScreen.HOME.name)
    }

    fun selectCategory(category: String?) {
        _selectedCategory.value = category
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSortOption(option: CatalogSortOption) {
        _sortOption.value = option
    }

    fun setPriceRangeFilter(filter: PriceRangeFilter) {
        _priceRangeFilter.value = filter
    }

    fun setInStockOnly(enabled: Boolean) {
        _inStockOnly.value = enabled
    }

    fun selectBrandFilter(brand: String?) {
        _selectedBrandFilter.value = brand
    }

    // Recent Search History (#7)
    private fun loadRecentSearches(): List<String> {
        val raw = adminPrefs.getString("recent_searches_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                arr.optString(i).trim().takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private val _recentSearches = MutableStateFlow(loadRecentSearches())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    fun recordRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        val updated = (listOf(clean) + _recentSearches.value.filterNot { it.equals(clean, ignoreCase = true) }).take(8)
        _recentSearches.value = updated
        val arr = JSONArray().apply { updated.forEach { put(it) } }
        adminPrefs.edit().putString("recent_searches_json", arr.toString()).apply()
    }

    fun clearRecentSearches() {
        _recentSearches.value = emptyList()
        adminPrefs.edit().remove("recent_searches_json").apply()
    }

    fun toggleBackInStockWatch(product: Product): Boolean {
        val current = _backInStockProductIds.value.toMutableSet()
        val added = if (current.contains(product.id)) {
            current.remove(product.id)
            false
        } else {
            current.add(product.id)
            true
        }
        _backInStockProductIds.value = current
        adminPrefs.edit().putStringSet("back_in_stock_product_ids", current).apply()
        return added
    }

    // Single-click Product View
    fun openProductDetails(product: Product) {
        val resolvedProduct = allProducts.value.find { it.id == product.id } ?: product
        _selectedProduct.value = resolvedProduct
        val firstVariant = resolvedProduct.variantPrices.firstOrNull()
        _detailBrand.value = firstVariant?.brand?.takeIf { it.isNotBlank() }
            ?: resolvedProduct.availableBrands.firstOrNull() ?: resolvedProduct.brand
        _detailSize.value = firstVariant?.size?.takeIf { it.isNotBlank() }
            ?: resolvedProduct.availableSizes.firstOrNull() ?: "Standard"
        _detailColor.value = if (firstVariant != null && firstVariant.colorName.isNotBlank()) {
            resolvedProduct.availableColors.find { it.name.equals(firstVariant.colorName, ignoreCase = true) }
                ?: ProductColor(firstVariant.colorName, firstVariant.colorHex.ifBlank { "#1E40AF" })
        } else {
            resolvedProduct.availableColors.firstOrNull() ?: ProductColor("Default", "#1E40AF")
        }
        navigateTo(AppScreen.PRODUCT_DETAIL)
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            com.example.util.ProductImageHelper.preloadSingleProductGallery(getApplication(), resolvedProduct)
        }
        val updatedRecent = (listOf(resolvedProduct.id) + _recentlyViewedProductIds.value.filterNot { it == resolvedProduct.id }).take(12)
        _recentlyViewedProductIds.value = updatedRecent
        adminPrefs.edit().putString("recently_viewed_product_ids", updatedRecent.joinToString(",")).apply()
    }

    fun updateSelectedProduct(product: Product) {
        _selectedProduct.value = product
    }

    fun setDetailBrand(brand: String) {
        _detailBrand.value = brand
    }

    fun setDetailSize(size: String) {
        _detailSize.value = size
    }

    fun setDetailColor(color: ProductColor) {
        _detailColor.value = color
    }

    // =========================================================================
    // ATOMIC 15-MINUTE CART RESERVATION LOCKS (CONCURRENCY GUARD & GUEST TRANSFER)
    // =========================================================================
    private val CART_RESERVATION_TTL_MS = 15L * 60L * 1000L
    private val cartLockMutex = kotlinx.coroutines.sync.Mutex()
    private val _guestSessionId = MutableStateFlow(resolveGuestStableId())
    val guestSessionId: StateFlow<String> = _guestSessionId.asStateFlow()

    private fun loadPersistedCartLocks(): List<CartReservationLock> {
        val raw = adminPrefs.getString("cart_reservation_locks_json", null) ?: return emptyList()
        val now = System.currentTimeMillis()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val o = arr.optJSONObject(idx) ?: return@mapNotNull null
                val exp = o.optLong("reservationExpiresAtMs", o.optLong("expiresAtMs", 0L))
                if (exp <= now) return@mapNotNull null
                val prodId = o.optString("productId", "")
                val holder = o.optString("reservedBySessionOrUser", o.optString("holderId", ""))
                val varKey = o.optString("variantKey", "default").ifBlank { "default" }
                if (prodId.isBlank() || holder.isBlank()) return@mapNotNull null
                CartReservationLock(
                    lockId = o.optString("lockId", "LOCK-${prodId}-${holder.takeLast(6)}"),
                    productId = prodId,
                    variantKey = varKey,
                    quantity = o.optInt("quantity", 1).coerceAtLeast(1),
                    reservedBySessionOrUser = holder,
                    reservationExpiresAtMs = exp,
                    updatedAtMs = o.optLong("updatedAtMs", o.optLong("reservedAtMs", now))
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistCartLocks(list: List<CartReservationLock>) {
        val arr = JSONArray()
        list.forEach { lock ->
            arr.put(JSONObject().apply {
                put("lockId", lock.lockId)
                put("productId", lock.productId)
                put("variantKey", lock.variantKey)
                put("quantity", lock.quantity)
                put("reservedBySessionOrUser", lock.reservedBySessionOrUser)
                put("reservationExpiresAtMs", lock.reservationExpiresAtMs)
                put("updatedAtMs", lock.updatedAtMs)
            })
        }
        adminPrefs.edit().putString("cart_reservation_locks_json", arr.toString()).apply()
    }

    private val _cartLocks = MutableStateFlow(loadPersistedCartLocks())
    val cartLocks: StateFlow<List<CartReservationLock>> = _cartLocks.asStateFlow()

    fun currentCartHolderId(): String =
        _currentCustomer.value?.id?.takeIf { it.isNotBlank() } ?: _guestSessionId.value

    @Synchronized
    fun sweepExpiredCartLocks(nowMs: Long = System.currentTimeMillis()): Int {
        val current = _cartLocks.value
        val active = current.filter { it.reservationExpiresAtMs > nowMs }
        val removed = current.size - active.size
        if (removed > 0) {
            _cartLocks.value = active
            persistCartLocks(active)
        }
        return removed
    }

    fun reservedByOtherSessionQuantity(
        productId: String,
        nowMs: Long = System.currentTimeMillis(),
        myHolderId: String = currentCartHolderId()
    ): Int {
        return _cartLocks.value
            .filter { it.productId == productId && it.reservationExpiresAtMs > nowMs && it.reservedBySessionOrUser != myHolderId }
            .sumOf { it.quantity }
    }

    fun availableStockForCurrentSession(
        product: Product,
        nowMs: Long = System.currentTimeMillis()
    ): Int {
        val reservedOther = reservedByOtherSessionQuantity(product.id, nowMs)
        return (product.stockQuantity - reservedOther).coerceAtLeast(0)
    }

    fun isReservedInAnotherCart(
        product: Product,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val reservedOther = reservedByOtherSessionQuantity(product.id, nowMs)
        return reservedOther > 0 && (product.stockQuantity - reservedOther) <= 0
    }

    fun currentSessionLockExpiresAt(
        productId: String,
        nowMs: Long = System.currentTimeMillis()
    ): Long {
        val myHolder = currentCartHolderId()
        return _cartLocks.value
            .filter { it.productId == productId && it.reservedBySessionOrUser == myHolder && it.reservationExpiresAtMs > nowMs }
            .maxOfOrNull { it.reservationExpiresAtMs } ?: 0L
    }

    @Synchronized
    fun applyExternalCartReservationLock(
        productId: String,
        otherHolderId: String,
        quantity: Int,
        ttlMs: Long = CART_RESERVATION_TTL_MS,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (productId.isBlank() || otherHolderId.isBlank() || quantity <= 0) return
        val next = _cartLocks.value
            .filter { it.reservationExpiresAtMs > nowMs && !(it.productId == productId && it.reservedBySessionOrUser == otherHolderId) } +
            CartReservationLock(
                lockId = "LOCK-${productId}-${otherHolderId.takeLast(6)}",
                productId = productId,
                variantKey = "default",
                quantity = quantity,
                reservedBySessionOrUser = otherHolderId,
                reservationExpiresAtMs = nowMs + ttlMs.coerceAtLeast(1_000L),
                updatedAtMs = nowMs
            )
        _cartLocks.value = next
        persistCartLocks(next)
    }

    @Synchronized
    private fun upsertLocalSessionCartLock(
        productId: String,
        newSessionTotalQty: Int,
        nowMs: Long = System.currentTimeMillis(),
        variantKey: String = "default"
    ) {
        val holder = currentCartHolderId()
        val active = _cartLocks.value.filter { it.reservationExpiresAtMs > nowMs }
        val withoutMine = active.filterNot { it.productId == productId && it.reservedBySessionOrUser == holder }
        val next = if (newSessionTotalQty > 0) {
            withoutMine + CartReservationLock(
                lockId = "LOCK-${productId}-${holder.takeLast(6)}",
                productId = productId,
                variantKey = variantKey,
                quantity = newSessionTotalQty,
                reservedBySessionOrUser = holder,
                reservationExpiresAtMs = nowMs + CART_RESERVATION_TTL_MS,
                updatedAtMs = nowMs
            )
        } else {
            withoutMine
        }
        _cartLocks.value = next
        persistCartLocks(next)
    }

    @Synchronized
    fun releaseAllCartLocksForCurrentSession() {
        val holder = currentCartHolderId()
        val now = System.currentTimeMillis()
        val releasedMine = _cartLocks.value.filter { it.reservedBySessionOrUser == holder }
        val next = _cartLocks.value.filter { it.reservationExpiresAtMs > now && it.reservedBySessionOrUser != holder }
        _cartLocks.value = next
        persistCartLocks(next)
        if (releasedMine.isNotEmpty() && !repository.supabaseSync.isPlaceholderConfig() && isOnline.value) {
            viewModelScope.launch {
                releasedMine.forEach { lock ->
                    repository.supabaseSync.releaseCartReservationRpc(
                        productId = lock.productId,
                        variantKey = lock.variantKey,
                        sessionOrUser = holder
                    )
                }
            }
        }
    }

    @Synchronized
    fun transferGuestCartLocksToCustomer(customerId: String) {
        val cleanCustomerId = customerId.trim()
        val guestId = _guestSessionId.value
        if (cleanCustomerId.isBlank() || guestId.isBlank() || cleanCustomerId == guestId) return
        val now = System.currentTimeMillis()
        val active = _cartLocks.value.filter { it.reservationExpiresAtMs > now }
        var transferred = false
        val mergedByProduct = mutableMapOf<String, CartReservationLock>()
        active.forEach { lock ->
            if (lock.reservedBySessionOrUser == guestId || lock.reservedBySessionOrUser == cleanCustomerId) {
                if (lock.reservedBySessionOrUser == guestId) transferred = true
                val existing = mergedByProduct[lock.productId]
                val nextQty = (existing?.quantity ?: 0) + lock.quantity
                mergedByProduct[lock.productId] = CartReservationLock(
                    lockId = "LOCK-${lock.productId}-${cleanCustomerId.takeLast(6)}",
                    productId = lock.productId,
                    variantKey = lock.variantKey,
                    quantity = nextQty,
                    reservedBySessionOrUser = cleanCustomerId,
                    reservationExpiresAtMs = maxOf(existing?.reservationExpiresAtMs ?: lock.reservationExpiresAtMs, now + CART_RESERVATION_TTL_MS),
                    updatedAtMs = now
                )
            }
        }
        if (transferred) {
            val others = active.filterNot { it.reservedBySessionOrUser == guestId || it.reservedBySessionOrUser == cleanCustomerId }
            val nextLocks = others + mergedByProduct.values
            _cartLocks.value = nextLocks
            persistCartLocks(nextLocks)
            if (!repository.supabaseSync.isPlaceholderConfig() && isOnline.value) {
                viewModelScope.launch {
                    repository.supabaseSync.transferGuestCartLocksToUserRpc(guestId, cleanCustomerId)
                }
            }
        }
    }

    // Cart Operations with Strict Stock & Synchronized 15-Minute Reservation Lock
    @Synchronized
    fun addToCart(
        product: Product,
        brand: String = product.availableBrands.firstOrNull() ?: product.brand,
        size: String = product.availableSizes.firstOrNull() ?: "Standard",
        color: ProductColor = product.availableColors.firstOrNull() ?: ProductColor("Default", "#1E40AF"),
        quantity: Int = 1,
        customBargainPrice: Double? = null,
        bargainNote: String = "",
        onFeedback: ((Boolean, String) -> Unit)? = null
    ) {
        if (isProductCatalogLocked(product)) {
            onFeedback?.invoke(false, "🔒 '${product.title}' is Display Only — Hosting period ended and Add-to-Cart is locked by Admin.")
            return
        }
        if (product.stockQuantity <= 0) {
            onFeedback?.invoke(false, "Sorry, '${product.title}' is currently Out of Stock.")
            return
        }

        val nowMs = System.currentTimeMillis()
        sweepExpiredCartLocks(nowMs)
        val holderId = currentCartHolderId()
        val reservedOther = reservedByOtherSessionQuantity(product.id, nowMs, holderId)
        val currentList = _cartItems.value.toMutableList()
        val alreadyInCartForProduct = currentList.filter { it.product.id == product.id }.sumOf { it.quantity }
        val remainingStock = (product.stockQuantity - reservedOther - alreadyInCartForProduct).coerceAtLeast(0)
        if (remainingStock <= 0) {
            val msg = if (reservedOther > 0) {
                "Currently Reserved in Another Cart — '${product.title}' is held temporarily in another shopper's cart."
            } else {
                "Maximum available stock (${product.stockQuantity}) already in your cart."
            }
            onFeedback?.invoke(false, msg)
            return
        }

        val allowedQuantity = quantity.coerceIn(1, remainingStock)
        val promoDisc = getEffectiveDiscountPercent(product.category)
        val catalogPrice = product.calculatePrice(brand, size, promoDisc, color.name)
        val finalUnitPrice = customBargainPrice ?: catalogPrice
        val isBargained = customBargainPrice != null && customBargainPrice < catalogPrice

        val existingIndex = currentList.indexOfFirst {
            it.product.id == product.id && it.selectedBrand == brand && it.selectedSize == size && it.selectedColor.name == color.name && it.isBargained == isBargained
        }

        if (existingIndex >= 0) {
            val item = currentList[existingIndex]
            currentList[existingIndex] = item.copy(quantity = item.quantity + allowedQuantity)
        } else {
            currentList.add(
                CartItem(
                    product = product,
                    selectedBrand = brand,
                    selectedSize = size,
                    selectedColor = color,
                    unitPrice = finalUnitPrice,
                    originalPrice = catalogPrice,
                    isBargained = isBargained,
                    bargainNote = bargainNote,
                    quantity = allowedQuantity
                )
            )
        }
        val nextSessionProdQty = alreadyInCartForProduct + allowedQuantity
        upsertLocalSessionCartLock(product.id, nextSessionProdQty, nowMs)
        _cartItems.value = currentList
        persistCartItems(currentList)
        // Clear any prior completed order receipt / verified Paystack state so placing a new order works immediately without restarting the app
        _activeReceipt.value = null
        if (_currentScreen.value != AppScreen.CHECKOUT) {
            screenStack.removeAll { it == AppScreen.CHECKOUT }
        }
        val prevPaystack = _paystackCheckoutState.value
        if (prevPaystack.purpose != "PARTNER_HOSTING_FEE" &&
            (prevPaystack.isVerifiedPaid || (_currentScreen.value != AppScreen.CHECKOUT && prevPaystack.orderId.isNotBlank()))
        ) {
            _paystackCheckoutState.value = com.example.data.remote.PaystackCheckoutUiState()
            _checkoutSessionNonce.value = _checkoutSessionNonce.value + 1L
        }
        if (!repository.supabaseSync.isPlaceholderConfig() && isOnline.value) {
            viewModelScope.launch {
                cartLockMutex.withLock {
                    val variantKey = "$brand|$size|${color.name}"
                    val rpcRes = repository.supabaseSync.reserveCartItemAtomicRpc(
                        productId = product.id,
                        variantKey = variantKey,
                        quantity = nextSessionProdQty,
                        sessionOrUser = holderId,
                        ttlMinutes = 15
                    )
                    rpcRes.onFailure { err ->
                        val msgErr = err.message.orEmpty()
                        if (msgErr.contains("RESERVED_BY_OTHER", ignoreCase = true) ||
                            msgErr.contains("INSUFFICIENT_STOCK", ignoreCase = true)
                        ) {
                            applyExternalCartReservationLock(
                                productId = product.id,
                                otherHolderId = "remote_active_cart",
                                quantity = product.stockQuantity,
                                ttlMs = CART_RESERVATION_TTL_MS
                            )
                            val rollback = _cartItems.value.filterNot { it.product.id == product.id }
                            _cartItems.value = rollback
                            persistCartItems(rollback)
                        }
                    }
                }
            }
        }
        val msg = if (allowedQuantity < quantity) {
            "Reserved $allowedQuantity unit(s) for 15 min (capped at ${remainingStock} available)."
        } else {
            "'${product.title}' reserved in your cart for 15 mins!"
        }
        onFeedback?.invoke(true, msg)
    }

    @Synchronized
    fun updateCartQuantity(cartItemId: String, delta: Int) {
        val nowMs = System.currentTimeMillis()
        sweepExpiredCartLocks(nowMs)
        val currentList = _cartItems.value.toMutableList()
        val index = currentList.indexOfFirst { it.cartItemId == cartItemId }
        if (index >= 0) {
            val item = currentList[index]
            if (delta > 0) {
                val totalForProd = currentList.filter { it.product.id == item.product.id }.sumOf { it.quantity }
                val reservedOther = reservedByOtherSessionQuantity(item.product.id, nowMs)
                val allowedExtra = (item.product.stockQuantity - reservedOther - totalForProd).coerceAtLeast(0)
                val safeDelta = delta.coerceAtMost(allowedExtra)
                if (safeDelta <= 0) return
                currentList[index] = item.copy(quantity = item.quantity + safeDelta)
            } else {
                val newQty = item.quantity + delta
                if (newQty <= 0) {
                    currentList.removeAt(index)
                } else {
                    currentList[index] = item.copy(quantity = newQty)
                }
            }
            val nextQtyForProd = currentList.filter { it.product.id == item.product.id }.sumOf { it.quantity }
            upsertLocalSessionCartLock(item.product.id, nextQtyForProd, nowMs)
            _cartItems.value = currentList
            persistCartItems(currentList)
        }
    }

    fun autoUnlockBargainByBoostingQuantity() {
        val currentList = _cartItems.value.toMutableList()
        if (currentList.isEmpty()) return
        val config = _adminBargainConfig.value
        val threshold = config.minCheckoutThreshold
        val currentSubtotal = currentList.sumOf { it.unitPrice * it.quantity }
        if (currentSubtotal >= threshold) return

        val needed = threshold - currentSubtotal
        val itemToBoost = currentList.maxByOrNull { it.unitPrice } ?: currentList.first()
        val unitPrice = itemToBoost.unitPrice
        if (unitPrice <= 0) return
        val totalForProd = currentList.filter { it.product.id == itemToBoost.product.id }.sumOf { it.quantity }
        val reservedOther = reservedByOtherSessionQuantity(itemToBoost.product.id)
        val maxExtra = (itemToBoost.product.stockQuantity - reservedOther - totalForProd).coerceAtLeast(0)
        if (maxExtra <= 0) return
        val additionalQtyNeeded = kotlin.math.ceil(needed / unitPrice).toInt().coerceIn(1, maxExtra)

        val index = currentList.indexOfFirst { it.cartItemId == itemToBoost.cartItemId }
        if (index >= 0) {
            val item = currentList[index]
            currentList[index] = item.copy(quantity = item.quantity + additionalQtyNeeded)
            val nextQtyForProd = currentList.filter { it.product.id == item.product.id }.sumOf { it.quantity }
            upsertLocalSessionCartLock(item.product.id, nextQtyForProd)
            _cartItems.value = currentList
            persistCartItems(currentList)
        }
    }

    @Synchronized
    fun removeCartItem(cartItemId: String) {
        val removedItem = _cartItems.value.find { it.cartItemId == cartItemId }
        val next = _cartItems.value.filterNot { it.cartItemId == cartItemId }
        _cartItems.value = next
        persistCartItems(next)
        if (removedItem != null) {
            val remainingQty = next.filter { it.product.id == removedItem.product.id }.sumOf { it.quantity }
            upsertLocalSessionCartLock(removedItem.product.id, remainingQty)
            if (remainingQty <= 0 && !repository.supabaseSync.isPlaceholderConfig() && isOnline.value) {
                val holder = currentCartHolderId()
                val variantKey = "${removedItem.selectedBrand}|${removedItem.selectedSize}|${removedItem.selectedColor.name}"
                viewModelScope.launch {
                    repository.supabaseSync.releaseCartReservationRpc(
                        productId = removedItem.product.id,
                        variantKey = variantKey,
                        sessionOrUser = holder
                    )
                }
            }
        }
    }

    @Synchronized
    fun clearCart() {
        _cartItems.value = emptyList()
        persistCartItems(emptyList())
        releaseAllCartLocksForCurrentSession()
    }

    fun reorderFromOrder(order: Order): Pair<Int, Int> {
        val products = allProducts.value
        if (products.isEmpty()) return 0 to 0
        val linePattern = Regex("""^(\d+)\s*x\s+([^(]+?)(?:\s*\(([^)]+)\))?""", RegexOption.IGNORE_CASE)
        var addedLines = 0
        var skippedLines = 0
        order.itemsSummary.split(";", "\n").forEach { raw ->
            val line = raw.trim()
            if (line.isBlank()) return@forEach
            val match = linePattern.find(line)
            if (match != null) {
                val qty = match.groupValues[1].toIntOrNull()?.coerceAtLeast(1) ?: 1
                val title = match.groupValues[2].trim()
                val variants = match.groupValues.getOrNull(3)?.split(",")?.map { it.trim() }.orEmpty()
                val matchedProd = products.find { it.title.equals(title, ignoreCase = true) }
                    ?: products.find { it.title.contains(title, ignoreCase = true) }
                if (matchedProd != null && matchedProd.stockQuantity > 0 && !isProductCatalogLocked(matchedProd)) {
                    val brand = variants.getOrNull(0)?.takeIf { it.isNotBlank() }
                        ?: matchedProd.availableBrands.firstOrNull() ?: matchedProd.brand
                    val size = variants.getOrNull(1)?.takeIf { it.isNotBlank() }
                        ?: matchedProd.availableSizes.firstOrNull() ?: "Standard"
                    val colorName = variants.getOrNull(2).orEmpty()
                    val color = matchedProd.availableColors.find { it.name.equals(colorName, ignoreCase = true) }
                        ?: matchedProd.availableColors.firstOrNull()
                        ?: ProductColor("Default", "#1E40AF")
                    var didAdd = false
                    addToCart(
                        product = matchedProd,
                        brand = brand,
                        size = size,
                        color = color,
                        quantity = qty,
                        onFeedback = { success, _ -> didAdd = success }
                    )
                    if (didAdd) addedLines++ else skippedLines++
                } else {
                    skippedLines++
                }
            }
        }
        return addedLines to skippedLines
    }

    // Checkout & Order Placement (with Loyalty Points, Delivery Zone, Wallet & Escrow support)
    fun placeOrder(
        customerName: String,
        customerEmail: String,
        customerPhone: String,
        deliveryAddress: String,
        paymentMethod: PaymentMethod,
        paymentAccountOrTerminal: String,
        paymentReference: String,
        senderName: String,
        deliveryConditionTitle: String,
        deliveryFeeAmount: Double,
        vatAmount: Double = 0.0,
        receiptImageUrl: String = "",
        customBargainTotal: Double? = null,
        appliedCouponCode: String = "",
        couponDiscountAmount: Double = 0.0,
        loyaltyPointsRedeemed: Int = 0,
        loyaltyDiscountAmount: Double = 0.0,
        specialLoyaltyOfferClaimed: Boolean = false,
        specialLoyaltyPriorOrderIds: List<String> = emptyList(),
        isCreditAlertReceived: Boolean = false,
        creditVerificationStatus: CreditVerificationStatus = CreditVerificationStatus.PENDING_CREDIT,
        walletAmountUsed: Double = 0.0,
        savedCardLast4: String = "",
        onSuccess: (Order) -> Unit,
        onFailure: (String) -> Unit
    ) {
        viewModelScope.launch {
            val items = reloadPersistedCartIfEmpty()
            val lockedCartItem = items.firstOrNull { isProductCatalogLocked(it.product) }
            if (lockedCartItem != null) {
                onFailure("Cannot place order: '${lockedCartItem.product.title}' is currently Display Only (Admin Catalog Lock active).")
                return@launch
            }
            val baseSummary = items.joinToString(";\n") {
                val unitFormatted = String.format(Locale.US, "%,.0f", it.unitPrice)
                val lineFormatted = String.format(Locale.US, "%,.0f", it.unitPrice * it.quantity)
                "${it.quantity}x ${it.product.title} (${it.selectedBrand}, ${it.selectedSize}, ${it.selectedColor.name}) @ ₦$unitFormatted each = ₦$lineFormatted"
            }
            val hasOverseasSourced = items.any { it.product.sourcingOrigin == ProductSourcingOrigin.OVERSEAS_SOURCED }
            val hasLocalSourced = items.any { it.product.sourcingOrigin == ProductSourcingOrigin.LOCAL_SOURCED }
            val resolvedOrderSourcing = if (hasOverseasSourced) {
                ProductSourcingOrigin.OVERSEAS_SOURCED
            } else {
                ProductSourcingOrigin.LOCAL_SOURCED
            }
            val sourcingTag = when {
                hasOverseasSourced && hasLocalSourced -> " [Sourcing:MIXED]"
                hasOverseasSourced -> " [Sourcing:OVERSEAS_SOURCED]"
                else -> " [Sourcing:LOCAL_SOURCED]"
            }
            val summary = if (baseSummary.isNotBlank()) "$baseSummary$sourcingTag" else ""
            val subtotal = items.sumOf { it.unitPrice * it.quantity }
            val safeCouponDiscount = couponDiscountAmount.coerceIn(0.0, subtotal)
            val safeLoyaltyDiscount = loyaltyDiscountAmount.coerceIn(0.0, (subtotal - safeCouponDiscount).coerceAtLeast(0.0))
            val discountedSubtotal = (subtotal - safeCouponDiscount - safeLoyaltyDiscount).coerceAtLeast(0.0)
            val deliveryFee = deliveryFeeAmount.coerceAtLeast(0.0)
            val safeVat = vatAmount.coerceAtLeast(0.0)
            val total = customBargainTotal ?: (discountedSubtotal + deliveryFee + safeVat)
            val safeWalletUsed = walletAmountUsed.coerceIn(0.0, minOf(_userWallet.value.balanceNaira, total))
            val effectiveMerchandiseTotal = customBargainTotal
                ?.let { (it - deliveryFee - safeVat).coerceAtLeast(0.0) }
                ?: discountedSubtotal
            val discountFactor = if (subtotal > 0.0) {
                (effectiveMerchandiseTotal / subtotal).coerceIn(0.0, 1.0)
            } else {
                1.0
            }
            val calculatedItemProfits = items.sumOf { (it.unitPrice - it.product.costPrice) * it.quantity }
            val profit = if (customBargainTotal != null) {
                val bargainDeduction = (subtotal - effectiveMerchandiseTotal).coerceAtLeast(0.0)
                (calculatedItemProfits - bargainDeduction).coerceAtLeast(customBargainTotal * 0.10)
            } else {
                (calculatedItemProfits - safeCouponDiscount - safeLoyaltyDiscount).coerceAtLeast(discountedSubtotal * 0.15)
            }
            val couponNoteSuffix = if (appliedCouponCode.isNotBlank() && safeCouponDiscount > 0.0) {
                " [Coupon: ${appliedCouponCode.uppercase()} (-₦${safeCouponDiscount.toInt()})]"
            } else ""
            val loyaltyNoteSuffix = when {
                specialLoyaltyOfferClaimed && safeLoyaltyDiscount > 0.0 ->
                    " [Regular Customer ${_adminLoyaltyOfferConfig.value.minPatronages}-Patronage Loyalty Claim (-₦${safeLoyaltyDiscount.toInt()})]"
                loyaltyPointsRedeemed > 0 && safeLoyaltyDiscount > 0.0 ->
                    " [Loyalty: -$loyaltyPointsRedeemed pts (-₦${safeLoyaltyDiscount.toInt()})]"
                else -> ""
            }
            val walletNoteSuffix = if (safeWalletUsed > 0.0) {
                " [Shoppapp Wallet Applied: -₦${safeWalletUsed.toInt()}]"
            } else ""

            val partnerItems = items.filter { it.product.partnerId.isNotBlank() }
            val partnerSplits = computePartnerOrderSplits(items, discountFactor)
            val primaryPartnerId = partnerSplits.firstOrNull()?.partnerId
                ?: partnerItems.firstOrNull()?.product?.partnerId
                ?: ""
            val primaryPartnerName = if (partnerSplits.size > 1) {
                partnerSplits.joinToString(", ") { it.partnerName }
            } else {
                partnerSplits.firstOrNull()?.partnerName ?: partnerItems.firstOrNull()?.product?.partnerName ?: ""
            }
            val totalPartnerCommissionAmt = if (partnerSplits.isNotEmpty()) {
                partnerSplits.sumOf { it.adminCommissionAmount }
            } else {
                partnerItems.sumOf { item ->
                    val gross = (item.unitPrice * item.quantity) * discountFactor
                    val pct = item.product.partnerCommissionPercent.coerceIn(0.0, 95.0)
                    gross * (pct / 100.0)
                }
            }
            val totalPartnerNetAmt = if (partnerSplits.isNotEmpty()) {
                partnerSplits.sumOf { it.partnerNetAmount }
            } else {
                partnerItems.sumOf { item ->
                    val gross = (item.unitPrice * item.quantity) * discountFactor
                    val pct = item.product.partnerCommissionPercent.coerceIn(0.0, 95.0)
                    val share247 = gross * (pct / 100.0)
                    (gross - share247).coerceAtLeast(0.0)
                }
            }

            val (linkedCustomerId, linkedEmail, linkedPhone) = resolveOrLinkCheckoutCustomerProfile(
                name = customerName,
                phone = customerPhone,
                email = customerEmail
            )

            val baseVerificationNote = when (creditVerificationStatus) {
                CreditVerificationStatus.CONFIRMED_CREDITED ->
                    "ORDER & PAYMENT CONFIRMED — Shoppapp Credited via ${paymentMethod.title}$walletNoteSuffix$couponNoteSuffix$loyaltyNoteSuffix"
                CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED ->
                    "ORDER & PAYMENT FAILED — Shoppapp Account Not Yet Credited$walletNoteSuffix$couponNoteSuffix$loyaltyNoteSuffix"
                CreditVerificationStatus.NETWORK_DELAYED_PENDING ->
                    "ORDER & PAYMENT FAILED (Network Delay) — Transfer Queued, Auto-Confirming Upon Credit$walletNoteSuffix$couponNoteSuffix$loyaltyNoteSuffix"
                CreditVerificationStatus.PENDING_CREDIT ->
                    "Order & Payment Receipt Submitted — Awaiting Shoppapp Account Credit Confirmation$walletNoteSuffix$couponNoteSuffix$loyaltyNoteSuffix"
            }

            val isEscrowEligible = isCreditAlertReceived
            val initialEscrowStatus = if (isEscrowEligible) EscrowStatus.HELD else EscrowStatus.NONE
            val nowMs = System.currentTimeMillis()
            val oneDayMs = PREPAID_ESCROW_WINDOW_MS

            val newOrder = Order(
                orderId = "ORD-${nowMs.toString().takeLast(7)}",
                customerId = linkedCustomerId,
                customerName = customerName,
                customerEmail = linkedEmail,
                customerPhone = linkedPhone,
                deliveryAddress = "$deliveryAddress [Delivery: $deliveryConditionTitle (₦$deliveryFee)]",
                itemsSummary = summary,
                totalAmount = total,
                profit = if (totalPartnerCommissionAmt > 0.0) maxOf(profit, totalPartnerCommissionAmt) else profit,
                paymentMethod = paymentMethod,
                paymentAccount = paymentAccountOrTerminal,
                paymentReference = paymentReference,
                senderName = senderName,
                status = if (isCreditAlertReceived) OrderStatus.CONFIRMED else OrderStatus.PENDING_VERIFICATION,
                createdAt = nowMs,
                verificationNote = baseVerificationNote,
                receiptImageUrl = receiptImageUrl,
                partnerId = primaryPartnerId,
                partnerName = primaryPartnerName,
                partnerCommissionAmount = totalPartnerCommissionAmt,
                partnerNetPayout = totalPartnerNetAmt,
                isCreditAlertConfirmed = isCreditAlertReceived,
                creditVerificationStatus = creditVerificationStatus,
                escrowStatus = initialEscrowStatus,
                escrowAmount = if (isEscrowEligible) total else 0.0,
                escrowReleaseAt = if (isEscrowEligible) nowMs + oneDayMs else 0L,
                walletAmountUsed = safeWalletUsed,
                savedCardLast4 = savedCardLast4,
                partnerSplits = partnerSplits,
                sourcingOrigin = resolvedOrderSourcing
            )

            val result = repository.createOrder(newOrder)
            if (result.isSuccess) {
                val savedOrder = result.getOrThrow().copy(
                    isCreditAlertConfirmed = isCreditAlertReceived,
                    creditVerificationStatus = creditVerificationStatus,
                    escrowStatus = initialEscrowStatus,
                    escrowAmount = newOrder.escrowAmount,
                    escrowReleaseAt = newOrder.escrowReleaseAt,
                    walletAmountUsed = safeWalletUsed,
                    savedCardLast4 = savedCardLast4,
                    partnerSplits = partnerSplits,
                    sourcingOrigin = resolvedOrderSourcing
                )
                setOrderCreditState(
                    orderId = savedOrder.orderId,
                    confirmed = isCreditAlertReceived,
                    status = creditVerificationStatus
                )
                setOrderEscrowMeta(
                    orderId = savedOrder.orderId,
                    meta = OrderEscrowMeta(
                        escrowStatus = initialEscrowStatus,
                        escrowAmount = savedOrder.escrowAmount,
                        escrowReleaseAt = savedOrder.escrowReleaseAt,
                        walletAmountUsed = safeWalletUsed,
                        savedCardLast4 = savedCardLast4,
                        partnerSplits = partnerSplits
                    )
                )
                if (isCreditAlertReceived) {
                    setOrderPaymentOutcome(
                        savedOrder.orderId,
                        CheckoutPaymentOutcomeState(
                            orderId = savedOrder.orderId,
                            outcome = CheckoutPaymentOutcome.PAYMENT_COMPLETED,
                            headline = "Payment Completed & Locked in Escrow",
                            detailMessage = "Paystack/Shoppapp processed order ${savedOrder.orderId} for ₦${String.format(Locale.US, "%,.0f", savedOrder.totalAmount)}.",
                            reference = savedOrder.paymentReference,
                            expectedNaira = savedOrder.totalAmount,
                            paidNaira = savedOrder.totalAmount,
                            channel = savedOrder.paymentMethod.title
                        )
                    )
                }
                if (safeWalletUsed > 0.0) {
                    debitWalletForOrderInternal(
                        customerId = linkedCustomerId,
                        customerEmail = linkedEmail,
                        customerPhone = linkedPhone,
                        orderId = savedOrder.orderId,
                        amountNaira = safeWalletUsed
                    )
                }
                if (isEscrowEligible) {
                    lockOrderFundsInEscrowInternal(savedOrder)
                }
                recordOrderCategoriesForLoyalty(
                    orderId = savedOrder.orderId,
                    categories = items.map { it.product.category }
                )
                if (specialLoyaltyOfferClaimed) {
                    markSpecialLoyaltyOfferClaimed(
                        priorOrderIds = specialLoyaltyPriorOrderIds,
                        redeemedOrderId = savedOrder.orderId
                    )
                }
                persistDeliveryInfoLocally(
                    fullName = customerName,
                    phoneNumber = linkedPhone,
                    deliveryAddress = deliveryAddress,
                    senderName = senderName.ifBlank { customerName }
                )
                saveCustomerDeliveryInfo(customerName, linkedPhone, deliveryAddress)

                updateLoyaltyAfterOrder(
                    pointsRedeemed = loyaltyPointsRedeemed,
                    orderTotalAmount = savedOrder.totalAmount
                )

                if (partnerItems.isNotEmpty()) {
                    recordPartnerOrderTransactionsAndAlerts(
                        order = savedOrder,
                        partnerItems = partnerItems,
                        eventType = PartnerTransactionType.CUSTOMER_ORDER_PAYMENT_ALERT,
                        discountFactor = discountFactor,
                        creditPartnerTotals = isCreditAlertReceived
                    )
                }

                clearCart()
                _pendingSharedReceipt.value = null
                updateCheckoutSnapshot {
                    it.copy(
                        pendingOrderId = if (isCreditAlertReceived) "" else savedOrder.orderId,
                        isSubmissionFailedOrInterrupted = false,
                        receiptUri = if (isCreditAlertReceived) "" else receiptImageUrl
                    )
                }

                if (_selectedDeliveryZone.value.id == "zone_pickup" ||
                    deliveryConditionTitle.contains("Pickup Station", ignoreCase = true)
                ) {
                    val chosenStation = selectedPickupStation.value
                    createOrSplitOrderPickupBatch(
                        parentOrder = savedOrder,
                        batchNumber = 1,
                        itemSummary = savedOrder.itemsSummary,
                        amountNaira = savedOrder.totalAmount,
                        station = chosenStation
                    )
                }

                when (creditVerificationStatus) {
                    CreditVerificationStatus.CONFIRMED_CREDITED -> {
                        ShopNotificationHelper.notifyPaymentConfirmedReceipt(
                            context = getApplication(),
                            orderId = savedOrder.orderId,
                            portalTitle = paymentMethod.title,
                            amountText = "₦${String.format(java.util.Locale.US, "%,.0f", savedOrder.totalAmount)}"
                        )
                        startLiveCallSignalingIfConfigured()
                        liveCallClient.sendSignal(
                            "PAYMENT_CREDIT_ALERT",
                            "global_orders",
                            JSONObject().apply {
                                put("orderId", savedOrder.orderId)
                                put("amount", savedOrder.totalAmount)
                                put("portal", paymentMethod.name)
                                put("ref", savedOrder.paymentReference)
                            }
                        )
                    }
                    CreditVerificationStatus.NETWORK_DELAYED_PENDING -> {
                        enqueueOfflineAction(
                            type = OfflineActionType.PAYMENT_CREDIT_SYNC,
                            referenceId = savedOrder.orderId,
                            summary = "Auto-Credit ${paymentMethod.title} ₦${savedOrder.totalAmount.toInt()} (${savedOrder.orderId})"
                        )
                        ShopNotificationHelper.notifyPaymentFailedUncredited(
                            context = getApplication(),
                            orderId = savedOrder.orderId,
                            portalTitle = paymentMethod.title,
                            amountText = "₦${String.format(java.util.Locale.US, "%,.0f", savedOrder.totalAmount)}",
                            isNetworkDelay = true
                        )
                    }
                    CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED -> {
                        ShopNotificationHelper.notifyPaymentFailedUncredited(
                            context = getApplication(),
                            orderId = savedOrder.orderId,
                            portalTitle = paymentMethod.title,
                            amountText = "₦${String.format(java.util.Locale.US, "%,.0f", savedOrder.totalAmount)}",
                            isNetworkDelay = false
                        )
                    }
                    CreditVerificationStatus.PENDING_CREDIT -> {
                        ShopNotificationHelper.notifyReceiptSubmittedPendingCredit(
                            context = getApplication(),
                            orderId = savedOrder.orderId,
                            portalTitle = paymentMethod.title,
                            amountText = "₦${String.format(java.util.Locale.US, "%,.0f", savedOrder.totalAmount)}"
                        )
                    }
                }

                val syncErr = repository.lastCloudSyncError
                if (syncErr.isNullOrBlank()) {
                    _cloudStatusMessage.value = "✅ Order ${savedOrder.orderId} & receipt synced cleanly to Secured Store Cloud!"
                } else {
                    _cloudStatusMessage.value = "⚠️ Order ${savedOrder.orderId} saved locally, queued for reconnect ($syncErr)"
                    if (!isOnline.value) {
                        enqueueOfflineAction(
                            type = OfflineActionType.CLOUD_INVENTORY_SYNC,
                            referenceId = savedOrder.orderId,
                            summary = "Sync Order ${savedOrder.orderId} (₦${savedOrder.totalAmount.toInt()}) to Cloud"
                        )
                    }
                }
                voiceManager.speakNewOrderAlert(
                    customerName = savedOrder.customerName.ifBlank { "Customer" },
                    totalAmountText = "${savedOrder.totalAmount.toInt()} Naira",
                    orderId = savedOrder.orderId
                )
                onSuccess(savedOrder)
            } else {
                onFailure(result.exceptionOrNull()?.message ?: "Unknown Error occurred while saving order.")
            }
        }
    }

    fun processDirectPortalPayment(
        customerName: String,
        customerEmail: String,
        customerPhone: String,
        deliveryAddress: String,
        paymentMethod: PaymentMethod,
        portalAccountNumber: String,
        portalAccountName: String,
        senderName: String,
        deliveryConditionTitle: String,
        deliveryFeeAmount: Double,
        simulateCreditAlertReceived: Boolean = false,
        simulateNetworkDelay: Boolean = false,
        receiptImageUrl: String = "",
        customBargainTotal: Double? = null,
        appliedCouponCode: String = "",
        couponDiscountAmount: Double = 0.0,
        loyaltyPointsRedeemed: Int = 0,
        loyaltyDiscountAmount: Double = 0.0,
        specialLoyaltyOfferClaimed: Boolean = false,
        specialLoyaltyPriorOrderIds: List<String> = emptyList(),
        onSuccess: (Order) -> Unit,
        onFailure: (String) -> Unit
    ) {
        val networkIsDown = !isOnline.value || simulateNetworkDelay
        val effectiveStatus = when {
            networkIsDown -> CreditVerificationStatus.NETWORK_DELAYED_PENDING
            simulateCreditAlertReceived -> CreditVerificationStatus.CONFIRMED_CREDITED
            else -> CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED
        }
        val effectiveConfirmed = (effectiveStatus == CreditVerificationStatus.CONFIRMED_CREDITED)
        val portalRef = "${paymentMethod.name.take(4)}-ODY-${UUID.randomUUID().toString().take(8).uppercase()}"
        val acctLabel = "${paymentMethod.title}: $portalAccountNumber ($portalAccountName)"

        placeOrder(
            customerName = customerName,
            customerEmail = customerEmail,
            customerPhone = customerPhone,
            deliveryAddress = deliveryAddress,
            paymentMethod = paymentMethod,
            paymentAccountOrTerminal = acctLabel,
            paymentReference = portalRef,
            senderName = senderName,
            deliveryConditionTitle = deliveryConditionTitle,
            deliveryFeeAmount = deliveryFeeAmount,
            receiptImageUrl = receiptImageUrl,
            customBargainTotal = customBargainTotal,
            appliedCouponCode = appliedCouponCode,
            couponDiscountAmount = couponDiscountAmount,
            loyaltyPointsRedeemed = loyaltyPointsRedeemed,
            loyaltyDiscountAmount = loyaltyDiscountAmount,
            specialLoyaltyOfferClaimed = specialLoyaltyOfferClaimed,
            specialLoyaltyPriorOrderIds = specialLoyaltyPriorOrderIds,
            isCreditAlertReceived = effectiveConfirmed,
            creditVerificationStatus = effectiveStatus,
            onSuccess = onSuccess,
            onFailure = onFailure
        )
    }

    fun recordOrderCreditAlertReceived(
        orderId: String,
        portalRef: String = "Instant Credit Alert",
        enforceFailedCureWindow: Boolean = false
    ) {
        viewModelScope.launch {
            val ord = allOrders.value.find { it.orderId == orderId } ?: return@launch
            val wasFailedOrDelayed = ord.creditVerificationStatus == CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED ||
                ord.creditVerificationStatus == CreditVerificationStatus.NETWORK_DELAYED_PENDING
            if (enforceFailedCureWindow && wasFailedOrDelayed && !isWithinFailedNetworkCureWindow(ord)) {
                setOrderCreditState(
                    orderId = orderId,
                    confirmed = false,
                    status = CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED
                )
                setOrderEscrowMeta(orderId, OrderEscrowMeta(escrowStatus = EscrowStatus.NONE))
                val expiredNote = "PAYMENT DECLINED — 1-hour network cure window expired; excluded from Escrow."
                repository.updateOrderStatus(orderId, ord.status, expiredNote)
                ShopNotificationHelper.notifyPaymentFailedUncredited(
                    context = getApplication(),
                    orderId = orderId,
                    portalTitle = ord.paymentMethod.title,
                    amountText = "₦${String.format(java.util.Locale.US, "%,.0f", ord.totalAmount)}",
                    isNetworkDelay = false
                )
                return@launch
            }
            ShopNotificationHelper.clearFailedPaymentCooldown(getApplication(), orderId)
            MerchantAppLauncher.clearSensitivePaymentClipboard(getApplication())
            setOrderCreditState(
                orderId = orderId,
                confirmed = true,
                status = CreditVerificationStatus.CONFIRMED_CREDITED
            )
            val newNote = "ORDER & PAYMENT CONFIRMED — Shoppapp Account Credited ($portalRef) • Protected in 1-Hour Inspection Escrow"
            val promotedStatus = if (ord.status == OrderStatus.PENDING_VERIFICATION) {
                OrderStatus.CONFIRMED
            } else {
                ord.status
            }
            confirmedCreditNotifiedOrderIds.add(orderId)
            repository.updateOrderStatus(orderId, promotedStatus, newNote)
            if (ord.escrowStatus == EscrowStatus.NONE) {
                lockOrderFundsInEscrowInternal(
                    ord.copy(
                        status = promotedStatus,
                        isCreditAlertConfirmed = true,
                        creditVerificationStatus = CreditVerificationStatus.CONFIRMED_CREDITED
                    )
                )
            }
            creditPendingPartnerSharesForOrder(
                orderId = orderId,
                portalRef = portalRef,
                orderFallback = ord
            )
            val updatedQueue = _offlineQueue.value.filterNot {
                it.type == OfflineActionType.PAYMENT_CREDIT_SYNC && it.referenceId == orderId
            }
            if (updatedQueue.size != _offlineQueue.value.size) {
                _offlineQueue.value = updatedQueue
                persistOfflineQueue(updatedQueue)
            }
            if (_activeReceipt.value?.orderId == orderId) {
                _activeReceipt.value = _activeReceipt.value?.copy(
                    status = promotedStatus,
                    isCreditAlertConfirmed = true,
                    creditVerificationStatus = CreditVerificationStatus.CONFIRMED_CREDITED,
                    verificationNote = newNote
                )
            }
            ShopNotificationHelper.notifyPaymentConfirmedReceipt(
                context = getApplication(),
                orderId = orderId,
                portalTitle = ord.paymentMethod.title,
                amountText = "₦${String.format(java.util.Locale.US, "%,.0f", ord.totalAmount)}"
            )
            voiceManager.speakText("Order and payment confirmed for $orderId. Shoppapp account credited and protected in 1-hour post-delivery Escrow.")
            startLiveCallSignalingIfConfigured()
            liveCallClient.sendSignal(
                "PAYMENT_CREDIT_ALERT",
                "global_orders",
                JSONObject().apply {
                    put("orderId", orderId)
                    put("amount", ord.totalAmount)
                    put("portal", ord.paymentMethod.name)
                    put("ref", portalRef)
                }
            )
        }
    }

    private fun loadPodGeneratedAccounts(): Map<String, com.example.data.remote.PaystackOneTimeAccountResult> {
        val raw = adminPrefs.getString("pod_paystack_one_time_accounts_json", null) ?: return emptyMap()
        return try {
            val root = JSONObject(raw)
            val result = mutableMapOf<String, com.example.data.remote.PaystackOneTimeAccountResult>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val oid = keys.next()
                val obj = root.optJSONObject(oid) ?: continue
                result[oid] = com.example.data.remote.PaystackOneTimeAccountResult(
                    success = true,
                    accountNumber = obj.optString("accountNumber"),
                    bankName = obj.optString("bankName"),
                    accountName = obj.optString("accountName"),
                    reference = obj.optString("reference"),
                    expiresAt = obj.optString("expiresAt"),
                    message = obj.optString("message")
                )
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun persistPodGeneratedAccounts(map: Map<String, com.example.data.remote.PaystackOneTimeAccountResult>) {
        val root = JSONObject()
        map.forEach { (oid, acct) ->
            root.put(oid, JSONObject().apply {
                put("accountNumber", acct.accountNumber)
                put("bankName", acct.bankName)
                put("accountName", acct.accountName)
                put("reference", acct.reference)
                put("expiresAt", acct.expiresAt)
                put("message", acct.message)
            })
        }
        adminPrefs.edit().putString("pod_paystack_one_time_accounts_json", root.toString()).apply()
    }

    private val _podGeneratedAccounts = MutableStateFlow(loadPodGeneratedAccounts())
    val podGeneratedAccounts: StateFlow<Map<String, com.example.data.remote.PaystackOneTimeAccountResult>> =
        _podGeneratedAccounts.asStateFlow()

    fun initiateCheckoutPayNowWithOneTimeAccount(
        context: Context,
        paymentMethod: PaymentMethod,
        customerName: String,
        customerPhone: String,
        deliveryFeeAmount: Double,
        customBargainTotal: Double? = null,
        couponDiscountAmount: Double = 0.0,
        loyaltyDiscountAmount: Double = 0.0,
        walletAppliedNaira: Double = 0.0,
        onGenerated: (com.example.data.remote.PaystackOneTimeAccountResult, Double) -> Unit = { _, _ -> },
        onFailure: (String) -> Unit = {}
    ) {
        val items = _cartItems.value
        val subtotal = items.sumOf { it.unitPrice * it.quantity }
        val safeCoupon = couponDiscountAmount.coerceIn(0.0, subtotal)
        val safeLoyalty = loyaltyDiscountAmount.coerceIn(0.0, (subtotal - safeCoupon).coerceAtLeast(0.0))
        val grossTotal = customBargainTotal ?: ((subtotal - safeCoupon - safeLoyalty).coerceAtLeast(0.0) + deliveryFeeAmount)
        val payableNaira = (grossTotal - walletAppliedNaira.coerceAtLeast(0.0)).coerceAtLeast(100.0)
        val sbCfg = repository.supabaseSync.getConfig()
        val profile = _storeProfile.value
        val draftTag = "CHK-${System.currentTimeMillis().toString().takeLast(6)}"

        _isGeneratingCheckoutOneTimeAccount.value = true
        _checkoutOneTimeAccountError.value = null
        viewModelScope.launch {
            val res = paystackGateway.generateOneTimePickupAccount(
                supabaseUrl = sbCfg.url,
                supabaseAnonKey = sbCfg.anonKey,
                overrideEdgeBaseUrl = profile.paystackEdgeFunctionBaseUrl,
                parentOrderId = draftTag,
                batchOrderId = draftTag,
                amountNaira = payableNaira,
                customerName = customerName.ifBlank { _currentCustomer.value?.fullName.orEmpty() },
                customerPhone = customerPhone.ifBlank { _currentCustomer.value?.phoneNumber.orEmpty() },
                supportEmail = profile.supportEmail,
                purpose = "ORDER_ONE_TIME_ACCOUNT"
            )
            _isGeneratingCheckoutOneTimeAccount.value = false
            val sanitizedAcct = com.example.util.MerchantAppLauncher.sanitizeAccountNumberForClipboard(res.accountNumber)
            if (res.success && sanitizedAcct.isNotBlank()) {
                val cleanRes = res.copy(accountNumber = sanitizedAcct)
                _checkoutOneTimeAccount.value = cleanRes
                _checkoutOneTimeAccountError.value = null
                val plainAmt = String.format(Locale.US, "%.2f", payableNaira)
                val nairaFormatted = "₦${String.format(Locale.US, "%,.0f", payableNaira)}"
                com.example.util.MerchantAppLauncher.copyAccountToClipboard(context, cleanRes.accountNumber, plainAmt)
                com.example.util.MerchantPaymentOverlayManager.startOverlaySession(
                    overlay = com.example.util.ActiveMerchantPaymentOverlay(
                        merchantTitle = "${cleanRes.bankName} (via ${paymentMethod.title})",
                        packageName = com.example.util.MerchantAppLauncher.findInstalledMerchantPackage(context, paymentMethod),
                        accountNumber = cleanRes.accountNumber,
                        accountName = "${cleanRes.bankName} • ${cleanRes.accountName}",
                        storeName = profile.storeName,
                        payableAmount = payableNaira,
                        formattedAmount = nairaFormatted,
                        plainAmount = plainAmt
                    ),
                    requestAutoPip = false
                )
                _paystackCheckoutState.value = _paystackCheckoutState.value.copy(
                    isLoading = false,
                    reference = cleanRes.reference,
                    statusMessage = "Uniform Paystack One-Time Acct ready: ${cleanRes.accountNumber} (${cleanRes.bankName}) • Amount: $nairaFormatted auto-copied. In OPay use 'To Bank' -> ${cleanRes.bankName}."
                )
                onGenerated(cleanRes, payableNaira)
            } else {
                val errMsg = res.message.ifBlank { "Unable to generate Paystack One-Time Account right now." }
                _checkoutOneTimeAccountError.value = errMsg
                onFailure(errMsg)
            }
        }
    }

    fun generatePaystackOneTimeAccountForOrder(
        orderId: String,
        onResult: (Boolean, String, com.example.data.remote.PaystackOneTimeAccountResult?) -> Unit = { _, _, _ -> }
    ) {
        val ord = allOrders.value.find { it.orderId == orderId }
        if (ord == null) {
            onResult(false, "Order $orderId not found.", null)
            return
        }
        if (ord.totalAmount <= 0.0) {
            onResult(false, "Order amount is ₦0 — no Paystack transfer required.", null)
            return
        }
        viewModelScope.launch {
            val sbCfg = repository.supabaseSync.getConfig()
            val profile = _storeProfile.value
            val res = paystackGateway.generateOneTimePickupAccount(
                supabaseUrl = sbCfg.url,
                supabaseAnonKey = sbCfg.anonKey,
                overrideEdgeBaseUrl = profile.paystackEdgeFunctionBaseUrl,
                parentOrderId = ord.orderId,
                batchOrderId = ord.orderId,
                amountNaira = ord.totalAmount,
                customerName = ord.customerName,
                customerPhone = ord.customerPhone,
                supportEmail = profile.supportEmail,
                purpose = if (ord.paymentMethod == PaymentMethod.CASH_ON_DELIVERY) {
                    "PAYMENT_ON_DELIVERY_ONE_TIME_ACCOUNT"
                } else {
                    "ORDER_ONE_TIME_ACCOUNT"
                }
            )
            if (res.success && res.accountNumber.isNotBlank()) {
                val updatedMap = _podGeneratedAccounts.value.toMutableMap().apply {
                    put(ord.orderId, res)
                }
                _podGeneratedAccounts.value = updatedMap
                persistPodGeneratedAccounts(updatedMap)
                val acctNote = "Paystack One-Time Account Assigned (${res.bankName}: ${res.accountNumber} • Ref ${res.reference}). Verified via Paystack webhook before 1-Hour Escrow."
                val nextOrder = ord.copy(
                    paymentAccount = "${res.bankName}: ${res.accountNumber} (${res.accountName})",
                    paymentReference = res.reference,
                    verificationNote = acctNote
                )
                repository.updateOrderDetailsInDbAndCloud(nextOrder)
                if (_activeReceipt.value?.orderId == ord.orderId) {
                    _activeReceipt.value = nextOrder
                }
                val isPickupOrd = ord.deliveryAddress.contains("Pickup Station", ignoreCase = true)
                val fmtAmt = "₦${String.format(Locale.US, "%,.0f", ord.totalAmount)}"
                if (ShopNotificationHelper.hasReceiptOverrideForOrder(getApplication(), ord.orderId)) {
                    dispatchUpdatedOrderReceiptOverridePush(
                        order = nextOrder,
                        isCancelled = false,
                        changeAuditSummary = "Paystack 1-Time Account updated for payable amount $fmtAmt: ${res.bankName} ${res.accountNumber}"
                    )
                } else {
                    ShopNotificationHelper.notifyPodOrderConfirmedInbox(
                        context = getApplication(),
                        orderId = ord.orderId,
                        amountText = fmtAmt,
                        isPickupStation = isPickupOrd,
                        paystackOneTimeAccount = res.accountNumber,
                        paystackBankName = res.bankName
                    )
                    dispatchSupabasePushNotification(
                        title = "Paystack One-Time Account Ready (${ord.orderId})",
                        body = "Order ${ord.orderId} confirmed! Pay $fmtAmt to ${res.bankName} Acct ${res.accountNumber} (${res.accountName}) on delivery/pickup. Paystack webhook confirms credit & locks 1-Hour Inspection Escrow.",
                        category = "PAYMENT",
                        referenceId = ord.orderId,
                        dedupKey = "pod_dva_${ord.orderId}_${res.reference}",
                        targetCustomerId = ord.customerId,
                        targetPhone = ord.customerPhone,
                        targetEmail = ord.customerEmail,
                        audience = "CUSTOMER"
                    )
                }
                onResult(true, res.message, res)
            } else {
                onResult(false, res.message, null)
            }
        }
    }

    fun confirmPodPaymentByDispatchRider(
        orderId: String,
        riderNote: String = "",
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val ord = allOrders.value.find { it.orderId == orderId }
        if (ord == null) {
            onResult(false, "Order $orderId not found.")
            return
        }
        viewModelScope.launch {
            val nowMs = System.currentTimeMillis()
            val podEscrowReleaseAt = nowMs + ONE_HOUR_INSPECTION_ESCROW_MS
            val cleanRef = ord.paymentReference.ifBlank {
                _podGeneratedAccounts.value[orderId]?.reference.orEmpty()
            }.ifBlank { "POD-PSK-${orderId.takeLast(6)}" }
            val extra = riderNote.trim().ifBlank { "Paystack doorstep transfer confirmed on arrival" }
            val fullNote = "$extra • Ref $cleanRef • Funds Held in 1-Hour Post-Delivery Inspection Escrow"
            setOrderCreditState(orderId, true, CreditVerificationStatus.CONFIRMED_CREDITED)
            confirmedCreditNotifiedOrderIds.add(orderId)
            val updated = ord.copy(
                status = OrderStatus.DELIVERED,
                paymentReference = cleanRef,
                verificationNote = fullNote,
                isCreditAlertConfirmed = true,
                creditVerificationStatus = CreditVerificationStatus.CONFIRMED_CREDITED,
                escrowReleaseAt = podEscrowReleaseAt,
                statusUpdates = ord.statusUpdates + StatusUpdate(
                    status = OrderStatus.DELIVERED,
                    timestamp = nowMs,
                    note = fullNote
                )
            )
            repository.updateOrderDetailsInDbAndCloud(updated)
            if (updated.escrowStatus == EscrowStatus.NONE) {
                lockOrderFundsInEscrowInternal(updated)
            }
            creditPendingPartnerSharesForOrder(
                orderId = orderId,
                portalRef = cleanRef,
                orderFallback = updated
            )
            val enrichedReceiptOrder = _escrowLedger.value.find { it.orderId == orderId }?.let { entry ->
                updated.copy(
                    escrowStatus = entry.status,
                    escrowAmount = entry.grossAmount,
                    escrowReleaseAt = entry.releaseAfterAt
                )
            } ?: updated
            if (_activeReceipt.value?.orderId == orderId) {
                _activeReceipt.value = enrichedReceiptOrder
            }
            ShopNotificationHelper.notifyPaymentConfirmedReceipt(
                context = getApplication(),
                orderId = orderId,
                portalTitle = "Paystack Doorstep Transfer (1-Hr Inspection Escrow)",
                amountText = "₦${String.format(java.util.Locale.US, "%,.0f", ord.totalAmount)}"
            )
            dispatchSupabasePushNotification(
                title = "Doorstep Payment Confirmed • 1-Hr Inspection Active ($orderId)",
                body = "Paystack doorstep transfer verified ($cleanRef). You have 1 hour to inspect & test your item before automated split payout.",
                category = "PAYMENT",
                referenceId = orderId,
                dedupKey = "pod_rider_paid_$orderId",
                targetCustomerId = ord.customerId,
                targetPhone = ord.customerPhone,
                targetEmail = ord.customerEmail,
                audience = "CUSTOMER"
            )
            onResult(true, "Paystack doorstep payment confirmed for $orderId! Held in 1-Hour Inspection Escrow.")
        }
    }

    fun retryFailedOrderCreditCheck(
        orderId: String,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val ord = allOrders.value.find { it.orderId == orderId }
        if (ord == null) {
            onResult(false, "Order $orderId not found.")
            return
        }
        if (!isOnline.value) {
            setOrderCreditState(orderId, false, CreditVerificationStatus.NETWORK_DELAYED_PENDING)
            enqueueOfflineAction(
                type = OfflineActionType.PAYMENT_CREDIT_SYNC,
                referenceId = orderId,
                summary = "Auto-Credit ${ord.paymentMethod.title} ₦${ord.totalAmount.toInt()} ($orderId)"
            )
            ShopNotificationHelper.notifyPaymentFailedUncredited(
                context = getApplication(),
                orderId = orderId,
                portalTitle = ord.paymentMethod.title,
                amountText = "₦${String.format(java.util.Locale.US, "%,.0f", ord.totalAmount)}",
                isNetworkDelay = true
            )
            onResult(false, "Network offline — queued. Will auto-confirm as soon as network restores.")
            return
        }
        viewModelScope.launch {
            verifyOrderCreditStatusLiveInternal(orderId = orderId, onResult = onResult)
        }
    }

    fun calculateCartPaystackSplitPlan(
        deliveryFeeAmount: Double = 0.0,
        couponDiscountAmount: Double = 0.0,
        loyaltyDiscountAmount: Double = 0.0,
        customBargainTotal: Double? = null
    ): com.example.data.remote.PaystackSplitPlan {
        return paystackGateway.calculatePaystackSplitPlan(
            cartItems = _cartItems.value,
            partners = _partnerOrganizations.value,
            deliveryFeeNaira = deliveryFeeAmount,
            couponDiscountNaira = couponDiscountAmount,
            loyaltyDiscountNaira = loyaltyDiscountAmount,
            customBargainTotal = customBargainTotal,
            applyDueHostingFeeOffset = true
        )
    }

    fun initiatePaystackCheckout(
        customerName: String,
        customerPhone: String,
        deliveryAddress: String,
        senderName: String,
        deliveryConditionTitle: String,
        deliveryFeeAmount: Double,
        customBargainTotal: Double? = null,
        appliedCouponCode: String = "",
        couponDiscountAmount: Double = 0.0,
        loyaltyPointsRedeemed: Int = 0,
        loyaltyDiscountAmount: Double = 0.0,
        specialLoyaltyOfferClaimed: Boolean = false,
        specialLoyaltyPriorOrderIds: List<String> = emptyList(),
        receiptImageUrl: String = "",
        paymentChannelMode: com.example.data.model.PaystackPaymentChannelMode = com.example.data.model.PaystackPaymentChannelMode.ALL_CHANNELS,
        onReadyToOpenUrl: (authorizationUrl: String, order: Order, reference: String) -> Unit,
        onFailure: (String) -> Unit
    ) {
        val sbCfg = repository.supabaseSync.getConfig()
        val profile = _storeProfile.value
        val items = _cartItems.value
        val subtotal = items.sumOf { it.unitPrice * it.quantity }
        val safeCoupon = couponDiscountAmount.coerceIn(0.0, subtotal)
        val safeLoyalty = loyaltyDiscountAmount.coerceIn(0.0, (subtotal - safeCoupon).coerceAtLeast(0.0))
        val expectedTotal = customBargainTotal ?: ((subtotal - safeCoupon - safeLoyalty).coerceAtLeast(0.0) + deliveryFeeAmount)
        val resolvedChannels = paystackGateway.resolvePaystackChannels(
            channelMode = paymentChannelMode,
            cardPaymentEnabled = profile.paystackCardPaymentEnabled,
            preferredChannelsCsv = profile.paystackPreferredChannels
        )
        val modeTag = if (paymentChannelMode == com.example.data.model.PaystackPaymentChannelMode.CARD_ONLY && profile.paystackCardPaymentEnabled) {
            "Card: ${profile.paystackAcceptedCardBrands}"
        } else {
            paymentChannelMode.shortTitle
        }
        val splitPlan = calculateCartPaystackSplitPlan(
            deliveryFeeAmount = deliveryFeeAmount,
            couponDiscountAmount = safeCoupon,
            loyaltyDiscountAmount = safeLoyalty,
            customBargainTotal = customBargainTotal
        )
        val primaryAlloc = splitPlan.allocations.firstOrNull()
        val previewRef = paystackGateway.generatePaystackReference("ORD${System.currentTimeMillis().toString().takeLast(5)}")
        val splitLabel = if (splitPlan.hasActiveSubaccountSplit) {
            "Paystack Split [$modeTag] (${profile.storeName} ↔ ${splitPlan.allocations.filter { it.subaccountCode.startsWith("ACCT_") }.joinToString(", ") { it.partnerName }})"
        } else {
            "Paystack Gateway [$modeTag] (${profile.storeName})"
        }

        _paystackCheckoutState.value = com.example.data.remote.PaystackCheckoutUiState(
            isLoading = true,
            reference = previewRef,
            statusMessage = if (splitPlan.hasActiveSubaccountSplit) {
                "Preparing Paystack Auto-Split ($modeTag)..."
            } else {
                "Connecting securely to Paystack Checkout ($modeTag)..."
            },
            purpose = "ORDER_CHECKOUT",
            partnerId = primaryAlloc?.partnerId ?: "",
            hostingOffsetAppliedNaira = splitPlan.hostingOffsetNaira,
            paymentChannelMode = paymentChannelMode.name,
            activeChannels = resolvedChannels
        )

        placeOrder(
            customerName = customerName,
            customerEmail = com.example.data.remote.PaystackGatewayService.formatShoppappCustomerEmail(
                customerPhone = customerPhone,
                referenceOrFallback = previewRef
            ),
            customerPhone = customerPhone,
            deliveryAddress = deliveryAddress,
            paymentMethod = PaymentMethod.PAYSTACK,
            paymentAccountOrTerminal = splitLabel,
            paymentReference = previewRef,
            senderName = senderName.ifBlank { customerName },
            deliveryConditionTitle = deliveryConditionTitle,
            deliveryFeeAmount = deliveryFeeAmount,
            receiptImageUrl = receiptImageUrl,
            customBargainTotal = customBargainTotal,
            appliedCouponCode = appliedCouponCode,
            couponDiscountAmount = couponDiscountAmount,
            loyaltyPointsRedeemed = loyaltyPointsRedeemed,
            loyaltyDiscountAmount = loyaltyDiscountAmount,
            specialLoyaltyOfferClaimed = specialLoyaltyOfferClaimed,
            specialLoyaltyPriorOrderIds = specialLoyaltyPriorOrderIds,
            isCreditAlertReceived = false,
            creditVerificationStatus = CreditVerificationStatus.PENDING_CREDIT,
            onSuccess = { createdOrder ->
                viewModelScope.launch {
                    val initRes = paystackGateway.initializeTransaction(
                        supabaseUrl = sbCfg.url,
                        supabaseAnonKey = sbCfg.anonKey,
                        overrideEdgeBaseUrl = profile.paystackEdgeFunctionBaseUrl,
                        orderId = createdOrder.orderId,
                        amountNaira = if (createdOrder.totalAmount > 0.0) createdOrder.totalAmount else expectedTotal,
                        customerName = customerName,
                        customerPhone = customerPhone,
                        supportEmail = profile.supportEmail,
                        callbackUrl = profile.paystackCallbackUrl,
                        referenceOverride = previewRef,
                        splitPlan = splitPlan,
                        purpose = "ORDER_CHECKOUT",
                        partnerId = primaryAlloc?.partnerId ?: "",
                        partnerName = primaryAlloc?.partnerName ?: "",
                        hostingFeeNaira = splitPlan.hostingOffsetNaira,
                        channelMode = paymentChannelMode,
                        cardPaymentEnabled = profile.paystackCardPaymentEnabled,
                        preferredChannelsCsv = profile.paystackPreferredChannels,
                        acceptedCardBrands = profile.paystackAcceptedCardBrands
                    )
                    if (initRes.success && initRes.authorizationUrl.isNotBlank()) {
                        val splitNote = if (splitPlan.hasActiveSubaccountSplit) {
                            " | Split: Shoppapp ₦${splitPlan.shoppappTotalShareNaira.toInt()} • Partner Net ₦${splitPlan.totalPartnerNetNaira.toInt()}"
                        } else ""
                        _paystackCheckoutState.value = com.example.data.remote.PaystackCheckoutUiState(
                            isLoading = false,
                            orderId = createdOrder.orderId,
                            reference = initRes.reference,
                            authorizationUrl = initRes.authorizationUrl,
                            statusMessage = "Paystack session ready (${initRes.reference} • $modeTag)$splitNote. Complete payment then tap Verify Payment.",
                            purpose = "ORDER_CHECKOUT",
                            partnerId = primaryAlloc?.partnerId ?: "",
                            hostingOffsetAppliedNaira = splitPlan.hostingOffsetNaira,
                            paymentChannelMode = paymentChannelMode.name,
                            activeChannels = resolvedChannels
                        )
                        updateCheckoutSnapshot { snap ->
                            snap.copy(
                                paymentMethodName = PaymentMethod.PAYSTACK.name,
                                pendingOrderId = createdOrder.orderId,
                                paymentReference = initRes.reference
                            )
                        }
                        onReadyToOpenUrl(initRes.authorizationUrl, createdOrder, initRes.reference)
                    } else {
                        updateCheckoutSnapshot { snap ->
                            snap.copy(
                                paymentMethodName = PaymentMethod.PAYSTACK.name,
                                pendingOrderId = createdOrder.orderId,
                                isSubmissionFailedOrInterrupted = true,
                                paymentReference = initRes.reference.ifBlank { previewRef }
                            )
                        }
                        _paystackCheckoutState.value = com.example.data.remote.PaystackCheckoutUiState(
                            isLoading = false,
                            orderId = createdOrder.orderId,
                            reference = initRes.reference.ifBlank { previewRef },
                            authorizationUrl = "",
                            statusMessage = initRes.message,
                            purpose = "ORDER_CHECKOUT",
                            partnerId = primaryAlloc?.partnerId ?: "",
                            hostingOffsetAppliedNaira = splitPlan.hostingOffsetNaira,
                            paymentChannelMode = paymentChannelMode.name,
                            activeChannels = resolvedChannels
                        )
                        onFailure(initRes.message)
                    }
                }
            },
            onFailure = { err ->
                _paystackCheckoutState.value = com.example.data.remote.PaystackCheckoutUiState(
                    isLoading = false,
                    statusMessage = err
                )
                onFailure(err)
            }
        )
    }

    fun startPaystackHostingFeeCheckout(
        partnerId: String,
        amountOverrideNaira: Double? = null,
        onReadyToOpenUrl: (authorizationUrl: String, reference: String) -> Unit,
        onFailure: (String) -> Unit
    ) {
        val partner = _partnerOrganizations.value.find { it.id == partnerId }
        if (partner == null) {
            onFailure("Partner organization not found.")
            return
        }
        val payableNaira = (
            amountOverrideNaira?.takeIf { it > 0.0 }
                ?: partner.pendingHostingFeeBalance.takeIf { it > 0.0 }
                ?: partner.monthlyHostingPayment
            ).coerceAtLeast(100.0)
        val sbCfg = repository.supabaseSync.getConfig()
        val profile = _storeProfile.value
        val hostOrderId = "HOST-${partner.id}"
        val ref = "PSKHOST-${partner.id.takeLast(5)}-${UUID.randomUUID().toString().replace("-", "").take(7).uppercase()}"

        _paystackCheckoutState.value = com.example.data.remote.PaystackCheckoutUiState(
            isLoading = true,
            orderId = hostOrderId,
            reference = ref,
            statusMessage = "Initializing Paystack Monthly Hosting Payment (100% to Shoppapp)...",
            purpose = "PARTNER_HOSTING_FEE",
            partnerId = partner.id,
            hostingOffsetAppliedNaira = payableNaira
        )

        viewModelScope.launch {
            val initRes = paystackGateway.initializeTransaction(
                supabaseUrl = sbCfg.url,
                supabaseAnonKey = sbCfg.anonKey,
                overrideEdgeBaseUrl = profile.paystackEdgeFunctionBaseUrl,
                orderId = hostOrderId,
                amountNaira = payableNaira,
                customerName = partner.businessName,
                customerPhone = partner.ownerPhone,
                supportEmail = profile.supportEmail,
                callbackUrl = profile.paystackCallbackUrl,
                referenceOverride = ref,
                splitPlan = null,
                purpose = "PARTNER_HOSTING_FEE",
                partnerId = partner.id,
                partnerName = partner.businessName,
                hostingFeeNaira = payableNaira
            )
            if (initRes.success && initRes.authorizationUrl.isNotBlank()) {
                _paystackCheckoutState.value = com.example.data.remote.PaystackCheckoutUiState(
                    isLoading = false,
                    orderId = hostOrderId,
                    reference = initRes.reference,
                    authorizationUrl = initRes.authorizationUrl,
                    statusMessage = "Hosting Fee Paystack session ready (${initRes.reference}). Complete payment then tap Verify Hosting Payment.",
                    purpose = "PARTNER_HOSTING_FEE",
                    partnerId = partner.id,
                    hostingOffsetAppliedNaira = payableNaira
                )
                onReadyToOpenUrl(initRes.authorizationUrl, initRes.reference)
            } else {
                _paystackCheckoutState.value = _paystackCheckoutState.value.copy(
                    isLoading = false,
                    authorizationUrl = "",
                    statusMessage = initRes.message
                )
                onFailure(initRes.message)
            }
        }
    }

    private suspend fun applyPaystackHostingFeeSettlement(
        partnerId: String,
        paidNaira: Double,
        reference: String,
        channel: String,
        isSplitOffset: Boolean
    ) {
        if (partnerId.isBlank() || paidNaira <= 0.0) return
        val alreadyLogged = _partnerTransactions.value.any {
            it.type == PartnerTransactionType.MONTHLY_HOSTING_FEE &&
                it.paymentReference.equals(reference, ignoreCase = true)
        }
        if (alreadyLogged) return
        val partner = _partnerOrganizations.value.find { it.id == partnerId } ?: return
        val now = System.currentTimeMillis()
        val storeAcct = _storeProfile.value.extraBankAccountNumber
            .ifBlank { "Shoppapp Main Paystack Account" }
        val partnerAcct = partner.paystackSubaccountCode.ifBlank {
            partner.paystackAccountNumber.ifBlank { "Partner Paystack Account" }
        }
        val newPending = (partner.pendingHostingFeeBalance - paidNaira).coerceAtLeast(0.0)
        val newCycles = if (isSplitOffset && newPending > 0.0) partner.hostingCyclesBilled else partner.hostingCyclesBilled + 1
        val nextDue = if (isSplitOffset) {
            partner.nextHostingBillingDueAt
        } else {
            maxOf(partner.nextHostingBillingDueAt, now) + THIRTY_DAYS_MS
        }

        val updatedOrgs = _partnerOrganizations.value.map { org ->
            if (org.id == partnerId) {
                org.copy(
                    pendingHostingFeeBalance = newPending,
                    totalHostingFeesAutoDeducted = org.totalHostingFeesAutoDeducted + paidNaira,
                    hostingCyclesBilled = newCycles,
                    lastHostingBillingAt = now,
                    nextHostingBillingDueAt = if (nextDue > 0L) nextDue else (now + THIRTY_DAYS_MS),
                    isCatalogLocked = if (!isSplitOffset && org.status != PartnerAgreementStatus.TERMINATED) false else org.isCatalogLocked,
                    catalogLockedAt = if (!isSplitOffset && org.status != PartnerAgreementStatus.TERMINATED) 0L else org.catalogLockedAt,
                    status = if (!isSplitOffset && org.status == PartnerAgreementStatus.SUSPENDED) PartnerAgreementStatus.FINALIZED else org.status
                )
            } else org
        }
        _partnerOrganizations.value = updatedOrgs
        persistPartnerOrganizations(updatedOrgs)

        if (!isSplitOffset) {
            repository.setPartnerProductsCatalogLocked(partnerId, false)
        }

        appendPartnerTransaction(
            PartnerFolderTransaction(
                partnerId = partner.id,
                partnerName = partner.businessName,
                type = PartnerTransactionType.MONTHLY_HOSTING_FEE,
                category = partner.primaryCategory,
                grossAmount = paidNaira,
                commissionProfitAmount = paidNaira,
                partnerNetAmount = 0.0,
                paymentMethod = if (isSplitOffset) "Paystack Auto-Split Hosting Offset ($channel)" else "Paystack Hosting Fee ($channel • 100% Shoppapp)",
                paymentAccount = "$partnerAcct → $storeAcct",
                paymentReference = reference,
                alertSentToAdmin = true,
                alertSentToPartner = true,
                timestamp = now,
                note = if (isSplitOffset) {
                    "Hosting fee offset (₦${paidNaira.toInt()}) routed to Shoppapp Paystack main account via Split ref $reference"
                } else {
                    "Monthly Hosting Fee (₦${paidNaira.toInt()}) paid 100% to Shoppapp via Paystack ($reference) • Remaining due: ₦${newPending.toInt()}"
                }
            )
        )
        pushPartnerLedgerAsync(preferLocal = true)
    }

    fun verifyPaystackPayment(
        reference: String,
        orderId: String? = null,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val cleanRef = reference.trim()
            val matchedOrder = allOrders.value.find {
                (!orderId.isNullOrBlank() && it.orderId == orderId) ||
                    it.paymentReference.equals(cleanRef, ignoreCase = true)
            }
            val targetOrderId = orderId ?: matchedOrder?.orderId ?: _paystackCheckoutState.value.orderId
            val currentState = _paystackCheckoutState.value
            val isHostingPayment = currentState.purpose == "PARTNER_HOSTING_FEE" ||
                cleanRef.startsWith("PSKHOST-", ignoreCase = true) ||
                targetOrderId.startsWith("HOST-", ignoreCase = true)

            _paystackCheckoutState.value = currentState.copy(
                isLoading = true,
                orderId = targetOrderId,
                reference = cleanRef,
                statusMessage = "Verifying Paystack settlement for $cleanRef..."
            )
            val sbCfg = repository.supabaseSync.getConfig()
            val profile = _storeProfile.value
            val verifyRes = paystackGateway.verifyTransaction(
                supabaseUrl = sbCfg.url,
                supabaseAnonKey = sbCfg.anonKey,
                overrideEdgeBaseUrl = profile.paystackEdgeFunctionBaseUrl,
                reference = cleanRef
            )
            if (verifyRes.success) {
                if (isHostingPayment) {
                    val resolvedPartnerId = currentState.partnerId.ifBlank {
                        targetOrderId.removePrefix("HOST-").takeIf { it.isNotBlank() } ?: ""
                    }
                    val settledAmt = if (verifyRes.amountNaira > 0.0) verifyRes.amountNaira else currentState.hostingOffsetAppliedNaira
                    applyPaystackHostingFeeSettlement(
                        partnerId = resolvedPartnerId,
                        paidNaira = settledAmt,
                        reference = cleanRef,
                        channel = verifyRes.channel,
                        isSplitOffset = false
                    )
                    _paystackCheckoutState.value = _paystackCheckoutState.value.copy(
                        isLoading = false,
                        isVerifiedPaid = true,
                        statusMessage = "✅ Hosting Fee Paid via Paystack (${verifyRes.channel}) • ₦${settledAmt.toInt()} credited 100% to Shoppapp!"
                    )
                    onResult(true, "✅ Monthly Hosting Fee verified via Paystack (${verifyRes.channel})! Catalog active.")
                } else {
                    val expectedPayable = matchedOrder?.totalAmount ?: 0.0
                    val paidAmt = verifyRes.amountNaira
                    if (expectedPayable > 0.0 && paidAmt > 0.0) {
                        val (exactMatch, mismatchMsg) = validateExactPayableAmount(expectedPayable, paidAmt)
                        if (!exactMatch) {
                            recordEscrowAuditLog(
                                orderId = targetOrderId,
                                actorRole = "PAYMENT_VERIFIER",
                                actorId = "paystack",
                                action = "PAYMENT_AMOUNT_MISMATCH_BLOCKED",
                                summary = mismatchMsg
                            )
                            if (targetOrderId.isNotBlank()) {
                                markCheckoutPaymentFailedForNetworkOrDecline(
                                    orderId = targetOrderId,
                                    reason = mismatchMsg,
                                    isNetworkDisruption = false,
                                    paidNaira = paidAmt,
                                    expectedNaira = expectedPayable,
                                    reference = cleanRef,
                                    channel = verifyRes.channel
                                )
                                ShopNotificationHelper.notifyPaymentFailedUncredited(
                                    context = getApplication(),
                                    orderId = targetOrderId,
                                    portalTitle = "Paystack (${verifyRes.channel})",
                                    amountText = "₦${String.format(java.util.Locale.US, "%,.0f", paidAmt)}",
                                    isNetworkDelay = false
                                )
                            }
                            _paystackCheckoutState.value = _paystackCheckoutState.value.copy(
                                isLoading = false,
                                isVerifiedPaid = false,
                                statusMessage = mismatchMsg
                            )
                            onResult(false, mismatchMsg)
                            return@launch
                        }
                    }

                    if (targetOrderId.isNotBlank()) {
                        recordOrderCreditAlertReceived(
                            orderId = targetOrderId,
                            portalRef = "Paystack Verified (${verifyRes.channel} • $cleanRef)",
                            enforceFailedCureWindow = true
                        )
                    }
                    verifyRes.authorizationToken?.takeIf { _checkoutSnapshot.value.saveCardForFuture }?.let { token ->
                        saveTokenizedCardFromVerify(
                            token = token,
                            customerName = matchedOrder?.customerName.orEmpty(),
                            customerPhone = matchedOrder?.customerPhone.orEmpty(),
                            customerEmail = matchedOrder?.customerEmail.orEmpty()
                        )
                    }
                    val offsetPartnerId = currentState.partnerId.ifBlank { matchedOrder?.partnerId.orEmpty() }
                    val offsetNaira = currentState.hostingOffsetAppliedNaira
                    if (offsetPartnerId.isNotBlank() && offsetNaira > 0.0) {
                        applyPaystackHostingFeeSettlement(
                            partnerId = offsetPartnerId,
                            paidNaira = offsetNaira,
                            reference = cleanRef,
                            channel = verifyRes.channel,
                            isSplitOffset = true
                        )
                    }
                    val updatedOrdAfterVerify = allOrders.value.find { it.orderId == targetOrderId }
                    if (updatedOrdAfterVerify != null &&
                        !updatedOrdAfterVerify.isCreditAlertConfirmed &&
                        updatedOrdAfterVerify.creditVerificationStatus == CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED &&
                        !isWithinFailedNetworkCureWindow(updatedOrdAfterVerify)
                    ) {
                        val expiredMsg = "Payment declined: 1-hour network cure window expired. Funds excluded from Escrow."
                        markCheckoutPaymentFailedForNetworkOrDecline(
                            orderId = targetOrderId,
                            reason = expiredMsg,
                            isNetworkDisruption = false,
                            reference = cleanRef,
                            channel = verifyRes.channel
                        )
                        _paystackCheckoutState.value = _paystackCheckoutState.value.copy(
                            isLoading = false,
                            isVerifiedPaid = false,
                            statusMessage = expiredMsg
                        )
                        onResult(false, expiredMsg)
                    } else {
                        setOrderPaymentOutcome(
                            targetOrderId,
                            CheckoutPaymentOutcomeState(
                                orderId = targetOrderId,
                                outcome = CheckoutPaymentOutcome.PAYMENT_COMPLETED,
                                headline = "Payment Completed & Locked in Escrow",
                                detailMessage = "Paystack received & processed exact payment (${verifyRes.channel}) for order $targetOrderId.",
                                reference = cleanRef,
                                expectedNaira = expectedPayable,
                                paidNaira = paidAmt.takeIf { it > 0.0 } ?: expectedPayable,
                                channel = verifyRes.channel
                            )
                        )
                        _paystackCheckoutState.value = _paystackCheckoutState.value.copy(
                            isLoading = false,
                            isVerifiedPaid = true,
                            statusMessage = "✅ ORDER & PAYMENT CONFIRMED (${verifyRes.channel}) • Order $targetOrderId in 1-Hour Escrow!"
                        )
                        onResult(true, "✅ ORDER & PAYMENT CONFIRMED for order $targetOrderId (1-Hour Escrow active)!")
                    }
                }
            } else {
                val normalizedGatewayStatus = verifyRes.status.lowercase(java.util.Locale.US)
                val isHardFailure = verifyRes.isNetworkError || normalizedGatewayStatus in setOf("failed", "abandoned", "reversed", "declined", "network_error")
                val adviceSuffix = " Please try again via Paystack One-Time Account, OPay, Moniepoint, or any bank transfer."
                val updatedMsg = if (verifyRes.message.contains("Paystack One-Time Account", ignoreCase = true)) {
                    verifyRes.message
                } else {
                    "${verifyRes.message}$adviceSuffix"
                }
                if (!isHostingPayment && targetOrderId.isNotBlank()) {
                    if (isHardFailure) {
                        markCheckoutPaymentFailedForNetworkOrDecline(
                            orderId = targetOrderId,
                            reason = updatedMsg,
                            isNetworkDisruption = verifyRes.isNetworkError || normalizedGatewayStatus == "network_error",
                            reference = cleanRef,
                            channel = verifyRes.channel
                        )
                    } else {
                        markCheckoutPaymentInconclusive(
                            orderId = targetOrderId,
                            reason = updatedMsg,
                            reference = cleanRef,
                            channel = verifyRes.channel
                        )
                    }
                    val amtVal = matchedOrder?.totalAmount ?: 0.0
                    ShopNotificationHelper.notifyPaymentFailedUncredited(
                        context = getApplication(),
                        orderId = targetOrderId,
                        portalTitle = "Paystack (${verifyRes.channel})",
                        amountText = if (amtVal > 0.0) "₦${String.format(java.util.Locale.US, "%,.0f", amtVal)}" else "Pending Amount",
                        isNetworkDelay = !isHardFailure || verifyRes.isNetworkError
                    )
                }
                _paystackCheckoutState.value = _paystackCheckoutState.value.copy(
                    isLoading = false,
                    isVerifiedPaid = false,
                    statusMessage = updatedMsg
                )
                onResult(false, updatedMsg)
            }
        }
    }

    private suspend fun reconcilePendingPaystackOrdersFromCloudInternal() {
        if (repository.supabaseSync.isPlaceholderConfig() || !isOnline.value) return
        val sbCfg = repository.supabaseSync.getConfig()
        val profile = _storeProfile.value
        val nowMs = System.currentTimeMillis()
        val recentCutoff = nowMs - (72L * 60L * 60L * 1000L)
        val failedPollBackoffMs = 5L * 60L * 1000L
        val pendingPaystackOrders = allOrders.value
            .filter { ord ->
                val hasPaystackRef = ord.paymentReference.startsWith("PSK", ignoreCase = true) ||
                    _podGeneratedAccounts.value.containsKey(ord.orderId)
                (ord.paymentMethod == PaymentMethod.PAYSTACK || hasPaystackRef) &&
                    ord.status == OrderStatus.PENDING_VERIFICATION &&
                    !ord.isCreditAlertConfirmed &&
                    ord.paymentReference.isNotBlank() &&
                    ord.createdAt >= recentCutoff
            }
            .take(5)
        pendingPaystackOrders.forEach { ord ->
            val wasFailedOrDelayed = ord.creditVerificationStatus == CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED ||
                ord.creditVerificationStatus == CreditVerificationStatus.NETWORK_DELAYED_PENDING
            if (wasFailedOrDelayed && !isWithinFailedNetworkCureWindow(ord)) {
                if (ord.creditVerificationStatus != CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED) {
                    setOrderCreditState(ord.orderId, false, CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED)
                }
                return@forEach
            }
            if (wasFailedOrDelayed) {
                val lastCheckMs = lastPaystackReconcileMs[ord.orderId] ?: 0L
                if (lastCheckMs > 0L && (nowMs - lastCheckMs) < failedPollBackoffMs) {
                    return@forEach
                }
            }
            lastPaystackReconcileMs[ord.orderId] = nowMs
            val verifyRes = runCatching {
                paystackGateway.verifyTransaction(
                    supabaseUrl = sbCfg.url,
                    supabaseAnonKey = sbCfg.anonKey,
                    overrideEdgeBaseUrl = profile.paystackEdgeFunctionBaseUrl,
                    reference = ord.paymentReference,
                    orderIdFallback = ord.orderId
                )
            }.getOrNull() ?: return@forEach
            if (verifyRes.success) {
                recordOrderCreditAlertReceived(
                    orderId = ord.orderId,
                    portalRef = "Paystack Auto-Verified (${verifyRes.channel} • ${ord.paymentReference})",
                    enforceFailedCureWindow = true
                )
            } else {
                val st = verifyRes.status.lowercase(java.util.Locale.US)
                if (st in setOf("failed", "abandoned", "reversed")) {
                    if (ord.creditVerificationStatus != CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED) {
                        setOrderCreditState(ord.orderId, false, CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED)
                    }
                } else if (st in setOf("pending", "ongoing", "processing", "queued")) {
                    if (ord.creditVerificationStatus != CreditVerificationStatus.NETWORK_DELAYED_PENDING) {
                        setOrderCreditState(ord.orderId, false, CreditVerificationStatus.NETWORK_DELAYED_PENDING)
                    }
                }
            }
        }

        // Also reconcile pending Pickup Station batches that have Paystack One-Time Account references
        val pendingBatches = _orderPickupBatches.value
            .filter { !it.isPaystackConfirmedByAgent && it.paystackOneTimeReference.isNotBlank() }
            .take(4)
        pendingBatches.forEach { batch ->
            val verifyRes = runCatching {
                paystackGateway.verifyTransaction(
                    supabaseUrl = sbCfg.url,
                    supabaseAnonKey = sbCfg.anonKey,
                    overrideEdgeBaseUrl = profile.paystackEdgeFunctionBaseUrl,
                    reference = batch.paystackOneTimeReference,
                    orderIdFallback = batch.parentOrderId
                )
            }.getOrNull()
            if (verifyRes?.success == true) {
                confirmPickupBatchPaymentByAgent(batch.batchOrderId)
            }
        }
    }

    fun dismissPaystackPendingState() {
        _paystackCheckoutState.value = com.example.data.remote.PaystackCheckoutUiState()
        _checkoutOneTimeAccountError.value = null
    }

    fun attachReceiptToPaystackOrder(
        orderId: String,
        receiptImageUrl: String,
        senderName: String = "",
        paymentReference: String = "",
        onResult: ((Boolean, String) -> Unit)? = null
    ) {
        if (orderId.isBlank() || receiptImageUrl.isBlank()) {
            onResult?.invoke(false, "Please select a Paystack receipt image or PDF first.")
            return
        }
        viewModelScope.launch {
            val existing = allOrders.value.find { it.orderId == orderId }
            if (existing == null) {
                onResult?.invoke(false, "Order $orderId not found.")
                return@launch
            }
            val effectiveSender = senderName.trim().ifBlank { existing.senderName.ifBlank { existing.customerName } }
            val effectiveRef = paymentReference.trim().ifBlank { existing.paymentReference }
            val updatedNote = if (existing.verificationNote.contains("Paystack Verified", ignoreCase = true) ||
                existing.verificationNote.contains("Credited", ignoreCase = true)
            ) {
                if (existing.verificationNote.contains("Receipt attached", ignoreCase = true)) {
                    existing.verificationNote
                } else {
                    "${existing.verificationNote} • Paystack Receipt Attached"
                }
            } else {
                "Paystack Order & Payment Receipt Attached (Ready for Admin Review)"
            }
            val res = repository.updateOrderReceiptDetails(
                orderId = orderId,
                receiptImageUrl = receiptImageUrl,
                senderName = effectiveSender,
                paymentReference = effectiveRef,
                status = existing.status,
                note = updatedNote
            )
            if (res.isSuccess) {
                _pendingSharedReceipt.value = null
                if (_paystackCheckoutState.value.orderId == orderId) {
                    _paystackCheckoutState.value = _paystackCheckoutState.value.copy(
                        statusMessage = "Paystack receipt attached to Order $orderId! Admin can verify both order & receipt together."
                    )
                }
                if (_activeReceipt.value?.orderId == orderId) {
                    _activeReceipt.value = _activeReceipt.value?.copy(
                        receiptImageUrl = receiptImageUrl,
                        senderName = effectiveSender,
                        paymentReference = effectiveRef,
                        verificationNote = updatedNote
                    )
                }
                onResult?.invoke(true, "✅ Paystack receipt attached to Order $orderId!")
            } else {
                onResult?.invoke(false, res.exceptionOrNull()?.message ?: "Failed to attach receipt")
            }
        }
    }

    fun showReceipt(order: Order) {
        _activeReceipt.value = order
    }

    fun dismissReceipt() {
        _activeReceipt.value = null
    }

    // Wishlist Operations (Saved in User Profile within Supabase)
    fun isInWishlist(productId: String): Boolean {
        return _wishlistIds.value.contains(productId)
    }

    fun toggleWishlist(productId: String, onFeedback: ((Boolean) -> Unit)? = null) {
        val current = _wishlistIds.value.toMutableSet()
        val willBeAdded = !current.contains(productId)
        if (willBeAdded) {
            current.add(productId)
        } else {
            current.remove(productId)
        }
        _wishlistIds.value = current

        // Update current customer profile & sync to Supabase Cloud
        _currentCustomer.value?.let { customer ->
            val updated = customer.copy(wishlistProductIds = current.toList())
            _currentCustomer.value = updated

            viewModelScope.launch {
                repository.toggleCustomerWishlist(customer.id, productId)
            }
        }
        onFeedback?.invoke(willBeAdded)
    }

    fun removeAllWishlist() {
        _wishlistIds.value = emptySet()
        _currentCustomer.value?.let { customer ->
            _currentCustomer.value = customer.copy(wishlistProductIds = emptyList())
            viewModelScope.launch {
                repository.supabaseSync.syncCustomerWishlistToCloud(customer.id, emptyList())
            }
        }
    }

    // Auth methods (Phone Number & Password)
    fun resetCustomerPasswordByPhone(
        phone: String,
        fullName: String = "",
        newPassword: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.resetCustomerPasswordByPhone(
                phone = phone,
                fullName = fullName,
                newPassword = newPassword
            )
            res.fold(
                onSuccess = { updatedCustomer ->
                    if (_currentCustomer.value?.id == updatedCustomer.id) {
                        _currentCustomer.value = updatedCustomer
                    }
                    voiceManager.speakText("Password updated successfully for ${updatedCustomer.fullName}.")
                    onResult(true, "✅ Password updated for ${updatedCustomer.fullName} (${updatedCustomer.phoneNumber})! You can sign in now.")
                },
                onFailure = { err ->
                    onResult(false, err.message ?: "Could not reset password.")
                }
            )
        }
    }

    fun signIn(phoneOrEmail: String, pass: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        val cleanIdentifier = phoneOrEmail.trim()
        if ((cleanIdentifier.equals("shoppapp-admin", ignoreCase = true) || cleanIdentifier.equals("odiya-admin", ignoreCase = true) || cleanIdentifier.equals("admin", ignoreCase = true)) &&
            verifyAdminPassword(pass)
        ) {
            openAdminControlRoom(0)
            onSuccess()
            return
        }
        viewModelScope.launch {
            val res = repository.authenticateCustomer(phoneOrEmail, pass)
            res.fold(
                onSuccess = { customer ->
                    adminPrefs.edit()
                        .putString("logged_in_customer_id", customer.id)
                        .putString("saved_cust_id", customer.id)
                        .putString("saved_cust_email", customer.email)
                        .apply()
                    val savedCustState = adminPrefs.getString("customer_state_${customer.id}", customer.state).orEmpty()
                    val savedCustTier = adminPrefs.getString("customer_zone_tier_${customer.id}", customer.deliveryZoneTier).orEmpty()
                    val savedCustCond = adminPrefs.getString("customer_delivery_cond_${customer.id}", customer.deliveryConditionId).orEmpty()
                    val savedCustStationId = adminPrefs.getString("customer_pickup_station_id_${customer.id}", customer.pickupStationId).orEmpty()
                    val savedCustStreet = adminPrefs.getString("customer_street_${customer.id}", customer.streetAddress).orEmpty()
                    val hydratedCustomer = customer.copy(
                        state = savedCustState.ifBlank { customer.state },
                        pickupStationId = savedCustStationId.ifBlank { customer.pickupStationId },
                        deliveryZoneTier = savedCustTier.ifBlank { customer.deliveryZoneTier },
                        deliveryConditionId = savedCustCond.ifBlank { customer.deliveryConditionId.ifBlank { "cond_pickup" } },
                        streetAddress = savedCustStreet.ifBlank { customer.streetAddress.ifBlank { customer.deliveryAddress } }
                    )
                    _currentCustomer.value = hydratedCustomer
                    _wishlistIds.value = hydratedCustomer.wishlistProductIds.toSet()
                    saveCustomerDeliveryInfo(hydratedCustomer.fullName, hydratedCustomer.phoneNumber, hydratedCustomer.deliveryAddress)
                    transferGuestCartLocksToCustomer(hydratedCustomer.id)
                    if (hydratedCustomer.state.isNotBlank()) {
                        selectPickupState(hydratedCustomer.state)
                    }
                    if (hydratedCustomer.pickupStationId.isNotBlank()) {
                        _pickupStations.value.firstOrNull { it.id == hydratedCustomer.pickupStationId && it.isActive }?.let {
                            selectPickupStation(it)
                        }
                    }
                    if (hydratedCustomer.deliveryConditionId.isNotBlank()) {
                        selectDeliveryCondition(hydratedCustomer.deliveryConditionId)
                    }
                    viewModelScope.launch {
                        if (!repository.supabaseSync.isPlaceholderConfig()) {
                            repository.supabaseSync.syncCustomerToCloud(hydratedCustomer)
                        }
                    }
                    voiceManager.speakCustomerSignIn(hydratedCustomer.fullName)
                    reportCustomerOnlineHeartbeat(isOnlineNow = true, explicitCustomer = hydratedCustomer)
                    syncSupabasePushNotificationsNow()
                    if (hydratedCustomer.isAdmin) {
                        _isAdminUnlocked.value = true
                        _isAdminDeviceAuthorized.value = true
                        adminPrefs.edit().putBoolean("is_known_admin_device", true).apply()
                    }
                    onSuccess()
                },
                onFailure = { error ->
                    onError(error.message ?: "Authentication failed")
                }
            )
        }
    }

    fun signUp(
        name: String,
        pass: String,
        phone: String,
        address: String = "",
        email: String = "",
        preferredPickupStation: PickupStation? = null,
        state: String = preferredPickupStation?.state.orEmpty(),
        deliveryZoneTier: String = preferredPickupStation?.zoneTier.orEmpty(),
        deliveryConditionId: String = _selectedDeliveryConditionId.value,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val resolvedState = DeliveryZoneHelper.normalizeStateName(state.ifBlank { preferredPickupStation?.state.orEmpty() })
        val resolvedStationId = preferredPickupStation?.id.orEmpty()
        val resolvedTier = deliveryZoneTier.ifBlank { preferredPickupStation?.zoneTier.orEmpty() }
            .ifBlank { DeliveryZoneHelper.areaTiers.first() }
        val resolvedCond = deliveryConditionId.ifBlank { "cond_pickup" }
        viewModelScope.launch {
            val res = repository.registerCustomer(
                fullName = name,
                password = pass,
                phone = phone,
                address = address,
                email = email,
                state = resolvedState,
                pickupStationId = resolvedStationId,
                deliveryZoneTier = resolvedTier,
                deliveryConditionId = resolvedCond,
                streetAddress = address
            )
            res.fold(
                onSuccess = { customer ->
                    adminPrefs.edit()
                        .putString("logged_in_customer_id", customer.id)
                        .putString("saved_cust_id", customer.id)
                        .putString("saved_cust_email", customer.email)
                        .putString("customer_state_${customer.id}", resolvedState)
                        .putString("customer_pickup_station_id_${customer.id}", resolvedStationId)
                        .putString("customer_zone_tier_${customer.id}", resolvedTier)
                        .putString("customer_delivery_cond_${customer.id}", resolvedCond)
                        .putString("customer_street_${customer.id}", address.trim())
                        .apply()
                    _currentCustomer.value = customer
                    _wishlistIds.value = customer.wishlistProductIds.toSet()
                    saveCustomerDeliveryInfo(customer.fullName, customer.phoneNumber, customer.deliveryAddress)
                    transferGuestCartLocksToCustomer(customer.id)
                    if (preferredPickupStation != null) {
                        selectPickupStation(preferredPickupStation)
                    } else if (resolvedState.isNotBlank()) {
                        selectPickupState(resolvedState)
                    }
                    selectDeliveryCondition(resolvedCond)
                    if (preferredPickupStation != null && customer.deliveryAddress.isNotBlank()) {
                        saveSavedAddress(
                            SavedAddress(
                                label = "Home",
                                recipientName = customer.fullName,
                                phoneNumber = customer.phoneNumber,
                                streetAddress = customer.deliveryAddress,
                                stateZone = preferredPickupStation.state,
                                isDefault = true,
                                pickupStationId = preferredPickupStation.id,
                                pickupStationName = preferredPickupStation.stationName,
                                pickupStationState = preferredPickupStation.state
                            )
                        )
                    }
                    val syncErr = repository.lastCloudSyncError
                    if (syncErr.isNullOrBlank()) {
                        _cloudStatusMessage.value = "✅ Account '${customer.fullName}' synced live to Store Admin!"
                    } else {
                        _cloudStatusMessage.value = "⚠️ Account saved on this phone only ($syncErr)"
                    }
                    voiceManager.speakCustomerSignIn(customer.fullName)
                    reportCustomerOnlineHeartbeat(isOnlineNow = true, explicitCustomer = customer)
                    onSuccess()
                },
                onFailure = { error ->
                    onError(error.message ?: "Registration failed")
                }
            )
        }
    }

    fun updateCurrentCustomerLocationProfile(
        state: String,
        pickupStation: PickupStation?,
        deliveryZoneTier: String,
        streetAddress: String,
        deliveryConditionId: String,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        val current = _currentCustomer.value
        val cleanStreet = streetAddress.trim()
        val normState = DeliveryZoneHelper.normalizeStateName(state.ifBlank { pickupStation?.state.orEmpty() })
        val cleanTier = deliveryZoneTier.ifBlank { pickupStation?.zoneTier.orEmpty() }
            .ifBlank { DeliveryZoneHelper.areaTiers.first() }
        val cleanCond = deliveryConditionId.ifBlank { _selectedDeliveryConditionId.value }
        val composedAddress = buildString {
            if (cleanStreet.isNotBlank()) append(cleanStreet)
            if (cleanTier.isNotBlank()) {
                if (isNotBlank()) append(" • ")
                append(cleanTier)
            }
            if (normState.isNotBlank()) {
                if (isNotBlank()) append(", ")
                append(normState)
            }
        }.ifBlank { current?.deliveryAddress.orEmpty() }

        if (pickupStation != null) {
            selectPickupStation(pickupStation)
        } else if (normState.isNotBlank()) {
            selectPickupState(normState)
        }
        selectDeliveryCondition(cleanCond)
        if (current != null) {
            val updated = current.copy(
                state = normState,
                pickupStationId = pickupStation?.id ?: current.pickupStationId,
                deliveryZoneTier = cleanTier,
                deliveryConditionId = cleanCond,
                streetAddress = cleanStreet.ifBlank { current.streetAddress },
                deliveryAddress = composedAddress
            )
            _currentCustomer.value = updated
            adminPrefs.edit()
                .putString("customer_state_${current.id}", normState)
                .putString("customer_pickup_station_id_${current.id}", updated.pickupStationId)
                .putString("customer_zone_tier_${current.id}", cleanTier)
                .putString("customer_delivery_cond_${current.id}", cleanCond)
                .putString("customer_street_${current.id}", updated.streetAddress)
                .apply()
            saveCustomerDeliveryInfo(updated.fullName, updated.phoneNumber, composedAddress)
            viewModelScope.launch {
                repository.updateCustomerDeliveryDetails(current.id, updated.fullName, updated.phoneNumber, composedAddress)
                if (!repository.supabaseSync.isPlaceholderConfig() && isOnline.value) {
                    repository.supabaseSync.syncCustomerToCloud(updated)
                }
            }
        } else {
            saveCustomerDeliveryInfo(_savedDeliveryInfo.value.fullName, _savedDeliveryInfo.value.phoneNumber, composedAddress)
        }
        onComplete?.invoke(true, "✅ Delivery profile saved ($normState • $cleanTier)")
    }

    fun signOut() {
        val prevCust = _currentCustomer.value
        MerchantAppLauncher.clearSensitivePaymentClipboard(getApplication())
        adminPrefs.edit()
            .remove("logged_in_customer_id")
            .putBoolean("is_admin_device_authorized", false)
            .apply()
        _currentCustomer.value = null
        _isAdminUnlocked.value = false
        _isAdminDeviceAuthorized.value = false
        _wishlistIds.value = emptySet()
        reportCustomerOnlineHeartbeat(isOnlineNow = false, explicitCustomer = prevCust)
        navigateTo(AppScreen.AUTH)
    }

    fun deleteCustomerFromAdmin(customerId: String, onComplete: (() -> Unit)? = null) {
        viewModelScope.launch {
            if (_currentCustomer.value?.id == customerId) {
                adminPrefs.edit().remove("logged_in_customer_id").apply()
                _currentCustomer.value = null
            }
            repository.deleteCustomer(customerId)
            onComplete?.invoke()
        }
    }

    fun getBlockingAccountDeletionOrders(customer: Customer? = _currentCustomer.value): List<Order> {
        if (customer == null) return emptyList()
        val custPhoneTail = customer.phoneNumber.filter { it.isDigit() }.let {
            if (it.length >= 10) it.takeLast(10) else it
        }
        val activeReturnOrderIds = _returnRequests.value
            .filter { rr ->
                rr.status !in setOf(ReturnRefundStatus.REFUNDED, ReturnRefundStatus.DECLINED)
            }
            .map { it.orderId }
            .toSet()
        val activePickupParentOrderIds = _orderPickupBatches.value
            .filter { batch ->
                batch.milestoneStage != PickupMilestoneStage.PAID_AND_COLLECTED &&
                    batch.milestoneStage != PickupMilestoneStage.CANCELLED_UNCOLLECTED
            }
            .map { it.parentOrderId }
            .toSet()

        val escrowLedgerByOrderId = _escrowLedger.value.associateBy { it.orderId }
        val escrowMetaByOrderId = _orderEscrowMetaMap.value

        return allOrders.value.filter { ord ->
            val belongsToCustomer = (customer.id.isNotBlank() && ord.customerId == customer.id) ||
                (custPhoneTail.length >= 7 && ord.customerPhone.filter { it.isDigit() }.takeLast(10) == custPhoneTail)
            if (!belongsToCustomer) return@filter false
            if (ord.status == OrderStatus.CANCELLED) return@filter false

            val ledgerEntry = escrowLedgerByOrderId[ord.orderId]
            val metaEntry = escrowMetaByOrderId[ord.orderId]
            val effectiveEscrowStatus = when {
                metaEntry != null && metaEntry.escrowStatus != EscrowStatus.NONE -> metaEntry.escrowStatus
                ledgerEntry != null && ledgerEntry.status != EscrowStatus.NONE -> ledgerEntry.status
                else -> ord.escrowStatus
            }
            val effectiveCashlessState = when {
                metaEntry != null && metaEntry.cashlessState != CashlessEscrowState.UNPAID -> metaEntry.cashlessState
                ledgerEntry != null && ledgerEntry.cashlessState != CashlessEscrowState.UNPAID -> ledgerEntry.cashlessState
                else -> ord.cashlessState
            }

            val activeEscrow = effectiveEscrowStatus in setOf(
                EscrowStatus.HELD,
                EscrowStatus.DELIVERY_CONFIRMED,
                EscrowStatus.DISPUTED
            ) || effectiveCashlessState in setOf(
                CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY,
                CashlessEscrowState.IN_ESCROW_1HR_INSPECTION,
                CashlessEscrowState.DISPUTED_HOLD
            )
            val unresolvedDispute = (ord.disputeFlag || ord.orderId in activeReturnOrderIds) &&
                effectiveCashlessState != CashlessEscrowState.REFUNDED &&
                effectiveEscrowStatus != EscrowStatus.REFUNDED
            val inTransitOrActiveBatch = ord.status != OrderStatus.DELIVERED &&
                effectiveEscrowStatus != EscrowStatus.RELEASED &&
                effectiveEscrowStatus != EscrowStatus.REFUNDED &&
                effectiveCashlessState != CashlessEscrowState.RELEASED &&
                effectiveCashlessState != CashlessEscrowState.REFUNDED &&
                (ord.status == OrderStatus.OUT_FOR_DELIVERY || ord.orderId in activePickupParentOrderIds)
            val awaitingPayment = ord.status == OrderStatus.PENDING_VERIFICATION &&
                !ord.isCreditAlertConfirmed &&
                ord.creditVerificationStatus != CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED &&
                effectiveCashlessState != CashlessEscrowState.REFUNDED &&
                effectiveEscrowStatus != EscrowStatus.REFUNDED
            activeEscrow || unresolvedDispute || inTransitOrActiveBatch || awaitingPayment
        }
    }

    fun deleteCurrentCustomerAccount(
        confirmationInput: String = "DELETE",
        passwordInput: String = "",
        onComplete: (Boolean, String) -> Unit
    ) {
        val active = _currentCustomer.value
        if (active == null) {
            onComplete(false, "No customer account is currently signed in.")
            return
        }
        val typedDelete = confirmationInput.trim().equals("DELETE", ignoreCase = true)
        val validPassword = passwordInput.isNotBlank() &&
            com.example.util.SecurityUtils.verifyPassword(passwordInput, active.signUpPassword)
        if (!typedDelete && !validPassword) {
            onComplete(false, "Please type \"DELETE\" or enter your account password to confirm deletion.")
            return
        }
        val blockingOrders = getBlockingAccountDeletionOrders(active)
        if (blockingOrders.isNotEmpty()) {
            val refs = blockingOrders.take(4).joinToString(", ") { it.orderId }
            onComplete(
                false,
                "Account deletion blocked (Escrow Safety Lock): Order(s) [$refs] are currently in transit, awaiting payment, or locked in Paystack escrow. Complete delivery/escrow release or refund first."
            )
            return
        }
        MerchantAppLauncher.clearSensitivePaymentClipboard(getApplication())
        releaseAllCartLocksForCurrentSession()
        viewModelScope.launch {
            val rpcBlockedMsg = if (!repository.supabaseSync.isPlaceholderConfig() && isOnline.value) {
                repository.supabaseSync.requestCustomerAccountDeletionRpc(active.id).exceptionOrNull()?.message
            } else null
            if (!rpcBlockedMsg.isNullOrBlank() && rpcBlockedMsg.contains("blocked", ignoreCase = true)) {
                onComplete(false, rpcBlockedMsg)
                return@launch
            }
            val res = repository.deleteCustomer(active.id)
            adminPrefs.edit()
                .remove("logged_in_customer_id")
                .remove("saved_cust_name")
                .remove("saved_cust_phone")
                .remove("saved_cust_address")
                .remove("checkout_saved_full_name")
                .remove("checkout_saved_phone")
                .remove("checkout_saved_address")
                .remove("checkout_saved_sender_name")
                .apply()
            _currentCustomer.value = null
            _wishlistIds.value = emptySet()
            _savedDeliveryInfo.value = CustomerDeliveryInfo()
            navigateToHome()
            if (res.isSuccess) {
                onComplete(true, "Account '${active.fullName}' and saved personal details deleted permanently.")
            } else {
                onComplete(true, "Account removed from this device (Cloud deletion sync pending offline queue).")
            }
        }
    }

    fun runSecurityDefenseAudit(): com.example.util.SecurityPostureReport {
        return com.example.util.AppDefenseManager.runSecurityIntegrityAudit(getApplication())
    }

    fun syncDefenseTelemetryToSupabase(onComplete: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val report = com.example.util.AppDefenseManager.runSecurityIntegrityAudit(ctx)
            val version = getInstalledAppVersion().second
            val details = "Score=${report.overallScore}%; Status=${report.overallStatus}; Crashes=${report.recordedCrashCount}; ${report.lastCrashSummary}".trim()
            val res = repository.supabaseSync.reportSecurityTelemetryToCloud(
                eventType = if (report.recordedCrashCount > 0) "CRASH_AND_AUDIT_SNAPSHOT" else "SECURITY_HEALTH_AUDIT",
                severity = if (report.overallScore >= 90 && report.recordedCrashCount == 0) "INFO" else "NOTICE",
                details = details,
                appVersion = version,
                signingSha256 = report.signingSha256Short
            )
            res.fold(
                onSuccess = {
                    com.example.util.AppDefenseManager.markCrashTelemetrySynced(ctx)
                    onComplete(true, "✅ Security & crash health snapshot synced to Supabase telemetry!")
                },
                onFailure = { err ->
                    onComplete(false, err.message ?: "Connect Supabase first to upload security telemetry.")
                }
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        liveCallTimerJob?.cancel()
        liveLobbyPollJob?.cancel()
        liveCallClient.disconnect()
        offlineConnectivityManager.release()
        voiceManager.shutdown()
    }

    // Admin Control Room Operations
    fun seed100Products(onComplete: (Int) -> Unit) {
        viewModelScope.launch {
            val count = repository.seedFull100ProductsCatalog()
            onComplete(count)
        }
    }

    fun saveProductFromAdmin(product: Product, onComplete: () -> Unit) {
        saveProductFromAdminWithStatus(product) { _, _ -> onComplete() }
    }

    fun getSignedUpCustomerPhones(): List<String> {
        val phones = allCustomers.value
            .map { it.phoneNumber.trim() }
            .filter { it.isNotBlank() }
            .toMutableList()
        val currentPhone = _currentCustomer.value?.phoneNumber?.trim().orEmpty()
        if (currentPhone.isNotBlank()) phones.add(currentPhone)
        val savedPhone = _savedDeliveryInfo.value.phoneNumber.trim()
        if (savedPhone.isNotBlank()) phones.add(savedPhone)
        return phones.distinct()
    }

    fun broadcastNewProductAlert(product: Product) {
        val phones = getSignedUpCustomerPhones()
        val targetPhone = _currentCustomer.value?.phoneNumber?.ifBlank { null }
            ?: _savedDeliveryInfo.value.phoneNumber.ifBlank { null }
            ?: phones.firstOrNull().orEmpty()
        val priceFmt = "₦${String.format(java.util.Locale.US, "%,.0f", product.basePrice)}"
        ShopNotificationHelper.notifyNewProductAlert(
            context = getApplication(),
            productTitle = product.title,
            category = product.category,
            priceText = priceFmt,
            targetPhone = targetPhone
        )
        startLiveCallSignalingIfConfigured()
        liveCallClient.sendSignal(
            "NEW_PRODUCT",
            "global_products",
            JSONObject().apply {
                put("productId", product.id)
                put("title", product.title)
                put("category", product.category)
                put("price", product.basePrice)
            }
        )
        dispatchSupabasePushNotification(
            title = "New Arrival on Shoppapp: ${product.title}",
            body = "Category: ${product.category} • Price: $priceFmt. Tap to view & shop now!",
            category = "NEW_PRODUCT",
            referenceId = product.id,
            dedupKey = "new_prod_${product.id}",
            audience = "ALL"
        )
        if (!isOnline.value) {
            enqueueOfflineAction(
                type = OfflineActionType.NEW_PRODUCT_ALERT,
                referenceId = product.id,
                summary = "New Product Alert: ${product.title} (${phones.size} lines)"
            )
        }
    }

    fun saveProductFromAdminWithStatus(
        product: Product,
        onComplete: (syncedToCloud: Boolean, cloudError: String?) -> Unit
    ) {
        viewModelScope.launch {
            val isNewProduct = allProducts.value.none { it.id == product.id }
            val res = repository.saveProduct(product)
            val synced = res.getOrDefault(false)
            val cloudErr = if (res.isFailure) res.exceptionOrNull()?.message else repository.lastCloudSyncError
            val storageErr = repository.lastStorageUploadError
            val combinedErr = listOfNotNull(
                storageErr?.let { "Photo upload issue: $it" },
                cloudErr
            ).joinToString(" | ").ifBlank { null }

            if (isNewProduct) {
                broadcastNewProductAlert(product)
            }

            _cloudStatusMessage.value = when {
                synced && storageErr == null ->
                    "✅ Product '${product.title}' + photo saved, synced & New Product Alert dispatched!"
                synced && storageErr != null ->
                    "⚠️ '${product.title}' synced to Supabase, but photo stayed local ($storageErr). Run 'Copy SQL' in Supabase SQL Editor and tap 'Fix Photo'."
                else ->
                    "⚠️ Saved '${product.title}' locally${if (!combinedErr.isNullOrBlank()) " ($combinedErr)" else ""}"
            }
            onComplete(synced, combinedErr)
        }
    }

    fun saveAdminProductsBatch(
        products: List<Product>,
        onComplete: (savedCount: Int, syncedCount: Int, errorMessage: String?) -> Unit
    ) {
        if (products.isEmpty()) {
            onComplete(0, 0, "Add at least one product to the batch queue first.")
            return
        }
        val existingCount = allProducts.value.size
        val remainingCapacity = (MAX_CATALOG_CAPACITY - existingCount).coerceAtLeast(0)
        if (remainingCapacity <= 0) {
            onComplete(0, 0, "Catalog reached $MAX_CATALOG_CAPACITY-product maximum capacity.")
            return
        }
        val clippedBatch = products.take(remainingCapacity)
        viewModelScope.launch {
            _isSupabaseBusy.value = true
            _cloudStatusMessage.value = "☁️ Saving & syncing batch of ${clippedBatch.size} product(s) across categories..."
            val res = repository.saveAdminProductsBatchToCloud(clippedBatch)
            _isSupabaseBusy.value = false
            res.fold(
                onSuccess = { (syncedCount, savedList) ->
                    savedList.firstOrNull()?.let { broadcastNewProductAlert(it) }
                    val msg = if (syncedCount > 0) {
                        "✅ Saved ${savedList.size} product(s) locally & synced $syncedCount to Supabase Cloud!"
                    } else {
                        "✅ Saved ${savedList.size} product(s) to local catalog (Link Supabase Cloud to sync remotely)."
                    }
                    _cloudStatusMessage.value = msg
                    onComplete(savedList.size, syncedCount, null)
                },
                onFailure = { err ->
                    val errMsg = err.message ?: "Batch upload failed"
                    _cloudStatusMessage.value = "❌ Batch upload error: $errMsg"
                    onComplete(0, 0, errMsg)
                }
            )
        }
    }

    fun deleteProductFromAdmin(productId: String) {
        viewModelScope.launch {
            repository.deleteProduct(productId)
        }
    }

    fun updateOrderStatus(orderId: String, status: OrderStatus, note: String) {
        viewModelScope.launch {
            val matchingOrder = allOrders.value.find { it.orderId == orderId }
            val nowActionMs = System.currentTimeMillis()
            if (status == OrderStatus.CONFIRMED || status == OrderStatus.VERIFIED) {
                ShopNotificationHelper.clearFailedPaymentCooldown(getApplication(), orderId)
                setOrderCreditState(orderId, true, CreditVerificationStatus.CONFIRMED_CREDITED)
                if (matchingOrder != null &&
                    matchingOrder.escrowStatus != EscrowStatus.RELEASED &&
                    matchingOrder.escrowStatus != EscrowStatus.REFUNDED &&
                    matchingOrder.escrowStatus != EscrowStatus.DISPUTED
                ) {
                    val prevMeta = _orderEscrowMetaMap.value[orderId] ?: OrderEscrowMeta()
                    val otpPlain = prevMeta.customerDeliveryOtpPlain.ifBlank {
                        matchingOrder.customerDeliveryOtpPlain.ifBlank { generateRandom4DigitOtp() }
                    }
                    val otpHash = prevMeta.deliveryOtpHash.ifBlank {
                        matchingOrder.deliveryOtpHash.ifBlank { sha256Hex("$orderId::$otpPlain") }
                    }
                    val resolvedMode = prevMeta.cashlessPaymentMode
                    val releaseDeadline = nowActionMs + ONE_HOUR_INSPECTION_ESCROW_MS
                    setOrderEscrowMeta(
                        orderId,
                        prevMeta.copy(
                            escrowStatus = EscrowStatus.HELD,
                            escrowAmount = prevMeta.escrowAmount.takeIf { it > 0.0 } ?: matchingOrder.totalAmount,
                            escrowReleaseAt = prevMeta.escrowReleaseAt.takeIf { it > nowActionMs } ?: releaseDeadline,
                            cashlessState = if (prevMeta.cashlessState == CashlessEscrowState.IN_ESCROW_1HR_INSPECTION) {
                                CashlessEscrowState.IN_ESCROW_1HR_INSPECTION
                            } else {
                                CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY
                            },
                            cashlessPaymentMode = resolvedMode,
                            deliveryOtpHash = otpHash,
                            customerDeliveryOtpPlain = otpPlain
                        )
                    )
                    lockOrderFundsInEscrowInternal(
                        matchingOrder.copy(
                            status = status,
                            isCreditAlertConfirmed = true,
                            creditVerificationStatus = CreditVerificationStatus.CONFIRMED_CREDITED,
                            cashlessPaymentMode = resolvedMode,
                            deliveryOtpHash = otpHash,
                            customerDeliveryOtpPlain = otpPlain,
                            escrowReleaseAt = releaseDeadline
                        )
                    )
                }
            }
            if (status == OrderStatus.DELIVERED && matchingOrder != null) {
                ShopNotificationHelper.clearFailedPaymentCooldown(getApplication(), orderId)
                setOrderCreditState(orderId, true, CreditVerificationStatus.CONFIRMED_CREDITED)
                val nowDelivMs = System.currentTimeMillis()
                val windowCap = nowDelivMs + ONE_HOUR_INSPECTION_ESCROW_MS
                val prevMeta = _orderEscrowMetaMap.value[orderId] ?: OrderEscrowMeta()
                val existingEntry = _escrowLedger.value.find { it.orderId == orderId }
                val isFinalizedEscrow = existingEntry?.status in setOf(
                    EscrowStatus.RELEASED,
                    EscrowStatus.REFUNDED,
                    EscrowStatus.DISPUTED
                ) || matchingOrder.escrowStatus in setOf(
                    EscrowStatus.RELEASED,
                    EscrowStatus.REFUNDED,
                    EscrowStatus.DISPUTED
                )
                if (!isFinalizedEscrow) {
                    val resolvedMode = prevMeta.cashlessPaymentMode
                    val otpPlain = prevMeta.customerDeliveryOtpPlain.ifBlank {
                        matchingOrder.customerDeliveryOtpPlain.ifBlank { generateRandom4DigitOtp() }
                    }
                    val otpHash = prevMeta.deliveryOtpHash.ifBlank {
                        matchingOrder.deliveryOtpHash.ifBlank { sha256Hex("$orderId::$otpPlain") }
                    }
                    val delivNote = "Delivered — held in Shoppapp 1-Hour Escrow before release to Shoppapp account"
                    setOrderEscrowMeta(
                        orderId,
                        prevMeta.copy(
                            escrowStatus = EscrowStatus.DELIVERY_CONFIRMED,
                            cashlessState = CashlessEscrowState.IN_ESCROW_1HR_INSPECTION,
                            cashlessPaymentMode = resolvedMode,
                            escrowAmount = prevMeta.escrowAmount.takeIf { it > 0.0 } ?: matchingOrder.totalAmount,
                            deliveredAtMs = nowDelivMs,
                            otpVerifiedAtMs = prevMeta.otpVerifiedAtMs.takeIf { it > 0L } ?: nowDelivMs,
                            escrowExpiresAtMs = windowCap,
                            escrowReleaseAt = windowCap,
                            deliveryOtpHash = otpHash,
                            customerDeliveryOtpPlain = otpPlain
                        )
                    )
                    val resolvedSplits = resolvePartnerSplitsForOrder(matchingOrder)
                    val partnerNet = if (resolvedSplits.isNotEmpty()) {
                        resolvedSplits.sumOf { it.partnerNetAmount }
                    } else if (matchingOrder.partnerId.isNotBlank()) {
                        matchingOrder.partnerNetPayout.coerceAtLeast(0.0)
                    } else 0.0
                    val adminNet = (matchingOrder.totalAmount - partnerNet).coerceAtLeast(0.0)
                    val updatedEntry = (existingEntry ?: EscrowLedgerEntry(
                        id = "ESC-${orderId.removePrefix("ORD-")}-${UUID.randomUUID().toString().take(4).uppercase()}",
                        orderId = orderId,
                        customerId = matchingOrder.customerId,
                        customerPhone = matchingOrder.customerPhone,
                        partnerId = matchingOrder.partnerId,
                        partnerName = matchingOrder.partnerName.ifBlank { _storeProfile.value.storeName },
                        grossAmount = matchingOrder.totalAmount,
                        platformFeeAmount = adminNet,
                        vendorPayoutAmount = partnerNet,
                        paymentReference = matchingOrder.paymentReference.ifBlank { "CONV-$orderId" },
                        heldAt = nowDelivMs,
                        partnerSplits = resolvedSplits
                    )).copy(
                        paymentMode = resolvedMode.name,
                        cashlessState = CashlessEscrowState.IN_ESCROW_1HR_INSPECTION,
                        status = EscrowStatus.DELIVERY_CONFIRMED,
                        deliveredAt = nowDelivMs,
                        otpVerifiedAt = (existingEntry?.otpVerifiedAt?.takeIf { it > 0L }) ?: nowDelivMs,
                        releaseAfterAt = windowCap,
                        note = delivNote,
                        partnerSplits = existingEntry?.partnerSplits?.ifEmpty { resolvedSplits } ?: resolvedSplits
                    )
                    val nextLedger = listOf(updatedEntry) + _escrowLedger.value.filterNot { it.orderId == orderId }
                    _escrowLedger.value = nextLedger
                    persistEscrowLedger(nextLedger)
                    val updatedWallet = _userWallet.value.copy(
                        lockedEscrowNaira = nextLedger.filter {
                            it.status == EscrowStatus.HELD || it.status == EscrowStatus.DELIVERY_CONFIRMED
                        }.sumOf { it.grossAmount },
                        updatedAt = nowDelivMs
                    )
                    _userWallet.value = updatedWallet
                    persistUserWallet(updatedWallet)
                    if (!repository.supabaseSync.isPlaceholderConfig() && isOnline.value) {
                        repository.supabaseSync.upsertEscrowEntryToCloud(updatedEntry)
                        repository.supabaseSync.syncWalletStateToCloud(updatedWallet, null)
                    }
                }
            }
            repository.updateOrderStatus(orderId, status, note)
            val cName = matchingOrder?.customerName ?: "Customer"
            val pushTitle = when (status) {
                OrderStatus.CONFIRMED, OrderStatus.VERIFIED -> "Payment Confirmed ($orderId)"
                OrderStatus.OUT_FOR_DELIVERY -> "Out for Delivery ($orderId)"
                OrderStatus.DELIVERED -> "Delivered ($orderId)"
                OrderStatus.CANCELLED -> "Order Update ($orderId)"
                OrderStatus.PENDING_VERIFICATION -> "Receipt Submitted ($orderId)"
            }
            val pushBody = note.ifBlank {
                when (status) {
                    OrderStatus.CONFIRMED, OrderStatus.VERIFIED -> "Your payment was confirmed and your order is now processing."
                    OrderStatus.OUT_FOR_DELIVERY -> "Your Shoppapp order has been dispatched and is on the way!"
                    OrderStatus.DELIVERED -> "Your order has arrived. Enjoy your items and leave a review!"
                    OrderStatus.CANCELLED -> "Your order status changed to Cancelled."
                    OrderStatus.PENDING_VERIFICATION -> "Payment receipt submitted and awaiting verification."
                }
            }
            dispatchSupabasePushNotification(
                title = pushTitle,
                body = pushBody,
                category = "ORDER",
                referenceId = orderId,
                dedupKey = "order_${orderId}_${status.name}",
                targetCustomerId = matchingOrder?.customerId.orEmpty(),
                targetPhone = matchingOrder?.customerPhone.orEmpty(),
                targetEmail = matchingOrder?.customerEmail.orEmpty(),
                audience = "CUSTOMER"
            )
            if (status == OrderStatus.CONFIRMED || status == OrderStatus.VERIFIED) {
                creditPendingPartnerSharesForOrder(
                    orderId = orderId,
                    portalRef = note,
                    orderFallback = matchingOrder
                )
                voiceManager.speakText("Order Confirmation Alert! Order $orderId for customer $cName has been CONFIRMED and queued for processing.")
            } else if (status == OrderStatus.OUT_FOR_DELIVERY) {
                voiceManager.speakText("Dispatch Alert! Order $orderId for customer $cName is now out for delivery.")
            } else if (status == OrderStatus.DELIVERED) {
                voiceManager.speakText("Delivery Alert! Order $orderId has been delivered successfully.")
            }
        }
    }

    fun updateOrderDispatchRider(orderId: String, whatsapp: String) {
        viewModelScope.launch {
            repository.updateOrderDispatchRider(orderId, whatsapp)
        }
    }

    fun updateOrderReceiptDetails(
        orderId: String,
        receiptImageUrl: String,
        senderName: String,
        paymentReference: String,
        status: OrderStatus,
        note: String
    ) {
        viewModelScope.launch {
            repository.updateOrderReceiptDetails(orderId, receiptImageUrl, senderName, paymentReference, status, note)
        }
    }

    fun testSupabaseConnection(onResult: (String) -> Unit) {
        viewModelScope.launch {
            _isSupabaseBusy.value = true
            _cloudStatusMessage.value = "🔄 Testing Supabase host, API key & products/customers/orders tables..."
            val res = repository.supabaseSync.testConnection()
            val msg = if (res.isSuccess) {
                _isSupabaseConnected.value = true
                val cfg = repository.supabaseSync.getConfig()
                repository.supabaseSync.updateConfig(cfg.copy(isConnected = true))
                // Immediately run bidirectional product/customer/order & pre-order sync!
                val syncRes = repository.fetchAndSyncAllFromCloudDetailed()
                val queuedPreIds = _offlineQueue.value
                    .filter { it.type == OfflineActionType.PREORDER_SYNC }
                    .map { it.referenceId }
                    .toSet() + _preOrderRequests.value.map { it.id }.toSet()
                val preRes = syncPreOrdersWithCloudInternal(
                    preferLocalIds = queuedPreIds,
                    notifyOnNewRemote = isKnownAdminDevice()
                )
                syncSupabasePushNotificationsNow()
                if (preRes.isSuccess && _offlineQueue.value.any { it.type == OfflineActionType.PREORDER_SYNC }) {
                    val remaining = _offlineQueue.value.filterNot { it.type == OfflineActionType.PREORDER_SYNC }
                    _offlineQueue.value = remaining
                    persistOfflineQueue(remaining)
                }
                _isSupabaseBusy.value = false
                if (syncRes.isSuccess) {
                    val s = syncRes.getOrThrow()
                    _lastSyncTimestamp.value = System.currentTimeMillis()
                    if (s.errors.isEmpty()) {
                        "${res.getOrThrow()} Synced ${s.syncedProducts} products (${s.customCloudProducts} uploaded), ${s.syncedCustomers} customers, ${s.syncedOrders} orders & ${_preOrderRequests.value.size} pre-orders."
                    } else {
                        "⚠️ Connected, with warnings: ${s.errors.joinToString("; ")}"
                    }
                } else {
                    res.getOrThrow()
                }
            } else {
                _isSupabaseBusy.value = false
                _isSupabaseConnected.value = false
                val cfg = repository.supabaseSync.getConfig()
                repository.supabaseSync.updateConfig(cfg.copy(isConnected = false))
                "❌ ${res.exceptionOrNull()?.message ?: "Failed to connect to Supabase"}"
            }
            _cloudStatusMessage.value = msg
            if (res.isSuccess) {
                checkForAppUpdates(showPopupIfFound = true, onResult = null)
            }
            onResult(msg)
        }
    }

    fun getSavedCustomPortalUrl(): String {
        return com.example.util.WebPortalExporter.getSavedCustomPortalUrl(getApplication())
    }

    fun buildCustomerSyncLink(baseShareUrl: String? = null): String? {
        val cfg = repository.supabaseSync.getConfig()
        if (repository.supabaseSync.isPlaceholderConfig(cfg.url, cfg.anonKey)) return null
        val (verCode, verName) = getEffectiveLatestAppVersion()
        val encUrl = java.net.URLEncoder.encode(cfg.url, "UTF-8")
        val encKey = java.net.URLEncoder.encode(cfg.anonKey, "UTF-8")
        val encVer = java.net.URLEncoder.encode(verName, "UTF-8")
        val normalizedBase = baseShareUrl?.let { com.example.util.WebPortalExporter.normalizePortalUrl(it) }.orEmpty()
        return if (normalizedBase.isBlank()) {
            "depros://connect?sb_url=$encUrl&sb_key=$encKey&ver=$encVer&build=$verCode"
        } else {
            val baseWithRootSlash = if (!normalizedBase.contains("?") && normalizedBase.count { it == '/' } == 2) {
                "$normalizedBase/"
            } else {
                normalizedBase
            }
            val sep = if (baseWithRootSlash.contains("?")) "&" else "?"
            "${baseWithRootSlash}${sep}open_app=1&ver=$encVer&build=$verCode&sb_url=$encUrl&sb_key=$encKey"
        }
    }

    fun buildCatalogShareLink(
        baseShareUrl: String? = null,
        category: String? = _selectedCategory.value,
        query: String = _searchQuery.value
    ): String {
        val savedPortal = getSavedCustomPortalUrl()
        val resolvedBase = baseShareUrl
            ?.let { com.example.util.WebPortalExporter.normalizePortalUrl(it) }
            ?.takeIf { it.isNotBlank() }
            ?: savedPortal.ifBlank { com.example.util.WebPortalExporter.DEFAULT_LIVE_PORTAL_URL }
        val (verCode, verName) = getEffectiveLatestAppVersion()
        val encVer = java.net.URLEncoder.encode(verName, "UTF-8")
        val baseWithSync = buildCustomerSyncLink(resolvedBase) ?: run {
            val clean = if (!resolvedBase.contains("?") && resolvedBase.count { it == '/' } == 2) "$resolvedBase/" else resolvedBase
            val sep = if (clean.contains("?")) "&" else "?"
            "${clean}${sep}open_app=1&ver=$encVer&build=$verCode"
        }
        val extraParams = buildList {
            val cat = category?.trim().takeIf { !it.isNullOrBlank() && !it.equals("All", ignoreCase = true) }
            if (cat != null) {
                add("cat=${java.net.URLEncoder.encode(cat, "UTF-8")}")
            }
            val q = query.trim().takeIf { it.isNotBlank() }
            if (q != null) {
                add("q=${java.net.URLEncoder.encode(q, "UTF-8")}")
            }
        }
        return if (extraParams.isEmpty()) baseWithSync else "$baseWithSync&${extraParams.joinToString("&")}"
    }

    private fun nextPendingReceiptTimestamp(): Long {
        val prev = _pendingSharedReceipt.value?.receivedAtMillis ?: 0L
        return maxOf(System.currentTimeMillis(), prev + 1L)
    }

    fun handleIncomingSharedReceipt(
        context: Context,
        streamUris: List<Uri>,
        mimeTypeHint: String?,
        sharedText: String?,
        sharedSubject: String?,
        onFeedback: (String) -> Unit
    ) {
        viewModelScope.launch {
            val activeOverlay = com.example.util.MerchantPaymentOverlayManager.activeOverlay.value
            val fallbackMethodTitle = activeOverlay?.merchantTitle ?: "Merchant Bank"
            val ingested = withContext(Dispatchers.IO) {
                streamUris.firstNotNullOfOrNull { rawUri ->
                    SharedReceiptHelper.ingestReceiptUri(
                        context = context,
                        sourceUri = rawUri,
                        mimeTypeHint = mimeTypeHint,
                        extraText = sharedText.orEmpty(),
                        subject = sharedSubject.orEmpty(),
                        fallbackMethodTitle = fallbackMethodTitle
                    )
                }
            }
            val mergedText = listOfNotNull(
                sharedText?.takeIf { it.isNotBlank() },
                ingested?.extractedSummary?.takeIf { it.isNotBlank() }
            ).distinct().joinToString("\n")

            val parsedText = SharedReceiptHelper.parseReceiptShareText(
                rawText = mergedText,
                subject = sharedSubject.orEmpty()
            )
            var savedFileUri = ingested?.displayImageUri
            if (savedFileUri == null && (mergedText.isNotBlank() || parsedText.extractedReference.isNotBlank())) {
                val fallbackMethod = parsedText.detectedPaymentMethod?.title
                    ?: activeOverlay?.merchantTitle
                    ?: parsedText.sourceAppLabel.ifBlank { "Merchant Bank" }
                savedFileUri = withContext(Dispatchers.IO) {
                    SharedReceiptHelper.renderTextReceiptToImageFile(
                        context = context,
                        parsed = parsedText,
                        rawText = listOfNotNull(sharedSubject, mergedText).filter { it.isNotBlank() }.joinToString("\n"),
                        fallbackMethodTitle = fallbackMethod
                    )
                }
            }
            if (savedFileUri == null && parsedText.extractedReference.isBlank() && mergedText.isBlank()) {
                onFeedback("Could not read shared receipt from app. Try sharing again as Image, PDF, or Word.")
                return@launch
            }
            val pending = PendingSharedReceipt(
                receiptUri = savedFileUri?.toString().orEmpty(),
                detectedPaymentMethod = parsedText.detectedPaymentMethod,
                extractedReference = parsedText.extractedReference,
                extractedSender = parsedText.extractedSender,
                rawTextSummary = mergedText.trim(),
                sourceAppLabel = parsedText.sourceAppLabel.ifBlank {
                    ingested?.sourceFormat?.takeIf { it == "PDF" || it == "WORD" }?.let { "Merchant $it" }
                        ?: "OPay / Moniepoint"
                },
                receivedAtMillis = nextPendingReceiptTimestamp()
            )
            _pendingSharedReceipt.value = pending
            if (parsedText.detectedPaymentMethod != null || parsedText.extractedSender.isNotBlank()) {
                persistDeliveryInfoLocally(senderName = parsedText.extractedSender)
            }
            val isExplicitNonPaystack = parsedText.detectedPaymentMethod != null &&
                parsedText.detectedPaymentMethod != PaymentMethod.PAYSTACK
            if (isExplicitNonPaystack && _paystackCheckoutState.value.orderId.isNotBlank()) {
                dismissPaystackPendingState()
            }
            val activePaystackOrderId = if (isExplicitNonPaystack) "" else _paystackCheckoutState.value.orderId
            val methodTag = pending.detectedPaymentMethod?.title ?: pending.sourceAppLabel
            // Ensure persisted cart & checkout state survive Share -> Shoppapp process recreation / bank app switching
            reloadPersistedCartIfEmpty()
            updateCheckoutSnapshot { snap ->
                snap.copy(
                    stepName = "UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL",
                    paymentMethodName = pending.detectedPaymentMethod?.name ?: snap.paymentMethodName,
                    paymentReference = pending.extractedReference.ifBlank { snap.paymentReference },
                    senderName = pending.extractedSender.ifBlank { snap.senderName },
                    receiptUri = pending.receiptUri.ifBlank { snap.receiptUri },
                    pendingOrderId = snap.pendingOrderId.ifBlank { activePaystackOrderId }
                )
            }
            if (_cartItems.value.isEmpty() && activePaystackOrderId.isBlank() && _checkoutSnapshot.value.pendingOrderId.isBlank()) {
                withTimeoutOrNull(700L) {
                    _cartItems.first { it.isNotEmpty() }
                }
            }
            if (!isExplicitNonPaystack && activePaystackOrderId.isNotBlank() && savedFileUri != null && _cartItems.value.isEmpty()) {
                attachReceiptToPaystackOrder(
                    orderId = activePaystackOrderId,
                    receiptImageUrl = savedFileUri.toString(),
                    senderName = parsedText.extractedSender,
                    paymentReference = parsedText.extractedReference
                )
                navigateTo(AppScreen.CHECKOUT)
                onFeedback("✅ $methodTag receipt attached directly to Paystack Order $activePaystackOrderId!")
            } else if (_cartItems.value.isNotEmpty() || savedFileUri != null || pending.extractedReference.isNotBlank() || activePaystackOrderId.isNotBlank() || _checkoutSnapshot.value.pendingOrderId.isNotBlank()) {
                navigateTo(AppScreen.CHECKOUT)
                onFeedback("✅ $methodTag receipt automatically pasted into Checkout!")
            } else {
                onFeedback("✅ $methodTag receipt saved! Add item(s) & open Checkout — it attaches automatically.")
            }
        }
    }

    fun attachPickedOrDownloadedReceipt(
        context: Context,
        sourceUri: Uri,
        mimeTypeHint: String? = null,
        fallbackMethod: PaymentMethod? = null,
        extraText: String = "",
        onResult: ((Boolean, String) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val activeOverlay = com.example.util.MerchantPaymentOverlayManager.activeOverlay.value
            val fallbackTitle = fallbackMethod?.title ?: activeOverlay?.merchantTitle ?: "Merchant Receipt"
            val ingested = withContext(Dispatchers.IO) {
                SharedReceiptHelper.ingestReceiptUri(
                    context = context,
                    sourceUri = sourceUri,
                    mimeTypeHint = mimeTypeHint,
                    extraText = extraText,
                    subject = "$fallbackTitle Receipt",
                    fallbackMethodTitle = fallbackTitle
                )
            }
            if (ingested == null) {
                onResult?.invoke(false, "Could not read selected receipt file. Please choose an Image, PDF, or Word (.doc/.docx) receipt.")
                return@launch
            }
            val effectiveMethod = ingested.parsedText.detectedPaymentMethod ?: fallbackMethod
            val pending = PendingSharedReceipt(
                receiptUri = ingested.displayImageUri.toString(),
                detectedPaymentMethod = effectiveMethod,
                extractedReference = ingested.parsedText.extractedReference,
                extractedSender = ingested.parsedText.extractedSender,
                rawTextSummary = ingested.extractedSummary,
                sourceAppLabel = effectiveMethod?.title ?: ingested.parsedText.sourceAppLabel.ifBlank { fallbackTitle },
                receivedAtMillis = nextPendingReceiptTimestamp()
            )
            _pendingSharedReceipt.value = pending
            if (pending.extractedSender.isNotBlank()) {
                persistDeliveryInfoLocally(senderName = pending.extractedSender)
            }
            val isExplicitNonPaystack = effectiveMethod != null && effectiveMethod != PaymentMethod.PAYSTACK
            if (isExplicitNonPaystack && _paystackCheckoutState.value.orderId.isNotBlank()) {
                dismissPaystackPendingState()
            }
            val activePaystackOrderId = if (isExplicitNonPaystack) "" else _paystackCheckoutState.value.orderId
            if (!isExplicitNonPaystack && activePaystackOrderId.isNotBlank() && _cartItems.value.isEmpty()) {
                attachReceiptToPaystackOrder(
                    orderId = activePaystackOrderId,
                    receiptImageUrl = pending.receiptUri,
                    senderName = pending.extractedSender,
                    paymentReference = pending.extractedReference
                )
            }
            val fmtLabel = when (ingested.sourceFormat) {
                "PDF" -> "PDF"
                "WORD" -> "Word"
                else -> "Bank"
            }
            onResult?.invoke(
                true,
                "✅ ${pending.sourceAppLabel} $fmtLabel receipt automatically pasted into Checkout!"
            )
        }
    }

    fun generateAndAttachMerchantPortalReceipt(
        context: Context,
        format: String,
        paymentMethod: PaymentMethod,
        accountNumber: String,
        accountName: String,
        customerName: String,
        customerPhone: String,
        deliveryAddress: String,
        deliveryConditionTitle: String = "Standard Delivery",
        deliveryFeeAmount: Double = 0.0,
        payableAmount: Double,
        senderName: String,
        paymentReference: String,
        onResult: ((Boolean, String) -> Unit)? = null
    ) {
        val cleanFormat = format.trim().uppercase(Locale.US).let { if (it == "DOC" || it == "WORD") "WORD" else "PDF" }
        viewModelScope.launch {
            val profile = _storeProfile.value
            val currentItems = _cartItems.value
            val isPaystackPayment = paymentMethod == PaymentMethod.PAYSTACK
            if (!isPaystackPayment && _paystackCheckoutState.value.orderId.isNotBlank()) {
                dismissPaystackPendingState()
            }
            val activePaystackOrder = if (isPaystackPayment) {
                _paystackCheckoutState.value.orderId.takeIf { it.isNotBlank() }?.let { id ->
                    allOrders.value.find { it.orderId == id }
                }
            } else {
                null
            }
            val effectiveRef = paymentReference.trim().ifBlank {
                "REF-${System.currentTimeMillis().toString().takeLast(7)}"
            }
            val effectiveSender = senderName.trim().ifBlank {
                customerName.trim().ifBlank { _currentCustomer.value?.fullName ?: "Customer" }
            }
            val cleanCustomerName = customerName.trim().ifBlank { effectiveSender }
            val cleanPhone = customerPhone.trim().ifBlank { _currentCustomer.value?.phoneNumber ?: "" }
            val cleanAddress = deliveryAddress.trim().ifBlank { _currentCustomer.value?.deliveryAddress ?: "" }
            val formattedDeliveryAddress = if (cleanAddress.isNotBlank()) {
                "$cleanAddress [Delivery: $deliveryConditionTitle (₦${deliveryFeeAmount.toInt()})]"
            } else {
                "Standard Delivery [Delivery: $deliveryConditionTitle (₦${deliveryFeeAmount.toInt()})]"
            }
            val cleanAccount = "${paymentMethod.title}: $accountNumber (${accountName.ifBlank { profile.storeName }})"

            val builtSummary = if (currentItems.isNotEmpty()) {
                currentItems.joinToString(";\n") {
                    val unitFormatted = String.format(Locale.US, "%,.0f", it.unitPrice)
                    val lineFormatted = String.format(Locale.US, "%,.0f", it.unitPrice * it.quantity)
                    "${it.quantity}x ${it.product.title} (${it.selectedBrand}, ${it.selectedSize}, ${it.selectedColor.name}) @ ₦$unitFormatted each = ₦$lineFormatted"
                }
            } else {
                activePaystackOrder?.itemsSummary
                    ?: "Shoppapp Merchant Checkout Payment (${paymentMethod.title})"
            }

            val draftOrder = activePaystackOrder?.copy(
                paymentMethod = paymentMethod,
                paymentAccount = cleanAccount,
                paymentReference = effectiveRef,
                senderName = effectiveSender,
                totalAmount = if (payableAmount > 0.0) payableAmount else activePaystackOrder.totalAmount
            ) ?: Order(
                orderId = "RCP-${System.currentTimeMillis().toString().takeLast(7)}",
                customerId = _currentCustomer.value?.id ?: "GUEST",
                customerName = cleanCustomerName,
                customerEmail = _currentCustomer.value?.email ?: "",
                customerPhone = cleanPhone,
                deliveryAddress = formattedDeliveryAddress,
                itemsSummary = builtSummary,
                totalAmount = payableAmount,
                paymentMethod = paymentMethod,
                paymentAccount = cleanAccount,
                paymentReference = effectiveRef,
                senderName = effectiveSender,
                status = OrderStatus.PENDING_VERIFICATION,
                verificationNote = "Generated $cleanFormat Merchant Receipt ($effectiveRef)"
            )

            val asset = withContext(Dispatchers.IO) {
                val docBytes = generateReceiptDocumentBytes(draftOrder, cleanFormat, profile)
                if (docBytes.isEmpty()) return@withContext null
                val ext = if (cleanFormat == "WORD") "doc" else "pdf"
                val invoicesDir = java.io.File(context.cacheDir, "invoices").apply { mkdirs() }
                val safeId = draftOrder.orderId.replace(Regex("[^A-Za-z0-9._-]"), "_")
                val tempDocFile = java.io.File(invoicesDir, "${safeId}_portal_${System.currentTimeMillis()}.$ext")
                runCatching {
                    tempDocFile.writeBytes(docBytes)
                }.getOrNull() ?: return@withContext null

                val summaryText = """
                    ${paymentMethod.title} Merchant Payment Receipt ($cleanFormat Format)
                    Beneficiary: ${profile.storeName} ($accountNumber - $accountName)
                    Amount Paid: ₦${String.format(Locale.US, "%,.0f", draftOrder.totalAmount)}
                    Sender Name: $effectiveSender
                    Reference / Session ID: $effectiveRef
                    Order Ref: ${draftOrder.orderId}
                """.trimIndent()

                try {
                    SharedReceiptHelper.ingestReceiptUri(
                        context = context,
                        sourceUri = Uri.fromFile(tempDocFile),
                        mimeTypeHint = if (cleanFormat == "WORD") "application/msword" else "application/pdf",
                        extraText = summaryText,
                        subject = "${paymentMethod.title} $cleanFormat Payment Receipt",
                        fallbackMethodTitle = paymentMethod.title
                    )
                } finally {
                    runCatching { tempDocFile.delete() }
                }
            }

            if (asset == null) {
                onResult?.invoke(false, "Could not generate $cleanFormat merchant receipt. Please try again.")
                return@launch
            }

            recordForwardedReceiptToShoppapp(draftOrder, cleanFormat)

            val pending = PendingSharedReceipt(
                receiptUri = asset.displayImageUri.toString(),
                detectedPaymentMethod = paymentMethod,
                extractedReference = effectiveRef,
                extractedSender = effectiveSender,
                rawTextSummary = asset.extractedSummary,
                sourceAppLabel = "${paymentMethod.title} ($cleanFormat)",
                receivedAtMillis = nextPendingReceiptTimestamp()
            )
            _pendingSharedReceipt.value = pending
            persistDeliveryInfoLocally(senderName = effectiveSender)

            if (isPaystackPayment && activePaystackOrder != null && currentItems.isEmpty()) {
                attachReceiptToPaystackOrder(
                    orderId = activePaystackOrder.orderId,
                    receiptImageUrl = pending.receiptUri,
                    senderName = effectiveSender,
                    paymentReference = effectiveRef
                )
            } else if (_currentScreen.value != AppScreen.CHECKOUT) {
                navigateTo(AppScreen.CHECKOUT)
            }

            onResult?.invoke(
                true,
                "✅ ${paymentMethod.title} $cleanFormat invoice uploaded automatically to Checkout's receipt box!"
            )
        }
    }

    fun stageGeneratedOrderReceiptForCheckout(
        context: Context,
        order: Order,
        format: String,
        onResult: ((Boolean, String) -> Unit)? = null
    ) {
        val cleanFormat = format.trim().uppercase(Locale.US).let { if (it == "DOC" || it == "WORD") "WORD" else "PDF" }
        viewModelScope.launch {
            val profile = _storeProfile.value
            val asset = withContext(Dispatchers.IO) {
                val docBytes = generateReceiptDocumentBytes(order, cleanFormat, profile)
                if (docBytes.isEmpty()) return@withContext null
                val ext = if (cleanFormat == "WORD") "doc" else "pdf"
                val invoicesDir = java.io.File(context.cacheDir, "invoices").apply { mkdirs() }
                val safeId = order.orderId.replace(Regex("[^A-Za-z0-9._-]"), "_")
                val tempDocFile = java.io.File(invoicesDir, "${safeId}_stage_${System.currentTimeMillis()}.$ext")
                runCatching {
                    tempDocFile.writeBytes(docBytes)
                }.getOrNull() ?: return@withContext null

                val summaryText = """
                    ${order.paymentMethod.title} Payment Receipt ($cleanFormat Format)
                    Order ID: ${order.orderId}
                    Amount Paid: ₦${String.format(Locale.US, "%,.0f", order.totalAmount)}
                    Sender Name: ${order.senderName.ifBlank { order.customerName }}
                    Reference: ${order.paymentReference}
                """.trimIndent()

                try {
                    SharedReceiptHelper.ingestReceiptUri(
                        context = context,
                        sourceUri = Uri.fromFile(tempDocFile),
                        mimeTypeHint = if (cleanFormat == "WORD") "application/msword" else "application/pdf",
                        extraText = summaryText,
                        subject = "${profile.storeName} $cleanFormat Payment Receipt - ${order.orderId}",
                        fallbackMethodTitle = order.paymentMethod.title
                    )
                } finally {
                    runCatching { tempDocFile.delete() }
                }
            }
            if (asset == null) {
                onResult?.invoke(false, "Could not prepare $cleanFormat receipt for Checkout.")
                return@launch
            }
            val effectiveSender = order.senderName.ifBlank { order.customerName }
            _pendingSharedReceipt.value = PendingSharedReceipt(
                receiptUri = asset.displayImageUri.toString(),
                detectedPaymentMethod = order.paymentMethod,
                extractedReference = order.paymentReference,
                extractedSender = effectiveSender,
                rawTextSummary = asset.extractedSummary,
                sourceAppLabel = "${order.paymentMethod.title} ($cleanFormat)",
                receivedAtMillis = nextPendingReceiptTimestamp()
            )
            onResult?.invoke(true, "✅ $cleanFormat receipt pasted into Checkout's Upload Payment Receipt box!")
        }
    }

    fun checkClipboardForMerchantReceiptOnReturn(
        context: Context,
        forceCheck: Boolean = false,
        expectedMethod: PaymentMethod? = null,
        onResult: ((Boolean, String) -> Unit)? = null
    ) {
        val activeOverlay = com.example.util.MerchantPaymentOverlayManager.activeOverlay.value
        val activePaystackOrderId = _paystackCheckoutState.value.orderId
        val shouldScan = forceCheck ||
            activeOverlay != null ||
            _currentScreen.value == AppScreen.CHECKOUT ||
            activePaystackOrderId.isNotBlank()
        if (!shouldScan) return

        val fallbackMethod = expectedMethod
            ?: PaymentMethod.entries.firstOrNull { it.title.equals(activeOverlay?.merchantTitle, ignoreCase = true) }

        viewModelScope.launch {
            val capture = withContext(Dispatchers.IO) {
                SharedReceiptHelper.tryCaptureReceiptFromClipboard(
                    context = context,
                    defaultMethod = fallbackMethod,
                    hasActiveMerchantSession = activeOverlay != null || activePaystackOrderId.isNotBlank()
                )
            }
            if (capture == null) {
                if (forceCheck) {
                    onResult?.invoke(false, "No copied receipt image, PDF, Word doc, or transfer text found in clipboard yet.")
                }
                return@launch
            }
            if (!forceCheck && capture.fingerprint == lastCapturedClipboardFingerprint) {
                return@launch
            }
            lastCapturedClipboardFingerprint = capture.fingerprint
            val pending = capture.pendingReceipt.copy(receivedAtMillis = nextPendingReceiptTimestamp())
            _pendingSharedReceipt.value = pending
            if (pending.extractedSender.isNotBlank()) {
                persistDeliveryInfoLocally(senderName = pending.extractedSender)
            }
            val isExplicitNonPaystack = pending.detectedPaymentMethod != null &&
                pending.detectedPaymentMethod != PaymentMethod.PAYSTACK
            if (isExplicitNonPaystack && activePaystackOrderId.isNotBlank()) {
                dismissPaystackPendingState()
            }
            if (!isExplicitNonPaystack && activePaystackOrderId.isNotBlank() && pending.receiptUri.isNotBlank() && _cartItems.value.isEmpty()) {
                attachReceiptToPaystackOrder(
                    orderId = activePaystackOrderId,
                    receiptImageUrl = pending.receiptUri,
                    senderName = pending.extractedSender,
                    paymentReference = pending.extractedReference
                )
            }
            val methodTag = pending.detectedPaymentMethod?.title ?: pending.sourceAppLabel.ifBlank { "Merchant" }
            onResult?.invoke(true, "✅ $methodTag receipt automatically pasted into Checkout!")
        }
    }

    fun clearPendingSharedReceipt() {
        _pendingSharedReceipt.value = null
    }

    fun applyStoreSyncLinkOrCredentials(
        rawInput: String,
        optionalKey: String = "",
        onResult: ((Boolean, String) -> Unit)? = null
    ) {
        val trimmed = rawInput.trim()
        val extracted = SharedReceiptHelper.extractStoreSyncCredentials(trimmed)
        var parsedUrl = extracted?.supabaseUrl ?: ""
        var parsedKey = extracted?.supabaseKey?.takeIf { it.isNotBlank() } ?: optionalKey.trim()

        if (parsedUrl.isBlank() && optionalKey.isNotBlank()) {
            parsedUrl = trimmed
        }

        if (parsedUrl.isBlank() || parsedKey.isBlank()) {
            onResult?.invoke(false, "Please provide a valid Store Sync Link (or Project URL + Publishable Key).")
            return
        }

        updateSupabaseConfig(parsedUrl, parsedKey)
        viewModelScope.launch {
            _isSupabaseBusy.value = true
            val testRes = repository.supabaseSync.testConnection()
            if (testRes.isSuccess) {
                _isSupabaseConnected.value = true
                repository.supabaseSync.updateConfig(repository.supabaseSync.getConfig().copy(isConnected = true))
                val syncRes = repository.fetchAndSyncAllFromCloudDetailed()
                val queuedPreIds = _offlineQueue.value
                    .filter { it.type == OfflineActionType.PREORDER_SYNC }
                    .map { it.referenceId }
                    .toSet() + _preOrderRequests.value.map { it.id }.toSet()
                val preRes = syncPreOrdersWithCloudInternal(
                    preferLocalIds = queuedPreIds,
                    notifyOnNewRemote = true
                )
                if (preRes.isSuccess && _offlineQueue.value.any { it.type == OfflineActionType.PREORDER_SYNC }) {
                    val remaining = _offlineQueue.value.filterNot { it.type == OfflineActionType.PREORDER_SYNC }
                    _offlineQueue.value = remaining
                    persistOfflineQueue(remaining)
                }
                _isSupabaseBusy.value = false
                val msg = if (syncRes.isSuccess) {
                    val s = syncRes.getOrThrow()
                    "✅ Store Cloud Sync Linked! Pushed ${s.pushedLocalCustomers} signup(s), ${s.pushedLocalOrders} order(s) & ${_preOrderRequests.value.size} pre-order(s)."
                } else {
                    testRes.getOrThrow()
                }
                _cloudStatusMessage.value = msg
                checkForAppUpdates(showPopupIfFound = true, onResult = null)
                onResult?.invoke(true, msg)
            } else {
                _isSupabaseBusy.value = false
                val errMsg = "❌ ${testRes.exceptionOrNull()?.message ?: "Invalid Store Cloud Sync link"}"
                _cloudStatusMessage.value = errMsg
                onResult?.invoke(false, errMsg)
            }
        }
    }

    fun updateSupabaseConfig(url: String, anonKey: String): Pair<String, String> {
        val cleanU = if (url.isBlank()) "" else repository.supabaseSync.cleanUrl(url)
        val cleanK = repository.supabaseSync.sanitizeKey(anonKey)
        adminPrefs.edit()
            .putString("supabase_url", cleanU)
            .putString("supabase_anon_key", cleanK)
            .apply()
        com.example.util.EncryptedKeystoreVault.putSecret(getApplication(), "supabase_anon_key", cleanK)
        val newCfg = SupabaseConfig(url = cleanU, anonKey = cleanK, isConnected = false)
        repository.supabaseSync.updateConfig(newCfg)
        _supabaseConfigState.value = repository.supabaseSync.getConfig()
        _isSupabaseConnected.value = false
        _cloudStatusMessage.value = if (cleanU.isNotBlank()) "Credentials saved ($cleanU). Verifying..." else "Supabase credentials cleared."
        if (cleanU.isNotBlank() && cleanK.isNotBlank()) {
            startLiveCallSignalingIfConfigured()
        }
        return cleanU to cleanK
    }

    fun clearSupabaseConfig() {
        adminPrefs.edit().remove("supabase_url").remove("supabase_anon_key").apply()
        com.example.util.EncryptedKeystoreVault.removeSecret(getApplication(), "supabase_anon_key")
        repository.supabaseSync.updateConfig(SupabaseConfig())
        _supabaseConfigState.value = SupabaseConfig()
        _isSupabaseConnected.value = false
        _cloudStatusMessage.value = "Credentials cleared. Enter your Supabase Project URL & Publishable/Anon Key."
    }

    fun syncAllProductsToSupabase(onComplete: (Int) -> Unit) {
        syncAllProductsWithDetails { success, _, _ -> onComplete(success) }
    }

    fun syncAllProductsWithDetails(onComplete: (successCount: Int, totalCount: Int, errorMsg: String?) -> Unit) {
        viewModelScope.launch {
            _isSupabaseBusy.value = true
            _cloudStatusMessage.value = "🔄 Pulling cloud products & pushing inventory to Supabase..."
            // 1. Pull cloud products first so any items uploaded on previous installs are restored cleanly
            val pullRes = repository.fetchAndSyncAllFromCloudDetailed()
            val pullSummary = pullRes.getOrNull()

            val currentProducts = try {
                repository.allProducts.first()
            } catch (_: Exception) {
                allProducts.value
            }
            // 2. Upload any local gallery photos (content:// or file://) to Supabase storage before syncing
            val preparedProducts = repository.prepareProductsForCloudUpload(currentProducts)
            val storageErr = repository.lastStorageUploadError
            val result = repository.supabaseSync.syncProductsBatchToCloud(preparedProducts)
            _isSupabaseBusy.value = false
            _lastSyncTimestamp.value = System.currentTimeMillis()

            if (result.isSuccess) {
                val synced = result.getOrDefault(preparedProducts.size)
                _isSupabaseConnected.value = true
                val cfg = repository.supabaseSync.getConfig()
                repository.supabaseSync.updateConfig(cfg.copy(isConnected = true))
                val restoredCustom = pullSummary?.customCloudProducts ?: preparedProducts.count { !it.id.startsWith("prod-") }
                if (storageErr != null) {
                    val warn = "Synced $synced products, but a local photo failed Storage upload ($storageErr)."
                    _cloudStatusMessage.value = "⚠️ $warn"
                    onComplete(synced, preparedProducts.size, warn)
                } else {
                    _cloudStatusMessage.value = "✅ Synced $synced / ${preparedProducts.size} products ($restoredCustom uploaded/custom items active) with Supabase Cloud!"
                    onComplete(synced, preparedProducts.size, null)
                }
            } else {
                _isSupabaseConnected.value = false
                val err = result.exceptionOrNull()?.message ?: "Unknown sync error"
                _cloudStatusMessage.value = "❌ Sync Error: $err"
                onComplete(0, preparedProducts.size, err)
            }
        }
    }

    fun syncInventoryLocally(onComplete: (successCount: Int, totalCount: Int) -> Unit) {
        viewModelScope.launch {
            _isSupabaseBusy.value = true
            _cloudStatusMessage.value = "🔄 Seeding & syncing catalog inventory locally..."
            val count = repository.seedFull100ProductsCatalog()
            _isSupabaseBusy.value = false
            _isSupabaseConnected.value = false
            _cloudStatusMessage.value = "✅ Seeded $count products in local database (Supabase Cloud not linked yet)."
            onComplete(count, count)
        }
    }

    // =========================================================================
    // BUSINESS PARTNERSHIPS, MOU AGREEMENTS, ADMIN STAGING & FOLDER ANALYTICS
    // =========================================================================

    private fun loadPartnerOrganizations(): List<PartnerOrganization> {
        val raw = adminPrefs.getString("partner_organizations_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = obj.optString("id").trim()
                if (id.isBlank()) return@mapNotNull null
                PartnerOrganization(
                    id = id,
                    businessName = obj.optString("businessName"),
                    ownerName = obj.optString("ownerName"),
                    ownerPhone = obj.optString("ownerPhone"),
                    businessAddress = obj.optString("businessAddress"),
                    primaryCategory = obj.optString("primaryCategory", "Clothes"),
                    opayAccountNumber = obj.optString("opayAccountNumber"),
                    opayAccountName = obj.optString("opayAccountName"),
                    moniepointAccountNumber = obj.optString("moniepointAccountNumber"),
                    moniepointAccountName = obj.optString("moniepointAccountName"),
                    agreementDate = obj.optString("agreementDate"),
                    hostingDuration = obj.optString("hostingDuration", "6 Months"),
                    agreedQuantityPerPeriod = obj.optInt("agreedQuantityPerPeriod", 20),
                    periodUnit = try {
                        HostingPeriodUnit.valueOf(obj.optString("periodUnit", HostingPeriodUnit.PER_MONTH.name))
                    } catch (_: Exception) { HostingPeriodUnit.PER_MONTH },
                    monthlyHostingPayment = obj.optDouble("monthlyHostingPayment", 15000.0),
                    stipulatedCommissionPercent = obj.optDouble("stipulatedCommissionPercent", 10.0),
                    partnerSignatureName = obj.optString("partnerSignatureName"),
                    partnerSignatureStrokes = obj.optString("partnerSignatureStrokes"),
                    adminCounterSignatureName = obj.optString("adminCounterSignatureName"),
                    adminCounterSignatureStrokes = obj.optString("adminCounterSignatureStrokes"),
                    adminSignedAt = obj.optLong("adminSignedAt", 0L),
                    status = try {
                        PartnerAgreementStatus.valueOf(obj.optString("status", PartnerAgreementStatus.PENDING_FINALIZATION.name))
                    } catch (_: Exception) { PartnerAgreementStatus.PENDING_FINALIZATION },
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    isCatalogLocked = obj.optBoolean("isCatalogLocked", false),
                    catalogLockedAt = obj.optLong("catalogLockedAt", 0L),
                    hostingContractStartAt = obj.optLong("hostingContractStartAt", 0L),
                    hostingContractEndAt = obj.optLong("hostingContractEndAt", 0L),
                    lastHostingBillingAt = obj.optLong("lastHostingBillingAt", 0L),
                    nextHostingBillingDueAt = obj.optLong("nextHostingBillingDueAt", 0L),
                    hostingCyclesBilled = obj.optInt("hostingCyclesBilled", 0),
                    totalHostingFeesAutoDeducted = obj.optDouble("totalHostingFeesAutoDeducted", 0.0),
                    totalAutoDeducted247Share = obj.optDouble("totalAutoDeducted247Share", 0.0),
                    totalAutoPartnerNetDeposited = obj.optDouble("totalAutoPartnerNetDeposited", 0.0),
                    totalAccruedOfflinePenalty = obj.optDouble("totalAccruedOfflinePenalty", 0.0),
                    paystackSubaccountCode = obj.optString("paystackSubaccountCode", ""),
                    paystackRecipientCode = obj.optString("paystackRecipientCode", ""),
                    paystackBankCode = obj.optString("paystackBankCode", ""),
                    paystackAccountNumber = obj.optString("paystackAccountNumber", ""),
                    paystackAccountName = obj.optString("paystackAccountName", ""),
                    pendingHostingFeeBalance = obj.optDouble("pendingHostingFeeBalance", 0.0),
                    autoDeductHostingFromPaystackSplit = obj.optBoolean("autoDeductHostingFromPaystackSplit", true),
                    nextOfKinName = obj.optString("nextOfKinName", ""),
                    nextOfKinGender = obj.optString("nextOfKinGender", ""),
                    nextOfKinPhone = obj.optString("nextOfKinPhone", ""),
                    customerId = obj.optString("customerId", ""),
                    selectedCategories = run {
                        val catArr = obj.optJSONArray("selectedCategories")
                        if (catArr != null && catArr.length() > 0) {
                            (0 until catArr.length()).mapNotNull { idx ->
                                catArr.optString(idx).trim().takeIf { s -> s.isNotBlank() }
                            }
                        } else {
                            obj.optString("primaryCategory", "Clothes")
                                .split(",")
                                .map { s -> s.trim() }
                                .filter { s -> s.isNotBlank() }
                        }
                    },
                    sampleProductName = obj.optString("sampleProductName", ""),
                    sampleProductImageUrl = obj.optString("sampleProductImageUrl", ""),
                    partnerIdentifierLabel = obj.optString("partnerIdentifierLabel", ""),
                    partnerIdentifierIcon = obj.optString("partnerIdentifierIcon", "🏷️"),
                    bargainAgreed = obj.optBoolean("bargainAgreed", true),
                    promoAgreed = obj.optBoolean("promoAgreed", true),
                    loyaltyAgreed = obj.optBoolean("loyaltyAgreed", false),
                    isBusinessAccountVerified = obj.optBoolean("isBusinessAccountVerified", false),
                    verifiedBusinessBankName = obj.optString("verifiedBusinessBankName", ""),
                    mouTermsAccepted = obj.optBoolean("mouTermsAccepted", true)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistPartnerOrganizations(list: List<PartnerOrganization>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("businessName", p.businessName)
                put("ownerName", p.ownerName)
                put("ownerPhone", p.ownerPhone)
                put("businessAddress", p.businessAddress)
                put("primaryCategory", p.primaryCategory)
                put("opayAccountNumber", p.opayAccountNumber)
                put("opayAccountName", p.opayAccountName)
                put("moniepointAccountNumber", p.moniepointAccountNumber)
                put("moniepointAccountName", p.moniepointAccountName)
                put("agreementDate", p.agreementDate)
                put("hostingDuration", p.hostingDuration)
                put("agreedQuantityPerPeriod", p.agreedQuantityPerPeriod)
                put("periodUnit", p.periodUnit.name)
                put("monthlyHostingPayment", p.monthlyHostingPayment)
                put("stipulatedCommissionPercent", p.stipulatedCommissionPercent)
                put("partnerSignatureName", p.partnerSignatureName)
                put("partnerSignatureStrokes", p.partnerSignatureStrokes)
                put("adminCounterSignatureName", p.adminCounterSignatureName)
                put("adminCounterSignatureStrokes", p.adminCounterSignatureStrokes)
                put("adminSignedAt", p.adminSignedAt)
                put("status", p.status.name)
                put("createdAt", p.createdAt)
                put("isCatalogLocked", p.isCatalogLocked)
                put("catalogLockedAt", p.catalogLockedAt)
                put("hostingContractStartAt", p.hostingContractStartAt)
                put("hostingContractEndAt", p.hostingContractEndAt)
                put("lastHostingBillingAt", p.lastHostingBillingAt)
                put("nextHostingBillingDueAt", p.nextHostingBillingDueAt)
                put("hostingCyclesBilled", p.hostingCyclesBilled)
                put("totalHostingFeesAutoDeducted", p.totalHostingFeesAutoDeducted)
                put("totalAutoDeducted247Share", p.totalAutoDeducted247Share)
                put("totalAutoPartnerNetDeposited", p.totalAutoPartnerNetDeposited)
                put("totalAccruedOfflinePenalty", p.totalAccruedOfflinePenalty)
                put("paystackSubaccountCode", p.paystackSubaccountCode)
                put("paystackBankCode", p.paystackBankCode)
                put("paystackAccountNumber", p.paystackAccountNumber)
                put("paystackAccountName", p.paystackAccountName)
                put("pendingHostingFeeBalance", p.pendingHostingFeeBalance)
                put("autoDeductHostingFromPaystackSplit", p.autoDeductHostingFromPaystackSplit)
                put("nextOfKinName", p.nextOfKinName)
                put("nextOfKinGender", p.nextOfKinGender)
                put("nextOfKinPhone", p.nextOfKinPhone)
                put("customerId", p.customerId)
                put("selectedCategories", JSONArray().apply {
                    p.selectedCategories.ifEmpty { listOf(p.primaryCategory) }.forEach { put(it) }
                })
                put("sampleProductName", p.sampleProductName)
                put("sampleProductImageUrl", p.sampleProductImageUrl)
                put("partnerIdentifierLabel", p.partnerIdentifierLabel)
                put("partnerIdentifierIcon", p.partnerIdentifierIcon)
                put("bargainAgreed", p.bargainAgreed)
                put("promoAgreed", p.promoAgreed)
                put("loyaltyAgreed", p.loyaltyAgreed)
                put("isBusinessAccountVerified", p.isBusinessAccountVerified)
                put("verifiedBusinessBankName", p.verifiedBusinessBankName)
                put("mouTermsAccepted", p.mouTermsAccepted)
            })
        }
        adminPrefs.edit().putString("partner_organizations_json", arr.toString()).apply()
    }

    private fun loadPartnerSubmissions(): List<PartnerProductSubmission> {
        val raw = adminPrefs.getString("partner_submissions_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = obj.optString("id").trim()
                if (id.isBlank()) return@mapNotNull null
                val colorsStr = obj.optString("colorsStr", "")
                val colors = colorsStr.split(";").mapNotNull { token ->
                    val parts = token.split("|")
                    if (parts.size >= 2 && parts[0].isNotBlank()) ProductColor(parts[0], parts[1]) else null
                }.ifEmpty { listOf(ProductColor("Midnight Black", "#111827")) }
                PartnerProductSubmission(
                    id = id,
                    partnerId = obj.optString("partnerId"),
                    partnerName = obj.optString("partnerName"),
                    category = obj.optString("category", "Clothes"),
                    productName = obj.optString("productName"),
                    brand = obj.optString("brand"),
                    quantity = obj.optInt("quantity", 1),
                    sizesCsv = obj.optString("sizesCsv", "Standard"),
                    colors = colors,
                    sellingPrice = obj.optDouble("sellingPrice", 0.0),
                    promoDiscountPercent = obj.optInt("promoDiscountPercent", 0),
                    commissionPercent = obj.optDouble("commissionPercent", 10.0),
                    imageUrl = obj.optString("imageUrl"),
                    description = obj.optString("description"),
                    batchNumber = obj.optString("batchNumber"),
                    status = try {
                        PartnerSubmissionStatus.valueOf(obj.optString("status", PartnerSubmissionStatus.PENDING_ADMIN_VERIFICATION.name))
                    } catch (_: Exception) { PartnerSubmissionStatus.PENDING_ADMIN_VERIFICATION },
                    publishedProductId = obj.optString("publishedProductId"),
                    adminNote = obj.optString("adminNote"),
                    submittedAt = obj.optLong("submittedAt", System.currentTimeMillis()),
                    verifiedAt = obj.optLong("verifiedAt", 0L),
                    uploadedToCloudAt = obj.optLong("uploadedToCloudAt", 0L),
                    partnerIdentifierLabel = obj.optString("partnerIdentifierLabel", ""),
                    partnerIdentifierIcon = obj.optString("partnerIdentifierIcon", "🏷️"),
                    partnerProductId = obj.optString("partnerProductId", "PRT-${id.takeLast(6)}").ifBlank { "PRT-${id.takeLast(6)}" },
                    isBargainActive = obj.optBoolean("isBargainActive", false),
                    isPromoActive = obj.optBoolean("isPromoActive", false),
                    isLoyaltyActive = obj.optBoolean("isLoyaltyActive", false),
                    expiryMonthsRemaining = obj.optInt("expiryMonthsRemaining", 12),
                    sourcingOrigin = ProductSourcingOrigin.fromRaw(obj.optString("sourcingOrigin", "LOCAL_SOURCED"))
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistPartnerSubmissions(list: List<PartnerProductSubmission>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("partnerId", s.partnerId)
                put("partnerName", s.partnerName)
                put("category", s.category)
                put("productName", s.productName)
                put("brand", s.brand)
                put("quantity", s.quantity)
                put("sizesCsv", s.sizesCsv)
                put("colorsStr", s.colors.joinToString(";") { "${it.name}|${it.hex}" })
                put("sellingPrice", s.sellingPrice)
                put("promoDiscountPercent", s.promoDiscountPercent)
                put("commissionPercent", s.commissionPercent)
                put("imageUrl", s.imageUrl)
                put("description", s.description)
                put("batchNumber", s.batchNumber)
                put("status", s.status.name)
                put("publishedProductId", s.publishedProductId)
                put("adminNote", s.adminNote)
                put("submittedAt", s.submittedAt)
                put("verifiedAt", s.verifiedAt)
                put("uploadedToCloudAt", s.uploadedToCloudAt)
                put("partnerIdentifierLabel", s.partnerIdentifierLabel)
                put("partnerIdentifierIcon", s.partnerIdentifierIcon)
                put("partnerProductId", s.partnerProductId)
                put("isBargainActive", s.isBargainActive)
                put("isPromoActive", s.isPromoActive)
                put("isLoyaltyActive", s.isLoyaltyActive)
                put("expiryMonthsRemaining", s.expiryMonthsRemaining)
                put("sourcingOrigin", s.sourcingOrigin.name)
            })
        }
        adminPrefs.edit().putString("partner_submissions_json", arr.toString()).apply()
    }

    private fun loadPartnerTransactions(): List<PartnerFolderTransaction> {
        val raw = adminPrefs.getString("partner_transactions_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = obj.optString("id").trim()
                if (id.isBlank()) return@mapNotNull null
                PartnerFolderTransaction(
                    id = id,
                    partnerId = obj.optString("partnerId"),
                    partnerName = obj.optString("partnerName"),
                    type = try {
                        PartnerTransactionType.valueOf(obj.optString("type", PartnerTransactionType.PRODUCT_UPLOADED_TO_ADMIN.name))
                    } catch (_: Exception) { PartnerTransactionType.PRODUCT_UPLOADED_TO_ADMIN },
                    productId = obj.optString("productId"),
                    productName = obj.optString("productName"),
                    category = obj.optString("category"),
                    batchNumber = obj.optString("batchNumber"),
                    quantity = obj.optInt("quantity", 0),
                    grossAmount = obj.optDouble("grossAmount", 0.0),
                    commissionPercent = obj.optDouble("commissionPercent", 0.0),
                    commissionProfitAmount = obj.optDouble("commissionProfitAmount", 0.0),
                    partnerNetAmount = obj.optDouble("partnerNetAmount", 0.0),
                    orderId = obj.optString("orderId"),
                    customerName = obj.optString("customerName"),
                    customerPhone = obj.optString("customerPhone"),
                    paymentMethod = obj.optString("paymentMethod"),
                    paymentAccount = obj.optString("paymentAccount"),
                    paymentReference = obj.optString("paymentReference"),
                    receiptImageUrl = obj.optString("receiptImageUrl"),
                    alertSentToAdmin = obj.optBoolean("alertSentToAdmin", false),
                    alertSentToPartner = obj.optBoolean("alertSentToPartner", false),
                    timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                    note = obj.optString("note")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistPartnerTransactions(list: List<PartnerFolderTransaction>) {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("partnerId", t.partnerId)
                put("partnerName", t.partnerName)
                put("type", t.type.name)
                put("productId", t.productId)
                put("productName", t.productName)
                put("category", t.category)
                put("batchNumber", t.batchNumber)
                put("quantity", t.quantity)
                put("grossAmount", t.grossAmount)
                put("commissionPercent", t.commissionPercent)
                put("commissionProfitAmount", t.commissionProfitAmount)
                put("partnerNetAmount", t.partnerNetAmount)
                put("orderId", t.orderId)
                put("customerName", t.customerName)
                put("customerPhone", t.customerPhone)
                put("paymentMethod", t.paymentMethod)
                put("paymentAccount", t.paymentAccount)
                put("paymentReference", t.paymentReference)
                put("receiptImageUrl", t.receiptImageUrl)
                put("alertSentToAdmin", t.alertSentToAdmin)
                put("alertSentToPartner", t.alertSentToPartner)
                put("timestamp", t.timestamp)
                put("note", t.note)
            })
        }
        adminPrefs.edit().putString("partner_transactions_json", arr.toString()).apply()
    }

    private val _partnerOrganizations = MutableStateFlow(loadPartnerOrganizations())
    val partnerOrganizations: StateFlow<List<PartnerOrganization>> = _partnerOrganizations.asStateFlow()

    private val _partnerSubmissions = MutableStateFlow(loadPartnerSubmissions())
    val partnerSubmissions: StateFlow<List<PartnerProductSubmission>> = _partnerSubmissions.asStateFlow()

    private val _partnerTransactions = MutableStateFlow(loadPartnerTransactions())
    val partnerTransactions: StateFlow<List<PartnerFolderTransaction>> = _partnerTransactions.asStateFlow()

    private val _latestPartnerPaymentAlert = MutableStateFlow<PartnerFolderTransaction?>(null)
    val latestPartnerPaymentAlert: StateFlow<PartnerFolderTransaction?> = _latestPartnerPaymentAlert.asStateFlow()

    val lockedPartnerIds: StateFlow<Set<String>> = _partnerOrganizations
        .map { orgs ->
            orgs.filter {
                it.isCatalogLocked ||
                    it.status == PartnerAgreementStatus.SUSPENDED ||
                    it.status == PartnerAgreementStatus.TERMINATED
            }.map { it.id }.toSet()
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    fun isProductCatalogLocked(product: Product): Boolean {
        if (product.isCatalogLocked) return true
        if (product.partnerId.isBlank()) return false
        val org = _partnerOrganizations.value.find { it.id == product.partnerId } ?: return false
        return org.isCatalogLocked ||
            org.status == PartnerAgreementStatus.SUSPENDED ||
            org.status == PartnerAgreementStatus.TERMINATED
    }

    companion object {
        const val THIRTY_DAYS_MS: Long = 30L * 86_400_000L
        const val ORDER_MODIFICATION_WINDOW_MS: Long = 60L * 60L * 1000L
        const val FAILED_NETWORK_CURE_WINDOW_MS: Long = 60L * 60L * 1000L
        const val ONE_HOUR_INSPECTION_ESCROW_MS: Long = 60L * 60L * 1000L
        const val ONE_TIME_VIRTUAL_ACCOUNT_MS: Long = 30L * 60L * 1000L
        const val POD_INSPECTION_ESCROW_WINDOW_MS: Long = ONE_HOUR_INSPECTION_ESCROW_MS
        const val PREPAID_ESCROW_WINDOW_MS: Long = ONE_HOUR_INSPECTION_ESCROW_MS
        const val MAX_CATALOG_CAPACITY: Int = 5_000

        fun isPaymentOnDeliveryOrder(paymentMethod: PaymentMethod): Boolean =
            paymentMethod == PaymentMethod.CASH_ON_DELIVERY

        fun escrowHoldWindowMsFor(paymentMethod: PaymentMethod): Long = ONE_HOUR_INSPECTION_ESCROW_MS

        fun isWithinFailedNetworkCureWindow(
            order: Order,
            nowMs: Long = System.currentTimeMillis()
        ): Boolean {
            if (order.createdAt <= 0L) return true
            val elapsed = (nowMs - order.createdAt).coerceAtLeast(0L)
            return elapsed <= FAILED_NETWORK_CURE_WINDOW_MS
        }

        fun remainingOneHourInspectionMs(
            order: Order,
            nowMs: Long = System.currentTimeMillis()
        ): Long {
            val isInspectionActive = order.cashlessState == CashlessEscrowState.IN_ESCROW_1HR_INSPECTION ||
                (order.status == OrderStatus.DELIVERED && order.escrowStatus == EscrowStatus.HELD && !order.disputeFlag)
            if (!isInspectionActive || order.disputeFlag || order.status == OrderStatus.CANCELLED) return 0L
            val expiry = order.escrowExpiresAtMs.takeIf { it > 0L } ?: order.escrowReleaseAt
            if (expiry <= 0L) return 0L
            return (expiry - nowMs).coerceAtLeast(0L)
        }

        fun remainingPodEscrowInspectionMs(
            order: Order,
            nowMs: Long = System.currentTimeMillis()
        ): Long = remainingOneHourInspectionMs(order, nowMs)

        fun remainingOrderModificationWindowMs(
            order: Order,
            nowMs: Long = System.currentTimeMillis()
        ): Long {
            if (order.status == OrderStatus.OUT_FOR_DELIVERY ||
                order.status == OrderStatus.DELIVERED ||
                order.status == OrderStatus.CANCELLED
            ) {
                return 0L
            }
            val deadline = order.createdAt + ORDER_MODIFICATION_WINDOW_MS
            return (deadline - nowMs).coerceAtLeast(0L)
        }

        fun isPayOnArrivalOrder(order: Order): Boolean =
            order.paymentMethod == PaymentMethod.CASH_ON_DELIVERY ||
                order.cashlessPaymentMode.isDoorstep

        fun canModifyOrCancelOrderWithinOneHour(
            order: Order,
            nowMs: Long = System.currentTimeMillis()
        ): Boolean = remainingOrderModificationWindowMs(order, nowMs) > 0L

        fun canSubstituteOrderWithinOneHour(
            order: Order,
            nowMs: Long = System.currentTimeMillis()
        ): Boolean = canModifyOrCancelOrderWithinOneHour(order, nowMs) &&
            isPayOnArrivalOrder(order) &&
            !order.isCreditAlertConfirmed

        fun parseHostingDurationDays(duration: String): Long {
            val clean = duration.trim().lowercase()
            val num = Regex("""(\d+)""").find(clean)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 6L
            return when {
                clean.contains("year") -> num.coerceAtLeast(1L) * 360L
                clean.contains("week") -> num.coerceAtLeast(1L) * 7L
                clean.contains("day") -> num.coerceAtLeast(1L)
                else -> num.coerceAtLeast(1L) * 30L
            }
        }
    }

    fun dismissPartnerPaymentAlert() {
        _latestPartnerPaymentAlert.value = null
    }

    // Customer Partnership Interest Requests & Accepted Draft Pre-Fill
    private fun loadPartnershipInterestRequests(): List<PartnershipInterestRequest> {
        val raw = adminPrefs.getString("partnership_interest_requests_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = obj.optString("id").trim()
                if (id.isBlank()) return@mapNotNull null
                val catsArr = obj.optJSONArray("productCategories")
                val cats = if (catsArr != null) {
                    (0 until catsArr.length()).mapNotNull { cIdx ->
                        catsArr.optString(cIdx).trim().takeIf { it.isNotBlank() }
                    }
                } else {
                    obj.optString("productCategoriesCsv", "").split(",").map { it.trim() }.filter { it.isNotBlank() }
                }
                PartnershipInterestRequest(
                    id = id,
                    customerId = obj.optString("customerId", ""),
                    customerName = obj.optString("customerName", ""),
                    customerPhone = obj.optString("customerPhone", ""),
                    customerEmail = obj.optString("customerEmail", ""),
                    businessName = obj.optString("businessName", ""),
                    officeAddress = obj.optString("officeAddress", ""),
                    productCategories = cats,
                    note = obj.optString("note", ""),
                    status = try {
                        PartnershipInterestStatus.valueOf(obj.optString("status", PartnershipInterestStatus.PENDING.name))
                    } catch (_: Exception) { PartnershipInterestStatus.PENDING },
                    adminReply = obj.optString("adminReply", ""),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistPartnershipInterestRequests(list: List<PartnershipInterestRequest>) {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("customerId", r.customerId)
                put("customerName", r.customerName)
                put("customerPhone", r.customerPhone)
                put("customerEmail", r.customerEmail)
                put("businessName", r.businessName)
                put("officeAddress", r.officeAddress)
                put("productCategories", JSONArray().apply { r.productCategories.forEach { put(it) } })
                put("note", r.note)
                put("status", r.status.name)
                put("adminReply", r.adminReply)
                put("createdAt", r.createdAt)
                put("updatedAt", r.updatedAt)
            })
        }
        adminPrefs.edit().putString("partnership_interest_requests_json", arr.toString()).apply()
    }

    private val _partnershipInterestRequests = MutableStateFlow(loadPartnershipInterestRequests())
    val partnershipInterestRequests: StateFlow<List<PartnershipInterestRequest>> = _partnershipInterestRequests.asStateFlow()

    private val _pendingPartnershipDraft = MutableStateFlow<PartnershipInterestRequest?>(null)
    val pendingPartnershipDraft: StateFlow<PartnershipInterestRequest?> = _pendingPartnershipDraft.asStateFlow()

    private fun loadPartnershipChatMessages(): List<PartnershipChatMessage> {
        val raw = adminPrefs.getString("partnership_chat_messages_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val text = obj.optString("text", "").trim()
                if (text.isBlank()) return@mapNotNull null
                PartnershipChatMessage(
                    id = obj.optString("id", "PMSG-${UUID.randomUUID().toString().take(8).uppercase()}"),
                    threadKey = obj.optString("threadKey", "global"),
                    partnerId = obj.optString("partnerId", ""),
                    customerId = obj.optString("customerId", ""),
                    customerPhone = obj.optString("customerPhone", ""),
                    senderName = obj.optString("senderName", ""),
                    senderRole = obj.optString("senderRole", "PARTNER"),
                    text = text,
                    timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                )
            }.sortedBy { it.timestamp }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistPartnershipChatMessages(list: List<PartnershipChatMessage>) {
        val trimmed = list.distinctBy { it.id }.sortedBy { it.timestamp }.takeLast(300)
        val arr = JSONArray()
        trimmed.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("threadKey", m.threadKey)
                    put("partnerId", m.partnerId)
                    put("customerId", m.customerId)
                    put("customerPhone", m.customerPhone)
                    put("senderName", m.senderName)
                    put("senderRole", m.senderRole)
                    put("text", m.text)
                    put("timestamp", m.timestamp)
                }
            )
        }
        adminPrefs.edit().putString("partnership_chat_messages_json", arr.toString()).apply()
    }

    private val _partnershipChatMessages = MutableStateFlow(loadPartnershipChatMessages())
    val partnershipChatMessages: StateFlow<List<PartnershipChatMessage>> = _partnershipChatMessages.asStateFlow()

    fun sendPartnershipChatMessage(
        threadKey: String,
        partnerId: String = "",
        customerId: String = "",
        customerPhone: String = "",
        senderName: String = "",
        senderRole: String = "PARTNER",
        text: String,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        val cleanText = text.trim()
        if (cleanText.isBlank()) {
            onComplete?.invoke(false, "Please type a message.")
            return
        }
        val cleanRole = if (senderRole.equals("ADMIN", ignoreCase = true)) "ADMIN" else "PARTNER"
        val resolvedSender = senderName.trim().ifBlank {
            if (cleanRole == "ADMIN") "Shoppapp Admin"
            else _currentCustomer.value?.fullName?.takeIf { it.isNotBlank() } ?: "Partner"
        }
        val msg = PartnershipChatMessage(
            threadKey = threadKey.ifBlank { "global" },
            partnerId = partnerId.trim(),
            customerId = customerId.trim(),
            customerPhone = customerPhone.trim(),
            senderName = resolvedSender,
            senderRole = cleanRole,
            text = cleanText,
            timestamp = System.currentTimeMillis()
        )
        val updated = (_partnershipChatMessages.value + msg).distinctBy { it.id }.sortedBy { it.timestamp }.takeLast(300)
        _partnershipChatMessages.value = updated
        persistPartnershipChatMessages(updated)

        startLiveCallSignalingIfConfigured()
        liveCallClient.sendSignal(
            "PARTNERSHIP_CHAT",
            "global_partnerships",
            JSONObject().apply {
                put("id", msg.id)
                put("threadKey", msg.threadKey)
                put("partnerId", msg.partnerId)
                put("customerId", msg.customerId)
                put("customerPhone", msg.customerPhone)
                put("senderName", msg.senderName)
                put("senderRole", msg.senderRole)
                put("text", msg.text)
                put("timestamp", msg.timestamp)
            }
        )
        onComplete?.invoke(true, "Message sent and recorded in partnership history.")
    }

    fun notifyPartnershipInterestClicked() {
        val cust = _currentCustomer.value
        val name = cust?.fullName?.takeIf { it.isNotBlank() } ?: _savedDeliveryInfo.value.fullName.ifBlank { "Customer" }
        startLiveCallSignalingIfConfigured()
        liveCallClient.sendSignal(
            "PARTNERSHIP_INTEREST",
            "global_partnerships",
            JSONObject().apply {
                put("event", "INTEREST_CLICKED")
                put("customerId", cust?.id.orEmpty())
                put("customerName", name)
                put("customerPhone", cust?.phoneNumber.orEmpty())
            }
        )
        if (isKnownAdminDevice() || _isAdminUnlocked.value) {
            ShopNotificationHelper.notifyAdminPartnershipInterest(
                context = getApplication(),
                customerName = name,
                businessName = name,
                categories = emptyList()
            )
        }
    }

    fun submitPartnershipInterestRequest(
        customerName: String,
        customerPhone: String,
        customerEmail: String,
        businessName: String,
        officeAddress: String,
        productCategories: List<String>,
        note: String = "",
        onComplete: (Boolean, String) -> Unit
    ) {
        val cleanName = customerName.trim()
        val cleanPhone = customerPhone.trim()
        val cleanAddress = officeAddress.trim()
        val cleanCats = productCategories.map { it.trim() }.filter { it.isNotBlank() }
        if (cleanName.isBlank() || cleanPhone.isBlank() || cleanAddress.isBlank() || cleanCats.isEmpty()) {
            onComplete(false, "Please complete your name, phone number, office address, and at least one product category.")
            return
        }
        val cust = _currentCustomer.value
        val now = System.currentTimeMillis()
        val req = PartnershipInterestRequest(
            customerId = cust?.id.orEmpty(),
            customerName = cleanName,
            customerPhone = cleanPhone,
            customerEmail = customerEmail.trim().ifBlank { cust?.email.orEmpty() },
            businessName = businessName.trim().ifBlank { cleanName },
            officeAddress = cleanAddress,
            productCategories = cleanCats,
            note = note.trim(),
            status = PartnershipInterestStatus.PENDING,
            adminReply = "",
            createdAt = now,
            updatedAt = now
        )
        val updated = listOf(req) + _partnershipInterestRequests.value
        _partnershipInterestRequests.value = updated
        persistPartnershipInterestRequests(updated)
        startLiveCallSignalingIfConfigured()
        liveCallClient.sendSignal(
            "PARTNERSHIP_INTEREST",
            "global_partnerships",
            JSONObject().apply {
                put("id", req.id)
                put("customerId", req.customerId)
                put("customerName", req.customerName)
                put("customerPhone", req.customerPhone)
                put("customerEmail", req.customerEmail)
                put("businessName", req.businessName)
                put("officeAddress", req.officeAddress)
                put("productCategories", JSONArray().apply { req.productCategories.forEach { put(it) } })
                put("note", req.note)
                put("createdAt", req.createdAt)
            }
        )
        ShopNotificationHelper.notifyAdminPartnershipInterest(
            context = getApplication(),
            customerName = req.customerName,
            businessName = req.businessName,
            categories = req.productCategories
        )
        voiceManager.speakText("Partnership interest received from ${req.businessName}. Open Admin Partners tab to accept or decline.")
        onComplete(true, "Partnership interest sent to Shoppapp Admin (${req.id})! You will be notified once Admin responds.")
    }

    fun replyPartnershipInterest(
        requestId: String,
        accept: Boolean,
        adminReply: String
    ) {
        val now = System.currentTimeMillis()
        val newStatus = if (accept) PartnershipInterestStatus.ACCEPTED else PartnershipInterestStatus.REJECTED
        val finalReply = adminReply.trim().ifBlank {
            if (accept) "Accepted! Please complete the Partnership MOU form and append your signature."
            else "Thank you for your interest. Your partnership request was declined at this time."
        }
        val updated = _partnershipInterestRequests.value.map { r ->
            if (r.id == requestId) r.copy(status = newStatus, adminReply = finalReply, updatedAt = now) else r
        }
        _partnershipInterestRequests.value = updated
        persistPartnershipInterestRequests(updated)
        ShopNotificationHelper.notifyCustomerPartnershipDecision(
            context = getApplication(),
            accepted = accept,
            adminReply = finalReply
        )
        startLiveCallSignalingIfConfigured()
        liveCallClient.sendSignal(
            "PARTNERSHIP_DECISION",
            "global_partnerships",
            JSONObject().apply {
                put("id", requestId)
                put("accept", accept)
                put("adminReply", finalReply)
                put("updatedAt", now)
            }
        )
        voiceManager.speakText(if (accept) "Partnership offer accepted." else "Partnership offer declined.")
    }

    fun openAcceptedPartnershipForm(request: PartnershipInterestRequest) {
        _pendingPartnershipDraft.value = request
        navigateTo(AppScreen.PARTNER_PORTAL)
    }

    fun clearPendingPartnershipDraft() {
        _pendingPartnershipDraft.value = null
    }

    // Forwarded Receipt Logs (Word / PDF forwarded to Shoppapp) & Live Chat Archive
    private fun loadForwardedReceipts(): List<ForwardedReceiptLog> {
        val raw = adminPrefs.getString("forwarded_receipts_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val ordId = obj.optString("orderId").trim()
                if (ordId.isBlank()) return@mapNotNull null
                ForwardedReceiptLog(
                    id = obj.optString("id", UUID.randomUUID().toString().take(8).uppercase()),
                    orderId = ordId,
                    customerId = obj.optString("customerId", ""),
                    customerName = obj.optString("customerName", ""),
                    customerPhone = obj.optString("customerPhone", ""),
                    portalTitle = obj.optString("portalTitle", ""),
                    format = obj.optString("format", "PDF"),
                    amount = obj.optDouble("amount", 0.0),
                    accountLabel = obj.optString("accountLabel", ""),
                    paymentReference = obj.optString("paymentReference", ""),
                    cloudDocumentUrl = obj.optString("cloudDocumentUrl", ""),
                    forwardedAt = obj.optLong("forwardedAt", System.currentTimeMillis())
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistForwardedReceipts(list: List<ForwardedReceiptLog>) {
        val arr = JSONArray()
        list.take(300).forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("orderId", r.orderId)
                put("customerId", r.customerId)
                put("customerName", r.customerName)
                put("customerPhone", r.customerPhone)
                put("portalTitle", r.portalTitle)
                put("format", r.format)
                put("amount", r.amount)
                put("accountLabel", r.accountLabel)
                put("paymentReference", r.paymentReference)
                put("cloudDocumentUrl", r.cloudDocumentUrl)
                put("forwardedAt", r.forwardedAt)
            })
        }
        adminPrefs.edit().putString("forwarded_receipts_json", arr.toString()).apply()
    }

    private val _forwardedReceipts = MutableStateFlow(loadForwardedReceipts())
    val forwardedReceipts: StateFlow<List<ForwardedReceiptLog>> = _forwardedReceipts.asStateFlow()

    private fun generateReceiptDocumentBytes(
        order: Order,
        format: String,
        profile: StoreProfileConfig
    ): ByteArray {
        val cleanFormat = format.trim().uppercase(Locale.US)
        return if (cleanFormat == "WORD" || cleanFormat == "DOC") {
            com.example.util.WordInvoiceExporter.buildWordDocumentBytes(order, profile)
        } else {
            com.example.util.PdfInvoiceExporter.buildPdfDocumentBytes(order, profile)
        }
    }

    fun recordForwardedReceiptToShoppapp(order: Order, format: String) {
        val cleanFormat = format.trim().uppercase(Locale.US)
        val entry = ForwardedReceiptLog(
            orderId = order.orderId,
            customerId = order.customerId,
            customerName = order.customerName,
            customerPhone = order.customerPhone,
            portalTitle = order.paymentMethod.title,
            format = cleanFormat,
            amount = order.totalAmount,
            accountLabel = order.paymentAccount,
            paymentReference = order.paymentReference,
            cloudDocumentUrl = "",
            forwardedAt = System.currentTimeMillis()
        )
        val updated = listOf(entry) + _forwardedReceipts.value
        _forwardedReceipts.value = updated
        persistForwardedReceipts(updated)

        if (!repository.supabaseSync.isPlaceholderConfig()) {
            viewModelScope.launch {
                try {
                    val docBytes = withContext(Dispatchers.IO) {
                        generateReceiptDocumentBytes(order, cleanFormat, _storeProfile.value)
                    }
                    val uploadRes = repository.supabaseSync.uploadForwardedReceiptDocument(
                        orderId = order.orderId,
                        format = cleanFormat,
                        documentBytes = docBytes,
                        timestamp = entry.forwardedAt
                    )
                    val docUrl = uploadRes.getOrNull().orEmpty()
                    if (docUrl.isNotBlank()) {
                        val withUrl = _forwardedReceipts.value.map { item ->
                            if (item.id == entry.id) item.copy(cloudDocumentUrl = docUrl) else item
                        }
                        _forwardedReceipts.value = withUrl
                        persistForwardedReceipts(withUrl)
                    }
                    syncForwardedReceiptsWithCloudInternal(preferLocalIds = setOf(entry.id))
                } catch (_: Exception) {
                }
            }
        }
    }

    private suspend fun syncForwardedReceiptsWithCloudInternal(
        preferLocalIds: Set<String> = emptySet()
    ): Result<List<ForwardedReceiptLog>> {
        if (repository.supabaseSync.isPlaceholderConfig()) {
            return Result.success(_forwardedReceipts.value)
        }
        return forwardedReceiptsSyncMutex.withLock {
            // Backfill cloud upload for any offline-created forwarded receipt missing its cloudDocumentUrl
            val currentList = _forwardedReceipts.value
            val missingUrlLogs = currentList.filter { it.cloudDocumentUrl.isBlank() }
            if (missingUrlLogs.isNotEmpty()) {
                val knownOrders = allOrders.value.associateBy { it.orderId }
                val profileSnapshot = _storeProfile.value
                var mutated = false
                val updatedBackfill = currentList.map { log ->
                    if (log.cloudDocumentUrl.isNotBlank()) return@map log
                    val matchedOrder = knownOrders[log.orderId] ?: return@map log
                    val docBytes = runCatching {
                        withContext(Dispatchers.IO) {
                            generateReceiptDocumentBytes(matchedOrder, log.format, profileSnapshot)
                        }
                    }.getOrNull() ?: return@map log
                    val uploadedUrl = repository.supabaseSync.uploadForwardedReceiptDocument(
                        orderId = log.orderId,
                        format = log.format,
                        documentBytes = docBytes,
                        timestamp = log.forwardedAt
                    ).getOrNull().orEmpty()
                    if (uploadedUrl.isNotBlank()) {
                        mutated = true
                        log.copy(
                            cloudDocumentUrl = uploadedUrl,
                            paymentReference = log.paymentReference.ifBlank { matchedOrder.paymentReference }
                        )
                    } else log
                }
                if (mutated) {
                    _forwardedReceipts.value = updatedBackfill
                    persistForwardedReceipts(updatedBackfill)
                }
            }

            val res = repository.supabaseSync.syncForwardedReceiptsWithCloud(
                localList = _forwardedReceipts.value,
                preferLocalIds = preferLocalIds
            )
            res.onSuccess { merged ->
                _forwardedReceipts.value = merged
                persistForwardedReceipts(merged)
            }
            res
        }
    }

    private fun loadCustomerChatHistory(): List<CustomerChatHistoryEntry> {
        val raw = adminPrefs.getString("customer_live_chat_history_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val txt = obj.optString("text").trim()
                if (txt.isBlank()) return@mapNotNull null
                CustomerChatHistoryEntry(
                    id = obj.optString("id", UUID.randomUUID().toString().take(8)),
                    roomId = obj.optString("roomId", ""),
                    customerId = obj.optString("customerId", ""),
                    customerName = obj.optString("customerName", ""),
                    customerPhone = obj.optString("customerPhone", ""),
                    senderName = obj.optString("senderName", ""),
                    isFromAdmin = obj.optBoolean("isFromAdmin", false),
                    text = txt,
                    timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistCustomerChatHistory(list: List<CustomerChatHistoryEntry>) {
        val arr = JSONArray()
        list.take(300).forEach { m ->
            arr.put(JSONObject().apply {
                put("id", m.id)
                put("roomId", m.roomId)
                put("customerId", m.customerId)
                put("customerName", m.customerName)
                put("customerPhone", m.customerPhone)
                put("senderName", m.senderName)
                put("isFromAdmin", m.isFromAdmin)
                put("text", m.text)
                put("timestamp", m.timestamp)
            })
        }
        adminPrefs.edit().putString("customer_live_chat_history_json", arr.toString()).apply()
    }

    private val _customerChatHistory = MutableStateFlow(loadCustomerChatHistory())
    val customerChatHistory: StateFlow<List<CustomerChatHistoryEntry>> = _customerChatHistory.asStateFlow()

    private fun recordLiveChatHistoryEntry(
        roomId: String,
        customerId: String,
        customerName: String,
        customerPhone: String,
        senderName: String,
        isFromAdmin: Boolean,
        text: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        if (text.isBlank()) return
        val entry = CustomerChatHistoryEntry(
            roomId = roomId,
            customerId = customerId,
            customerName = customerName,
            customerPhone = customerPhone,
            senderName = senderName,
            isFromAdmin = isFromAdmin,
            text = text,
            timestamp = timestamp
        )
        val updated = listOf(entry) + _customerChatHistory.value
        _customerChatHistory.value = updated.take(300)
        persistCustomerChatHistory(updated)
    }

    private fun appendPartnerTransaction(txn: PartnerFolderTransaction) {
        val updated = listOf(txn) + _partnerTransactions.value
        _partnerTransactions.value = updated
        persistPartnerTransactions(updated)
    }

    private fun pushPartnerLedgerAsync(preferLocal: Boolean = true) {
        if (repository.supabaseSync.isPlaceholderConfig()) return
        viewModelScope.launch {
            syncPartnerLedgerWithCloudInternal(preferLocal = preferLocal)
        }
    }

    private suspend fun syncPartnerLedgerWithCloudInternal(preferLocal: Boolean = false) {
        if (repository.supabaseSync.isPlaceholderConfig()) return
        try {
            val res = repository.supabaseSync.syncPartnerLedgerWithCloud(
                localOrgs = _partnerOrganizations.value,
                localSubs = _partnerSubmissions.value,
                localTxns = _partnerTransactions.value,
                preferLocal = preferLocal
            )
            val ledger = res.getOrNull() ?: return
            _partnerOrganizations.value = ledger.organizations
            persistPartnerOrganizations(ledger.organizations)
            _partnerSubmissions.value = ledger.submissions
            persistPartnerSubmissions(ledger.submissions)
            _partnerTransactions.value = ledger.transactions
            persistPartnerTransactions(ledger.transactions)
        } catch (_: Exception) {
            // keep local ledger intact on offline/transient error
        }
    }

    fun runAutomatic30DayHostingBilling(referenceNowMs: Long = System.currentTimeMillis()): Int {
        val orgs = _partnerOrganizations.value
        if (orgs.isEmpty()) return 0
        var totalCyclesAutoDeductedNow = 0
        val newTxns = mutableListOf<PartnerFolderTransaction>()
        val targetStoreAccount = _storeProfile.value.extraBankAccountNumber
            .ifBlank { "Paystack Settlement Account" }

        val updatedOrgs = orgs.map { p ->
            if (p.status != PartnerAgreementStatus.FINALIZED || p.monthlyHostingPayment <= 0.0) {
                p
            } else {
                val contractStart = p.hostingContractStartAt.takeIf { it > 0L }
                    ?: p.adminSignedAt.takeIf { it > 0L }
                    ?: p.createdAt
                val contractEnd = p.hostingContractEndAt.takeIf { it > 0L }
                    ?: (contractStart + parseHostingDurationDays(p.hostingDuration) * 86_400_000L)
                var nextDue = p.nextHostingBillingDueAt.takeIf { it > 0L }
                    ?: (contractStart + THIRTY_DAYS_MS)
                var lastBilled = p.lastHostingBillingAt.takeIf { it > 0L } ?: contractStart
                var cyclesBilled = p.hostingCyclesBilled
                var totalHostingDeducted = p.totalHostingFeesAutoDeducted
                var safetyCounter = 0

                while (nextDue <= referenceNowMs && safetyCounter < 24) {
                    safetyCounter++
                    cyclesBilled += 1
                    totalHostingDeducted += p.monthlyHostingPayment
                    lastBilled = nextDue
                    nextDue += THIRTY_DAYS_MS
                    totalCyclesAutoDeductedNow++

                    val partnerAcct = p.paystackAccountNumber.ifBlank { p.paystackSubaccountCode }
                        .ifBlank { "Partner Paystack Settlement" }
                    newTxns.add(
                        PartnerFolderTransaction(
                            partnerId = p.id,
                            partnerName = p.businessName,
                            type = PartnerTransactionType.MONTHLY_HOSTING_FEE,
                            category = p.primaryCategory,
                            grossAmount = p.monthlyHostingPayment,
                            commissionProfitAmount = p.monthlyHostingPayment,
                            partnerNetAmount = 0.0,
                            paymentMethod = "Automated 30-Day Hosting Debit",
                            paymentAccount = "$partnerAcct → $targetStoreAccount",
                            alertSentToAdmin = true,
                            alertSentToPartner = true,
                            timestamp = lastBilled,
                            note = "Auto 30-day hosting cycle #$cyclesBilled deducted from ${p.businessName} to Shoppapp account"
                        )
                    )
                }

                if (safetyCounter > 0 || p.hostingContractStartAt == 0L || p.nextHostingBillingDueAt == 0L) {
                    p.copy(
                        hostingContractStartAt = contractStart,
                        hostingContractEndAt = contractEnd,
                        lastHostingBillingAt = lastBilled,
                        nextHostingBillingDueAt = nextDue,
                        hostingCyclesBilled = cyclesBilled,
                        totalHostingFeesAutoDeducted = totalHostingDeducted
                    )
                } else {
                    p
                }
            }
        }

        if (totalCyclesAutoDeductedNow > 0 || updatedOrgs != orgs) {
            _partnerOrganizations.value = updatedOrgs
            persistPartnerOrganizations(updatedOrgs)
            if (newTxns.isNotEmpty()) {
                val mergedTxns = (newTxns.sortedByDescending { it.timestamp } + _partnerTransactions.value).take(400)
                _partnerTransactions.value = mergedTxns
                persistPartnerTransactions(mergedTxns)
                pushPartnerLedgerAsync(preferLocal = true)
            }
        }
        return totalCyclesAutoDeductedNow
    }

    fun submitPartnerAgreementApplication(
        businessName: String,
        ownerName: String,
        ownerPhone: String,
        businessAddress: String,
        primaryCategory: String,
        opayAccountNumber: String,
        opayAccountName: String,
        moniepointAccountNumber: String,
        moniepointAccountName: String,
        agreementDate: String,
        hostingDuration: String,
        agreedQuantityPerPeriod: Int,
        periodUnit: HostingPeriodUnit,
        monthlyHostingPayment: Double,
        stipulatedCommissionPercent: Double,
        partnerSignatureName: String,
        partnerSignatureStrokes: String,
        paystackBankCode: String = "",
        paystackAccountNumber: String = "",
        paystackAccountName: String = "",
        paystackSubaccountCode: String = "",
        autoDeductHostingFromPaystackSplit: Boolean = true,
        nextOfKinName: String = "",
        nextOfKinGender: String = "",
        nextOfKinPhone: String = "",
        customerId: String = _currentCustomer.value?.id.orEmpty(),
        selectedCategories: List<String> = emptyList(),
        sampleProductName: String = "",
        sampleProductImageUrl: String = "",
        partnerIdentifierLabel: String = "",
        partnerIdentifierIcon: String = "🏷️",
        bargainAgreed: Boolean = true,
        promoAgreed: Boolean = true,
        loyaltyAgreed: Boolean = false,
        isBusinessAccountVerified: Boolean = false,
        verifiedBusinessBankName: String = "",
        mouTermsAccepted: Boolean = true,
        onComplete: (PartnerOrganization) -> Unit
    ) {
        val cleanPaystackBank = paystackBankCode.trim().ifBlank {
            when {
                opayAccountNumber.isNotBlank() -> "999992"
                moniepointAccountNumber.isNotBlank() -> "50515"
                else -> ""
            }
        }
        val cleanPaystackNum = paystackAccountNumber.filter { it.isDigit() }.ifBlank {
            opayAccountNumber.filter { it.isDigit() }.ifBlank { moniepointAccountNumber.filter { it.isDigit() } }
        }
        val cleanPaystackNm = paystackAccountName.trim().ifBlank {
            opayAccountName.trim().ifBlank { moniepointAccountName.trim().ifBlank { businessName.trim() } }
        }
        val cleanCategories = selectedCategories
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .ifEmpty {
                primaryCategory.split(",").map { it.trim() }.filter { it.isNotBlank() }.ifEmpty { listOf("Clothes") }
            }
        val resolvedPrimaryCat = primaryCategory.trim().ifBlank { cleanCategories.joinToString(", ") }
        val autoLabel = partnerIdentifierLabel.trim().ifBlank {
            val codePrefix = businessName.trim().uppercase().replace(Regex("[^A-Z0-9]"), "").take(4).ifBlank { "PRT" }
            "ID-$codePrefix-${(10..99).random()}"
        }
        val autoIcon = partnerIdentifierIcon.trim().ifBlank { "🏷️" }
        val resolvedBankLabel = verifiedBusinessBankName.trim().ifBlank {
            com.example.data.remote.PaystackGatewayService.SUPPORTED_NIGERIAN_SETTLEMENT_BANKS
                .find { it.code == cleanPaystackBank }?.name.orEmpty()
        }
        val newPartner = PartnerOrganization(
            businessName = businessName.trim(),
            ownerName = ownerName.trim(),
            ownerPhone = ownerPhone.trim(),
            businessAddress = businessAddress.trim(),
            primaryCategory = resolvedPrimaryCat,
            opayAccountNumber = opayAccountNumber.trim(),
            opayAccountName = opayAccountName.trim().ifBlank { businessName.trim() },
            moniepointAccountNumber = moniepointAccountNumber.trim(),
            moniepointAccountName = moniepointAccountName.trim().ifBlank { businessName.trim() },
            agreementDate = agreementDate.trim(),
            hostingDuration = hostingDuration.trim().ifBlank { "6 Months" },
            agreedQuantityPerPeriod = agreedQuantityPerPeriod.coerceAtLeast(1),
            periodUnit = periodUnit,
            monthlyHostingPayment = monthlyHostingPayment.coerceAtLeast(0.0),
            stipulatedCommissionPercent = stipulatedCommissionPercent.coerceIn(0.5, 90.0),
            partnerSignatureName = partnerSignatureName.trim().ifBlank { ownerName.trim() },
            partnerSignatureStrokes = partnerSignatureStrokes,
            status = PartnerAgreementStatus.PENDING_FINALIZATION,
            createdAt = System.currentTimeMillis(),
            paystackSubaccountCode = paystackSubaccountCode.trim(),
            paystackBankCode = cleanPaystackBank,
            paystackAccountNumber = cleanPaystackNum,
            paystackAccountName = cleanPaystackNm,
            pendingHostingFeeBalance = 0.0,
            autoDeductHostingFromPaystackSplit = autoDeductHostingFromPaystackSplit,
            nextOfKinName = nextOfKinName.trim(),
            nextOfKinGender = nextOfKinGender.trim(),
            nextOfKinPhone = nextOfKinPhone.trim(),
            customerId = customerId.trim(),
            selectedCategories = cleanCategories,
            sampleProductName = sampleProductName.trim(),
            sampleProductImageUrl = sampleProductImageUrl.trim(),
            partnerIdentifierLabel = autoLabel,
            partnerIdentifierIcon = autoIcon,
            bargainAgreed = bargainAgreed,
            promoAgreed = promoAgreed,
            loyaltyAgreed = loyaltyAgreed,
            isBusinessAccountVerified = isBusinessAccountVerified,
            verifiedBusinessBankName = resolvedBankLabel,
            mouTermsAccepted = mouTermsAccepted
        )
        val updated = listOf(newPartner) + _partnerOrganizations.value
        _partnerOrganizations.value = updated
        persistPartnerOrganizations(updated)
        _pendingPartnershipDraft.value = null
        pushPartnerLedgerAsync(preferLocal = true)
        voiceManager.speakText("New Business Partnership & MOU application received from ${newPartner.businessName} for ${cleanCategories.joinToString(", ")}.")
        onComplete(newPartner)
    }

    fun verifyPartnerBusinessBankAccount(
        businessName: String,
        bankCode: String,
        accountNumber: String,
        enteredAccountName: String = "",
        onResult: (com.example.data.remote.PaystackBusinessBankVerifyResult) -> Unit
    ) {
        viewModelScope.launch {
            val sbCfg = repository.supabaseSync.getConfig()
            val profile = _storeProfile.value
            val result = paystackGateway.verifyPartnerBusinessBankAccount(
                supabaseUrl = sbCfg.url,
                supabaseAnonKey = sbCfg.anonKey,
                overrideEdgeBaseUrl = profile.paystackEdgeFunctionBaseUrl,
                businessName = businessName,
                bankCode = bankCode,
                accountNumber = accountNumber,
                enteredAccountName = enteredAccountName
            )
            onResult(result)
        }
    }

    fun finalizePartnerAgreement(
        partnerId: String,
        adminSignatoryName: String,
        adminStrokes: String,
        commissionPercent: Double,
        agreedQtyPerPeriod: Int,
        periodUnit: HostingPeriodUnit,
        monthlyHostingPayment: Double,
        hostingDuration: String,
        opayNumber: String,
        opayName: String,
        moniepointNumber: String,
        moniepointName: String,
        paystackBankCode: String? = null,
        paystackAccountNumber: String? = null,
        paystackAccountName: String? = null,
        paystackSubaccountCode: String? = null,
        autoDeductHostingFromPaystackSplit: Boolean? = null,
        partnerIdentifierLabel: String? = null,
        partnerIdentifierIcon: String? = null,
        onComplete: (Boolean, String) -> Unit
    ) {
        val current = _partnerOrganizations.value
        val existing = current.find { it.id == partnerId }
        if (existing == null) {
            onComplete(false, "Partner organization not found.")
            return
        }
        val now = System.currentTimeMillis()
        val resolvedDuration = hostingDuration.trim().ifBlank { existing.hostingDuration }
        val durationDays = parseHostingDurationDays(resolvedDuration)
        val safeHostingFee = monthlyHostingPayment.coerceAtLeast(0.0)
        val alreadyBilledCycles = existing.hostingCyclesBilled
        val billInitialCycle = safeHostingFee > 0.0 && alreadyBilledCycles == 0

        val finalized = existing.copy(
            adminCounterSignatureName = adminSignatoryName.trim().ifBlank { "Shoppapp Management" },
            adminCounterSignatureStrokes = adminStrokes,
            adminSignedAt = now,
            stipulatedCommissionPercent = commissionPercent.coerceIn(0.5, 90.0),
            agreedQuantityPerPeriod = agreedQtyPerPeriod.coerceAtLeast(1),
            periodUnit = periodUnit,
            monthlyHostingPayment = safeHostingFee,
            hostingDuration = resolvedDuration,
            opayAccountNumber = opayNumber.trim(),
            opayAccountName = opayName.trim().ifBlank { existing.businessName },
            moniepointAccountNumber = moniepointNumber.trim(),
            moniepointAccountName = moniepointName.trim().ifBlank { existing.businessName },
            status = PartnerAgreementStatus.FINALIZED,
            isCatalogLocked = false,
            catalogLockedAt = 0L,
            hostingContractStartAt = existing.hostingContractStartAt.takeIf { it > 0L } ?: now,
            hostingContractEndAt = (existing.hostingContractStartAt.takeIf { it > 0L } ?: now) + (durationDays * 86_400_000L),
            lastHostingBillingAt = if (billInitialCycle) now else existing.lastHostingBillingAt,
            nextHostingBillingDueAt = if (billInitialCycle) (now + THIRTY_DAYS_MS) else existing.nextHostingBillingDueAt.takeIf { it > 0L } ?: (now + THIRTY_DAYS_MS),
            hostingCyclesBilled = if (billInitialCycle) 1 else alreadyBilledCycles,
            totalHostingFeesAutoDeducted = if (billInitialCycle) existing.totalHostingFeesAutoDeducted + safeHostingFee else existing.totalHostingFeesAutoDeducted,
            paystackBankCode = paystackBankCode?.trim() ?: existing.paystackBankCode,
            paystackAccountNumber = paystackAccountNumber?.filter { it.isDigit() } ?: existing.paystackAccountNumber,
            paystackAccountName = paystackAccountName?.trim()?.ifBlank { existing.businessName } ?: existing.paystackAccountName,
            paystackSubaccountCode = paystackSubaccountCode?.trim() ?: existing.paystackSubaccountCode,
            autoDeductHostingFromPaystackSplit = autoDeductHostingFromPaystackSplit ?: existing.autoDeductHostingFromPaystackSplit,
            partnerIdentifierLabel = partnerIdentifierLabel?.trim()?.ifBlank { existing.partnerIdentifierLabel }
                ?: existing.partnerIdentifierLabel,
            partnerIdentifierIcon = partnerIdentifierIcon?.trim()?.ifBlank { existing.partnerIdentifierIcon }
                ?: existing.partnerIdentifierIcon
        )
        val updated = current.map { if (it.id == partnerId) finalized else it }
        _partnerOrganizations.value = updated
        persistPartnerOrganizations(updated)

        if (billInitialCycle) {
            val targetStoreAccount = _storeProfile.value.extraBankAccountNumber
                .ifBlank { "Paystack Settlement Account" }
            val partnerAcct = finalized.paystackAccountNumber.ifBlank { finalized.paystackSubaccountCode }
                .ifBlank { "Partner Paystack Settlement" }
            appendPartnerTransaction(
                PartnerFolderTransaction(
                    partnerId = finalized.id,
                    partnerName = finalized.businessName,
                    type = PartnerTransactionType.MONTHLY_HOSTING_FEE,
                    category = finalized.primaryCategory,
                    grossAmount = safeHostingFee,
                    commissionProfitAmount = safeHostingFee,
                    partnerNetAmount = 0.0,
                    paymentMethod = "Automated 30-Day Hosting Debit (Cycle #1)",
                    paymentAccount = "$partnerAcct → $targetStoreAccount",
                    alertSentToAdmin = true,
                    alertSentToPartner = true,
                    timestamp = now,
                    note = "Initial 30-day hosting cycle #1 auto-deducted upon MOU finalization (${finalized.hostingDuration})"
                )
            )
        }
        pushPartnerLedgerAsync(preferLocal = true)
        voiceManager.speakText("Partnership agreement finalized for ${finalized.businessName}. Automated percentage split and 30-day hosting schedule are now active.")
        onComplete(true, "MOU counter-signed & finalized! Automated split + 30-day hosting billing active for ${finalized.businessName}.")
    }

    fun updatePartnerEditableTerms(
        partnerId: String,
        commissionPercent: Double,
        agreedQtyPerPeriod: Int,
        periodUnit: HostingPeriodUnit,
        monthlyHostingPayment: Double,
        hostingDuration: String,
        opayNumber: String,
        opayName: String,
        moniepointNumber: String,
        moniepointName: String,
        paystackBankCode: String? = null,
        paystackAccountNumber: String? = null,
        paystackAccountName: String? = null,
        paystackSubaccountCode: String? = null,
        pendingHostingFeeBalance: Double? = null,
        autoDeductHostingFromPaystackSplit: Boolean? = null,
        partnerIdentifierLabel: String? = null,
        partnerIdentifierIcon: String? = null
    ) {
        val updated = _partnerOrganizations.value.map { p ->
            if (p.id == partnerId) {
                val resolvedDuration = hostingDuration.trim().ifBlank { p.hostingDuration }
                val startAt = p.hostingContractStartAt.takeIf { it > 0L } ?: p.adminSignedAt.takeIf { it > 0L } ?: p.createdAt
                val updatedEnd = startAt + parseHostingDurationDays(resolvedDuration) * 86_400_000L
                p.copy(
                    stipulatedCommissionPercent = commissionPercent.coerceIn(0.5, 90.0),
                    agreedQuantityPerPeriod = agreedQtyPerPeriod.coerceAtLeast(1),
                    periodUnit = periodUnit,
                    monthlyHostingPayment = monthlyHostingPayment.coerceAtLeast(0.0),
                    hostingDuration = resolvedDuration,
                    hostingContractEndAt = updatedEnd,
                    opayAccountNumber = opayNumber.trim(),
                    opayAccountName = opayName.trim().ifBlank { p.businessName },
                    moniepointAccountNumber = moniepointNumber.trim(),
                    moniepointAccountName = moniepointName.trim().ifBlank { p.businessName },
                    paystackBankCode = paystackBankCode?.trim() ?: p.paystackBankCode,
                    paystackAccountNumber = paystackAccountNumber?.filter { it.isDigit() } ?: p.paystackAccountNumber,
                    paystackAccountName = paystackAccountName?.trim()?.ifBlank { p.businessName } ?: p.paystackAccountName,
                    paystackSubaccountCode = paystackSubaccountCode?.trim() ?: p.paystackSubaccountCode,
                    pendingHostingFeeBalance = pendingHostingFeeBalance?.coerceAtLeast(0.0) ?: p.pendingHostingFeeBalance,
                    autoDeductHostingFromPaystackSplit = autoDeductHostingFromPaystackSplit ?: p.autoDeductHostingFromPaystackSplit,
                    partnerIdentifierLabel = partnerIdentifierLabel?.trim() ?: p.partnerIdentifierLabel,
                    partnerIdentifierIcon = partnerIdentifierIcon?.trim()?.ifBlank { p.partnerIdentifierIcon }
                        ?: p.partnerIdentifierIcon
                )
            } else p
        }
        _partnerOrganizations.value = updated
        persistPartnerOrganizations(updated)
        pushPartnerLedgerAsync(preferLocal = true)
    }

    fun registerPartnerPaystackSubaccount(
        partnerId: String,
        businessName: String,
        bankCode: String,
        accountNumber: String,
        commissionPercent: Double,
        existingSubaccountCode: String = "",
        onComplete: (Boolean, String) -> Unit
    ) {
        val partner = _partnerOrganizations.value.find { it.id == partnerId }
        if (partner == null) {
            onComplete(false, "Partner organization not found.")
            return
        }
        val sbCfg = repository.supabaseSync.getConfig()
        val profile = _storeProfile.value
        viewModelScope.launch {
            val res = paystackGateway.createOrUpdatePartnerSubaccount(
                supabaseUrl = sbCfg.url,
                supabaseAnonKey = sbCfg.anonKey,
                overrideEdgeBaseUrl = profile.paystackEdgeFunctionBaseUrl,
                partnerId = partner.id,
                businessName = businessName.ifBlank { partner.businessName },
                bankCode = bankCode,
                accountNumber = accountNumber,
                commissionPercent = commissionPercent.coerceIn(0.5, 95.0),
                existingSubaccountCode = existingSubaccountCode.ifBlank { partner.paystackSubaccountCode },
                contactEmail = profile.supportEmail,
                contactPhone = partner.ownerPhone
            )
            if (res.success && res.subaccountCode.isNotBlank()) {
                val updated = _partnerOrganizations.value.map { org ->
                    if (org.id == partnerId) {
                        org.copy(
                            paystackBankCode = bankCode.trim(),
                            paystackAccountNumber = accountNumber.filter { it.isDigit() },
                            paystackAccountName = res.accountName.ifBlank { org.paystackAccountName.ifBlank { org.businessName } },
                            paystackSubaccountCode = res.subaccountCode
                        )
                    } else org
                }
                _partnerOrganizations.value = updated
                persistPartnerOrganizations(updated)
                pushPartnerLedgerAsync(preferLocal = true)
                onComplete(true, "✅ ${res.message} (${res.accountName.ifBlank { businessName }})")
            } else {
                onComplete(false, res.message)
            }
        }
    }

    fun queuePartnerPendingHostingCharge(
        partnerId: String,
        amountNaira: Double,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        val partner = _partnerOrganizations.value.find { it.id == partnerId }
        if (partner == null) {
            onComplete?.invoke(false, "Partner organization not found.")
            return
        }
        val safeAmt = amountNaira.coerceAtLeast(0.0)
        val updated = _partnerOrganizations.value.map { org ->
            if (org.id == partnerId) {
                org.copy(pendingHostingFeeBalance = safeAmt)
            } else org
        }
        _partnerOrganizations.value = updated
        persistPartnerOrganizations(updated)
        pushPartnerLedgerAsync(preferLocal = true)
        onComplete?.invoke(
            true,
            if (safeAmt > 0.0) "Updated Paystack Hosting Fee Due to ₦${safeAmt.toInt()} for ${partner.businessName}."
            else "Cleared Paystack pending hosting fee balance for ${partner.businessName}."
        )
    }

    fun submitPartnerProductToAdminStaging(
        partnerId: String,
        category: String,
        productName: String,
        brand: String,
        quantity: Int,
        sizesCsv: String,
        colors: List<ProductColor>,
        sellingPrice: Double,
        promoDiscountPercent: Int,
        commissionPercent: Double,
        pickedImageUriString: String,
        description: String,
        batchNumber: String,
        partnerProductId: String = "",
        isBargainActive: Boolean = false,
        isPromoActive: Boolean = false,
        isLoyaltyActive: Boolean = false,
        expiryMonthsRemaining: Int = 12,
        publishedProductId: String = "",
        sourcingOrigin: ProductSourcingOrigin = ProductSourcingOrigin.LOCAL_SOURCED,
        onComplete: (Boolean, String) -> Unit
    ) {
        val partner = _partnerOrganizations.value.find { it.id == partnerId }
        if (partner == null) {
            onComplete(false, "Partner organization not found.")
            return
        }
        if (partner.status == PartnerAgreementStatus.TERMINATED) {
            onComplete(false, "Contract terminated — new product uploads are permanently closed.")
            return
        }
        if (partner.status != PartnerAgreementStatus.FINALIZED) {
            onComplete(false, "MOU must be finalized by Shoppapp before uploading products.")
            return
        }
        if (partner.isCatalogLocked) {
            onComplete(false, "Partner Catalog Lock is active after hosting expiry. Request Admin renewal & unlock first.")
            return
        }
        if (productName.isBlank() || brand.isBlank() || sellingPrice <= 0.0 || quantity <= 0) {
            onComplete(false, "Please enter valid Product Name, Brand, Quantity, and Selling Price.")
            return
        }

        val effBargain = isBargainActive && partner.bargainAgreed
        val effPromo = isPromoActive && partner.promoAgreed
        val effLoyalty = isLoyaltyActive && partner.loyaltyAgreed
        val safeSku = partnerProductId.trim().ifBlank {
            "PRT-${partner.id.takeLast(4)}-${java.util.UUID.randomUUID().toString().take(4).uppercase()}"
        }

        viewModelScope.launch {
            val localStagingImage = if (pickedImageUriString.isNotBlank()) {
                repository.persistLocalPartnerStagingImage(partnerId, pickedImageUriString)
            } else ""

            val cleanBatch = batchNumber.trim().ifBlank {
                "BATCH-${java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date())}"
            }
            val safeCommission = commissionPercent.coerceIn(0.5, 90.0)
            val resolvedIdLabel = partner.partnerIdentifierLabel.ifBlank { "ID-${partner.id.takeLast(4)}" }
            val resolvedIdIcon = partner.partnerIdentifierIcon.ifBlank { "🏷️" }
            val sub = PartnerProductSubmission(
                partnerId = partner.id,
                partnerName = partner.businessName,
                category = category,
                productName = productName.trim(),
                brand = brand.trim(),
                quantity = quantity.coerceAtLeast(1),
                sizesCsv = sizesCsv.trim().ifBlank { "Standard" },
                colors = colors.ifEmpty { listOf(ProductColor("Default", "#1E40AF")) },
                sellingPrice = sellingPrice,
                promoDiscountPercent = if (effPromo) promoDiscountPercent.coerceIn(0, 90) else 0,
                commissionPercent = safeCommission,
                imageUrl = localStagingImage,
                description = description.trim().ifBlank { "${productName.trim()} by ${brand.trim()} — Hosted via ${partner.businessName}" },
                batchNumber = cleanBatch,
                status = PartnerSubmissionStatus.PENDING_ADMIN_VERIFICATION,
                publishedProductId = publishedProductId.trim(),
                submittedAt = System.currentTimeMillis(),
                partnerIdentifierLabel = resolvedIdLabel,
                partnerIdentifierIcon = resolvedIdIcon,
                partnerProductId = safeSku,
                isBargainActive = effBargain,
                isPromoActive = effPromo,
                isLoyaltyActive = effLoyalty,
                expiryMonthsRemaining = expiryMonthsRemaining.coerceAtLeast(1),
                sourcingOrigin = sourcingOrigin
            )
            val updated = listOf(sub) + _partnerSubmissions.value
            _partnerSubmissions.value = updated
            persistPartnerSubmissions(updated)

            val grossBatchValue = sub.sellingPrice * sub.quantity
            appendPartnerTransaction(
                PartnerFolderTransaction(
                    partnerId = partner.id,
                    partnerName = partner.businessName,
                    type = PartnerTransactionType.PRODUCT_UPLOADED_TO_ADMIN,
                    productId = sub.id,
                    productName = sub.productName,
                    category = sub.category,
                    batchNumber = sub.batchNumber,
                    quantity = sub.quantity,
                    grossAmount = grossBatchValue,
                    commissionPercent = safeCommission,
                    commissionProfitAmount = grossBatchValue * (safeCommission / 100.0),
                    partnerNetAmount = grossBatchValue * (1.0 - safeCommission / 100.0),
                    note = "Staged to Admin Control Room [$resolvedIdIcon $resolvedIdLabel] (NOT yet on Supabase Cloud)"
                )
            )
            pushPartnerLedgerAsync(preferLocal = true)
            voiceManager.speakText("Partner ${partner.businessName} uploaded ${sub.productName} to Admin Control Room for verification.")
            onComplete(true, "'${sub.productName}' uploaded to Admin Control Room Staging (NOT yet on Supabase Cloud) for Admin verification.")
        }
    }

    fun submitPartnerProductsBatchToAdminStaging(
        partnerId: String,
        items: List<PartnerProductSubmission>,
        onComplete: (Boolean, String) -> Unit
    ) {
        val partner = _partnerOrganizations.value.find { it.id == partnerId }
        if (partner == null) {
            onComplete(false, "Partner organization not found.")
            return
        }
        if (partner.status != PartnerAgreementStatus.FINALIZED) {
            onComplete(false, "MOU must be finalized by Shoppapp before uploading batch products.")
            return
        }
        if (partner.isCatalogLocked) {
            onComplete(false, "Partner Catalog Lock is active. Request Admin unlock first.")
            return
        }
        if (items.isEmpty()) {
            onComplete(false, "Add at least one product to the partner batch queue first.")
            return
        }
        if (allProducts.value.size + items.size > MAX_CATALOG_CAPACITY) {
            onComplete(false, "Batch exceeds maximum catalog capacity of $MAX_CATALOG_CAPACITY items.")
            return
        }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val preparedSubs = items.map { draft ->
                val localImg = if (draft.imageUrl.isNotBlank()) {
                    repository.persistLocalPartnerStagingImage(partnerId, draft.imageUrl)
                } else ""
                val idLabel = draft.partnerIdentifierLabel.ifBlank {
                    partner.partnerIdentifierLabel.ifBlank { "ID-${partner.id.takeLast(4)}" }
                }
                val idIcon = draft.partnerIdentifierIcon.ifBlank {
                    partner.partnerIdentifierIcon.ifBlank { "🏷️" }
                }
                draft.copy(
                    partnerId = partner.id,
                    partnerName = partner.businessName,
                    imageUrl = localImg,
                    status = PartnerSubmissionStatus.PENDING_ADMIN_VERIFICATION,
                    submittedAt = now,
                    partnerIdentifierLabel = idLabel,
                    partnerIdentifierIcon = idIcon
                )
            }
            val updated = preparedSubs + _partnerSubmissions.value
            _partnerSubmissions.value = updated
            persistPartnerSubmissions(updated)

            preparedSubs.forEach { sub ->
                val grossBatchValue = sub.sellingPrice * sub.quantity
                appendPartnerTransaction(
                    PartnerFolderTransaction(
                        partnerId = partner.id,
                        partnerName = partner.businessName,
                        type = PartnerTransactionType.PRODUCT_UPLOADED_TO_ADMIN,
                        productId = sub.id,
                        productName = sub.productName,
                        category = sub.category,
                        batchNumber = sub.batchNumber,
                        quantity = sub.quantity,
                        grossAmount = grossBatchValue,
                        commissionPercent = sub.commissionPercent,
                        commissionProfitAmount = grossBatchValue * (sub.commissionPercent / 100.0),
                        partnerNetAmount = grossBatchValue * (1.0 - sub.commissionPercent / 100.0),
                        note = "Batch Staged [${sub.partnerIdentifierIcon} ${sub.partnerIdentifierLabel}] (${sub.category})"
                    )
                )
            }
            pushPartnerLedgerAsync(preferLocal = true)
            onComplete(true, "Staged ${preparedSubs.size} product(s) across categories to Admin Control Room for verification.")
        }
    }

    fun updateStagedSubmissionDetails(
        submissionId: String,
        category: String,
        productName: String,
        brand: String,
        quantity: Int,
        sizesCsv: String,
        sellingPrice: Double,
        promoDiscountPercent: Int,
        commissionPercent: Double,
        batchNumber: String,
        adminNote: String
    ) {
        val updated = _partnerSubmissions.value.map { sub ->
            if (sub.id == submissionId) {
                sub.copy(
                    category = category,
                    productName = productName.trim(),
                    brand = brand.trim(),
                    quantity = quantity.coerceAtLeast(0),
                    sizesCsv = sizesCsv.trim().ifBlank { "Standard" },
                    sellingPrice = sellingPrice.coerceAtLeast(0.0),
                    promoDiscountPercent = promoDiscountPercent.coerceIn(0, 90),
                    commissionPercent = commissionPercent.coerceIn(0.5, 90.0),
                    batchNumber = batchNumber.trim(),
                    adminNote = adminNote.trim()
                )
            } else sub
        }
        _partnerSubmissions.value = updated
        persistPartnerSubmissions(updated)
        pushPartnerLedgerAsync(preferLocal = true)
    }

    fun verifyStagedPartnerProduct(submissionId: String, approve: Boolean, note: String = "") {
        var target: PartnerProductSubmission? = null
        val updated = _partnerSubmissions.value.map { sub ->
            if (sub.id == submissionId) {
                val nextStatus = if (approve) {
                    PartnerSubmissionStatus.VERIFIED_READY_FOR_CLOUD
                } else {
                    PartnerSubmissionStatus.REJECTED
                }
                val modified = sub.copy(
                    status = nextStatus,
                    verifiedAt = System.currentTimeMillis(),
                    adminNote = note.trim().ifBlank { sub.adminNote }
                )
                target = modified
                modified
            } else sub
        }
        _partnerSubmissions.value = updated
        persistPartnerSubmissions(updated)

        target?.let { sub ->
            if (approve) {
                val grossValue = sub.sellingPrice * sub.quantity
                appendPartnerTransaction(
                    PartnerFolderTransaction(
                        partnerId = sub.partnerId,
                        partnerName = sub.partnerName,
                        type = PartnerTransactionType.ADMIN_VERIFIED_PRODUCT,
                        productId = sub.id,
                        productName = sub.productName,
                        category = sub.category,
                        batchNumber = sub.batchNumber,
                        quantity = sub.quantity,
                        grossAmount = grossValue,
                        commissionPercent = sub.commissionPercent,
                        commissionProfitAmount = grossValue * (sub.commissionPercent / 100.0),
                        partnerNetAmount = grossValue * (1.0 - sub.commissionPercent / 100.0),
                        note = "Verified in Admin Control Room (${sub.commissionPercent}% fee). Ready for Supabase batch upload."
                    )
                )
            }
        }
        pushPartnerLedgerAsync(preferLocal = true)
    }

    fun verifyAllPendingForPartner(partnerId: String? = null) {
        val now = System.currentTimeMillis()
        val newlyVerified = mutableListOf<PartnerProductSubmission>()
        val updated = _partnerSubmissions.value.map { sub ->
            if (sub.status == PartnerSubmissionStatus.PENDING_ADMIN_VERIFICATION &&
                (partnerId == null || sub.partnerId == partnerId)
            ) {
                val next = sub.copy(
                    status = PartnerSubmissionStatus.VERIFIED_READY_FOR_CLOUD,
                    verifiedAt = now
                )
                newlyVerified.add(next)
                next
            } else sub
        }
        _partnerSubmissions.value = updated
        persistPartnerSubmissions(updated)
        newlyVerified.forEach { sub ->
            val grossValue = sub.sellingPrice * sub.quantity
            appendPartnerTransaction(
                PartnerFolderTransaction(
                    partnerId = sub.partnerId,
                    partnerName = sub.partnerName,
                    type = PartnerTransactionType.ADMIN_VERIFIED_PRODUCT,
                    productId = sub.id,
                    productName = sub.productName,
                    category = sub.category,
                    batchNumber = sub.batchNumber,
                    quantity = sub.quantity,
                    grossAmount = grossValue,
                    commissionPercent = sub.commissionPercent,
                    commissionProfitAmount = grossValue * (sub.commissionPercent / 100.0),
                    partnerNetAmount = grossValue * (1.0 - sub.commissionPercent / 100.0),
                    note = "Batch-verified in Admin Control Room"
                )
            )
        }
        pushPartnerLedgerAsync(preferLocal = true)
    }

    fun batchUploadPartnerProductsToSupabase(
        partnerId: String? = null,
        onComplete: (Boolean, String) -> Unit
    ) {
        val verifiedSubs = _partnerSubmissions.value.filter { sub ->
            sub.status == PartnerSubmissionStatus.VERIFIED_READY_FOR_CLOUD &&
                (partnerId == null || sub.partnerId == partnerId)
        }
        if (verifiedSubs.isEmpty()) {
            onComplete(false, "No verified partner products waiting for batch upload. Verify staged products first.")
            return
        }

        viewModelScope.launch {
            _isSupabaseBusy.value = true
            _cloudStatusMessage.value = "☁️ Uploading ${verifiedSubs.size} verified partner product(s) in batches to Supabase Cloud..."
            val now = System.currentTimeMillis()
            val mappedProducts = verifiedSubs.map { sub ->
                val sizes = sub.sizesCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.ifEmpty { listOf("Standard") }
                val existingProdId = sub.publishedProductId.ifBlank { "part-${sub.id.lowercase()}" }
                val partnerOrg = _partnerOrganizations.value.find { it.id == sub.partnerId }
                val resolvedIdLabel = sub.partnerIdentifierLabel.ifBlank { partnerOrg?.partnerIdentifierLabel.orEmpty() }
                val resolvedIdIcon = sub.partnerIdentifierIcon.ifBlank { partnerOrg?.partnerIdentifierIcon ?: "🏷️" }
                Product(
                    id = existingProdId,
                    title = sub.productName,
                    category = sub.category,
                    brand = sub.brand,
                    availableBrands = listOf(sub.brand),
                    availableSizes = sizes,
                    availableColors = sub.colors.ifEmpty { listOf(ProductColor("Default", "#1E40AF")) },
                    basePrice = sub.sellingPrice,
                    costPrice = sub.sellingPrice * (1.0 - (sub.commissionPercent / 100.0)),
                    discountPercent = sub.promoDiscountPercent,
                    stockQuantity = sub.quantity,
                    imageUrl = sub.imageUrl,
                    model3dType = when (sub.category.lowercase()) {
                        "shoes" -> "SNEAKER"
                        "electronics" -> "PHONE"
                        "bags" -> "BAG"
                        "beverages" -> "BOTTLE"
                        "beauty product" -> "COSMETIC"
                        else -> "BOX"
                    },
                    description = "${sub.description}\n[Partner: ${sub.partnerName} | Batch: ${sub.batchNumber}]".trim(),
                    sku = sub.partnerProductId.ifBlank { "PRT-${sub.id.takeLast(6)}" },
                    createdAt = now,
                    partnerId = sub.partnerId,
                    partnerName = sub.partnerName,
                    partnerCommissionPercent = sub.commissionPercent,
                    partnerBatchId = sub.batchNumber,
                    isCatalogLocked = partnerOrg?.isCatalogLocked == true,
                    partnerIdentifierLabel = resolvedIdLabel,
                    partnerIdentifierIcon = resolvedIdIcon,
                    partnerProductId = sub.partnerProductId.ifBlank { "PRT-${sub.id.takeLast(6)}" },
                    isBargainActive = sub.isBargainActive && (partnerOrg?.bargainAgreed != false),
                    isPromoActive = sub.isPromoActive && (partnerOrg?.promoAgreed != false),
                    isLoyaltyActive = sub.isLoyaltyActive && (partnerOrg?.loyaltyAgreed == true),
                    expiryMonthsRemaining = sub.expiryMonthsRemaining.coerceAtLeast(1),
                    sourcingOrigin = sub.sourcingOrigin
                )
            }

            val uploadRes = repository.uploadPartnerBatchToCloud(mappedProducts)
            _isSupabaseBusy.value = false
            uploadRes.fold(
                onSuccess = { (cloudCount, syncedList) ->
                    val syncedByProdId = syncedList.associateBy { it.id }
                    val subToProdId = verifiedSubs.indices.associate { idx ->
                        verifiedSubs[idx].id to mappedProducts[idx].id
                    }
                    val updatedSubs = _partnerSubmissions.value.map { sub ->
                        val pubId = subToProdId[sub.id]
                        if (pubId != null) {
                            val syncedProd = syncedByProdId[pubId]
                            sub.copy(
                                status = PartnerSubmissionStatus.UPLOADED_TO_SUPABASE,
                                publishedProductId = pubId,
                                imageUrl = syncedProd?.imageUrl ?: sub.imageUrl,
                                uploadedToCloudAt = now
                            )
                        } else sub
                    }
                    _partnerSubmissions.value = updatedSubs
                    persistPartnerSubmissions(updatedSubs)

                    verifiedSubs.forEach { sub ->
                        val grossValue = sub.sellingPrice * sub.quantity
                        appendPartnerTransaction(
                            PartnerFolderTransaction(
                                partnerId = sub.partnerId,
                                partnerName = sub.partnerName,
                                type = PartnerTransactionType.BATCH_UPLOADED_TO_SUPABASE,
                                productId = subToProdId[sub.id] ?: sub.id,
                                productName = sub.productName,
                                category = sub.category,
                                batchNumber = sub.batchNumber,
                                quantity = sub.quantity,
                                grossAmount = grossValue,
                                commissionPercent = sub.commissionPercent,
                                commissionProfitAmount = grossValue * (sub.commissionPercent / 100.0),
                                partnerNetAmount = grossValue * (1.0 - sub.commissionPercent / 100.0),
                                note = if (cloudCount > 0) "Synced to Supabase Cloud & live catalog (${sub.category})" else "Published to local catalog (Link Supabase to push to remote cloud)"
                            )
                        )
                    }
                    pushPartnerLedgerAsync(preferLocal = true)

                    val msg = if (cloudCount > 0) {
                        "✅ Uploaded batch of $cloudCount verified partner product(s) to Supabase Cloud & live catalog!"
                    } else {
                        "⚠️ Published ${verifiedSubs.size} product(s) to catalog locally (Link Supabase Cloud to sync across all devices)."
                    }
                    _cloudStatusMessage.value = msg
                    voiceManager.speakText("Batch upload complete. ${verifiedSubs.size} partner products are now live in catalog.")
                    onComplete(true, msg)
                },
                onFailure = { err ->
                    val msg = "❌ Batch upload error: ${err.message}"
                    _cloudStatusMessage.value = msg
                    onComplete(false, msg)
                }
            )
        }
    }

    fun resolvePartnerFolderForCart(cartItems: List<CartItem>): PartnerOrganization? {
        val firstPartnerId = cartItems.firstOrNull { it.product.partnerId.isNotBlank() }?.product?.partnerId
            ?: return null
        return _partnerOrganizations.value.find { it.id == firstPartnerId }
    }

    private fun recordPartnerOrderTransactionsAndAlerts(
        order: Order,
        partnerItems: List<CartItem>,
        eventType: PartnerTransactionType,
        discountFactor: Double = 1.0,
        creditPartnerTotals: Boolean = true
    ) {
        val groupedByPartner = partnerItems.groupBy { it.product.partnerId }
        val naira = java.text.NumberFormat.getCurrencyInstance(java.util.Locale("en", "NG")).apply {
            maximumFractionDigits = 0
        }
        val storeAcct = _storeProfile.value.extraBankAccountNumber
            .ifBlank { "Paystack Settlement" }

        groupedByPartner.forEach { (partnerId, pItems) ->
            val partnerOrg = _partnerOrganizations.value.find { it.id == partnerId }
            val partnerName = partnerOrg?.businessName ?: pItems.firstOrNull()?.product?.partnerName ?: "Partner Business"
            val totalQty = pItems.sumOf { it.quantity }
            val grossAmt = pItems.sumOf { (it.unitPrice * it.quantity) * discountFactor }
            val commissionProfit = pItems.sumOf {
                ((it.unitPrice * it.quantity) * discountFactor) * (it.product.partnerCommissionPercent.coerceIn(0.0, 95.0) / 100.0)
            }
            val partnerNet = (grossAmt - commissionProfit).coerceAtLeast(0.0)
            val avgPct = if (grossAmt > 0.0) (commissionProfit / grossAmt) * 100.0 else (partnerOrg?.stipulatedCommissionPercent ?: 10.0)
            val itemTitles = pItems.joinToString(", ") { "${it.quantity}x ${it.product.title}" }
            val partnerAcct = partnerOrg?.paystackAccountNumber?.ifBlank { partnerOrg.paystackSubaccountCode }
                ?.ifBlank { "Partner Paystack Account" } ?: "Partner Paystack Account"

            val txn = PartnerFolderTransaction(
                partnerId = partnerId,
                partnerName = partnerName,
                type = eventType,
                productId = pItems.firstOrNull()?.product?.id ?: "",
                productName = itemTitles,
                category = pItems.firstOrNull()?.product?.category ?: (partnerOrg?.primaryCategory ?: ""),
                batchNumber = pItems.firstOrNull()?.product?.partnerBatchId ?: "",
                quantity = totalQty,
                grossAmount = grossAmt,
                commissionPercent = Math.round(avgPct * 10.0) / 10.0,
                commissionProfitAmount = commissionProfit,
                partnerNetAmount = partnerNet,
                orderId = order.orderId,
                customerName = order.customerName,
                customerPhone = order.customerPhone,
                paymentMethod = order.paymentMethod.title,
                paymentAccount = "Shoppapp ($storeAcct): ${naira.format(commissionProfit)} | Partner ($partnerAcct): ${naira.format(partnerNet)}",
                paymentReference = order.paymentReference,
                receiptImageUrl = order.receiptImageUrl,
                alertSentToAdmin = true,
                alertSentToPartner = true,
                timestamp = System.currentTimeMillis(),
                note = "Auto-Split: ${String.format(java.util.Locale.US, "%.1f", avgPct)}% (${naira.format(commissionProfit)}) -> Shoppapp | Balance (${naira.format(partnerNet)}) -> $partnerName"
            )
            appendPartnerTransaction(txn)
            if (creditPartnerTotals && markPartnerOrderKeyCredited(order.orderId, partnerId)) {
                val updatedOrgs = _partnerOrganizations.value.map { org ->
                    if (org.id == partnerId) {
                        org.copy(
                            totalAutoDeducted247Share = org.totalAutoDeducted247Share + commissionProfit,
                            totalAutoPartnerNetDeposited = org.totalAutoPartnerNetDeposited + partnerNet
                        )
                    } else org
                }
                _partnerOrganizations.value = updatedOrgs
                persistPartnerOrganizations(updatedOrgs)
            }
            _latestPartnerPaymentAlert.value = txn
            ShopNotificationHelper.notifyPartnerPaymentAlert(
                context = getApplication(),
                partnerName = partnerName,
                orderId = order.orderId,
                grossAmountText = naira.format(grossAmt),
                commissionProfitText = naira.format(commissionProfit),
                partnerPayoutText = naira.format(partnerNet),
                paymentAccount = txn.paymentAccount
            )
        }
        pushPartnerLedgerAsync(preferLocal = true)
    }

    private fun creditPendingPartnerSharesForOrder(
        orderId: String,
        portalRef: String = "",
        orderFallback: Order? = null
    ) {
        if (orderId.isBlank()) return
        val pendingAlerts = _partnerTransactions.value.filter {
            it.orderId == orderId && it.type == PartnerTransactionType.CUSTOMER_ORDER_PAYMENT_ALERT
        }
        val naira = java.text.NumberFormat.getCurrencyInstance(java.util.Locale("en", "NG")).apply {
            maximumFractionDigits = 0
        }
        var orgsChanged = false
        var currentOrgs = _partnerOrganizations.value

        if (pendingAlerts.isNotEmpty()) {
            pendingAlerts.groupBy { it.partnerId }.forEach { (partnerId, txns) ->
                if (partnerId.isBlank()) return@forEach
                val alreadyConfirmedSale = _partnerTransactions.value.any {
                    it.orderId == orderId &&
                        it.partnerId == partnerId &&
                        it.type == PartnerTransactionType.ORDER_CONFIRMED_SALE
                }
                val shareAmt = txns.sumOf { it.commissionProfitAmount }
                val netAmt = txns.sumOf { it.partnerNetAmount }
                val grossAmt = txns.sumOf { it.grossAmount }
                val sample = txns.first()
                if (markPartnerOrderKeyCredited(orderId, partnerId)) {
                    currentOrgs = currentOrgs.map { org ->
                        if (org.id == partnerId) {
                            org.copy(
                                totalAutoDeducted247Share = org.totalAutoDeducted247Share + shareAmt,
                                totalAutoPartnerNetDeposited = org.totalAutoPartnerNetDeposited + netAmt
                            )
                        } else org
                    }
                    orgsChanged = true
                }
                if (!alreadyConfirmedSale) {
                    val confirmedTxn = PartnerFolderTransaction(
                        partnerId = partnerId,
                        partnerName = sample.partnerName,
                        type = PartnerTransactionType.ORDER_CONFIRMED_SALE,
                        productId = sample.productId,
                        productName = txns.joinToString(", ") { it.productName }.take(120),
                        category = sample.category,
                        batchNumber = sample.batchNumber,
                        quantity = txns.sumOf { it.quantity },
                        grossAmount = grossAmt,
                        commissionPercent = sample.commissionPercent,
                        commissionProfitAmount = shareAmt,
                        partnerNetAmount = netAmt,
                        orderId = orderId,
                        customerName = sample.customerName,
                        customerPhone = sample.customerPhone,
                        paymentMethod = sample.paymentMethod,
                        paymentAccount = sample.paymentAccount,
                        paymentReference = portalRef.ifBlank { sample.paymentReference },
                        receiptImageUrl = sample.receiptImageUrl,
                        alertSentToAdmin = true,
                        alertSentToPartner = true,
                        note = "Confirmed Sale Settlement: ${portalRef.ifBlank { "Payment Confirmed" }}"
                    )
                    appendPartnerTransaction(confirmedTxn)
                    _latestPartnerPaymentAlert.value = confirmedTxn
                    ShopNotificationHelper.notifyPartnerPaymentAlert(
                        context = getApplication(),
                        partnerName = confirmedTxn.partnerName,
                        orderId = orderId,
                        grossAmountText = naira.format(grossAmt),
                        commissionProfitText = naira.format(shareAmt),
                        partnerPayoutText = naira.format(netAmt),
                        paymentAccount = confirmedTxn.paymentAccount
                    )
                }
            }
        } else if (orderFallback != null && orderFallback.partnerSplits.isNotEmpty()) {
            orderFallback.partnerSplits.forEach { sp ->
                val partnerId = sp.partnerId
                if (partnerId.isBlank()) return@forEach
                val partnerOrg = currentOrgs.find { it.id == partnerId }
                val commPct = sp.commissionPercent
                val shareAmt = sp.adminCommissionAmount
                val netAmt = sp.partnerNetAmount
                if (markPartnerOrderKeyCredited(orderId, partnerId)) {
                    currentOrgs = currentOrgs.map { org ->
                        if (org.id == partnerId) {
                            org.copy(
                                totalAutoDeducted247Share = org.totalAutoDeducted247Share + shareAmt,
                                totalAutoPartnerNetDeposited = org.totalAutoPartnerNetDeposited + netAmt
                            )
                        } else org
                    }
                    orgsChanged = true
                }
                val alreadyConfirmedSale = _partnerTransactions.value.any {
                    it.orderId == orderId &&
                        it.partnerId == partnerId &&
                        it.type == PartnerTransactionType.ORDER_CONFIRMED_SALE
                }
                if (!alreadyConfirmedSale) {
                    val confirmedTxn = PartnerFolderTransaction(
                        partnerId = partnerId,
                        partnerName = sp.partnerName.ifBlank { partnerOrg?.businessName ?: "Partner" },
                        type = PartnerTransactionType.ORDER_CONFIRMED_SALE,
                        productName = sp.itemsSummary.ifBlank { orderFallback.itemsSummary.replace("\n", " | ") }.take(120),
                        category = partnerOrg?.primaryCategory ?: "",
                        quantity = sp.itemCount.coerceAtLeast(1),
                        grossAmount = sp.grossAmount,
                        commissionPercent = commPct,
                        commissionProfitAmount = shareAmt,
                        partnerNetAmount = netAmt,
                        orderId = orderFallback.orderId,
                        customerName = orderFallback.customerName,
                        customerPhone = orderFallback.customerPhone,
                        paymentMethod = orderFallback.paymentMethod.title,
                        paymentAccount = orderFallback.paymentAccount,
                        paymentReference = portalRef.ifBlank { orderFallback.paymentReference },
                        receiptImageUrl = orderFallback.receiptImageUrl,
                        alertSentToAdmin = true,
                        alertSentToPartner = true,
                        note = "Confirmed Sale Settlement: ${portalRef.ifBlank { "Payment Confirmed" }}"
                    )
                    appendPartnerTransaction(confirmedTxn)
                    _latestPartnerPaymentAlert.value = confirmedTxn
                }
            }
        } else if (orderFallback != null && orderFallback.partnerId.isNotBlank()) {
            val partnerId = orderFallback.partnerId
            val partnerOrg = currentOrgs.find { it.id == partnerId }
            val partnerProd = allProducts.value.filter { it.partnerId == partnerId }
            val commPct = partnerProd.firstOrNull()?.partnerCommissionPercent
                ?: partnerOrg?.stipulatedCommissionPercent
                ?: 10.0
            val shareAmt = orderFallback.partnerCommissionAmount.takeIf { it > 0.0 }
                ?: (orderFallback.totalAmount * (commPct / 100.0))
            val netAmt = orderFallback.partnerNetPayout.takeIf { it > 0.0 }
                ?: (orderFallback.totalAmount - shareAmt).coerceAtLeast(0.0)
            if (markPartnerOrderKeyCredited(orderId, partnerId)) {
                currentOrgs = currentOrgs.map { org ->
                    if (org.id == partnerId) {
                        org.copy(
                            totalAutoDeducted247Share = org.totalAutoDeducted247Share + shareAmt,
                            totalAutoPartnerNetDeposited = org.totalAutoPartnerNetDeposited + netAmt
                        )
                    } else org
                }
                orgsChanged = true
            }
            val alreadyConfirmedSale = _partnerTransactions.value.any {
                it.orderId == orderId &&
                    it.partnerId == partnerId &&
                    it.type == PartnerTransactionType.ORDER_CONFIRMED_SALE
            }
            if (!alreadyConfirmedSale) {
                val confirmedTxn = PartnerFolderTransaction(
                    partnerId = partnerId,
                    partnerName = orderFallback.partnerName.ifBlank { partnerOrg?.businessName ?: "Partner" },
                    type = PartnerTransactionType.ORDER_CONFIRMED_SALE,
                    productName = orderFallback.itemsSummary.replace("\n", " | ").take(120),
                    category = partnerOrg?.primaryCategory ?: "",
                    quantity = 1,
                    grossAmount = orderFallback.totalAmount,
                    commissionPercent = commPct,
                    commissionProfitAmount = shareAmt,
                    partnerNetAmount = netAmt,
                    orderId = orderFallback.orderId,
                    customerName = orderFallback.customerName,
                    customerPhone = orderFallback.customerPhone,
                    paymentMethod = orderFallback.paymentMethod.title,
                    paymentAccount = orderFallback.paymentAccount,
                    paymentReference = portalRef.ifBlank { orderFallback.paymentReference },
                    receiptImageUrl = orderFallback.receiptImageUrl,
                    alertSentToAdmin = true,
                    alertSentToPartner = true,
                    note = "Confirmed Sale Settlement: ${portalRef.ifBlank { "Payment Confirmed" }}"
                )
                appendPartnerTransaction(confirmedTxn)
                _latestPartnerPaymentAlert.value = confirmedTxn
                ShopNotificationHelper.notifyPartnerPaymentAlert(
                    context = getApplication(),
                    partnerName = confirmedTxn.partnerName,
                    orderId = orderFallback.orderId,
                    grossAmountText = naira.format(confirmedTxn.grossAmount),
                    commissionProfitText = naira.format(confirmedTxn.commissionProfitAmount),
                    partnerPayoutText = naira.format(confirmedTxn.partnerNetAmount),
                    paymentAccount = confirmedTxn.paymentAccount
                )
            }
        }

        if (orgsChanged) {
            _partnerOrganizations.value = currentOrgs
            persistPartnerOrganizations(currentOrgs)
        }
        pushPartnerLedgerAsync(preferLocal = true)
    }

    fun togglePartnerCatalogLock(
        partnerId: String,
        lock: Boolean,
        reason: String = "",
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        val partner = _partnerOrganizations.value.find { it.id == partnerId }
        if (partner == null) {
            onComplete?.invoke(false, "Partner organization not found.")
            return
        }
        if (partner.status == PartnerAgreementStatus.TERMINATED) {
            onComplete?.invoke(false, "Contract was terminated and products deleted.")
            return
        }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val updatedOrgs = _partnerOrganizations.value.map { org ->
                if (org.id == partnerId) {
                    org.copy(
                        isCatalogLocked = lock,
                        catalogLockedAt = if (lock) now else 0L
                    )
                } else org
            }
            _partnerOrganizations.value = updatedOrgs
            persistPartnerOrganizations(updatedOrgs)

            // Sync product lock state to Room & Supabase Cloud
            val lockRes = repository.setPartnerProductsCatalogLocked(partnerId, lock)
            val affectedCount = lockRes.getOrDefault(0)

            // If locking, also strip any cart items belonging to this partner so customers cannot check out
            if (lock) {
                _cartItems.value = _cartItems.value.filterNot { it.product.partnerId == partnerId }
            }

            appendPartnerTransaction(
                PartnerFolderTransaction(
                    partnerId = partner.id,
                    partnerName = partner.businessName,
                    type = if (lock) PartnerTransactionType.CATALOG_LOCKED_HOSTING_ENDED else PartnerTransactionType.HOSTING_CONTRACT_RENEWED,
                    category = partner.primaryCategory,
                    quantity = affectedCount,
                    alertSentToAdmin = true,
                    alertSentToPartner = true,
                    timestamp = now,
                    note = reason.trim().ifBlank {
                        if (lock) "Hosting period ended — Admin activated Catalog Lock (products displayed, Add-to-Cart disabled)"
                        else "Admin unlocked Catalog Lock — Add-to-Cart re-enabled"
                    }
                )
            )
            pushPartnerLedgerAsync(preferLocal = true)
            val msg = if (lock) {
                "🔒 Catalog Lock enabled for ${partner.businessName} ($affectedCount SKU(s) still displayed; Add-to-Cart disabled)."
            } else {
                "🔓 Catalog Unlocked for ${partner.businessName} ($affectedCount SKU(s) active for customer Add-to-Cart)."
            }
            voiceManager.speakText(
                if (lock) "Catalog locked for ${partner.businessName}. Products remain visible with Add to Cart disabled."
                else "Catalog unlocked for ${partner.businessName}. Customers can now add items to cart."
            )
            onComplete?.invoke(true, msg)
        }
    }

    fun renewPartnerHostingContract(
        partnerId: String,
        newDuration: String,
        monthlyFeeOverride: Double? = null,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        val partner = _partnerOrganizations.value.find { it.id == partnerId }
        if (partner == null) {
            onComplete?.invoke(false, "Partner organization not found.")
            return
        }
        if (partner.status == PartnerAgreementStatus.TERMINATED) {
            onComplete?.invoke(false, "Cannot renew a permanently terminated contract.")
            return
        }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val cleanDuration = newDuration.trim().ifBlank { partner.hostingDuration }
            val durationDays = parseHostingDurationDays(cleanDuration)
            val resolvedFee = (monthlyFeeOverride ?: partner.monthlyHostingPayment).coerceAtLeast(0.0)
            val renewCycles = partner.hostingCyclesBilled + (if (resolvedFee > 0.0) 1 else 0)
            val renewFeeTotal = partner.totalHostingFeesAutoDeducted + resolvedFee

            val updatedOrgs = _partnerOrganizations.value.map { org ->
                if (org.id == partnerId) {
                    org.copy(
                        status = PartnerAgreementStatus.FINALIZED,
                        isCatalogLocked = false,
                        catalogLockedAt = 0L,
                        hostingDuration = cleanDuration,
                        monthlyHostingPayment = resolvedFee,
                        hostingContractStartAt = now,
                        hostingContractEndAt = now + durationDays * 86_400_000L,
                        lastHostingBillingAt = if (resolvedFee > 0.0) now else org.lastHostingBillingAt,
                        nextHostingBillingDueAt = now + THIRTY_DAYS_MS,
                        hostingCyclesBilled = renewCycles,
                        totalHostingFeesAutoDeducted = renewFeeTotal
                    )
                } else org
            }
            _partnerOrganizations.value = updatedOrgs
            persistPartnerOrganizations(updatedOrgs)

            val unlockRes = repository.setPartnerProductsCatalogLocked(partnerId, false)
            val unlockedCount = unlockRes.getOrDefault(0)
            val targetStoreAccount = _storeProfile.value.extraBankAccountNumber
                .ifBlank { "Paystack Settlement Account" }
            val partnerAcct = partner.paystackAccountNumber.ifBlank { partner.paystackSubaccountCode }
                .ifBlank { "Partner Paystack Settlement" }

            appendPartnerTransaction(
                PartnerFolderTransaction(
                    partnerId = partner.id,
                    partnerName = partner.businessName,
                    type = PartnerTransactionType.HOSTING_CONTRACT_RENEWED,
                    category = partner.primaryCategory,
                    quantity = unlockedCount,
                    grossAmount = resolvedFee,
                    commissionProfitAmount = resolvedFee,
                    partnerNetAmount = 0.0,
                    paymentMethod = "Contract Renewal & 30-Day Hosting Cycle #$renewCycles",
                    paymentAccount = "$partnerAcct → $targetStoreAccount",
                    alertSentToAdmin = true,
                    alertSentToPartner = true,
                    timestamp = now,
                    note = "Renewed hosting ($cleanDuration) & unlocked $unlockedCount SKU(s)"
                )
            )
            pushPartnerLedgerAsync(preferLocal = true)
            val msg = "🔓 Contract renewed for ${partner.businessName} ($cleanDuration)! Catalog unlocked & $unlockedCount SKU(s) reactivated."
            voiceManager.speakText("Hosting contract renewed and catalog unlocked for ${partner.businessName}.")
            onComplete?.invoke(true, msg)
        }
    }

    fun terminatePartnerContractAndDeleteAll(
        partnerId: String,
        reason: String = "Hosting contract terminated at end of period",
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        val partner = _partnerOrganizations.value.find { it.id == partnerId }
        if (partner == null) {
            onComplete?.invoke(false, "Partner organization not found.")
            return
        }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val extraImages = _partnerSubmissions.value
                .filter { it.partnerId == partnerId }
                .map { it.imageUrl }
                .filter { it.isNotBlank() }

            val deleteRes = repository.deletePartnerProductsAndImages(partnerId, extraImages)
            val deletedCount = deleteRes.getOrDefault(0)

            _cartItems.value = _cartItems.value.filterNot { it.product.partnerId == partnerId }

            val updatedSubs = _partnerSubmissions.value.map { sub ->
                if (sub.partnerId == partnerId) {
                    sub.copy(
                        status = PartnerSubmissionStatus.REJECTED,
                        imageUrl = "",
                        publishedProductId = "",
                        adminNote = "Deleted outright — Contract Terminated"
                    )
                } else sub
            }
            _partnerSubmissions.value = updatedSubs
            persistPartnerSubmissions(updatedSubs)

            val updatedOrgs = _partnerOrganizations.value.map { org ->
                if (org.id == partnerId) {
                    org.copy(
                        status = PartnerAgreementStatus.TERMINATED,
                        isCatalogLocked = true,
                        catalogLockedAt = now
                    )
                } else org
            }
            _partnerOrganizations.value = updatedOrgs
            persistPartnerOrganizations(updatedOrgs)

            appendPartnerTransaction(
                PartnerFolderTransaction(
                    partnerId = partner.id,
                    partnerName = partner.businessName,
                    type = PartnerTransactionType.CONTRACT_TERMINATED_DELETED,
                    category = partner.primaryCategory,
                    quantity = deletedCount,
                    alertSentToAdmin = true,
                    alertSentToPartner = true,
                    timestamp = now,
                    note = "${reason.trim().ifBlank { "Contract Terminated" }} • Deleted $deletedCount product(s) & all images outright."
                )
            )
            pushPartnerLedgerAsync(preferLocal = true)
            val msg = "🗑️ Contract terminated for ${partner.businessName}. Deleted $deletedCount live product(s) & images outright."
            voiceManager.speakText("Partnership contract terminated for ${partner.businessName}. All product images and records deleted.")
            onComplete?.invoke(true, msg)
        }
    }

    fun authenticatePartnerPortal(identifier: String): PartnerOrganization? {
        val clean = identifier.trim()
        if (clean.isBlank()) return null
        val cleanDigits = clean.filter { it.isDigit() }
        return _partnerOrganizations.value.firstOrNull { org ->
            org.id.equals(clean, ignoreCase = true) ||
                org.businessName.equals(clean, ignoreCase = true) ||
                (cleanDigits.length >= 6 && org.ownerPhone.filter { it.isDigit() }.endsWith(cleanDigits.takeLast(10)))
        }
    }

    fun processPartnerOfflineSaleCart(
        partnerId: String,
        quantitiesByProductId: Map<String, Int>,
        note: String = "",
        onComplete: (Boolean, String) -> Unit
    ) {
        val partner = _partnerOrganizations.value.find { it.id == partnerId }
        if (partner == null) {
            onComplete(false, "Partner organization not found.")
            return
        }
        val cleanDeductions = quantitiesByProductId.filterValues { it > 0 }
        if (cleanDeductions.isEmpty()) {
            onComplete(false, "Add at least one sold product to the Offline Sale Cart first.")
            return
        }

        viewModelScope.launch {
            val partnerProds = allProducts.value.filter { it.partnerId == partnerId }
            val matchedMap = mutableMapOf<String, Pair<Product, Int>>()
            cleanDeductions.forEach { (pid, requestedQty) ->
                val prod = partnerProds.find { it.id == pid }
                if (prod != null && prod.stockQuantity > 0) {
                    val safeQty = requestedQty.coerceIn(1, prod.stockQuantity)
                    matchedMap[pid] = prod to safeQty
                }
            }
            if (matchedMap.isEmpty()) {
                onComplete(false, "Selected partner product(s) are out of stock or not found.")
                return@launch
            }

            val qtyMap = matchedMap.mapValues { it.value.second }
            val res = repository.deductPartnerProductsStock(qtyMap)
            if (res.isFailure) {
                onComplete(false, res.exceptionOrNull()?.message ?: "Failed updating online inventory.")
                return@launch
            }

            val now = System.currentTimeMillis()
            val totalRemoved = matchedMap.values.sumOf { it.second }
            val totalRetailValue = matchedMap.values.sumOf { (p, q) -> p.basePrice * q }
            val summaryNames = matchedMap.values.joinToString(", ") { (p, q) -> "${q}x ${p.title}" }
            // Enforce usual automated per-product MOU percentage split on partner self-removal
            val totalCommissionAmt = matchedMap.values.sumOf { (p, q) ->
                val effPct = p.partnerCommissionPercent.takeIf { it > 0.0 } ?: partner.stipulatedCommissionPercent
                (p.basePrice * q) * (effPct.coerceIn(0.0, 95.0) / 100.0)
            }
            val totalPartnerNetAmt = (totalRetailValue - totalCommissionAmt).coerceAtLeast(0.0)
            val weightedCommPct = if (totalRetailValue > 0.0) {
                Math.round((totalCommissionAmt / totalRetailValue) * 1000.0) / 10.0
            } else {
                partner.stipulatedCommissionPercent
            }
            val naira = java.text.NumberFormat.getCurrencyInstance(java.util.Locale("en", "NG")).apply {
                maximumFractionDigits = 0
            }

            // Sync remaining quantities back into partnerSubmissions mirror for clean reporting
            val updatedSubs = _partnerSubmissions.value.map { sub ->
                val matchedEntry = matchedMap[sub.publishedProductId]
                if (matchedEntry != null) {
                    val newStock = (matchedEntry.first.stockQuantity - matchedEntry.second).coerceAtLeast(0)
                    sub.copy(quantity = newStock)
                } else sub
            }
            _partnerSubmissions.value = updatedSubs
            persistPartnerSubmissions(updatedSubs)

            val updatedOrgs = _partnerOrganizations.value.map { org ->
                if (org.id == partner.id) {
                    org.copy(
                        totalAutoDeducted247Share = org.totalAutoDeducted247Share + totalCommissionAmt,
                        totalAutoPartnerNetDeposited = org.totalAutoPartnerNetDeposited + totalPartnerNetAmt
                    )
                } else org
            }
            _partnerOrganizations.value = updatedOrgs
            persistPartnerOrganizations(updatedOrgs)

            val offlineTxn = PartnerFolderTransaction(
                partnerId = partner.id,
                partnerName = partner.businessName,
                type = PartnerTransactionType.PARTNER_OFFLINE_SALE_REMOVAL,
                productId = matchedMap.keys.firstOrNull().orEmpty(),
                productName = summaryNames,
                category = partner.primaryCategory,
                quantity = totalRemoved,
                grossAmount = totalRetailValue,
                commissionPercent = weightedCommPct,
                commissionProfitAmount = totalCommissionAmt,
                partnerNetAmount = totalPartnerNetAmt,
                paymentMethod = "Partner Offline Sale (Add-to-Cart MOU Split)",
                paymentAccount = "Shoppapp ${String.format(java.util.Locale.US, "%.1f", weightedCommPct)}%: ${naira.format(totalCommissionAmt)} | Partner Net: ${naira.format(totalPartnerNetAmt)}",
                alertSentToAdmin = true,
                alertSentToPartner = true,
                timestamp = now,
                note = buildString {
                    if (note.isNotBlank()) {
                        append(note.trim())
                        append(" • ")
                    }
                    append("Partner logged in & removed $totalRemoved unit(s) ($summaryNames). Automated per-product MOU % split applied: Shoppapp ${naira.format(totalCommissionAmt)} / Partner Net ${naira.format(totalPartnerNetAmt)}.")
                }
            )
            appendPartnerTransaction(offlineTxn)
            _latestPartnerPaymentAlert.value = offlineTxn
            ShopNotificationHelper.notifyPartnerPaymentAlert(
                context = getApplication(),
                partnerName = partner.businessName,
                orderId = "OFFLINE-${now.toString().takeLast(5)}",
                grossAmountText = naira.format(totalRetailValue),
                commissionProfitText = naira.format(totalCommissionAmt),
                partnerPayoutText = naira.format(totalPartnerNetAmt),
                paymentAccount = offlineTxn.paymentAccount
            )
            pushPartnerLedgerAsync(preferLocal = true)
            voiceManager.speakText("${partner.businessName} logged an offline sale removing $totalRemoved units; automated MOU percentage split applied.")
            onComplete(
                true,
                "✅ Removed $totalRemoved unit(s) ($summaryNames). Automated MOU Split applied: Shoppapp ${naira.format(totalCommissionAmt)} (${String.format(java.util.Locale.US, "%.1f", weightedCommPct)}%) | Partner Net ${naira.format(totalPartnerNetAmt)}."
            )
        }
    }

    fun submitPartnerProductQuantityRestock(
        partnerId: String,
        productId: String,
        updatedQuantity: Int,
        updatedExpiryMonths: Int = 12,
        restockNote: String = "",
        onComplete: (Boolean, String) -> Unit
    ) {
        val partner = _partnerOrganizations.value.find { it.id == partnerId }
        val product = allProducts.value.find { it.id == productId && it.partnerId == partnerId }
        if (partner == null || product == null) {
            onComplete(false, "Partner or hosted product not found.")
            return
        }
        if (partner.status != PartnerAgreementStatus.FINALIZED) {
            onComplete(false, "Partnership MOU must be finalized before submitting restock updates.")
            return
        }
        if (updatedQuantity <= 0) {
            onComplete(false, "Enter a restock quantity greater than 0.")
            return
        }
        val cleanExpiry = updatedExpiryMonths.coerceIn(1, 60)
        val cleanBatch = "RST-${java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US).format(java.util.Date())}"
        val noteDesc = restockNote.trim().ifBlank {
            "Quantity & expiry restock request for same brand (${product.brand})"
        }
        submitPartnerProductToAdminStaging(
            partnerId = partner.id,
            category = product.category,
            productName = product.title,
            brand = product.brand.ifBlank { partner.businessName },
            quantity = updatedQuantity,
            sizesCsv = product.availableSizes.joinToString(", ").ifBlank { "Standard" },
            colors = product.availableColors,
            sellingPrice = product.basePrice,
            promoDiscountPercent = product.discountPercent,
            commissionPercent = product.partnerCommissionPercent.takeIf { it > 0.0 } ?: partner.stipulatedCommissionPercent,
            pickedImageUriString = product.imageUrl,
            description = "$noteDesc\n${product.description}".trim(),
            batchNumber = cleanBatch,
            partnerProductId = product.partnerProductId.ifBlank { product.sku },
            isBargainActive = product.isBargainActive,
            isPromoActive = product.isPromoActive,
            isLoyaltyActive = product.isLoyaltyActive,
            expiryMonthsRemaining = cleanExpiry,
            publishedProductId = product.id
        ) { ok, msg ->
            if (ok) {
                onComplete(true, "✅ Restock update for '${product.title}' (${product.brand}) Qty $updatedQuantity (Expiry ${cleanExpiry}mo) sent to Admin Staging!")
            } else {
                onComplete(false, msg)
            }
        }
    }

    fun collectUnreportedOfflineSalePenalty(
        partnerId: String,
        productId: String,
        unreportedQty: Int,
        reason: String = "",
        onComplete: (Boolean, String) -> Unit
    ) {
        val partner = _partnerOrganizations.value.find { it.id == partnerId }
        val product = allProducts.value.find { it.id == productId && it.partnerId == partnerId }
        if (partner == null || product == null) {
            onComplete(false, "Partner or product not found.")
            return
        }
        val safeQty = unreportedQty.coerceAtLeast(1)
        viewModelScope.launch {
            val pct = product.partnerCommissionPercent.takeIf { it > 0.0 } ?: partner.stipulatedCommissionPercent
            val grossVal = product.basePrice * safeQty
            val accruedHostingFee = grossVal * (pct.coerceIn(0.5, 95.0) / 100.0)
            val now = System.currentTimeMillis()

            // Also remove any remaining unrecorded units from live stock if still present
            if (product.stockQuantity > 0) {
                repository.deductPartnerProductsStock(mapOf(product.id to safeQty.coerceAtMost(product.stockQuantity)))
            }

            val updatedOrgs = _partnerOrganizations.value.map { org ->
                if (org.id == partnerId) {
                    org.copy(
                        totalAccruedOfflinePenalty = org.totalAccruedOfflinePenalty + accruedHostingFee,
                        totalHostingFeesAutoDeducted = org.totalHostingFeesAutoDeducted + accruedHostingFee
                    )
                } else org
            }
            _partnerOrganizations.value = updatedOrgs
            persistPartnerOrganizations(updatedOrgs)

            val storeAcct = _storeProfile.value.extraBankAccountNumber
                .ifBlank { "Paystack Settlement Account" }
            val naira = java.text.NumberFormat.getCurrencyInstance(java.util.Locale("en", "NG")).apply {
                maximumFractionDigits = 0
            }

            appendPartnerTransaction(
                PartnerFolderTransaction(
                    partnerId = partner.id,
                    partnerName = partner.businessName,
                    type = PartnerTransactionType.UNREPORTED_OFFLINE_SALE_PENALTY,
                    productId = product.id,
                    productName = "${safeQty}x ${product.title}",
                    category = product.category,
                    quantity = safeQty,
                    grossAmount = grossVal,
                    commissionPercent = pct,
                    commissionProfitAmount = accruedHostingFee,
                    partnerNetAmount = 0.0,
                    paymentMethod = "Accrued Unit Hosting % Penalty Collection",
                    paymentAccount = "Credited to Shoppapp ($storeAcct)",
                    alertSentToAdmin = true,
                    alertSentToPartner = true,
                    timestamp = now,
                    note = reason.trim().ifBlank {
                        "Unreported offline sale of $safeQty x ${product.title}: Shoppapp exercised MOU right to collect ${String.format(java.util.Locale.US, "%.1f", pct)}% unit cost (${naira.format(accruedHostingFee)})."
                    }
                )
            )
            pushPartnerLedgerAsync(preferLocal = true)
            onComplete(true, "⚖️ Collected accrued ${String.format(java.util.Locale.US, "%.1f", pct)}% fee (${naira.format(accruedHostingFee)}) for unreported offline sale of $safeQty x ${product.title}.")
        }
    }

    // =========================================================================
    // STANDARD COMMERCIAL FEATURES (#2–#10): ADDRESSES, ZONES, RETURNS, LOYALTY, TICKETS, OFFLINE QUEUE
    // =========================================================================

    // #4 Saved Delivery Addresses
    private fun loadSavedAddresses(): List<SavedAddress> {
        val raw = adminPrefs.getString("saved_addresses_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                SavedAddress(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    label = obj.optString("label", "Home"),
                    recipientName = obj.optString("recipientName", ""),
                    phoneNumber = obj.optString("phoneNumber", ""),
                    streetAddress = obj.optString("streetAddress", ""),
                    stateZone = obj.optString("stateZone", "Lagos Mainland"),
                    isDefault = obj.optBoolean("isDefault", false),
                    pickupStationId = obj.optString("pickupStationId", ""),
                    pickupStationName = obj.optString("pickupStationName", ""),
                    pickupStationState = obj.optString("pickupStationState", "")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistSavedAddresses(list: List<SavedAddress>) {
        val arr = JSONArray()
        list.forEach { a ->
            arr.put(JSONObject().apply {
                put("id", a.id)
                put("label", a.label)
                put("recipientName", a.recipientName)
                put("phoneNumber", a.phoneNumber)
                put("streetAddress", a.streetAddress)
                put("stateZone", a.stateZone)
                put("isDefault", a.isDefault)
                put("pickupStationId", a.pickupStationId)
                put("pickupStationName", a.pickupStationName)
                put("pickupStationState", a.pickupStationState)
            })
        }
        adminPrefs.edit().putString("saved_addresses_json", arr.toString()).apply()
    }

    private val _savedAddresses = MutableStateFlow(loadSavedAddresses())
    val savedAddresses: StateFlow<List<SavedAddress>> = _savedAddresses.asStateFlow()

    fun saveSavedAddress(address: SavedAddress) {
        val clean = address.copy(
            label = address.label.trim().ifBlank { "Home" },
            recipientName = address.recipientName.trim(),
            phoneNumber = address.phoneNumber.trim(),
            streetAddress = address.streetAddress.trim(),
            stateZone = address.stateZone.trim().ifBlank { "Lagos Mainland" },
            pickupStationId = address.pickupStationId.trim(),
            pickupStationName = address.pickupStationName.trim(),
            pickupStationState = address.pickupStationState.trim()
        )
        val shouldBeDefault = clean.isDefault || _savedAddresses.value.isEmpty()
        val existingFiltered = _savedAddresses.value.filterNot { it.id == clean.id }.map {
            if (shouldBeDefault) it.copy(isDefault = false) else it
        }
        val updated = listOf(clean.copy(isDefault = shouldBeDefault)) + existingFiltered
        _savedAddresses.value = updated
        persistSavedAddresses(updated)
        if (shouldBeDefault) {
            saveCustomerDeliveryInfo(clean.recipientName, clean.phoneNumber, clean.streetAddress)
            if (clean.pickupStationId.isNotBlank()) {
                _pickupStations.value.firstOrNull { it.id == clean.pickupStationId && it.isActive }?.let {
                    selectPickupStation(it)
                }
            }
        }
    }

    fun deleteSavedAddress(addressId: String) {
        val remaining = _savedAddresses.value.filterNot { it.id == addressId }
        val fixed = if (remaining.isNotEmpty() && remaining.none { it.isDefault }) {
            remaining.mapIndexed { idx, a -> a.copy(isDefault = idx == 0) }
        } else remaining
        _savedAddresses.value = fixed
        persistSavedAddresses(fixed)
    }

    fun setDefaultSavedAddress(addressId: String) {
        val updated = _savedAddresses.value.map { it.copy(isDefault = it.id == addressId) }
        _savedAddresses.value = updated
        persistSavedAddresses(updated)
        updated.find { it.isDefault }?.let { def ->
            saveCustomerDeliveryInfo(def.recipientName, def.phoneNumber, def.streetAddress)
            selectDeliveryZone(DeliveryZoneHelper.findByName(def.stateZone))
            if (def.pickupStationId.isNotBlank()) {
                _pickupStations.value.firstOrNull { it.id == def.pickupStationId && it.isActive }?.let {
                    selectPickupStation(it)
                }
            }
        }
    }

    // #6 Delivery Zone Selector & Admin-Editable Zone Coverage
    private val _deliveryZones = MutableStateFlow(DeliveryZoneHelper.loadDeliveryZones(application))
    val deliveryZones: StateFlow<List<DeliveryZoneOption>> = _deliveryZones.asStateFlow()

    private val _deliveryZoneFeeLocks = MutableStateFlow(loadBooleanMapPrefs("delivery_zone_fee_locks_json"))
    val deliveryZoneFeeLocks: StateFlow<Map<String, Boolean>> = _deliveryZoneFeeLocks.asStateFlow()

    fun setDeliveryZoneFeeLocked(zoneId: String, locked: Boolean) {
        val next = _deliveryZoneFeeLocks.value.toMutableMap().apply { put(zoneId, locked) }
        _deliveryZoneFeeLocks.value = next
        persistBooleanMapPrefs("delivery_zone_fee_locks_json", next)
    }

    fun toggleDeliveryZoneFeeLock(zoneId: String): Boolean {
        val nextState = !(_deliveryZoneFeeLocks.value[zoneId] ?: false)
        setDeliveryZoneFeeLocked(zoneId, nextState)
        return nextState
    }

    private val _selectedDeliveryZone = MutableStateFlow(
        DeliveryZoneHelper.findByName(
            adminPrefs.getString("selected_delivery_zone_id", "zone_lagos_mainland"),
            _deliveryZones.value
        )
    )
    val selectedDeliveryZone: StateFlow<DeliveryZoneOption> = _selectedDeliveryZone.asStateFlow()

    fun selectDeliveryZone(zone: DeliveryZoneOption) {
        val latest = _deliveryZones.value.firstOrNull { it.id == zone.id } ?: zone
        _selectedDeliveryZone.value = latest
        adminPrefs.edit().putString("selected_delivery_zone_id", latest.id).apply()
    }

    fun updateDeliveryZoneConfig(
        id: String,
        zoneName: String,
        statesSummary: String,
        fee: Double,
        etaLabel: String,
        isPayOnArrivalCovered: Boolean
    ) {
        val cleanName = zoneName.trim()
        val cleanSummary = statesSummary.trim()
        val cleanFee = fee.coerceAtLeast(0.0)
        val cleanEta = etaLabel.trim().ifBlank { "24–48 Hours" }
        val updated = _deliveryZones.value.map { z ->
            if (z.id == id) {
                z.copy(
                    zoneName = cleanName.ifBlank { z.zoneName },
                    statesSummary = cleanSummary,
                    fee = cleanFee,
                    etaLabel = cleanEta,
                    isPayOnArrivalCovered = isPayOnArrivalCovered
                )
            } else z
        }
        _deliveryZones.value = updated
        DeliveryZoneHelper.saveDeliveryZones(getApplication(), updated)
        updated.firstOrNull { it.id == _selectedDeliveryZone.value.id }?.let {
            _selectedDeliveryZone.value = it
        }
        syncPayOnArrivalZonesFromDeliveryZones(updated)
    }

    fun toggleDeliveryZonePayOnArrivalCoverage(zoneId: String, isCovered: Boolean) {
        val updated = _deliveryZones.value.map { z ->
            if (z.id == zoneId) z.copy(isPayOnArrivalCovered = isCovered) else z
        }
        _deliveryZones.value = updated
        DeliveryZoneHelper.saveDeliveryZones(getApplication(), updated)
        updated.firstOrNull { it.id == _selectedDeliveryZone.value.id }?.let {
            _selectedDeliveryZone.value = it
        }
        syncPayOnArrivalZonesFromDeliveryZones(updated)
    }

    fun addDeliveryZone(
        zoneName: String,
        statesSummary: String,
        fee: Double,
        etaLabel: String,
        isPayOnArrivalCovered: Boolean = true
    ): DeliveryZoneOption? {
        val cleanName = zoneName.trim()
        if (cleanName.isBlank()) return null
        val created = DeliveryZoneOption(
            id = "zone_custom_${UUID.randomUUID().toString().take(6).lowercase()}",
            zoneName = cleanName,
            statesSummary = statesSummary.trim(),
            fee = fee.coerceAtLeast(0.0),
            etaLabel = etaLabel.trim().ifBlank { "24–48 Hours" },
            isPayOnArrivalCovered = isPayOnArrivalCovered
        )
        val updated = _deliveryZones.value + created
        _deliveryZones.value = updated
        DeliveryZoneHelper.saveDeliveryZones(getApplication(), updated)
        syncPayOnArrivalZonesFromDeliveryZones(updated)
        return created
    }

    private fun syncPayOnArrivalZonesFromDeliveryZones(zonesList: List<DeliveryZoneOption>) {
        if (_isPoaCoverageAreaLocked.value) return
        val tokens = linkedSetOf<String>()
        zonesList.filter { it.isPayOnArrivalCovered }.forEach { z ->
            if (z.zoneName.isNotBlank()) tokens.add(z.zoneName.trim())
            if (z.id == "zone_pickup") tokens.add("Pickup Station")
            z.statesSummary.split(",", "•", "&", "(", ")")
                .map { it.trim() }
                .filter { it.length >= 3 && !it.contains("Working Days", ignoreCase = true) && !it.contains("Paystack", ignoreCase = true) }
                .forEach { tokens.add(it) }
        }
        val mergedCsv = tokens.joinToString(", ")
        if (mergedCsv.isNotBlank()) {
            val current = _storeProfile.value
            val updatedProfile = current.copy(
                payOnArrivalEligibleZones = mergedCsv,
                updatedAt = System.currentTimeMillis()
            )
            _storeProfile.value = updatedProfile
            updateStoreProfile(updatedProfile, syncToCloud = true)
        }
    }

    // #9 Loyalty Points & Referral Program
    private fun loadLoyaltyAccount(): LoyaltyAccount {
        val raw = adminPrefs.getString("loyalty_account_json", null)
        if (raw.isNullOrBlank()) {
            val fresh = LoyaltyAccount()
            persistLoyaltyAccount(fresh)
            return fresh
        }
        return try {
            val obj = JSONObject(raw)
            LoyaltyAccount(
                pointsBalance = obj.optInt("pointsBalance", 0).coerceAtLeast(0),
                lifetimeEarnedPoints = obj.optInt("lifetimeEarnedPoints", 0).coerceAtLeast(0),
                referralCode = obj.optString("referralCode", "ODY-${UUID.randomUUID().toString().take(4).uppercase()}"),
                referredByCode = obj.optString("referredByCode", ""),
                referralBonusClaimed = obj.optBoolean("referralBonusClaimed", false),
                totalOrdersRewarded = obj.optInt("totalOrdersRewarded", 0).coerceAtLeast(0)
            )
        } catch (_: Exception) {
            LoyaltyAccount()
        }
    }

    private fun persistLoyaltyAccount(account: LoyaltyAccount) {
        val obj = JSONObject().apply {
            put("pointsBalance", account.pointsBalance)
            put("lifetimeEarnedPoints", account.lifetimeEarnedPoints)
            put("referralCode", account.referralCode)
            put("referredByCode", account.referredByCode)
            put("referralBonusClaimed", account.referralBonusClaimed)
            put("totalOrdersRewarded", account.totalOrdersRewarded)
        }
        adminPrefs.edit().putString("loyalty_account_json", obj.toString()).apply()
    }

    private val _loyaltyAccount = MutableStateFlow(loadLoyaltyAccount())
    val loyaltyAccount: StateFlow<LoyaltyAccount> = _loyaltyAccount.asStateFlow()

    private fun updateLoyaltyAfterOrder(pointsRedeemed: Int, orderTotalAmount: Double) {
        val cur = _loyaltyAccount.value
        val earned = (orderTotalAmount / 1000.0).toInt().coerceAtLeast(1)
        val safeRedeemed = pointsRedeemed.coerceIn(0, cur.pointsBalance)
        val updated = cur.copy(
            pointsBalance = (cur.pointsBalance - safeRedeemed + earned).coerceAtLeast(0),
            lifetimeEarnedPoints = cur.lifetimeEarnedPoints + earned,
            totalOrdersRewarded = cur.totalOrdersRewarded + 1
        )
        _loyaltyAccount.value = updated
        persistLoyaltyAccount(updated)
    }

    fun applyReferralCode(rawCode: String): Pair<Boolean, String> {
        val clean = rawCode.trim().uppercase()
        val cur = _loyaltyAccount.value
        if (clean.length < 5) return false to "Enter a valid referral code (e.g., ODY-XXXX)."
        if (clean.equals(cur.referralCode, ignoreCase = true)) {
            return false to "You cannot apply your own referral code."
        }
        if (cur.referralBonusClaimed) {
            return false to "Welcome referral bonus (${cur.referredByCode}) already claimed on this device."
        }
        val bonusPts = 100 // 100 pts = ₦5,000 loyalty value!
        val updated = cur.copy(
            pointsBalance = cur.pointsBalance + bonusPts,
            lifetimeEarnedPoints = cur.lifetimeEarnedPoints + bonusPts,
            referredByCode = clean,
            referralBonusClaimed = true
        )
        _loyaltyAccount.value = updated
        persistLoyaltyAccount(updated)
        return true to "Referral code $clean applied! +$bonusPts Loyalty Points (₦5,000 Checkout Credit) added."
    }

    // #4 Order Cancellation & Return/Refund Requests
    private fun loadReturnRequests(): List<ReturnRefundRequest> {
        val raw = adminPrefs.getString("return_requests_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                ReturnRefundRequest(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    orderId = obj.optString("orderId", ""),
                    customerId = obj.optString("customerId", ""),
                    customerName = obj.optString("customerName", "Customer"),
                    customerPhone = obj.optString("customerPhone", ""),
                    reason = obj.optString("reason", ""),
                    details = obj.optString("details", ""),
                    proofImageUrl = obj.optString("proofImageUrl", ""),
                    refundAmount = obj.optDouble("refundAmount", 0.0),
                    status = try {
                        ReturnRefundStatus.valueOf(obj.optString("status", ReturnRefundStatus.PENDING_REVIEW.name))
                    } catch (_: Exception) { ReturnRefundStatus.PENDING_REVIEW },
                    adminNote = obj.optString("adminNote", ""),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistReturnRequests(list: List<ReturnRefundRequest>) {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("orderId", r.orderId)
                put("customerId", r.customerId)
                put("customerName", r.customerName)
                put("customerPhone", r.customerPhone)
                put("reason", r.reason)
                put("details", r.details)
                put("proofImageUrl", r.proofImageUrl)
                put("refundAmount", r.refundAmount)
                put("status", r.status.name)
                put("adminNote", r.adminNote)
                put("createdAt", r.createdAt)
            })
        }
        adminPrefs.edit().putString("return_requests_json", arr.toString()).apply()
    }

    private val _returnRequests = MutableStateFlow(loadReturnRequests())
    val returnRequests: StateFlow<List<ReturnRefundRequest>> = _returnRequests.asStateFlow()

    fun cancelCustomerOrder(
        orderId: String,
        reason: String = "Cancelled by customer within 1-hour cancellation window",
        onComplete: (Boolean, String) -> Unit
    ) {
        val order = allOrders.value.find { it.orderId == orderId }
        if (order == null) {
            onComplete(false, "Order not found.")
            return
        }
        if (order.status == OrderStatus.OUT_FOR_DELIVERY || order.status == OrderStatus.DELIVERED || order.status == OrderStatus.CANCELLED) {
            onComplete(false, "Orders that are ${order.status.label} cannot be cancelled directly. Use Issue Found — Request Return & Refund within the 1-hour post-delivery escrow window.")
            return
        }
        if (!canModifyOrCancelOrderWithinOneHour(order)) {
            onComplete(false, "The 1-hour order cancellation window has expired. Order is locked for fulfillment; please contact Live Support or Request Return within 1 hour of OTP delivery.")
            return
        }
        viewModelScope.launch {
            val note = reason.trim().ifBlank { "Cancelled by customer within 1-hour window" }
            overriddenCancelOrderIds.add(orderId)
            val res = repository.updateOrderStatus(orderId, OrderStatus.CANCELLED, note)
            if (res.isSuccess) {
                var walletNote = ""
                if ((order.isCreditAlertConfirmed || order.escrowStatus == EscrowStatus.HELD || order.walletAmountUsed > 0.0) &&
                    order.totalAmount > 0.0 &&
                    (order.paymentMethod != PaymentMethod.CASH_ON_DELIVERY || order.walletAmountUsed > 0.0)
                ) {
                    val refundAmt = if (order.paymentMethod == PaymentMethod.CASH_ON_DELIVERY) order.walletAmountUsed else order.totalAmount
                    if (refundAmt > 0.0) {
                        creditInternalWalletRefund(
                            order = order,
                            refundAmountNaira = refundAmt,
                            reason = "Order Cancelled ($orderId): $note"
                        )
                        walletNote = " • ₦${refundAmt.toInt()} refunded to your Shoppapp Wallet!"
                    }
                }
                val updatedBatches = _orderPickupBatches.value.map { batch ->
                    if (batch.parentOrderId == orderId) {
                        batch.copy(milestoneStage = PickupMilestoneStage.CANCELLED_UNCOLLECTED)
                    } else batch
                }
                if (updatedBatches != _orderPickupBatches.value) {
                    _orderPickupBatches.value = updatedBatches
                    DeliveryZoneHelper.saveOrderPickupBatches(getApplication(), updatedBatches)
                }
                val cancelledOrder = order.copy(
                    status = OrderStatus.CANCELLED,
                    verificationNote = note,
                    statusUpdates = order.statusUpdates + StatusUpdate(
                        status = OrderStatus.CANCELLED,
                        timestamp = System.currentTimeMillis(),
                        note = note
                    )
                )
                if (_activeReceipt.value?.orderId == orderId) {
                    _activeReceipt.value = cancelledOrder
                }
                recordEscrowAuditLog(
                    orderId = orderId,
                    actorRole = "CUSTOMER",
                    actorId = order.customerId,
                    action = "ORDER_CANCELLED_WITHIN_1HR",
                    summary = "$note$walletNote"
                )
                dispatchUpdatedOrderReceiptOverridePush(
                    order = cancelledOrder,
                    isCancelled = true,
                    changeAuditSummary = "Order cancelled within 1-hour window ($note)",
                    refundNote = walletNote.removePrefix(" • ").trim()
                )
                if (!isOnline.value) {
                    enqueueOfflineAction(
                        type = OfflineActionType.CLOUD_INVENTORY_SYNC,
                        referenceId = orderId,
                        summary = "Sync Order Cancellation ($orderId)"
                    )
                }
                onComplete(true, "Order $orderId cancelled within 1-hour window and inventory restored$walletNote")
            } else {
                onComplete(false, res.exceptionOrNull()?.message ?: "Unable to cancel order.")
            }
        }
    }

    fun substituteOrModifyOrderWithinOneHour(
        orderId: String,
        substituteProduct: Product? = null,
        deliveryAddressOverride: String? = null,
        note: String = "",
        substituteItems: List<SubstitutedOrderItem> = emptyList(),
        onComplete: (Boolean, String) -> Unit
    ) {
        val order = allOrders.value.find { it.orderId == orderId }
        if (order == null) {
            onComplete(false, "Order not found.")
            return
        }
        if (!canModifyOrCancelOrderWithinOneHour(order)) {
            onComplete(false, "1-hour change/substitution window has expired and actions are now inactivated.")
            return
        }
        val effectiveItems: List<SubstitutedOrderItem> = when {
            substituteItems.isNotEmpty() -> substituteItems.filter { it.quantity > 0 }
            substituteProduct != null -> listOf(
                SubstitutedOrderItem(
                    product = substituteProduct,
                    quantity = 1,
                    selectedBrand = substituteProduct.brand,
                    selectedSize = substituteProduct.availableSizes.firstOrNull() ?: "Standard",
                    selectedColor = substituteProduct.availableColors.firstOrNull()?.name ?: "Default",
                    unitPrice = substituteProduct.calculatePrice()
                )
            )
            else -> emptyList()
        }
        val hasSubstitution = effectiveItems.isNotEmpty()
        if (hasSubstitution && !canSubstituteOrderWithinOneHour(order)) {
            onComplete(
                false,
                "Order item substitution within the 1-hour window is only available for Payment on Arrival (Doorstep / Pickup Station) orders — not Instant Online Payment."
            )
            return
        }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val cleanNewAddr = deliveryAddressOverride?.trim()?.takeIf { it.isNotBlank() }
            val nextAddr = if (cleanNewAddr != null) {
                val zoneTag = Regex("""(\[Delivery:[^\]]*])""").find(order.deliveryAddress)?.groupValues?.getOrNull(1).orEmpty()
                if (zoneTag.isNotBlank() && !cleanNewAddr.contains("[Delivery:")) "$cleanNewAddr $zoneTag" else cleanNewAddr
            } else {
                order.deliveryAddress
            }
            val extractedDeliveryFee = Regex("""\[Delivery:[^\]]*₦([\d,]+(?:\.\d+)?)\s*\)?\]""")
                .find(nextAddr)
                ?.groupValues
                ?.getOrNull(1)
                ?.replace(",", "")
                ?.toDoubleOrNull()
                ?: 0.0

            val previousTotal = order.totalAmount
            val substitutedProductsSubtotal = if (hasSubstitution) {
                effectiveItems.sumOf { it.lineTotal }
            } else 0.0
            val nextTotalAmount = if (hasSubstitution) {
                (substitutedProductsSubtotal + extractedDeliveryFee).coerceAtLeast(0.0)
            } else {
                order.totalAmount
            }
            val nextCostTotal = if (hasSubstitution) {
                effectiveItems.sumOf { it.product.costPrice * it.quantity.coerceAtLeast(1) }
            } else 0.0
            val nextProfit = if (hasSubstitution) {
                if (nextCostTotal > 0.0) (nextTotalAmount - nextCostTotal).coerceAtLeast(0.0) else nextTotalAmount * 0.15
            } else {
                order.profit
            }
            val nextSummary = if (hasSubstitution) {
                val lines = effectiveItems.joinToString(" + ") { item ->
                    val uFmt = String.format(Locale.US, "%,.0f", item.unitPrice)
                    val lFmt = String.format(Locale.US, "%,.0f", item.lineTotal)
                    val qty = item.quantity.coerceAtLeast(1)
                    if (qty > 1) {
                        "${qty}x ${item.product.title} (${item.selectedBrand}, ${item.selectedSize}, ${item.selectedColor}) @ ₦$uFmt = ₦$lFmt"
                    } else {
                        "1x ${item.product.title} (${item.selectedBrand}, ${item.selectedSize}, ${item.selectedColor}) @ ₦$uFmt"
                    }
                }
                "$lines [Substituted within 1h]"
            } else {
                order.itemsSummary
            }
            val prevFmt = "₦${String.format(Locale.US, "%,.0f", previousTotal)}"
            val nextFmt = "₦${String.format(Locale.US, "%,.0f", nextTotalAmount)}"
            val priceDeltaNote = if (hasSubstitution) {
                val delta = nextTotalAmount - previousTotal
                when {
                    delta > 50.0 -> " | Initial $prevFmt overridden → Updated Payable: $nextFmt (+₦${String.format(Locale.US, "%,.0f", delta)})"
                    delta < -50.0 -> " | Initial $prevFmt overridden → Updated Payable: $nextFmt (-₦${String.format(Locale.US, "%,.0f", -delta)})"
                    else -> " | Updated Payable: $nextFmt"
                }
            } else ""
            val cleanChangeNote = buildString {
                append("Customer 1h Update: ")
                if (hasSubstitution) {
                    val itemTitles = effectiveItems.joinToString(", ") {
                        val qty = it.quantity.coerceAtLeast(1)
                        if (qty > 1) "${qty}x ${it.product.title}" else it.product.title
                    }
                    append("Substituted -> $itemTitles$priceDeltaNote (Paystack & notifications updated)")
                }
                if (cleanNewAddr != null) {
                    if (hasSubstitution) append(" • ")
                    append("Updated delivery address")
                }
                if (note.isNotBlank()) {
                    append(" • Note: ${note.trim()}")
                }
            }

            // Detect whether an existing Paystack account/QR/link was active so we invalidate & regenerate it for the new amount
            val prevEscrowMeta = _orderEscrowMetaMap.value[orderId] ?: OrderEscrowMeta()
            val prevBatches = _orderPickupBatches.value.filter { it.parentOrderId == orderId }
            val hadStalePaystackChannel = hasSubstitution && (
                _podGeneratedAccounts.value.containsKey(orderId) ||
                    prevEscrowMeta.virtualAccountNumber.isNotBlank() ||
                    prevEscrowMeta.doorstepPaymentUrl.isNotBlank() ||
                    order.virtualAccountNumber.isNotBlank() ||
                    prevBatches.any { it.paystackOneTimeAccountNumber.isNotBlank() }
                )
            val freshSubRef = if (hasSubstitution) paystackGateway.generatePaystackReference("SUB") else order.paymentReference
            val updatedPaymentAccount = if (hasSubstitution) {
                "${order.cashlessPaymentMode.title} — Updated Payable $nextFmt"
            } else order.paymentAccount
            val nextPartnerItem = effectiveItems.firstOrNull { it.product.partnerId.isNotBlank() }?.product
            val nextPartnerId = if (hasSubstitution) nextPartnerItem?.partnerId.orEmpty() else order.partnerId
            val nextPartnerName = if (hasSubstitution) nextPartnerItem?.partnerName.orEmpty() else order.partnerName

            val updatedOrder = order.copy(
                deliveryAddress = nextAddr,
                itemsSummary = nextSummary,
                totalAmount = nextTotalAmount,
                profit = nextProfit,
                paymentReference = freshSubRef,
                paymentAccount = updatedPaymentAccount,
                partnerId = nextPartnerId,
                partnerName = nextPartnerName,
                virtualAccountNumber = if (hasSubstitution) "" else order.virtualAccountNumber,
                virtualBankName = if (hasSubstitution) "" else order.virtualBankName,
                virtualAccountName = if (hasSubstitution) "" else order.virtualAccountName,
                virtualAccountExpiresAtMs = if (hasSubstitution) 0L else order.virtualAccountExpiresAtMs,
                doorstepQrPayload = if (hasSubstitution) "" else order.doorstepQrPayload,
                doorstepPaymentUrl = if (hasSubstitution) "" else order.doorstepPaymentUrl,
                verificationNote = cleanChangeNote,
                statusUpdates = order.statusUpdates + StatusUpdate(
                    status = order.status,
                    timestamp = now,
                    note = cleanChangeNote
                )
            )
            val res = repository.updateOrderDetailsInDbAndCloud(updatedOrder)
            if (res.isSuccess) {
                if (hasSubstitution) {
                    val prevPodAcctNum = _podGeneratedAccounts.value[orderId]?.accountNumber
                    // Clear stale Paystack 1-time account & QR caches so the initial price can never be paid
                    if (_podGeneratedAccounts.value.containsKey(orderId)) {
                        val cleanedPodMap = _podGeneratedAccounts.value.toMutableMap().apply { remove(orderId) }
                        _podGeneratedAccounts.value = cleanedPodMap
                        persistPodGeneratedAccounts(cleanedPodMap)
                    }
                    setOrderEscrowMeta(
                        orderId,
                        prevEscrowMeta.copy(
                            virtualAccountNumber = "",
                            virtualBankName = "",
                            virtualAccountName = "",
                            virtualAccountExpiresAtMs = 0L,
                            doorstepQrPayload = "",
                            doorstepPaymentUrl = "",
                            partnerSplits = emptyList()
                        )
                    )
                    val curCheckoutAcct = _checkoutOneTimeAccount.value
                    if (curCheckoutAcct != null && (
                            (order.paymentReference.isNotBlank() && curCheckoutAcct.reference == order.paymentReference) ||
                                (!prevPodAcctNum.isNullOrBlank() && curCheckoutAcct.accountNumber == prevPodAcctNum) ||
                                (!prevEscrowMeta.virtualAccountNumber.isBlank() && curCheckoutAcct.accountNumber == prevEscrowMeta.virtualAccountNumber) ||
                                curCheckoutAcct.reference.contains(orderId, ignoreCase = true)
                            )
                    ) {
                        _checkoutOneTimeAccount.value = null
                    }
                    if (_paystackCheckoutState.value.orderId == orderId) {
                        _paystackCheckoutState.value = com.example.data.remote.PaystackCheckoutUiState()
                    }
                }
                if (_activeReceipt.value?.orderId == orderId) {
                    _activeReceipt.value = updatedOrder
                }
                val updatedBatches = _orderPickupBatches.value.map { batch ->
                    if (batch.parentOrderId == orderId) {
                        batch.copy(
                            itemSummary = if (hasSubstitution) nextSummary else batch.itemSummary,
                            amountNaira = if (hasSubstitution) nextTotalAmount else batch.amountNaira,
                            stationAddress = if (cleanNewAddr != null) cleanNewAddr else batch.stationAddress,
                            paystackOneTimeAccountNumber = if (hasSubstitution) "" else batch.paystackOneTimeAccountNumber,
                            paystackOneTimeBankName = if (hasSubstitution) "" else batch.paystackOneTimeBankName,
                            paystackOneTimeAccountName = if (hasSubstitution) "" else batch.paystackOneTimeAccountName,
                            paystackOneTimeReference = if (hasSubstitution) "" else batch.paystackOneTimeReference,
                            paystackAccountExpiresAt = if (hasSubstitution) "" else batch.paystackAccountExpiresAt
                        )
                    } else batch
                }
                if (updatedBatches != _orderPickupBatches.value) {
                    _orderPickupBatches.value = updatedBatches
                    DeliveryZoneHelper.saveOrderPickupBatches(getApplication(), updatedBatches)
                }
                recordEscrowAuditLog(
                    orderId = orderId,
                    actorRole = "CUSTOMER",
                    actorId = order.customerId,
                    action = if (hasSubstitution) "ORDER_SUBSTITUTED_WITHIN_1HR" else "ORDER_MODIFIED_WITHIN_1HR",
                    summary = cleanChangeNote
                )
                dispatchUpdatedOrderReceiptOverridePush(
                    order = updatedOrder,
                    isCancelled = false,
                    changeAuditSummary = cleanChangeNote
                )
                // If an active Paystack channel existed for the initial price, auto-regenerate it for the new payable amount
                if (hadStalePaystackChannel) {
                    val primaryPickupBatch = updatedBatches.firstOrNull { it.parentOrderId == orderId }
                    if (primaryPickupBatch != null) {
                        generatePaystackOneTimeAccountForBatch(primaryPickupBatch.batchOrderId)
                    } else {
                        val regenMode = prevEscrowMeta.cashlessPaymentMode.takeIf { it.isDoorstep }
                            ?: CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT
                        generateDoorstepPaystackPayment(orderId, regenMode) { _, _, _ -> }
                    }
                }
                onComplete(
                    true,
                    if (hasSubstitution) {
                        "Order ${order.orderId} substituted! Updated payable amount $nextFmt synced to Paystack & notifications."
                    } else {
                        "Order ${order.orderId} updated & receipt notification overridden within 1-hour window!"
                    }
                )
            } else {
                onComplete(false, res.exceptionOrNull()?.message ?: "Failed to update order.")
            }
        }
    }

    fun submitReturnRefundRequest(
        orderId: String,
        reason: String,
        details: String,
        proofImageUri: String = "",
        onComplete: (Boolean, String) -> Unit
    ) {
        val order = allOrders.value.find { it.orderId == orderId }
        if (order == null) {
            onComplete(false, "Order not found.")
            return
        }
        viewModelScope.launch {
            val reqId = "RET-${UUID.randomUUID().toString().take(6).uppercase()}"
            val persistedProof = if (proofImageUri.isNotBlank()) {
                repository.persistReturnProofImage(reqId, proofImageUri)
            } else ""
            val req = ReturnRefundRequest(
                id = reqId,
                orderId = order.orderId,
                customerId = order.customerId,
                customerName = order.customerName,
                customerPhone = order.customerPhone,
                reason = reason.trim().ifBlank { "Product Issue" },
                details = details.trim(),
                proofImageUrl = persistedProof,
                refundAmount = order.totalAmount,
                status = ReturnRefundStatus.PENDING_REVIEW,
                createdAt = System.currentTimeMillis()
            )
            val updated = listOf(req) + _returnRequests.value
            _returnRequests.value = updated
            persistReturnRequests(updated)
            if (!isOnline.value) {
                enqueueOfflineAction(
                    type = OfflineActionType.RETURN_REQUEST_SYNC,
                    referenceId = req.id,
                    summary = "Return Request ${req.id} for ${req.orderId}"
                )
            }
            voiceManager.speakText("New Return and Refund request submitted for order ${order.orderId}.")
            onComplete(true, "Return/Refund request ${req.id} submitted! Admin will review it shortly.")
        }
    }

    fun updateReturnRefundStatus(
        requestId: String,
        status: ReturnRefundStatus,
        adminNote: String
    ) {
        val target = _returnRequests.value.find { it.id == requestId } ?: return
        val updated = _returnRequests.value.map { r ->
            if (r.id == requestId) r.copy(status = status, adminNote = adminNote.trim()) else r
        }
        _returnRequests.value = updated
        persistReturnRequests(updated)
        if (status == ReturnRefundStatus.REFUNDED) {
            viewModelScope.launch {
                val returnOrd = allOrders.value.find { it.orderId == target.orderId }
                repository.updateOrderStatus(
                    target.orderId,
                    OrderStatus.CANCELLED,
                    "Refunded to Shoppapp Wallet (${target.id}): ${adminNote.ifBlank { target.reason }}"
                )
                if (returnOrd != null && target.refundAmount > 0.0) {
                    creditInternalWalletRefund(
                        order = returnOrd,
                        refundAmountNaira = target.refundAmount,
                        reason = "Approved Return Refund (${target.id}): ${adminNote.ifBlank { target.reason }}"
                    )
                }
            }
        }
        ShopNotificationHelper.notifyReturnRefundUpdate(
            context = getApplication(),
            requestId = target.id,
            orderId = target.orderId,
            statusLabel = status.label,
            adminNote = adminNote.trim()
        )
        val returnOrder = allOrders.value.find { it.orderId == target.orderId }
        dispatchSupabasePushNotification(
            title = "Return/Refund Update (${target.orderId})",
            body = "${status.label}${if (adminNote.isNotBlank()) " — ${adminNote.trim()}" else ""}",
            category = "RETURN",
            referenceId = target.orderId,
            dedupKey = "ret_${target.id}_${status.label}_${adminNote.trim().hashCode()}",
            targetCustomerId = target.customerId.ifBlank { returnOrder?.customerId.orEmpty() },
            targetPhone = returnOrder?.customerPhone.orEmpty(),
            audience = "CUSTOMER"
        )
    }

    // #8 Customer Support Tickets
    private fun loadSupportTickets(): List<SupportTicket> {
        val raw = adminPrefs.getString("support_tickets_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                SupportTicket(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    customerId = obj.optString("customerId", ""),
                    customerName = obj.optString("customerName", "Customer"),
                    customerPhone = obj.optString("customerPhone", ""),
                    orderId = obj.optString("orderId", ""),
                    subject = obj.optString("subject", ""),
                    message = obj.optString("message", ""),
                    status = try {
                        SupportTicketStatus.valueOf(obj.optString("status", SupportTicketStatus.OPEN.name))
                    } catch (_: Exception) { SupportTicketStatus.OPEN },
                    adminReply = obj.optString("adminReply", ""),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistSupportTickets(list: List<SupportTicket>) {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("customerId", t.customerId)
                put("customerName", t.customerName)
                put("customerPhone", t.customerPhone)
                put("orderId", t.orderId)
                put("subject", t.subject)
                put("message", t.message)
                put("status", t.status.name)
                put("adminReply", t.adminReply)
                put("createdAt", t.createdAt)
            })
        }
        adminPrefs.edit().putString("support_tickets_json", arr.toString()).apply()
    }

    private val _supportTickets = MutableStateFlow(loadSupportTickets())
    val supportTickets: StateFlow<List<SupportTicket>> = _supportTickets.asStateFlow()

    fun submitSupportTicket(
        subject: String,
        message: String,
        orderId: String = "",
        onComplete: (Boolean, String) -> Unit
    ) {
        if (subject.isBlank() || message.isBlank()) {
            onComplete(false, "Please enter a subject and description for your ticket.")
            return
        }
        val cust = _currentCustomer.value
        val savedInfo = _savedDeliveryInfo.value
        val ticket = SupportTicket(
            customerId = cust?.id ?: "guest",
            customerName = cust?.fullName?.ifBlank { null } ?: savedInfo.fullName.ifBlank { "Valued Shopper" },
            customerPhone = cust?.phoneNumber?.ifBlank { null } ?: savedInfo.phoneNumber.ifBlank { "" },
            orderId = orderId.trim(),
            subject = subject.trim(),
            message = message.trim(),
            status = SupportTicketStatus.OPEN,
            createdAt = System.currentTimeMillis()
        )
        val updated = listOf(ticket) + _supportTickets.value
        _supportTickets.value = updated
        persistSupportTickets(updated)
        if (!isOnline.value) {
            enqueueOfflineAction(
                type = OfflineActionType.SUPPORT_TICKET_SYNC,
                referenceId = ticket.id,
                summary = "Support Ticket: ${ticket.subject}"
            )
        }
        voiceManager.speakText("Support ticket ${ticket.id} received.")
        onComplete(true, "Support ticket ${ticket.id} created! Our team will respond shortly.")
    }

    fun replySupportTicket(
        ticketId: String,
        reply: String,
        status: SupportTicketStatus
    ) {
        val target = _supportTickets.value.find { it.id == ticketId } ?: return
        val updated = _supportTickets.value.map { t ->
            if (t.id == ticketId) t.copy(adminReply = reply.trim(), status = status) else t
        }
        _supportTickets.value = updated
        persistSupportTickets(updated)
        ShopNotificationHelper.notifySupportTicketReply(
            context = getApplication(),
            ticketId = target.id,
            subject = target.subject,
            reply = reply.trim()
        )
        dispatchSupabasePushNotification(
            title = "Support Reply • ${target.subject}",
            body = reply.trim().ifBlank { "An admin has updated your support ticket (${target.id})." },
            category = "SUPPORT",
            referenceId = target.id,
            dedupKey = "tkt_${target.id}_${reply.trim().hashCode()}",
            targetCustomerId = target.customerId,
            targetPhone = target.customerPhone,
            audience = "CUSTOMER"
        )
    }

    // #10 Offline Action Queue & Auto-Flush on Reconnect
    private fun loadOfflineQueue(): List<OfflineQueuedAction> {
        val raw = adminPrefs.getString("offline_queue_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                OfflineQueuedAction(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    type = try {
                        OfflineActionType.valueOf(obj.optString("type", OfflineActionType.CLOUD_INVENTORY_SYNC.name))
                    } catch (_: Exception) { OfflineActionType.CLOUD_INVENTORY_SYNC },
                    referenceId = obj.optString("referenceId", ""),
                    summary = obj.optString("summary", ""),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    retryCount = obj.optInt("retryCount", 0)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistOfflineQueue(list: List<OfflineQueuedAction>) {
        val arr = JSONArray()
        list.forEach { q ->
            arr.put(JSONObject().apply {
                put("id", q.id)
                put("type", q.type.name)
                put("referenceId", q.referenceId)
                put("summary", q.summary)
                put("createdAt", q.createdAt)
                put("retryCount", q.retryCount)
            })
        }
        adminPrefs.edit().putString("offline_queue_json", arr.toString()).apply()
    }

    fun enqueueOfflineAction(
        type: OfflineActionType,
        referenceId: String,
        summary: String
    ) {
        val exists = _offlineQueue.value.any { it.type == type && it.referenceId == referenceId }
        if (exists) return
        val action = OfflineQueuedAction(type = type, referenceId = referenceId, summary = summary)
        val updated = _offlineQueue.value + action
        _offlineQueue.value = updated
        persistOfflineQueue(updated)
        CatalogBackgroundSyncJobService.scheduleReconnectFlush(getApplication())
    }

    suspend fun flushOfflineQueue() {
        val queued = _offlineQueue.value
        if (queued.isEmpty() || !isOnline.value) return
        val preOrderIds = queued.filter { it.type == OfflineActionType.PREORDER_SYNC }.map { it.referenceId }.toSet()
        var preOrderRes = Result.success(_preOrderRequests.value)
        val res = if (!repository.supabaseSync.isPlaceholderConfig()) {
            val baseRes = repository.fetchAndSyncAllFromCloudDetailed()
            preOrderRes = syncPreOrdersWithCloudInternal(
                preferLocalIds = preOrderIds,
                notifyOnNewRemote = false
            )
            baseRes
        } else {
            Result.success(com.example.data.repository.CloudSyncSummary())
        }
        // Push delayed payment transfers once network restores ONLY if within 1-hour cure window
        val creditActions = queued.filter { it.type == OfflineActionType.PAYMENT_CREDIT_SYNC }
        var curedCreditCount = 0
        creditActions.forEach { act ->
            val ord = allOrders.value.find { it.orderId == act.referenceId }
            val withinCureWindow = ord == null || isWithinFailedNetworkCureWindow(ord)
            if (!withinCureWindow && ord != null) {
                setOrderCreditState(
                    orderId = ord.orderId,
                    confirmed = false,
                    status = CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED
                )
                setOrderEscrowMeta(ord.orderId, OrderEscrowMeta(escrowStatus = EscrowStatus.NONE))
                repository.updateOrderStatus(
                    ord.orderId,
                    ord.status,
                    "PAYMENT DECLINED — 1-hour network cure window expired; excluded from Escrow."
                )
                ShopNotificationHelper.notifyPaymentFailedUncredited(
                    context = getApplication(),
                    orderId = ord.orderId,
                    portalTitle = ord.paymentMethod.title,
                    amountText = "₦${String.format(java.util.Locale.US, "%,.0f", ord.totalAmount)}",
                    isNetworkDelay = false
                )
            } else {
                curedCreditCount++
                setOrderCreditState(
                    orderId = act.referenceId,
                    confirmed = true,
                    status = CreditVerificationStatus.CONFIRMED_CREDITED
                )
                val recoveryNote = "ORDER & PAYMENT CONFIRMED — Network Restored Within 1h Cure Window & Shoppapp Credited (1-Hour Escrow)"
                if (ord != null) {
                    val promotedStatus = if (ord.status == OrderStatus.PENDING_VERIFICATION) {
                        OrderStatus.CONFIRMED
                    } else {
                        ord.status
                    }
                    confirmedCreditNotifiedOrderIds.add(ord.orderId)
                    repository.updateOrderStatus(ord.orderId, promotedStatus, recoveryNote)
                    if (ord.escrowStatus == EscrowStatus.NONE) {
                        lockOrderFundsInEscrowInternal(
                            ord.copy(
                                status = promotedStatus,
                                isCreditAlertConfirmed = true,
                                creditVerificationStatus = CreditVerificationStatus.CONFIRMED_CREDITED
                            )
                        )
                    }
                    creditPendingPartnerSharesForOrder(
                        orderId = ord.orderId,
                        portalRef = "Auto-Recovered After Network Delay",
                        orderFallback = ord
                    )
                    ShopNotificationHelper.notifyPaymentConfirmedReceipt(
                        context = getApplication(),
                        orderId = ord.orderId,
                        portalTitle = ord.paymentMethod.title,
                        amountText = "₦${String.format(java.util.Locale.US, "%,.0f", ord.totalAmount)}"
                    )
                }
                startLiveCallSignalingIfConfigured()
                liveCallClient.sendSignal(
                    "PAYMENT_CREDIT_ALERT",
                    "global_orders",
                    JSONObject().apply {
                        put("orderId", act.referenceId)
                        put("ref", "Auto-Recovered Within 1h Network Cure Window")
                    }
                )
            }
        }
        if (curedCreditCount > 0) {
            voiceManager.speakText("Network restored. $curedCreditCount delayed payment transfer confirmed and held in 1-hour Shoppapp Escrow.")
        }

        // Dispatch queued new product alerts once online
        val productAlerts = queued.filter { it.type == OfflineActionType.NEW_PRODUCT_ALERT }
        productAlerts.forEach { act ->
            allProducts.value.find { it.id == act.referenceId }?.let { prod ->
                liveCallClient.sendSignal(
                    "NEW_PRODUCT",
                    "global_products",
                    JSONObject().apply {
                        put("productId", prod.id)
                        put("title", prod.title)
                        put("category", prod.category)
                        put("price", prod.basePrice)
                    }
                )
            }
        }

        val hasOnlyPreOrders = preOrderIds.isNotEmpty() && creditActions.isEmpty()
        val preOrdersStillPending = preOrderIds.isNotEmpty() && (repository.supabaseSync.isPlaceholderConfig() || preOrderRes.isFailure)
        if ((res.isSuccess && !preOrdersStillPending) || creditActions.isNotEmpty()) {
            val remainingAfterFlush = if (preOrdersStillPending) {
                queued.filter { it.type == OfflineActionType.PREORDER_SYNC }.map { it.copy(retryCount = it.retryCount + 1) }
            } else emptyList()
            _offlineQueue.value = remainingAfterFlush
            persistOfflineQueue(remainingAfterFlush)
            if (!hasOnlyPreOrders || !preOrdersStillPending) {
                ShopNotificationHelper.notifyOfflineQueueSynced(getApplication(), queued.size - remainingAfterFlush.size)
                _cloudStatusMessage.value = "✅ Reconnected! Synced ${queued.size - remainingAfterFlush.size} queued offline update(s) & confirmed pending transfers."
            }
        } else {
            val bumped = queued.map { it.copy(retryCount = it.retryCount + 1) }
            _offlineQueue.value = bumped
            persistOfflineQueue(bumped)
        }
    }

    fun triggerOfflineQueueSync(onComplete: (Int) -> Unit = {}) {
        val pendingCount = _offlineQueue.value.size
        viewModelScope.launch {
            flushOfflineQueue()
            val remaining = _offlineQueue.value.size
            val syncedCount = (pendingCount - remaining).coerceAtLeast(0)
            onComplete(syncedCount)
        }
    }

    // =========================================================================
    // #11 LIVE AUDIO & VIDEO INTERACTIVE CALL HUB (SWITCHABLE AUDIO <-> VIDEO)
    // =========================================================================
    private val deviceCallSenderId: String = adminPrefs.getString("device_call_sender_id", null)
        ?: ("dev_" + UUID.randomUUID().toString().take(8)).also { id ->
            adminPrefs.edit().putString("device_call_sender_id", id).apply()
        }

    private val liveCallClient = LiveCallSignalingClient(
        scope = viewModelScope,
        cleanUrlFn = { raw -> repository.supabaseSync.cleanUrl(raw) }
    )

    private val _liveCallState = MutableStateFlow(LiveCallUiState())
    val liveCallState: StateFlow<LiveCallUiState> = _liveCallState.asStateFlow()

    private val _inboundWebRtcSignal = MutableStateFlow<String?>(null)
    val inboundWebRtcSignal: StateFlow<String?> = _inboundWebRtcSignal.asStateFlow()

    // Admin-only live customer online visibility & Admin Control Room notices
    private val _onlineCustomers = MutableStateFlow<List<CustomerOnlinePresence>>(emptyList())
    val onlineCustomers: StateFlow<List<CustomerOnlinePresence>> = _onlineCustomers.asStateFlow()

    private val _latestCustomerOnlineNotice = MutableStateFlow<String?>(null)
    val latestCustomerOnlineNotice: StateFlow<String?> = _latestCustomerOnlineNotice.asStateFlow()

    private var liveCallObserverStarted = false
    private var liveCallTimerJob: kotlinx.coroutines.Job? = null
    private var liveLobbyPollJob: kotlinx.coroutines.Job? = null
    private var lastAlertedRoomId: String = ""
    private var presencePollCycleCount: Int = 0

    fun dismissCustomerOnlineNotice() {
        _latestCustomerOnlineNotice.value = null
    }

    fun refreshOnlineCustomersNow() {
        if (!isKnownAdminDevice() && !_isAdminUnlocked.value) return
        val cfg = repository.supabaseSync.getConfig()
        if (cfg.url.isBlank() || cfg.anonKey.isBlank() || repository.supabaseSync.isPlaceholderConfig(cfg.url, cfg.anonKey)) {
            return
        }
        viewModelScope.launch {
            val remoteList = liveCallClient.fetchOnlineCustomersPresence(cfg.url, cfg.anonKey)
            mergeAdminOnlineCustomers(remoteList)
        }
    }

    fun findCustomerOnlinePresence(
        customer: Customer,
        nowMillis: Long = System.currentTimeMillis()
    ): CustomerOnlinePresence? {
        val custDigits = customer.phoneNumber.filter { it.isDigit() }
        return _onlineCustomers.value.firstOrNull { p ->
            if (!p.isOnline || nowMillis - p.lastSeenAt > 90_000L) return@firstOrNull false
            if (p.customerId.isNotBlank() && p.customerId == customer.id) return@firstOrNull true
            val pDigits = p.customerPhone.filter { it.isDigit() }
            if (custDigits.length >= 7 && pDigits.length >= 7) {
                val len = minOf(10, minOf(custDigits.length, pDigits.length))
                if (custDigits.takeLast(len) == pDigits.takeLast(len)) return@firstOrNull true
            }
            customer.fullName.isNotBlank() &&
                p.customerName.isNotBlank() &&
                p.customerName.equals(customer.fullName, ignoreCase = true)
        }
    }

    fun isCustomerOnline(customer: Customer, nowMillis: Long = System.currentTimeMillis()): Boolean {
        return findCustomerOnlinePresence(customer, nowMillis) != null
    }

    fun reportCustomerOnlineHeartbeat(
        isOnlineNow: Boolean = isOnline.value,
        screenName: String = _currentScreen.value.name,
        explicitCustomer: Customer? = _currentCustomer.value
    ) {
        if (_isAdminUnlocked.value || explicitCustomer?.isAdmin == true) return
        val resolvedName = explicitCustomer?.fullName?.takeIf { it.isNotBlank() }
            ?: _savedDeliveryInfo.value.fullName.takeIf { it.isNotBlank() }
            ?: "Guest Shopper"
        val resolvedPhone = explicitCustomer?.phoneNumber?.takeIf { it.isNotBlank() }
            ?: _savedDeliveryInfo.value.phoneNumber.trim()
        val resolvedId = explicitCustomer?.id?.takeIf { it.isNotBlank() } ?: deviceCallSenderId
        val now = System.currentTimeMillis()

        val presence = CustomerOnlinePresence(
            sessionId = deviceCallSenderId,
            customerId = resolvedId,
            customerName = resolvedName,
            customerPhone = resolvedPhone,
            currentScreen = screenName,
            isOnline = isOnlineNow,
            lastSeenAt = now
        )

        if (isOnlineNow) {
            mergeAdminOnlineCustomers(listOf(presence), announceNew = false)
        } else {
            _onlineCustomers.value = _onlineCustomers.value.filterNot { it.sessionId == deviceCallSenderId }
        }

        val curCfg = repository.supabaseSync.getConfig()
        if (curCfg.url.isNotBlank() && curCfg.anonKey.isNotBlank() &&
            !repository.supabaseSync.isPlaceholderConfig(curCfg.url, curCfg.anonKey)
        ) {
            val payload = JSONObject().apply {
                put("sessionId", presence.sessionId)
                put("customerId", presence.customerId)
                put("customerName", presence.customerName)
                put("customerPhone", presence.customerPhone)
                put("currentScreen", presence.currentScreen)
                put("isOnline", presence.isOnline)
                put("lastSeenAt", presence.lastSeenAt)
            }
            liveCallClient.sendSignal("CUSTOMER_PRESENCE", "lobby", payload)
            viewModelScope.launch {
                liveCallClient.publishCustomerPresenceSnapshot(
                    supabaseUrl = curCfg.url,
                    anonKey = curCfg.anonKey,
                    presence = presence
                )
            }
        }
    }

    private fun mergeAdminOnlineCustomers(
        incoming: List<CustomerOnlinePresence>,
        announceNew: Boolean = true
    ) {
        val now = System.currentTimeMillis()
        val previousActiveIds = _onlineCustomers.value
            .filter { it.isOnline && now - it.lastSeenAt <= 90_000L }
            .map { it.sessionId }
            .toSet()

        val bySession = linkedMapOf<String, CustomerOnlinePresence>()
        _onlineCustomers.value.forEach { existing ->
            if (existing.isOnline && now - existing.lastSeenAt <= 90_000L) {
                bySession[existing.sessionId] = existing
            }
        }
        incoming.forEach { item ->
            if (!item.isOnline) {
                bySession.remove(item.sessionId)
            } else if (now - item.lastSeenAt <= 90_000L) {
                bySession[item.sessionId] = item
            }
        }
        val merged = bySession.values.sortedByDescending { it.lastSeenAt }
        _onlineCustomers.value = merged

        if (announceNew && (isKnownAdminDevice() || _isAdminUnlocked.value)) {
            val newlyOnline = merged.firstOrNull { it.sessionId !in previousActiveIds && it.sessionId != deviceCallSenderId }
                ?: merged.firstOrNull { it.sessionId !in previousActiveIds }
            if (newlyOnline != null) {
                val phonePart = if (newlyOnline.customerPhone.isNotBlank()) " (${newlyOnline.customerPhone})" else ""
                _latestCustomerOnlineNotice.value =
                    "🟢 ${newlyOnline.customerName}$phonePart is online now • ${newlyOnline.currentScreen}"
            }
        }
    }

    private fun startLiveCallSignalingIfConfigured() {
        val cfg = repository.supabaseSync.getConfig()
        if (cfg.url.isBlank() || cfg.anonKey.isBlank() || repository.supabaseSync.isPlaceholderConfig(cfg.url, cfg.anonKey)) {
            return
        }
        liveCallClient.connect(cfg.url, cfg.anonKey, deviceCallSenderId)
        if (!liveCallObserverStarted) {
            liveCallObserverStarted = true
            viewModelScope.launch {
                liveCallClient.isConnected.collect { connected ->
                    _isSupabasePushRealtimeConnected.value = connected
                    _liveCallState.value = _liveCallState.value.copy(isRealtimeConnected = connected)
                }
            }
            viewModelScope.launch {
                liveCallClient.events.collect { ev ->
                    handleIncomingLiveCallSignal(ev)
                }
            }
            liveLobbyPollJob?.cancel()
            liveLobbyPollJob = viewModelScope.launch {
                while (isActive) {
                    val curCfg = repository.supabaseSync.getConfig()
                    if (curCfg.url.isNotBlank() && curCfg.anonKey.isNotBlank() &&
                        !repository.supabaseSync.isPlaceholderConfig(curCfg.url, curCfg.anonKey)
                    ) {
                        val isAdminDevice = _isAdminUnlocked.value || (_currentCustomer.value?.isAdmin == true)
                        val snap = liveCallClient.fetchLobbySnapshot(curCfg.url, curCfg.anonKey)
                        if (snap != null) {
                            val activeReqs = snap.requests
                            _liveCallState.value = _liveCallState.value.copy(
                                adminOnline = snap.adminOnline || isAdminDevice,
                                incomingRequests = activeReqs
                            )
                            if (isAdminDevice && activeReqs.isNotEmpty() && _liveCallState.value.phase == LiveCallPhase.IDLE) {
                                val top = activeReqs.first()
                                if (top.roomId != lastAlertedRoomId) {
                                    lastAlertedRoomId = top.roomId
                                    ShopNotificationHelper.notifyIncomingLiveCall(
                                        context = getApplication(),
                                        callerName = top.callerName,
                                        isVideoCall = top.mode == LiveCallMode.VIDEO
                                    )
                                    voiceManager.speakText("Incoming ${top.mode.label} from ${top.callerName}")
                                }
                            }
                        }
                        if (isAdminDevice && _liveCallState.value.adminOnline) {
                            liveCallClient.publishLobbySnapshot(
                                supabaseUrl = curCfg.url,
                                anonKey = curCfg.anonKey,
                                adminOnline = true,
                                requests = _liveCallState.value.incomingRequests
                            )
                        }
                        presencePollCycleCount++
                        if (isAdminDevice || isKnownAdminDevice()) {
                            val remoteOnline = liveCallClient.fetchOnlineCustomersPresence(curCfg.url, curCfg.anonKey)
                            mergeAdminOnlineCustomers(remoteOnline, announceNew = true)
                        } else if (isOnline.value && presencePollCycleCount % 3 == 1) {
                            reportCustomerOnlineHeartbeat(isOnlineNow = true)
                        }
                    }
                    delay(5_000L)
                }
            }
        }
    }

    private fun handleIncomingLiveCallSignal(ev: com.example.data.remote.LiveCallSignalEvent) {
        val state = _liveCallState.value
        val isAdminDevice = _isAdminUnlocked.value || (_currentCustomer.value?.isAdmin == true)
        when (ev.type) {
            "CUSTOMER_PRESENCE" -> {
                if (isAdminDevice || isKnownAdminDevice()) {
                    val sessId = ev.payload.optString("sessionId", ev.senderId).trim()
                    if (sessId.isNotBlank()) {
                        val presence = CustomerOnlinePresence(
                            sessionId = sessId,
                            customerId = ev.payload.optString("customerId", ""),
                            customerName = ev.payload.optString("customerName", "Customer"),
                            customerPhone = ev.payload.optString("customerPhone", ""),
                            currentScreen = ev.payload.optString("currentScreen", "HOME"),
                            isOnline = ev.payload.optBoolean("isOnline", true),
                            lastSeenAt = ev.payload.optLong("lastSeenAt", System.currentTimeMillis())
                        )
                        mergeAdminOnlineCustomers(listOf(presence), announceNew = true)
                    }
                }
            }
            "RING" -> {
                val callerName = ev.payload.optString("callerName", "Customer")
                val callerEmail = ev.payload.optString("callerEmail", "")
                val callerPhone = ev.payload.optString("callerPhone", "")
                val topic = ev.payload.optString("topic", "Live Support")
                val modeStr = ev.payload.optString("mode", "AUDIO")
                val mode = LiveCallMode.fromWire(modeStr, LiveCallMode.AUDIO)
                val req = LiveCallRequest(
                    roomId = ev.roomId,
                    callerName = callerName,
                    callerEmail = callerEmail,
                    callerPhone = callerPhone,
                    mode = mode,
                    topic = topic,
                    createdAt = System.currentTimeMillis()
                )
                val updatedList = (listOf(req) + state.incomingRequests.filterNot { it.roomId == ev.roomId }).take(10)
                _liveCallState.value = state.copy(incomingRequests = updatedList)
                if (isAdminDevice && ev.roomId != lastAlertedRoomId) {
                    lastAlertedRoomId = ev.roomId
                    ShopNotificationHelper.notifyIncomingLiveCall(
                        context = getApplication(),
                        callerName = callerName,
                        isVideoCall = mode == LiveCallMode.VIDEO,
                        isLiveChat = mode == LiveCallMode.CHAT
                    )
                    voiceManager.speakText("Incoming ${mode.label} from $callerName")
                }
            }
            "ACCEPT" -> {
                if (ev.roomId == state.roomId && (state.phase == LiveCallPhase.RINGING_OUTGOING || state.phase == LiveCallPhase.CONNECTING || state.phase == LiveCallPhase.CONNECTED)) {
                    val responder = ev.payload.optString("responderName", "Store Admin")
                    val modeStr = ev.payload.optString("mode", state.mode.name)
                    val mode = LiveCallMode.fromWire(modeStr, state.mode)
                    val bannerText = if (mode == LiveCallMode.CHAT) {
                        "$responder joined Live Chat"
                    } else {
                        "$responder answered — linking live ${mode.label.lowercase()}..."
                    }
                    _liveCallState.value = state.copy(
                        phase = if (mode == LiveCallMode.CHAT) LiveCallPhase.CONNECTED else LiveCallPhase.CONNECTING,
                        mode = mode,
                        peerName = responder,
                        statusBanner = bannerText
                    )
                    if (!isAdminDevice) {
                        ShopNotificationHelper.notifyCustomerLiveMessage(
                            context = getApplication(),
                            senderName = responder,
                            messageText = bannerText,
                            roomId = ev.roomId
                        )
                    }
                }
            }
            "DECLINE" -> {
                val updated = state.incomingRequests.filterNot { it.roomId == ev.roomId }
                if (ev.roomId == state.roomId) {
                    liveCallTimerJob?.cancel()
                    _liveCallState.value = state.copy(
                        phase = LiveCallPhase.ENDED,
                        incomingRequests = updated,
                        statusBanner = ev.payload.optString("reason", "Admin is currently busy — please try again or send WhatsApp.")
                    )
                } else {
                    _liveCallState.value = state.copy(incomingRequests = updated)
                }
            }
            "MODE_SWITCH" -> {
                if (ev.roomId == state.roomId) {
                    val modeStr = ev.payload.optString("mode", "AUDIO")
                    val switched = LiveCallMode.fromWire(modeStr, state.mode)
                    val actor = ev.payload.optString("actorName", state.peerName)
                    _liveCallState.value = state.copy(
                        mode = switched,
                        phase = if (switched == LiveCallMode.CHAT) LiveCallPhase.CONNECTED else state.phase,
                        statusBanner = "$actor switched session to ${switched.label}"
                    )
                }
            }
            "PARTNERSHIP_INTEREST" -> {
                val reqId = ev.payload.optString("id", "").trim()
                val cName = ev.payload.optString("customerName", "Customer")
                val cPhone = ev.payload.optString("customerPhone", "")
                val bName = ev.payload.optString("businessName", cName)
                val catsArr = ev.payload.optJSONArray("productCategories")
                val cats = if (catsArr != null) {
                    (0 until catsArr.length()).mapNotNull { i -> catsArr.optString(i).takeIf { it.isNotBlank() } }
                } else emptyList()
                if (reqId.isNotBlank() && _partnershipInterestRequests.value.none { it.id == reqId }) {
                    val newReq = PartnershipInterestRequest(
                        id = reqId,
                        customerId = ev.payload.optString("customerId", ""),
                        customerName = cName,
                        customerPhone = cPhone,
                        customerEmail = ev.payload.optString("customerEmail", ""),
                        businessName = bName,
                        officeAddress = ev.payload.optString("officeAddress", ""),
                        productCategories = cats,
                        note = ev.payload.optString("note", ""),
                        status = PartnershipInterestStatus.PENDING,
                        createdAt = ev.payload.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = System.currentTimeMillis()
                    )
                    val updatedReqs = listOf(newReq) + _partnershipInterestRequests.value
                    _partnershipInterestRequests.value = updatedReqs
                    persistPartnershipInterestRequests(updatedReqs)
                }
                if (isAdminDevice) {
                    ShopNotificationHelper.notifyAdminPartnershipInterest(
                        context = getApplication(),
                        customerName = cName,
                        businessName = bName,
                        categories = cats
                    )
                    voiceManager.speakText("Partnership interest received from $cName.")
                }
            }
            "PARTNERSHIP_DECISION" -> {
                val reqId = ev.payload.optString("id", "").trim()
                val accept = ev.payload.optBoolean("accept", false)
                val reply = ev.payload.optString("adminReply", "")
                val updAt = ev.payload.optLong("updatedAt", System.currentTimeMillis())
                if (reqId.isNotBlank()) {
                    val nextStatus = if (accept) PartnershipInterestStatus.ACCEPTED else PartnershipInterestStatus.REJECTED
                    val updatedReqs = _partnershipInterestRequests.value.map { r ->
                        if (r.id == reqId) r.copy(status = nextStatus, adminReply = reply, updatedAt = updAt) else r
                    }
                    _partnershipInterestRequests.value = updatedReqs
                    persistPartnershipInterestRequests(updatedReqs)
                    ShopNotificationHelper.notifyCustomerPartnershipDecision(
                        context = getApplication(),
                        accepted = accept,
                        adminReply = reply
                    )
                }
            }
            "PARTNERSHIP_CHAT" -> {
                val msgId = ev.payload.optString("id", "").trim()
                val text = ev.payload.optString("text", "").trim()
                if (msgId.isNotBlank() && text.isNotBlank() && _partnershipChatMessages.value.none { it.id == msgId }) {
                    val incoming = PartnershipChatMessage(
                        id = msgId,
                        threadKey = ev.payload.optString("threadKey", "global"),
                        partnerId = ev.payload.optString("partnerId", ""),
                        customerId = ev.payload.optString("customerId", ""),
                        customerPhone = ev.payload.optString("customerPhone", ""),
                        senderName = ev.payload.optString("senderName", "Partner"),
                        senderRole = ev.payload.optString("senderRole", "PARTNER"),
                        text = text,
                        timestamp = ev.payload.optLong("timestamp", System.currentTimeMillis())
                    )
                    val updated = (_partnershipChatMessages.value + incoming)
                        .distinctBy { it.id }
                        .sortedBy { it.timestamp }
                        .takeLast(300)
                    _partnershipChatMessages.value = updated
                    persistPartnershipChatMessages(updated)
                }
            }
            "APP_UPDATE" -> {
                val remoteCode = ev.payload.optInt("versionCode", 1).coerceAtLeast(1)
                val remoteName = ev.payload.optString("versionName", "1.0").trim().ifBlank { "1.0" }
                val notes = ev.payload.optString("releaseNotes", "").trim()
                val dlUrl = com.example.util.WebPortalExporter.normalizeApkOrPortalUrl(
                    ev.payload.optString("updateUrl", "")
                ).ifBlank {
                    com.example.util.WebPortalExporter.DEFAULT_GITHUB_APK_RELEASE_URL
                }
                val (installedCode, installedName) = getInstalledAppVersion()
                if (isRemoteAppVersionNewer(remoteCode, remoteName, installedCode, installedName)) {
                    val updatedProfile = _storeProfile.value.copy(
                        latestAppVersionCode = maxOf(remoteCode, _storeProfile.value.latestAppVersionCode),
                        latestAppVersionName = remoteName,
                        updateReleaseNotes = notes.ifBlank { _storeProfile.value.updateReleaseNotes },
                        apkDownloadUrl = dlUrl.ifBlank { _storeProfile.value.apkDownloadUrl }
                    )
                    persistStoreProfileLocally(updatedProfile, pendingPush = false)
                    evaluateAppUpdateStatusAndNotify(
                        remoteManifest = AppUpdateManifest(
                            versionCode = remoteCode,
                            versionName = remoteName,
                            releaseNotes = notes,
                            downloadUrl = dlUrl
                        ),
                        showPopupIfNew = true,
                        forcePopup = true
                    )
                }
            }
            "CHAT" -> {
                if (ev.roomId == state.roomId || state.roomId.isBlank()) {
                    val isFromAdmin = ev.payload.optBoolean("isFromAdmin", false)
                    val senderName = ev.payload.optString("senderName", if (isFromAdmin) "Admin Desk" else "Customer")
                    val textBody = ev.payload.optString("text", "")
                    val tsNow = System.currentTimeMillis()
                    val msg = LiveCallMessage(
                        id = UUID.randomUUID().toString().take(8),
                        senderName = senderName,
                        isFromAdmin = isFromAdmin,
                        text = textBody,
                        attachedTag = ev.payload.optString("attachedTag", ""),
                        timestamp = tsNow
                    )
                    if (msg.text.isNotBlank()) {
                        _liveCallState.value = state.copy(
                            chatMessages = (state.chatMessages + msg).takeLast(60)
                        )
                        recordLiveChatHistoryEntry(
                            roomId = ev.roomId.ifBlank { state.roomId },
                            customerId = ev.payload.optString("customerId", ""),
                            customerName = ev.payload.optString("customerName", senderName),
                            customerPhone = ev.payload.optString("customerPhone", ""),
                            senderName = senderName,
                            isFromAdmin = isFromAdmin,
                            text = textBody,
                            timestamp = tsNow
                        )
                        if (isFromAdmin) {
                            ShopNotificationHelper.notifyCustomerLiveMessage(
                                context = getApplication(),
                                senderName = senderName,
                                messageText = textBody,
                                roomId = ev.roomId.ifBlank { state.roomId }
                            )
                        }
                    }
                }
            }
            "WEBRTC" -> {
                if (ev.roomId == state.roomId) {
                    val rawSignal = ev.payload.optString("signal", "")
                    if (rawSignal.isNotBlank()) {
                        _inboundWebRtcSignal.value = rawSignal
                    }
                }
            }
            "PRE_ORDER" -> {
                val poId = ev.payload.optString("id", "PRE-ORDER")
                val poCust = ev.payload.optString("customerName", "Customer")
                val poProd = ev.payload.optString("productName", "Special Request")
                val poBrand = ev.payload.optString("brandName", "")
                val isAdmin = isKnownAdminDevice()
                if (isAdmin && poId !in getNotifiedPreOrderIds()) {
                    markPreOrdersNotified(listOf(poId))
                    ShopNotificationHelper.notifyAdminNewPreOrder(
                        context = getApplication(),
                        requestId = poId,
                        customerName = poCust,
                        productName = poProd,
                        brandName = poBrand
                    )
                    voiceManager.speakText("New Pre-Order Request received from $poCust for $poProd.")
                }
                viewModelScope.launch {
                    syncPreOrdersWithCloudInternal(notifyOnNewRemote = isAdmin)
                }
            }
            "APP_MAINTENANCE" -> {
                val enabled = ev.payload.optBoolean("enabled", false)
                val msg = ev.payload.optString("message", "").trim()
                val isUpgrade = ev.payload.optBoolean("isUpgradeNotice", false)
                val title = if (enabled && isUpgrade) "🔧 App Maintenance & Upgrade Alert" else if (enabled) "🛠️ Store Maintenance Notice" else "✅ Maintenance Complete"
                updateStoreProfile(
                    _storeProfile.value.copy(
                        isMaintenanceMode = enabled,
                        maintenanceMessage = msg,
                        maintenanceStartedAt = if (enabled) ev.payload.optLong("timestamp", System.currentTimeMillis()) else 0L
                    ),
                    syncToCloud = false
                )
                ShopNotificationHelper.notifyAppMaintenance(
                    context = getApplication(),
                    title = title,
                    message = msg.ifBlank { "Shoppapp system maintenance notice." }
                )
            }
            "NEW_PRODUCT" -> {
                val prodId = ev.payload.optString("productId", "")
                val title = ev.payload.optString("title", "New Product Arrival")
                val cat = ev.payload.optString("category", "Featured")
                val price = ev.payload.optDouble("price", 0.0)
                val myPhone = _currentCustomer.value?.phoneNumber?.ifBlank { null } ?: _savedDeliveryInfo.value.phoneNumber
                ShopNotificationHelper.notifyNewProductAlert(
                    context = getApplication(),
                    productTitle = title,
                    category = cat,
                    priceText = "₦${String.format(java.util.Locale.US, "%,.0f", price)}",
                    targetPhone = myPhone
                )
                viewModelScope.launch {
                    if (!repository.supabaseSync.isPlaceholderConfig()) {
                        repository.fetchAndSyncAllFromCloudDetailed()
                    }
                }
            }
            "PAYMENT_CREDIT_ALERT" -> {
                val ordId = ev.payload.optString("orderId", "")
                val ref = ev.payload.optString("ref", "Shoppapp Credit Alert")
                if (ordId.isNotBlank()) {
                    recordOrderCreditAlertReceived(ordId, ref)
                }
            }
            "CUSTOMER_REVIEW" -> {
                val rId = ev.payload.optString("id", UUID.randomUUID().toString())
                val pId = ev.payload.optString("productId", "")
                val pTitle = ev.payload.optString("productTitle", "Product")
                val cId = ev.payload.optString("customerId", "")
                val cName = ev.payload.optString("customerName", "Customer")
                val rating = ev.payload.optInt("rating", 5).coerceIn(1, 5)
                val comment = ev.payload.optString("comment", "")
                if (comment.isNotBlank() && _productReviews.value.none { it.id == rId }) {
                    val rev = ProductReview(
                        id = rId,
                        productId = pId,
                        productTitle = pTitle,
                        customerId = cId,
                        customerName = cName,
                        rating = rating,
                        comment = comment,
                        createdAt = ev.payload.optLong("createdAt", System.currentTimeMillis()),
                        isVerifiedPurchase = true
                    )
                    val updated = listOf(rev) + _productReviews.value
                    _productReviews.value = updated
                    persistProductReviews(updated)
                }
                ShopNotificationHelper.notifyCustomerNewReviewToAdmin(
                    context = getApplication(),
                    reviewerName = cName,
                    productTitle = pTitle,
                    rating = rating
                )
            }
            "SUPABASE_PUSH" -> {
                val pTitle = ev.payload.optString("title", "").trim()
                val pBody = ev.payload.optString("body", "").trim()
                val pAudience = ev.payload.optString("audience", "ALL")
                val pTargetId = ev.payload.optString("targetCustomerId", "")
                val pTargetPhone = ev.payload.optString("targetPhone", "")
                val pTargetEmail = ev.payload.optString("targetEmail", "")
                val pCategory = ev.payload.optString("category", "GENERAL")
                val pRef = ev.payload.optString("referenceId", "")
                val pDedup = ev.payload.optString("dedupKey", "")
                val pId = ev.payload.optString("id", "")
                if (pTitle.isNotBlank() && isSupabasePushTargetedToThisDevice(pAudience, pTargetId, pTargetPhone, pTargetEmail)) {
                    ShopNotificationHelper.deliverSupabasePushNotification(
                        context = getApplication(),
                        id = pId,
                        dedupKey = pDedup,
                        title = pTitle,
                        body = pBody,
                        category = pCategory,
                        referenceId = pRef
                    )
                }
            }
            "SUPABASE_DB_NOTIFICATION" -> {
                val pTitle = ev.payload.optString("title", "").trim()
                val pBody = ev.payload.optString("body", "").trim()
                val pAudience = ev.payload.optString("audience", "ALL")
                val pTargetId = ev.payload.optString("target_customer_id", "")
                val pTargetPhone = ev.payload.optString("target_phone", "")
                val pTargetEmail = ev.payload.optString("target_email", "")
                val pCategory = ev.payload.optString("category", "GENERAL")
                val pRef = ev.payload.optString("reference_id", "")
                val pDedup = ev.payload.optString("dedup_key", "")
                val pId = ev.payload.optString("id", "")
                if (pTitle.isNotBlank() && isSupabasePushTargetedToThisDevice(pAudience, pTargetId, pTargetPhone, pTargetEmail)) {
                    ShopNotificationHelper.deliverSupabasePushNotification(
                        context = getApplication(),
                        id = pId,
                        dedupKey = pDedup,
                        title = pTitle,
                        body = pBody,
                        category = pCategory,
                        referenceId = pRef
                    )
                }
            }
            "SUPABASE_DB_ORDER_UPDATE" -> {
                val ordId = ev.payload.optString("order_id", "").trim()
                val statusStr = ev.payload.optString("status", "").trim()
                val note = ev.payload.optString("verification_note", "").trim()
                val custId = ev.payload.optString("customer_id", "")
                val custPhone = ev.payload.optString("customer_phone", "")
                val custEmail = ev.payload.optString("customer_email", "")
                val parsedStatus = OrderStatus.entries.firstOrNull { it.name.equals(statusStr, ignoreCase = true) }
                if (ordId.isNotBlank() && parsedStatus != null &&
                    isSupabasePushTargetedToThisDevice("CUSTOMER", custId, custPhone, custEmail)
                ) {
                    val localOrd = allOrders.value.find { it.orderId == ordId }
                    val isRepeatedPendingPoll = parsedStatus == OrderStatus.PENDING_VERIFICATION &&
                        localOrd?.status == OrderStatus.PENDING_VERIFICATION
                    val isDuplicateSameState = localOrd != null &&
                        localOrd.status == parsedStatus &&
                        localOrd.verificationNote == note
                    if (!isRepeatedPendingPoll && !isDuplicateSameState) {
                        ShopNotificationHelper.notifyOrderStatusChange(
                            context = getApplication(),
                            orderId = ordId,
                            newStatus = parsedStatus,
                            note = note
                        )
                    }
                    viewModelScope.launch {
                        if (!repository.supabaseSync.isPlaceholderConfig()) {
                            repository.fetchAndSyncAllFromCloudDetailed()
                        }
                    }
                }
            }
            "HANGUP" -> {
                val updated = state.incomingRequests.filterNot { it.roomId == ev.roomId }
                if (ev.roomId == state.roomId) {
                    liveCallTimerJob?.cancel()
                    _liveCallState.value = state.copy(
                        phase = LiveCallPhase.ENDED,
                        incomingRequests = updated,
                        elapsedSeconds = 0,
                        localAudioLevel = 0,
                        remoteAudioLevel = 0,
                        statusBanner = "Call ended."
                    )
                } else {
                    _liveCallState.value = state.copy(incomingRequests = updated)
                }
            }
        }
    }

    fun openLiveCallScreen() {
        startLiveCallSignalingIfConfigured()
        val isAdminDevice = _isAdminUnlocked.value || (_currentCustomer.value?.isAdmin == true)
        _liveCallState.value = _liveCallState.value.copy(
            isAdminRole = isAdminDevice,
            adminOnline = if (isAdminDevice) true else _liveCallState.value.adminOnline
        )
        navigateTo(AppScreen.LIVE_CALL)
    }

    fun selectLiveCallPreMode(mode: LiveCallMode) {
        _liveCallState.value = _liveCallState.value.copy(mode = mode)
    }

    fun startCustomerLiveCall(mode: LiveCallMode, topic: String) {
        startLiveCallSignalingIfConfigured()
        val customer = _currentCustomer.value
        val callerName = customer?.fullName?.takeIf { it.isNotBlank() }
            ?: _savedDeliveryInfo.value.fullName.takeIf { it.isNotBlank() }
            ?: "Shoppapp Customer"
        val callerEmail = customer?.email.orEmpty()
        val callerPhone = customer?.phoneNumber?.takeIf { it.isNotBlank() }
            ?: _savedDeliveryInfo.value.phoneNumber
        val roomId = "call_" + UUID.randomUUID().toString().take(8)
        val cleanTopic = topic.ifBlank { "Live Store Inquiry" }

        val req = LiveCallRequest(
            roomId = roomId,
            callerName = callerName,
            callerEmail = callerEmail,
            callerPhone = callerPhone,
            mode = mode,
            topic = cleanTopic,
            createdAt = System.currentTimeMillis()
        )
        val updatedReqs = (listOf(req) + _liveCallState.value.incomingRequests.filterNot { it.roomId == roomId }).take(10)

        val isChatOnly = mode == LiveCallMode.CHAT
        val initialGreeting = if (isChatOnly) {
            listOf(
                LiveCallMessage(
                    id = UUID.randomUUID().toString().take(8),
                    senderName = "${_storeProfile.value.storeName} Live Chat Desk",
                    isFromAdmin = true,
                    text = "Welcome to ${_storeProfile.value.storeName} Live Chat! Topic: $cleanTopic. Type any message below — switch to Audio Talk or Video Call anytime.",
                    timestamp = System.currentTimeMillis()
                )
            )
        } else {
            emptyList()
        }

        _liveCallState.value = _liveCallState.value.copy(
            phase = if (isChatOnly) LiveCallPhase.CONNECTED else LiveCallPhase.RINGING_OUTGOING,
            mode = mode,
            roomId = roomId,
            peerName = "${_storeProfile.value.storeName} Admin",
            topic = cleanTopic,
            isAdminRole = false,
            isCallerInitiator = true,
            isMicMuted = isChatOnly,
            elapsedSeconds = 0,
            incomingRequests = updatedReqs,
            chatMessages = initialGreeting,
            statusBanner = if (isChatOnly) {
                "Live Chat Connected • Switch to Audio or Video anytime"
            } else {
                "Ringing Admin Desk in ${mode.label} mode..."
            }
        )

        val payload = JSONObject().apply {
            put("callerName", callerName)
            put("callerEmail", callerEmail)
            put("callerPhone", callerPhone)
            put("mode", mode.name)
            put("topic", cleanTopic)
        }
        liveCallClient.sendSignal("RING", roomId, payload)

        val cfg = repository.supabaseSync.getConfig()
        viewModelScope.launch {
            liveCallClient.publishLobbySnapshot(cfg.url, cfg.anonKey, _liveCallState.value.adminOnline, updatedReqs)
        }

        // Activate session immediately
        startLiveCallTimer()
        if (!isChatOnly) {
            viewModelScope.launch {
                delay(1800L)
                val cur = _liveCallState.value
                if (cur.roomId == roomId && cur.phase == LiveCallPhase.RINGING_OUTGOING) {
                    val greetingMsg = LiveCallMessage(
                        id = UUID.randomUUID().toString().take(8),
                        senderName = "${_storeProfile.value.storeName} Live Desk",
                        isFromAdmin = true,
                        text = "Welcome to ${_storeProfile.value.storeName} Interactive ${mode.label} Studio! Topic: $cleanTopic. Your live audio/video is active.",
                        timestamp = System.currentTimeMillis()
                    )
                    _liveCallState.value = cur.copy(
                        phase = LiveCallPhase.CONNECTED,
                        statusBanner = "Live ${mode.label} Interactive Desk Active",
                        chatMessages = (cur.chatMessages + greetingMsg).takeLast(60)
                    )
                    voiceManager.speakText("Welcome to ${_storeProfile.value.storeName} Live ${mode.label} Desk. Topic: $cleanTopic.")
                }
            }
        }
    }

    fun sendInteractiveAudioVisualPrompt(prompt: String) {
        val clean = prompt.trim()
        if (clean.isBlank()) return
        val cur = _liveCallState.value
        sendLiveCallChatMessage(clean)

        val profile = _storeProfile.value
        val latestOrder = allOrders.value.firstOrNull()
        val answerText = when {
            clean.contains("order", ignoreCase = true) || clean.contains("payment", ignoreCase = true) -> {
                if (latestOrder != null) {
                    "Order ${latestOrder.orderId} is ${latestOrder.status.label}. Credit status: ${latestOrder.creditVerificationStatus.label}."
                } else {
                    "You have no recent orders yet. Use Paystack (One-Time Virtual Account, Cards, USSD, or Saved Card) at Checkout for verified Shoppapp Escrow protection and 1-hour release after delivery."
                }
            }
            clean.contains("bank", ignoreCase = true) || clean.contains("account", ignoreCase = true) || clean.contains("pay", ignoreCase = true) -> {
                "${profile.storeName} Paystack-powered checkout generates a uniform Paystack One-Time Virtual Account or hosted Paystack portal session on \"Pay Now\"."
            }
            clean.contains("pre-order", ignoreCase = true) || clean.contains("preorder", ignoreCase = true) -> {
                "Open the Pre-Order form from your account or product details to submit custom items directly to Admin with instant notification."
            }
            else -> {
                "${profile.storeName} has ${allProducts.value.size} active catalog items across ${com.example.data.model.ProductCategory.entries.size} categories ready for dispatch!"
            }
        }

        val botReply = LiveCallMessage(
            id = UUID.randomUUID().toString().take(8),
            senderName = "${profile.storeName} Interactive Desk",
            isFromAdmin = true,
            text = answerText,
            timestamp = System.currentTimeMillis()
        )
        _liveCallState.value = _liveCallState.value.copy(
            chatMessages = (_liveCallState.value.chatMessages + botReply).takeLast(60),
            statusBanner = "Interactive Audio Reply Active"
        )
        voiceManager.speakText(answerText)
    }

    fun answerIncomingLiveCall(request: LiveCallRequest, answerMode: LiveCallMode = request.mode) {
        startLiveCallSignalingIfConfigured()
        val adminName = _storeProfile.value.storeName.ifBlank { "Shoppapp" } + " Admin"
        val remaining = _liveCallState.value.incomingRequests.filterNot { it.roomId == request.roomId }
        val isChatOnly = answerMode == LiveCallMode.CHAT
        val introMsgs = if (isChatOnly) {
            listOf(
                LiveCallMessage(
                    id = UUID.randomUUID().toString().take(8),
                    senderName = adminName,
                    isFromAdmin = true,
                    text = "Admin joined Live Chat with ${request.callerName} (Topic: ${request.topic}).",
                    timestamp = System.currentTimeMillis()
                )
            )
        } else {
            emptyList()
        }
        _liveCallState.value = _liveCallState.value.copy(
            phase = if (isChatOnly) LiveCallPhase.CONNECTED else LiveCallPhase.CONNECTING,
            mode = answerMode,
            roomId = request.roomId,
            peerName = request.callerName,
            topic = request.topic,
            isAdminRole = true,
            isCallerInitiator = false,
            isMicMuted = isChatOnly,
            elapsedSeconds = 0,
            adminOnline = true,
            incomingRequests = remaining,
            chatMessages = introMsgs,
            statusBanner = if (isChatOnly) {
                "Live Chat active with ${request.callerName}"
            } else {
                "Connecting live ${answerMode.label.lowercase()} with ${request.callerName}..."
            }
        )
        if (isChatOnly) startLiveCallTimer()
        navigateTo(AppScreen.LIVE_CALL)
        liveCallClient.sendSignal(
            "ACCEPT",
            request.roomId,
            JSONObject().apply {
                put("responderName", adminName)
                put("mode", answerMode.name)
            }
        )
        val cfg = repository.supabaseSync.getConfig()
        viewModelScope.launch {
            liveCallClient.publishLobbySnapshot(cfg.url, cfg.anonKey, true, remaining)
        }
    }

    fun declineIncomingLiveCall(request: LiveCallRequest) {
        val remaining = _liveCallState.value.incomingRequests.filterNot { it.roomId == request.roomId }
        _liveCallState.value = _liveCallState.value.copy(incomingRequests = remaining)
        liveCallClient.sendSignal(
            "DECLINE",
            request.roomId,
            JSONObject().apply { put("reason", "Admin declined or is assisting another customer.") }
        )
        val cfg = repository.supabaseSync.getConfig()
        viewModelScope.launch {
            liveCallClient.publishLobbySnapshot(cfg.url, cfg.anonKey, _liveCallState.value.adminOnline, remaining)
        }
    }

    fun switchLiveCallMode(newMode: LiveCallMode) {
        val state = _liveCallState.value
        if (state.mode == newMode) return
        val actor = if (state.isAdminRole) "Admin" else (_currentCustomer.value?.fullName ?: "Customer")
        _liveCallState.value = state.copy(
            mode = newMode,
            statusBanner = if (state.phase == LiveCallPhase.CONNECTED || state.phase == LiveCallPhase.CONNECTING) {
                "Switched live to ${newMode.label}"
            } else {
                ""
            }
        )
        if (state.roomId.isNotBlank() && state.phase != LiveCallPhase.IDLE && state.phase != LiveCallPhase.ENDED) {
            liveCallClient.sendSignal(
                "MODE_SWITCH",
                state.roomId,
                JSONObject().apply {
                    put("mode", newMode.name)
                    put("actorName", actor)
                }
            )
        }
    }

    fun toggleLiveCallMicMute() {
        val cur = _liveCallState.value
        _liveCallState.value = cur.copy(isMicMuted = !cur.isMicMuted)
    }

    fun toggleLiveCallSpeaker() {
        val cur = _liveCallState.value
        _liveCallState.value = cur.copy(isSpeakerOn = !cur.isSpeakerOn)
    }

    fun flipLiveCallCamera() {
        val cur = _liveCallState.value
        _liveCallState.value = cur.copy(isUsingFrontCamera = !cur.isUsingFrontCamera)
    }

    fun setAdminCallAvailability(online: Boolean) {
        startLiveCallSignalingIfConfigured()
        _liveCallState.value = _liveCallState.value.copy(adminOnline = online)
        val cfg = repository.supabaseSync.getConfig()
        viewModelScope.launch {
            liveCallClient.publishLobbySnapshot(cfg.url, cfg.anonKey, online, _liveCallState.value.incomingRequests)
        }
    }

    fun sendLiveCallChatMessage(text: String, attachedTag: String = "") {
        val clean = text.trim()
        if (clean.isBlank() && attachedTag.isBlank()) return
        val state = _liveCallState.value
        val sender = if (state.isAdminRole) {
            "Admin Desk"
        } else {
            _currentCustomer.value?.fullName?.ifBlank { "Customer" } ?: "Customer"
        }
        val tsNow = System.currentTimeMillis()
        val msg = LiveCallMessage(
            id = UUID.randomUUID().toString().take(8),
            senderName = sender,
            isFromAdmin = state.isAdminRole,
            text = clean.ifBlank { "Shared $attachedTag" },
            attachedTag = attachedTag,
            timestamp = tsNow
        )
        _liveCallState.value = state.copy(chatMessages = (state.chatMessages + msg).takeLast(60))
        val cust = _currentCustomer.value
        recordLiveChatHistoryEntry(
            roomId = state.roomId,
            customerId = cust?.id.orEmpty(),
            customerName = if (state.isAdminRole) state.peerName else (cust?.fullName?.ifBlank { sender } ?: sender),
            customerPhone = cust?.phoneNumber.orEmpty(),
            senderName = sender,
            isFromAdmin = state.isAdminRole,
            text = msg.text,
            timestamp = tsNow
        )
        if (state.roomId.isNotBlank()) {
            liveCallClient.sendSignal(
                "CHAT",
                state.roomId,
                JSONObject().apply {
                    put("senderName", sender)
                    put("isFromAdmin", state.isAdminRole)
                    put("customerId", cust?.id.orEmpty())
                    put("customerName", cust?.fullName.orEmpty())
                    put("customerPhone", cust?.phoneNumber.orEmpty())
                    put("text", msg.text)
                    put("attachedTag", attachedTag)
                }
            )
        }
    }

    private val _blockedChatSenders = MutableStateFlow<Set<String>>(
        (adminPrefs.getStringSet("blocked_chat_senders", emptySet()) ?: emptySet()).toSet()
    )
    val blockedChatSenders: StateFlow<Set<String>> = _blockedChatSenders.asStateFlow()

    private val _ugcSafetyReports = MutableStateFlow<List<com.example.data.model.UgcSafetyReport>>(emptyList())
    val ugcSafetyReports: StateFlow<List<com.example.data.model.UgcSafetyReport>> = _ugcSafetyReports.asStateFlow()

    fun reportChatUserOrMessage(
        senderName: String,
        messageId: String,
        messageText: String,
        reason: String
    ) {
        val cleanReason = reason.trim().ifBlank { "Abusive / Suspicious message" }
        val report = com.example.data.model.UgcSafetyReport(
            targetSenderName = senderName,
            messageId = messageId,
            messageExcerpt = messageText.take(160),
            reason = cleanReason,
            roomId = _liveCallState.value.roomId
        )
        _ugcSafetyReports.value = (listOf(report) + _ugcSafetyReports.value).take(50)
        viewModelScope.launch {
            if (!repository.supabaseSync.isPlaceholderConfig()) {
                repository.supabaseSync.reportSecurityTelemetryToCloud(
                    eventType = "UGC_SAFETY_REPORT",
                    severity = "WARNING",
                    details = "Sender=$senderName; Reason=$cleanReason; Excerpt=${messageText.take(80)}",
                    appVersion = getInstalledAppVersion().second,
                    signingSha256 = "ugc_mod"
                )
            }
        }
    }

    fun blockChatSender(senderName: String) {
        val clean = senderName.trim()
        if (clean.isBlank()) return
        val next = _blockedChatSenders.value + clean
        _blockedChatSenders.value = next
        adminPrefs.edit().putStringSet("blocked_chat_senders", next).apply()
    }

    fun unblockChatSender(senderName: String) {
        val clean = senderName.trim()
        val next = _blockedChatSenders.value - clean
        _blockedChatSenders.value = next
        adminPrefs.edit().putStringSet("blocked_chat_senders", next).apply()
    }

    fun togglePartnerProductOfferFlag(
        partnerId: String,
        productId: String,
        offerType: String,
        enabled: Boolean,
        onComplete: (Boolean, String) -> Unit
    ) {
        val partner = _partnerOrganizations.value.find { it.id == partnerId }
        if (partner == null) {
            onComplete(false, "Partner organization not found.")
            return
        }
        if (partner.status != PartnerAgreementStatus.FINALIZED) {
            onComplete(false, "Partner MOU must be finalized before toggling product offer flags.")
            return
        }
        val normalizedType = offerType.trim().uppercase()
        val mouPermits = when (normalizedType) {
            "BARGAIN" -> partner.bargainAgreed
            "PROMO" -> partner.promoAgreed
            "LOYALTY" -> partner.loyaltyAgreed
            else -> false
        }
        if (enabled && !mouPermits) {
            onComplete(
                false,
                "Blocked by Signed MOU: '$normalizedType' offer was not agreed in ${partner.businessName}'s MOU."
            )
            return
        }
        val updatedSubs = _partnerSubmissions.value.map { sub ->
            if (sub.partnerId == partnerId && (sub.publishedProductId == productId || sub.id == productId || sub.partnerProductId == productId)) {
                when (normalizedType) {
                    "BARGAIN" -> sub.copy(isBargainActive = enabled)
                    "PROMO" -> sub.copy(isPromoActive = enabled)
                    "LOYALTY" -> sub.copy(isLoyaltyActive = enabled)
                    else -> sub
                }
            } else sub
        }
        _partnerSubmissions.value = updatedSubs
        persistPartnerSubmissions(updatedSubs)

        val currentProd = allProducts.value.find { it.id == productId || (it.partnerId == partnerId && it.partnerProductId == productId) }
        if (currentProd != null) {
            val updatedProd = when (normalizedType) {
                "BARGAIN" -> currentProd.copy(isBargainActive = enabled)
                "PROMO" -> currentProd.copy(isPromoActive = enabled)
                "LOYALTY" -> currentProd.copy(isLoyaltyActive = enabled)
                else -> currentProd
            }
            viewModelScope.launch {
                repository.saveProduct(updatedProd)
            }
        }
        onComplete(true, "Updated $normalizedType offer status (${if (enabled) "ACTIVE" else "INACTIVE"}) for product.")
    }

    fun openAdminLiveChatSession(customerName: String = "Customer", customerPhone: String = "") {
        startLiveCallSignalingIfConfigured()
        val roomId = "chat_" + UUID.randomUUID().toString().take(8)
        val adminName = _storeProfile.value.storeName.ifBlank { "Shoppapp" } + " Admin"
        _liveCallState.value = _liveCallState.value.copy(
            phase = LiveCallPhase.CONNECTED,
            mode = LiveCallMode.CHAT,
            roomId = roomId,
            peerName = customerName.ifBlank { "Customer" },
            topic = "Direct Live Chat Support",
            isAdminRole = true,
            isCallerInitiator = true,
            isMicMuted = true,
            elapsedSeconds = 0,
            adminOnline = true,
            chatMessages = listOf(
                LiveCallMessage(
                    id = UUID.randomUUID().toString().take(8),
                    senderName = adminName,
                    isFromAdmin = true,
                    text = "Live Chat opened with ${customerName.ifBlank { "Customer" }}${if (customerPhone.isNotBlank()) " ($customerPhone)" else ""}.",
                    timestamp = System.currentTimeMillis()
                )
            ),
            statusBanner = "Live Chat Active • ${customerName.ifBlank { "Customer" }}"
        )
        startLiveCallTimer()
        navigateTo(AppScreen.LIVE_CALL)
    }

    fun sendWebRtcOutboundSignal(signalJson: String) {
        val roomId = _liveCallState.value.roomId
        if (roomId.isBlank()) return
        liveCallClient.sendSignal(
            "WEBRTC",
            roomId,
            JSONObject().apply { put("signal", signalJson) }
        )
    }

    fun onWebRtcConnectionState(rawState: String) {
        val cur = _liveCallState.value
        when (rawState.lowercase()) {
            "connected" -> {
                if (cur.phase != LiveCallPhase.CONNECTED) {
                    _liveCallState.value = cur.copy(
                        phase = LiveCallPhase.CONNECTED,
                        statusBanner = "Live ${cur.mode.label} connected"
                    )
                    startLiveCallTimer()
                }
            }
            "reconnecting", "disconnected" -> {
                if (cur.phase == LiveCallPhase.CONNECTED) {
                    _liveCallState.value = cur.copy(
                        phase = LiveCallPhase.RECONNECTING,
                        statusBanner = "Network unstable — reconnecting live stream..."
                    )
                }
            }
            "failed" -> {
                _liveCallState.value = cur.copy(
                    phase = LiveCallPhase.RECONNECTING,
                    statusBanner = "Re-negotiating peer route..."
                )
            }
        }
    }

    private fun startLiveCallTimer() {
        liveCallTimerJob?.cancel()
        liveCallTimerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                val cur = _liveCallState.value
                if (cur.phase == LiveCallPhase.CONNECTED || cur.phase == LiveCallPhase.RECONNECTING) {
                    _liveCallState.value = cur.copy(elapsedSeconds = cur.elapsedSeconds + 1)
                } else {
                    break
                }
            }
        }
    }

    fun onWebRtcAudioLevels(local: Int, remote: Int) {
        val cur = _liveCallState.value
        _liveCallState.value = cur.copy(localAudioLevel = local, remoteAudioLevel = remote)
    }

    fun onWebRtcMediaError(msg: String) {
        _liveCallState.value = _liveCallState.value.copy(statusBanner = msg)
    }

    fun consumeInboundWebRtcSignal() {
        _inboundWebRtcSignal.value = null
    }

    fun resetLiveCallToIdle() {
        liveCallTimerJob?.cancel()
        val cur = _liveCallState.value
        _liveCallState.value = cur.copy(
            phase = LiveCallPhase.IDLE,
            roomId = "",
            elapsedSeconds = 0,
            localAudioLevel = 0,
            remoteAudioLevel = 0,
            statusBanner = ""
        )
    }

    fun endLiveCall() {
        liveCallTimerJob?.cancel()
        val cur = _liveCallState.value
        if (cur.roomId.isNotBlank()) {
            liveCallClient.sendSignal("HANGUP", cur.roomId)
            val remaining = cur.incomingRequests.filterNot { it.roomId == cur.roomId }
            val cfg = repository.supabaseSync.getConfig()
            viewModelScope.launch {
                liveCallClient.publishLobbySnapshot(cfg.url, cfg.anonKey, cur.adminOnline, remaining)
            }
        }
        _liveCallState.value = cur.copy(
            phase = LiveCallPhase.IDLE,
            roomId = "",
            elapsedSeconds = 0,
            localAudioLevel = 0,
            remoteAudioLevel = 0,
            incomingRequests = cur.incomingRequests.filterNot { it.roomId == cur.roomId },
            statusBanner = ""
        )
    }

    // ====================================================================
    // HANGING ADMIN CUSTOMER NAME ALERTS (ORDERS & ALL CUSTOMER MESSAGES)
    // Stay pinned visibly on Admin Control Room until Admin clicks the name
    // ====================================================================
    private val _acknowledgedAdminAlertKeys = MutableStateFlow(
        adminPrefs.getStringSet("admin_ack_hanging_alerts", emptySet())?.toSet() ?: emptySet()
    )

    private val _focusedAdminOrderId = MutableStateFlow<String?>(null)
    val focusedAdminOrderId: StateFlow<String?> = _focusedAdminOrderId.asStateFlow()

    private val _activeAdminAlertMessage = MutableStateFlow<AdminHangingCustomerAlert?>(null)
    val activeAdminAlertMessage: StateFlow<AdminHangingCustomerAlert?> = _activeAdminAlertMessage.asStateFlow()

    val hangingAdminAlerts: StateFlow<List<AdminHangingCustomerAlert>> by lazy {
        val primaryFlow = combine(
            allOrders,
            _preOrderRequests,
            _supportTickets,
            _returnRequests,
            _productReviews
        ) { orders, preOrders, tickets, returns, reviews ->
            buildList {
                orders.filter { it.status == OrderStatus.PENDING_VERIFICATION }.forEach { ord ->
                    val name = ord.customerName.ifBlank { ord.senderName.ifBlank { "Customer" } }
                    add(
                        AdminHangingCustomerAlert(
                            alertKey = "order_${ord.orderId}",
                            customerName = name,
                            customerPhone = ord.customerPhone,
                            category = AdminAlertCategory.ORDER,
                            title = "Order ${ord.orderId} (${ord.paymentMethod.title})",
                            messageBody = "Total: ₦${String.format(Locale.US, "%,.0f", ord.totalAmount)}\nItems: ${ord.itemsSummary}\nRef: ${ord.paymentReference}",
                            referenceId = ord.orderId,
                            createdAt = ord.createdAt
                        )
                    )
                }
                preOrders.filter { it.status == com.example.data.model.PreOrderStatus.PENDING }.forEach { req ->
                    add(
                        AdminHangingCustomerAlert(
                            alertKey = "preorder_${req.id}",
                            customerName = req.customerName.ifBlank { "Customer" },
                            customerPhone = req.customerPhone,
                            category = AdminAlertCategory.PRE_ORDER,
                            title = "Pre-Order: ${req.productName}",
                            messageBody = "Brand: ${req.brandName} • Budget: ₦${String.format(Locale.US, "%,.0f", req.targetBudget)}\n${req.description}".trim(),
                            referenceId = req.id,
                            createdAt = req.createdAt
                        )
                    )
                }
                tickets.filter {
                    it.status == SupportTicketStatus.OPEN || it.status == SupportTicketStatus.IN_PROGRESS
                }.forEach { tkt ->
                    add(
                        AdminHangingCustomerAlert(
                            alertKey = "ticket_${tkt.id}",
                            customerName = tkt.customerName.ifBlank { "Customer" },
                            customerPhone = tkt.customerPhone,
                            category = AdminAlertCategory.SUPPORT_TICKET,
                            title = "Support Ticket: ${tkt.subject}",
                            messageBody = tkt.message,
                            referenceId = tkt.id,
                            createdAt = tkt.createdAt
                        )
                    )
                }
                returns.filter { it.status == ReturnRefundStatus.PENDING_REVIEW }.forEach { ret ->
                    add(
                        AdminHangingCustomerAlert(
                            alertKey = "return_${ret.id}",
                            customerName = ret.customerName.ifBlank { "Customer" },
                            customerPhone = ret.customerPhone,
                            category = AdminAlertCategory.RETURN_REQUEST,
                            title = "Return / Refund (${ret.orderId})",
                            messageBody = "Reason: ${ret.reason}\n${ret.details}".trim(),
                            referenceId = ret.id,
                            createdAt = ret.createdAt
                        )
                    )
                }
                reviews.filter { it.adminReply.isBlank() }.forEach { rev ->
                    add(
                        AdminHangingCustomerAlert(
                            alertKey = "review_${rev.id}",
                            customerName = rev.customerName.ifBlank { "Customer" },
                            customerPhone = "",
                            category = AdminAlertCategory.PRODUCT_REVIEW,
                            title = "Product Review (${rev.rating}★): ${rev.productTitle}",
                            messageBody = rev.comment,
                            referenceId = rev.id,
                            createdAt = rev.createdAt
                        )
                    )
                }
            }
        }

        val secondaryFlow = combine(
            _customerChatHistory,
            _liveCallState,
            _partnershipInterestRequests,
            _acknowledgedAdminAlertKeys
        ) { chats, liveState, partners, acked ->
            val secondaryAlerts = buildList {
                liveState.incomingRequests.forEach { req ->
                    add(
                        AdminHangingCustomerAlert(
                            alertKey = "live_${req.roomId}",
                            customerName = req.callerName.ifBlank { "Customer" },
                            customerPhone = req.callerPhone,
                            category = AdminAlertCategory.LIVE_MESSAGE,
                            title = "Live ${req.mode.label} Request",
                            messageBody = "Topic: ${req.topic}",
                            referenceId = req.roomId,
                            createdAt = req.createdAt
                        )
                    )
                }
                chats.filter { !it.isFromAdmin }.forEach { msg ->
                    val name = msg.customerName.ifBlank { msg.senderName.ifBlank { "Customer" } }
                    add(
                        AdminHangingCustomerAlert(
                            alertKey = "chat_${msg.id}",
                            customerName = name,
                            customerPhone = msg.customerPhone,
                            category = AdminAlertCategory.LIVE_MESSAGE,
                            title = "Customer Message ($name)",
                            messageBody = msg.text,
                            referenceId = msg.roomId.ifBlank { msg.id },
                            createdAt = msg.timestamp
                        )
                    )
                }
                partners.filter { it.status == PartnershipInterestStatus.PENDING }.forEach { p ->
                    add(
                        AdminHangingCustomerAlert(
                            alertKey = "partner_${p.id}",
                            customerName = p.customerName.ifBlank { p.businessName.ifBlank { "Customer" } },
                            customerPhone = p.customerPhone,
                            category = AdminAlertCategory.PARTNERSHIP,
                            title = "Partnership Request (${p.businessName})",
                            messageBody = p.note,
                            referenceId = p.id,
                            createdAt = p.createdAt
                        )
                    )
                }
            }
            secondaryAlerts to acked
        }

        combine(primaryFlow, secondaryFlow) { primary, (secondary, acked) ->
            (primary + secondary)
                .filterNot { it.alertKey in acked }
                .sortedByDescending { it.createdAt }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    fun acknowledgeAndOpenAdminAlert(alert: AdminHangingCustomerAlert) {
        val updatedAck = _acknowledgedAdminAlertKeys.value + alert.alertKey
        _acknowledgedAdminAlertKeys.value = updatedAck
        adminPrefs.edit().putStringSet("admin_ack_hanging_alerts", updatedAck).apply()
        selectAdminTab(alert.category.targetTab)
        if (alert.category == AdminAlertCategory.ORDER) {
            _focusedAdminOrderId.value = alert.referenceId
        } else {
            _activeAdminAlertMessage.value = alert
        }
    }

    fun clearFocusedAdminOrder() {
        _focusedAdminOrderId.value = null
    }

    fun dismissActiveAdminAlertMessage() {
        _activeAdminAlertMessage.value = null
    }

    // =========================================================================
    // SHOPPAPP PICKUP STATIONS, MULTI-BATCH PAYSTACK ONE-TIME ACCOUNTS & VAT/FX
    // =========================================================================
    private val _pickupStations = MutableStateFlow(DeliveryZoneHelper.loadPickupStations(application))
    val pickupStations: StateFlow<List<PickupStation>> = _pickupStations.asStateFlow()

    private val _selectedPickupState = MutableStateFlow(
        adminPrefs.getString("selected_pickup_state", "Lagos") ?: "Lagos"
    )
    val selectedPickupState: StateFlow<String> = _selectedPickupState.asStateFlow()

    private val _selectedPickupStationId = MutableStateFlow(
        adminPrefs.getString("selected_pickup_station_id", "") ?: ""
    )

    val selectedPickupStation: StateFlow<PickupStation> = combine(
        _pickupStations,
        _selectedPickupState,
        _selectedPickupStationId
    ) { stations, stateName, stationId ->
        stations.firstOrNull { it.id == stationId && it.isActive }
            ?: stations.firstOrNull { it.state.equals(stateName, ignoreCase = true) && it.isActive }
            ?: stations.firstOrNull { it.isActive }
            ?: DeliveryZoneHelper.defaultPickupStations.first()
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        DeliveryZoneHelper.loadPickupStations(application).first()
    )

    private val _pickupLateFeeNaira = MutableStateFlow(DeliveryZoneHelper.loadLatePickupFeeNaira(application))
    val pickupLateFeeNaira: StateFlow<Double> = _pickupLateFeeNaira.asStateFlow()

    private val _orderPickupBatches = MutableStateFlow(DeliveryZoneHelper.loadOrderPickupBatches(application))
    val orderPickupBatches: StateFlow<List<OrderPickupBatch>> = _orderPickupBatches.asStateFlow()

    private val _vatPercent = MutableStateFlow(
        adminPrefs.getFloat("store_vat_percent", 0.0f).toDouble().coerceIn(0.0, 25.0)
    )
    val vatPercent: StateFlow<Double> = _vatPercent.asStateFlow()

    private val _isVatPercentLocked = MutableStateFlow(
        adminPrefs.getBoolean("lock_vat_percent", false)
    )
    val isVatPercentLocked: StateFlow<Boolean> = _isVatPercentLocked.asStateFlow()

    fun setVatPercentLocked(locked: Boolean) {
        _isVatPercentLocked.value = locked
        adminPrefs.edit().putBoolean("lock_vat_percent", locked).apply()
    }

    fun toggleVatPercentLock(): Boolean {
        val next = !_isVatPercentLocked.value
        setVatPercentLocked(next)
        return next
    }

    private val _isPickupHoldingFeeLocked = MutableStateFlow(
        adminPrefs.getBoolean("lock_pickup_holding_fee", false)
    )
    val isPickupHoldingFeeLocked: StateFlow<Boolean> = _isPickupHoldingFeeLocked.asStateFlow()

    fun setPickupHoldingFeeLocked(locked: Boolean) {
        _isPickupHoldingFeeLocked.value = locked
        adminPrefs.edit().putBoolean("lock_pickup_holding_fee", locked).apply()
    }

    fun togglePickupHoldingFeeLock(): Boolean {
        val next = !_isPickupHoldingFeeLocked.value
        setPickupHoldingFeeLocked(next)
        return next
    }

    private val _isPoaMinAmountLocked = MutableStateFlow(
        adminPrefs.getBoolean("lock_poa_min_amount", false)
    )
    val isPoaMinAmountLocked: StateFlow<Boolean> = _isPoaMinAmountLocked.asStateFlow()

    fun setPoaMinAmountLocked(locked: Boolean) {
        _isPoaMinAmountLocked.value = locked
        adminPrefs.edit().putBoolean("lock_poa_min_amount", locked).apply()
    }

    fun togglePoaMinAmountLock(): Boolean {
        val next = !_isPoaMinAmountLocked.value
        setPoaMinAmountLocked(next)
        return next
    }

    private val _isPoaMaxAmountLocked = MutableStateFlow(
        adminPrefs.getBoolean("lock_poa_max_amount", false)
    )
    val isPoaMaxAmountLocked: StateFlow<Boolean> = _isPoaMaxAmountLocked.asStateFlow()

    fun setPoaMaxAmountLocked(locked: Boolean) {
        _isPoaMaxAmountLocked.value = locked
        adminPrefs.edit().putBoolean("lock_poa_max_amount", locked).apply()
    }

    fun togglePoaMaxAmountLock(): Boolean {
        val next = !_isPoaMaxAmountLocked.value
        setPoaMaxAmountLocked(next)
        return next
    }

    private val _isPoaCoverageAreaLocked = MutableStateFlow(
        adminPrefs.getBoolean("lock_poa_coverage_area", false)
    )
    val isPoaCoverageAreaLocked: StateFlow<Boolean> = _isPoaCoverageAreaLocked.asStateFlow()

    fun setPoaCoverageAreaLocked(locked: Boolean) {
        _isPoaCoverageAreaLocked.value = locked
        adminPrefs.edit().putBoolean("lock_poa_coverage_area", locked).apply()
    }

    fun togglePoaCoverageAreaLock(): Boolean {
        val next = !_isPoaCoverageAreaLocked.value
        setPoaCoverageAreaLocked(next)
        return next
    }

    fun updateVatPercent(percent: Double) {
        val clean = percent.coerceIn(0.0, 25.0)
        _vatPercent.value = clean
        adminPrefs.edit().putFloat("store_vat_percent", clean.toFloat()).apply()
    }

    fun refreshPickupStateFromPrefs() {
        _pickupStations.value = DeliveryZoneHelper.loadPickupStations(getApplication())
        _pickupLateFeeNaira.value = DeliveryZoneHelper.loadLatePickupFeeNaira(getApplication())
        _orderPickupBatches.value = DeliveryZoneHelper.loadOrderPickupBatches(getApplication())
        _deliveryZones.value = DeliveryZoneHelper.loadDeliveryZones(getApplication())
    }

    fun selectPickupState(stateName: String) {
        _selectedPickupState.value = stateName
        adminPrefs.edit().putString("selected_pickup_state", stateName).apply()
        val matchInState = _pickupStations.value.firstOrNull {
            it.isActive && it.state.equals(stateName, ignoreCase = true)
        }
        if (matchInState != null) {
            selectPickupStation(matchInState)
        }
    }

    fun selectPickupStation(station: PickupStation) {
        _selectedPickupState.value = station.state
        _selectedPickupStationId.value = station.id
        adminPrefs.edit().apply {
            putString("selected_pickup_state", station.state)
            putString("selected_pickup_station_id", station.id)
            _currentCustomer.value?.id?.takeIf { it.isNotBlank() }?.let { cid ->
                putString("customer_pickup_station_id_$cid", station.id)
            }
        }.apply()
    }

    fun updateDeliveryAddressAndPickupStationForRelocation(
        fullName: String = "",
        phoneNumber: String = "",
        newDeliveryAddress: String,
        newPickupStation: PickupStation,
        keepPickupDeliveryZone: Boolean = false,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        val cleanAddress = newDeliveryAddress.trim()
        if (cleanAddress.isBlank()) {
            onComplete?.invoke(false, "Please enter your new delivery address.")
            return
        }
        val curInfo = _savedDeliveryInfo.value
        val curCust = _currentCustomer.value
        val resolvedName = fullName.trim()
            .ifBlank { curCust?.fullName?.trim().orEmpty() }
            .ifBlank { curInfo.fullName.trim() }
        val resolvedPhone = phoneNumber.trim()
            .ifBlank { curCust?.phoneNumber?.trim().orEmpty() }
            .ifBlank { curInfo.phoneNumber.trim() }

        saveCustomerDeliveryInfo(resolvedName, resolvedPhone, cleanAddress)
        selectPickupStation(newPickupStation)

        val zonePool = _deliveryZones.value
        val nextZone = if (keepPickupDeliveryZone || _selectedDeliveryZone.value.id == "zone_pickup") {
            zonePool.firstOrNull { it.id == "zone_pickup" } ?: DeliveryZoneHelper.zones.first()
        } else {
            DeliveryZoneHelper.findZoneForStation(newPickupStation, zonePool)
        }
        selectDeliveryZone(nextZone)

        val currentDefault = _savedAddresses.value.firstOrNull { it.isDefault } ?: _savedAddresses.value.firstOrNull()
        saveSavedAddress(
            SavedAddress(
                id = currentDefault?.id ?: UUID.randomUUID().toString(),
                label = currentDefault?.label?.ifBlank { "Home" } ?: "Home",
                recipientName = resolvedName,
                phoneNumber = resolvedPhone,
                streetAddress = cleanAddress,
                stateZone = newPickupStation.state,
                isDefault = true,
                pickupStationId = newPickupStation.id,
                pickupStationName = newPickupStation.stationName,
                pickupStationState = newPickupStation.state
            )
        )
        persistDeliveryInfoLocally(
            fullName = resolvedName,
            phoneNumber = resolvedPhone,
            deliveryAddress = cleanAddress
        )
        onComplete?.invoke(
            true,
            "✅ Updated delivery address & nearest pickup station (${newPickupStation.stationName}, ${newPickupStation.state})."
        )
    }

    fun addOrUpdatePickupStation(
        id: String? = null,
        state: String,
        stationName: String,
        address: String,
        contactPhone: String = "",
        regionOverride: String? = null,
        zoneTier: String = "Zone A: Core/Same Area",
        workingDaysHours: String = "Mon–Sat • 8:00 AM – 6:00 PM",
        publicHolidayStatus: String = "Closed on Federal Public Holidays"
    ) {
        val cleanName = stationName.trim()
        val cleanState = DeliveryZoneHelper.normalizeStateName(state.trim())
        val cleanAddress = address.trim()
        if (cleanName.isBlank() || cleanState.isBlank() || cleanAddress.isBlank()) return
        val resolvedRegion = regionOverride?.takeIf { it.isNotBlank() }
            ?: DeliveryZoneHelper.regionForState(cleanState)
        val current = _pickupStations.value.toMutableList()
        val existingIdx = if (!id.isNullOrBlank()) current.indexOfFirst { it.id == id } else -1
        val station = PickupStation(
            id = id?.takeIf { it.isNotBlank() } ?: "stn_${UUID.randomUUID().toString().take(8)}",
            regionName = resolvedRegion,
            state = cleanState,
            stationName = cleanName,
            address = cleanAddress,
            contactPhone = contactPhone.trim(),
            zoneTier = zoneTier.trim().ifBlank { "Zone A: Core/Same Area" },
            workingDaysHours = workingDaysHours.trim().ifBlank { "Mon–Sat • 8:00 AM – 6:00 PM" },
            publicHolidayStatus = publicHolidayStatus.trim().ifBlank { "Closed on Federal Public Holidays" },
            isActive = if (existingIdx >= 0) current[existingIdx].isActive else true
        )
        if (existingIdx >= 0) {
            current[existingIdx] = station
        } else {
            current.add(0, station)
        }
        _pickupStations.value = current
        DeliveryZoneHelper.savePickupStations(getApplication(), current)
    }

    fun togglePickupStationActive(stationId: String) {
        val updated = _pickupStations.value.map {
            if (it.id == stationId) it.copy(isActive = !it.isActive) else it
        }
        _pickupStations.value = updated
        DeliveryZoneHelper.savePickupStations(getApplication(), updated)
    }

    fun deletePickupStation(stationId: String) {
        val updated = _pickupStations.value.filterNot { it.id == stationId }
        val finalList = updated.ifEmpty { DeliveryZoneHelper.defaultPickupStations }
        _pickupStations.value = finalList
        DeliveryZoneHelper.savePickupStations(getApplication(), finalList)
    }

    fun updatePickupLateFeeNaira(feeNaira: Double) {
        val clean = feeNaira.coerceAtLeast(0.0)
        _pickupLateFeeNaira.value = clean
        DeliveryZoneHelper.saveLatePickupFeeNaira(getApplication(), clean)
    }

    private fun buildPickupPaymentProcessLabel(
        parentOrder: Order?,
        batch: OrderPickupBatch,
        accountNumber: String = batch.paystackOneTimeAccountNumber,
        bankName: String = batch.paystackOneTimeBankName,
        accountName: String = batch.paystackOneTimeAccountName
    ): String {
        val escrowMeta = parentOrder?.let { _orderEscrowMetaMap.value[it.orderId] }
        val modeCode = escrowMeta?.cashlessPaymentMode?.name
            ?: parentOrder?.paymentMethod?.name
            ?: "PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT"
        return ShopNotificationHelper.formatPaymentProcessLabel(
            paymentProcessCode = modeCode,
            virtualAccountNumber = accountNumber.ifBlank { escrowMeta?.virtualAccountNumber.orEmpty() },
            virtualBankName = bankName.ifBlank { escrowMeta?.virtualBankName.orEmpty() },
            virtualAccountName = accountName.ifBlank { escrowMeta?.virtualAccountName.orEmpty() },
            isPickupStation = true
        )
    }

    private fun buildComprehensiveOrderSubmittedPush(
        order: Order,
        paymentProcessCode: String,
        isConfirmedPaid: Boolean,
        virtualAccountNumber: String = "",
        virtualBankName: String = "",
        virtualAccountName: String = "",
        deliveryConditionOverride: String = ""
    ) {
        val escrowMeta = _orderEscrowMetaMap.value[order.orderId]
        val matchingBatches = _orderPickupBatches.value.filter { it.parentOrderId == order.orderId }
        val primaryBatch = matchingBatches.minByOrNull { it.batchNumber }
        val totalBatches = matchingBatches.size.coerceAtLeast(1)
        val deliveryCondition = deliveryConditionOverride.ifBlank {
            ShopNotificationHelper.extractDeliveryConditionFromAddress(order.deliveryAddress)
        }
        val isPickupStation = primaryBatch != null ||
            deliveryCondition.contains("Pickup Station", ignoreCase = true) ||
            order.deliveryAddress.contains("Pickup Station", ignoreCase = true)
        val station = selectedPickupStation.value
        val formattedAmt = "₦${String.format(Locale.US, "%,.0f", order.totalAmount)}"
        val resolvedAcctNum = virtualAccountNumber.ifBlank {
            primaryBatch?.paystackOneTimeAccountNumber.orEmpty()
        }.ifBlank { escrowMeta?.virtualAccountNumber.orEmpty() }
        val resolvedBankName = virtualBankName.ifBlank {
            primaryBatch?.paystackOneTimeBankName.orEmpty()
        }.ifBlank { escrowMeta?.virtualBankName.orEmpty() }
        val resolvedAcctName = virtualAccountName.ifBlank {
            primaryBatch?.paystackOneTimeAccountName.orEmpty()
        }.ifBlank { escrowMeta?.virtualAccountName.orEmpty() }
        val paymentProcessLabel = ShopNotificationHelper.formatPaymentProcessLabel(
            paymentProcessCode = paymentProcessCode,
            virtualAccountNumber = resolvedAcctNum,
            virtualBankName = resolvedBankName,
            virtualAccountName = resolvedAcctName,
            isPickupStation = isPickupStation
        )
        val isPoaOrder = isOrderPaymentOnArrivalWithMeta(order, escrowMeta)
        val countdownText = primaryBatch?.takeIf { it.arrivedStationAtMillis > 0L }?.let { b ->
            val eval = PickupStationPolicy.evaluateDeadline(
                batch = b,
                nowMillis = System.currentTimeMillis(),
                adminLateFeeNaira = _pickupLateFeeNaira.value,
                isPaymentOnArrival = isPoaOrder
            )
            if (isPoaOrder) {
                "${eval.summaryText} (5 working days free pickup + 3-day extended holding fee for POA)"
            } else {
                "${eval.summaryText} (5 working days pickup window for Instant Online Payment)"
            }
        }.orEmpty()
        val (title, body) = ShopNotificationHelper.notifyComprehensiveOrderSubmitted(
            context = getApplication(),
            orderId = order.orderId,
            customerName = order.customerName.ifBlank { _currentCustomer.value?.fullName.orEmpty() },
            customerPhone = order.customerPhone.ifBlank { _currentCustomer.value?.phoneNumber.orEmpty() },
            itemsSummary = order.itemsSummary,
            amountText = formattedAmt,
            deliveryAddress = order.deliveryAddress,
            deliveryCondition = deliveryCondition,
            isPickupStation = isPickupStation,
            batchOrderId = primaryBatch?.batchOrderId.orEmpty(),
            batchNumber = primaryBatch?.batchNumber ?: 1,
            totalBatches = totalBatches,
            stationName = primaryBatch?.stationName.orEmpty().ifBlank { if (isPickupStation) station.stationName else "" },
            stationState = primaryBatch?.stationState.orEmpty().ifBlank { if (isPickupStation) station.state else "" },
            stationAddress = primaryBatch?.stationAddress.orEmpty().ifBlank { if (isPickupStation) station.address else "" },
            arrivedAtMillis = primaryBatch?.arrivedStationAtMillis ?: 0L,
            countdownWindowText = countdownText,
            paymentProcessLabel = paymentProcessLabel,
            isConfirmedPaid = isConfirmedPaid
        )
        dispatchSupabasePushNotification(
            title = title,
            body = body,
            category = "ORDER",
            referenceId = order.orderId,
            dedupKey = "order_submit_full_${order.orderId}_${paymentProcessCode}_${isConfirmedPaid}",
            targetCustomerId = order.customerId,
            targetPhone = order.customerPhone,
            targetEmail = order.customerEmail,
            audience = "CUSTOMER"
        )
    }

    private fun dispatchUpdatedOrderReceiptOverridePush(
        order: Order,
        isCancelled: Boolean,
        changeAuditSummary: String,
        refundNote: String = ""
    ) {
        val escrowMeta = _orderEscrowMetaMap.value[order.orderId]
        val matchingBatches = _orderPickupBatches.value.filter { it.parentOrderId == order.orderId }
        val primaryBatch = matchingBatches.minByOrNull { it.batchNumber }
        val totalBatches = matchingBatches.size.coerceAtLeast(1)
        val deliveryCondition = ShopNotificationHelper.extractDeliveryConditionFromAddress(order.deliveryAddress)
        val isPickupStation = primaryBatch != null ||
            deliveryCondition.contains("Pickup Station", ignoreCase = true) ||
            order.deliveryAddress.contains("Pickup Station", ignoreCase = true)
        val station = selectedPickupStation.value
        val formattedAmt = "₦${String.format(Locale.US, "%,.0f", order.totalAmount)}"
        val modeCode = escrowMeta?.cashlessPaymentMode?.name
            ?: order.cashlessPaymentMode.name.takeIf { it.isNotBlank() }
            ?: order.paymentMethod.name
        val paymentProcessLabel = ShopNotificationHelper.formatPaymentProcessLabel(
            paymentProcessCode = modeCode,
            virtualAccountNumber = primaryBatch?.paystackOneTimeAccountNumber.orEmpty().ifBlank { escrowMeta?.virtualAccountNumber.orEmpty() },
            virtualBankName = primaryBatch?.paystackOneTimeBankName.orEmpty().ifBlank { escrowMeta?.virtualBankName.orEmpty() },
            virtualAccountName = primaryBatch?.paystackOneTimeAccountName.orEmpty().ifBlank { escrowMeta?.virtualAccountName.orEmpty() },
            isPickupStation = isPickupStation
        )
        val isPoaOrder = isOrderPaymentOnArrivalWithMeta(order, escrowMeta)
        val countdownText = if (isCancelled) {
            "Order cancelled — pickup/delivery timeline closed."
        } else {
            primaryBatch?.takeIf { it.arrivedStationAtMillis > 0L }?.let { b ->
                val eval = PickupStationPolicy.evaluateDeadline(
                    batch = b,
                    nowMillis = System.currentTimeMillis(),
                    adminLateFeeNaira = _pickupLateFeeNaira.value,
                    isPaymentOnArrival = isPoaOrder
                )
                if (isPoaOrder) {
                    "${eval.summaryText} (5 working days free pickup + 3-day extended holding fee for POA)"
                } else {
                    "${eval.summaryText} (5 working days pickup window for Instant Online Payment)"
                }
            }.orEmpty()
        }
        val (title, body) = ShopNotificationHelper.notifyUpdatedOrderReceiptOverride(
            context = getApplication(),
            orderId = order.orderId,
            customerName = order.customerName.ifBlank { _currentCustomer.value?.fullName.orEmpty() },
            customerPhone = order.customerPhone.ifBlank { _currentCustomer.value?.phoneNumber.orEmpty() },
            itemsSummary = order.itemsSummary,
            amountText = formattedAmt,
            deliveryAddress = order.deliveryAddress,
            deliveryCondition = deliveryCondition,
            isPickupStation = isPickupStation,
            batchOrderId = primaryBatch?.batchOrderId.orEmpty(),
            batchNumber = primaryBatch?.batchNumber ?: 1,
            totalBatches = totalBatches,
            stationName = primaryBatch?.stationName.orEmpty().ifBlank { if (isPickupStation) station.stationName else "" },
            stationState = primaryBatch?.stationState.orEmpty().ifBlank { if (isPickupStation) station.state else "" },
            stationAddress = primaryBatch?.stationAddress.orEmpty().ifBlank { if (isPickupStation) station.address else "" },
            arrivedAtMillis = primaryBatch?.arrivedStationAtMillis ?: 0L,
            countdownWindowText = countdownText,
            paymentProcessLabel = paymentProcessLabel,
            isConfirmedPaid = order.isCreditAlertConfirmed,
            isCancelled = isCancelled,
            changeAuditSummary = changeAuditSummary,
            refundNote = refundNote
        )
        dispatchSupabasePushNotification(
            title = title,
            body = body,
            category = "ORDER",
            referenceId = order.orderId,
            dedupKey = "order_receipt_override_${order.orderId}_${System.currentTimeMillis()}",
            targetCustomerId = order.customerId,
            targetPhone = order.customerPhone,
            targetEmail = order.customerEmail,
            audience = "CUSTOMER"
        )
    }

    fun createOrSplitOrderPickupBatch(
        parentOrder: Order,
        batchNumber: Int? = null,
        itemSummary: String = parentOrder.itemsSummary,
        amountNaira: Double = parentOrder.totalAmount,
        station: PickupStation = selectedPickupStation.value
    ): OrderPickupBatch {
        val current = _orderPickupBatches.value.toMutableList()
        val nextNum = batchNumber ?: (current.count { it.parentOrderId == parentOrder.orderId } + 1)
        val batchOrderId = "${parentOrder.orderId}-B$nextNum"
        val existing = current.find { it.batchOrderId == batchOrderId }
        if (existing != null) return existing

        val batch = OrderPickupBatch(
            batchOrderId = batchOrderId,
            parentOrderId = parentOrder.orderId,
            batchNumber = nextNum,
            itemSummary = itemSummary.ifBlank { parentOrder.itemsSummary },
            amountNaira = amountNaira.coerceAtLeast(100.0),
            stationId = station.id,
            stationName = station.stationName,
            stationState = station.state,
            stationAddress = station.address,
            milestoneStage = PickupMilestoneStage.ORDERED_RECEIVED
        )
        current.add(0, batch)
        _orderPickupBatches.value = current
        DeliveryZoneHelper.saveOrderPickupBatches(getApplication(), current)

        val totalBatches = current.count { it.parentOrderId == parentOrder.orderId }.coerceAtLeast(1)
        val deliveryCondition = ShopNotificationHelper.extractDeliveryConditionFromAddress(parentOrder.deliveryAddress)
        val paymentProcessLabel = buildPickupPaymentProcessLabel(parentOrder, batch)
        val (title, body) = ShopNotificationHelper.notifyPickupStationMilestone(
            context = getApplication(),
            batchOrderId = batch.batchOrderId,
            stageLabel = PickupMilestoneStage.ORDERED_RECEIVED.customerNoticeTitle,
            stationName = batch.stationName,
            stationState = batch.stationState,
            amountText = "₦${String.format(Locale.US, "%,.0f", batch.totalDueWithLateFeeNaira)}",
            isReadyForPickup = false,
            customerName = parentOrder.customerName,
            customerPhone = parentOrder.customerPhone,
            itemsSummary = batch.itemSummary,
            batchNumber = batch.batchNumber,
            totalBatches = totalBatches,
            stationAddress = batch.stationAddress,
            deliveryCondition = deliveryCondition,
            arrivedAtMillis = batch.arrivedStationAtMillis,
            paymentProcessLabel = paymentProcessLabel
        )
        dispatchSupabasePushNotification(
            title = title,
            body = body,
            category = "ORDER",
            referenceId = batch.batchOrderId,
            dedupKey = "pickup_stage_${batch.batchOrderId}_${PickupMilestoneStage.ORDERED_RECEIVED.customerNoticeTitle}_${batch.paystackOneTimeAccountNumber}",
            targetCustomerId = parentOrder.customerId,
            targetPhone = parentOrder.customerPhone,
            targetEmail = parentOrder.customerEmail,
            audience = "CUSTOMER"
        )
        return batch
    }

    fun advancePickupBatchMilestone(
        batchOrderId: String,
        newStage: PickupMilestoneStage,
        nowMillis: Long = System.currentTimeMillis(),
        onResult: ((Boolean, String) -> Unit)? = null
    ) {
        val target = _orderPickupBatches.value.find { it.batchOrderId == batchOrderId }
        if (target == null) {
            onResult?.invoke(false, "Pickup batch $batchOrderId not found.")
            return
        }
        val arrivedAt = when {
            (newStage == PickupMilestoneStage.ARRIVED_PICKUP_STATION || newStage == PickupMilestoneStage.READY_FOR_PICKUP) &&
                target.arrivedStationAtMillis <= 0L -> nowMillis
            else -> target.arrivedStationAtMillis
        }
        val updatedBatch = target.copy(
            milestoneStage = newStage,
            arrivedStationAtMillis = arrivedAt
        )
        val nextList = _orderPickupBatches.value.map {
            if (it.batchOrderId == batchOrderId) updatedBatch else it
        }
        _orderPickupBatches.value = nextList
        DeliveryZoneHelper.saveOrderPickupBatches(getApplication(), nextList)

        val formattedAmt = "₦${String.format(Locale.US, "%,.0f", updatedBatch.totalDueWithLateFeeNaira)}"
        val parentOrder = allOrders.value.find { it.orderId == updatedBatch.parentOrderId }
        if (newStage == PickupMilestoneStage.CANCELLED_UNCOLLECTED) {
            ShopNotificationHelper.notifyPickupAutoCancelled(
                context = getApplication(),
                batchOrderId = updatedBatch.batchOrderId,
                stationName = updatedBatch.stationName
            )
            dispatchSupabasePushNotification(
                title = "Order Cancelled, reorder products",
                body = "Order Cancelled, reorder products — Package ${updatedBatch.batchOrderId} was not picked up at ${updatedBatch.stationName} after 5 working days and the additional 3-day holding window.",
                category = "ORDER",
                referenceId = updatedBatch.batchOrderId,
                dedupKey = "pickup_cancel_${updatedBatch.batchOrderId}",
                targetCustomerId = parentOrder?.customerId.orEmpty(),
                targetPhone = parentOrder?.customerPhone.orEmpty(),
                targetEmail = parentOrder?.customerEmail.orEmpty(),
                audience = "CUSTOMER"
            )
            onResult?.invoke(true, "Order Cancelled, reorder products (${updatedBatch.batchOrderId})")
        } else {
            val totalBatches = nextList.count { it.parentOrderId == updatedBatch.parentOrderId }.coerceAtLeast(1)
            val deliveryCondition = parentOrder?.deliveryAddress
                ?.let { ShopNotificationHelper.extractDeliveryConditionFromAddress(it) }
                .orEmpty()
            val isArrivalStage = newStage == PickupMilestoneStage.READY_FOR_PICKUP ||
                newStage == PickupMilestoneStage.ARRIVED_PICKUP_STATION
            val escrowMeta = parentOrder?.let { _orderEscrowMetaMap.value[it.orderId] }
            val isPoaOrder = isOrderPaymentOnArrivalWithMeta(parentOrder, escrowMeta)
            val deadlineEval = PickupStationPolicy.evaluateDeadline(
                batch = updatedBatch,
                nowMillis = nowMillis,
                adminLateFeeNaira = _pickupLateFeeNaira.value,
                isPaymentOnArrival = isPoaOrder
            )
            val countdownText = if (isArrivalStage) {
                if (isPoaOrder) {
                    "${deadlineEval.summaryText} (5 working days free pickup + 3-day extended holding fee for POA)"
                } else {
                    "${deadlineEval.summaryText} (5 working days pickup window for Instant Online Payment)"
                }
            } else {
                ""
            }
            val qrNote = escrowMeta?.doorstepPaymentUrl?.takeIf { it.isNotBlank() }?.let { "Pay link: $it" }.orEmpty()
            val paymentProcessLabel = buildPickupPaymentProcessLabel(parentOrder, updatedBatch)
            val (pushPickupTitle, pushPickupBody) = ShopNotificationHelper.notifyPickupStationMilestone(
                context = getApplication(),
                batchOrderId = updatedBatch.batchOrderId,
                stageLabel = newStage.customerNoticeTitle,
                stationName = updatedBatch.stationName,
                stationState = updatedBatch.stationState,
                paystackOneTimeAccount = updatedBatch.paystackOneTimeAccountNumber,
                paystackBankName = updatedBatch.paystackOneTimeBankName,
                amountText = formattedAmt,
                isReadyForPickup = (newStage == PickupMilestoneStage.READY_FOR_PICKUP),
                customerName = parentOrder?.customerName.orEmpty(),
                customerPhone = parentOrder?.customerPhone.orEmpty(),
                itemsSummary = updatedBatch.itemSummary.ifBlank { parentOrder?.itemsSummary.orEmpty() },
                batchNumber = updatedBatch.batchNumber,
                totalBatches = totalBatches,
                stationAddress = updatedBatch.stationAddress,
                deliveryCondition = deliveryCondition,
                arrivedAtMillis = updatedBatch.arrivedStationAtMillis,
                countdownWindowText = countdownText,
                paymentProcessLabel = paymentProcessLabel,
                paystackAccountName = updatedBatch.paystackOneTimeAccountName,
                doorstepQrOrLinkNote = qrNote
            )
            dispatchSupabasePushNotification(
                title = pushPickupTitle,
                body = pushPickupBody,
                category = "ORDER",
                referenceId = updatedBatch.batchOrderId,
                dedupKey = "pickup_stage_${updatedBatch.batchOrderId}_${newStage.customerNoticeTitle}_${updatedBatch.paystackOneTimeAccountNumber}",
                targetCustomerId = parentOrder?.customerId.orEmpty(),
                targetPhone = parentOrder?.customerPhone.orEmpty(),
                targetEmail = parentOrder?.customerEmail.orEmpty(),
                audience = "CUSTOMER"
            )
            onResult?.invoke(true, "${updatedBatch.batchOrderId}: ${newStage.label} (Customer notified!)")
        }

        // If Ready for Pickup & no Paystack one-time account assigned yet, try generating live one automatically
        if (newStage == PickupMilestoneStage.READY_FOR_PICKUP && updatedBatch.paystackOneTimeAccountNumber.isBlank()) {
            generatePaystackOneTimeAccountForBatch(updatedBatch.batchOrderId)
        }
    }

    fun generatePaystackOneTimeAccountForBatch(
        batchOrderId: String,
        onResult: ((Boolean, String) -> Unit)? = null
    ) {
        val batch = _orderPickupBatches.value.find { it.batchOrderId == batchOrderId } ?: run {
            onResult?.invoke(false, "Batch $batchOrderId not found.")
            return
        }
        val parentOrder = allOrders.value.find { it.orderId == batch.parentOrderId }
        viewModelScope.launch {
            val sbUrl = repository.supabaseSync.cleanUrl(_supabaseConfigState.value.url)
            val sbKey = _supabaseConfigState.value.anonKey
            val edgeOverride = _storeProfile.value.paystackEdgeFunctionBaseUrl
            val res = paystackGateway.generateOneTimePickupAccount(
                supabaseUrl = sbUrl,
                supabaseAnonKey = sbKey,
                overrideEdgeBaseUrl = edgeOverride,
                parentOrderId = batch.parentOrderId,
                batchOrderId = batch.batchOrderId,
                amountNaira = batch.totalDueWithLateFeeNaira,
                customerName = parentOrder?.customerName ?: _currentCustomer.value?.fullName.orEmpty(),
                customerPhone = parentOrder?.customerPhone ?: _currentCustomer.value?.phoneNumber.orEmpty(),
                supportEmail = _storeProfile.value.supportEmail,
                purpose = "PICKUP_STATION_ONE_TIME_ACCOUNT"
            )
            if (res.success && res.accountNumber.isNotBlank()) {
                val updated = batch.copy(
                    paystackOneTimeAccountNumber = res.accountNumber,
                    paystackOneTimeBankName = res.bankName,
                    paystackOneTimeAccountName = res.accountName,
                    paystackOneTimeReference = res.reference,
                    paystackAccountExpiresAt = res.expiresAt
                )
                val nextList = _orderPickupBatches.value.map {
                    if (it.batchOrderId == batchOrderId) updated else it
                }
                _orderPickupBatches.value = nextList
                DeliveryZoneHelper.saveOrderPickupBatches(getApplication(), nextList)

                val formattedAmt = "₦${String.format(Locale.US, "%,.0f", updated.totalDueWithLateFeeNaira)}"
                val totalBatches = nextList.count { it.parentOrderId == updated.parentOrderId }.coerceAtLeast(1)
                val deliveryCondition = parentOrder?.deliveryAddress
                    ?.let { ShopNotificationHelper.extractDeliveryConditionFromAddress(it) }
                    .orEmpty()
                val isPoaOrder = isOrderPaymentOnArrival(parentOrder)
                val deadlineEval = PickupStationPolicy.evaluateDeadline(
                    batch = updated,
                    nowMillis = System.currentTimeMillis(),
                    adminLateFeeNaira = _pickupLateFeeNaira.value,
                    isPaymentOnArrival = isPoaOrder
                )
                val countdownText = if (isPoaOrder) {
                    "${deadlineEval.summaryText} (5 working days free pickup + 3-day extended holding fee for POA)"
                } else {
                    "${deadlineEval.summaryText} (5 working days pickup window for Instant Online Payment)"
                }
                val paymentProcessLabel = buildPickupPaymentProcessLabel(
                    parentOrder = parentOrder,
                    batch = updated,
                    accountNumber = updated.paystackOneTimeAccountNumber,
                    bankName = updated.paystackOneTimeBankName,
                    accountName = updated.paystackOneTimeAccountName
                )
                val (pushTitle, pushBody) = ShopNotificationHelper.notifyPickupStationMilestone(
                    context = getApplication(),
                    batchOrderId = updated.batchOrderId,
                    stageLabel = updated.milestoneStage.customerNoticeTitle,
                    stationName = updated.stationName,
                    stationState = updated.stationState,
                    paystackOneTimeAccount = updated.paystackOneTimeAccountNumber,
                    paystackBankName = updated.paystackOneTimeBankName,
                    amountText = formattedAmt,
                    isReadyForPickup = true,
                    customerName = parentOrder?.customerName.orEmpty(),
                    customerPhone = parentOrder?.customerPhone.orEmpty(),
                    itemsSummary = updated.itemSummary.ifBlank { parentOrder?.itemsSummary.orEmpty() },
                    batchNumber = updated.batchNumber,
                    totalBatches = totalBatches,
                    stationAddress = updated.stationAddress,
                    deliveryCondition = deliveryCondition,
                    arrivedAtMillis = updated.arrivedStationAtMillis,
                    countdownWindowText = countdownText,
                    paymentProcessLabel = paymentProcessLabel,
                    paystackAccountName = updated.paystackOneTimeAccountName
                )
                dispatchSupabasePushNotification(
                    title = pushTitle,
                    body = pushBody,
                    category = "ORDER",
                    referenceId = updated.batchOrderId,
                    dedupKey = "pickup_dva_${updated.batchOrderId}_${updated.paystackOneTimeAccountNumber}",
                    targetCustomerId = parentOrder?.customerId.orEmpty(),
                    targetPhone = parentOrder?.customerPhone.orEmpty(),
                    targetEmail = parentOrder?.customerEmail.orEmpty(),
                    audience = "CUSTOMER"
                )
                onResult?.invoke(true, res.message)
            } else {
                onResult?.invoke(false, res.message)
            }
        }
    }

    fun confirmPickupBatchPaymentByAgent(
        batchOrderId: String,
        onResult: ((Boolean, String) -> Unit)? = null
    ) {
        val batch = _orderPickupBatches.value.find { it.batchOrderId == batchOrderId } ?: run {
            onResult?.invoke(false, "Package ID $batchOrderId not found.")
            return
        }
        val updated = batch.copy(
            isPaystackConfirmedByAgent = true,
            milestoneStage = PickupMilestoneStage.PAID_AND_COLLECTED
        )
        val nextList = _orderPickupBatches.value.map {
            if (it.batchOrderId == batchOrderId) updated else it
        }
        _orderPickupBatches.value = nextList
        DeliveryZoneHelper.saveOrderPickupBatches(getApplication(), nextList)

        val formattedAmt = "₦${String.format(Locale.US, "%,.0f", updated.totalDueWithLateFeeNaira)}"
        val parentOrderForNotice = allOrders.value.find { it.orderId == updated.parentOrderId }
        val totalBatchesForNotice = nextList.count { it.parentOrderId == updated.parentOrderId }.coerceAtLeast(1)
        val deliveryConditionForNotice = parentOrderForNotice?.deliveryAddress
            ?.let { ShopNotificationHelper.extractDeliveryConditionFromAddress(it) }
            .orEmpty()
        ShopNotificationHelper.notifyPickupStationMilestone(
            context = getApplication(),
            batchOrderId = updated.batchOrderId,
            stageLabel = PickupMilestoneStage.PAID_AND_COLLECTED.customerNoticeTitle,
            stationName = updated.stationName,
            stationState = updated.stationState,
            paystackOneTimeAccount = updated.paystackOneTimeAccountNumber,
            paystackBankName = updated.paystackOneTimeBankName,
            amountText = formattedAmt,
            isReadyForPickup = false,
            customerName = parentOrderForNotice?.customerName.orEmpty(),
            customerPhone = parentOrderForNotice?.customerPhone.orEmpty(),
            itemsSummary = updated.itemSummary.ifBlank { parentOrderForNotice?.itemsSummary.orEmpty() },
            batchNumber = updated.batchNumber,
            totalBatches = totalBatchesForNotice,
            stationAddress = updated.stationAddress,
            deliveryCondition = deliveryConditionForNotice,
            arrivedAtMillis = updated.arrivedStationAtMillis,
            paymentProcessLabel = buildPickupPaymentProcessLabel(parentOrderForNotice, updated),
            paystackAccountName = updated.paystackOneTimeAccountName
        )

        val siblingBatches = nextList.filter { it.parentOrderId == updated.parentOrderId }
        val allBatchesPaid = siblingBatches.isNotEmpty() && siblingBatches.all { it.isPaystackConfirmedByAgent }
        viewModelScope.launch {
            val parentOrder = allOrders.value.find { it.orderId == updated.parentOrderId }
            val cleanRef = updated.paystackOneTimeReference.ifBlank { "PICKUP-PSK-${updated.batchOrderId.takeLast(6)}" }
            if (parentOrder != null && allBatchesPaid) {
                val nowMs = System.currentTimeMillis()
                val releaseAt = nowMs + ONE_HOUR_INSPECTION_ESCROW_MS
                val note = "All pickup batch(es) paid via Paystack one-time account & handed over at ${updated.stationName} • Held in 1-Hour Inspection Escrow"
                setOrderCreditState(updated.parentOrderId, true, CreditVerificationStatus.CONFIRMED_CREDITED)
                confirmedCreditNotifiedOrderIds.add(updated.parentOrderId)
                val updatedOrder = parentOrder.copy(
                    status = OrderStatus.DELIVERED,
                    paymentReference = cleanRef,
                    verificationNote = note,
                    isCreditAlertConfirmed = true,
                    creditVerificationStatus = CreditVerificationStatus.CONFIRMED_CREDITED,
                    escrowReleaseAt = releaseAt,
                    statusUpdates = parentOrder.statusUpdates + StatusUpdate(
                        status = OrderStatus.DELIVERED,
                        timestamp = nowMs,
                        note = note
                    )
                )
                repository.updateOrderDetailsInDbAndCloud(updatedOrder)
                if (updatedOrder.escrowStatus == EscrowStatus.NONE) {
                    lockOrderFundsInEscrowInternal(updatedOrder)
                }
                creditPendingPartnerSharesForOrder(
                    orderId = updated.parentOrderId,
                    portalRef = cleanRef,
                    orderFallback = updatedOrder
                )
                if (_activeReceipt.value?.orderId == updated.parentOrderId) {
                    _activeReceipt.value = updatedOrder
                }
                ShopNotificationHelper.notifyPaymentConfirmedReceipt(
                    context = getApplication(),
                    orderId = updated.parentOrderId,
                    portalTitle = "Paystack 1-Time Pickup Station (1-Hr Inspection Escrow)",
                    amountText = "₦${String.format(Locale.US, "%,.0f", parentOrder.totalAmount)}"
                )
                dispatchSupabasePushNotification(
                    title = "Pickup Payment Confirmed • 1-Hr Inspection Active (${updated.parentOrderId})",
                    body = "Paystack one-time transfer ($cleanRef) verified at ${updated.stationName}. 1-hour inspection window is now active before automatic split payout.",
                    category = "PAYMENT",
                    referenceId = updated.parentOrderId,
                    dedupKey = "pickup_agent_paid_${updated.parentOrderId}_$cleanRef",
                    targetCustomerId = parentOrder.customerId,
                    targetPhone = parentOrder.customerPhone,
                    targetEmail = parentOrder.customerEmail,
                    audience = "CUSTOMER"
                )
            }
            onResult?.invoke(true, "Paystack payment confirmed! Parcel $batchOrderId handed over & held in 1-Hour Inspection Escrow.")
        }
    }

    fun evaluatePickupStationCountdownsNow(nowMillis: Long = System.currentTimeMillis()) {
        viewModelScope.launch(Dispatchers.IO) {
            PickupStationCountdownProcessor.evaluateAndNotifyAll(getApplication(), nowMillis)
            val currentReceiptId = _activeReceipt.value?.orderId
            val refreshedOrder = if (!currentReceiptId.isNullOrBlank()) {
                runCatching { repository.getOrderById(currentReceiptId) }.getOrNull()
            } else null
            withContext(Dispatchers.Main) {
                refreshPickupStateFromPrefs()
                if (refreshedOrder != null) {
                    _activeReceipt.value = enrichOrderWithCreditState(refreshedOrder)
                }
            }
        }
    }

    // =====================================================================
    // JUMIAPAY ESCROW, WALLET, SAVED CARDS & ATOMIC RECEIPT VERIFICATION
    // =====================================================================

    private suspend fun verifyOrderCreditStatusLiveInternal(
        orderId: String,
        onResult: ((Boolean, String) -> Unit)? = null
    ) {
        val ord = allOrders.value.find { it.orderId == orderId }
        if (ord == null) {
            onResult?.invoke(false, "Order $orderId not found.")
            return
        }
        if (ord.isCreditAlertConfirmed && ord.creditVerificationStatus == CreditVerificationStatus.CONFIRMED_CREDITED) {
            if (confirmedCreditNotifiedOrderIds.add(orderId)) {
                ShopNotificationHelper.notifyPaymentConfirmedReceipt(
                    context = getApplication(),
                    orderId = orderId,
                    portalTitle = ord.paymentMethod.title,
                    amountText = "₦${String.format(Locale.US, "%,.0f", ord.totalAmount)}"
                )
            }
            onResult?.invoke(true, "ORDER & PAYMENT CONFIRMED ($orderId)")
            return
        }
        if (!isOnline.value) {
            setOrderCreditState(orderId, false, CreditVerificationStatus.NETWORK_DELAYED_PENDING)
            onResult?.invoke(false, "Network offline — awaiting connection to confirm Shoppapp credit (1-hour cure window active).")
            return
        }

        val sbCfg = repository.supabaseSync.getConfig()
        val profile = _storeProfile.value
        val formattedAmt = "₦${String.format(Locale.US, "%,.0f", ord.totalAmount)}"
        val isPaystackOrder = ord.paymentMethod == PaymentMethod.PAYSTACK ||
            ord.paymentMethod == PaymentMethod.SAVED_CARD ||
            ord.paymentReference.startsWith("PSK", ignoreCase = true) ||
            ord.paymentReference.startsWith("CSH", ignoreCase = true)
        val wasFailedOrDelayed = ord.creditVerificationStatus == CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED ||
            ord.creditVerificationStatus == CreditVerificationStatus.NETWORK_DELAYED_PENDING

        if (isPaystackOrder && ord.paymentReference.isNotBlank() && !repository.supabaseSync.isPlaceholderConfig()) {
            val psRes = paystackGateway.verifyTransaction(
                supabaseUrl = sbCfg.url,
                supabaseAnonKey = sbCfg.anonKey,
                overrideEdgeBaseUrl = profile.paystackEdgeFunctionBaseUrl,
                reference = ord.paymentReference
            )
            if (psRes.success) {
                if (wasFailedOrDelayed && !isWithinFailedNetworkCureWindow(ord)) {
                    setOrderCreditState(orderId, false, CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED)
                    setOrderEscrowMeta(orderId, OrderEscrowMeta(escrowStatus = EscrowStatus.NONE))
                    repository.updateOrderStatus(orderId, ord.status, "PAYMENT DECLINED — 1-hour network cure window expired; excluded from Escrow.")
                    onResult?.invoke(false, "Payment remains DECLINED — 1-hour network cure window expired; not held in Escrow.")
                    return
                }
                psRes.authorizationToken?.takeIf { _checkoutSnapshot.value.saveCardForFuture }?.let { token ->
                    saveTokenizedCardFromVerify(
                        token = token,
                        customerName = ord.customerName,
                        customerPhone = ord.customerPhone,
                        customerEmail = ord.customerEmail
                    )
                }
                recordOrderCreditAlertReceived(orderId, "Paystack Verified (${psRes.channel} • ${psRes.reference})", enforceFailedCureWindow = true)
                onResult?.invoke(true, "✅ Paystack confirmed Shoppapp account credited for $orderId (Locked in 1-Hr Escrow)!")
                return
            } else if (psRes.status.lowercase(Locale.US) in setOf("failed", "abandoned", "reversed")) {
                setOrderCreditState(orderId, false, CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED)
                setOrderEscrowMeta(orderId, OrderEscrowMeta(escrowStatus = EscrowStatus.NONE))
                ShopNotificationHelper.notifyPaymentFailedUncredited(
                    context = getApplication(),
                    orderId = orderId,
                    portalTitle = ord.paymentMethod.title,
                    amountText = formattedAmt,
                    isNetworkDelay = false
                )
                onResult?.invoke(false, psRes.message.ifBlank { "Payment Failed or Declined (${psRes.status}). Not held in Escrow unless cured within 1 hour." })
                return
            }
        }

        if (!repository.supabaseSync.isPlaceholderConfig()) {
            val cloudCheck = repository.supabaseSync.verifyOrderCreditStatusInCloud(
                orderId = ord.orderId,
                paymentReference = ord.paymentReference
            )
            if (cloudCheck.isSuccess) {
                val (isPaid, cloudStatus, resolvedRef) = cloudCheck.getOrThrow()
                if (isPaid) {
                    if (wasFailedOrDelayed && !isWithinFailedNetworkCureWindow(ord)) {
                        setOrderCreditState(orderId, false, CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED)
                        setOrderEscrowMeta(orderId, OrderEscrowMeta(escrowStatus = EscrowStatus.NONE))
                        onResult?.invoke(false, "Payment remains DECLINED — 1-hour network cure window expired; excluded from Escrow.")
                        return
                    }
                    recordOrderCreditAlertReceived(orderId, "Supabase Verified ($resolvedRef)", enforceFailedCureWindow = true)
                    onResult?.invoke(true, "✅ Supabase & Paystack confirmed Shoppapp account credited for $orderId (Locked in 1-Hr Escrow)!")
                    return
                } else if (cloudStatus in setOf("failed", "abandoned", "reversed")) {
                    setOrderCreditState(orderId, false, CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED)
                    setOrderEscrowMeta(orderId, OrderEscrowMeta(escrowStatus = EscrowStatus.NONE))
                    ShopNotificationHelper.notifyPaymentFailedUncredited(
                        context = getApplication(),
                        orderId = orderId,
                        portalTitle = ord.paymentMethod.title,
                        amountText = formattedAmt,
                        isNetworkDelay = false
                    )
                    onResult?.invoke(false, "Payment remains Failed or Declined ($cloudStatus). Excluded from Escrow unless cured within 1 hour.")
                    return
                }
            }
        }

        // Not yet confirmed credited — strictly keep PENDING_CREDIT (never fake ORDER & PAYMENT CONFIRMED)
        setOrderCreditState(orderId, false, CreditVerificationStatus.PENDING_CREDIT)
        onResult?.invoke(
            false,
            "Order & receipt saved ($orderId). Waiting for Paystack / Supabase to confirm Shoppapp account credit before issuing ORDER & PAYMENT CONFIRMED."
        )
    }

    fun submitOrderAndPaymentReceiptAtomically(
        customerName: String,
        customerEmail: String,
        customerPhone: String,
        deliveryAddress: String,
        paymentMethod: PaymentMethod,
        paymentAccountOrTerminal: String,
        paymentReference: String,
        senderName: String,
        deliveryConditionTitle: String,
        deliveryFeeAmount: Double,
        receiptImageUrl: String,
        customBargainTotal: Double? = null,
        appliedCouponCode: String = "",
        couponDiscountAmount: Double = 0.0,
        loyaltyPointsRedeemed: Int = 0,
        loyaltyDiscountAmount: Double = 0.0,
        specialLoyaltyOfferClaimed: Boolean = false,
        specialLoyaltyPriorOrderIds: List<String> = emptyList(),
        useWalletBalance: Boolean = _checkoutSnapshot.value.useWalletBalance,
        walletAppliedNaira: Double = _checkoutSnapshot.value.walletAppliedNaira,
        savedCardLast4: String = "",
        onResult: (Boolean, Order?, String) -> Unit
    ) {
        viewModelScope.launch {
            val restoredCart = reloadPersistedCartIfEmpty()
            val pendingId = _checkoutSnapshot.value.pendingOrderId
                .ifBlank { _paystackCheckoutState.value.orderId }
            val existingPending = pendingId.takeIf { it.isNotBlank() }?.let { id ->
                allOrders.value.find { it.orderId == id }
            }

            // Case 1: Cart was already cleared when pending Paystack/Portal order was created,
            // and customer returned with auto-attached receipt. Attach receipt + verify credit atomically.
            if (restoredCart.isEmpty() && existingPending != null) {
                val effectiveSender = senderName.trim().ifBlank { existingPending.senderName.ifBlank { customerName } }
                val effectiveRef = paymentReference.trim().ifBlank { existingPending.paymentReference }
                val resolvedReceipt = receiptImageUrl.ifBlank { existingPending.receiptImageUrl }
                val noteText = if (existingPending.isCreditAlertConfirmed) {
                    existingPending.verificationNote
                } else {
                    "Order & Payment Receipt Submitted via ${paymentMethod.title} — Awaiting Paystack/Supabase Credit Confirmation"
                }
                if (receiptImageUrl.isNotBlank() || effectiveRef != existingPending.paymentReference) {
                    repository.updateOrderReceiptDetails(
                        orderId = existingPending.orderId,
                        receiptImageUrl = resolvedReceipt,
                        senderName = effectiveSender,
                        paymentReference = effectiveRef,
                        status = existingPending.status,
                        note = noteText
                    )
                }
                val updatedPendingSnapshot = existingPending.copy(
                    receiptImageUrl = resolvedReceipt,
                    senderName = effectiveSender,
                    paymentReference = effectiveRef,
                    verificationNote = noteText
                )
                _pendingSharedReceipt.value = null
                clearCart()
                updateCheckoutSnapshot { it.copy(receiptUri = resolvedReceipt, paymentReference = effectiveRef) }
                verifyOrderCreditStatusLiveInternal(existingPending.orderId) { confirmed, verifyMsg ->
                    val flowOrder = allOrders.value.find { it.orderId == existingPending.orderId }
                    val latestOrder = (flowOrder ?: updatedPendingSnapshot).copy(
                        receiptImageUrl = resolvedReceipt.ifBlank { flowOrder?.receiptImageUrl.orEmpty() },
                        senderName = effectiveSender.ifBlank { flowOrder?.senderName.orEmpty() },
                        paymentReference = effectiveRef.ifBlank { flowOrder?.paymentReference.orEmpty() }
                    )
                    if (!confirmed) {
                        ShopNotificationHelper.notifyReceiptSubmittedPendingCredit(
                            context = getApplication(),
                            orderId = existingPending.orderId,
                            portalTitle = paymentMethod.title,
                            amountText = "₦${String.format(Locale.US, "%,.0f", latestOrder.totalAmount)}"
                        )
                    } else {
                        clearCheckoutSnapshot()
                        clearCheckoutOneTimeAccount()
                    }
                    onResult(confirmed, latestOrder, verifyMsg)
                }
                return@launch
            }

            if (restoredCart.isEmpty()) {
                onResult(false, null, "No items in cart or active pending order to submit.")
                return@launch
            }

            val cartSubtotalVal = restoredCart.sumOf { it.unitPrice * it.quantity }
            val safeCoup = couponDiscountAmount.coerceIn(0.0, cartSubtotalVal)
            val safeLoy = loyaltyDiscountAmount.coerceIn(0.0, (cartSubtotalVal - safeCoup).coerceAtLeast(0.0))
            val expectedTotal = customBargainTotal ?: ((cartSubtotalVal - safeCoup - safeLoy).coerceAtLeast(0.0) + deliveryFeeAmount)
            val effectiveWalletAmt = if (useWalletBalance) {
                walletAppliedNaira.takeIf { it > 0.0 }?.coerceIn(0.0, minOf(_userWallet.value.balanceNaira, expectedTotal))
                    ?: minOf(_userWallet.value.balanceNaira, expectedTotal)
            } else if (paymentMethod == PaymentMethod.WALLET) {
                minOf(_userWallet.value.balanceNaira, expectedTotal)
            } else 0.0
            val walletCoversAll = (effectiveWalletAmt >= expectedTotal - 0.5) && expectedTotal > 0.0
            val isPodOrderOnly = paymentMethod == PaymentMethod.CASH_ON_DELIVERY && !walletCoversAll

            val resolvedRef = paymentReference.trim().ifBlank {
                _checkoutOneTimeAccount.value?.reference?.takeIf { it.isNotBlank() && !isPodOrderOnly }
                    ?: "${paymentMethod.name.take(4)}-SHP-${UUID.randomUUID().toString().take(8).uppercase()}"
            }

            placeOrder(
                customerName = customerName,
                customerEmail = customerEmail,
                customerPhone = customerPhone,
                deliveryAddress = deliveryAddress,
                paymentMethod = if (walletCoversAll) PaymentMethod.WALLET else paymentMethod,
                paymentAccountOrTerminal = if (walletCoversAll) "Shoppapp In-App Wallet" else paymentAccountOrTerminal,
                paymentReference = resolvedRef,
                senderName = senderName.ifBlank { customerName },
                deliveryConditionTitle = deliveryConditionTitle,
                deliveryFeeAmount = deliveryFeeAmount,
                receiptImageUrl = if (isPodOrderOnly) "" else receiptImageUrl,
                customBargainTotal = customBargainTotal,
                appliedCouponCode = appliedCouponCode,
                couponDiscountAmount = couponDiscountAmount,
                loyaltyPointsRedeemed = loyaltyPointsRedeemed,
                loyaltyDiscountAmount = loyaltyDiscountAmount,
                specialLoyaltyOfferClaimed = specialLoyaltyOfferClaimed,
                specialLoyaltyPriorOrderIds = specialLoyaltyPriorOrderIds,
                isCreditAlertReceived = walletCoversAll,
                creditVerificationStatus = if (walletCoversAll) CreditVerificationStatus.CONFIRMED_CREDITED else CreditVerificationStatus.PENDING_CREDIT,
                walletAmountUsed = effectiveWalletAmt,
                savedCardLast4 = savedCardLast4,
                onSuccess = { createdOrder ->
                    if (walletCoversAll) {
                        clearCheckoutSnapshot()
                        clearCheckoutOneTimeAccount()
                        onResult(true, createdOrder, "✅ ORDER & PAYMENT CONFIRMED using Shoppapp Wallet (${createdOrder.orderId})! Protected in 1-Hour Inspection Escrow.")
                    } else if (isPodOrderOnly) {
                        val fmtAmt = "₦${String.format(Locale.US, "%,.0f", createdOrder.totalAmount)}"
                        val isPickupOrd = deliveryAddress.contains("Pickup Station", ignoreCase = true)
                        ShopNotificationHelper.notifyPodOrderConfirmedInbox(
                            context = getApplication(),
                            orderId = createdOrder.orderId,
                            amountText = fmtAmt,
                            isPickupStation = isPickupOrd
                        )
                        dispatchSupabasePushNotification(
                            title = "Order Confirmed — ${createdOrder.orderId}",
                            body = if (isPickupOrd) {
                                "Order ${createdOrder.orderId} ($fmtAmt) confirmed! Your Paystack One-Time Account will arrive in your App Inbox alongside the Pickup Station arrival notice."
                            } else {
                                "Order ${createdOrder.orderId} ($fmtAmt) confirmed! Generating your Paystack Doorstep One-Time Account & QR (1-Hour Post-Delivery Escrow)."
                            },
                            category = "ORDER",
                            referenceId = createdOrder.orderId,
                            dedupKey = "pod_order_confirmed_${createdOrder.orderId}",
                            targetCustomerId = createdOrder.customerId,
                            targetPhone = createdOrder.customerPhone,
                            targetEmail = createdOrder.customerEmail,
                            audience = "CUSTOMER"
                        )
                        val matchingBatches = _orderPickupBatches.value.filter { it.parentOrderId == createdOrder.orderId }
                        if (matchingBatches.isNotEmpty()) {
                            matchingBatches.forEach { generatePaystackOneTimeAccountForBatch(it.batchOrderId) }
                        } else {
                            generatePaystackOneTimeAccountForOrder(createdOrder.orderId)
                        }
                        clearCheckoutSnapshot()
                        clearCheckoutOneTimeAccount()
                        onResult(
                            true,
                            createdOrder,
                            "✅ ORDER CONFIRMED (${createdOrder.orderId})! Pay digitally on arrival via Doorstep 1-Time Account or QR (1-Hour Inspection Escrow)."
                        )
                    } else {
                        viewModelScope.launch {
                            verifyOrderCreditStatusLiveInternal(createdOrder.orderId) { confirmed, msg ->
                                val refreshed = allOrders.value.find { it.orderId == createdOrder.orderId } ?: createdOrder
                                if (confirmed) {
                                    clearCheckoutSnapshot()
                                    clearCheckoutOneTimeAccount()
                                }
                                onResult(confirmed, refreshed, msg)
                            }
                        }
                    }
                },
                onFailure = { err ->
                    onResult(false, null, err)
                }
            )
        }
    }

    fun payWithSavedCardOneClick(
        savedCard: SavedPaymentCard,
        customerName: String,
        customerPhone: String,
        deliveryAddress: String,
        deliveryConditionTitle: String,
        deliveryFeeAmount: Double,
        vatAmount: Double = 0.0,
        customBargainTotal: Double? = null,
        appliedCouponCode: String = "",
        couponDiscountAmount: Double = 0.0,
        loyaltyPointsRedeemed: Int = 0,
        loyaltyDiscountAmount: Double = 0.0,
        specialLoyaltyOfferClaimed: Boolean = false,
        specialLoyaltyPriorOrderIds: List<String> = emptyList(),
        useWalletBalance: Boolean = false,
        walletAppliedNaira: Double = 0.0,
        expectedPaymentGroup: CheckoutPaymentGroup? = null,
        onResult: (Boolean, Order?, String) -> Unit
    ) {
        viewModelScope.launch {
            val isArrivalCheckoutBlocked = expectedPaymentGroup == CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL ||
                deliveryConditionTitle.contains("Saved Card Backup", ignoreCase = true) ||
                deliveryConditionTitle.contains("Payment on Arrival", ignoreCase = true) ||
                deliveryConditionTitle.contains("Pay on Arrival", ignoreCase = true)
            if (isArrivalCheckoutBlocked) {
                onResult(
                    false,
                    null,
                    "Saved Card (1-Click Paystack) is disabled during Payment on Arrival checkout (order-only mode). Submit your order first; staff at the Pickup Station, rider at Doorstep, or Admin will activate Saved Card and generate a fresh Paystack 1-Time Account & QR/SMS Link using your Order ID."
                )
                return@launch
            }
            if (deliveryConditionTitle.isBlank()) {
                onResult(
                    false,
                    null,
                    "Skipped Step: Select and confirm your Order & Delivery Condition before paying with Saved Card."
                )
                return@launch
            }
            if (customerName.isBlank() || customerPhone.isBlank() || deliveryAddress.isBlank()) {
                onResult(
                    false,
                    null,
                    "Skipped Step: Enter your Name, Phone Number, and Delivery Address before paying with Saved Card."
                )
                return@launch
            }
            val items = reloadPersistedCartIfEmpty()
            if (items.isEmpty()) {
                onResult(false, null, "Cart is empty.")
                return@launch
            }
            val (linkedId, linkedEmail, linkedPhone) = resolveOrLinkCheckoutCustomerProfile(
                name = customerName,
                phone = customerPhone,
                email = savedCard.customerEmail
            )
            val subtotal = items.sumOf { it.unitPrice * it.quantity }
            val safeCoup = couponDiscountAmount.coerceIn(0.0, subtotal)
            val safeLoy = loyaltyDiscountAmount.coerceIn(0.0, (subtotal - safeCoup).coerceAtLeast(0.0))
            val safeVat = vatAmount.coerceAtLeast(0.0)
            val total = customBargainTotal ?: ((subtotal - safeCoup - safeLoy).coerceAtLeast(0.0) + deliveryFeeAmount.coerceAtLeast(0.0) + safeVat)
            val effectiveWalletAmt = if (useWalletBalance) {
                walletAppliedNaira.coerceIn(0.0, minOf(_userWallet.value.balanceNaira, total))
            } else 0.0
            val remainderToCharge = (total - effectiveWalletAmt).coerceAtLeast(0.0)
            val ref = paystackGateway.generatePaystackReference("CARD${savedCard.last4}")

            placeOrder(
                customerName = customerName,
                customerEmail = linkedEmail,
                customerPhone = linkedPhone,
                deliveryAddress = deliveryAddress,
                paymentMethod = PaymentMethod.SAVED_CARD,
                paymentAccountOrTerminal = "Saved ${savedCard.cardBrand} •••• ${savedCard.last4} (Paystack Token)",
                paymentReference = ref,
                senderName = customerName,
                deliveryConditionTitle = deliveryConditionTitle,
                deliveryFeeAmount = deliveryFeeAmount,
                vatAmount = safeVat,
                receiptImageUrl = "",
                customBargainTotal = customBargainTotal,
                appliedCouponCode = appliedCouponCode,
                couponDiscountAmount = couponDiscountAmount,
                loyaltyPointsRedeemed = loyaltyPointsRedeemed,
                loyaltyDiscountAmount = loyaltyDiscountAmount,
                specialLoyaltyOfferClaimed = specialLoyaltyOfferClaimed,
                specialLoyaltyPriorOrderIds = specialLoyaltyPriorOrderIds,
                isCreditAlertReceived = remainderToCharge <= 0.5,
                creditVerificationStatus = if (remainderToCharge <= 0.5) CreditVerificationStatus.CONFIRMED_CREDITED else CreditVerificationStatus.PENDING_CREDIT,
                walletAmountUsed = effectiveWalletAmt,
                savedCardLast4 = savedCard.last4,
                onSuccess = { createdOrder ->
                    if (remainderToCharge <= 0.5) {
                        setOrderPaymentOutcome(
                            createdOrder.orderId,
                            CheckoutPaymentOutcomeState(
                                orderId = createdOrder.orderId,
                                outcome = CheckoutPaymentOutcome.PAYMENT_COMPLETED,
                                headline = "Payment Completed & Locked in Escrow",
                                detailMessage = "Shoppapp Wallet settled order ${createdOrder.orderId}.",
                                reference = createdOrder.paymentReference,
                                expectedNaira = createdOrder.totalAmount,
                                paidNaira = createdOrder.totalAmount,
                                channel = "Shoppapp Wallet"
                            )
                        )
                        clearCheckoutSnapshot()
                        buildComprehensiveOrderSubmittedPush(
                            order = createdOrder,
                            paymentProcessCode = CashlessPaymentMode.WALLET.name,
                            isConfirmedPaid = true,
                            deliveryConditionOverride = deliveryConditionTitle
                        )
                        onResult(true, createdOrder, "✅ ORDER & PAYMENT CONFIRMED via Shoppapp Wallet!")
                        return@placeOrder
                    }
                    viewModelScope.launch {
                        val sbCfg = repository.supabaseSync.getConfig()
                        val profile = _storeProfile.value
                        val chargeRes = paystackGateway.chargeSavedCardAuthorization(
                            supabaseUrl = sbCfg.url,
                            supabaseAnonKey = sbCfg.anonKey,
                            overrideEdgeBaseUrl = profile.paystackEdgeFunctionBaseUrl,
                            orderId = createdOrder.orderId,
                            authorizationCode = savedCard.authorizationCode,
                            customerId = linkedId,
                            customerEmail = savedCard.customerEmail.ifBlank { linkedEmail },
                            customerName = customerName,
                            customerPhone = linkedPhone,
                            amountNaira = remainderToCharge,
                            reference = ref
                        )
                        if (chargeRes.success) {
                            if (chargeRes.amountNaira > 0.0) {
                                val (exactOk, mismatchMsg) = validateExactPayableAmount(remainderToCharge, chargeRes.amountNaira)
                                if (!exactOk) {
                                    markCheckoutPaymentFailedForNetworkOrDecline(
                                        orderId = createdOrder.orderId,
                                        reason = mismatchMsg,
                                        isNetworkDisruption = false,
                                        paidNaira = chargeRes.amountNaira,
                                        expectedNaira = remainderToCharge,
                                        reference = chargeRes.reference,
                                        channel = "card"
                                    )
                                    onResult(false, createdOrder, mismatchMsg)
                                    return@launch
                                }
                            }
                            recordOrderCreditAlertReceived(
                                orderId = createdOrder.orderId,
                                portalRef = "1-Click Saved Card (${savedCard.cardBrand} •••• ${savedCard.last4} • ${chargeRes.reference})"
                            )
                            setOrderPaymentOutcome(
                                createdOrder.orderId,
                                CheckoutPaymentOutcomeState(
                                    orderId = createdOrder.orderId,
                                    outcome = CheckoutPaymentOutcome.PAYMENT_COMPLETED,
                                    headline = "Payment Completed & Locked in Escrow",
                                    detailMessage = "Paystack processed 1-click saved card payment for order ${createdOrder.orderId}.",
                                    reference = chargeRes.reference,
                                    expectedNaira = createdOrder.totalAmount,
                                    paidNaira = createdOrder.totalAmount,
                                    channel = "Saved Card (${savedCard.cardBrand})"
                                )
                            )
                            clearCheckoutSnapshot()
                            val updatedOrd = allOrders.value.find { it.orderId == createdOrder.orderId } ?: createdOrder
                            buildComprehensiveOrderSubmittedPush(
                                order = updatedOrd,
                                paymentProcessCode = CashlessPaymentMode.SAVED_CARD.name,
                                isConfirmedPaid = true,
                                deliveryConditionOverride = deliveryConditionTitle
                            )
                            onResult(true, updatedOrd, chargeRes.message)
                        } else {
                            val lowStatus = chargeRes.status.lowercase(Locale.US)
                            val isHardFail = chargeRes.isNetworkError || lowStatus in setOf("failed", "declined", "abandoned", "reversed", "network_error")
                            if (isHardFail) {
                                markCheckoutPaymentFailedForNetworkOrDecline(
                                    orderId = createdOrder.orderId,
                                    reason = chargeRes.message,
                                    isNetworkDisruption = chargeRes.isNetworkError || lowStatus == "network_error",
                                    reference = chargeRes.reference,
                                    channel = "card"
                                )
                            } else {
                                markCheckoutPaymentInconclusive(
                                    orderId = createdOrder.orderId,
                                    reason = chargeRes.message,
                                    reference = chargeRes.reference,
                                    channel = "card"
                                )
                            }
                            onResult(false, createdOrder, chargeRes.message)
                        }
                    }
                },
                onFailure = { err -> onResult(false, null, err) }
            )
        }
    }

    fun saveTokenizedCardFromVerify(
        token: com.example.data.remote.PaystackAuthorizationToken,
        customerName: String = "",
        customerPhone: String = "",
        customerEmail: String = ""
    ) {
        if (!token.reusable || token.authorizationCode.isBlank() || token.last4.isBlank()) return
        val (custId, resolvedEmail, resolvedPhone) = resolveOrLinkCheckoutCustomerProfile(
            name = customerName,
            phone = customerPhone,
            email = customerEmail
        )
        val duplicate = _savedPaymentCards.value.any {
            it.authorizationCode == token.authorizationCode ||
                (token.signature.isNotBlank() && it.signature == token.signature && it.last4 == token.last4)
        }
        if (duplicate) return

        val card = SavedPaymentCard(
            customerId = custId,
            customerEmail = resolvedEmail,
            customerPhone = resolvedPhone,
            authorizationCode = token.authorizationCode,
            cardBrand = token.cardBrand.ifBlank { "Card" },
            last4 = token.last4.takeLast(4),
            expMonth = token.expMonth,
            expYear = token.expYear,
            bankName = token.bankName,
            signature = token.signature,
            isDefault = _savedPaymentCards.value.isEmpty(),
            createdAt = System.currentTimeMillis()
        )
        val next = listOf(card) + _savedPaymentCards.value
        _savedPaymentCards.value = next
        persistSavedPaymentCards(next)
        viewModelScope.launch {
            if (!repository.supabaseSync.isPlaceholderConfig()) {
                repository.supabaseSync.upsertSavedPaymentCardToCloud(card)
            }
        }
    }

    fun deleteSavedPaymentCard(cardId: String, onResult: ((Boolean, String) -> Unit)? = null) {
        val next = _savedPaymentCards.value.filterNot { it.id == cardId }
        _savedPaymentCards.value = next
        persistSavedPaymentCards(next)
        viewModelScope.launch {
            if (!repository.supabaseSync.isPlaceholderConfig()) {
                repository.supabaseSync.deleteSavedPaymentCardFromCloud(cardId)
            }
            onResult?.invoke(true, "Saved card token removed.")
        }
    }

    private suspend fun lockOrderFundsInEscrowInternal(order: Order) {
        if (order.totalAmount <= 0.0) return
        val now = System.currentTimeMillis()
        val isPodOrder = isPaymentOnDeliveryOrder(order.paymentMethod)
        val holdWindowMs = escrowHoldWindowMsFor(order.paymentMethod)
        val releaseAt = order.escrowReleaseAt.takeIf { it > now && (!isPodOrder || it <= now + holdWindowMs) }
            ?: (now + holdWindowMs)
        val resolvedSplits = resolvePartnerSplitsForOrder(order)
        val fee = if (resolvedSplits.isNotEmpty()) {
            resolvedSplits.sumOf { it.adminCommissionAmount }
        } else {
            order.partnerCommissionAmount.coerceAtLeast(0.0)
        }
        val netVendor = if (resolvedSplits.isNotEmpty()) {
            resolvedSplits.sumOf { it.partnerNetAmount }
        } else if (order.partnerId.isNotBlank()) {
            order.partnerNetPayout.coerceAtLeast(0.0)
        } else {
            0.0
        }
        val adminShareAmount = (order.totalAmount - netVendor).coerceAtLeast(0.0)

        val prevMeta = _orderEscrowMetaMap.value[order.orderId] ?: OrderEscrowMeta()
        val resolvedMode = order.cashlessPaymentMode
        val otpPlain = prevMeta.customerDeliveryOtpPlain.ifBlank {
            order.customerDeliveryOtpPlain.ifBlank { generateRandom4DigitOtp() }
        }
        val otpHash = prevMeta.deliveryOtpHash.ifBlank {
            order.deliveryOtpHash.ifBlank { sha256Hex("${order.orderId}::$otpPlain") }
        }
        val targetCashlessState = if (order.status == OrderStatus.DELIVERED) {
            CashlessEscrowState.IN_ESCROW_1HR_INSPECTION
        } else {
            CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY
        }
        val targetEscrowStatus = if (order.status == OrderStatus.DELIVERED) {
            EscrowStatus.DELIVERY_CONFIRMED
        } else {
            EscrowStatus.HELD
        }

        val existing = _escrowLedger.value.find { it.orderId == order.orderId }
        if (existing != null && existing.status != EscrowStatus.NONE) {
            val effectiveSplits = existing.partnerSplits.ifEmpty { resolvedSplits }
            setOrderEscrowMeta(
                order.orderId,
                prevMeta.copy(
                    escrowStatus = existing.status,
                    escrowAmount = existing.grossAmount,
                    escrowReleaseAt = existing.releaseAfterAt,
                    cashlessState = if (existing.cashlessState != CashlessEscrowState.UNPAID) existing.cashlessState else targetCashlessState,
                    cashlessPaymentMode = resolvedMode,
                    deliveryOtpHash = otpHash,
                    customerDeliveryOtpPlain = otpPlain,
                    partnerSplits = effectiveSplits
                )
            )
            return
        }

        val resolvedPartnerDisplayName = when {
            resolvedSplits.size > 1 -> resolvedSplits.joinToString(", ") { it.partnerName }
            resolvedSplits.size == 1 -> resolvedSplits.first().partnerName
            order.partnerName.isNotBlank() -> order.partnerName
            else -> _storeProfile.value.storeName
        }

        val entry = EscrowLedgerEntry(
            id = "ESC-${order.orderId.removePrefix("ORD-")}-${UUID.randomUUID().toString().take(4).uppercase()}",
            orderId = order.orderId,
            customerId = order.customerId,
            customerPhone = order.customerPhone,
            partnerId = order.partnerId,
            partnerName = resolvedPartnerDisplayName,
            grossAmount = order.totalAmount,
            platformFeeAmount = adminShareAmount,
            vendorPayoutAmount = netVendor,
            paymentReference = order.paymentReference,
            paymentMode = resolvedMode.name,
            cashlessState = targetCashlessState,
            status = targetEscrowStatus,
            heldAt = now,
            deliveredAt = if (order.status == OrderStatus.DELIVERED) now else 0L,
            releaseAfterAt = releaseAt,
            note = if (isPodOrder) {
                "Locked in 1-Hour Post-Delivery Product Inspection Escrow after doorstep Paystack verification & OTP handover"
            } else {
                "Locked in 1-Hour Shoppapp Escrow (${resolvedMode.title}) until delivery & 60-minute inspection release"
            },
            partnerSplits = resolvedSplits
        )
        val nextLedger = listOf(entry) + _escrowLedger.value.filterNot { it.orderId == order.orderId }
        _escrowLedger.value = nextLedger
        persistEscrowLedger(nextLedger)

        setOrderEscrowMeta(
            order.orderId,
            prevMeta.copy(
                escrowStatus = targetEscrowStatus,
                escrowAmount = order.totalAmount,
                escrowReleaseAt = releaseAt,
                escrowExpiresAtMs = if (order.status == OrderStatus.DELIVERED) releaseAt else prevMeta.escrowExpiresAtMs,
                deliveredAtMs = if (order.status == OrderStatus.DELIVERED && prevMeta.deliveredAtMs <= 0L) now else prevMeta.deliveredAtMs,
                walletAmountUsed = order.walletAmountUsed,
                savedCardLast4 = order.savedCardLast4,
                cashlessState = targetCashlessState,
                cashlessPaymentMode = resolvedMode,
                deliveryOtpHash = otpHash,
                customerDeliveryOtpPlain = otpPlain,
                partnerSplits = resolvedSplits
            )
        )

        val (cId, cEmail, cPhone) = resolveOrLinkCheckoutCustomerProfile(
            name = order.customerName,
            phone = order.customerPhone,
            email = order.customerEmail
        )
        val curWallet = _userWallet.value
        val updatedWallet = curWallet.copy(
            customerId = curWallet.customerId.ifBlank { cId },
            customerEmail = curWallet.customerEmail.ifBlank { cEmail },
            customerPhone = curWallet.customerPhone.ifBlank { cPhone },
            lockedEscrowNaira = nextLedger.filter {
                it.status == EscrowStatus.HELD || it.status == EscrowStatus.DELIVERY_CONFIRMED
            }.sumOf { it.grossAmount },
            updatedAt = now
        )
        _userWallet.value = updatedWallet
        persistUserWallet(updatedWallet)

        if (!repository.supabaseSync.isPlaceholderConfig()) {
            repository.supabaseSync.upsertEscrowEntryToCloud(entry)
            repository.supabaseSync.syncWalletStateToCloud(updatedWallet, null)
        }
    }

    fun confirmOrderDeliveryAndReleaseEscrow(
        orderId: String,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val ord = allOrders.value.find { it.orderId == orderId }
            if (ord == null) {
                onResult(false, "Order $orderId not found.")
                return@launch
            }
            if (ord.escrowStatus == EscrowStatus.RELEASED) {
                onResult(true, "Escrow already released for $orderId.")
                return@launch
            }
            if (ord.escrowStatus == EscrowStatus.REFUNDED) {
                onResult(false, "Order $orderId was already refunded to wallet.")
                return@launch
            }
            val now = System.currentTimeMillis()
            val curLedger = _escrowLedger.value
            val existingEntry = curLedger.find { it.orderId == orderId }
            val resolvedSplits = existingEntry?.partnerSplits?.ifEmpty { resolvePartnerSplitsForOrder(ord) }
                ?: resolvePartnerSplitsForOrder(ord)
            val partnerNet = if (resolvedSplits.isNotEmpty()) {
                resolvedSplits.sumOf { it.partnerNetAmount }
            } else if (ord.partnerId.isNotBlank()) {
                ord.partnerNetPayout.coerceAtLeast(0.0)
            } else 0.0
            val adminNet = (ord.totalAmount - partnerNet).coerceAtLeast(0.0)

            val releasedEntry = (existingEntry ?: EscrowLedgerEntry(
                id = "ESC-$orderId",
                orderId = orderId,
                customerId = ord.customerId,
                customerPhone = ord.customerPhone,
                partnerId = ord.partnerId,
                partnerName = ord.partnerName.ifBlank { _storeProfile.value.storeName },
                grossAmount = ord.totalAmount,
                platformFeeAmount = adminNet,
                vendorPayoutAmount = partnerNet,
                paymentReference = ord.paymentReference,
                heldAt = ord.createdAt
            )).copy(
                status = EscrowStatus.RELEASED,
                cashlessState = CashlessEscrowState.RELEASED,
                deliveredAt = existingEntry?.deliveredAt?.takeIf { it > 0L } ?: now,
                releasedAt = now,
                note = "Buyer confirmed delivery — Payout released",
                partnerSplits = resolvedSplits
            )
            val nextLedger = listOf(releasedEntry) + curLedger.filterNot { it.orderId == orderId }
            _escrowLedger.value = nextLedger
            persistEscrowLedger(nextLedger)

            val prevMeta = _orderEscrowMetaMap.value[orderId] ?: OrderEscrowMeta()
            setOrderEscrowMeta(
                orderId,
                prevMeta.copy(
                    escrowStatus = EscrowStatus.RELEASED,
                    cashlessState = CashlessEscrowState.RELEASED,
                    escrowAmount = prevMeta.escrowAmount.takeIf { it > 0.0 } ?: ord.totalAmount,
                    buyerConfirmedDeliveryAt = now,
                    partnerSplits = resolvedSplits
                )
            )
            recordSplitPayoutRecordsForOrder(
                orderId = orderId,
                grossAmount = ord.totalAmount,
                adminSplit = adminNet,
                partnerId = ord.partnerId,
                partnerName = ord.partnerName,
                partnerSplit = partnerNet,
                triggerSource = "buyer_confirm",
                partnerSplits = resolvedSplits
            )
            creditPendingPartnerSharesForOrder(orderId = ord.orderId, portalRef = ord.paymentReference, orderFallback = ord)
            repository.updateOrderStatus(
                orderId,
                OrderStatus.DELIVERED,
                "Delivery Confirmed by Buyer — Escrow Released to Merchant"
            )

            val updatedWallet = _userWallet.value.copy(
                lockedEscrowNaira = nextLedger.filter {
                    it.status == EscrowStatus.HELD || it.status == EscrowStatus.DELIVERY_CONFIRMED
                }.sumOf { it.grossAmount },
                updatedAt = now
            )
            _userWallet.value = updatedWallet
            persistUserWallet(updatedWallet)

            if (!repository.supabaseSync.isPlaceholderConfig() && isOnline.value) {
                repository.supabaseSync.upsertEscrowEntryToCloud(releasedEntry)
                val sbCfg = repository.supabaseSync.getConfig()
                val profile = _storeProfile.value
                paystackGateway.callEscrowEndpoint(
                    supabaseUrl = sbCfg.url,
                    supabaseAnonKey = sbCfg.anonKey,
                    overrideEdgeBaseUrl = profile.paystackEdgeFunctionBaseUrl,
                    action = "confirm_delivery_release",
                    orderId = orderId,
                    reason = "Buyer confirmed delivery in Shoppapp Android app"
                )
                repository.supabaseSync.callSupabaseRpc(
                    "release_escrow_for_order",
                    JSONObject().apply {
                        put("p_order_id", orderId)
                        put("p_reason", "Buyer confirmed delivery in Shoppapp")
                    }
                )
            }

            ShopNotificationHelper.notifyEscrowAndWalletEvent(
                context = getApplication(),
                dedupKey = "escrow_rel_$orderId",
                title = "Delivery Confirmed & Escrow Released ($orderId)",
                body = "Thank you for confirming delivery! Funds for $orderId have been released from Shoppapp Buyer-Protection Escrow to Shoppapp & Partner settlement accounts.",
                referenceId = orderId
            )
            onResult(true, "✅ Delivery confirmed & escrow released for $orderId!")
        }
    }

    private suspend fun creditInternalWalletRefund(
        order: Order,
        refundAmountNaira: Double,
        reason: String
    ) {
        if (refundAmountNaira <= 0.0) return
        val now = System.currentTimeMillis()
        val (cId, cEmail, cPhone) = resolveOrLinkCheckoutCustomerProfile(
            name = order.customerName,
            phone = order.customerPhone,
            email = order.customerEmail
        )
        val prevEscrow = _escrowLedger.value.find { it.orderId == order.orderId }
        if (prevEscrow?.status == EscrowStatus.REFUNDED) return

        val nextLedger = _escrowLedger.value.map { e ->
            if (e.orderId == order.orderId) {
                e.copy(status = EscrowStatus.REFUNDED, refundedAt = now, note = reason)
            } else e
        }
        _escrowLedger.value = nextLedger
        persistEscrowLedger(nextLedger)

        val prevMeta = _orderEscrowMetaMap.value[order.orderId] ?: OrderEscrowMeta()
        setOrderEscrowMeta(order.orderId, prevMeta.copy(escrowStatus = EscrowStatus.REFUNDED))

        val curWallet = _userWallet.value
        val updatedWallet = curWallet.copy(
            customerId = curWallet.customerId.ifBlank { cId },
            customerEmail = curWallet.customerEmail.ifBlank { cEmail },
            customerPhone = curWallet.customerPhone.ifBlank { cPhone },
            balanceNaira = curWallet.balanceNaira + refundAmountNaira,
            lockedEscrowNaira = nextLedger.filter { it.status == EscrowStatus.HELD }.sumOf { it.grossAmount },
            totalRefundedNaira = curWallet.totalRefundedNaira + refundAmountNaira,
            updatedAt = now
        )
        _userWallet.value = updatedWallet
        persistUserWallet(updatedWallet)

        val tx = WalletTransaction(
            id = "WTX-${UUID.randomUUID().toString().take(8).uppercase()}",
            customerId = updatedWallet.customerId,
            orderId = order.orderId,
            type = WalletTransactionType.REFUND_CREDIT,
            amountNaira = refundAmountNaira,
            reference = order.paymentReference.ifBlank { order.orderId },
            status = "COMPLETED",
            note = reason,
            createdAt = now
        )
        val nextTxs = listOf(tx) + _walletTransactions.value
        _walletTransactions.value = nextTxs
        persistWalletTransactions(nextTxs)

        if (!repository.supabaseSync.isPlaceholderConfig() && isOnline.value) {
            val sbCfg = repository.supabaseSync.getConfig()
            val profile = _storeProfile.value
            paystackGateway.callEscrowEndpoint(
                supabaseUrl = sbCfg.url,
                supabaseAnonKey = sbCfg.anonKey,
                overrideEdgeBaseUrl = profile.paystackEdgeFunctionBaseUrl,
                action = "refund_to_wallet",
                orderId = order.orderId,
                customerId = updatedWallet.customerId,
                amountNaira = refundAmountNaira,
                reason = reason
            )
            repository.supabaseSync.syncWalletStateToCloud(updatedWallet, tx)
        }

        val fmtAmt = "₦${String.format(Locale.US, "%,.0f", refundAmountNaira)}"
        ShopNotificationHelper.notifyEscrowAndWalletEvent(
            context = getApplication(),
            dedupKey = "wallet_refund_${order.orderId}",
            title = "Shoppapp Wallet Credited ($fmtAmt)",
            body = "Refund of $fmtAmt for Order ${order.orderId} credited to your Shoppapp Wallet. Reuse at checkout or withdraw to bank.",
            referenceId = order.orderId
        )
    }

    private suspend fun debitWalletForOrderInternal(
        customerId: String,
        customerEmail: String,
        customerPhone: String,
        orderId: String,
        amountNaira: Double
    ) {
        if (amountNaira <= 0.0) return
        val now = System.currentTimeMillis()
        val cur = _userWallet.value
        val actualDebit = minOf(cur.balanceNaira, amountNaira).coerceAtLeast(0.0)
        if (actualDebit <= 0.0) return

        val updatedWallet = cur.copy(
            customerId = cur.customerId.ifBlank { customerId },
            customerEmail = cur.customerEmail.ifBlank { customerEmail },
            customerPhone = cur.customerPhone.ifBlank { customerPhone },
            balanceNaira = (cur.balanceNaira - actualDebit).coerceAtLeast(0.0),
            updatedAt = now
        )
        _userWallet.value = updatedWallet
        persistUserWallet(updatedWallet)

        val tx = WalletTransaction(
            id = "WDB-${UUID.randomUUID().toString().take(8).uppercase()}",
            customerId = updatedWallet.customerId,
            orderId = orderId,
            type = WalletTransactionType.ORDER_DEBIT,
            amountNaira = actualDebit,
            reference = orderId,
            status = "COMPLETED",
            note = "Applied Shoppapp Wallet balance to Order $orderId",
            createdAt = now
        )
        val nextTxs = listOf(tx) + _walletTransactions.value
        _walletTransactions.value = nextTxs
        persistWalletTransactions(nextTxs)

        if (!repository.supabaseSync.isPlaceholderConfig() && isOnline.value) {
            repository.supabaseSync.callSupabaseRpc(
                "debit_wallet_for_order",
                JSONObject().apply {
                    put("p_customer_id", updatedWallet.customerId)
                    put("p_order_id", orderId)
                    put("p_amount", actualDebit)
                    put("p_ref", orderId)
                }
            )
            repository.supabaseSync.syncWalletStateToCloud(updatedWallet, tx)
        }
    }

    fun requestWalletBankWithdrawal(
        bankName: String,
        accountNumber: String,
        accountName: String,
        amountNaira: Double,
        onResult: (Boolean, String) -> Unit
    ) {
        val cleanBank = bankName.trim()
        val cleanAcct = accountNumber.filter { it.isDigit() }
        val cleanName = accountName.trim()
        val curWallet = _userWallet.value
        if (cleanBank.isBlank() || cleanAcct.length < 10 || cleanName.isBlank()) {
            onResult(false, "Enter bank name, valid 10-digit account number, and account name.")
            return
        }
        if (amountNaira < 100.0 || amountNaira > curWallet.balanceNaira) {
            onResult(false, "Withdrawal amount must be between ₦100 and your available balance (₦${curWallet.balanceNaira.toInt()}).")
            return
        }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val ref = "WDR-${UUID.randomUUID().toString().take(8).uppercase()}"
            val updatedWallet = curWallet.copy(
                balanceNaira = (curWallet.balanceNaira - amountNaira).coerceAtLeast(0.0),
                totalWithdrawnNaira = curWallet.totalWithdrawnNaira + amountNaira,
                updatedAt = now
            )
            _userWallet.value = updatedWallet
            persistUserWallet(updatedWallet)

            val tx = WalletTransaction(
                id = ref,
                customerId = updatedWallet.customerId,
                orderId = "",
                type = WalletTransactionType.WITHDRAWAL_REQUEST,
                amountNaira = amountNaira,
                reference = ref,
                status = "PROCESSING_PAYOUT",
                bankName = cleanBank,
                accountNumber = cleanAcct,
                accountName = cleanName,
                note = "Bank payout request to $cleanBank ($cleanAcct • $cleanName)",
                createdAt = now
            )
            val nextTxs = listOf(tx) + _walletTransactions.value
            _walletTransactions.value = nextTxs
            persistWalletTransactions(nextTxs)

            if (!repository.supabaseSync.isPlaceholderConfig() && isOnline.value) {
                val sbCfg = repository.supabaseSync.getConfig()
                val profile = _storeProfile.value
                paystackGateway.callEscrowEndpoint(
                    supabaseUrl = sbCfg.url,
                    supabaseAnonKey = sbCfg.anonKey,
                    overrideEdgeBaseUrl = profile.paystackEdgeFunctionBaseUrl,
                    action = "request_bank_withdrawal",
                    customerId = updatedWallet.customerId,
                    amountNaira = amountNaira,
                    bankName = cleanBank,
                    accountNumber = cleanAcct,
                    accountName = cleanName
                )
                repository.supabaseSync.syncWalletStateToCloud(updatedWallet, tx)
            }

            ShopNotificationHelper.notifyEscrowAndWalletEvent(
                context = getApplication(),
                dedupKey = "withdraw_$ref",
                title = "Bank Withdrawal Queued (₦${amountNaira.toInt()})",
                body = "Payout ref $ref to $cleanBank ($cleanAcct • $cleanName) queued.",
                referenceId = ref
            )
            onResult(true, "✅ Withdrawal request $ref for ₦${amountNaira.toInt()} submitted!")
        }
    }

    private suspend fun syncPaymentEscrowAndWalletWithCloudInternal(): Int {
        if (repository.supabaseSync.isPlaceholderConfig() || !isOnline.value) return _escrowLedger.value.size
        val (custId, _, custPhone) = resolveOrLinkCheckoutCustomerProfile()
        val cardsRes = repository.supabaseSync.fetchSavedPaymentCardsFromCloud(custId, custPhone)
        if (cardsRes.isSuccess) {
            val remoteCards = cardsRes.getOrDefault(emptyList())
            if (remoteCards.isNotEmpty()) {
                val merged = (_savedPaymentCards.value + remoteCards)
                    .distinctBy { it.authorizationCode.ifBlank { it.id } }
                    .sortedByDescending { it.createdAt }
                _savedPaymentCards.value = merged
                persistSavedPaymentCards(merged)
            }
        }
        val escrowRes = repository.supabaseSync.fetchEscrowLedgerFromCloud()
        if (escrowRes.isSuccess) {
            val remoteEntries = escrowRes.getOrDefault(emptyList())
            if (remoteEntries.isNotEmpty()) {
                val localByOrder = _escrowLedger.value.associateBy { it.orderId }
                val remoteByOrder = remoteEntries.associateBy { it.orderId }
                val allOrderIds = (localByOrder.keys + remoteByOrder.keys).distinct()
                val mergedEntries = allOrderIds.mapNotNull { oid ->
                    val local = localByOrder[oid]
                    val remote = remoteByOrder[oid]
                    when {
                        local != null && remote != null -> {
                            val localFinal = local.status == EscrowStatus.RELEASED || local.status == EscrowStatus.REFUNDED
                            val remoteFinal = remote.status == EscrowStatus.RELEASED || remote.status == EscrowStatus.REFUNDED
                            when {
                                remoteFinal && !localFinal -> remote
                                localFinal && !remoteFinal -> local
                                else -> if (remote.heldAt >= local.heldAt) remote else local
                            }
                        }
                        remote != null -> remote
                        else -> local
                    }
                }.sortedByDescending { it.heldAt }
                _escrowLedger.value = mergedEntries
                persistEscrowLedger(mergedEntries)
                mergedEntries.forEach { entry ->
                    val prevMeta = _orderEscrowMetaMap.value[entry.orderId] ?: OrderEscrowMeta()
                    setOrderEscrowMeta(
                        entry.orderId,
                        prevMeta.copy(
                            escrowStatus = entry.status,
                            escrowAmount = entry.grossAmount.takeIf { it > 0.0 } ?: prevMeta.escrowAmount,
                            escrowReleaseAt = entry.releaseAfterAt.takeIf { it > 0L } ?: prevMeta.escrowReleaseAt,
                            buyerConfirmedDeliveryAt = entry.releasedAt.takeIf { it > 0L } ?: prevMeta.buyerConfirmedDeliveryAt
                        )
                    )
                }
                val updatedWallet = _userWallet.value.copy(
                    lockedEscrowNaira = mergedEntries.filter { it.status == EscrowStatus.HELD }.sumOf { it.grossAmount },
                    updatedAt = System.currentTimeMillis()
                )
                _userWallet.value = updatedWallet
                persistUserWallet(updatedWallet)
            }
        }
        return _escrowLedger.value.size
    }

    fun refreshEscrowLedgerFromCloud(onResult: ((Boolean, String) -> Unit)? = null) {
        viewModelScope.launch {
            if (repository.supabaseSync.isPlaceholderConfig()) {
                onResult?.invoke(false, "Connect Supabase Cloud first to sync cloud escrow records.")
                return@launch
            }
            if (!isOnline.value) {
                onResult?.invoke(false, "You are offline. Showing cached escrow ledger (${_escrowLedger.value.size}).")
                return@launch
            }
            val count = syncPaymentEscrowAndWalletWithCloudInternal()
            processExpiredEscrowReleasesLocalAndCloud()
            onResult?.invoke(true, "Synced $count escrow ledger record(s) from Supabase.")
        }
    }

    fun adminReleaseEscrowForOrder(
        orderId: String,
        reason: String = "Admin verified delivery — Escrow released to merchant",
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val entry = _escrowLedger.value.find { it.orderId == orderId }
            val ord = allOrders.value.find { it.orderId == orderId }
            if (entry == null && ord == null) {
                onResult(false, "Escrow record for $orderId not found.")
                return@launch
            }
            if (entry?.status == EscrowStatus.RELEASED || ord?.escrowStatus == EscrowStatus.RELEASED) {
                onResult(true, "Escrow already released for $orderId.")
                return@launch
            }
            if (entry?.status == EscrowStatus.REFUNDED || ord?.escrowStatus == EscrowStatus.REFUNDED) {
                onResult(false, "Cannot release: $orderId was already refunded to customer wallet.")
                return@launch
            }
            val now = System.currentTimeMillis()
            val cleanReason = reason.trim().ifBlank { "Admin verified delivery — Escrow released to merchant" }
            val resolvedSplits = entry?.partnerSplits?.ifEmpty { ord?.let { resolvePartnerSplitsForOrder(it) } ?: emptyList() }
                ?: ord?.let { resolvePartnerSplitsForOrder(it) }
                ?: emptyList()
            val grossAmt = entry?.grossAmount?.takeIf { it > 0.0 } ?: ord?.totalAmount ?: 0.0
            val partnerNet = if (resolvedSplits.isNotEmpty()) {
                resolvedSplits.sumOf { it.partnerNetAmount }
            } else {
                entry?.vendorPayoutAmount?.takeIf { it > 0.0 }
                    ?: if (!ord?.partnerId.isNullOrBlank()) (ord?.partnerNetPayout ?: 0.0).coerceAtLeast(0.0) else 0.0
            }
            val adminNet = (grossAmt - partnerNet).coerceAtLeast(0.0)
            val baseEntry = entry ?: EscrowLedgerEntry(
                id = "ESC-$orderId",
                orderId = orderId,
                customerId = ord?.customerId ?: "guest",
                customerPhone = ord?.customerPhone.orEmpty(),
                partnerId = ord?.partnerId.orEmpty(),
                partnerName = ord?.partnerName?.ifBlank { _storeProfile.value.storeName } ?: _storeProfile.value.storeName,
                grossAmount = grossAmt,
                platformFeeAmount = adminNet,
                vendorPayoutAmount = partnerNet,
                paymentReference = ord?.paymentReference.orEmpty(),
                status = EscrowStatus.RELEASED,
                heldAt = ord?.createdAt ?: now,
                releasedAt = now,
                note = cleanReason,
                partnerSplits = resolvedSplits
            )
            val releasedEntry = baseEntry.copy(
                status = EscrowStatus.RELEASED,
                cashlessState = CashlessEscrowState.RELEASED,
                deliveredAt = baseEntry.deliveredAt.takeIf { it > 0L } ?: now,
                releasedAt = now,
                note = cleanReason,
                partnerSplits = resolvedSplits
            )
            val nextLedger = listOf(releasedEntry) + _escrowLedger.value.filterNot { it.orderId == orderId }
            _escrowLedger.value = nextLedger
            persistEscrowLedger(nextLedger)

            val prevMeta = _orderEscrowMetaMap.value[orderId] ?: OrderEscrowMeta()
            setOrderEscrowMeta(
                orderId,
                prevMeta.copy(
                    escrowStatus = EscrowStatus.RELEASED,
                    cashlessState = CashlessEscrowState.RELEASED,
                    escrowAmount = releasedEntry.grossAmount.takeIf { it > 0.0 } ?: prevMeta.escrowAmount,
                    buyerConfirmedDeliveryAt = now,
                    partnerSplits = resolvedSplits
                )
            )
            recordSplitPayoutRecordsForOrder(
                orderId = orderId,
                grossAmount = grossAmt,
                adminSplit = adminNet,
                partnerId = releasedEntry.partnerId,
                partnerName = releasedEntry.partnerName,
                partnerSplit = partnerNet,
                triggerSource = "admin_release",
                partnerSplits = resolvedSplits
            )
            if (ord != null) {
                creditPendingPartnerSharesForOrder(orderId = ord.orderId, portalRef = ord.paymentReference, orderFallback = ord)
                repository.updateOrderStatus(orderId, OrderStatus.DELIVERED, cleanReason)
            }
            if (_orderPickupBatches.value.any { it.parentOrderId == orderId && it.milestoneStage != PickupMilestoneStage.PAID_AND_COLLECTED }) {
                val updatedBatches = _orderPickupBatches.value.map { batch ->
                    if (batch.parentOrderId == orderId && batch.milestoneStage != PickupMilestoneStage.CANCELLED_UNCOLLECTED) {
                        batch.copy(milestoneStage = PickupMilestoneStage.PAID_AND_COLLECTED)
                    } else batch
                }
                _orderPickupBatches.value = updatedBatches
                DeliveryZoneHelper.saveOrderPickupBatches(getApplication(), updatedBatches)
            }
            val updatedWallet = _userWallet.value.copy(
                lockedEscrowNaira = nextLedger.filter {
                    it.status == EscrowStatus.HELD || it.status == EscrowStatus.DELIVERY_CONFIRMED
                }.sumOf { it.grossAmount },
                updatedAt = now
            )
            _userWallet.value = updatedWallet
            persistUserWallet(updatedWallet)

            if (!repository.supabaseSync.isPlaceholderConfig() && isOnline.value) {
                val sbCfg = repository.supabaseSync.getConfig()
                val profile = _storeProfile.value
                paystackGateway.callEscrowEndpoint(
                    supabaseUrl = sbCfg.url,
                    supabaseAnonKey = sbCfg.anonKey,
                    overrideEdgeBaseUrl = profile.paystackEdgeFunctionBaseUrl,
                    action = "confirm_delivery_release",
                    orderId = orderId,
                    reason = cleanReason
                )
                repository.supabaseSync.callSupabaseRpc(
                    "release_escrow_for_order",
                    JSONObject().apply {
                        put("p_order_id", orderId)
                        put("p_reason", cleanReason)
                    }
                )
                repository.supabaseSync.upsertEscrowEntryToCloud(releasedEntry)
            }
            dispatchSupabasePushNotification(
                title = "Escrow Released ($orderId)",
                body = "Shoppapp Admin confirmed delivery and released funds for Order $orderId.",
                category = "PAYMENT",
                referenceId = orderId,
                dedupKey = "admin_escrow_rel_$orderId",
                targetCustomerId = releasedEntry.customerId,
                targetPhone = releasedEntry.customerPhone.ifBlank { ord?.customerPhone.orEmpty() },
                targetEmail = ord?.customerEmail.orEmpty(),
                audience = "CUSTOMER"
            )
            onResult(true, "Escrow released for $orderId.")
        }
    }

    fun adminRefundEscrowToWallet(
        orderId: String,
        reason: String = "Admin refunded Escrow to Customer Shoppapp Wallet",
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val entry = _escrowLedger.value.find { it.orderId == orderId }
            val existingOrder = allOrders.value.find { it.orderId == orderId }
            if (entry == null && existingOrder == null) {
                onResult(false, "Escrow record for $orderId not found.")
                return@launch
            }
            if (entry?.status == EscrowStatus.REFUNDED || existingOrder?.escrowStatus == EscrowStatus.REFUNDED) {
                onResult(false, "Order $orderId was already refunded.")
                return@launch
            }
            if (entry?.status == EscrowStatus.RELEASED || existingOrder?.escrowStatus == EscrowStatus.RELEASED) {
                onResult(false, "Cannot refund: Escrow for $orderId has already been released.")
                return@launch
            }
            val cleanReason = reason.trim().ifBlank { "Admin refunded Escrow to Customer Shoppapp Wallet" }
            val refundAmount = (entry?.grossAmount?.takeIf { it > 0.0 }) ?: existingOrder?.totalAmount ?: 0.0
            if (refundAmount <= 0.0) {
                onResult(false, "Refund amount must be greater than ₦0.")
                return@launch
            }
            val targetOrder = existingOrder ?: Order(
                orderId = orderId,
                customerId = entry?.customerId.orEmpty(),
                customerName = entry?.customerPhone?.ifBlank { "Customer" } ?: "Customer",
                customerEmail = "",
                customerPhone = entry?.customerPhone.orEmpty(),
                deliveryAddress = "",
                itemsSummary = "Escrow Order $orderId",
                totalAmount = refundAmount,
                paymentMethod = PaymentMethod.PAYSTACK,
                paymentAccount = "",
                paymentReference = entry?.paymentReference.orEmpty(),
                senderName = entry?.customerPhone.orEmpty(),
                status = OrderStatus.CANCELLED
            )
            if (existingOrder != null) {
                repository.updateOrderStatus(
                    orderId,
                    OrderStatus.CANCELLED,
                    "Escrow Refunded to Customer Wallet: $cleanReason"
                )
            }
            if (_orderPickupBatches.value.any { it.parentOrderId == orderId && it.milestoneStage != PickupMilestoneStage.CANCELLED_UNCOLLECTED }) {
                val updatedBatches = _orderPickupBatches.value.map { batch ->
                    if (batch.parentOrderId == orderId) {
                        batch.copy(milestoneStage = PickupMilestoneStage.CANCELLED_UNCOLLECTED)
                    } else batch
                }
                _orderPickupBatches.value = updatedBatches
                DeliveryZoneHelper.saveOrderPickupBatches(getApplication(), updatedBatches)
            }
            creditInternalWalletRefund(
                order = targetOrder,
                refundAmountNaira = refundAmount,
                reason = cleanReason
            )
            val updatedEntry = _escrowLedger.value.find { it.orderId == orderId }
            if (updatedEntry != null && !repository.supabaseSync.isPlaceholderConfig() && isOnline.value) {
                repository.supabaseSync.upsertEscrowEntryToCloud(updatedEntry)
            }
            dispatchSupabasePushNotification(
                title = "Escrow Refunded to Wallet ($orderId)",
                body = "₦${String.format(Locale.US, "%,.0f", refundAmount)} from Order $orderId was credited to your Shoppapp Wallet.",
                category = "WALLET",
                referenceId = orderId,
                dedupKey = "admin_escrow_ref_$orderId",
                targetCustomerId = targetOrder.customerId,
                targetPhone = targetOrder.customerPhone,
                targetEmail = targetOrder.customerEmail,
                audience = "CUSTOMER"
            )
            onResult(true, "Refunded ₦${String.format(Locale.US, "%,.0f", refundAmount)} to customer's Shoppapp Wallet.")
        }
    }

    internal suspend fun processExpiredEscrowReleasesLocalAndCloud(nowMillis: Long = System.currentTimeMillis()) {
        val expiredEntries = _escrowLedger.value.filter { entry ->
            !entry.disputeFlag &&
                (entry.cashlessState == CashlessEscrowState.IN_ESCROW_1HR_INSPECTION ||
                    entry.status == EscrowStatus.HELD ||
                    entry.status == EscrowStatus.DELIVERY_CONFIRMED) &&
                entry.releaseAfterAt in 1L..nowMillis
        }
        val releasedEntriesForCloud = mutableListOf<EscrowLedgerEntry>()
        if (expiredEntries.isNotEmpty()) {
            val ordersById = allOrders.value.associateBy { it.orderId }
            val nextLedger = _escrowLedger.value.map { entry ->
                val isEligible = !entry.disputeFlag &&
                    (entry.cashlessState == CashlessEscrowState.IN_ESCROW_1HR_INSPECTION ||
                        entry.status == EscrowStatus.HELD ||
                        entry.status == EscrowStatus.DELIVERY_CONFIRMED) &&
                    entry.releaseAfterAt in 1L..nowMillis
                if (isEligible) {
                    val ord = ordersById[entry.orderId]
                    val resolvedSplits = entry.partnerSplits.ifEmpty {
                        ord?.let { resolvePartnerSplitsForOrder(it) } ?: emptyList()
                    }
                    val prevMeta = _orderEscrowMetaMap.value[entry.orderId] ?: OrderEscrowMeta()
                    setOrderEscrowMeta(
                        entry.orderId,
                        prevMeta.copy(
                            escrowStatus = EscrowStatus.RELEASED,
                            cashlessState = CashlessEscrowState.RELEASED,
                            buyerConfirmedDeliveryAt = nowMillis,
                            partnerSplits = resolvedSplits
                        )
                    )
                    val partnerNet = if (resolvedSplits.isNotEmpty()) {
                        resolvedSplits.sumOf { it.partnerNetAmount }
                    } else entry.vendorPayoutAmount
                    val adminNet = entry.platformFeeAmount.takeIf { it > 0.0 }
                        ?: (entry.grossAmount - partnerNet).coerceAtLeast(0.0)
                    recordSplitPayoutRecordsForOrder(
                        orderId = entry.orderId,
                        grossAmount = entry.grossAmount,
                        adminSplit = adminNet,
                        partnerId = entry.partnerId,
                        partnerName = entry.partnerName,
                        partnerSplit = partnerNet,
                        triggerSource = "cron",
                        partnerSplits = resolvedSplits
                    )
                    if (ord != null) {
                        creditPendingPartnerSharesForOrder(orderId = ord.orderId, portalRef = ord.paymentReference, orderFallback = ord)
                    }
                    recordEscrowAuditLog(
                        orderId = entry.orderId,
                        actorRole = "CRON",
                        actorId = "1hr_auto_release",
                        action = "ESCROW_AUTO_RELEASED_1HR_EXPIRY",
                        summary = "1-hour Escrow timer expired — auto-released ₦${entry.grossAmount.toInt()} (${ord?.paymentMethod?.title ?: entry.paymentMode}) across ${resolvedSplits.size.coerceAtLeast(1)} settlement split(s)."
                    )
                    val releasedEntry = entry.copy(
                        status = EscrowStatus.RELEASED,
                        cashlessState = CashlessEscrowState.RELEASED,
                        releasedAt = nowMillis,
                        note = "Auto-released & split-settled to Shoppapp & partner accounts after 1-hour Escrow window expired",
                        partnerSplits = resolvedSplits
                    )
                    releasedEntriesForCloud.add(releasedEntry)
                    releasedEntry
                } else entry
            }
            _escrowLedger.value = nextLedger
            persistEscrowLedger(nextLedger)
            val updatedWallet = _userWallet.value.copy(
                lockedEscrowNaira = nextLedger.filter {
                    it.status == EscrowStatus.HELD || it.status == EscrowStatus.DELIVERY_CONFIRMED
                }.sumOf { it.grossAmount },
                updatedAt = nowMillis
            )
            _userWallet.value = updatedWallet
            persistUserWallet(updatedWallet)
            releasedEntriesForCloud.forEach { rel ->
                val ord = ordersById[rel.orderId]
                if (ord != null && ord.status != OrderStatus.CANCELLED) {
                    val targetSt = if (ord.status == OrderStatus.DELIVERED) OrderStatus.DELIVERED else ord.status
                    repository.updateOrderStatus(
                        rel.orderId,
                        targetSt,
                        "1-Hour Escrow auto-released & split-settled to Shoppapp & Partner accounts"
                    )
                }
            }
        }
        if (!repository.supabaseSync.isPlaceholderConfig() && isOnline.value && releasedEntriesForCloud.isNotEmpty()) {
            releasedEntriesForCloud.forEach { rel ->
                repository.supabaseSync.upsertEscrowEntryToCloud(rel)
            }
            repository.supabaseSync.syncWalletStateToCloud(_userWallet.value, null)
            val sbCfg = repository.supabaseSync.getConfig()
            val profile = _storeProfile.value
            paystackGateway.processEscrowRelease(
                supabaseUrl = sbCfg.url,
                supabaseAnonKey = sbCfg.anonKey,
                overrideEdgeBaseUrl = profile.paystackEdgeFunctionBaseUrl,
                action = "cron_auto_release",
                actorId = "android_cron_sync"
            )
        }
    }

    // =========================================================================
    // 100% CASHLESS JUMIAPAY ESCROW, DOORSTEP QR/ACCOUNT, OTP HANDOVER & SPLITS
    // =========================================================================

    private fun loadPartnerSubaccountRules(): List<PartnerSubaccountRule> {
        val raw = adminPrefs.getString("partner_subaccount_rules_json", null)
        if (!raw.isNullOrBlank()) {
            val list = runCatching {
                val arr = JSONArray(raw)
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val pid = o.optString("partnerId").trim()
                    if (pid.isBlank()) return@mapNotNull null
                    PartnerSubaccountRule(
                        partnerId = pid,
                        businessName = o.optString("businessName", pid),
                        subaccountCode = o.optString("subaccountCode", ""),
                        recipientCode = o.optString("recipientCode", ""),
                        bankName = o.optString("bankName", ""),
                        bankCode = o.optString("bankCode", ""),
                        accountNumber = o.optString("accountNumber", ""),
                        splitType = o.optString("splitType", "percentage"),
                        splitValue = o.optDouble("splitValue", 85.0),
                        adminFeePercent = o.optDouble("adminFeePercent", 15.0),
                        isActive = o.optBoolean("isActive", true),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                }
            }.getOrDefault(emptyList())
            if (list.isNotEmpty()) return list
        }
        return _partnerOrganizations.value.map { org ->
            PartnerSubaccountRule(
                partnerId = org.id,
                businessName = org.businessName,
                subaccountCode = org.paystackSubaccountCode,
                recipientCode = org.paystackRecipientCode,
                bankName = org.paystackAccountName,
                bankCode = org.paystackBankCode,
                accountNumber = org.paystackAccountNumber,
                splitType = "percentage",
                splitValue = (100.0 - org.stipulatedCommissionPercent).coerceIn(5.0, 95.0),
                adminFeePercent = org.stipulatedCommissionPercent.coerceIn(0.0, 95.0),
                isActive = org.status == PartnerAgreementStatus.FINALIZED
            )
        }
    }

    private fun persistPartnerSubaccountRules(list: List<PartnerSubaccountRule>) {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(JSONObject().apply {
                put("partnerId", r.partnerId)
                put("businessName", r.businessName)
                put("subaccountCode", r.subaccountCode)
                put("recipientCode", r.recipientCode)
                put("bankName", r.bankName)
                put("bankCode", r.bankCode)
                put("accountNumber", r.accountNumber)
                put("splitType", r.splitType)
                put("splitValue", r.splitValue)
                put("adminFeePercent", r.adminFeePercent)
                put("isActive", r.isActive)
                put("updatedAt", r.updatedAt)
            })
        }
        adminPrefs.edit().putString("partner_subaccount_rules_json", arr.toString()).apply()
    }

    private val _partnerSubaccountRules = MutableStateFlow(loadPartnerSubaccountRules())
    val partnerSubaccountRules: StateFlow<List<PartnerSubaccountRule>> = _partnerSubaccountRules.asStateFlow()

    private fun loadEscrowPayouts(): List<EscrowPayoutRecord> {
        val raw = adminPrefs.getString("escrow_payouts_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val key = o.optString("payoutKey").trim()
                if (key.isBlank()) return@mapNotNull null
                EscrowPayoutRecord(
                    id = o.optString("id"),
                    payoutKey = key,
                    orderId = o.optString("orderId"),
                    recipientType = o.optString("recipientType", "ADMIN"),
                    partnerId = o.optString("partnerId", ""),
                    partnerName = o.optString("partnerName", ""),
                    recipientCode = o.optString("recipientCode", ""),
                    subaccountCode = o.optString("subaccountCode", ""),
                    amountNaira = o.optDouble("amountNaira", 0.0),
                    paystackTransferRef = o.optString("paystackTransferRef", ""),
                    status = o.optString("status", "success"),
                    triggerSource = o.optString("triggerSource", "cron"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun persistEscrowPayouts(list: List<EscrowPayoutRecord>) {
        val arr = JSONArray()
        list.take(300).forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("payoutKey", p.payoutKey)
                put("orderId", p.orderId)
                put("recipientType", p.recipientType)
                put("partnerId", p.partnerId)
                put("partnerName", p.partnerName)
                put("recipientCode", p.recipientCode)
                put("subaccountCode", p.subaccountCode)
                put("amountNaira", p.amountNaira)
                put("paystackTransferRef", p.paystackTransferRef)
                put("status", p.status)
                put("triggerSource", p.triggerSource)
                put("createdAt", p.createdAt)
            })
        }
        adminPrefs.edit().putString("escrow_payouts_json", arr.toString()).apply()
    }

    private val _escrowPayouts = MutableStateFlow(loadEscrowPayouts())
    val escrowPayouts: StateFlow<List<EscrowPayoutRecord>> = _escrowPayouts.asStateFlow()

    private fun loadEscrowAuditLogs(): List<EscrowAuditLogEntry> {
        val raw = adminPrefs.getString("escrow_audit_logs_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                EscrowAuditLogEntry(
                    id = o.optString("id"),
                    orderId = o.optString("orderId"),
                    actorRole = o.optString("actorRole", "SYSTEM"),
                    actorId = o.optString("actorId", ""),
                    action = o.optString("action", ""),
                    summary = o.optString("summary", ""),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun persistEscrowAuditLogs(list: List<EscrowAuditLogEntry>) {
        val arr = JSONArray()
        list.take(250).forEach { a ->
            arr.put(JSONObject().apply {
                put("id", a.id)
                put("orderId", a.orderId)
                put("actorRole", a.actorRole)
                put("actorId", a.actorId)
                put("action", a.action)
                put("summary", a.summary)
                put("createdAt", a.createdAt)
            })
        }
        adminPrefs.edit().putString("escrow_audit_logs_json", arr.toString()).apply()
    }

    private val _escrowAuditLogs = MutableStateFlow(loadEscrowAuditLogs())
    val escrowAuditLogs: StateFlow<List<EscrowAuditLogEntry>> = _escrowAuditLogs.asStateFlow()

    private fun recordEscrowAuditLog(
        orderId: String,
        actorRole: String,
        actorId: String,
        action: String,
        summary: String
    ) {
        val entry = EscrowAuditLogEntry(
            orderId = orderId,
            actorRole = actorRole,
            actorId = actorId,
            action = action,
            summary = summary,
            createdAt = System.currentTimeMillis()
        )
        val next = listOf(entry) + _escrowAuditLogs.value
        _escrowAuditLogs.value = next
        persistEscrowAuditLogs(next)
    }

    private fun recordSplitPayoutRecordsForOrder(
        orderId: String,
        grossAmount: Double,
        adminSplit: Double,
        partnerId: String,
        partnerName: String,
        partnerSplit: Double,
        triggerSource: String,
        partnerSplits: List<PartnerOrderSplit> = emptyList()
    ) {
        val now = System.currentTimeMillis()
        val existingKeys = _escrowPayouts.value.map { it.payoutKey }.toHashSet()
        val added = mutableListOf<EscrowPayoutRecord>()

        val effectivePartnerSplits = when {
            partnerSplits.isNotEmpty() -> partnerSplits.filter { it.partnerId.isNotBlank() && it.partnerNetAmount > 0.0 }
            partnerId.isNotBlank() && partnerSplit > 0.0 -> listOf(
                PartnerOrderSplit(
                    partnerId = partnerId,
                    partnerName = partnerName,
                    partnerNetAmount = partnerSplit
                )
            )
            else -> emptyList()
        }

        val resolvedAdminSplit = if (adminSplit > 0.0) {
            adminSplit
        } else {
            (grossAmount - effectivePartnerSplits.sumOf { it.partnerNetAmount }).coerceAtLeast(0.0)
        }

        val adminKey = "$orderId::ADMIN"
        if (adminKey !in existingKeys) {
            added.add(
                EscrowPayoutRecord(
                    id = "PAY-ADM-$orderId",
                    payoutKey = adminKey,
                    orderId = orderId,
                    recipientType = "ADMIN",
                    amountNaira = resolvedAdminSplit.coerceAtLeast(0.0),
                    paystackTransferRef = "ADM-SPLIT-$orderId",
                    status = "success",
                    triggerSource = triggerSource,
                    createdAt = now
                )
            )
        }

        effectivePartnerSplits.forEach { split ->
            val pId = split.partnerId.trim()
            val pKey = "$orderId::PARTNER::$pId"
            if (pId.isNotBlank() && split.partnerNetAmount > 0.0 && pKey !in existingKeys) {
                val rule = _partnerSubaccountRules.value.find { it.partnerId == pId }
                val org = _partnerOrganizations.value.find { it.id == pId }
                added.add(
                    EscrowPayoutRecord(
                        id = "PAY-PTR-$orderId-$pId",
                        payoutKey = pKey,
                        orderId = orderId,
                        recipientType = "PARTNER",
                        partnerId = pId,
                        partnerName = split.partnerName.ifBlank { org?.businessName.orEmpty() },
                        recipientCode = rule?.recipientCode?.ifBlank { org?.paystackRecipientCode.orEmpty() }.orEmpty(),
                        subaccountCode = rule?.subaccountCode?.ifBlank { org?.paystackSubaccountCode.orEmpty() }.orEmpty(),
                        amountNaira = split.partnerNetAmount.coerceAtLeast(0.0),
                        paystackTransferRef = "PTR-$orderId-${pId.takeLast(4)}",
                        status = "success",
                        triggerSource = triggerSource,
                        createdAt = now
                    )
                )
            }
        }

        if (added.isNotEmpty()) {
            val next = added + _escrowPayouts.value
            _escrowPayouts.value = next
            persistEscrowPayouts(next)
            viewModelScope.launch {
                if (!repository.supabaseSync.isPlaceholderConfig() && isOnline.value) {
                    repository.supabaseSync.upsertEscrowPayoutsToCloud(added)
                }
            }
        }
    }

    fun getPayOnArrivalEligibilityConfig(): PayOnArrivalEligibilityConfig {
        val p = _storeProfile.value
        val zones = p.payOnArrivalEligibleZones.split(",").map { it.trim() }.filter { it.isNotBlank() }
        return PayOnArrivalEligibilityConfig(
            minNaira = p.payOnArrivalMinNaira.coerceAtLeast(0.0),
            maxNaira = p.payOnArrivalMaxNaira.coerceAtLeast(p.payOnArrivalMinNaira),
            eligibleZones = zones.ifEmpty { PayOnArrivalEligibilityConfig().eligibleZones }
        )
    }

    private fun findMatchingDeliveryZone(zoneOrAddress: String): DeliveryZoneOption? {
        val cleanLabel = zoneOrAddress.trim()
        if (cleanLabel.isBlank()) return null
        return _deliveryZones.value.firstOrNull { z ->
            cleanLabel.equals(z.zoneName, ignoreCase = true) ||
                cleanLabel.startsWith(z.zoneName, ignoreCase = true) ||
                cleanLabel.equals(z.id, ignoreCase = true) ||
                (cleanLabel.contains("Lagos Mainland", ignoreCase = true) && z.id == "zone_lagos_mainland") ||
                (cleanLabel.contains("South-West Express", ignoreCase = true) && z.id == "zone_southwest") ||
                (cleanLabel.contains("Southwest Express", ignoreCase = true) && z.id == "zone_southwest")
        }
    }

    /**
     * States/zones NOT covered for Pay on Arrival are ALSO NOT eligible for Doorstep Delivery.
     * Those zones may only use Pickup Station Delivery, Express Same-Day Delivery, and VIP Special Package.
     */
    fun isDoorstepDeliveryEligibleForZone(zoneOrAddress: String): Boolean {
        val cleanLabel = zoneOrAddress.trim()
        if (cleanLabel.isBlank()) return true
        val matchedZone = findMatchingDeliveryZone(cleanLabel)
        if (matchedZone != null) {
            return matchedZone.isPayOnArrivalCovered
        }
        val config = getPayOnArrivalEligibilityConfig()
        if (config.eligibleZones.isEmpty()) return true
        return config.eligibleZones.any { token ->
            PayOnArrivalEligibilityConfig.matchesZoneOrAddress(cleanLabel, token)
        }
    }

    fun checkPayOnArrivalEligibility(totalNaira: Double, zoneOrAddress: String): Pair<Boolean, String> {
        val cleanLabel = zoneOrAddress.trim()
        val config = getPayOnArrivalEligibilityConfig()
        val matchedZone = findMatchingDeliveryZone(cleanLabel)
        if (matchedZone != null) {
            if (!matchedZone.isPayOnArrivalCovered) {
                return false to "Delivery zone '${matchedZone.zoneName}' is outside Pay-on-Arrival coverage (Doorstep Delivery unavailable; Pickup Station, Express Same-Day & VIP Special Package only). Use Pay Now Online."
            }
            return config.evaluateAmountOnly(totalNaira)
        }
        return config.evaluate(totalNaira, cleanLabel)
    }

    private fun generateRandom4DigitOtp(): String {
        val code = 1000 + java.security.SecureRandom().nextInt(9000)
        return code.toString()
    }

    fun startCashlessPaystackOrder(
        customerName: String,
        customerEmail: String,
        customerPhone: String,
        deliveryAddress: String,
        deliveryZoneLabel: String,
        cashlessMode: CashlessPaymentMode,
        deliveryConditionTitle: String,
        deliveryFeeAmount: Double,
        vatAmount: Double = 0.0,
        customBargainTotal: Double? = null,
        appliedCouponCode: String = "",
        couponDiscountAmount: Double = 0.0,
        loyaltyPointsRedeemed: Int = 0,
        loyaltyDiscountAmount: Double = 0.0,
        specialLoyaltyOfferClaimed: Boolean = false,
        specialLoyaltyPriorOrderIds: List<String> = emptyList(),
        useWalletBalance: Boolean = false,
        walletAppliedNaira: Double = 0.0,
        expectedPaymentGroup: CheckoutPaymentGroup? = null,
        arrivalChannel: ArrivalPaymentChannel? = null,
        onResult: (Boolean, Order?, com.example.data.remote.PaystackOneTimeAccountResult?, String) -> Unit
    ) {
        viewModelScope.launch {
            if (expectedPaymentGroup != null && !cashlessMode.isAllowedForGroup(expectedPaymentGroup)) {
                onResult(
                    false,
                    null,
                    null,
                    "${cashlessMode.title} is restricted under ${expectedPaymentGroup.title}. Please choose an eligible payment option."
                )
                return@launch
            }
            if (deliveryConditionTitle.isBlank()) {
                onResult(
                    false,
                    null,
                    null,
                    "Skipped Step: Select and confirm your Order & Delivery Condition before submitting payment."
                )
                return@launch
            }
            if (customerName.isBlank() || customerPhone.isBlank() || deliveryAddress.isBlank()) {
                onResult(
                    false,
                    null,
                    null,
                    "Skipped Step: Enter your Name, Phone Number, and Delivery Address before submitting your order or payment."
                )
                return@launch
            }
            val items = reloadPersistedCartIfEmpty()
            if (items.isEmpty()) {
                onResult(false, null, null, "Your cart is empty.")
                return@launch
            }
            val subtotal = items.sumOf { it.unitPrice * it.quantity }
            val safeCoupon = couponDiscountAmount.coerceIn(0.0, subtotal)
            val safeLoyalty = loyaltyDiscountAmount.coerceIn(0.0, (subtotal - safeCoupon).coerceAtLeast(0.0))
            val safeVat = vatAmount.coerceAtLeast(0.0)
            val expectedTotal = customBargainTotal ?: ((subtotal - safeCoupon - safeLoyalty).coerceAtLeast(0.0) + deliveryFeeAmount.coerceAtLeast(0.0) + safeVat)

            val zoneCheckTarget = deliveryZoneLabel.ifBlank { deliveryAddress }
            val isStandardDoorstepSelected = deliveryConditionTitle.contains("Standard Doorstep", ignoreCase = true) ||
                deliveryConditionTitle.contains("Doorstep Delivery", ignoreCase = true)
            if (isStandardDoorstepSelected &&
                !deliveryConditionTitle.contains("Pickup Station", ignoreCase = true) &&
                !deliveryConditionTitle.contains("Express Same-Day", ignoreCase = true) &&
                !deliveryConditionTitle.contains("VIP Special Package", ignoreCase = true) &&
                !isDoorstepDeliveryEligibleForZone(zoneCheckTarget)
            ) {
                onResult(
                    false,
                    null,
                    null,
                    "Doorstep Delivery is not eligible for '$zoneCheckTarget' (outside Pay-on-Arrival coverage). Please select Pickup Station Delivery, Express Same-Day Delivery, or VIP Special Package."
                )
                return@launch
            }

            if (cashlessMode.isDoorstep) {
                val (eligible, reason) = checkPayOnArrivalEligibility(expectedTotal, zoneCheckTarget)
                if (!eligible) {
                    onResult(false, null, null, reason)
                    return@launch
                }
            }

            val mappedPaymentMethod = when (cashlessMode) {
                CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT -> PaymentMethod.PAYSTACK
                CashlessPaymentMode.ONLINE_CARD_USSD -> PaymentMethod.SAVED_CARD
                CashlessPaymentMode.SAVED_CARD -> PaymentMethod.SAVED_CARD
                CashlessPaymentMode.WALLET -> PaymentMethod.WALLET
                CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT,
                CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK -> PaymentMethod.CASH_ON_DELIVERY
            }

            val profileSnapshot = _storeProfile.value
            val ref = paystackGateway.generatePaystackReference("CSH")
            val isPaymentOnArrival = cashlessMode.isDoorstep || expectedPaymentGroup == CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL
            val resolvedPaymentGroup = if (isPaymentOnArrival) CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL else CheckoutPaymentGroup.PAY_NOW_ONLINE
            val resolvedDeliveryChannel = arrivalChannel?.name ?: when {
                deliveryConditionTitle.contains("Pickup Station", ignoreCase = true) -> ArrivalPaymentChannel.PICKUP_STATION.name
                deliveryConditionTitle.contains("Doorstep", ignoreCase = true) -> ArrivalPaymentChannel.DOORSTEP_DELIVERY.name
                deliveryConditionTitle.contains("Express", ignoreCase = true) -> "EXPRESS_SAME_DAY"
                deliveryConditionTitle.contains("VIP", ignoreCase = true) -> "VIP_SPECIAL_PACKAGE"
                else -> ArrivalPaymentChannel.DOORSTEP_DELIVERY.name
            }
            val effectiveWalletAmt = if (!isPaymentOnArrival && (useWalletBalance || cashlessMode == CashlessPaymentMode.WALLET)) {
                walletAppliedNaira.takeIf { it > 0.0 }?.coerceIn(0.0, minOf(_userWallet.value.balanceNaira, expectedTotal))
                    ?: minOf(_userWallet.value.balanceNaira, expectedTotal)
            } else 0.0
            val walletCoversFull = effectiveWalletAmt >= expectedTotal - 0.5 && expectedTotal > 0.0

            val acctDisplayLabel = when {
                walletCoversFull -> "Shoppapp In-App Wallet"
                else -> cashlessMode.title
            }

            placeOrder(
                customerName = customerName,
                customerEmail = customerEmail,
                customerPhone = customerPhone,
                deliveryAddress = deliveryAddress,
                paymentMethod = if (walletCoversFull) PaymentMethod.WALLET else mappedPaymentMethod,
                paymentAccountOrTerminal = acctDisplayLabel,
                paymentReference = ref,
                senderName = customerName,
                deliveryConditionTitle = deliveryConditionTitle,
                deliveryFeeAmount = deliveryFeeAmount,
                vatAmount = safeVat,
                receiptImageUrl = "",
                customBargainTotal = customBargainTotal,
                appliedCouponCode = appliedCouponCode,
                couponDiscountAmount = couponDiscountAmount,
                loyaltyPointsRedeemed = loyaltyPointsRedeemed,
                loyaltyDiscountAmount = loyaltyDiscountAmount,
                specialLoyaltyOfferClaimed = specialLoyaltyOfferClaimed,
                specialLoyaltyPriorOrderIds = specialLoyaltyPriorOrderIds,
                isCreditAlertReceived = walletCoversFull,
                creditVerificationStatus = if (walletCoversFull) CreditVerificationStatus.CONFIRMED_CREDITED else CreditVerificationStatus.PENDING_CREDIT,
                walletAmountUsed = effectiveWalletAmt,
                onSuccess = { createdOrder ->
                    if (walletCoversFull) {
                        val otpPlain = generateRandom4DigitOtp()
                        val otpHash = sha256Hex("${createdOrder.orderId}::$otpPlain")
                        setOrderEscrowMeta(
                            createdOrder.orderId,
                            (_orderEscrowMetaMap.value[createdOrder.orderId] ?: OrderEscrowMeta()).copy(
                                escrowStatus = EscrowStatus.HELD,
                                escrowAmount = createdOrder.totalAmount,
                                cashlessState = CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY,
                                cashlessPaymentMode = CashlessPaymentMode.WALLET,
                                deliveryOtpHash = otpHash,
                                customerDeliveryOtpPlain = otpPlain,
                                chosenPaymentGroup = CheckoutPaymentGroup.PAY_NOW_ONLINE.name,
                                chosenDeliveryChannel = resolvedDeliveryChannel,
                                arrivalPaymentActivated = false,
                                arrivalSavedCardUnlocked = false
                            )
                        )
                        recordEscrowAuditLog(
                            orderId = createdOrder.orderId,
                            actorRole = "CUSTOMER",
                            actorId = createdOrder.customerId,
                            action = "WALLET_LOCKED_IN_ESCROW_OTP_ISSUED",
                            summary = "Wallet settled ₦${createdOrder.totalAmount.toInt()}; 4-digit delivery OTP issued."
                        )
                        val enriched = allOrders.value.find { it.orderId == createdOrder.orderId } ?: createdOrder.copy(
                            cashlessState = CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY,
                            customerDeliveryOtpPlain = otpPlain,
                            deliveryOtpHash = otpHash
                        )
                        buildComprehensiveOrderSubmittedPush(
                            order = enriched,
                            paymentProcessCode = CashlessPaymentMode.WALLET.name,
                            isConfirmedPaid = true,
                            deliveryConditionOverride = deliveryConditionTitle
                        )
                        onResult(true, enriched, null, "Payment Confirmed — Locked in Escrow! Your 4-Digit Delivery OTP is $otpPlain.")
                        return@placeOrder
                    }

                    if (cashlessMode.isDoorstep) {
                        val prevMeta = _orderEscrowMetaMap.value[createdOrder.orderId] ?: OrderEscrowMeta()
                        setOrderEscrowMeta(
                            createdOrder.orderId,
                            prevMeta.copy(
                                cashlessState = CashlessEscrowState.UNPAID,
                                cashlessPaymentMode = cashlessMode,
                                escrowStatus = EscrowStatus.NONE,
                                chosenPaymentGroup = resolvedPaymentGroup.name,
                                chosenDeliveryChannel = resolvedDeliveryChannel,
                                arrivalPaymentActivated = false,
                                arrivalSavedCardUnlocked = false,
                                arrivalActivationBatchCount = 0
                            )
                        )
                        recordEscrowAuditLog(
                            orderId = createdOrder.orderId,
                            actorRole = "CUSTOMER",
                            actorId = createdOrder.customerId,
                            action = "PAY_ON_ARRIVAL_ORDER_PLACED",
                            summary = "Order-only submission via $resolvedDeliveryChannel (${cashlessMode.title}) for ₦${createdOrder.totalAmount.toInt()} — Saved Card locked until Order ID arrival activation."
                        )
                        val updatedOrd = allOrders.value.find { it.orderId == createdOrder.orderId }
                            ?: enrichOrderWithCreditState(createdOrder)
                        buildComprehensiveOrderSubmittedPush(
                            order = updatedOrd,
                            paymentProcessCode = cashlessMode.name,
                            isConfirmedPaid = false,
                            deliveryConditionOverride = deliveryConditionTitle
                        )
                        val channelDisplay = if (resolvedDeliveryChannel == ArrivalPaymentChannel.PICKUP_STATION.name) {
                            "Pickup Station"
                        } else {
                            "Doorstep Delivery"
                        }
                        onResult(
                            true,
                            updatedOrd,
                            null,
                            "Order ${createdOrder.orderId} submitted (no payment charged yet). Staff or Rider will enter Order ID ${createdOrder.orderId} on $channelDisplay arrival to generate your Paystack 1-Time Account, QR/SMS Link & unlock Saved Card."
                        )
                        return@placeOrder
                    }

                    // Uniform Paystack Mode A: Call create-paystack-payment for 30-min Virtual Account or Hosted Portal Redirect URL
                    viewModelScope.launch {
                        val sbCfg = repository.supabaseSync.getConfig()
                        val profile = _storeProfile.value
                        val remainder = (createdOrder.totalAmount - effectiveWalletAmt).coerceAtLeast(1.0)
                        val rule = _partnerSubaccountRules.value.find { it.partnerId == createdOrder.partnerId }
                        val orderSplits = createdOrder.partnerSplits
                        val splitPartnerNaira = if (orderSplits.isNotEmpty()) {
                            orderSplits.sumOf { it.partnerNetAmount }
                        } else {
                            createdOrder.partnerNetPayout.coerceAtLeast(0.0)
                        }
                        val psResult = paystackGateway.createCashlessPaystackPayment(
                            supabaseUrl = sbCfg.url,
                            supabaseAnonKey = sbCfg.anonKey,
                            overrideEdgeBaseUrl = profile.paystackEdgeFunctionBaseUrl,
                            orderId = createdOrder.orderId,
                            customerId = createdOrder.customerId,
                            customerName = createdOrder.customerName,
                            customerPhone = createdOrder.customerPhone,
                            customerEmail = createdOrder.customerEmail,
                            paymentMode = cashlessMode,
                            amountNaira = remainder,
                            deliveryZone = deliveryZoneLabel,
                            partnerId = createdOrder.partnerId,
                            partnerName = createdOrder.partnerName,
                            subaccountCode = rule?.subaccountCode.orEmpty(),
                            partnerSplitNaira = splitPartnerNaira,
                            partnerSplits = orderSplits,
                            referenceOverride = ref,
                            callbackUrl = profile.paystackCallbackUrl
                        )
                        val prevMeta = _orderEscrowMetaMap.value[createdOrder.orderId] ?: OrderEscrowMeta()
                        val acctExp = psResult.expiresAtMs.takeIf { it > 0L } ?: (System.currentTimeMillis() + ONE_TIME_VIRTUAL_ACCOUNT_MS)
                        setOrderEscrowMeta(
                            createdOrder.orderId,
                            prevMeta.copy(
                                cashlessState = CashlessEscrowState.UNPAID,
                                cashlessPaymentMode = cashlessMode,
                                virtualAccountNumber = psResult.accountNumber,
                                virtualBankName = psResult.bankName,
                                virtualAccountName = psResult.accountName,
                                virtualAccountExpiresAtMs = acctExp,
                                doorstepQrPayload = psResult.doorstepQrPayload,
                                doorstepPaymentUrl = psResult.authorizationUrl,
                                partnerSplits = orderSplits,
                                chosenPaymentGroup = CheckoutPaymentGroup.PAY_NOW_ONLINE.name,
                                chosenDeliveryChannel = resolvedDeliveryChannel,
                                arrivalPaymentActivated = false,
                                arrivalSavedCardUnlocked = false
                            )
                        )
                        if (psResult.accountNumber.isNotBlank()) {
                            _checkoutOneTimeAccount.value = psResult
                            val cleanAcct = com.example.util.MerchantAppLauncher.sanitizeAccountNumberForClipboard(psResult.accountNumber)
                            if (cleanAcct.isNotBlank()) {
                                val appCtx = getApplication<Application>()
                                val plainAmt = String.format(Locale.US, "%.2f", remainder)
                                val formattedAmt = "₦${String.format(Locale.US, "%,.0f", remainder)}"
                                com.example.util.MerchantAppLauncher.copyAccountToClipboard(appCtx, cleanAcct, plainAmt)
                                com.example.util.MerchantPaymentOverlayManager.startOverlaySession(
                                    overlay = com.example.util.ActiveMerchantPaymentOverlay(
                                        merchantTitle = psResult.bankName.ifBlank { "Paystack-Titan" },
                                        packageName = null,
                                        accountNumber = cleanAcct,
                                        accountName = psResult.accountName.ifBlank { profile.storeName },
                                        storeName = profile.storeName.ifBlank { "Shoppapp" },
                                        payableAmount = remainder,
                                        formattedAmount = formattedAmt,
                                        plainAmount = plainAmt
                                    ),
                                    requestAutoPip = false
                                )
                                com.example.util.ShopNotificationHelper.notifyActiveMerchantPaymentDetails(
                                    context = appCtx,
                                    merchantTitle = psResult.bankName.ifBlank { "Paystack-Titan" },
                                    accountNumber = cleanAcct,
                                    accountName = psResult.accountName.ifBlank { profile.storeName },
                                    formattedAmount = formattedAmt,
                                    plainAmount = plainAmt
                                )
                            }
                        }
                        if (psResult.authorizationUrl.isNotBlank()) {
                            _paystackCheckoutState.value = com.example.data.remote.PaystackCheckoutUiState(
                                isLoading = false,
                                orderId = createdOrder.orderId,
                                reference = psResult.reference,
                                authorizationUrl = psResult.authorizationUrl,
                                statusMessage = "Complete Card / USSD payment via Paystack."
                            )
                        } else if (!psResult.success && !repository.supabaseSync.isPlaceholderConfig() && isOnline.value) {
                            val msgLower = psResult.message.lowercase(Locale.US)
                            val looksLikeNet = msgLower.contains("timeout") || msgLower.contains("failed to connect") ||
                                msgLower.contains("unable to resolve") || msgLower.contains("network")
                            if (looksLikeNet) {
                                markCheckoutPaymentFailedForNetworkOrDecline(
                                    orderId = createdOrder.orderId,
                                    reason = psResult.message,
                                    isNetworkDisruption = true,
                                    reference = psResult.reference,
                                    channel = cashlessMode.title
                                )
                            } else {
                                markCheckoutPaymentInconclusive(
                                    orderId = createdOrder.orderId,
                                    reason = psResult.message,
                                    reference = psResult.reference,
                                    channel = cashlessMode.title
                                )
                            }
                        }
                        recordEscrowAuditLog(
                            orderId = createdOrder.orderId,
                            actorRole = "SYSTEM",
                            actorId = "checkout",
                            action = "PAYMENT_CHANNEL_INITIALIZED",
                            summary = "${cashlessMode.title} initialized (Ref: ${psResult.reference}, VirtualAcct: ${psResult.accountNumber.ifBlank { "CheckoutURL" }})."
                        )
                        val updatedOrd = allOrders.value.find { it.orderId == createdOrder.orderId }
                            ?: enrichOrderWithCreditState(createdOrder)
                        buildComprehensiveOrderSubmittedPush(
                            order = updatedOrd,
                            paymentProcessCode = cashlessMode.name,
                            isConfirmedPaid = false,
                            virtualAccountNumber = psResult.accountNumber,
                            virtualBankName = psResult.bankName,
                            virtualAccountName = psResult.accountName,
                            deliveryConditionOverride = deliveryConditionTitle
                        )
                        onResult(psResult.success, updatedOrd, psResult, psResult.message)
                    }
                },
                onFailure = { err -> onResult(false, null, null, err) }
            )
        }
    }

    /**
     * Completes payment for an already-submitted order whose initial payment attempt was
     * interrupted/failed/cancelled, sending ONLY the checkout total without duplicating the order,
     * and merges the 2nd payment completion back into the initial order record.
     */
    fun resumePaymentForSubmittedOrder(
        orderId: String,
        cashlessMode: CashlessPaymentMode,
        customerName: String = "",
        customerPhone: String = "",
        deliveryAddress: String = "",
        deliveryZoneLabel: String = "",
        useWalletBalance: Boolean = false,
        expectedPaymentGroup: CheckoutPaymentGroup? = null,
        onResult: (Boolean, Order?, com.example.data.remote.PaystackOneTimeAccountResult?, String) -> Unit
    ) {
        viewModelScope.launch {
            if (expectedPaymentGroup != null && !cashlessMode.isAllowedForGroup(expectedPaymentGroup)) {
                onResult(
                    false,
                    null,
                    null,
                    "${cashlessMode.title} is restricted under ${expectedPaymentGroup.title}. Please choose an eligible payment option."
                )
                return@launch
            }
            val existingOrder = allOrders.value.find { it.orderId == orderId }
            if (existingOrder == null) {
                onResult(false, null, null, "Submitted order $orderId could not be found.")
                return@launch
            }
            if (existingOrder.isCreditAlertConfirmed && existingOrder.creditVerificationStatus == CreditVerificationStatus.CONFIRMED_CREDITED) {
                onResult(true, existingOrder, null, "Order ${existingOrder.orderId} is already paid & confirmed!")
                return@launch
            }

            val existingTotal = existingOrder.totalAmount.coerceAtLeast(0.0)
            val alreadyAppliedWallet = existingOrder.walletAmountUsed.coerceIn(0.0, existingTotal)
            val outstandingBeforeNewWallet = (existingTotal - alreadyAppliedWallet).coerceAtLeast(0.0)

            if (cashlessMode.isDoorstep) {
                val (eligible, reason) = checkPayOnArrivalEligibility(
                    outstandingBeforeNewWallet,
                    deliveryZoneLabel.ifBlank { deliveryAddress.ifBlank { existingOrder.deliveryAddress } }
                )
                if (!eligible) {
                    onResult(false, existingOrder, null, reason)
                    return@launch
                }
            }

            val isPaymentOnArrival = cashlessMode.isDoorstep || expectedPaymentGroup == CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL
            val newAdditionalWallet = if (!isPaymentOnArrival && (useWalletBalance || cashlessMode == CashlessPaymentMode.WALLET)) {
                minOf(_userWallet.value.balanceNaira, outstandingBeforeNewWallet).coerceAtLeast(0.0)
            } else 0.0
            val remainderToCharge = (outstandingBeforeNewWallet - newAdditionalWallet).coerceAtLeast(0.0)
            val walletCoversRemaining = remainderToCharge <= 0.5 && outstandingBeforeNewWallet > 0.0

            if (newAdditionalWallet > 0.0) {
                debitWalletForOrderInternal(
                    customerId = existingOrder.customerId,
                    customerEmail = existingOrder.customerEmail,
                    customerPhone = existingOrder.customerPhone,
                    orderId = existingOrder.orderId,
                    amountNaira = newAdditionalWallet
                )
            }

            val mergedWalletTotal = (alreadyAppliedWallet + newAdditionalWallet).coerceIn(0.0, existingTotal)
            val mappedMethod = when {
                walletCoversRemaining -> PaymentMethod.WALLET
                cashlessMode == CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT -> PaymentMethod.PAYSTACK
                cashlessMode == CashlessPaymentMode.ONLINE_CARD_USSD -> PaymentMethod.SAVED_CARD
                cashlessMode == CashlessPaymentMode.SAVED_CARD -> PaymentMethod.SAVED_CARD
                cashlessMode == CashlessPaymentMode.WALLET -> PaymentMethod.WALLET
                else -> PaymentMethod.CASH_ON_DELIVERY
            }
            val newRef = paystackGateway.generatePaystackReference("MRG")
            val mergedNote = "Payment channel switched & merged on ${existingOrder.orderId}: ${cashlessMode.title} (Ref: $newRef, Amount: ₦${outstandingBeforeNewWallet.toInt()})"
            val mergedOrder = existingOrder.copy(
                customerName = customerName.trim().ifBlank { existingOrder.customerName },
                customerPhone = customerPhone.trim().ifBlank { existingOrder.customerPhone },
                deliveryAddress = existingOrder.deliveryAddress.ifBlank { deliveryAddress.trim() },
                paymentMethod = mappedMethod,
                paymentAccount = if (walletCoversRemaining) "Shoppapp In-App Wallet (Merged)" else "${cashlessMode.title} (Merged)",
                paymentReference = newRef,
                walletAmountUsed = mergedWalletTotal,
                creditVerificationStatus = if (walletCoversRemaining) CreditVerificationStatus.CONFIRMED_CREDITED else CreditVerificationStatus.PENDING_CREDIT,
                isCreditAlertConfirmed = walletCoversRemaining,
                verificationNote = mergedNote
            )
            repository.updateOrderDetailsInDbAndCloud(mergedOrder)

            recordEscrowAuditLog(
                orderId = mergedOrder.orderId,
                actorRole = "CUSTOMER",
                actorId = mergedOrder.customerId,
                action = "PAYMENT_OPTION_SWITCHED_AND_MERGED",
                summary = mergedNote
            )

            if (walletCoversRemaining) {
                setOrderCreditState(mergedOrder.orderId, true, CreditVerificationStatus.CONFIRMED_CREDITED)
                recordOrderCreditAlertReceived(mergedOrder.orderId, "Merged Wallet Payment ($newRef)")
                clearCheckoutSnapshot()
                val latest = enrichOrderWithCreditState(mergedOrder)
                buildComprehensiveOrderSubmittedPush(
                    order = latest,
                    paymentProcessCode = CashlessPaymentMode.WALLET.name,
                    isConfirmedPaid = true
                )
                onResult(true, latest, null, "✅ Merged payment completed for ${mergedOrder.orderId} via Shoppapp Wallet!")
                return@launch
            }

            if (cashlessMode.isDoorstep) {
                val prevMeta = _orderEscrowMetaMap.value[mergedOrder.orderId] ?: OrderEscrowMeta()
                setOrderEscrowMeta(
                    mergedOrder.orderId,
                    prevMeta.copy(
                        cashlessState = CashlessEscrowState.UNPAID,
                        cashlessPaymentMode = cashlessMode,
                        escrowStatus = EscrowStatus.NONE,
                        walletAmountUsed = mergedWalletTotal
                    )
                )
                setOrderCreditState(mergedOrder.orderId, false, CreditVerificationStatus.PENDING_CREDIT)
                updateCheckoutSnapshot { snap ->
                    snap.copy(
                        pendingOrderId = mergedOrder.orderId,
                        isSubmissionFailedOrInterrupted = false,
                        paymentReference = newRef
                    )
                }
                val latest = enrichOrderWithCreditState(mergedOrder)
                buildComprehensiveOrderSubmittedPush(
                    order = latest,
                    paymentProcessCode = cashlessMode.name,
                    isConfirmedPaid = false
                )
                onResult(true, latest, null, "✅ Switched ${mergedOrder.orderId} to Pay-on-Arrival (₦${remainderToCharge.toInt()} due on delivery).")
                return@launch
            }

            // Online 1-Time Account or Online Card/USSD: send ONLY the remaining checkout total on the existing orderId
            val sbCfg = repository.supabaseSync.getConfig()
            val profile = _storeProfile.value
            val resolvedSplits = resolvePartnerSplitsForOrder(mergedOrder)
            val rule = _partnerSubaccountRules.value.find { it.partnerId == mergedOrder.partnerId }
            val splitPartnerNaira = if (resolvedSplits.isNotEmpty()) {
                resolvedSplits.sumOf { it.partnerNetAmount }
            } else {
                mergedOrder.partnerNetPayout.coerceAtLeast(0.0)
            }
            val psResult = paystackGateway.createCashlessPaystackPayment(
                supabaseUrl = sbCfg.url,
                supabaseAnonKey = sbCfg.anonKey,
                overrideEdgeBaseUrl = profile.paystackEdgeFunctionBaseUrl,
                orderId = mergedOrder.orderId,
                customerId = mergedOrder.customerId,
                customerName = mergedOrder.customerName,
                customerPhone = mergedOrder.customerPhone,
                customerEmail = mergedOrder.customerEmail,
                paymentMode = cashlessMode,
                amountNaira = remainderToCharge.coerceAtLeast(1.0),
                deliveryZone = deliveryZoneLabel.ifBlank { mergedOrder.deliveryAddress },
                partnerId = mergedOrder.partnerId,
                partnerName = mergedOrder.partnerName,
                subaccountCode = rule?.subaccountCode.orEmpty(),
                partnerSplitNaira = splitPartnerNaira,
                partnerSplits = resolvedSplits,
                referenceOverride = newRef,
                callbackUrl = profile.paystackCallbackUrl
            )
            val prevMeta = _orderEscrowMetaMap.value[mergedOrder.orderId] ?: OrderEscrowMeta()
            val acctExp = psResult.expiresAtMs.takeIf { it > 0L } ?: (System.currentTimeMillis() + ONE_TIME_VIRTUAL_ACCOUNT_MS)
            setOrderEscrowMeta(
                mergedOrder.orderId,
                prevMeta.copy(
                    cashlessState = CashlessEscrowState.UNPAID,
                    cashlessPaymentMode = cashlessMode,
                    virtualAccountNumber = psResult.accountNumber,
                    virtualBankName = psResult.bankName,
                    virtualAccountName = psResult.accountName,
                    virtualAccountExpiresAtMs = acctExp,
                    doorstepQrPayload = psResult.doorstepQrPayload,
                    doorstepPaymentUrl = psResult.authorizationUrl,
                    walletAmountUsed = mergedWalletTotal,
                    partnerSplits = resolvedSplits
                )
            )
            setOrderCreditState(mergedOrder.orderId, false, CreditVerificationStatus.PENDING_CREDIT)
            updateCheckoutSnapshot { snap ->
                snap.copy(
                    pendingOrderId = mergedOrder.orderId,
                    isSubmissionFailedOrInterrupted = false,
                    paymentReference = newRef
                )
            }
            if (psResult.accountNumber.isNotBlank()) {
                _checkoutOneTimeAccount.value = psResult
            }
            if (psResult.authorizationUrl.isNotBlank()) {
                _paystackCheckoutState.value = com.example.data.remote.PaystackCheckoutUiState(
                    isLoading = false,
                    orderId = mergedOrder.orderId,
                    reference = psResult.reference,
                    authorizationUrl = psResult.authorizationUrl,
                    statusMessage = "Complete merged payment (₦${remainderToCharge.toInt()}) for Order ${mergedOrder.orderId}."
                )
            } else if (!psResult.success && !repository.supabaseSync.isPlaceholderConfig() && isOnline.value) {
                val msgLower = psResult.message.lowercase(Locale.US)
                val looksLikeNet = msgLower.contains("timeout") || msgLower.contains("failed to connect") ||
                    msgLower.contains("unable to resolve") || msgLower.contains("network")
                if (looksLikeNet) {
                    markCheckoutPaymentFailedForNetworkOrDecline(
                        orderId = mergedOrder.orderId,
                        reason = psResult.message,
                        isNetworkDisruption = true,
                        reference = psResult.reference,
                        channel = cashlessMode.title
                    )
                } else {
                    markCheckoutPaymentInconclusive(
                        orderId = mergedOrder.orderId,
                        reason = psResult.message,
                        reference = psResult.reference,
                        channel = cashlessMode.title
                    )
                }
            }
            val latest = enrichOrderWithCreditState(mergedOrder)
            buildComprehensiveOrderSubmittedPush(
                order = latest,
                paymentProcessCode = cashlessMode.name,
                isConfirmedPaid = false,
                virtualAccountNumber = psResult.accountNumber,
                virtualBankName = psResult.bankName,
                virtualAccountName = psResult.accountName
            )
            onResult(psResult.success, latest, psResult, psResult.message)
        }
    }

    fun resumeSavedCardPaymentForSubmittedOrder(
        orderId: String,
        savedCard: SavedPaymentCard,
        useWalletBalance: Boolean = false,
        onResult: (Boolean, Order?, String) -> Unit
    ) {
        viewModelScope.launch {
            val existingOrder = allOrders.value.find { it.orderId == orderId }
            if (existingOrder == null) {
                onResult(false, null, "Submitted order $orderId not found.")
                return@launch
            }
            val meta = _orderEscrowMetaMap.value[existingOrder.orderId]
            val isPayOnArrivalOrder = existingOrder.paymentMethod == PaymentMethod.CASH_ON_DELIVERY ||
                existingOrder.cashlessPaymentMode.isDoorstep ||
                existingOrder.chosenPaymentGroup == CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL.name ||
                meta?.chosenPaymentGroup == CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL.name
            val isArrivalSavedCardUnlocked = (meta?.arrivalPaymentActivated == true && meta.arrivalSavedCardUnlocked) ||
                (existingOrder.arrivalPaymentActivated && existingOrder.arrivalSavedCardUnlocked)
            if (isPayOnArrivalOrder && !isArrivalSavedCardUnlocked) {
                onResult(
                    false,
                    existingOrder,
                    "1-Click Saved Card is locked for Payment on Arrival order ${existingOrder.orderId}. It only unlocks once staff at the Pickup Station, rider at Doorstep, or Admin enters Order ID ${existingOrder.orderId} to activate payment collection."
                )
                return@launch
            }
            val existingTotal = existingOrder.totalAmount.coerceAtLeast(0.0)
            val alreadyAppliedWallet = existingOrder.walletAmountUsed.coerceIn(0.0, existingTotal)
            val outstandingBeforeNewWallet = (existingTotal - alreadyAppliedWallet).coerceAtLeast(0.0)
            val additionalWallet = if (useWalletBalance) {
                minOf(_userWallet.value.balanceNaira, outstandingBeforeNewWallet).coerceAtLeast(0.0)
            } else 0.0
            val remainderToCharge = (outstandingBeforeNewWallet - additionalWallet).coerceAtLeast(0.0)
            if (additionalWallet > 0.0) {
                debitWalletForOrderInternal(
                    customerId = existingOrder.customerId,
                    customerEmail = existingOrder.customerEmail,
                    customerPhone = existingOrder.customerPhone,
                    orderId = existingOrder.orderId,
                    amountNaira = additionalWallet
                )
            }
            val ref = paystackGateway.generatePaystackReference("MC${savedCard.last4}")
            val mergedOrder = existingOrder.copy(
                paymentMethod = PaymentMethod.SAVED_CARD,
                paymentAccount = "Saved ${savedCard.cardBrand} •••• ${savedCard.last4} (Merged)",
                paymentReference = ref,
                walletAmountUsed = (alreadyAppliedWallet + additionalWallet).coerceIn(0.0, existingTotal),
                savedCardLast4 = savedCard.last4,
                creditVerificationStatus = CreditVerificationStatus.PENDING_CREDIT,
                verificationNote = "Merged Saved Card attempt (${savedCard.cardBrand} •••• ${savedCard.last4}, Ref: $ref) onto ${existingOrder.orderId}"
            )
            repository.updateOrderDetailsInDbAndCloud(mergedOrder)

            if (remainderToCharge <= 0.5) {
                recordOrderCreditAlertReceived(mergedOrder.orderId, "Merged Wallet Payment ($ref)")
                clearCheckoutSnapshot()
                onResult(true, enrichOrderWithCreditState(mergedOrder), "✅ Order ${mergedOrder.orderId} payment completed!")
                return@launch
            }

            val sbCfg = repository.supabaseSync.getConfig()
            val profile = _storeProfile.value
            val chargeRes = paystackGateway.chargeSavedCardAuthorization(
                supabaseUrl = sbCfg.url,
                supabaseAnonKey = sbCfg.anonKey,
                overrideEdgeBaseUrl = profile.paystackEdgeFunctionBaseUrl,
                orderId = mergedOrder.orderId,
                authorizationCode = savedCard.authorizationCode,
                customerId = mergedOrder.customerId,
                customerEmail = savedCard.customerEmail.ifBlank { mergedOrder.customerEmail },
                customerName = mergedOrder.customerName,
                customerPhone = mergedOrder.customerPhone,
                amountNaira = remainderToCharge,
                reference = ref
            )
            if (chargeRes.success) {
                recordOrderCreditAlertReceived(
                    orderId = mergedOrder.orderId,
                    portalRef = "Merged Saved Card (${savedCard.cardBrand} •••• ${savedCard.last4} • ${chargeRes.reference})"
                )
                setOrderPaymentOutcome(
                    mergedOrder.orderId,
                    CheckoutPaymentOutcomeState(
                        orderId = mergedOrder.orderId,
                        outcome = CheckoutPaymentOutcome.PAYMENT_COMPLETED,
                        headline = "Payment Completed & Locked in Escrow",
                        detailMessage = "Paystack merged 2nd payment completion into order ${mergedOrder.orderId}.",
                        reference = chargeRes.reference,
                        expectedNaira = mergedOrder.totalAmount,
                        paidNaira = remainderToCharge,
                        channel = "Saved Card (${savedCard.cardBrand})"
                    )
                )
                clearCheckoutSnapshot()
                onResult(true, enrichOrderWithCreditState(mergedOrder), chargeRes.message)
            } else {
                markCheckoutPaymentFailedForNetworkOrDecline(
                    orderId = mergedOrder.orderId,
                    reason = chargeRes.message,
                    isNetworkDisruption = chargeRes.isNetworkError,
                    reference = chargeRes.reference,
                    channel = "card"
                )
                onResult(false, enrichOrderWithCreditState(mergedOrder), chargeRes.message)
            }
        }
    }

    fun generateDoorstepPaystackPayment(
        orderId: String,
        doorstepMode: CashlessPaymentMode,
        onResult: (Boolean, com.example.data.remote.PaystackOneTimeAccountResult?, String) -> Unit
    ) {
        if (!doorstepMode.isAllowedForGroup(CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL)) {
            onResult(false, null, "${doorstepMode.title} is restricted for Payment on Arrival. Only Doorstep One-Time Paystack Account or Doorstep QR Code / SMS Paystack Link is eligible.")
            return
        }
        val ord = allOrders.value.find { it.orderId == orderId }
        if (ord == null) {
            onResult(false, null, "Order $orderId not found.")
            return
        }
        viewModelScope.launch {
            val sbCfg = repository.supabaseSync.getConfig()
            val profile = _storeProfile.value
            val ref = paystackGateway.generatePaystackReference(orderId)
            val rule = _partnerSubaccountRules.value.find { it.partnerId == ord.partnerId }
            val res = paystackGateway.createCashlessPaystackPayment(
                supabaseUrl = sbCfg.url,
                supabaseAnonKey = sbCfg.anonKey,
                overrideEdgeBaseUrl = profile.paystackEdgeFunctionBaseUrl,
                orderId = ord.orderId,
                customerId = ord.customerId,
                customerName = ord.customerName,
                customerPhone = ord.customerPhone,
                customerEmail = ord.customerEmail,
                paymentMode = doorstepMode,
                amountNaira = ord.totalAmount,
                deliveryZone = ord.deliveryAddress,
                partnerId = ord.partnerId,
                partnerName = ord.partnerName,
                subaccountCode = rule?.subaccountCode.orEmpty(),
                partnerSplitNaira = ord.partnerNetPayout,
                referenceOverride = ref,
                callbackUrl = profile.paystackCallbackUrl
            )
            val expMs = res.expiresAtMs.takeIf { it > 0L } ?: (System.currentTimeMillis() + ONE_TIME_VIRTUAL_ACCOUNT_MS)
            val qrText = res.doorstepQrPayload.ifBlank {
                res.authorizationUrl.ifBlank {
                    "PAYSTACK_DOORSTEP:${res.bankName}:${res.accountNumber}:${ord.totalAmount.toInt()}:${res.reference}"
                }
            }
            val prevMeta = _orderEscrowMetaMap.value[orderId] ?: OrderEscrowMeta()
            setOrderEscrowMeta(
                orderId,
                prevMeta.copy(
                    cashlessPaymentMode = doorstepMode,
                    virtualAccountNumber = res.accountNumber.ifBlank { prevMeta.virtualAccountNumber },
                    virtualBankName = res.bankName.ifBlank { prevMeta.virtualBankName },
                    virtualAccountName = res.accountName.ifBlank { prevMeta.virtualAccountName },
                    virtualAccountExpiresAtMs = expMs,
                    doorstepQrPayload = qrText,
                    doorstepPaymentUrl = res.authorizationUrl.ifBlank { prevMeta.doorstepPaymentUrl }
                )
            )
            if (res.accountNumber.isNotBlank()) {
                val map = _podGeneratedAccounts.value.toMutableMap().apply { put(orderId, res) }
                _podGeneratedAccounts.value = map
                persistPodGeneratedAccounts(map)
                val cleanAcct = com.example.util.MerchantAppLauncher.sanitizeAccountNumberForClipboard(res.accountNumber)
                if (cleanAcct.isNotBlank()) {
                    val appCtx = getApplication<Application>()
                    val plainAmt = String.format(Locale.US, "%.2f", ord.totalAmount)
                    val formattedAmt = "₦${String.format(Locale.US, "%,.0f", ord.totalAmount)}"
                    com.example.util.MerchantAppLauncher.copyAccountToClipboard(appCtx, cleanAcct, plainAmt)
                    com.example.util.MerchantPaymentOverlayManager.startOverlaySession(
                        overlay = com.example.util.ActiveMerchantPaymentOverlay(
                            merchantTitle = res.bankName.ifBlank { "Paystack-Titan" },
                            packageName = null,
                            accountNumber = cleanAcct,
                            accountName = res.accountName.ifBlank { profile.storeName },
                            storeName = profile.storeName.ifBlank { "Shoppapp" },
                            payableAmount = ord.totalAmount,
                            formattedAmount = formattedAmt,
                            plainAmount = plainAmt
                        ),
                        requestAutoPip = false
                    )
                    com.example.util.ShopNotificationHelper.notifyActiveMerchantPaymentDetails(
                        context = appCtx,
                        merchantTitle = res.bankName.ifBlank { "Paystack-Titan" },
                        accountNumber = cleanAcct,
                        accountName = res.accountName.ifBlank { profile.storeName },
                        formattedAmount = formattedAmt,
                        plainAmount = plainAmt
                    )
                }
            }
            if (ShopNotificationHelper.hasReceiptOverrideForOrder(getApplication(), orderId)) {
                val fmtPayable = "₦${String.format(Locale.US, "%,.0f", ord.totalAmount)}"
                val acctSuffix = if (res.accountNumber.isNotBlank()) " — ${res.bankName} ${res.accountNumber}" else ""
                dispatchUpdatedOrderReceiptOverridePush(
                    order = ord.copy(
                        paymentReference = res.reference.ifBlank { ord.paymentReference },
                        virtualAccountNumber = res.accountNumber,
                        virtualBankName = res.bankName,
                        virtualAccountName = res.accountName,
                        doorstepQrPayload = qrText,
                        doorstepPaymentUrl = res.authorizationUrl
                    ),
                    isCancelled = false,
                    changeAuditSummary = "Paystack ${doorstepMode.title} refreshed for updated payable amount $fmtPayable$acctSuffix"
                )
            }
            recordEscrowAuditLog(
                orderId = orderId,
                actorRole = "RIDER",
                actorId = "doorstep_terminal",
                action = "DOORSTEP_PAYMENT_CHANNEL_GENERATED",
                summary = "Generated ${doorstepMode.title} (Ref: ${res.reference}) for ₦${ord.totalAmount.toInt()}."
            )
            onResult(res.success, res, res.message)
        }
    }

    fun resolveOrderPaymentGroup(order: Order): CheckoutPaymentGroup {
        val raw = order.chosenPaymentGroup.ifBlank {
            _orderEscrowMetaMap.value[order.orderId]?.chosenPaymentGroup.orEmpty()
        }
        return when {
            raw == CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL.name -> CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL
            raw == CheckoutPaymentGroup.PAY_NOW_ONLINE.name -> CheckoutPaymentGroup.PAY_NOW_ONLINE
            order.paymentMethod == PaymentMethod.CASH_ON_DELIVERY || order.cashlessPaymentMode.isDoorstep ->
                CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL
            else -> CheckoutPaymentGroup.PAY_NOW_ONLINE
        }
    }

    fun isOrderPaymentOnArrival(order: Order?): Boolean =
        isOrderPaymentOnArrivalWithMeta(order, null)

    private fun isOrderPaymentOnArrivalWithMeta(
        order: Order?,
        escrowMetaOverride: OrderEscrowMeta? = null
    ): Boolean {
        if (order == null) return true
        val escrowMeta = escrowMetaOverride ?: _orderEscrowMetaMap.value[order.orderId]
        val rawGroup = order.chosenPaymentGroup.ifBlank { escrowMeta?.chosenPaymentGroup.orEmpty() }
        if (rawGroup.equals(CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL.name, ignoreCase = true)) return true
        if (rawGroup.equals(CheckoutPaymentGroup.PAY_NOW_ONLINE.name, ignoreCase = true)) return false
        if (order.paymentMethod == PaymentMethod.CASH_ON_DELIVERY) return true
        if (escrowMeta?.cashlessPaymentMode?.isDoorstep == true || order.cashlessPaymentMode.isDoorstep) return true
        return false
    }

    fun resolveOrderArrivalChannel(order: Order): ArrivalPaymentChannel {
        val rawChannel = order.chosenDeliveryChannel.ifBlank {
            _orderEscrowMetaMap.value[order.orderId]?.chosenDeliveryChannel.orEmpty()
        }
        if (rawChannel.equals(ArrivalPaymentChannel.PICKUP_STATION.name, ignoreCase = true) ||
            rawChannel.contains("Pickup", ignoreCase = true)
        ) {
            return ArrivalPaymentChannel.PICKUP_STATION
        }
        if (rawChannel.equals(ArrivalPaymentChannel.DOORSTEP_DELIVERY.name, ignoreCase = true) ||
            rawChannel.contains("Doorstep", ignoreCase = true)
        ) {
            return ArrivalPaymentChannel.DOORSTEP_DELIVERY
        }
        val hasPickupBatch = _orderPickupBatches.value.any { it.parentOrderId == order.orderId }
        return if (hasPickupBatch || order.deliveryAddress.contains("Pickup Station", ignoreCase = true)) {
            ArrivalPaymentChannel.PICKUP_STATION
        } else {
            ArrivalPaymentChannel.DOORSTEP_DELIVERY
        }
    }

    fun resolveOrderDeliveryMethodLabel(order: Order): String {
        val rawChannel = order.chosenDeliveryChannel.ifBlank {
            _orderEscrowMetaMap.value[order.orderId]?.chosenDeliveryChannel.orEmpty()
        }
        return when {
            rawChannel.equals(ArrivalPaymentChannel.PICKUP_STATION.name, ignoreCase = true) ||
                order.deliveryAddress.contains("Pickup Station", ignoreCase = true) ||
                _orderPickupBatches.value.any { it.parentOrderId == order.orderId } -> "Pickup Station"
            rawChannel.equals("EXPRESS_SAME_DAY", ignoreCase = true) ||
                order.deliveryAddress.contains("Express Same-Day", ignoreCase = true) -> "Express Same-Day"
            rawChannel.equals("VIP_SPECIAL_PACKAGE", ignoreCase = true) ||
                order.deliveryAddress.contains("VIP Special", ignoreCase = true) -> "VIP Special Package"
            else -> "Doorstep Delivery"
        }
    }

    fun findBatchForArrivalActivation(query: String): OrderPickupBatch? {
        val clean = query.trim()
        if (clean.isBlank()) return null
        return _orderPickupBatches.value.firstOrNull {
            it.batchOrderId.equals(clean, ignoreCase = true)
        }
    }

    fun findOrderForArrivalActivation(query: String): Order? {
        val clean = query.trim()
        if (clean.isBlank()) return null
        val candidates = allOrders.value
            .filter { it.status != OrderStatus.CANCELLED }
            .sortedByDescending { it.createdAt }
        // 1. Exact Unique Order ID match ONLY
        candidates.firstOrNull { it.orderId.equals(clean, ignoreCase = true) }?.let { return it }
        // 2. Exact Order Batch ID match -> Parent Order ONLY
        val matchedBatch = findBatchForArrivalActivation(clean)
        if (matchedBatch != null) {
            candidates.firstOrNull { it.orderId.equals(matchedBatch.parentOrderId, ignoreCase = true) }?.let { return it }
        }
        // 3. Reject customer names, phone numbers, partial IDs, and any other number
        return null
    }

    /**
     * Activated strictly via the customer's exact Unique Order ID or exact Order Batch ID
     * when the customer reaches the Pickup Station or the Rider reaches the customer's Doorstep
     * (or from Admin Control Room). Customer names and unverified numbers are rejected.
     * Generates a new batch of Paystack One-Time Account Number & QR / SMS Link respectively,
     * unlocks 1-Click Saved Card, and auto-pastes into the Customer Order Tracking Page.
     */
    fun activateArrivalPaymentByOrderIdOrCustomer(
        orderIdOrCustomerQuery: String,
        channelOverride: ArrivalPaymentChannel? = null,
        actorRole: String = "ADMIN",
        doorstepMode: CashlessPaymentMode? = null,
        onResult: (Boolean, Order?, com.example.data.remote.PaystackOneTimeAccountResult?, String) -> Unit = { _, _, _, _ -> }
    ) {
        val cleanQuery = orderIdOrCustomerQuery.trim()
        val matchedBatch = findBatchForArrivalActivation(cleanQuery)
        val targetOrder = findOrderForArrivalActivation(cleanQuery)
        if (targetOrder == null) {
            onResult(
                false,
                null,
                null,
                "REJECTED: '$cleanQuery' is not a valid Unique Order ID or Batch ID. Customer names and invalid numbers cannot activate payment."
            )
            return
        }
        if (targetOrder.isCreditAlertConfirmed || targetOrder.cashlessState != CashlessEscrowState.UNPAID) {
            onResult(
                false,
                targetOrder,
                null,
                "Order ${targetOrder.orderId} is already settled or in escrow (${targetOrder.cashlessState.label})."
            )
            return
        }

        val effectiveChannel = when {
            channelOverride != null -> channelOverride
            matchedBatch != null -> ArrivalPaymentChannel.PICKUP_STATION
            else -> resolveOrderArrivalChannel(targetOrder)
        }
        val safeMode = when {
            doorstepMode != null && doorstepMode.isAllowedForGroup(CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL) -> doorstepMode
            targetOrder.cashlessPaymentMode.isAllowedForGroup(CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL) -> targetOrder.cashlessPaymentMode
            else -> CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT
        }

        viewModelScope.launch {
            val sbCfg = repository.supabaseSync.getConfig()
            val profile = _storeProfile.value
            val prevMeta = _orderEscrowMetaMap.value[targetOrder.orderId] ?: OrderEscrowMeta()
            val nextBatchNumber = prevMeta.arrivalActivationBatchCount + 1
            val nowMs = System.currentTimeMillis()
            val batchSuffix = if (effectiveChannel == ArrivalPaymentChannel.PICKUP_STATION) {
                "PSB$nextBatchNumber"
            } else {
                "DSB$nextBatchNumber"
            }
            val activeBatchId = matchedBatch?.batchOrderId?.takeIf { it.isNotBlank() }
                ?: "${targetOrder.orderId}-${if (effectiveChannel == ArrivalPaymentChannel.PICKUP_STATION) "PS" else "DS"}-B$nextBatchNumber"
            val effectiveAmountNaira = matchedBatch?.totalDueWithLateFeeNaira?.takeIf { it > 0.0 }
                ?: targetOrder.totalAmount
            val batchRef = paystackGateway.generatePaystackReference("${activeBatchId}$batchSuffix")
            val qrBatchRef = paystackGateway.generatePaystackReference("${activeBatchId}QR$nextBatchNumber")
            val rule = _partnerSubaccountRules.value.find { it.partnerId == targetOrder.partnerId }
            val resolvedSplits = targetOrder.partnerSplits.ifEmpty { resolvePartnerSplitsForOrder(targetOrder) }
            val partnerNetSum = if (resolvedSplits.isNotEmpty()) {
                resolvedSplits.sumOf { it.partnerNetAmount }
            } else {
                targetOrder.partnerNetPayout.coerceAtLeast(0.0)
            }

            val accountRes = if (effectiveChannel == ArrivalPaymentChannel.PICKUP_STATION) {
                paystackGateway.generateOneTimePickupAccount(
                    supabaseUrl = sbCfg.url,
                    supabaseAnonKey = sbCfg.anonKey,
                    overrideEdgeBaseUrl = profile.paystackEdgeFunctionBaseUrl,
                    parentOrderId = targetOrder.orderId,
                    batchOrderId = activeBatchId,
                    amountNaira = effectiveAmountNaira,
                    customerName = targetOrder.customerName,
                    customerPhone = targetOrder.customerPhone,
                    supportEmail = profile.supportEmail,
                    purpose = "PICKUP_STATION_ONE_TIME_ACCOUNT_BATCH_$nextBatchNumber"
                )
            } else {
                paystackGateway.createCashlessPaystackPayment(
                    supabaseUrl = sbCfg.url,
                    supabaseAnonKey = sbCfg.anonKey,
                    overrideEdgeBaseUrl = profile.paystackEdgeFunctionBaseUrl,
                    orderId = targetOrder.orderId,
                    customerId = targetOrder.customerId,
                    customerName = targetOrder.customerName,
                    customerPhone = targetOrder.customerPhone,
                    customerEmail = targetOrder.customerEmail,
                    paymentMode = CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT,
                    amountNaira = effectiveAmountNaira,
                    deliveryZone = targetOrder.deliveryAddress,
                    partnerId = targetOrder.partnerId,
                    partnerName = targetOrder.partnerName,
                    subaccountCode = rule?.subaccountCode.orEmpty(),
                    partnerSplitNaira = partnerNetSum,
                    partnerSplits = resolvedSplits,
                    referenceOverride = batchRef,
                    callbackUrl = profile.paystackCallbackUrl
                )
            }

            val qrLinkRes = paystackGateway.createCashlessPaystackPayment(
                supabaseUrl = sbCfg.url,
                supabaseAnonKey = sbCfg.anonKey,
                overrideEdgeBaseUrl = profile.paystackEdgeFunctionBaseUrl,
                orderId = targetOrder.orderId,
                customerId = targetOrder.customerId,
                customerName = targetOrder.customerName,
                customerPhone = targetOrder.customerPhone,
                customerEmail = targetOrder.customerEmail,
                paymentMode = CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK,
                amountNaira = effectiveAmountNaira,
                deliveryZone = "${effectiveChannel.name}: ${targetOrder.deliveryAddress}",
                partnerId = targetOrder.partnerId,
                partnerName = targetOrder.partnerName,
                subaccountCode = rule?.subaccountCode.orEmpty(),
                partnerSplitNaira = partnerNetSum,
                partnerSplits = resolvedSplits,
                referenceOverride = qrBatchRef,
                callbackUrl = profile.paystackCallbackUrl
            )

            val resolvedAcctNum = accountRes.accountNumber.ifBlank { qrLinkRes.accountNumber }.ifBlank { prevMeta.virtualAccountNumber }
            val resolvedBankName = accountRes.bankName.ifBlank { qrLinkRes.bankName }.ifBlank { "Paystack-Titan" }
            val resolvedAcctName = accountRes.accountName.ifBlank { qrLinkRes.accountName }.ifBlank { "${profile.storeName} ($activeBatchId)" }
            val resolvedRef = accountRes.reference.ifBlank { qrLinkRes.reference }.ifBlank { batchRef }
            val resolvedExpiresMs = accountRes.expiresAtMs.takeIf { it > 0L }
                ?: qrLinkRes.expiresAtMs.takeIf { it > 0L }
                ?: (nowMs + ONE_TIME_VIRTUAL_ACCOUNT_MS)
            val resolvedAuthUrl = qrLinkRes.authorizationUrl.ifBlank { accountRes.authorizationUrl }.ifBlank { prevMeta.doorstepPaymentUrl }
            val channelTag = if (effectiveChannel == ArrivalPaymentChannel.PICKUP_STATION) "PICKUP_STATION" else "DOORSTEP_DELIVERY"
            val resolvedQrPayload = qrLinkRes.doorstepQrPayload.ifBlank {
                resolvedAuthUrl.ifBlank {
                    "PAYSTACK_$channelTag:${targetOrder.orderId}:$activeBatchId:$resolvedBankName:$resolvedAcctNum:${effectiveAmountNaira.toInt()}:$resolvedRef"
                }
            }

            val combinedResult = com.example.data.remote.PaystackOneTimeAccountResult(
                success = accountRes.success || qrLinkRes.success,
                accountNumber = resolvedAcctNum,
                bankName = resolvedBankName,
                accountName = resolvedAcctName,
                reference = resolvedRef,
                expiresAt = accountRes.expiresAt.ifBlank { qrLinkRes.expiresAt },
                expiresAtMs = resolvedExpiresMs,
                authorizationUrl = resolvedAuthUrl,
                doorstepQrPayload = resolvedQrPayload,
                message = buildString {
                    append("${effectiveChannel.label} Batch #$nextBatchNumber ($activeBatchId) activated for ${targetOrder.orderId} (${targetOrder.customerName}). ")
                    if (resolvedAcctNum.isNotBlank()) {
                        append("Paystack 1-Time Acct: $resolvedBankName $resolvedAcctNum. ")
                    }
                    append("Auto-pasted Merchant Bank Portal (1-Time Acct, QR/SMS Link & Saved Card) into Customer Order Tracking Page.")
                }
            )

            setOrderEscrowMeta(
                targetOrder.orderId,
                prevMeta.copy(
                    cashlessPaymentMode = safeMode,
                    virtualAccountNumber = resolvedAcctNum,
                    virtualBankName = resolvedBankName,
                    virtualAccountName = resolvedAcctName,
                    virtualAccountExpiresAtMs = resolvedExpiresMs,
                    doorstepQrPayload = resolvedQrPayload,
                    doorstepPaymentUrl = resolvedAuthUrl,
                    partnerSplits = resolvedSplits,
                    chosenPaymentGroup = CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL.name,
                    chosenDeliveryChannel = effectiveChannel.name,
                    arrivalPaymentActivated = true,
                    arrivalSavedCardUnlocked = true,
                    arrivalActivationBatchCount = nextBatchNumber,
                    arrivalActivatedByRole = actorRole,
                    arrivalActivatedAtMs = nowMs
                )
            )

            val map = _podGeneratedAccounts.value.toMutableMap().apply { put(targetOrder.orderId, combinedResult) }
            _podGeneratedAccounts.value = map
            persistPodGeneratedAccounts(map)

            if (matchedBatch != null || effectiveChannel == ArrivalPaymentChannel.PICKUP_STATION) {
                val updatedBatches = _orderPickupBatches.value.map { b ->
                    val targetThisBatch = if (matchedBatch != null) {
                        b.batchOrderId.equals(matchedBatch.batchOrderId, ignoreCase = true)
                    } else {
                        b.parentOrderId == targetOrder.orderId
                    }
                    if (targetThisBatch) {
                        b.copy(
                            batchNumber = maxOf(b.batchNumber, nextBatchNumber),
                            paystackOneTimeAccountNumber = resolvedAcctNum.ifBlank { b.paystackOneTimeAccountNumber },
                            paystackOneTimeBankName = resolvedBankName,
                            paystackOneTimeAccountName = resolvedAcctName,
                            paystackOneTimeReference = resolvedRef,
                            paystackAccountExpiresAt = combinedResult.expiresAt.ifBlank { b.paystackAccountExpiresAt }
                        )
                    } else b
                }
                if (updatedBatches != _orderPickupBatches.value) {
                    _orderPickupBatches.value = updatedBatches
                    DeliveryZoneHelper.saveOrderPickupBatches(getApplication(), updatedBatches)
                }
            }

            val acctSuffix = if (resolvedAcctNum.isNotBlank()) "$resolvedBankName $resolvedAcctNum" else "QR/SMS Batch #$nextBatchNumber ($activeBatchId)"
            val updatedOrderRecord = targetOrder.copy(
                paymentReference = resolvedRef,
                paymentAccount = "${effectiveChannel.label} Batch #$nextBatchNumber • $acctSuffix",
                verificationNote = "${effectiveChannel.label} payment activated by $actorRole ($activeBatchId • Auto-pasted in Order Tracking • Saved Card Unlocked • Ref $resolvedRef)",
                cashlessPaymentMode = safeMode,
                virtualAccountNumber = resolvedAcctNum,
                virtualBankName = resolvedBankName,
                virtualAccountName = resolvedAcctName,
                virtualAccountExpiresAtMs = resolvedExpiresMs,
                doorstepQrPayload = resolvedQrPayload,
                doorstepPaymentUrl = resolvedAuthUrl,
                chosenPaymentGroup = CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL.name,
                chosenDeliveryChannel = effectiveChannel.name,
                arrivalPaymentActivated = true,
                arrivalSavedCardUnlocked = true,
                arrivalActivationBatchCount = nextBatchNumber,
                arrivalActivatedByRole = actorRole,
                arrivalActivatedAtMs = nowMs
            )
            repository.updateOrderDetailsInDbAndCloud(updatedOrderRecord)
            if (_activeReceipt.value?.orderId == targetOrder.orderId) {
                _activeReceipt.value = enrichOrderWithCreditState(updatedOrderRecord)
            }

            val fmtAmt = "₦${String.format(Locale.US, "%,.0f", effectiveAmountNaira)}"
            ShopNotificationHelper.notifyPodOrderConfirmedInbox(
                context = getApplication(),
                orderId = targetOrder.orderId,
                amountText = fmtAmt,
                isPickupStation = effectiveChannel == ArrivalPaymentChannel.PICKUP_STATION,
                paystackOneTimeAccount = resolvedAcctNum,
                paystackBankName = resolvedBankName
            )
            dispatchSupabasePushNotification(
                title = "${effectiveChannel.label} Payment Activated (Batch #$nextBatchNumber)",
                body = "Order ${targetOrder.orderId} ($activeBatchId) ready for cashless payment ($fmtAmt). " +
                    (if (resolvedAcctNum.isNotBlank()) "$resolvedBankName Acct: $resolvedAcctNum • " else "") +
                    "Merchant Bank Direct Portal auto-pasted in your Order Tracking Page!",
                category = "PAYMENT",
                referenceId = targetOrder.orderId,
                dedupKey = "arrival_act_${targetOrder.orderId}_b$nextBatchNumber",
                targetCustomerId = targetOrder.customerId,
                targetPhone = targetOrder.customerPhone,
                targetEmail = targetOrder.customerEmail,
                audience = "CUSTOMER"
            )
            recordEscrowAuditLog(
                orderId = targetOrder.orderId,
                actorRole = actorRole,
                actorId = targetOrder.customerId,
                action = "ARRIVAL_PAYMENT_BATCH_ACTIVATED",
                summary = "${effectiveChannel.label} Batch #$nextBatchNumber ($activeBatchId) activated ($acctSuffix, QR/SMS generated, 1-Click Saved Card unlocked & pasted in Order Tracking)."
            )
            refreshCustomerOrderTracking(focusOrderId = targetOrder.orderId)
            onResult(true, enrichOrderWithCreditState(updatedOrderRecord), combinedResult, combinedResult.message)
        }
    }

    fun revokeArrivalPaymentActivation(
        orderId: String,
        reason: String = "Locked by Admin Control Room",
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val ord = allOrders.value.find { it.orderId == orderId }
        if (ord == null) {
            onResult(false, "Order $orderId not found.")
            return
        }
        val prevMeta = _orderEscrowMetaMap.value[orderId] ?: OrderEscrowMeta()
        setOrderEscrowMeta(
            orderId,
            prevMeta.copy(
                arrivalPaymentActivated = false,
                arrivalSavedCardUnlocked = false
            )
        )
        viewModelScope.launch {
            val updated = ord.copy(
                arrivalPaymentActivated = false,
                arrivalSavedCardUnlocked = false,
                verificationNote = "${ord.verificationNote} | $reason".take(300)
            )
            repository.updateOrderDetailsInDbAndCloud(updated)
            recordEscrowAuditLog(
                orderId = orderId,
                actorRole = "ADMIN",
                actorId = "control_room",
                action = "ARRIVAL_PAYMENT_LOCKED",
                summary = "Locked Saved Card & arrival activation for $orderId ($reason)."
            )
            onResult(true, "Locked 1-Click Saved Card & arrival activation for Order $orderId.")
        }
    }

    fun confirmPaystackWebhookSettlement(
        orderId: String,
        reference: String,
        paidAmountNaira: Double,
        currency: String = "NGN",
        channelLabel: String = "bank_transfer",
        onResult: (Boolean, String, String) -> Unit = { _, _, _ -> }
    ) {
        viewModelScope.launch {
            val ord = allOrders.value.find { it.orderId == orderId }
            if (ord == null) {
                onResult(false, "", "Order $orderId not found.")
                return@launch
            }
            // Strict currency & exact kobo amount check (< and > declined)
            val expectedKobo = Math.round(ord.totalAmount * 100.0)
            val paidKobo = Math.round(paidAmountNaira * 100.0)
            if (!currency.equals("NGN", ignoreCase = true) || (expectedKobo > 0L && paidKobo != expectedKobo)) {
                val ( _, mismatchReason ) = validateExactPayableAmount(ord.totalAmount, paidAmountNaira)
                val declineSummary = if (!currency.equals("NGN", ignoreCase = true)) {
                    "Declined: expected NGN currency, received $currency."
                } else {
                    mismatchReason
                }
                recordEscrowAuditLog(
                    orderId = orderId,
                    actorRole = "WEBHOOK",
                    actorId = "paystack",
                    action = "PAYMENT_AMOUNT_MISMATCH_BLOCKED",
                    summary = "$declineSummary (expected ${expectedKobo}k, received ${paidKobo}k)."
                )
                markCheckoutPaymentFailedForNetworkOrDecline(
                    orderId = orderId,
                    reason = declineSummary,
                    isNetworkDisruption = false,
                    paidNaira = paidAmountNaira,
                    expectedNaira = ord.totalAmount,
                    reference = reference.ifBlank { ord.paymentReference },
                    channel = channelLabel
                )
                onResult(false, "", declineSummary)
                return@launch
            }
            // Idempotency guard: if already in escrow with OTP, do not regenerate or double-credit
            val prevMeta = _orderEscrowMetaMap.value[orderId] ?: OrderEscrowMeta()
            if (prevMeta.cashlessState != CashlessEscrowState.UNPAID && prevMeta.deliveryOtpHash.isNotBlank()) {
                onResult(true, prevMeta.customerDeliveryOtpPlain, "Payment Confirmed — Locked in Escrow")
                return@launch
            }

            val otpPlain = prevMeta.customerDeliveryOtpPlain.ifBlank { generateRandom4DigitOtp() }
            val otpHash = sha256Hex("$orderId::$otpPlain")
            val nowMs = System.currentTimeMillis()
            val releaseDeadline = nowMs + ONE_HOUR_INSPECTION_ESCROW_MS
            val cleanRef = reference.ifBlank { ord.paymentReference }
            val resolvedSplits = resolvePartnerSplitsForOrder(ord)
            val note = "Payment Confirmed — Locked in Escrow ($channelLabel) • Ref $cleanRef • 4-Digit Delivery OTP Issued"

            ShopNotificationHelper.clearFailedPaymentCooldown(getApplication(), orderId)
            setOrderCreditState(orderId, true, CreditVerificationStatus.CONFIRMED_CREDITED)
            setOrderEscrowMeta(
                orderId,
                prevMeta.copy(
                    escrowStatus = EscrowStatus.HELD,
                    escrowAmount = ord.totalAmount,
                    escrowReleaseAt = releaseDeadline,
                    cashlessState = CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY,
                    deliveryOtpHash = otpHash,
                    customerDeliveryOtpPlain = otpPlain,
                    partnerSplits = resolvedSplits
                )
            )
            setOrderPaymentOutcome(
                orderId,
                CheckoutPaymentOutcomeState(
                    orderId = orderId,
                    outcome = CheckoutPaymentOutcome.PAYMENT_COMPLETED,
                    headline = "Payment Completed & Locked in Escrow",
                    detailMessage = "Paystack received & processed exact payment of ₦${String.format(Locale.US, "%,.0f", ord.totalAmount)} via $channelLabel.",
                    reference = cleanRef,
                    expectedNaira = ord.totalAmount,
                    paidNaira = paidAmountNaira,
                    channel = channelLabel
                )
            )
            repository.updateOrderStatus(orderId, OrderStatus.CONFIRMED, note)

            val partnerNet = if (resolvedSplits.isNotEmpty()) {
                resolvedSplits.sumOf { it.partnerNetAmount }
            } else if (ord.partnerId.isNotBlank()) {
                ord.partnerNetPayout.coerceAtLeast(0.0)
            } else 0.0
            val adminNet = (ord.totalAmount - partnerNet).coerceAtLeast(0.0)
            val resolvedPartnerLabel = if (resolvedSplits.size > 1) {
                resolvedSplits.joinToString(", ") { it.partnerName }
            } else {
                resolvedSplits.firstOrNull()?.partnerName ?: ord.partnerName.ifBlank { _storeProfile.value.storeName }
            }
            val entry = EscrowLedgerEntry(
                id = "ESCTX-$orderId",
                orderId = orderId,
                customerId = ord.customerId,
                customerPhone = ord.customerPhone,
                partnerId = ord.partnerId,
                partnerName = resolvedPartnerLabel,
                grossAmount = ord.totalAmount,
                platformFeeAmount = adminNet,
                vendorPayoutAmount = partnerNet,
                paymentReference = cleanRef,
                paymentMode = prevMeta.cashlessPaymentMode.name,
                cashlessState = CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY,
                status = EscrowStatus.HELD,
                heldAt = nowMs,
                releaseAfterAt = releaseDeadline,
                note = note,
                partnerSplits = resolvedSplits
            )
            val nextLedger = listOf(entry) + _escrowLedger.value.filterNot { it.orderId == orderId }
            _escrowLedger.value = nextLedger
            persistEscrowLedger(nextLedger)
            creditPendingPartnerSharesForOrder(orderId = ord.orderId, portalRef = ord.paymentReference, orderFallback = ord)

            val updatedWallet = _userWallet.value.copy(
                lockedEscrowNaira = nextLedger.filter {
                    it.status == EscrowStatus.HELD || it.status == EscrowStatus.DELIVERY_CONFIRMED
                }.sumOf { it.grossAmount },
                updatedAt = nowMs
            )
            _userWallet.value = updatedWallet
            persistUserWallet(updatedWallet)
            if (!repository.supabaseSync.isPlaceholderConfig() && isOnline.value) {
                repository.supabaseSync.upsertEscrowEntryToCloud(entry)
                repository.supabaseSync.syncWalletStateToCloud(updatedWallet, null)
            }

            recordEscrowAuditLog(
                orderId = orderId,
                actorRole = "WEBHOOK",
                actorId = "paystack",
                action = "PAYMENT_CONFIRMED_LOCKED_IN_ESCROW",
                summary = "Confirmed ₦${ord.totalAmount.toInt()} via $channelLabel (Ref: $cleanRef). Issued SHA-256 hashed Delivery OTP."
            )

            ShopNotificationHelper.notifyPaymentConfirmedReceipt(
                context = getApplication(),
                orderId = orderId,
                portalTitle = prevMeta.cashlessPaymentMode.title,
                amountText = "₦${String.format(Locale.US, "%,.0f", ord.totalAmount)}"
            )
            dispatchSupabasePushNotification(
                title = "Payment Confirmed — Delivery OTP Ready ($orderId)",
                body = "Payment locked in Escrow! Your 4-digit Delivery Handover OTP is $otpPlain. Share with rider ONLY upon receiving your parcel.",
                category = "PAYMENT",
                referenceId = orderId,
                dedupKey = "otp_issued_$orderId",
                targetCustomerId = ord.customerId,
                targetPhone = ord.customerPhone,
                targetEmail = ord.customerEmail,
                audience = "CUSTOMER"
            )
            onResult(true, otpPlain, "Payment Confirmed — Locked in Escrow! Delivery OTP: $otpPlain")
        }
    }

    fun confirmStaffPosPaymentAndLockEscrow(
        orderId: String,
        staffName: String = "Dispatch / Hub Staff",
        channelUsed: String = "Paystack POS / 1-Time Virtual Account",
        referenceOverride: String = "",
        onResult: (Boolean, String, String) -> Unit = { _, _, _ -> }
    ) {
        val ord = allOrders.value.find { it.orderId == orderId }
        if (ord == null) {
            onResult(false, "", "Order $orderId not found.")
            return
        }
        val cleanRef = referenceOverride.trim().ifBlank { ord.paymentReference.ifBlank { "POS-PSK-$orderId" } }
        confirmPaystackWebhookSettlement(
            orderId = orderId,
            reference = cleanRef,
            paidAmountNaira = ord.totalAmount,
            currency = "NGN",
            channelLabel = "$channelUsed ($staffName)",
            onResult = onResult
        )
    }

    fun submitRiderDeliveryOtp(
        orderId: String,
        otpInput: String,
        gpsCoords: String = "",
        riderId: String = "dispatch_rider",
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val ord = allOrders.value.find { it.orderId == orderId }
            if (ord == null) {
                onResult(false, "Order $orderId not found.")
                return@launch
            }
            if (!ord.isCreditAlertConfirmed && ord.cashlessState == CashlessEscrowState.UNPAID) {
                recordEscrowAuditLog(
                    orderId = orderId,
                    actorRole = "RIDER",
                    actorId = riderId,
                    action = "DELIVERY_OTP_BLOCKED_UNPAID",
                    summary = "Blocked Delivery OTP verification: Order $orderId payment step was skipped (UNPAID)."
                )
                onResult(
                    false,
                    "Skipped Step: Order ${ord.orderId} payment has not been completed yet. Complete payment settlement (or Arrival Order ID activation & Paystack payment) before verifying Delivery OTP."
                )
                return@launch
            }
            val cleanOtp = otpInput.filter { it.isDigit() }.take(4)
            if (cleanOtp.length != 4) {
                onResult(false, "Enter the 4-digit Customer Delivery OTP.")
                return@launch
            }
            val prevMeta = _orderEscrowMetaMap.value[orderId] ?: OrderEscrowMeta()
            val expectedHash = prevMeta.deliveryOtpHash.ifBlank { ord.deliveryOtpHash }
            val submittedHash = sha256Hex("$orderId::$cleanOtp")

            val matchesLocally = expectedHash.isNotBlank() && expectedHash.equals(submittedHash, ignoreCase = true)
            if (!matchesLocally && (repository.supabaseSync.isPlaceholderConfig() || !isOnline.value)) {
                recordEscrowAuditLog(
                    orderId = orderId,
                    actorRole = "RIDER",
                    actorId = riderId,
                    action = "DELIVERY_OTP_REJECTED",
                    summary = "Invalid 4-digit Delivery OTP submitted ($gpsCoords)."
                )
                onResult(false, "Invalid 4-digit Delivery OTP. Verify with the customer.")
                return@launch
            }

            if (!repository.supabaseSync.isPlaceholderConfig() && isOnline.value) {
                val sbCfg = repository.supabaseSync.getConfig()
                val remoteRes = paystackGateway.verifyDeliveryOtp(
                    supabaseUrl = sbCfg.url,
                    supabaseAnonKey = sbCfg.anonKey,
                    overrideEdgeBaseUrl = _storeProfile.value.paystackEdgeFunctionBaseUrl,
                    orderId = orderId,
                    otp = cleanOtp,
                    gpsCoords = gpsCoords,
                    riderId = riderId
                )
                if (!matchesLocally && !remoteRes.success) {
                    onResult(false, remoteRes.message)
                    return@launch
                }
            }

            val nowMs = System.currentTimeMillis()
            val expiresAtMs = nowMs + ONE_HOUR_INSPECTION_ESCROW_MS
            val note = "Delivered via 4-Digit OTP Handover (${gpsCoords.ifBlank { "Verified" }}) • 1-Hour Product Inspection Escrow Active"

            setOrderEscrowMeta(
                orderId,
                prevMeta.copy(
                    escrowStatus = EscrowStatus.DELIVERY_CONFIRMED,
                    cashlessState = CashlessEscrowState.IN_ESCROW_1HR_INSPECTION,
                    escrowAmount = prevMeta.escrowAmount.takeIf { it > 0.0 } ?: ord.totalAmount,
                    deliveredAtMs = nowMs,
                    otpVerifiedAtMs = nowMs,
                    otpGpsCoords = gpsCoords,
                    escrowExpiresAtMs = expiresAtMs,
                    escrowReleaseAt = expiresAtMs
                )
            )
            repository.updateOrderStatus(orderId, OrderStatus.DELIVERED, note)

            val existingEntry = _escrowLedger.value.find { it.orderId == orderId }
            val resolvedSplits = existingEntry?.partnerSplits?.ifEmpty { resolvePartnerSplitsForOrder(ord) }
                ?: resolvePartnerSplitsForOrder(ord)
            val partnerNet = if (resolvedSplits.isNotEmpty()) {
                resolvedSplits.sumOf { it.partnerNetAmount }
            } else if (ord.partnerId.isNotBlank()) {
                ord.partnerNetPayout.coerceAtLeast(0.0)
            } else 0.0
            val adminNet = (ord.totalAmount - partnerNet).coerceAtLeast(0.0)
            val updatedEntry = (existingEntry ?: EscrowLedgerEntry(
                id = "ESCTX-$orderId",
                orderId = orderId,
                customerId = ord.customerId,
                customerPhone = ord.customerPhone,
                partnerId = ord.partnerId,
                partnerName = ord.partnerName.ifBlank { _storeProfile.value.storeName },
                grossAmount = ord.totalAmount,
                platformFeeAmount = adminNet,
                vendorPayoutAmount = partnerNet,
                paymentReference = ord.paymentReference,
                partnerSplits = resolvedSplits
            )).copy(
                cashlessState = CashlessEscrowState.IN_ESCROW_1HR_INSPECTION,
                status = EscrowStatus.DELIVERY_CONFIRMED,
                deliveredAt = nowMs,
                otpVerifiedAt = nowMs,
                otpGpsCoords = gpsCoords,
                releaseAfterAt = expiresAtMs,
                note = note,
                partnerSplits = resolvedSplits
            )
            val nextLedger = listOf(updatedEntry) + _escrowLedger.value.filterNot { it.orderId == orderId }
            _escrowLedger.value = nextLedger
            persistEscrowLedger(nextLedger)
            if (!repository.supabaseSync.isPlaceholderConfig() && isOnline.value) {
                repository.supabaseSync.upsertEscrowEntryToCloud(updatedEntry)
            }

            recordEscrowAuditLog(
                orderId = orderId,
                actorRole = "RIDER",
                actorId = riderId,
                action = "DELIVERY_OTP_VERIFIED_1HR_TIMER_STARTED",
                summary = "4-digit OTP verified (${gpsCoords.ifBlank { "No GPS" }}). 1-hour inspection escrow countdown started."
            )
            dispatchSupabasePushNotification(
                title = "Delivered — 1-Hour Inspection Started ($orderId)",
                body = "4-digit OTP verified! Unbox and test your item within 60 minutes. Confirm satisfaction early or request a return/refund before 00:00.",
                category = "ORDER",
                referenceId = orderId,
                dedupKey = "otp_delivered_1hr_$orderId",
                targetCustomerId = ord.customerId,
                targetPhone = ord.customerPhone,
                targetEmail = ord.customerEmail,
                audience = "CUSTOMER"
            )
            onResult(true, "Delivery OTP verified! 1-Hour Product Inspection Escrow countdown is now active.")
        }
    }

    fun verifyProductAndReleaseEscrowEarly(
        orderId: String,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val ord = allOrders.value.find { it.orderId == orderId }
            if (ord == null) {
                onResult(false, "Order $orderId not found.")
                return@launch
            }
            val prevMeta = _orderEscrowMetaMap.value[orderId] ?: OrderEscrowMeta()
            if (!ord.isCreditAlertConfirmed && ord.cashlessState == CashlessEscrowState.UNPAID) {
                onResult(
                    false,
                    "Skipped Step: Order ${ord.orderId} payment has not been confirmed yet. Complete payment before releasing escrow."
                )
                return@launch
            }
            val isDeliveredForInspection = ord.status == OrderStatus.DELIVERED ||
                prevMeta.escrowStatus == EscrowStatus.DELIVERY_CONFIRMED ||
                ord.escrowStatus == EscrowStatus.DELIVERY_CONFIRMED ||
                prevMeta.cashlessState == CashlessEscrowState.IN_ESCROW_1HR_INSPECTION ||
                ord.cashlessState == CashlessEscrowState.IN_ESCROW_1HR_INSPECTION
            if (!isDeliveredForInspection) {
                onResult(
                    false,
                    "Skipped Step: Complete rider Delivery OTP handover for Order ${ord.orderId} before releasing escrow."
                )
                return@launch
            }
            if (prevMeta.disputeFlag || ord.disputeFlag) {
                onResult(false, "Cannot release escrow while an active dispute hold exists.")
                return@launch
            }
            val now = System.currentTimeMillis()
            val existingEntry = _escrowLedger.value.find { it.orderId == orderId }
            val resolvedSplits = existingEntry?.partnerSplits?.ifEmpty { resolvePartnerSplitsForOrder(ord) }
                ?: resolvePartnerSplitsForOrder(ord)
            val partnerNet = if (resolvedSplits.isNotEmpty()) {
                resolvedSplits.sumOf { it.partnerNetAmount }
            } else if (ord.partnerId.isNotBlank()) {
                ord.partnerNetPayout.coerceAtLeast(0.0)
            } else 0.0
            val adminNet = (ord.totalAmount - partnerNet).coerceAtLeast(0.0)

            setOrderEscrowMeta(
                orderId,
                prevMeta.copy(
                    escrowStatus = EscrowStatus.RELEASED,
                    cashlessState = CashlessEscrowState.RELEASED,
                    buyerConfirmedDeliveryAt = now,
                    partnerSplits = resolvedSplits
                )
            )
            setOrderPaymentOutcome(
                orderId,
                CheckoutPaymentOutcomeState(
                    orderId = orderId,
                    outcome = CheckoutPaymentOutcome.PAYMENT_COMPLETED,
                    headline = "Payment Completed & Settled",
                    detailMessage = "Buyer verified delivery early and released ₦${String.format(Locale.US, "%,.0f", ord.totalAmount)} from escrow.",
                    reference = ord.paymentReference,
                    expectedNaira = ord.totalAmount,
                    paidNaira = ord.totalAmount,
                    channel = ord.paymentMethod.title
                )
            )
            val releasedEntry = (existingEntry ?: EscrowLedgerEntry(
                id = "ESCTX-$orderId",
                orderId = orderId,
                customerId = ord.customerId,
                customerPhone = ord.customerPhone,
                partnerId = ord.partnerId,
                partnerName = ord.partnerName.ifBlank { _storeProfile.value.storeName },
                grossAmount = ord.totalAmount,
                platformFeeAmount = adminNet,
                vendorPayoutAmount = partnerNet,
                paymentReference = ord.paymentReference,
                heldAt = ord.createdAt
            )).copy(
                status = EscrowStatus.RELEASED,
                cashlessState = CashlessEscrowState.RELEASED,
                deliveredAt = existingEntry?.deliveredAt?.takeIf { it > 0L } ?: now,
                releasedAt = now,
                note = "Product Verified by Buyer — Released Funds Early",
                partnerSplits = resolvedSplits
            )
            val nextLedger = listOf(releasedEntry) + _escrowLedger.value.filterNot { it.orderId == orderId }
            _escrowLedger.value = nextLedger
            persistEscrowLedger(nextLedger)

            recordSplitPayoutRecordsForOrder(
                orderId = orderId,
                grossAmount = ord.totalAmount,
                adminSplit = adminNet,
                partnerId = ord.partnerId,
                partnerName = ord.partnerName,
                partnerSplit = partnerNet,
                triggerSource = "buyer_early_release",
                partnerSplits = resolvedSplits
            )
            creditPendingPartnerSharesForOrder(orderId = ord.orderId, portalRef = ord.paymentReference, orderFallback = ord)
            recordEscrowAuditLog(
                orderId = orderId,
                actorRole = "CUSTOMER",
                actorId = ord.customerId,
                action = "BUYER_PRODUCT_VERIFIED_EARLY_RELEASE",
                summary = "Customer verified item satisfaction within 1-hr window. Released Admin ₦${adminNet.toInt()} & Partner ₦${partnerNet.toInt()}."
            )

            if (!repository.supabaseSync.isPlaceholderConfig() && isOnline.value) {
                repository.supabaseSync.upsertEscrowEntryToCloud(releasedEntry)
                val sbCfg = repository.supabaseSync.getConfig()
                paystackGateway.processEscrowRelease(
                    supabaseUrl = sbCfg.url,
                    supabaseAnonKey = sbCfg.anonKey,
                    overrideEdgeBaseUrl = _storeProfile.value.paystackEdgeFunctionBaseUrl,
                    action = "buyer_early_release",
                    orderId = orderId,
                    actorId = ord.customerId
                )
            }
            onResult(true, "Product Verified! Paystack Split Payout triggered immediately.")
        }
    }

    fun freezeEscrowDisputeWithinOneHour(
        orderId: String,
        faultCategory: String,
        reason: String,
        photoUri: String,
        nowMs: Long = System.currentTimeMillis(),
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val ord = allOrders.value.find { it.orderId == orderId }
            if (ord == null) {
                onResult(false, "Order $orderId not found.")
                return@launch
            }
            val remMs = remainingOneHourInspectionMs(ord, nowMs)
            if (remMs <= 0L) {
                onResult(false, "1-Hour inspection window has expired; escrow can no longer be disputed.")
                return@launch
            }
            if (photoUri.isBlank()) {
                onResult(false, "Please attach fault photo evidence to freeze escrow.")
                return@launch
            }
            val cleanCategory = faultCategory.trim().ifBlank { "Defective / Damaged Item" }
            val cleanReason = reason.trim().ifBlank { cleanCategory }
            val prevMeta = _orderEscrowMetaMap.value[orderId] ?: OrderEscrowMeta()

            setOrderEscrowMeta(
                orderId,
                prevMeta.copy(
                    escrowStatus = EscrowStatus.DISPUTED,
                    cashlessState = CashlessEscrowState.DISPUTED_HOLD,
                    disputeFlag = true,
                    disputeCategory = cleanCategory,
                    disputeReason = cleanReason,
                    disputePhotoUri = photoUri
                )
            )
            val nextLedger = _escrowLedger.value.map { entry ->
                if (entry.orderId == orderId) {
                    entry.copy(
                        status = EscrowStatus.DISPUTED,
                        cashlessState = CashlessEscrowState.DISPUTED_HOLD,
                        disputeFlag = true,
                        disputeCategory = cleanCategory,
                        disputePhotoUri = photoUri,
                        note = "Disputed Hold ($cleanCategory) — Auto-release halted"
                    )
                } else entry
            }
            _escrowLedger.value = nextLedger
            persistEscrowLedger(nextLedger)
            repository.updateOrderStatus(orderId, ord.status, "DISPUTED HOLD ($cleanCategory) — Return & Paystack Refund Requested")

            submitReturnRefundRequest(
                orderId = orderId,
                reason = cleanCategory,
                details = cleanReason,
                proofImageUri = photoUri,
                onComplete = { _, _ -> }
            )

            recordEscrowAuditLog(
                orderId = orderId,
                actorRole = "CUSTOMER",
                actorId = ord.customerId,
                action = "ESCROW_DISPUTE_FREEZE",
                summary = "Customer froze escrow within 1-hr window ($cleanCategory) with photo evidence."
            )

            if (!repository.supabaseSync.isPlaceholderConfig() && isOnline.value) {
                val sbCfg = repository.supabaseSync.getConfig()
                paystackGateway.initiateEscrowRefund(
                    supabaseUrl = sbCfg.url,
                    supabaseAnonKey = sbCfg.anonKey,
                    overrideEdgeBaseUrl = _storeProfile.value.paystackEdgeFunctionBaseUrl,
                    action = "freeze_dispute",
                    orderId = orderId,
                    faultCategory = cleanCategory,
                    reason = cleanReason,
                    photoUrl = photoUri,
                    actorId = ord.customerId
                )
            }
            onResult(true, "Escrow Frozen in Disputed Hold! Auto-release halted while return pickup & Paystack refund are initiated.")
        }
    }

    fun executeVerifiedReturnPaystackRefund(
        orderId: String,
        reason: String = "Return pickup verified — Paystack refund completed",
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val ord = allOrders.value.find { it.orderId == orderId }
            if (ord == null) {
                onResult(false, "Order $orderId not found.")
                return@launch
            }
            val prevMeta = _orderEscrowMetaMap.value[orderId] ?: OrderEscrowMeta()
            setOrderEscrowMeta(
                orderId,
                prevMeta.copy(
                    escrowStatus = EscrowStatus.REFUNDED,
                    cashlessState = CashlessEscrowState.REFUNDED,
                    disputeFlag = true
                )
            )
            creditInternalWalletRefund(ord, ord.totalAmount, reason)
            repository.updateOrderStatus(orderId, OrderStatus.CANCELLED, "Paystack Escrow Refunded ($reason)")

            recordEscrowAuditLog(
                orderId = orderId,
                actorRole = "ADMIN",
                actorId = "admin",
                action = "PAYSTACK_ESCROW_REFUND_EXECUTED",
                summary = "Processed Paystack refund of ₦${ord.totalAmount.toInt()} for $orderId ($reason)."
            )
            if (!repository.supabaseSync.isPlaceholderConfig() && isOnline.value) {
                val sbCfg = repository.supabaseSync.getConfig()
                paystackGateway.initiateEscrowRefund(
                    supabaseUrl = sbCfg.url,
                    supabaseAnonKey = sbCfg.anonKey,
                    overrideEdgeBaseUrl = _storeProfile.value.paystackEdgeFunctionBaseUrl,
                    action = "execute_refund",
                    orderId = orderId,
                    reason = reason,
                    actorId = "admin"
                )
            }
            onResult(true, "Paystack refund executed for $orderId!")
        }
    }

    fun adminForceReleaseEscrowWithPin(
        orderId: String,
        adminPin: String,
        reason: String = "Admin Force Release (PIN-Verified)",
        onResult: (Boolean, String) -> Unit
    ) {
        if (!verifyAdminActionPin(adminPin)) {
            recordEscrowAuditLog(
                orderId = orderId,
                actorRole = "ADMIN",
                actorId = "admin",
                action = "FORCE_RELEASE_PIN_REJECTED",
                summary = "Rejected manual Force Release attempt due to invalid Admin PIN."
            )
            onResult(false, "Invalid Admin Confirmation PIN.")
            return
        }
        val ord = allOrders.value.find { it.orderId == orderId }
        if (ord?.disputeFlag == true || ord?.cashlessState == CashlessEscrowState.DISPUTED_HOLD) {
            onResult(false, "Blocked: Active dispute hold on $orderId. Resolve or refund the dispute first.")
            return
        }
        viewModelScope.launch {
            adminReleaseEscrowForOrder(orderId, reason) { ok, msg ->
                if (ok && ord != null) {
                    val resolvedSplits = ord.partnerSplits.ifEmpty { resolvePartnerSplitsForOrder(ord) }
                    val partnerNet = if (resolvedSplits.isNotEmpty()) {
                        resolvedSplits.sumOf { it.partnerNetAmount }
                    } else if (ord.partnerId.isNotBlank()) {
                        ord.partnerNetPayout.coerceAtLeast(0.0)
                    } else 0.0
                    val adminNet = (ord.totalAmount - partnerNet).coerceAtLeast(0.0)
                    recordSplitPayoutRecordsForOrder(
                        orderId = orderId,
                        grossAmount = ord.totalAmount,
                        adminSplit = adminNet,
                        partnerId = ord.partnerId,
                        partnerName = ord.partnerName,
                        partnerSplit = partnerNet,
                        triggerSource = "admin_force_release",
                        partnerSplits = resolvedSplits
                    )
                    recordEscrowAuditLog(
                        orderId = orderId,
                        actorRole = "ADMIN",
                        actorId = "admin",
                        action = "ADMIN_FORCE_RELEASE_EXECUTED",
                        summary = "PIN-verified manual Force Release for $orderId ($reason)."
                    )
                }
                onResult(ok, msg)
            }
        }
    }

    fun updatePartnerSubaccountSplitRuleWithPin(
        partnerId: String,
        businessName: String,
        subaccountCode: String,
        recipientCode: String,
        bankName: String,
        accountNumber: String,
        splitType: String,
        splitValue: Double,
        adminPin: String,
        onResult: (Boolean, String) -> Unit
    ) {
        if (!verifyAdminActionPin(adminPin)) {
            onResult(false, "Invalid Admin Confirmation PIN. Subaccount split edit blocked.")
            return
        }
        val cleanSub = subaccountCode.trim()
        val cleanRcp = recipientCode.trim()
        val adminPct = if (splitType == "percentage") (100.0 - splitValue).coerceIn(0.0, 95.0) else 15.0
        val rule = PartnerSubaccountRule(
            partnerId = partnerId,
            businessName = businessName,
            subaccountCode = cleanSub,
            recipientCode = cleanRcp,
            bankName = bankName,
            accountNumber = accountNumber,
            splitType = splitType,
            splitValue = splitValue,
            adminFeePercent = adminPct,
            isActive = true,
            updatedAt = System.currentTimeMillis()
        )
        val nextRules = listOf(rule) + _partnerSubaccountRules.value.filterNot { it.partnerId == partnerId }
        _partnerSubaccountRules.value = nextRules
        persistPartnerSubaccountRules(nextRules)

        // Keep PartnerOrganization in sync
        val nextOrgs = _partnerOrganizations.value.map { org ->
            if (org.id == partnerId) {
                org.copy(
                    paystackSubaccountCode = cleanSub,
                    paystackRecipientCode = cleanRcp,
                    paystackAccountName = bankName.ifBlank { org.paystackAccountName },
                    paystackAccountNumber = accountNumber.ifBlank { org.paystackAccountNumber },
                    stipulatedCommissionPercent = adminPct
                )
            } else org
        }
        _partnerOrganizations.value = nextOrgs
        persistPartnerOrganizations(nextOrgs)

        recordEscrowAuditLog(
            orderId = "",
            actorRole = "ADMIN",
            actorId = "admin",
            action = "PARTNER_SUBACCOUNT_RULE_UPDATED",
            summary = "Updated $businessName ($partnerId): $cleanSub / $cleanRcp ($splitType=$splitValue)."
        )
        viewModelScope.launch {
            if (!repository.supabaseSync.isPlaceholderConfig() && isOnline.value) {
                repository.supabaseSync.upsertPartnerSubaccountToCloud(rule)
            }
        }
        onResult(true, "Updated Paystack split rule ($cleanSub / $cleanRcp) for $businessName.")
    }

    fun updatePayOnArrivalEligibilitySettings(
        minNaira: Double,
        maxNaira: Double,
        zonesCsv: String,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val current = _storeProfile.value
        val rawSafeMin = if (_isPoaMinAmountLocked.value) current.payOnArrivalMinNaira else minNaira.coerceAtLeast(0.0)
        val safeMax = if (_isPoaMaxAmountLocked.value) {
            current.payOnArrivalMaxNaira.coerceAtLeast(0.0)
        } else {
            maxNaira.coerceAtLeast(rawSafeMin)
        }
        val safeMin = rawSafeMin.coerceAtMost(safeMax)
        val cleanCsv = if (_isPoaCoverageAreaLocked.value) current.payOnArrivalEligibleZones else zonesCsv.trim()
        val updated = current.copy(
            payOnArrivalMinNaira = safeMin,
            payOnArrivalMaxNaira = safeMax,
            payOnArrivalEligibleZones = cleanCsv,
            updatedAt = System.currentTimeMillis()
        )
        _storeProfile.value = updated
        updateStoreProfile(updated, syncToCloud = true)
        if (!_isPoaCoverageAreaLocked.value) {
            val tokens = cleanCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
            if (tokens.isNotEmpty()) {
                val syncedZones = _deliveryZones.value.map { z ->
                    if (z.id == "zone_intl") {
                        z.copy(isPayOnArrivalCovered = false)
                    } else {
                        val zoneDescriptor = "${z.zoneName} ${z.statesSummary}"
                        val matches = tokens.any { tok ->
                            PayOnArrivalEligibilityConfig.matchesZoneOrAddress(zoneDescriptor, tok) ||
                                (z.id == "zone_pickup" && tok.contains("Pickup", ignoreCase = true))
                        }
                        z.copy(isPayOnArrivalCovered = matches)
                    }
                }
                _deliveryZones.value = syncedZones
                DeliveryZoneHelper.saveDeliveryZones(getApplication(), syncedZones)
                syncedZones.firstOrNull { it.id == _selectedDeliveryZone.value.id }?.let {
                    _selectedDeliveryZone.value = it
                }
            }
        }
        onResult(true, "Pay-on-Arrival eligibility rules saved (₦${safeMin.toInt()} – ₦${safeMax.toInt()}).")
    }

    fun syncCashlessEscrowDashboardFromCloud(onResult: ((Boolean, String) -> Unit)? = null) {
        viewModelScope.launch {
            if (repository.supabaseSync.isPlaceholderConfig() || !isOnline.value) {
                processExpiredEscrowReleasesLocalAndCloud()
                onResult?.invoke(true, "Refreshed local real-time Escrow Dashboard.")
                return@launch
            }
            syncPaymentEscrowAndWalletWithCloudInternal()
            val txRes = repository.supabaseSync.fetchCashlessEscrowTransactionsFromCloud()
            if (txRes.isSuccess) {
                val remote = txRes.getOrDefault(emptyList())
                if (remote.isNotEmpty()) {
                    val merged = (remote + _escrowLedger.value).distinctBy { it.orderId }
                    _escrowLedger.value = merged
                    persistEscrowLedger(merged)
                }
            }
            val subRes = repository.supabaseSync.fetchPartnerSubaccountsFromCloud()
            if (subRes.isSuccess && subRes.getOrDefault(emptyList()).isNotEmpty()) {
                val next = subRes.getOrThrow()
                _partnerSubaccountRules.value = next
                persistPartnerSubaccountRules(next)
            }
            val payRes = repository.supabaseSync.fetchEscrowPayoutsFromCloud()
            if (payRes.isSuccess && payRes.getOrDefault(emptyList()).isNotEmpty()) {
                val next = payRes.getOrThrow()
                _escrowPayouts.value = next
                persistEscrowPayouts(next)
            }
            val audRes = repository.supabaseSync.fetchAuditLogsFromCloud()
            if (audRes.isSuccess && audRes.getOrDefault(emptyList()).isNotEmpty()) {
                val next = audRes.getOrThrow()
                _escrowAuditLogs.value = next
                persistEscrowAuditLogs(next)
            }
            processExpiredEscrowReleasesLocalAndCloud()
            onResult?.invoke(true, "Synced live Escrow Dashboard, Splits & Audit Logs from Supabase.")
        }
    }

    // =========================================================================
    // MULTI-PARTNER SEPARATE SETTLEMENT LEDGER & MOU-GATED PARTNER DASHBOARD
    // =========================================================================

    fun computePartnerOrderSplits(
        items: List<CartItem>,
        discountFactor: Double = 1.0
    ): List<PartnerOrderSplit> {
        val partnerItems = items.filter { it.product.partnerId.isNotBlank() }
        if (partnerItems.isEmpty()) return emptyList()
        val factor = discountFactor.coerceIn(0.0, 1.0)
        return partnerItems.groupBy { it.product.partnerId }.map { (pid, pItems) ->
            val org = _partnerOrganizations.value.find { it.id == pid }
            val rule = _partnerSubaccountRules.value.find { it.partnerId == pid }
            val pName = org?.businessName?.ifBlank { pItems.firstOrNull()?.product?.partnerName.orEmpty() }
                ?: pItems.firstOrNull()?.product?.partnerName.orEmpty().ifBlank { pid }
            val units = pItems.sumOf { it.quantity.coerceAtLeast(1) }
            val gross = pItems.sumOf { (it.unitPrice * it.quantity) * factor }
            val commission = pItems.sumOf { item ->
                val pct = (item.product.partnerCommissionPercent.takeIf { it > 0.0 }
                    ?: org?.stipulatedCommissionPercent
                    ?: rule?.adminFeePercent
                    ?: 10.0).coerceIn(0.0, 95.0)
                ((item.unitPrice * item.quantity) * factor) * (pct / 100.0)
            }
            val partnerNet = (gross - commission).coerceAtLeast(0.0)
            val effPct = if (gross > 0.0) Math.round((commission / gross) * 1000.0) / 10.0
            else (org?.stipulatedCommissionPercent ?: 10.0)
            PartnerOrderSplit(
                partnerId = pid,
                partnerName = pName,
                grossAmount = gross,
                commissionPercent = effPct,
                adminCommissionAmount = commission,
                partnerNetAmount = partnerNet,
                unitsCount = units,
                subaccountCode = rule?.subaccountCode?.ifBlank { org?.paystackSubaccountCode.orEmpty() }
                    ?: org?.paystackSubaccountCode.orEmpty(),
                recipientCode = rule?.recipientCode?.ifBlank { org?.paystackRecipientCode.orEmpty() }
                    ?: org?.paystackRecipientCode.orEmpty(),
                itemsLabel = pItems.joinToString(", ") { "${it.quantity}x ${it.product.title}" }
            )
        }
    }

    fun resolvePartnerSplitsForOrder(order: Order): List<PartnerOrderSplit> {
        if (order.partnerSplits.isNotEmpty()) return order.partnerSplits
        val metaSplits = _orderEscrowMetaMap.value[order.orderId]?.partnerSplits.orEmpty()
        if (metaSplits.isNotEmpty()) return metaSplits
        val entrySplits = _escrowLedger.value.find { it.orderId == order.orderId }?.partnerSplits.orEmpty()
        if (entrySplits.isNotEmpty()) return entrySplits
        if (order.partnerId.isBlank()) return emptyList()

        val gross = (order.partnerCommissionAmount + order.partnerNetPayout)
            .takeIf { it > 0.0 } ?: order.totalAmount.coerceAtLeast(0.0)
        val commission = order.partnerCommissionAmount.coerceAtLeast(0.0)
        val net = if (order.partnerNetPayout > 0.0) {
            order.partnerNetPayout.coerceAtLeast(0.0)
        } else {
            (gross - commission).coerceAtLeast(0.0)
        }
        val pct = if (gross > 0.0) Math.round((commission / gross) * 1000.0) / 10.0 else 10.0
        val org = _partnerOrganizations.value.find { it.id == order.partnerId }
        val rule = _partnerSubaccountRules.value.find { it.partnerId == order.partnerId }
        return listOf(
            PartnerOrderSplit(
                partnerId = order.partnerId,
                partnerName = order.partnerName.ifBlank { org?.businessName.orEmpty() },
                grossAmount = gross,
                commissionPercent = pct,
                adminCommissionAmount = commission,
                partnerNetAmount = net,
                unitsCount = 1,
                subaccountCode = rule?.subaccountCode?.ifBlank { org?.paystackSubaccountCode.orEmpty() }
                    ?: org?.paystackSubaccountCode.orEmpty(),
                recipientCode = rule?.recipientCode?.ifBlank { org?.paystackRecipientCode.orEmpty() }
                    ?: org?.paystackRecipientCode.orEmpty(),
                itemsLabel = order.itemsSummary
            )
        )
    }

    val partnerMouActivationState: StateFlow<PartnerMouActivationState> = combine(
        _currentCustomer,
        _partnerOrganizations
    ) { customer, orgs ->
        if (customer == null) {
            return@combine PartnerMouActivationState(
                status = PartnerMouActivationStatus.INACTIVE_NO_CUSTOMER,
                isActive = false,
                statusLabel = "Inactive • Sign in to access Partner Escrow",
                helperMessage = "Sign in to your Shoppapp customer account and complete a signed Partnership MOU to activate your Partner Escrow Dashboard."
            )
        }
        val custPhoneTail = normalizePhoneTail(customer.phoneNumber)
        val matchedOrgs = orgs.filter { org ->
            val idMatch = org.customerId.isNotBlank() && org.customerId == customer.id
            val phoneMatch = custPhoneTail.length >= 7 &&
                normalizePhoneTail(org.ownerPhone) == custPhoneTail
            idMatch || phoneMatch
        }
        val finalizedOrgs = matchedOrgs.filter { it.status == PartnerAgreementStatus.FINALIZED }
        when {
            finalizedOrgs.isNotEmpty() -> {
                val primary = finalizedOrgs.first()
                PartnerMouActivationState(
                    status = PartnerMouActivationStatus.ACTIVE_MOU_FINALIZED,
                    isActive = true,
                    matchedPartner = primary,
                    allMatchedPartners = finalizedOrgs,
                    statusLabel = "Active • Signed MOU (${primary.businessName})",
                    helperMessage = "Your Partnership MOU is finalized. Viewing only ${primary.businessName}'s escrow and settlement records."
                )
            }
            matchedOrgs.isNotEmpty() -> {
                val pending = matchedOrgs.first()
                PartnerMouActivationState(
                    status = PartnerMouActivationStatus.INACTIVE_MOU_PENDING,
                    isActive = false,
                    matchedPartner = pending,
                    allMatchedPartners = matchedOrgs,
                    statusLabel = "Inactive • Partnership MOU Pending Admin Signature",
                    helperMessage = "Your MOU application for ${pending.businessName} is pending Admin counter-signature & finalization. Complete MOU signing in Partnership to activate your Partner Escrow Dashboard."
                )
            }
            else -> {
                PartnerMouActivationState(
                    status = PartnerMouActivationStatus.INACTIVE_NO_MOU,
                    isActive = false,
                    statusLabel = "Inactive • Partnership MOU Required",
                    helperMessage = "Complete and sign a Partnership MOU with Shoppapp Admin first. Your Partner Escrow Dashboard activates automatically once your MOU is signed and finalized."
                )
            }
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        PartnerMouActivationState()
    )

    private fun buildSummaryForPartner(
        partnerId: String,
        partnerName: String,
        subaccountCode: String,
        recipientCode: String,
        orders: List<Order>,
        ledger: List<EscrowLedgerEntry>,
        payouts: List<EscrowPayoutRecord>
    ): PartnerEscrowDashboardSummary {
        val ledgerByOrder = ledger.associateBy { it.orderId }
        val payoutsForPartner = payouts.filter { p ->
            p.recipientType.equals("PARTNER", ignoreCase = true) && p.partnerId == partnerId
        }
        val payoutsByOrder = payoutsForPartner.associateBy { it.orderId }

        val seenOrderIds = HashSet<String>()
        val rows = mutableListOf<PartnerEscrowTransactionRow>()

        orders.forEach { ord ->
            val entry = ledgerByOrder[ord.orderId]
            val splits = entry?.partnerSplits?.ifEmpty { resolvePartnerSplitsForOrder(ord) }
                ?: resolvePartnerSplitsForOrder(ord)
            val slice = splits.find { it.partnerId == partnerId } ?: return@forEach
            seenOrderIds.add(ord.orderId)

            val escrowStatus = entry?.status ?: ord.escrowStatus
            val cashlessState = entry?.cashlessState ?: ord.cashlessState
            val payout = payoutsByOrder[ord.orderId]
            val heldAt = entry?.heldAt?.takeIf { it > 0L } ?: ord.createdAt
            val releasedAt = payout?.createdAt?.takeIf { it > 0L }
                ?: entry?.releasedAt?.takeIf { it > 0L }
                ?: ord.buyerConfirmedDeliveryAt.takeIf { it > 0L && escrowStatus == EscrowStatus.RELEASED }
                ?: 0L

            rows.add(
                PartnerEscrowTransactionRow(
                    orderId = ord.orderId,
                    partnerId = partnerId,
                    partnerName = slice.partnerName.ifBlank { partnerName },
                    customerName = ord.customerName,
                    itemsSummary = slice.itemsLabel.ifBlank { ord.itemsSummary },
                    unitsCount = slice.unitsCount.coerceAtLeast(1),
                    grossAmount = slice.grossAmount,
                    adminCommissionAmount = slice.adminCommissionAmount,
                    partnerNetAmount = slice.partnerNetAmount,
                    escrowStatus = escrowStatus,
                    cashlessState = cashlessState,
                    paymentModeLabel = ord.paymentMethod.title,
                    paymentReference = ord.paymentReference,
                    payoutStatus = payout?.status ?: when {
                        escrowStatus == EscrowStatus.RELEASED || cashlessState == CashlessEscrowState.RELEASED -> "released"
                        escrowStatus == EscrowStatus.REFUNDED || cashlessState == CashlessEscrowState.REFUNDED -> "refunded"
                        escrowStatus == EscrowStatus.DISPUTED || entry?.disputeFlag == true || ord.disputeFlag -> "disputed_hold"
                        ord.isCreditAlertConfirmed || escrowStatus == EscrowStatus.HELD || escrowStatus == EscrowStatus.DELIVERY_CONFIRMED -> "locked_in_escrow"
                        else -> "awaiting_payment"
                    },
                    payoutRef = payout?.paystackTransferRef.orEmpty(),
                    heldAt = heldAt,
                    releaseAfterAt = entry?.releaseAfterAt?.takeIf { it > 0L } ?: ord.escrowReleaseAt,
                    releasedAt = releasedAt
                )
            )
        }

        // Include any cloud/ledger-only entries targeting this partner without duplicate orders
        ledger.forEach { entry ->
            if (entry.orderId in seenOrderIds) return@forEach
            val slice = entry.partnerSplits.find { it.partnerId == partnerId }
                ?: if (entry.partnerId == partnerId) {
                    PartnerOrderSplit(
                        partnerId = partnerId,
                        partnerName = entry.partnerName.ifBlank { partnerName },
                        grossAmount = entry.grossAmount,
                        adminCommissionAmount = entry.platformFeeAmount,
                        partnerNetAmount = entry.vendorPayoutAmount,
                        unitsCount = 1
                    )
                } else null
            if (slice != null) {
                val payout = payoutsByOrder[entry.orderId]
                rows.add(
                    PartnerEscrowTransactionRow(
                        orderId = entry.orderId,
                        partnerId = partnerId,
                        partnerName = slice.partnerName.ifBlank { partnerName },
                        customerName = entry.customerPhone.ifBlank { "Customer" },
                        itemsSummary = slice.itemsLabel.ifBlank { entry.note },
                        unitsCount = slice.unitsCount.coerceAtLeast(1),
                        grossAmount = slice.grossAmount,
                        adminCommissionAmount = slice.adminCommissionAmount,
                        partnerNetAmount = slice.partnerNetAmount,
                        escrowStatus = entry.status,
                        cashlessState = entry.cashlessState,
                        paymentModeLabel = entry.paymentMode,
                        paymentReference = entry.paymentReference,
                        payoutStatus = payout?.status ?: entry.status.name.lowercase(Locale.US),
                        payoutRef = payout?.paystackTransferRef.orEmpty(),
                        heldAt = entry.heldAt,
                        releaseAfterAt = entry.releaseAfterAt,
                        releasedAt = payout?.createdAt?.takeIf { it > 0L } ?: entry.releasedAt
                    )
                )
            }
        }

        val sortedRows = rows.sortedByDescending { maxOf(it.heldAt, it.releasedAt) }
        val nonCancelledRows = sortedRows.filter {
            it.escrowStatus != EscrowStatus.REFUNDED && it.cashlessState != CashlessEscrowState.REFUNDED
        }
        val lockedRows = nonCancelledRows.filter {
            it.escrowStatus == EscrowStatus.HELD ||
                it.escrowStatus == EscrowStatus.DELIVERY_CONFIRMED ||
                it.cashlessState == CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY ||
                it.cashlessState == CashlessEscrowState.IN_ESCROW_1HR_INSPECTION
        }
        val releasedRows = nonCancelledRows.filter {
            it.escrowStatus == EscrowStatus.RELEASED || it.cashlessState == CashlessEscrowState.RELEASED
        }
        val disputedRows = nonCancelledRows.filter {
            it.escrowStatus == EscrowStatus.DISPUTED || it.cashlessState == CashlessEscrowState.DISPUTED_HOLD
        }
        val refundedRows = sortedRows.filter {
            it.escrowStatus == EscrowStatus.REFUNDED || it.cashlessState == CashlessEscrowState.REFUNDED
        }
        val awaitingPaymentRows = nonCancelledRows.filter {
            it.payoutStatus == "awaiting_payment"
        }

        return PartnerEscrowDashboardSummary(
            partnerId = partnerId,
            partnerName = partnerName,
            subaccountCode = subaccountCode,
            recipientCode = recipientCode,
            totalOrdersCount = nonCancelledRows.size,
            totalUnitsSold = nonCancelledRows.sumOf { it.unitsCount },
            grossSalesNaira = nonCancelledRows.sumOf { it.grossAmount },
            adminCommissionNaira = nonCancelledRows.sumOf { it.adminCommissionAmount },
            lockedInEscrowNaira = lockedRows.sumOf { it.partnerNetAmount },
            releasedToPartnerNaira = releasedRows.sumOf { it.partnerNetAmount },
            disputedHoldNaira = disputedRows.sumOf { it.partnerNetAmount },
            refundedNaira = refundedRows.sumOf { it.grossAmount },
            awaitingPaymentNaira = awaitingPaymentRows.sumOf { it.partnerNetAmount },
            lastReleasedAt = releasedRows.maxOfOrNull { it.releasedAt } ?: 0L,
            transactions = sortedRows,
            payouts = payoutsForPartner.sortedByDescending { it.createdAt }
        )
    }

    fun getPartnerEscrowDashboardSummary(partnerId: String): PartnerEscrowDashboardSummary {
        if (partnerId.isBlank()) return PartnerEscrowDashboardSummary()
        val org = _partnerOrganizations.value.find { it.id == partnerId }
        val rule = _partnerSubaccountRules.value.find { it.partnerId == partnerId }
        val resolvedName = org?.businessName?.ifBlank { rule?.businessName.orEmpty() }
            ?: rule?.businessName.orEmpty().ifBlank { partnerId }
        return buildSummaryForPartner(
            partnerId = partnerId,
            partnerName = resolvedName,
            subaccountCode = rule?.subaccountCode?.ifBlank { org?.paystackSubaccountCode.orEmpty() }
                ?: org?.paystackSubaccountCode.orEmpty(),
            recipientCode = rule?.recipientCode?.ifBlank { org?.paystackRecipientCode.orEmpty() }
                ?: org?.paystackRecipientCode.orEmpty(),
            orders = allOrders.value,
            ledger = _escrowLedger.value,
            payouts = _escrowPayouts.value
        )
    }

    fun getAllPartnerEscrowSummaries(): List<PartnerEscrowDashboardSummary> {
        val orders = allOrders.value
        val ledger = _escrowLedger.value
        val payouts = _escrowPayouts.value

        val idToName = linkedMapOf<String, String>()
        _partnerOrganizations.value.forEach { org ->
            if (org.id.isNotBlank()) idToName[org.id] = org.businessName.ifBlank { org.id }
        }
        _partnerSubaccountRules.value.forEach { rule ->
            if (rule.partnerId.isNotBlank() && !idToName.containsKey(rule.partnerId)) {
                idToName[rule.partnerId] = rule.businessName.ifBlank { rule.partnerId }
            }
        }
        orders.forEach { ord ->
            resolvePartnerSplitsForOrder(ord).forEach { sp ->
                if (sp.partnerId.isNotBlank()) {
                    idToName.putIfAbsent(sp.partnerId, sp.partnerName.ifBlank { sp.partnerId })
                }
            }
            if (ord.partnerId.isNotBlank()) {
                idToName.putIfAbsent(ord.partnerId, ord.partnerName.ifBlank { ord.partnerId })
            }
        }
        ledger.forEach { e ->
            e.partnerSplits.forEach { sp ->
                if (sp.partnerId.isNotBlank()) {
                    idToName.putIfAbsent(sp.partnerId, sp.partnerName.ifBlank { sp.partnerId })
                }
            }
            if (e.partnerId.isNotBlank()) {
                idToName.putIfAbsent(e.partnerId, e.partnerName.ifBlank { e.partnerId })
            }
        }
        payouts.filter { it.partnerId.isNotBlank() }.forEach { p ->
            idToName.putIfAbsent(p.partnerId, p.partnerName.ifBlank { p.partnerId })
        }

        return idToName.map { (pid, pname) ->
            val org = _partnerOrganizations.value.find { it.id == pid }
            val rule = _partnerSubaccountRules.value.find { it.partnerId == pid }
            buildSummaryForPartner(
                partnerId = pid,
                partnerName = pname,
                subaccountCode = rule?.subaccountCode?.ifBlank { org?.paystackSubaccountCode.orEmpty() }
                    ?: org?.paystackSubaccountCode.orEmpty(),
                recipientCode = rule?.recipientCode?.ifBlank { org?.paystackRecipientCode.orEmpty() }
                    ?: org?.paystackRecipientCode.orEmpty(),
                orders = orders,
                ledger = ledger,
                payouts = payouts
            )
        }.sortedByDescending { it.grossSalesNaira + it.lockedInEscrowNaira + it.releasedToPartnerNaira }
    }

    fun getShoppappDirectEscrowSummary(): PartnerEscrowDashboardSummary {
        val orders = allOrders.value
        val ledger = _escrowLedger.value
        val payouts = _escrowPayouts.value
        val ledgerByOrder = ledger.associateBy { it.orderId }
        val adminPayouts = payouts.filter { it.recipientType.equals("ADMIN", ignoreCase = true) }
        val adminPayoutsByOrder = adminPayouts.associateBy { it.orderId }

        val rows = mutableListOf<PartnerEscrowTransactionRow>()
        val seenOrderIds = HashSet<String>()

        orders.forEach { ord ->
            val entry = ledgerByOrder[ord.orderId]
            val splits = entry?.partnerSplits?.ifEmpty { resolvePartnerSplitsForOrder(ord) }
                ?: resolvePartnerSplitsForOrder(ord)
            val totalPartnerNet = splits.sumOf { it.partnerNetAmount }
            val totalAdminCommission = splits.sumOf { it.adminCommissionAmount }
            val adminSliceTotal = (ord.totalAmount - totalPartnerNet).coerceAtLeast(0.0)
            if (adminSliceTotal <= 0.0 && ord.totalAmount > 0.0) return@forEach
            seenOrderIds.add(ord.orderId)

            val escrowStatus = entry?.status ?: ord.escrowStatus
            val cashlessState = entry?.cashlessState ?: ord.cashlessState
            val payout = adminPayoutsByOrder[ord.orderId]
            val heldAt = entry?.heldAt?.takeIf { it > 0L } ?: ord.createdAt
            val releasedAt = payout?.createdAt?.takeIf { it > 0L }
                ?: entry?.releasedAt?.takeIf { it > 0L }
                ?: ord.buyerConfirmedDeliveryAt.takeIf { it > 0L && escrowStatus == EscrowStatus.RELEASED }
                ?: 0L

            rows.add(
                PartnerEscrowTransactionRow(
                    orderId = ord.orderId,
                    partnerId = "SHOPPAPP_DIRECT",
                    partnerName = _storeProfile.value.storeName.ifBlank { "Shoppapp Direct & Commissions" },
                    customerName = ord.customerName,
                    itemsSummary = if (splits.isEmpty()) ord.itemsSummary else "Direct/Delivery + Partner Commission (${splits.size} partner split(s))",
                    unitsCount = 1,
                    grossAmount = ord.totalAmount,
                    adminCommissionAmount = totalAdminCommission,
                    partnerNetAmount = adminSliceTotal,
                    escrowStatus = escrowStatus,
                    cashlessState = cashlessState,
                    paymentModeLabel = ord.paymentMethod.title,
                    paymentReference = ord.paymentReference,
                    payoutStatus = payout?.status ?: when {
                        escrowStatus == EscrowStatus.RELEASED || cashlessState == CashlessEscrowState.RELEASED -> "released"
                        escrowStatus == EscrowStatus.REFUNDED || cashlessState == CashlessEscrowState.REFUNDED -> "refunded"
                        escrowStatus == EscrowStatus.DISPUTED || entry?.disputeFlag == true || ord.disputeFlag -> "disputed_hold"
                        ord.isCreditAlertConfirmed || escrowStatus == EscrowStatus.HELD || escrowStatus == EscrowStatus.DELIVERY_CONFIRMED -> "locked_in_escrow"
                        else -> "awaiting_payment"
                    },
                    payoutRef = payout?.paystackTransferRef.orEmpty(),
                    heldAt = heldAt,
                    releaseAfterAt = entry?.releaseAfterAt?.takeIf { it > 0L } ?: ord.escrowReleaseAt,
                    releasedAt = releasedAt
                )
            )
        }

        val nonCancelled = rows.filter {
            it.escrowStatus != EscrowStatus.REFUNDED && it.cashlessState != CashlessEscrowState.REFUNDED
        }
        val lockedRows = nonCancelled.filter {
            it.escrowStatus == EscrowStatus.HELD ||
                it.escrowStatus == EscrowStatus.DELIVERY_CONFIRMED ||
                it.cashlessState == CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY ||
                it.cashlessState == CashlessEscrowState.IN_ESCROW_1HR_INSPECTION
        }
        val releasedRows = nonCancelled.filter {
            it.escrowStatus == EscrowStatus.RELEASED || it.cashlessState == CashlessEscrowState.RELEASED
        }
        val disputedRows = nonCancelled.filter {
            it.escrowStatus == EscrowStatus.DISPUTED || it.cashlessState == CashlessEscrowState.DISPUTED_HOLD
        }

        return PartnerEscrowDashboardSummary(
            partnerId = "SHOPPAPP_DIRECT",
            partnerName = _storeProfile.value.storeName.ifBlank { "Shoppapp Direct & Commissions" },
            totalOrdersCount = nonCancelled.size,
            totalUnitsSold = nonCancelled.sumOf { it.unitsCount },
            grossSalesNaira = nonCancelled.sumOf { it.grossAmount },
            adminCommissionNaira = nonCancelled.sumOf { it.adminCommissionAmount },
            lockedInEscrowNaira = lockedRows.sumOf { it.partnerNetAmount },
            releasedToPartnerNaira = releasedRows.sumOf { it.partnerNetAmount },
            disputedHoldNaira = disputedRows.sumOf { it.partnerNetAmount },
            lastReleasedAt = releasedRows.maxOfOrNull { it.releasedAt } ?: 0L,
            transactions = rows.sortedByDescending { maxOf(it.heldAt, it.releasedAt) },
            payouts = adminPayouts.sortedByDescending { it.createdAt }
        )
    }

    fun computeAdminRealTimeEscrowMetrics(
        nowMs: Long = System.currentTimeMillis()
    ): com.example.ui.components.AdminRealTimeEscrowMetrics {
        val orders = allOrders.value
        val ledgerEntries = _escrowLedger.value
        val escrowPayouts = _escrowPayouts.value
        val byOrderId = ledgerEntries.associateBy { it.orderId }.toMutableMap()
        orders.filter {
            it.cashlessState != CashlessEscrowState.UNPAID ||
                it.escrowStatus != EscrowStatus.NONE ||
                it.paymentMethod == PaymentMethod.PAYSTACK ||
                it.paymentMethod == PaymentMethod.SAVED_CARD ||
                it.paymentMethod == PaymentMethod.WALLET
        }.forEach { ord ->
            val existing = byOrderId[ord.orderId]
            val resolvedSplits = existing?.partnerSplits?.ifEmpty { resolvePartnerSplitsForOrder(ord) }
                ?: resolvePartnerSplitsForOrder(ord)
            val amt = ord.escrowAmount.takeIf { it > 0.0 } ?: ord.totalAmount
            val partnerSplit = if (resolvedSplits.isNotEmpty()) {
                resolvedSplits.sumOf { it.partnerNetAmount }
            } else if (ord.partnerId.isNotBlank()) {
                ord.partnerNetPayout.coerceAtLeast(0.0)
            } else 0.0
            val adminSplit = (amt - partnerSplit).coerceAtLeast(0.0)
            val resolvedReleasedAt = existing?.releasedAt?.takeIf { it > 0L }
                ?: ord.buyerConfirmedDeliveryAt.takeIf {
                    it > 0L && (ord.escrowStatus == EscrowStatus.RELEASED || ord.cashlessState == CashlessEscrowState.RELEASED)
                } ?: 0L
            byOrderId[ord.orderId] = (existing ?: EscrowLedgerEntry(
                id = "ESC-${ord.orderId}",
                orderId = ord.orderId,
                customerId = ord.customerId.ifBlank { "guest" },
                customerPhone = ord.customerPhone,
                partnerId = ord.partnerId,
                partnerName = ord.partnerName,
                grossAmount = amt,
                platformFeeAmount = adminSplit,
                vendorPayoutAmount = partnerSplit,
                paymentReference = ord.paymentReference,
                paymentMode = ord.cashlessPaymentMode.title,
                cashlessState = ord.cashlessState,
                status = ord.escrowStatus,
                heldAt = ord.createdAt,
                releasedAt = resolvedReleasedAt,
                disputeFlag = ord.disputeFlag,
                partnerSplits = resolvedSplits
            )).copy(
                cashlessState = ord.cashlessState,
                status = ord.escrowStatus,
                releasedAt = resolvedReleasedAt,
                disputeFlag = ord.disputeFlag || existing?.disputeFlag == true,
                partnerSplits = resolvedSplits
            )
        }
        val combined = byOrderId.values.toList()
        val oneDayAgo = nowMs - 24L * 60L * 60L * 1000L
        val lockedList = combined.filter {
            (it.cashlessState == CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY ||
                it.cashlessState == CashlessEscrowState.IN_ESCROW_1HR_INSPECTION ||
                it.status == EscrowStatus.HELD ||
                it.status == EscrowStatus.DELIVERY_CONFIRMED) &&
                it.cashlessState != CashlessEscrowState.RELEASED &&
                it.status != EscrowStatus.RELEASED &&
                it.cashlessState != CashlessEscrowState.REFUNDED &&
                it.status != EscrowStatus.REFUNDED &&
                !it.disputeFlag &&
                it.cashlessState != CashlessEscrowState.DISPUTED_HOLD
        }
        val inspList = combined.filter {
            it.cashlessState == CashlessEscrowState.IN_ESCROW_1HR_INSPECTION &&
                it.status != EscrowStatus.RELEASED &&
                it.status != EscrowStatus.REFUNDED
        }
        val releasedEntries = combined.filter {
            it.cashlessState == CashlessEscrowState.RELEASED || it.status == EscrowStatus.RELEASED
        }
        val releasedTodayList = releasedEntries.filter { it.releasedAt == 0L || it.releasedAt >= oneDayAgo }
        val disputeList = combined.filter {
            (it.cashlessState == CashlessEscrowState.DISPUTED_HOLD || it.status == EscrowStatus.DISPUTED || it.disputeFlag) &&
                it.cashlessState != CashlessEscrowState.REFUNDED &&
                it.status != EscrowStatus.REFUNDED &&
                it.cashlessState != CashlessEscrowState.RELEASED &&
                it.status != EscrowStatus.RELEASED
        }
        val lockedNaira = lockedList.sumOf { it.grossAmount }
        val disputeNaira = disputeList.sumOf { it.grossAmount }
        val partnerDisbursed = escrowPayouts.filter { it.recipientType == "PARTNER" && it.status == "success" }
            .sumOf { it.amountNaira }.takeIf { it > 0.0 }
            ?: releasedEntries.sumOf { it.vendorPayoutAmount }
        val adminEarned = escrowPayouts.filter { it.recipientType == "ADMIN" && it.status == "success" }
            .sumOf { it.amountNaira }.takeIf { it > 0.0 }
            ?: combined.filter { it.cashlessState != CashlessEscrowState.REFUNDED && it.status != EscrowStatus.REFUNDED }
                .sumOf { it.platformFeeAmount }
        return com.example.ui.components.AdminRealTimeEscrowMetrics(
            lockedInEscrowNaira = lockedNaira,
            lockedCount = lockedList.size,
            oneHourInspectionNaira = inspList.sumOf { it.grossAmount },
            inspectionCount = inspList.size,
            autoReleasedTodayNaira = releasedTodayList.sumOf { it.grossAmount },
            releasedCount = releasedEntries.size,
            adminNetSplitEarnedNaira = adminEarned,
            partnerSplitsDisbursedNaira = partnerDisbursed,
            activeDisputesNaira = disputeNaira,
            disputesCount = disputeList.size,
            balanceLeftInEscrowNaira = lockedNaira + disputeNaira,
            totalReleasedAllTimeNaira = releasedEntries.sumOf { it.grossAmount }
        )
    }

    fun formatYmdHm(timestampMillis: Long): String {
        if (timestampMillis <= 0L) return "Pending"
        return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(timestampMillis))
    }

    fun formatYmd(timestampMillis: Long): String {
        val safe = timestampMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(safe))
    }

    fun computeCustomerEscrowSummaries(): List<CustomerEscrowSummaryRow> {
        val ordersById = allOrders.value.associateBy { it.orderId }
        val combined = _escrowLedger.value.associateBy { it.orderId }.toMutableMap()
        allOrders.value.filter { ord ->
            ord.status != OrderStatus.CANCELLED &&
                (ord.cashlessState != CashlessEscrowState.UNPAID ||
                    ord.escrowStatus != EscrowStatus.NONE ||
                    ord.isCreditAlertConfirmed)
        }.forEach { ord ->
            if (!combined.containsKey(ord.orderId)) {
                val splits = resolvePartnerSplitsForOrder(ord)
                val partnerNet = if (splits.isNotEmpty()) splits.sumOf { it.partnerNetAmount }
                else if (ord.partnerId.isNotBlank()) ord.partnerNetPayout.coerceAtLeast(0.0) else 0.0
                val adminNet = (ord.totalAmount - partnerNet).coerceAtLeast(0.0)
                combined[ord.orderId] = EscrowLedgerEntry(
                    id = "ESC-${ord.orderId}",
                    orderId = ord.orderId,
                    customerId = ord.customerId.ifBlank { ord.customerPhone.ifBlank { ord.customerName } },
                    customerPhone = ord.customerPhone,
                    partnerId = ord.partnerId,
                    partnerName = ord.partnerName,
                    grossAmount = ord.escrowAmount.takeIf { it > 0.0 } ?: ord.totalAmount,
                    platformFeeAmount = adminNet,
                    vendorPayoutAmount = partnerNet,
                    paymentReference = ord.paymentReference,
                    paymentMode = ord.cashlessPaymentMode.title,
                    cashlessState = ord.cashlessState,
                    status = ord.escrowStatus,
                    heldAt = ord.createdAt,
                    releasedAt = ord.buyerConfirmedDeliveryAt.takeIf {
                        ord.escrowStatus == EscrowStatus.RELEASED || ord.cashlessState == CashlessEscrowState.RELEASED
                    } ?: 0L,
                    disputeFlag = ord.disputeFlag,
                    partnerSplits = splits
                )
            }
        }

        val grouped = combined.values.groupBy { entry ->
            val ord = ordersById[entry.orderId]
            val phone = entry.customerPhone.ifBlank { ord?.customerPhone.orEmpty() }
            val cid = entry.customerId.ifBlank { ord?.customerId.orEmpty() }
            cid.ifBlank { phone }.ifBlank { ord?.customerName ?: "guest" }
        }

        return grouped.map { (key, entries) ->
            val firstOrd = entries.firstNotNullOfOrNull { ordersById[it.orderId] }
            val custName = firstOrd?.customerName?.ifBlank { "Customer" } ?: "Customer"
            val custPhone = entries.firstNotNullOfOrNull { it.customerPhone.ifBlank { null } }
                ?: firstOrd?.customerPhone.orEmpty()

            val ongoingEntries = entries.filter {
                it.status != EscrowStatus.RELEASED &&
                    it.cashlessState != CashlessEscrowState.RELEASED &&
                    it.status != EscrowStatus.REFUNDED &&
                    it.cashlessState != CashlessEscrowState.REFUNDED
            }
            val releasedEntries = entries.filter {
                it.status == EscrowStatus.RELEASED || it.cashlessState == CashlessEscrowState.RELEASED
            }
            val refundedEntries = entries.filter {
                it.status == EscrowStatus.REFUNDED || it.cashlessState == CashlessEscrowState.REFUNDED
            }

            val txSummaries = entries.sortedByDescending { maxOf(it.heldAt, it.releasedAt, it.refundedAt) }
                .map { e ->
                    val stage = when {
                        e.status == EscrowStatus.REFUNDED || e.cashlessState == CashlessEscrowState.REFUNDED -> "Refunded"
                        e.status == EscrowStatus.RELEASED || e.cashlessState == CashlessEscrowState.RELEASED -> "Released"
                        e.status == EscrowStatus.DISPUTED || e.cashlessState == CashlessEscrowState.DISPUTED_HOLD || e.disputeFlag -> "Disputed Hold"
                        e.cashlessState == CashlessEscrowState.IN_ESCROW_1HR_INSPECTION -> "1-Hr Inspection"
                        else -> "Ongoing Lock"
                    }
                    val ts = maxOf(e.refundedAt, e.releasedAt, e.deliveredAt, e.heldAt)
                    CustomerEscrowTxSummary(
                        orderId = e.orderId,
                        stageLabel = stage,
                        paymentChannel = e.paymentMode.ifBlank { "Paystack" },
                        grossAmountNaira = e.grossAmount,
                        adminProfitNaira = e.platformFeeAmount,
                        partnerPayoutNaira = e.vendorPayoutAmount,
                        timestampMillis = ts,
                        timestampFormatted = formatYmdHm(ts),
                        releasedAtFormatted = if (e.releasedAt > 0L) formatYmdHm(e.releasedAt) else "",
                        reference = e.paymentReference
                    )
                }

            val latestTs = txSummaries.maxOfOrNull { it.timestampMillis } ?: 0L
            val ongoingAmt = ongoingEntries.sumOf { it.grossAmount }
            CustomerEscrowSummaryRow(
                customerKey = key,
                customerName = custName,
                customerPhone = custPhone,
                transactionCount = txSummaries.size,
                ongoingEscrowNaira = ongoingAmt,
                releasedNaira = releasedEntries.sumOf { it.grossAmount },
                refundedNaira = refundedEntries.sumOf { it.grossAmount },
                remainingEscrowBalanceNaira = ongoingAmt,
                latestActivityMillis = latestTs,
                latestTimestampFormatted = formatYmdHm(latestTs),
                transactions = txSummaries
            )
        }.sortedByDescending { it.latestActivityMillis }
    }

    fun computeDailySalesAggregates(
        dateYmd: String? = formatYmd(System.currentTimeMillis())
    ): DailySalesAggregateReport {
        val targetDate = dateYmd?.trim().orEmpty()
        val dayOrders = allOrders.value.filter { ord ->
            ord.status != OrderStatus.CANCELLED &&
                (targetDate.isBlank() || formatYmd(ord.createdAt) == targetDate)
        }
        val grouped = dayOrders.groupBy { ord ->
            ord.customerId.ifBlank { ord.customerPhone.ifBlank { ord.customerName.ifBlank { "guest" } } }
        }
        val rows = grouped.map { (key, ords) ->
            val totalNaira = ords.sumOf { it.totalAmount }
            val adminShare = ords.sumOf { ord ->
                val splits = resolvePartnerSplitsForOrder(ord)
                if (splits.isNotEmpty()) splits.sumOf { it.adminCommissionAmount }
                else if (ord.partnerId.isNotBlank()) (ord.totalAmount - ord.partnerNetPayout).coerceAtLeast(0.0)
                else ord.profit.coerceAtLeast(totalNaira * 0.10)
            }
            val partnerShare = (totalNaira - adminShare).coerceAtLeast(0.0)
            val latestTs = ords.maxOfOrNull { it.createdAt } ?: 0L
            DailySalesCustomerAggregate(
                dateYmd = targetDate.ifBlank { "All Dates" },
                customerKey = key,
                customerName = ords.first().customerName.ifBlank { "Guest Shopper" },
                customerPhone = ords.first().customerPhone,
                orderCount = ords.size,
                dailyTotalNaira = totalNaira,
                paystackAdminProfitNaira = adminShare,
                partnerPayoutShareNaira = partnerShare,
                latestTimestampMillis = latestTs,
                latestOrderTimeFormatted = formatYmdHm(latestTs)
            )
        }.sortedByDescending { it.dailyTotalNaira }
        val aggregateTotal = rows.sumOf { it.dailyTotalNaira }
        val adminProfitTotal = rows.sumOf { it.paystackAdminProfitNaira }
        val partnerShareTotal = rows.sumOf { it.partnerPayoutShareNaira }
        return DailySalesAggregateReport(
            dateYmd = targetDate.ifBlank { "All Dates" },
            totalDailySalesAllCustomers = aggregateTotal,
            expectedNextDayPaystackSplitTotal = aggregateTotal,
            adminTenPercentProfitTotal = adminProfitTotal,
            partnerNetShareTotal = partnerShareTotal,
            orderCount = dayOrders.size,
            perCustomerSales = rows
        )
    }
}

