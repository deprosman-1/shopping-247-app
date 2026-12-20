package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DeprosDatabase
import com.example.data.model.ArrivalPaymentChannel
import com.example.data.model.CashlessEscrowState
import com.example.data.model.CashlessPaymentMode
import com.example.data.model.CheckoutPaymentGroup
import com.example.data.remote.PaystackAuthorizationToken
import com.example.ui.components.AdminArrivalPaymentMonitorDashboard
import com.example.ui.screens.CheckoutScreen
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
@Config(sdk = [36], qualifiers = "w480dp-h1600dp")
class ArrivalPaymentActivationAndSavedCardGateTest {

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

    private fun seedCustomerCard(name: String, email: String, phone: String) {
        viewModel.saveTokenizedCardFromVerify(
            token = PaystackAuthorizationToken(
                authorizationCode = "AUTH_test_${name.replace(" ", "_")}",
                cardBrand = "Visa",
                last4 = "4242",
                expMonth = "12",
                expYear = "2029",
                bankName = "Access Bank",
                signature = "SIG_test_4242",
                reusable = true
            ),
            customerName = name,
            customerPhone = phone,
            customerEmail = email
        )
        pumpLooper(4)
    }

    @Test
    fun checkoutScreen_paymentOnArrival_locksSavedCard1Click_andBlocksInstantCharge() {
        seedCustomerCard("Ada Arrival", "ada.arrival@example.com", "08011112222")
        val card = viewModel.savedPaymentCards.value.first()
        val sampleProduct = viewModel.allProducts.value.first()
        viewModel.addToCart(sampleProduct) { _, _ -> }
        viewModel.saveCustomerDeliveryInfo("Ada Arrival", "08011112222", "12 Broad St, Lagos")
        pumpLooper(5)

        composeRule.setContent {
            MyApplicationTheme {
                CheckoutScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("step1_confirm_order_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Proceed with Delivery", substring = true)
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("checkout_payment_group_arrival")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("checkout_mode_b_virtual_account")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("checkout_arrival_saved_card_fallback")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("arrival_saved_card_locked_${card.id}")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("(b) Saved Card (1-Click Paystack) — LOCKED UNTIL ARRIVAL", substring = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag("arrival_saved_card_unlocked_pay_${card.id}")
            .assertDoesNotExist()

        var instantChargeOk = true
        var instantChargeMsg = ""
        val ordersBefore = viewModel.allOrders.value.size
        viewModel.payWithSavedCardOneClick(
            savedCard = card,
            customerName = "Ada Arrival",
            customerPhone = "08011112222",
            deliveryAddress = "12 Broad St, Lagos",
            deliveryConditionTitle = "Payment on Arrival",
            deliveryFeeAmount = 2000.0,
            expectedPaymentGroup = CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL
        ) { ok, _, msg ->
            instantChargeOk = ok
            instantChargeMsg = msg
        }
        pumpLooper(6)

        assertFalse("Saved Card 1-Click must be blocked for Payment on Arrival", instantChargeOk)
        assertTrue(instantChargeMsg.contains("disabled", ignoreCase = true))
        assertEquals("No order should be charged or created by blocked Saved Card", ordersBefore, viewModel.allOrders.value.size)
        assertTrue("Cart should remain intact", viewModel.cartItems.value.isNotEmpty())
    }

    @Test
    fun paymentOnArrivalOrder_sendsOrderOnlyWithoutMoney_andBlocksSavedCardUntilActivated() {
        seedCustomerCard("Tolu Buyer", "tolu@example.com", "08022223333")
        val card = viewModel.savedPaymentCards.value.first()
        val product = viewModel.allProducts.value.first()
        viewModel.addToCart(product) { _, _ -> }
        viewModel.saveCustomerDeliveryInfo("Tolu Buyer", "08022223333", "Station Hub Ikeja")
        pumpLooper(4)

        var submitOk = false
        var submittedOrderId = ""
        viewModel.startCashlessPaystackOrder(
            customerName = "Tolu Buyer",
            customerEmail = "tolu@example.com",
            customerPhone = "08022223333",
            deliveryAddress = "Ikeja Pickup Station, Lagos",
            deliveryZoneLabel = "Lagos Mainland",
            cashlessMode = CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT,
            deliveryConditionTitle = "Pickup Station",
            deliveryFeeAmount = 1500.0,
            expectedPaymentGroup = CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL,
            arrivalChannel = ArrivalPaymentChannel.PICKUP_STATION
        ) { ok, order, _, _ ->
            submitOk = ok
            submittedOrderId = order?.orderId.orEmpty()
        }
        pumpLooper(10)

        assertTrue("Payment on Arrival order submission must succeed as order-only", submitOk)
        assertTrue(submittedOrderId.isNotBlank())

        val created = viewModel.allOrders.value.find { it.orderId == submittedOrderId }
        assertNotNull(created)
        created!!
        assertEquals(CashlessEscrowState.UNPAID, created.cashlessState)
        assertFalse("Payment on arrival sends order only without marking money paid", created.isCreditAlertConfirmed)
        assertEquals(CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL.name, created.chosenPaymentGroup)
        assertEquals(ArrivalPaymentChannel.PICKUP_STATION.name, created.chosenDeliveryChannel)
        assertFalse(created.arrivalPaymentActivated)
        assertFalse(created.arrivalSavedCardUnlocked)
        assertEquals(0, created.arrivalActivationBatchCount)

        var resumeOk = true
        var resumeMsg = ""
        viewModel.resumeSavedCardPaymentForSubmittedOrder(submittedOrderId, card) { ok, _, msg ->
            resumeOk = ok
            resumeMsg = msg
        }
        pumpLooper(6)

        assertFalse("Saved Card resume must stay locked until staff/rider/admin Order ID activation", resumeOk)
        assertTrue(resumeMsg.contains("locked", ignoreCase = true))
    }

    @Test
    fun pickupStationAndDoorstepActivation_generatesFreshBatchesAndControlsSavedCardUnlock() {
        val product = viewModel.allProducts.value.first()

        // 1) Pickup Station arrival order
        viewModel.addToCart(product) { _, _ -> }
        pumpLooper(3)
        var pickupOrderId = ""
        viewModel.startCashlessPaystackOrder(
            customerName = "Chidi Pickup",
            customerEmail = "chidi@example.com",
            customerPhone = "08033334444",
            deliveryAddress = "Lekki Phase 1 Pickup Hub",
            deliveryZoneLabel = "Lagos Island",
            cashlessMode = CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT,
            deliveryConditionTitle = "Pickup Station",
            deliveryFeeAmount = 1500.0,
            expectedPaymentGroup = CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL,
            arrivalChannel = ArrivalPaymentChannel.PICKUP_STATION
        ) { _, order, _, _ ->
            pickupOrderId = order?.orderId.orEmpty()
        }
        pumpLooper(10)
        assertTrue(pickupOrderId.isNotBlank())

        // Activate Batch #1 by Order ID at Pickup Station
        var batch1Ref = ""
        var batch1Msg = ""
        var batch1Ok = false
        viewModel.activateArrivalPaymentByOrderIdOrCustomer(
            orderIdOrCustomerQuery = pickupOrderId,
            channelOverride = ArrivalPaymentChannel.PICKUP_STATION,
            actorRole = "PICKUP_STATION"
        ) { ok, _, res, msg ->
            batch1Ok = ok
            batch1Ref = res?.reference.orEmpty()
            batch1Msg = msg
        }
        pumpLooper(10)

        assertTrue(batch1Ok)
        assertTrue(batch1Ref.isNotBlank())
        assertTrue(batch1Msg.contains("Batch #1"))
        val afterPickup1 = viewModel.allOrders.value.first { it.orderId == pickupOrderId }
        assertTrue(afterPickup1.arrivalPaymentActivated)
        assertTrue(afterPickup1.arrivalSavedCardUnlocked)
        assertEquals(1, afterPickup1.arrivalActivationBatchCount)
        assertEquals("PICKUP_STATION", afterPickup1.arrivalActivatedByRole)
        assertEquals(ArrivalPaymentChannel.PICKUP_STATION.name, afterPickup1.chosenDeliveryChannel)
        val pickupQr1 = viewModel.podGeneratedAccounts.value[pickupOrderId]?.doorstepQrPayload.orEmpty()
        assertTrue(pickupQr1.contains("PICKUP_STATION") || pickupQr1.contains("http"))

        // Re-activate Batch #2 -> increments batch count and generates a new Paystack reference
        var batch2Ref = ""
        viewModel.activateArrivalPaymentByOrderIdOrCustomer(
            orderIdOrCustomerQuery = pickupOrderId,
            channelOverride = ArrivalPaymentChannel.PICKUP_STATION,
            actorRole = "PICKUP_STATION"
        ) { _, _, res, _ ->
            batch2Ref = res?.reference.orEmpty()
        }
        pumpLooper(10)
        val afterPickup2 = viewModel.allOrders.value.first { it.orderId == pickupOrderId }
        assertEquals(2, afterPickup2.arrivalActivationBatchCount)
        assertNotEquals(batch1Ref, batch2Ref)

        // 2) Doorstep Delivery order -> Customer Name MUST BE REJECTED; random invalid number MUST BE REJECTED; exact Order ID MUST SUCCEED
        viewModel.addToCart(product) { _, _ -> }
        pumpLooper(3)
        var doorstepOrderId = ""
        viewModel.startCashlessPaystackOrder(
            customerName = "Zainab Doorstep",
            customerEmail = "zainab@example.com",
            customerPhone = "08044445555",
            deliveryAddress = "24 Admiralty Way, Lekki",
            deliveryZoneLabel = "Lagos Island",
            cashlessMode = CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK,
            deliveryConditionTitle = "Doorstep Delivery",
            deliveryFeeAmount = 2500.0,
            expectedPaymentGroup = CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL,
            arrivalChannel = ArrivalPaymentChannel.DOORSTEP_DELIVERY
        ) { _, order, _, _ ->
            doorstepOrderId = order?.orderId.orEmpty()
        }
        pumpLooper(10)
        assertTrue(doorstepOrderId.isNotBlank())

        var byNameOk = true
        var byNameMsg = ""
        viewModel.activateArrivalPaymentByOrderIdOrCustomer(
            orderIdOrCustomerQuery = "Zainab Doorstep",
            channelOverride = ArrivalPaymentChannel.DOORSTEP_DELIVERY,
            actorRole = "DOORSTEP_RIDER",
            doorstepMode = CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK
        ) { ok, _, _, msg ->
            byNameOk = ok
            byNameMsg = msg
        }
        pumpLooper(6)
        assertFalse("Customer Name MUST be rejected for payment activation", byNameOk)
        assertTrue(byNameMsg.contains("REJECTED", ignoreCase = true))

        var byWrongNumOk = true
        viewModel.activateArrivalPaymentByOrderIdOrCustomer(
            orderIdOrCustomerQuery = "9999998888",
            channelOverride = ArrivalPaymentChannel.DOORSTEP_DELIVERY,
            actorRole = "DOORSTEP_RIDER"
        ) { ok, _, _, _ ->
            byWrongNumOk = ok
        }
        pumpLooper(6)
        assertFalse("Unverified/random numbers MUST be rejected for payment activation", byWrongNumOk)

        var doorstepOk = false
        viewModel.activateArrivalPaymentByOrderIdOrCustomer(
            orderIdOrCustomerQuery = doorstepOrderId,
            channelOverride = ArrivalPaymentChannel.DOORSTEP_DELIVERY,
            actorRole = "DOORSTEP_RIDER",
            doorstepMode = CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK
        ) { ok, _, _, _ ->
            doorstepOk = ok
        }
        pumpLooper(10)

        assertTrue("Exact Unique Order ID must activate payment", doorstepOk)
        val afterDoorstep = viewModel.allOrders.value.first { it.orderId == doorstepOrderId }
        assertTrue(afterDoorstep.arrivalPaymentActivated)
        assertTrue(afterDoorstep.arrivalSavedCardUnlocked)
        assertEquals(1, afterDoorstep.arrivalActivationBatchCount)
        assertEquals("DOORSTEP_RIDER", afterDoorstep.arrivalActivatedByRole)
        assertEquals(ArrivalPaymentChannel.DOORSTEP_DELIVERY.name, afterDoorstep.chosenDeliveryChannel)
        assertEquals(CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK, afterDoorstep.cashlessPaymentMode)

        // Revoke locks Saved Card back
        var revokeOk = false
        viewModel.revokeArrivalPaymentActivation(doorstepOrderId) { ok, _ ->
            revokeOk = ok
        }
        pumpLooper(6)
        assertTrue(revokeOk)
        val afterRevoke = viewModel.allOrders.value.first { it.orderId == doorstepOrderId }
        assertFalse(afterRevoke.arrivalSavedCardUnlocked)
    }

    @Test
    fun adminArrivalPaymentMonitorDashboard_rejectsCustomerNameRevealsOnlyOnOrderIdAndOpensFullScreen() {
        seedCustomerCard("Emeka Monitor", "emeka@example.com", "08055556666")
        val card = viewModel.savedPaymentCards.value.first()
        val product = viewModel.allProducts.value.first()
        viewModel.addToCart(product) { _, _ -> }
        pumpLooper(3)

        var orderId = ""
        viewModel.startCashlessPaystackOrder(
            customerName = "Emeka Monitor",
            customerEmail = "emeka@example.com",
            customerPhone = "08055556666",
            deliveryAddress = "88 Allen Ave, Ikeja",
            deliveryZoneLabel = "Lagos Mainland",
            cashlessMode = CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT,
            deliveryConditionTitle = "Doorstep Delivery",
            deliveryFeeAmount = 2000.0,
            expectedPaymentGroup = CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL,
            arrivalChannel = ArrivalPaymentChannel.DOORSTEP_DELIVERY
        ) { _, order, _, _ ->
            orderId = order?.orderId.orEmpty()
        }
        pumpLooper(10)
        assertTrue(orderId.isNotBlank())

        composeRule.setContent {
            MyApplicationTheme {
                val orders by viewModel.allOrders.collectAsState()
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    AdminArrivalPaymentMonitorDashboard(
                        viewModel = viewModel,
                        orders = orders
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_arrival_payment_monitor_dashboard").assertExists()
        composeRule.onNodeWithTag("admin_monitor_order_card_$orderId")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Payment: Payment on Arrival (Cashless)", substring = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText("1-Click Card: LOCKED UNTIL ARRIVAL", substring = true)
            .assertIsDisplayed()

        // Customer Name MUST NOT appear before valid Order ID is inputted
        composeRule.onNodeWithText("Emeka Monitor", substring = true)
            .assertDoesNotExist()

        // Inputting Customer Name MUST be rejected
        composeRule.onNodeWithTag("admin_monitor_order_or_customer_input")
            .performScrollTo()
            .performTextInput("Emeka Monitor")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_monitor_invalid_id_rejection")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("admin_monitor_matched_preview")
            .assertDoesNotExist()

        // Replace with exact Unique Order ID -> reveals Customer Name + Product Image + activates
        composeRule.onNodeWithTag("admin_monitor_order_or_customer_input")
            .performScrollTo()
            .let { node ->
                node.performClick()
                // Clear by selecting text or use performTextReplacement
            }
        composeRule.onNodeWithTag("admin_monitor_order_or_customer_input")
            .performTextReplacement(orderId)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_monitor_matched_preview")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Matched: $orderId", substring = true)
            .assertIsDisplayed()
        composeRule.onAllNodes(androidx.compose.ui.test.hasText("Emeka Monitor", substring = true))[0]
            .assertIsDisplayed()

        composeRule.onNodeWithTag("admin_monitor_activate_btn")
            .performScrollTo()
            .performClick()
        pumpLooper(10)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_monitor_feedback_banner")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("1-Click Card: UNLOCKED (Batch #1)", substring = true)
            .performScrollTo()
            .assertIsDisplayed()

        val activated = viewModel.allOrders.value.first { it.orderId == orderId }
        assertTrue(activated.arrivalPaymentActivated)
        assertTrue(activated.arrivalSavedCardUnlocked)
        assertEquals(1, activated.arrivalActivationBatchCount)

        // Open Full-Screen Payment Activation Page
        composeRule.onNodeWithTag("admin_open_fullscreen_payment_activation")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("fullscreen_payment_activation_page").assertIsDisplayed()
        composeRule.onNodeWithTag("fullscreen_activation_order_id_input").assertIsDisplayed()
        composeRule.onNodeWithTag("fullscreen_activation_revealed_customer").assertIsDisplayed()
        composeRule.onNodeWithTag("fullscreen_activation_result_portal").assertIsDisplayed()

        // Verify Closing Full-Screen Payment Activation Dialog returns cleanly
        composeRule.onNodeWithTag("fullscreen_payment_activation_back_btn").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun customerOrderTracking_autoPastesMerchantBankPortalAndShowsFullOrderInfoAndProductImages() {
        seedCustomerCard("Emeka Tracking", "emeka.track@example.com", "08055557777")
        val card = viewModel.savedPaymentCards.value.first()
        val product = viewModel.allProducts.value.first()
        viewModel.addToCart(product) { _, _ -> }
        pumpLooper(3)

        var orderId = ""
        viewModel.startCashlessPaystackOrder(
            customerName = "Emeka Tracking",
            customerEmail = "emeka.track@example.com",
            customerPhone = "08055557777",
            deliveryAddress = "88 Allen Ave, Ikeja",
            deliveryZoneLabel = "Lagos Mainland",
            cashlessMode = CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT,
            deliveryConditionTitle = "Doorstep Delivery",
            deliveryFeeAmount = 2000.0,
            expectedPaymentGroup = CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL,
            arrivalChannel = ArrivalPaymentChannel.DOORSTEP_DELIVERY
        ) { _, order, _, _ ->
            orderId = order?.orderId.orEmpty()
        }
        pumpLooper(10)
        assertTrue(orderId.isNotBlank())

        var activateOk = false
        viewModel.activateArrivalPaymentByOrderIdOrCustomer(
            orderIdOrCustomerQuery = orderId,
            channelOverride = ArrivalPaymentChannel.DOORSTEP_DELIVERY,
            actorRole = "DOORSTEP_RIDER"
        ) { ok, _, _, _ ->
            activateOk = ok
        }
        pumpLooper(10)
        assertTrue(activateOk)
        val activated = viewModel.allOrders.value.first { it.orderId == orderId }

        composeRule.setContent {
            MyApplicationTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    com.example.ui.screens.CustomerOrderTrackingContent(
                        trackingState = OrderTrackingUiState(hasActiveSearch = true, searchedOrders = listOf(activated)),
                        scopedOrders = listOf(activated),
                        isSupabaseConnected = true,
                        onQueryChange = {},
                        onSearch = {},
                        onClearSearch = {},
                        onSelectFilter = {},
                        onRefreshAll = {},
                        onRefreshOrder = {},
                        onViewReceipt = {},
                        onBrowseStore = {},
                        catalogProducts = listOf(product),
                        savedPaymentCards = listOf(card)
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tracked_order_items_with_images_$orderId")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("tracked_order_product_image_${orderId}_0")
            .assertExists()
        composeRule.onNodeWithTag("auto_pasted_payment_portal_$orderId")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("doorstep_qr_code_$orderId")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("doorstep_saved_card_pay_${orderId}_${card.id}")
            .performScrollTo()
            .assertIsDisplayed()
    }
}
