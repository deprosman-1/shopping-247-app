package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DeprosDatabase
import com.example.data.local.OrderEntity
import com.example.data.model.CashlessPaymentMode
import com.example.data.model.Order
import com.example.data.model.OrderSavingsBreakdown
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.ProductColor
import com.example.data.model.ProductVariantPrice
import com.example.data.model.SubstitutedItemSnapshot
import com.example.data.model.SubstitutedOrderItem
import com.example.ui.components.StorefrontSubstitutionDialog
import com.example.ui.theme.MyApplicationTheme
import com.example.util.OrderSlipFormatter
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w480dp-h1800dp")
class SubstitutionFullDetailsAndSavingsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var viewModel: MainViewModel

    @Before
    fun setup() = runBlocking {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("smartshop_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        viewModel = MainViewModel(app)
        repeat(8) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(30)
        }
    }

    @After
    fun tearDown() {
        try {
            viewModel.viewModelScope.cancel()
        } catch (_: Exception) {
        }
    }

    @Test
    fun calculateUndiscountedPrice_preservesPrePromoVariantPrice() {
        val sneaker = Product(
            id = "prod-snk-1",
            title = "Velocity Runner",
            category = "SHOES",
            brand = "ODIYA",
            availableBrands = listOf("ODIYA", "LUXE Pro"),
            availableSizes = listOf("40", "42"),
            availableColors = listOf(
                ProductColor("Crimson", "#DC2626"),
                ProductColor("Obsidian", "#111827")
            ),
            basePrice = 30_000.0,
            discountPercent = 20,
            stockQuantity = 8,
            imageUrl = "https://cdn.example.com/default.jpg",
            description = "Performance running shoe",
            variantPrices = listOf(
                ProductVariantPrice(
                    brand = "LUXE Pro",
                    size = "42",
                    colorName = "Obsidian",
                    amount = 40_000.0,
                    colorHex = "#111827",
                    imageUrl = "https://cdn.example.com/luxe-42-obsidian.jpg"
                )
            )
        )

        val rawPrice = sneaker.calculateUndiscountedPrice("LUXE Pro", "42", "Obsidian")
        val promoPrice = sneaker.calculatePrice("LUXE Pro", "42", selectedColor = "Obsidian")
        assertEquals(40_000.0, rawPrice, 0.01)
        assertEquals(32_000.0, promoPrice, 0.01)
        assertEquals(
            "https://cdn.example.com/luxe-42-obsidian.jpg",
            sneaker.resolveColorImageUrl("Obsidian", "LUXE Pro", "42")
        )
    }

    @Test
    fun orderSavingsBreakdown_preservesPromoCouponLoyaltyAndBargainWithoutDoubleCounting() {
        val initial = OrderSavingsBreakdown(
            productPromoDiscountAmount = 4_000.0,
            appliedCouponCode = "WELCOME10",
            couponDiscountAmount = 2_000.0,
            loyaltyDiscountAmount = 1_500.0,
            loyaltyOfferLabel = "Gold Loyalty (5%)",
            bargainDiscountAmount = 1_000.0,
            initialSubtotalBeforeDiscounts = 40_000.0,
            initialMerchandiseSubtotal = 36_000.0,
            deliveryFeeAmount = 3_000.0,
            vatAmount = 1_500.0
        )

        // Case A: Replacement item has NO built-in promo -> full ₦4,000 carried over
        val previewNoNewPromo = initial.computeAdjustedPayable(
            newProductsSubtotal = 50_000.0,
            newProductsPromoSavings = 0.0
        )
        assertEquals(4_000.0, previewNoNewPromo.carriedProductPromoDiscount, 0.01)
        assertEquals(2_000.0, previewNoNewPromo.appliedCouponDiscount, 0.01)
        assertEquals(1_500.0, previewNoNewPromo.appliedLoyaltyDiscount, 0.01)
        assertEquals(1_000.0, previewNoNewPromo.appliedBargainDiscount, 0.01)
        // 50,000 - 4,000 - 2,000 - 1,500 - 1,000 + 3,000 + 1,500 = 46,000
        assertEquals(46_000.0, previewNoNewPromo.finalPayable, 0.01)

        // Case B: Replacement item already has ₦6,000 promo -> carried product promo = 0 (no double counting)
        val previewLargerNewPromo = initial.computeAdjustedPayable(
            newProductsSubtotal = 50_000.0,
            newProductsPromoSavings = 6_000.0
        )
        assertEquals(0.0, previewLargerNewPromo.carriedProductPromoDiscount, 0.01)
        assertEquals(2_000.0, previewLargerNewPromo.appliedCouponDiscount, 0.01)
        assertEquals(1_500.0, previewLargerNewPromo.appliedLoyaltyDiscount, 0.01)
        assertEquals(1_000.0, previewLargerNewPromo.appliedBargainDiscount, 0.01)
        // 50,000 - 0 - 2,000 - 1,500 - 1,000 + 3,000 + 1,500 = 50,000
        assertEquals(50_000.0, previewLargerNewPromo.finalPayable, 0.01)

        // JSON roundtrip check
        val decoded = OrderSavingsBreakdown.fromJsonString(initial.toJsonString())
        assertEquals(initial, decoded)

        // Legacy text parse check
        val parsed = OrderSavingsBreakdown.parseLegacyFromText(
            "[Coupon: VIP15 (-₦2,500)] [Regular Customer Loyalty (-₦1,200)] [Bargain: -₦800] [Promo: -₦3,500]"
        )
        assertEquals("VIP15", parsed.appliedCouponCode)
        assertEquals(2_500.0, parsed.couponDiscountAmount, 0.01)
        assertEquals(1_200.0, parsed.loyaltyDiscountAmount, 0.01)
        assertEquals(800.0, parsed.bargainDiscountAmount, 0.01)
        assertEquals(3_500.0, parsed.productPromoDiscountAmount, 0.01)
    }

    @Test
    fun substituteOrder_replacesAllProductDetailsAndCarriesOverAllEarningsAndParsesCleanly() = runBlocking {
        val dao = DeprosDatabase.getDatabase(app).dao()
        val now = System.currentTimeMillis()
        val oid = "ORD-FULL-SUB-1"

        dao.insertOrder(
            OrderEntity(
                orderId = oid,
                customerId = "cust-full",
                customerName = "Chinedu Obi",
                customerEmail = "chinedu@example.com",
                customerPhone = "08091234567",
                deliveryAddress = "22 Admiralty Way, Lekki [Delivery: Express Doorstep (₦2,500)]",
                itemsSummary = "1x Old Shirt @ ₦20,000 each = ₦20,000",
                totalAmount = 16_000.0,
                profit = 4_000.0,
                paymentMethod = PaymentMethod.CASH_ON_DELIVERY.name,
                paymentAccount = "Generate Doorstep 1-Time Account",
                paymentReference = "POA-ORIG-1",
                senderName = "Chinedu Obi",
                status = OrderStatus.PENDING_VERIFICATION.name,
                createdAt = now - 5 * 60_000L,
                verificationNote = "Initial order [Promo: -₦2,000] [Coupon: SAVE15 (-₦1,500)] [Regular Customer Loyalty (-₦1,000)] [Bargain: -₦2,000]"
            )
        )
        repeat(10) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(30)
        }

        val jacket = Product(
            id = "p-jkt-1",
            title = "Heritage Suede Jacket",
            category = "CLOTHES",
            brand = "ODIYA",
            availableBrands = listOf("ODIYA", "ATELIER"),
            availableSizes = listOf("M", "XL"),
            availableColors = listOf(
                ProductColor("Sand", "#D6C5A9"),
                ProductColor("Emerald", "#047857")
            ),
            basePrice = 20_000.0,
            costPrice = 11_000.0,
            discountPercent = 10,
            stockQuantity = 10,
            imageUrl = "https://cdn.example.com/jacket-default.jpg",
            description = "Tailored suede jacket",
            variantPrices = listOf(
                ProductVariantPrice(
                    brand = "ATELIER",
                    size = "XL",
                    colorName = "Emerald",
                    amount = 25_000.0,
                    colorHex = "#047857",
                    imageUrl = "https://cdn.example.com/jacket-atelier-xl-emerald.jpg"
                )
            )
        )
        val cap = Product(
            id = "p-cap-2",
            title = "Signature Wool Cap",
            category = "ACCESSORIES",
            brand = "LUXE",
            availableSizes = listOf("Standard"),
            availableColors = listOf(ProductColor("Charcoal", "#374151")),
            basePrice = 5_000.0,
            costPrice = 2_500.0,
            stockQuantity = 12,
            imageUrl = "https://cdn.example.com/cap-charcoal.jpg",
            description = "Classic wool cap"
        )

        val subItems = listOf(
            SubstitutedOrderItem(
                product = jacket,
                quantity = 2,
                selectedBrand = "ATELIER",
                selectedSize = "XL",
                selectedColor = "Emerald"
            ),
            SubstitutedOrderItem(
                product = cap,
                quantity = 1,
                selectedBrand = "LUXE",
                selectedSize = "Standard",
                selectedColor = "Charcoal"
            )
        )

        var ok = false
        var msg = ""
        viewModel.substituteOrModifyOrderWithinOneHour(
            orderId = oid,
            substituteItems = subItems,
            note = "Call before arrival"
        ) { success, resultMsg ->
            ok = success
            msg = resultMsg
        }
        repeat(12) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(35)
        }
        assertTrue("Substitution should succeed: $msg", ok)

        val updated = viewModel.allOrders.value.first { it.orderId == oid }
        assertTrue(updated.isSubstituted)
        assertTrue(updated.substitutedAtMs > 0L)
        assertEquals(2, updated.orderLineSnapshots.size)

        val jacketSnap = updated.orderLineSnapshots.first { it.productId == "p-jkt-1" }
        assertEquals("ATELIER", jacketSnap.brand)
        assertEquals("XL", jacketSnap.size)
        assertEquals("Emerald", jacketSnap.colorName)
        assertEquals("#047857", jacketSnap.colorHex)
        assertEquals("https://cdn.example.com/jacket-atelier-xl-emerald.jpg", jacketSnap.imageUrl)
        assertEquals(2, jacketSnap.quantity)
        assertEquals(25_000.0, jacketSnap.originalUnitPrice, 0.01)
        assertEquals(22_500.0, jacketSnap.unitPrice, 0.01)
        assertEquals(10, jacketSnap.discountPercent)
        assertTrue(jacketSnap.isSubstituted)

        // Jacket promo savings = 2 * (25,000 - 22,500) = 5,000 (> initial 2,000 promo -> carried product promo = 0)
        // New merchandise subtotal = (2 * 22,500) + 5,000 = 50,000
        // Minus preserved coupon (1,500), loyalty (1,000), bargain (2,000) = 45,500
        // Plus preserved delivery (2,500) = 48,000
        assertEquals(48_000.0, updated.totalAmount, 0.01)
        assertEquals("SAVE15", updated.savingsBreakdown.appliedCouponCode)
        assertEquals(1_500.0, updated.savingsBreakdown.couponDiscountAmount, 0.01)
        assertEquals(1_000.0, updated.savingsBreakdown.loyaltyDiscountAmount, 0.01)
        assertEquals(2_000.0, updated.savingsBreakdown.bargainDiscountAmount, 0.01)

        // Summary must use ";\n" and "@ ₦... each = ₦..." so OrderSlipFormatter parses every item cleanly
        assertTrue(updated.itemsSummary.contains(";\n"))
        assertTrue(updated.itemsSummary.contains("each = ₦"))
        val parsedLines = OrderSlipFormatter.resolveOrderPackagingItems(updated, listOf(jacket, cap))
        assertEquals(2, parsedLines.size)
        assertTrue(parsedLines.any { it.productTitle.contains("Heritage Suede Jacket") && it.quantity == 2 })
        assertTrue(parsedLines.any { it.productTitle.contains("Signature Wool Cap") && it.quantity == 1 })
        assertFalse(updated.paymentReference == "POA-ORIG-1")

        // Snapshot JSON roundtrip verification
        val json = SubstitutedItemSnapshot.listToJsonString(updated.orderLineSnapshots)
        assertEquals(updated.orderLineSnapshots, SubstitutedItemSnapshot.listFromJsonString(json))
    }

    @Test
    fun storefrontSubstitutionDialog_updatesBrandSizeColorQtyAndShowsPreservedSavings() {
        val now = System.currentTimeMillis()
        val poaOrder = Order(
            orderId = "ORD-SUB-DLG-1",
            customerId = "cust-dlg",
            customerName = "Zainab",
            customerEmail = "zainab@example.com",
            customerPhone = "08077778888",
            deliveryAddress = "10 Allen Ave, Ikeja [Delivery: Standard Doorstep (₦2,000)]",
            itemsSummary = "1x Old Scarf",
            totalAmount = 14_000.0,
            paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
            paymentAccount = "Generate Doorstep 1-Time Account",
            paymentReference = "DLG-1",
            senderName = "Zainab",
            status = OrderStatus.PENDING_VERIFICATION,
            createdAt = now - 2 * 60_000L,
            cashlessPaymentMode = CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT,
            savingsBreakdown = OrderSavingsBreakdown(
                productPromoDiscountAmount = 1_500.0,
                appliedCouponCode = "FLASH10",
                couponDiscountAmount = 1_000.0,
                loyaltyDiscountAmount = 500.0,
                loyaltyOfferLabel = "Loyal VIP",
                bargainDiscountAmount = 1_000.0,
                deliveryFeeAmount = 2_000.0,
                vatAmount = 500.0
            )
        )

        val prod = Product(
            id = "p_var_1",
            title = "Silk Abaya",
            category = "CLOTHES",
            brand = "ODIYA",
            availableBrands = listOf("ODIYA", "ROYAL"),
            availableSizes = listOf("M", "L"),
            availableColors = listOf(
                ProductColor("Black", "#111827"),
                ProductColor("Emerald", "#047857")
            ),
            basePrice = 20_000.0,
            stockQuantity = 6,
            imageUrl = "https://cdn.example.com/abaya-default.jpg",
            description = "Flowing silk abaya",
            variantPrices = listOf(
                ProductVariantPrice(
                    brand = "ROYAL",
                    size = "L",
                    colorName = "Emerald",
                    amount = 24_000.0,
                    colorHex = "#047857",
                    imageUrl = "https://cdn.example.com/abaya-royal-l-emerald.jpg"
                )
            )
        )

        var confirmedItems: List<SubstitutedOrderItem> = emptyList()
        composeRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                StorefrontSubstitutionDialog(
                    order = poaOrder,
                    catalogProducts = listOf(prod),
                    countdownFormatted = "57:59",
                    onDismiss = {},
                    onConfirmSubstitution = { items, _ -> confirmedItems = items }
                )
            }
        }

        composeRule.onNodeWithTag("storefront_sub_add_p_var_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("storefront_sub_brand_p_var_1_ROYAL").performClick()
        composeRule.onNodeWithTag("storefront_sub_size_p_var_1_L").performClick()
        composeRule.onNodeWithTag("storefront_sub_color_p_var_1_Emerald").performClick()
        composeRule.onNodeWithTag("storefront_sub_inc_p_var_1").performClick()
        composeRule.waitForIdle()

        // Selected summary displays updated brand, size, color & qty
        composeRule.onNodeWithText("Selected: ROYAL • Size L • Emerald • Qty 2", substring = false).assertExists()

        // New subtotal = 2 * 24,000 = 48,000
        // Carried product promo = 1,500; coupon = 1,000; loyalty = 500; bargain = 1,000
        // Delivery = 2,000; VAT = 500 -> Final = 48,000 - 4,000 + 2,500 = ₦46,500
        composeRule.onNodeWithTag("storefront_sub_new_payable_amount")
            .assertTextContains("₦46,500", substring = true)

        composeRule.onNodeWithTag("storefront_sub_confirm_button").performClick()
        composeRule.waitForIdle()

        assertEquals(1, confirmedItems.size)
        val item = confirmedItems.first()
        assertEquals("ROYAL", item.selectedBrand)
        assertEquals("L", item.selectedSize)
        assertEquals("Emerald", item.selectedColor)
        assertEquals(2, item.quantity)
        assertEquals(24_000.0, item.unitPrice, 0.01)
        assertEquals("https://cdn.example.com/abaya-royal-l-emerald.jpg", item.imageUrl)
    }

    @Test
    fun paymentInconclusiveOutcome_displaysDeliverySpecificAndSubstitutedCaptions() = runBlocking {
        val doorstepInitial = Order(
            orderId = "ORD-AWAIT-DOOR",
            customerId = "cust-await",
            customerName = "Amaka",
            customerEmail = "amaka@example.com",
            customerPhone = "08023334444",
            deliveryAddress = "Lekki Phase 1",
            chosenDeliveryChannel = "DOORSTEP",
            itemsSummary = "1x Silk Abaya",
            totalAmount = 52_000.0,
            paymentMethod = PaymentMethod.PAYSTACK,
            paymentAccount = "Paystack 1-Time",
            paymentReference = "REF-AWAIT-DOOR",
            senderName = "Amaka",
            creditVerificationStatus = com.example.data.model.CreditVerificationStatus.NETWORK_DELAYED_PENDING
        )
        val pickupInitial = doorstepInitial.copy(
            orderId = "ORD-AWAIT-PICK",
            deliveryAddress = "Ikeja Pickup Station",
            chosenDeliveryChannel = "PICKUP_STATION"
        )
        val doorstepSubstituted = doorstepInitial.copy(
            orderId = "ORD-SUB-DOOR",
            totalAmount = 48_000.0,
            isSubstituted = true
        )
        val pickupSubstituted = pickupInitial.copy(
            orderId = "ORD-SUB-PICK",
            totalAmount = 48_000.0,
            isSubstituted = true
        )

        assertEquals(
            "ORDER SUBMISSION RECEIVED, AWAITING DOORSTEP PAYMENT OF ₦52,000.",
            viewModel.resolveOrderPaymentOutcome(doorstepInitial).headline
        )
        assertEquals(
            "ORDER SUBMISSION RECEIVED, AWAITING PICKUP STATION PAYMENT OF ₦52,000.",
            viewModel.resolveOrderPaymentOutcome(pickupInitial).headline
        )
        assertEquals(
            "UPDATED ORDER SUBSTITUTED SUBMISSION RECEIVED, AWAITING DOORSTEP PAYMENT OF ₦48,000.",
            viewModel.resolveOrderPaymentOutcome(doorstepSubstituted).headline
        )
        assertEquals(
            "UPDATED ORDER SUBSTITUTED SUBMISSION RECEIVED, AWAITING PICKUP PAYMENT OF ₦48,000.",
            viewModel.resolveOrderPaymentOutcome(pickupSubstituted).headline
        )
    }
}
