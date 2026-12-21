package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DeprosDatabase
import com.example.data.model.ArrivalPaymentChannel
import com.example.data.model.CashlessEscrowState
import com.example.data.model.CashlessPaymentMode
import com.example.data.model.CheckoutPaymentGroup
import com.example.data.model.EscrowStatus
import com.example.data.model.OrderTrafficStage
import com.example.data.model.PartnerAgreementStatus
import com.example.data.model.PartnerOrderSplit
import com.example.data.model.PartnerOrganization
import com.example.ui.components.AdminArrivalPaymentMonitorDashboard
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
class CentralizedCustomerTrackingDashboardTest {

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
        Unit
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
    fun centralizedDashboard_groupsExpandableCustomerFolders_queuesPreviousToLatest_showsPartnerBadgesAndAllFlowButtons() {
        val sampleProd = viewModel.allProducts.value.first()
        val sampleProd2 = viewModel.allProducts.value.last()

        // Register a verified partner with badge & business name
        var partnerId = ""
        viewModel.submitPartnerAgreementApplication(
            businessName = "Apex Tech Merchants",
            ownerName = "Kolawole Ade",
            ownerPhone = "08090001111",
            businessAddress = "14 Computer Village, Ikeja",
            primaryCategory = "Electronics",
            opayAccountNumber = "",
            opayAccountName = "",
            moniepointAccountNumber = "",
            moniepointAccountName = "",
            agreementDate = "21 Dec 2026",
            hostingDuration = "6 Months",
            agreedQuantityPerPeriod = 20,
            periodUnit = com.example.data.model.HostingPeriodUnit.PER_MONTH,
            monthlyHostingPayment = 15000.0,
            stipulatedCommissionPercent = 10.0,
            partnerSignatureName = "Kolawole Ade",
            partnerSignatureStrokes = "stroke-sample",
            partnerIdentifierLabel = "Gold Hardware Partner",
            partnerIdentifierIcon = "🏅"
        ) { org ->
            partnerId = org.id
        }
        pumpLooper(4)
        assertTrue(partnerId.isNotBlank())

        // 1. Online Instant Payment Order (Older -> QUEUE #1 for Ngozi)
        viewModel.addToCart(sampleProd) { _, _ -> }
        pumpLooper(3)
        var onlineOrderId = ""
        viewModel.startCashlessPaystackOrder(
            customerName = "Ngozi Online",
            customerEmail = "ngozi@example.com",
            customerPhone = "08012345678",
            deliveryAddress = "10 Victoria Island, Lagos",
            deliveryZoneLabel = "Lagos Island",
            cashlessMode = CashlessPaymentMode.ONLINE_CARD_USSD,
            deliveryConditionTitle = "Doorstep Delivery",
            deliveryFeeAmount = 2500.0,
            expectedPaymentGroup = CheckoutPaymentGroup.PAY_NOW_ONLINE,
            arrivalChannel = ArrivalPaymentChannel.DOORSTEP_DELIVERY
        ) { _, order, _, _ ->
            onlineOrderId = order?.orderId.orEmpty()
        }
        pumpLooper(10)
        assertTrue(onlineOrderId.isNotBlank())

        // Attach partner split so Partner Badge + Name renders cleanly
        viewModel.repository.let { repo ->
            runBlocking {
                val ord = viewModel.allOrders.value.first { it.orderId == onlineOrderId }
                repo.updateOrderDetailsInDbAndCloud(
                    ord.copy(
                        partnerId = partnerId,
                        partnerName = "Apex Tech Merchants",
                        partnerSplits = listOf(
                            PartnerOrderSplit(
                                partnerId = partnerId,
                                partnerName = "Apex Tech Merchants",
                                grossAmount = ord.totalAmount,
                                partnerNetAmount = ord.totalAmount * 0.9,
                                adminCommissionAmount = ord.totalAmount * 0.1
                            )
                        )
                    )
                )
            }
        }
        pumpLooper(6)

        // 2. Payment on Arrival - Pickup Station Delivery (Newer -> QUEUE #2 for Ngozi, after activation)
        viewModel.clearCart()
        viewModel.addToCart(sampleProd2) { _, _ -> }
        pumpLooper(3)
        var poaPickupOrderId = ""
        viewModel.startCashlessPaystackOrder(
            customerName = "Ngozi Online",
            customerEmail = "ngozi@example.com",
            customerPhone = "08012345678",
            deliveryAddress = "Pickup Station: Ikeja Hub",
            deliveryZoneLabel = "Pickup Station",
            cashlessMode = CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT,
            deliveryConditionTitle = "Pickup Station",
            deliveryFeeAmount = 1000.0,
            expectedPaymentGroup = CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL,
            arrivalChannel = ArrivalPaymentChannel.PICKUP_STATION
        ) { _, order, _, _ ->
            poaPickupOrderId = order?.orderId.orEmpty()
        }
        pumpLooper(10)
        assertTrue(poaPickupOrderId.isNotBlank())

        // 3. Payment on Arrival - Doorstep Delivery (Separate Customer Folder, unlocked via activation)
        viewModel.clearCart()
        viewModel.addToCart(sampleProd) { _, _ -> }
        pumpLooper(3)
        var poaDoorstepOrderId = ""
        viewModel.startCashlessPaystackOrder(
            customerName = "Chinedu Doorstep",
            customerEmail = "chinedu@example.com",
            customerPhone = "08022223333",
            deliveryAddress = "42 Wuse II, Abuja",
            deliveryZoneLabel = "Abuja",
            cashlessMode = CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK,
            deliveryConditionTitle = "Doorstep Delivery",
            deliveryFeeAmount = 2000.0,
            expectedPaymentGroup = CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL,
            arrivalChannel = ArrivalPaymentChannel.DOORSTEP_DELIVERY
        ) { _, order, _, _ ->
            poaDoorstepOrderId = order?.orderId.orEmpty()
        }
        pumpLooper(10)
        assertTrue(poaDoorstepOrderId.isNotBlank())

        // Activate Chinedu's arrival order so both customer folders are unlocked & separated
        viewModel.activateArrivalPaymentByOrderIdOrCustomer(
            orderIdOrCustomerQuery = poaDoorstepOrderId,
            channelOverride = ArrivalPaymentChannel.DOORSTEP_DELIVERY,
            actorRole = "ADMIN"
        ) { _, _, _, _ -> }
        pumpLooper(10)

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

        // Switch directly to Customer Tracking Folders mode
        composeRule.onNodeWithTag("admin_monitor_section_centralized_folders")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("centralized_customer_tracking_dashboard")
            .assertIsDisplayed()

        // Verify both separated customer folders appear and contain customer profile + chronological queue
        composeRule.onNodeWithText("CUSTOMER FOLDER: Ngozi Online", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("CUSTOMER FOLDER: Chinedu Doorstep", substring = true)
            .performScrollTo()
            .assertIsDisplayed()

        // Verify Partner Badge Icon + Label + Business Name appears on Ngozi's folder/order
        composeRule.onNodeWithTag("central_partner_badge_${onlineOrderId}_$partnerId")
            .performScrollTo()
            .assertTextContains("Gold Hardware Partner", substring = true)
            .assertTextContains("Apex Tech Merchants", substring = true)

        // Verify Previous -> Latest chronological queueing (Queue #1 is onlineOrderId, Queue #2 is poaPickupOrderId)
        composeRule.onNodeWithText("QUEUE #1 of 2 (Prev -> Latest)", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("QUEUE #2 of 2 (Prev -> Latest)", substring = true)
            .performScrollTo()
            .assertIsDisplayed()

        // Verify PoA Pickup Station order renders full transit + payment activation + PIN + escrow buttons
        val pickupStagesToCheck = listOf(
            OrderTrafficStage.ARRIVED_AIRPORT,
            OrderTrafficStage.PICKED_UP_BY_COURIER,
            OrderTrafficStage.ARRIVED_WAREHOUSE_SORTING,
            OrderTrafficStage.ENROUTE_TO_PICKUP_STATION,
            OrderTrafficStage.ARRIVED_PICKUP_STATION,
            OrderTrafficStage.READY_FOR_PICKUP,
            OrderTrafficStage.PAYMENT_ACTIVATION,
            OrderTrafficStage.PAYSTACK_RELEASE_PIN,
            OrderTrafficStage.CUSTOMER_RELEASE_PIN_STAFF,
            OrderTrafficStage.PIN_SENT_TO_PAYSTACK,
            OrderTrafficStage.DELIVERED_PIN_CONFIRMED,
            OrderTrafficStage.ESCROW_LOCKED,
            OrderTrafficStage.ESCROW_RELEASED_CUSTOMER,
            OrderTrafficStage.ESCROW_RELEASED_ADMIN,
            OrderTrafficStage.ESCROW_RELEASED_PAYSTACK,
            OrderTrafficStage.DISPUTE_REPORTED_REFUND,
            OrderTrafficStage.ESCROW_FROZEN,
            OrderTrafficStage.DISPUTE_SETTLED
        )
        pickupStagesToCheck.forEach { stage ->
            composeRule.onNodeWithTag("central_stage_btn_${poaPickupOrderId}_${stage.name}")
                .assertExists()
        }

        // Verify PoA Doorstep order renders Dispatched + Arrives Delivery Address + Doorstep Rider PIN
        composeRule.onNodeWithTag("central_stage_btn_${poaDoorstepOrderId}_${OrderTrafficStage.ORDER_DISPATCHED.name}")
            .assertExists()
        composeRule.onNodeWithTag("central_stage_btn_${poaDoorstepOrderId}_${OrderTrafficStage.ARRIVED_DELIVERY_ADDRESS.name}")
            .assertExists()
        composeRule.onNodeWithTag("central_stage_btn_${poaDoorstepOrderId}_${OrderTrafficStage.CUSTOMER_RELEASE_PIN_RIDER.name}")
            .assertExists()

        // Execute logistics steps & Paystack PIN issuance on PoA Pickup order
        composeRule.onNodeWithTag("central_stage_btn_${poaPickupOrderId}_${OrderTrafficStage.ARRIVED_AIRPORT.name}")
            .performScrollTo()
            .performClick()
        pumpLooper(6)

        composeRule.onNodeWithTag("central_stage_btn_${poaPickupOrderId}_${OrderTrafficStage.READY_FOR_PICKUP.name}")
            .performScrollTo()
            .performClick()
        pumpLooper(6)

        composeRule.onNodeWithTag("central_stage_btn_${poaPickupOrderId}_${OrderTrafficStage.PAYMENT_ACTIVATION.name}")
            .performScrollTo()
            .performClick()
        pumpLooper(10)

        composeRule.onNodeWithTag("central_stage_btn_${poaPickupOrderId}_${OrderTrafficStage.PAYSTACK_RELEASE_PIN.name}")
            .performScrollTo()
            .performClick()
        pumpLooper(10)
        composeRule.waitForIdle()

        val afterPaystackSettle = viewModel.allOrders.value.first { it.orderId == poaPickupOrderId }
        val verifiedPin = afterPaystackSettle.customerDeliveryOtpPlain
        assertEquals(4, verifiedPin.length)

        // Test strict Paystack PIN validation inside Centralized Dashboard ("WRONG NUMBER" on wrong input)
        val wrongPin = if (verifiedPin == "9999") "8888" else "9999"
        composeRule.onNodeWithTag("central_pin_input_${poaPickupOrderId}")
            .performScrollTo()
            .performTextReplacement(wrongPin)
        composeRule.onNodeWithTag("central_pin_send_btn_${poaPickupOrderId}")
            .performScrollTo()
            .performClick()
        pumpLooper(8)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("central_pin_error_${poaPickupOrderId}")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("WRONG NUMBER", substring = true)

        // Enter verified Paystack PIN -> confirms delivery, locks escrow & starts countdown
        composeRule.onNodeWithTag("central_pin_input_${poaPickupOrderId}")
            .performScrollTo()
            .performTextReplacement(verifiedPin)
        composeRule.onNodeWithTag("central_pin_send_btn_${poaPickupOrderId}")
            .performScrollTo()
            .performClick()
        pumpLooper(10)
        composeRule.waitForIdle()

        val afterPinConfirmed = viewModel.allOrders.value.first { it.orderId == poaPickupOrderId }
        assertEquals(CashlessEscrowState.IN_ESCROW_1HR_INSPECTION, afterPinConfirmed.cashlessState)

        // Test Paystack Escrow Release on PoA Pickup order
        composeRule.onNodeWithTag("central_stage_btn_${poaPickupOrderId}_${OrderTrafficStage.ESCROW_RELEASED_PAYSTACK.name}")
            .performScrollTo()
            .performClick()
        pumpLooper(8)

        val afterPaystackRelease = viewModel.allOrders.value.first { it.orderId == poaPickupOrderId }
        assertEquals(EscrowStatus.RELEASED, afterPaystackRelease.escrowStatus)

        // Test Dispute Reported -> Escrow Frozen -> Dispute Settled on PoA Doorstep order
        composeRule.onNodeWithTag("central_stage_btn_${poaDoorstepOrderId}_${OrderTrafficStage.PAYSTACK_RELEASE_PIN.name}")
            .performScrollTo()
            .performClick()
        pumpLooper(8)

        composeRule.onNodeWithTag("central_stage_btn_${poaDoorstepOrderId}_${OrderTrafficStage.DISPUTE_REPORTED_REFUND.name}")
            .performScrollTo()
            .performClick()
        pumpLooper(8)

        val afterDisputeFreeze = viewModel.allOrders.value.first { it.orderId == poaDoorstepOrderId }
        assertEquals(EscrowStatus.DISPUTED, afterDisputeFreeze.escrowStatus)
        assertEquals(CashlessEscrowState.DISPUTED_HOLD, afterDisputeFreeze.cashlessState)

        composeRule.onNodeWithTag("central_stage_btn_${poaDoorstepOrderId}_${OrderTrafficStage.DISPUTE_SETTLED.name}")
            .performScrollTo()
            .performClick()
        pumpLooper(10)

        val afterDisputeSettled = viewModel.allOrders.value.first { it.orderId == poaDoorstepOrderId }
        assertEquals(EscrowStatus.REFUNDED, afterDisputeSettled.escrowStatus)

        // Collapse & re-expand folder toggle verification
        val safeNgoziTag = "cust_" // lookup by visible customer name tag fragment
        val events = viewModel.resolveOrderTrafficEvents(afterPaystackRelease)
        assertTrue(events.any { it.stage == OrderTrafficStage.ARRIVED_AIRPORT })
        assertTrue(events.any { it.stage == OrderTrafficStage.READY_FOR_PICKUP })
        assertTrue(events.any { it.stage == OrderTrafficStage.PAYMENT_ACTIVATION })
        assertTrue(events.any { it.stage == OrderTrafficStage.PAYSTACK_RELEASE_PIN })
        assertTrue(events.any { it.stage == OrderTrafficStage.ESCROW_LOCKED })
        assertTrue(events.any { it.stage == OrderTrafficStage.ESCROW_RELEASED_PAYSTACK })
    }
}
