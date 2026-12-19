package com.example

import android.app.Application
import android.os.Looper
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.CartItem
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.ProductCategory
import com.example.data.model.ProductColor
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LoyaltyOfferAndCatalogQrTest {

    private lateinit var app: Application
    private lateinit var viewModel: MainViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("depros_admin_settings", android.content.Context.MODE_PRIVATE)
            .edit().clear().commit()
        viewModel = MainViewModel(app)
        pumpLooper()
    }

    @After
    fun tearDown() {
        try {
            viewModel.endLiveCall()
        } catch (_: Exception) {}
        try {
            viewModel.viewModelScope.cancel()
        } catch (_: Exception) {}
        com.example.data.local.DeprosDatabase.resetInstanceForTests(app)
    }

    private fun pumpLooper() = runBlocking {
        repeat(8) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(35)
        }
    }

    @Test
    fun regularCustomerLoyaltyOffer_activatesAndDeductsOnFifthPatronageWithin60Days() = runBlocking {
        val blackColor = ProductColor("Black", "#000000")
        val shoeProduct = Product(
            id = "prod-shoe-1",
            title = "Odiya Luxury Runner",
            category = ProductCategory.SHOES.displayName,
            brand = "ODIYA",
            availableSizes = listOf("42"),
            availableColors = listOf(blackColor),
            basePrice = 110_000.0,
            costPrice = 65_000.0,
            stockQuantity = 15,
            imageUrl = "",
            description = "Premium sneaker"
        )
        val phone = "08012345678"
        val now = System.currentTimeMillis()
        viewModel.repository.saveProduct(shoeProduct)
        pumpLooper()

        // Admin configures and activates 5-visit / 60-day / ₦100,000 loyalty offer scoped to Shoes
        viewModel.updateAdminLoyaltyOfferConfig(
            isActive = true,
            title = "Regular Buyer ₦2,500 Reward",
            designatedCategory = ProductCategory.SHOES.displayName,
            minPatronages = 5,
            windowDays = 60,
            minRecurrentCheckoutAmount = 100_000.0,
            rewardPerPatronage = 500.0,
            claimableTotalReward = 2_500.0
        )

        // Create 4 qualifying prior orders (>= ₦100,000, within 60 days, matching category)
        val priorIds = (1..4).map { idx ->
            val ordId = "ORD-PRIOR-$idx"
            viewModel.repository.createOrder(
                Order(
                    orderId = ordId,
                    customerId = "cust-loyalty-1",
                    customerName = "Amina Bello",
                    customerEmail = "",
                    customerPhone = phone,
                    deliveryAddress = "14 Admiralty Way, Lekki",
                    itemsSummary = "1x Odiya Luxury Runner (ODIYA, 42, Black) - ₦110000",
                    totalAmount = 110_000.0,
                    paymentMethod = PaymentMethod.OPAY,
                    paymentAccount = "OPay 9012345678",
                    paymentReference = "REF-$idx",
                    senderName = "Amina Bello",
                    status = OrderStatus.CONFIRMED,
                    createdAt = now - (idx * 7L * 86_400_000L)
                )
            )
            ordId
        }
        pumpLooper()

        val cartItems = listOf(
            CartItem(
                product = shoeProduct,
                selectedBrand = "ODIYA",
                selectedSize = "42",
                selectedColor = blackColor,
                quantity = 1,
                unitPrice = 110_000.0
            )
        )

        // Evaluate 5th checkout -> Claim Box MUST activate for ₦2,500
        val status = viewModel.evaluateCustomerLoyaltyOffer(
            customerPhone = phone,
            customerName = "Amina Bello",
            cartItems = cartItems,
            currentCheckoutSubtotalBeforeLoyalty = 110_000.0,
            nowMillis = now
        )
        assertTrue(status.isClaimBoxActivated)
        assertEquals(2_500.0, status.claimableAmount, 0.01)
        assertEquals(4, status.qualifyingPriorVisitsInWindow)
        assertEquals(priorIds.sorted(), status.qualifyingPriorOrderIds.sorted())

        // Wrong category should NOT activate
        val electronicsCart = listOf(
            cartItems.first().copy(
                product = shoeProduct.copy(id = "prod-elec-1", title = "Smart Earbuds", category = ProductCategory.ELECTRONICS.displayName)
            )
        )
        val wrongCatStatus = viewModel.evaluateCustomerLoyaltyOffer(
            customerPhone = phone,
            customerName = "Amina Bello",
            cartItems = electronicsCart,
            currentCheckoutSubtotalBeforeLoyalty = 110_000.0,
            nowMillis = now
        )
        assertFalse(wrongCatStatus.isClaimBoxActivated)

        // Add shoe product to cart and place 5th order claiming the ₦2,500 reward
        viewModel.addToCart(shoeProduct) { _, _ -> }
        var createdOrder: Order? = null
        viewModel.placeOrder(
            customerName = "Amina Bello",
            customerEmail = "",
            customerPhone = phone,
            deliveryAddress = "14 Admiralty Way, Lekki",
            paymentMethod = PaymentMethod.OPAY,
            paymentAccountOrTerminal = "OPay 9012345678",
            paymentReference = "REF-5",
            senderName = "Amina Bello",
            deliveryConditionTitle = "Standard Delivery",
            deliveryFeeAmount = 0.0,
            loyaltyDiscountAmount = 2_500.0,
            specialLoyaltyOfferClaimed = true,
            specialLoyaltyPriorOrderIds = status.qualifyingPriorOrderIds,
            onSuccess = { createdOrder = it },
            onFailure = {}
        )
        pumpLooper()

        assertEquals(107_500.0, createdOrder?.totalAmount ?: 0.0, 0.01)

        // After claiming, those 4 prior orders + the 5th order are consumed so 6th checkout resets
        val afterClaimStatus = viewModel.evaluateCustomerLoyaltyOffer(
            customerPhone = phone,
            customerName = "Amina Bello",
            cartItems = cartItems,
            currentCheckoutSubtotalBeforeLoyalty = 110_000.0,
            nowMillis = now + 10_000L
        )
        assertFalse(afterClaimStatus.isClaimBoxActivated)
        assertEquals(0, afterClaimStatus.qualifyingPriorVisitsInWindow)
    }

    @Test
    fun catalogShareLink_and_customerPreOrderDestination_workProperly() {
        val link = viewModel.buildCatalogShareLink(
            baseShareUrl = "https://deprosman-1.github.io/shopping-247-app/",
            category = "Shoes",
            query = "Air Max"
        )
        assertTrue(link.contains("open_app=1"))
        assertTrue(link.contains("cat=Shoes"))
        assertTrue(link.contains("q=Air+Max"))

        viewModel.openCustomerAccountShortcut(CustomerAccountDestination.PRE_ORDER)
        assertEquals(AppScreen.AUTH, viewModel.currentScreen.value)
        assertEquals(CustomerAccountDestination.PRE_ORDER, viewModel.customerAccountDestination.value)
    }

    @Test
    fun regularCustomerLoyaltyOffer_reflectsCustomAdminRulesDynamicallyInCheckoutStatus() = runBlocking {
        val sampleProduct = Product(
            id = "prod-dyn-loyalty-1",
            title = "Classic Linen Shirt",
            category = ProductCategory.CLOTHES.displayName,
            brand = "ODIYA",
            availableSizes = listOf("L"),
            availableColors = listOf(ProductColor("White", "#FFFFFF")),
            basePrice = 40_000.0,
            costPrice = 20_000.0,
            stockQuantity = 10,
            imageUrl = "",
            description = "Linen shirt"
        )
        viewModel.updateAdminLoyaltyOfferConfig(
            isActive = true,
            title = "VIP Clothes Loyalty",
            designatedCategory = ProductCategory.CLOTHES.displayName,
            minPatronages = 3,
            windowDays = 30,
            minRecurrentCheckoutAmount = 50_000.0,
            rewardPerPatronage = 1_000.0,
            claimableTotalReward = 3_000.0
        )

        val cartItems = listOf(
            CartItem(
                product = sampleProduct,
                selectedBrand = "ODIYA",
                selectedSize = "L",
                selectedColor = ProductColor("White", "#FFFFFF"),
                quantity = 1,
                unitPrice = 40_000.0
            )
        )
        val belowMinStatus = viewModel.evaluateCustomerLoyaltyOffer(
            customerPhone = "08055556666",
            customerName = "Kemi",
            cartItems = cartItems,
            currentCheckoutSubtotalBeforeLoyalty = 40_000.0
        )
        assertFalse(belowMinStatus.minAmountMet)
        assertFalse(belowMinStatus.isClaimBoxActivated)
        assertTrue(belowMinStatus.statusDetail.contains("50000"))
        assertTrue(belowMinStatus.statusDetail.contains("1000"))
        assertTrue(belowMinStatus.statusDetail.contains("3000"))
        assertTrue(belowMinStatus.statusDetail.contains("3-visit"))
        assertFalse(belowMinStatus.statusDetail.contains("5th-visit"))
    }

    @Test
    fun loyaltyVisitProgressBar_percentageScalesWithVisitsAndUnlocksAt100OnlyWhenFullyQualified() = runBlocking {
        val blackColor = ProductColor("Black", "#000000")
        val shoeProduct = Product(
            id = "prod-bar-shoe-1",
            title = "Bar Progress Sneaker",
            category = ProductCategory.SHOES.displayName,
            brand = "ODIYA",
            availableSizes = listOf("42"),
            availableColors = listOf(blackColor),
            basePrice = 110_000.0,
            costPrice = 65_000.0,
            stockQuantity = 20,
            imageUrl = "",
            description = "Sneaker for progress bar test"
        )
        val phone = "08099990000"
        val now = System.currentTimeMillis()
        viewModel.repository.saveProduct(shoeProduct)
        pumpLooper()

        viewModel.updateAdminLoyaltyOfferConfig(
            isActive = true,
            title = "Regular Visit Reward",
            designatedCategory = ProductCategory.SHOES.displayName,
            minPatronages = 5,
            windowDays = 60,
            minRecurrentCheckoutAmount = 100_000.0,
            rewardPerPatronage = 500.0,
            claimableTotalReward = 2_500.0
        )

        val qualifyingCart = listOf(
            CartItem(
                product = shoeProduct,
                selectedBrand = "ODIYA",
                selectedSize = "42",
                selectedColor = blackColor,
                quantity = 1,
                unitPrice = 110_000.0
            )
        )
        val belowMinCart = listOf(
            qualifyingCart.first().copy(unitPrice = 40_000.0)
        )

        // 0/5 visits (below minimum checkout) -> 0%
        val zeroStatus = viewModel.evaluateCustomerLoyaltyOffer(
            customerPhone = phone,
            customerName = "Chidi",
            cartItems = belowMinCart,
            currentCheckoutSubtotalBeforeLoyalty = 40_000.0,
            nowMillis = now
        )
        assertFalse(zeroStatus.isClaimBoxActivated)
        assertEquals(0, com.example.ui.components.computeLoyaltyBarPercent(zeroStatus))

        fun addPriorOrder(idx: Int) = runBlocking {
            viewModel.repository.createOrder(
                Order(
                    orderId = "ORD-BAR-$idx",
                    customerId = "cust-bar-1",
                    customerName = "Chidi",
                    customerEmail = "",
                    customerPhone = phone,
                    deliveryAddress = "Lekki Phase 1",
                    itemsSummary = "1x Bar Progress Sneaker - ₦110000",
                    totalAmount = 110_000.0,
                    paymentMethod = PaymentMethod.OPAY,
                    paymentAccount = "OPay 9012345678",
                    paymentReference = "REF-BAR-$idx",
                    senderName = "Chidi",
                    status = OrderStatus.CONFIRMED,
                    createdAt = now - (idx * 5L * 86_400_000L)
                )
            )
        }

        // 1 prior + 1 eligible current = 2/5 visits -> 40%
        addPriorOrder(1)
        pumpLooper()
        val twoVisitsStatus = viewModel.evaluateCustomerLoyaltyOffer(
            customerPhone = phone,
            customerName = "Chidi",
            cartItems = qualifyingCart,
            currentCheckoutSubtotalBeforeLoyalty = 110_000.0,
            nowMillis = now
        )
        assertFalse(twoVisitsStatus.isClaimBoxActivated)
        assertEquals(40, com.example.ui.components.computeLoyaltyBarPercent(twoVisitsStatus))

        // 3 prior + 1 eligible current = 4/5 visits -> 80%
        addPriorOrder(2)
        addPriorOrder(3)
        pumpLooper()
        val fourVisitsStatus = viewModel.evaluateCustomerLoyaltyOffer(
            customerPhone = phone,
            customerName = "Chidi",
            cartItems = qualifyingCart,
            currentCheckoutSubtotalBeforeLoyalty = 110_000.0,
            nowMillis = now
        )
        assertFalse(fourVisitsStatus.isClaimBoxActivated)
        assertEquals(80, com.example.ui.components.computeLoyaltyBarPercent(fourVisitsStatus))

        // 4 prior + 1 eligible current (5/5 visits, checkout >= ₦100,000) -> 100% & CLAIM unlocked
        addPriorOrder(4)
        pumpLooper()
        val unlockedStatus = viewModel.evaluateCustomerLoyaltyOffer(
            customerPhone = phone,
            customerName = "Chidi",
            cartItems = qualifyingCart,
            currentCheckoutSubtotalBeforeLoyalty = 110_000.0,
            nowMillis = now
        )
        assertTrue(unlockedStatus.isClaimBoxActivated)
        assertEquals(100, com.example.ui.components.computeLoyaltyBarPercent(unlockedStatus))

        // 5 prior visits met, but current checkout below minimum -> capped at 95% and NOT claimable
        addPriorOrder(5)
        pumpLooper()
        val belowMinWithVisitsStatus = viewModel.evaluateCustomerLoyaltyOffer(
            customerPhone = phone,
            customerName = "Chidi",
            cartItems = belowMinCart,
            currentCheckoutSubtotalBeforeLoyalty = 40_000.0,
            nowMillis = now
        )
        assertFalse(belowMinWithVisitsStatus.isClaimBoxActivated)
        assertEquals(95, com.example.ui.components.computeLoyaltyBarPercent(belowMinWithVisitsStatus))
    }
}

