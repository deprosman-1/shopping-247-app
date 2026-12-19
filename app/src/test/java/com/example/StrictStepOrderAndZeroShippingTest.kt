package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DeprosDatabase
import com.example.data.model.CashlessEscrowState
import com.example.data.model.CashlessPaymentMode
import com.example.data.model.CheckoutPaymentGroup
import com.example.data.model.Order
import com.example.data.model.Product
import com.example.data.model.ProductColor
import com.example.ui.screens.CartScreen
import com.example.ui.screens.CheckoutScreen
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w480dp-h2400dp")
class StrictStepOrderAndZeroShippingTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var viewModel: MainViewModel

    @Before
    fun setup() = runBlocking {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("smartshop_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        app.getSharedPreferences("depros_admin_settings", Context.MODE_PRIVATE).edit().clear().commit()
        viewModel = MainViewModel(app)
        pumpLooper(6)
    }

    @After
    fun tearDown() {
        try {
            viewModel.viewModelScope.cancel()
        } catch (_: Exception) {}
        DeprosDatabase.resetInstanceForTests(app)
    }

    private suspend fun pumpLooper(cycles: Int = 6) {
        repeat(cycles) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(35)
        }
    }

    private suspend fun seedTestProduct(
        targetVm: MainViewModel = viewModel,
        id: String = "strict-prod-1",
        title: String = "Classic Wristwatch",
        price: Double = 25000.0
    ): Product {
        val prod = Product(
            id = id,
            title = title,
            category = "Accessories",
            brand = "Shoppapp",
            availableBrands = listOf("Shoppapp"),
            availableSizes = listOf("Standard"),
            availableColors = listOf(ProductColor("Black", "#000000")),
            basePrice = price,
            stockQuantity = 10,
            imageUrl = "",
            description = "Test product"
        )
        targetVm.repository.saveProduct(prod)
        pumpLooper(5)
        return prod
    }

    @Test
    fun zeroFlatShippingAndDeactivatedEstimatedShipping_hideShippingFromCartBreakdown() {
        runBlocking {
            assertTrue(viewModel.verifyAdminPassword(viewModel.adminPassword.value))
            assertEquals(0.0, viewModel.flatShippingFeeConfig.value.amount, 0.01)

            viewModel.updateFlatShippingFee(amount = 0.0, isActive = true)
            pumpLooper(4)
            assertTrue(viewModel.flatShippingFeeConfig.value.isActive)
            assertEquals(0.0, viewModel.flatShippingFeeConfig.value.amount, 0.01)

            val prod = seedTestProduct(price = 25000.0)
            viewModel.addToCart(prod, "Shoppapp", "Standard", ProductColor("Black", "#000000"))
            pumpLooper(5)
        }

        // CartScreen hides Estimated Shipping & Flat Shipping Fee when set to zero
        composeRule.setContent {
            MyApplicationTheme {
                CartScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("cart_summary_breakdown_card")
            .performScrollTo()
            .assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Estimated Shipping", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Flat Shipping", substring = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun zeroFlatShippingAndDeactivatedEstimatedShipping_hideShippingFromCheckoutBreakdown() {
        runBlocking {
            assertTrue(viewModel.verifyAdminPassword(viewModel.adminPassword.value))
            viewModel.updateFlatShippingFee(amount = 0.0, isActive = true)
            viewModel.saveCustomerDeliveryInfo("Tolu Ade", "08011112222", "10 Allen Ave, Ikeja, Lagos")
            val prod2 = seedTestProduct(id = "strict-prod-chk-zero", price = 30000.0)
            viewModel.addToCart(prod2, "Shoppapp", "Standard", ProductColor("Black", "#000000"))
            pumpLooper(5)
        }

        composeRule.setContent {
            MyApplicationTheme {
                CheckoutScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("checkout_flat_shipping_active_banner").assertDoesNotExist()
        assertTrue(composeRule.onAllNodesWithText("Estimated Total", substring = true).fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithTag("step1_confirm_order_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("continue_to_summary_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("delivery_amount_revealed_banner").assertDoesNotExist()
        composeRule.onNodeWithTag("checkout_final_payable_breakdown_card")
            .performScrollTo()
            .assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Flat Shipping", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Estimated Shipping", substring = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun skippedStepInCheckoutUi_blocksProceedingAndStepperJump_andCallsForConfirmOrderFirst() {
        runBlocking {
            val prod = seedTestProduct(id = "strict-prod-step1", price = 18000.0)
            viewModel.saveCustomerDeliveryInfo("Bisi Ogun", "08022223333", "22 Broad St, Lagos")
            viewModel.addToCart(prod, "Shoppapp", "Standard", ProductColor("Black", "#000000"))
            pumpLooper(5)
        }

        composeRule.setContent {
            MyApplicationTheme {
                CheckoutScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        // Attempt 1: Click Proceed with Delivery WITHOUT clicking Confirm Order first
        composeRule.onNodeWithTag("continue_to_summary_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        // Must NOT advance to Step 2; must show skipped step callout calling for Confirm Order
        composeRule.onNodeWithTag("checkout_skipped_step_callout")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_skipped_step_message")
            .assertTextContains("Confirm Order", substring = true)
        composeRule.onNodeWithTag("checkout_final_payable_breakdown_card").assertDoesNotExist()

        // Attempt 2: Try clicking Step 2 in top stepper bar without Confirm Order
        composeRule.onNodeWithTag("checkout_stepper_UPLOAD_PAYMENT_RECEIPT_ORDER_CONFIRMATION_AND_TOTAL")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("checkout_skipped_step_callout")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_skipped_step_message")
            .assertTextContains("Confirm Order", substring = true)
        composeRule.onNodeWithTag("checkout_final_payable_breakdown_card").assertDoesNotExist()

        // Now execute skipped step: Confirm Order -> Proceed with Delivery
        composeRule.onNodeWithTag("step1_confirm_order_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("checkout_skipped_step_callout").assertDoesNotExist()

        composeRule.onNodeWithTag("continue_to_summary_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        // Now Step 2 loads cleanly
        composeRule.onNodeWithTag("checkout_final_payable_breakdown_card")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun skippedDeliveryDetailsInStep2_blocksPaymentAndCallsForAddressExecution() {
        runBlocking {
            val prod = seedTestProduct(id = "strict-prod-addr", price = 22000.0)
            viewModel.saveCustomerDeliveryInfo("", "", "")
            viewModel.addToCart(prod, "Shoppapp", "Standard", ProductColor("Black", "#000000"))
            pumpLooper(5)
        }

        composeRule.setContent {
            MyApplicationTheme {
                CheckoutScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        // Step 1 valid order
        composeRule.onNodeWithTag("step1_confirm_order_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("continue_to_summary_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        // Attempt to submit payment with blank Name/Phone/Address
        composeRule.onNodeWithTag("send_orders_and_receipt_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("checkout_skipped_step_callout")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_skipped_step_message")
            .assertTextContains("Delivery Address", substring = true)
        assertTrue(viewModel.allOrders.value.isEmpty())
    }

    @Test
    fun backendSequentialEnforcement_blocksDeliveryOtpBeforePayment_andBlocksEscrowReleaseBeforeOtp() = runBlocking {
        val prod = seedTestProduct(id = "strict-prod-escrow", price = 40000.0)
        viewModel.addToCart(prod, "Shoppapp", "Standard", ProductColor("Black", "#000000"))
        pumpLooper(5)

        // 1. Direct ViewModel call with blank address must fail naming skipped step
        var blankAddrDone = false
        var blankAddrOk = true
        var blankAddrMsg = ""
        viewModel.startCashlessPaystackOrder(
            customerName = "",
            customerEmail = "buyer@example.com",
            customerPhone = "",
            deliveryAddress = "",
            deliveryZoneLabel = "Lagos",
            cashlessMode = CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT,
            deliveryConditionTitle = "Doorstep Delivery",
            deliveryFeeAmount = 0.0,
            expectedPaymentGroup = CheckoutPaymentGroup.PAY_NOW_ONLINE
        ) { ok, _, _, msg ->
            blankAddrOk = ok
            blankAddrMsg = msg
            blankAddrDone = true
        }
        repeat(30) { if (!blankAddrDone) pumpLooper(2) }
        assertTrue(blankAddrDone)
        assertFalse(blankAddrOk)
        assertTrue(blankAddrMsg.contains("Skipped Step", ignoreCase = true))

        // 2. Place Payment on Arrival order (UNPAID initially)
        var orderDone = false
        var createdOrder: Order? = null
        viewModel.startCashlessPaystackOrder(
            customerName = "Ngozi Okafor",
            customerEmail = "ngozi@example.com",
            customerPhone = "08033334444",
            deliveryAddress = "5 Admiralty Way, Lekki",
            deliveryZoneLabel = "Lagos Island",
            cashlessMode = CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT,
            deliveryConditionTitle = "Doorstep Delivery",
            deliveryFeeAmount = 0.0,
            expectedPaymentGroup = CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL
        ) { _, ord, _, _ ->
            createdOrder = ord
            orderDone = true
        }
        repeat(60) { if (!orderDone) pumpLooper(2) }
        assertNotNull(createdOrder)
        val orderId = createdOrder!!.orderId
        repeat(40) { if (viewModel.allOrders.value.none { it.orderId == orderId }) pumpLooper(2) }
        assertTrue(viewModel.allOrders.value.any { it.orderId == orderId })
        assertEquals(CashlessEscrowState.UNPAID, createdOrder!!.cashlessState)

        // 3. Attempting Delivery OTP BEFORE payment settlement must be blocked
        var otpBeforePayDone = false
        var otpBeforePayOk = true
        var otpBeforePayMsg = ""
        viewModel.submitRiderDeliveryOtp(
            orderId = orderId,
            otpInput = "1234",
            gpsCoords = "6.4474, 3.4723",
            riderId = "RIDER-01"
        ) { ok, msg ->
            otpBeforePayOk = ok
            otpBeforePayMsg = msg
            otpBeforePayDone = true
        }
        repeat(30) { if (!otpBeforePayDone) pumpLooper(2) }
        assertTrue(otpBeforePayDone)
        assertFalse(otpBeforePayOk)
        assertTrue("Expected Skipped Step message, got: $otpBeforePayMsg", otpBeforePayMsg.contains("Skipped Step", ignoreCase = true))

        // 4. Attempting Early Escrow Release BEFORE payment & OTP must be blocked
        var releaseBeforePayDone = false
        var releaseBeforePayOk = true
        var releaseBeforePayMsg = ""
        viewModel.verifyProductAndReleaseEscrowEarly(orderId) { ok, msg ->
            releaseBeforePayOk = ok
            releaseBeforePayMsg = msg
            releaseBeforePayDone = true
        }
        repeat(30) { if (!releaseBeforePayDone) pumpLooper(2) }
        assertTrue(releaseBeforePayDone)
        assertFalse(releaseBeforePayOk)
        assertTrue("Expected Skipped Step message, got: $releaseBeforePayMsg", releaseBeforePayMsg.contains("Skipped Step", ignoreCase = true))

        // 5. Simulate Payment Settlement -> now Escrow Release WITHOUT Delivery OTP still blocked
        var settleDone = false
        var settledOk = false
        var otpPlain = ""
        viewModel.confirmPaystackWebhookSettlement(
            orderId = orderId,
            reference = createdOrder!!.paymentReference,
            paidAmountNaira = createdOrder!!.totalAmount,
            currency = "NGN",
            channelLabel = "dedicated_nuban"
        ) { settled, otp, _ ->
            settledOk = settled
            otpPlain = otp
            settleDone = true
        }
        repeat(40) { if (!settleDone) pumpLooper(2) }
        assertTrue(settledOk)
        assertEquals(4, otpPlain.length)
        pumpLooper(8)

        var releaseWithoutOtpDone = false
        var releaseWithoutOtpOk = true
        var releaseWithoutOtpMsg = ""
        viewModel.verifyProductAndReleaseEscrowEarly(orderId) { ok, msg ->
            releaseWithoutOtpOk = ok
            releaseWithoutOtpMsg = msg
            releaseWithoutOtpDone = true
        }
        repeat(30) { if (!releaseWithoutOtpDone) pumpLooper(2) }
        assertTrue(releaseWithoutOtpDone)
        assertFalse(releaseWithoutOtpOk)
        assertTrue("Expected Skipped Step message, got: $releaseWithoutOtpMsg", releaseWithoutOtpMsg.contains("Skipped Step", ignoreCase = true))

        // 6. Execute Delivery OTP -> now Early Escrow Release succeeds
        var otpAfterPayDone = false
        var otpAfterPayOk = false
        viewModel.submitRiderDeliveryOtp(
            orderId = orderId,
            otpInput = otpPlain,
            gpsCoords = "6.4474, 3.4723",
            riderId = "RIDER-01"
        ) { ok, _ ->
            otpAfterPayOk = ok
            otpAfterPayDone = true
        }
        repeat(40) { if (!otpAfterPayDone) pumpLooper(2) }
        assertTrue(otpAfterPayOk)
        pumpLooper(6)

        var releaseAfterOtpDone = false
        var releaseAfterOtpOk = false
        viewModel.verifyProductAndReleaseEscrowEarly(orderId) { ok, _ ->
            releaseAfterOtpOk = ok
            releaseAfterOtpDone = true
        }
        repeat(40) { if (!releaseAfterOtpDone) pumpLooper(2) }
        assertTrue(releaseAfterOtpOk)
    }
}
