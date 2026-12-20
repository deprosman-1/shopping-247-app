package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DeprosDatabase
import com.example.data.model.ArrivalPaymentChannel
import com.example.data.model.CashlessEscrowState
import com.example.data.model.CashlessPaymentMode
import com.example.data.model.CheckoutPaymentGroup
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.ui.components.DoorstepCashlessPaymentSheet
import com.example.ui.screens.CheckoutScreen
import com.example.ui.theme.MyApplicationTheme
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
class BargainAndArrivalLockTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var viewModel: MainViewModel

    @Before
    fun setUp() = runBlocking {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("smartshop_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        app.getSharedPreferences("depros_admin_settings", Context.MODE_PRIVATE).edit().clear().commit()
        viewModel = MainViewModel(app)
        pumpLooper(8)
    }

    @After
    fun tearDown() {
        try {
            viewModel.endLiveCall()
        } catch (_: Exception) {
        }
        try {
            viewModel.viewModelScope.cancel()
        } catch (_: Exception) {
        }
        DeprosDatabase.resetInstanceForTests(app)
    }

    private fun pumpLooper(cycles: Int = 8) = runBlocking {
        repeat(cycles) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(30)
        }
    }

    @Test
    fun doorstepCashlessSheet_locksAllPaymentButtonsUntilActivated() {
        val unactivatedOrder = Order(
            orderId = "ORD-LOCK-100",
            customerId = "cust_lock_100",
            customerName = "Chidi Okafor",
            customerEmail = "chidi@example.com",
            customerPhone = "08030001122",
            deliveryAddress = "14 Admiralty Way, Lekki, Lagos",
            itemsSummary = "Sample Watch x1",
            totalAmount = 45_000.0,
            paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
            paymentReference = "REF-LOCK-100",
            paymentAccount = "Pending Arrival Activation",
            senderName = "Chidi Okafor",
            status = OrderStatus.PENDING_VERIFICATION,
            cashlessPaymentMode = CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT,
            cashlessState = CashlessEscrowState.UNPAID,
            chosenPaymentGroup = CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL.name,
            chosenDeliveryChannel = ArrivalPaymentChannel.DOORSTEP_DELIVERY.name,
            arrivalPaymentActivated = false,
            arrivalSavedCardUnlocked = false
        )

        var generateCalls = 0
        composeRule.setContent {
            MyApplicationTheme {
                DoorstepCashlessPaymentSheet(
                    order = unactivatedOrder,
                    onGenerateDoorstepChannel = { generateCalls++ },
                    onCheckPaymentStatus = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Every Payment on Arrival control MUST be disabled & locked before activation
        composeRule.onNodeWithTag("doorstep_mode_transfer_ORD-LOCK-100").assertIsNotEnabled()
        composeRule.onNodeWithTag("doorstep_mode_qr_ORD-LOCK-100").assertIsNotEnabled()
        composeRule.onNodeWithTag("generate_doorstep_account_ORD-LOCK-100").assertIsNotEnabled()
        composeRule.onNodeWithTag("generate_doorstep_qr_ORD-LOCK-100").assertIsNotEnabled()
        composeRule.onNodeWithTag("doorstep_transfer_gate_ORD-LOCK-100").assertIsDisplayed()
        composeRule.onNodeWithTag("doorstep_qr_gate_ORD-LOCK-100").assertIsDisplayed()
        composeRule.onNodeWithTag("doorstep_saved_card_gate_ORD-LOCK-100").assertIsDisplayed()
        composeRule.onNodeWithText("SAVED CARD (1-CLICK PAYSTACK) — LOCKED UNTIL ARRIVAL", substring = true)
            .assertIsDisplayed()
        assertEquals(0, generateCalls)
    }

    @Test
    fun doorstepCashlessSheet_whenActivated_unlocksAllPaymentControls() {
        val activatedOrder = Order(
            orderId = "ORD-OPEN-200",
            customerId = "cust_open_200",
            customerName = "Amaka Eze",
            customerEmail = "amaka@example.com",
            customerPhone = "08030009988",
            deliveryAddress = "5 Bode Thomas, Surulere, Lagos",
            itemsSummary = "Sample Watch x1",
            totalAmount = 55_000.0,
            paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
            paymentReference = "REF-OPEN-200",
            paymentAccount = "Doorstep Batch #1",
            senderName = "Amaka Eze",
            status = OrderStatus.PENDING_VERIFICATION,
            cashlessPaymentMode = CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT,
            cashlessState = CashlessEscrowState.UNPAID,
            chosenPaymentGroup = CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL.name,
            chosenDeliveryChannel = ArrivalPaymentChannel.DOORSTEP_DELIVERY.name,
            arrivalPaymentActivated = true,
            arrivalSavedCardUnlocked = true,
            arrivalActivationBatchCount = 1,
            arrivalActivatedByRole = "RIDER"
        )

        composeRule.setContent {
            MyApplicationTheme {
                DoorstepCashlessPaymentSheet(
                    order = activatedOrder,
                    onGenerateDoorstepChannel = {},
                    onCheckPaymentStatus = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auto_pasted_payment_portal_ORD-OPEN-200").assertIsDisplayed()
        composeRule.onNodeWithTag("generate_doorstep_account_ORD-OPEN-200").assertIsEnabled()
        composeRule.onNodeWithTag("generate_doorstep_qr_ORD-OPEN-200").assertIsEnabled()
        composeRule.onNodeWithText("SAVED CARD (1-CLICK PAYSTACK) — UNLOCKED", substring = true)
            .assertIsDisplayed()
    }

    @Test
    fun generateDoorstepPaystackPayment_rejectsUnactivatedCustomerTrigger_untilActivated() {
        val sampleProduct = viewModel.allProducts.value.first()
        viewModel.addToCart(sampleProduct) { _, _ -> }
        pumpLooper(4)

        var createdOrderId = ""
        viewModel.startCashlessPaystackOrder(
            customerName = "Tunde Balogun",
            customerEmail = "tunde@example.com",
            customerPhone = "08021112233",
            deliveryAddress = "10 Allen Ave, Ikeja, Lagos",
            deliveryZoneLabel = "Lagos Mainland",
            cashlessMode = CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK,
            deliveryConditionTitle = "Doorstep Delivery",
            deliveryFeeAmount = 0.0,
            expectedPaymentGroup = CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL,
            arrivalChannel = ArrivalPaymentChannel.DOORSTEP_DELIVERY
        ) { _, ord, _, _ ->
            createdOrderId = ord?.orderId.orEmpty()
        }
        pumpLooper(12)
        assertTrue(createdOrderId.isNotBlank())

        // Customer call before activation MUST be blocked
        var unactivatedOk = true
        var unactivatedMsg = ""
        viewModel.generateDoorstepPaystackPayment(
            orderId = createdOrderId,
            doorstepMode = CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK
        ) { ok, _, msg ->
            unactivatedOk = ok
            unactivatedMsg = msg
        }
        assertFalse("Unactivated POA customer trigger must be rejected", unactivatedOk)
        assertTrue(
            "Expected NOT ACTIVE lock message, got: $unactivatedMsg",
            unactivatedMsg.contains("NOT ACTIVE", ignoreCase = true)
        )

        // Activate by Rider Order ID -> order becomes activated
        var activateOk = false
        viewModel.activateArrivalPaymentByOrderIdOrCustomer(
            orderIdOrCustomerQuery = createdOrderId,
            channelOverride = ArrivalPaymentChannel.DOORSTEP_DELIVERY,
            actorRole = "DOORSTEP_RIDER"
        ) { ok, _, _, _ ->
            activateOk = ok
        }
        pumpLooper(12)
        assertTrue(activateOk)
        val activated = viewModel.allOrders.value.first { it.orderId == createdOrderId }
        assertTrue(activated.arrivalPaymentActivated)
    }

    @Test
    fun checkoutBargainBox_allowsSingleEntryAndApplyOnce_thenBecomesNotActive() {
        viewModel.updateBargainConfig(
            isActive = true,
            maxDiscountPercent = 20.0,
            designatedCategory = "All",
            minThreshold = 0.0,
            minDeductibleAmount = 500.0,
            maxDeductibleAmount = 10_000.0,
            stepAmount = 500.0
        )
        val sampleProduct = viewModel.allProducts.value.first()
        viewModel.addToCart(sampleProduct) { _, _ -> }
        pumpLooper(6)

        composeRule.setContent {
            MyApplicationTheme {
                CheckoutScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        // Advance Step 1 -> Step 2 (Checkout Payment & Bargain Box)
        composeRule.onNodeWithTag("step1_confirm_order_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Proceed with Delivery", substring = true)
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        // Enter amount once and tap APPLY
        composeRule.onNodeWithTag("checkout_bargain_input")
            .performScrollTo()
            .assertIsEnabled()
            .performTextInput("3000")
        composeRule.onNodeWithTag("apply_checkout_bargain_button")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        composeRule.waitForIdle()

        // Immediately after single APPLY: box & button are inactive and marked NOT ACTIVE
        composeRule.onNodeWithTag("checkout_bargain_input").assertIsNotEnabled()
        composeRule.onNodeWithTag("apply_checkout_bargain_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("checkout_bargain_not_active_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_bargain_not_active_text").assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_bargain_result_banner").assertIsDisplayed()
    }
}
