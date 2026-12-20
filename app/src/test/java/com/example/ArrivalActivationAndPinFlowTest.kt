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
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DeprosDatabase
import com.example.data.local.OrderEntity
import com.example.data.model.CashlessEscrowState
import com.example.data.model.CashlessPaymentMode
import com.example.data.model.EscrowStatus
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.ui.components.AdminArrivalPaymentMonitorDashboard
import com.example.ui.components.CustomerDeliveryOtpBanner
import com.example.ui.components.DoorstepCashlessPaymentSheet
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
class ArrivalActivationAndPinFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var viewModel: MainViewModel

    @Before
    fun setup() = runBlocking {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("smartshop_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        viewModel = MainViewModel(app)
        pumpLooper(8)
    }

    @After
    fun tearDown() {
        try {
            viewModel.viewModelScope.cancel()
        } catch (_: Exception) {
        }
    }

    private suspend fun pumpLooper(cycles: Int = 10, delayMs: Long = 35L) {
        repeat(cycles) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(delayMs)
        }
    }

    private suspend fun seedArrivalOrder(orderId: String, amount: Double = 35_000.0) {
        val dao = DeprosDatabase.getDatabase(app).dao()
        dao.insertOrder(
            OrderEntity(
                orderId = orderId,
                customerId = "cust-flow-1",
                customerName = "Ngozi Adewale",
                customerEmail = "ngozi@example.com",
                customerPhone = "08031234567",
                deliveryAddress = "14 Ozumba Mbadiwe, VI [Delivery: Doorstep Delivery (₦2,000)]",
                itemsSummary = "1x Classic Tote @ ₦33,000 each = ₦33,000",
                totalAmount = amount,
                profit = 8_000.0,
                paymentMethod = PaymentMethod.CASH_ON_DELIVERY.name,
                paymentAccount = "Generate Doorstep 1-Time Account",
                paymentReference = "POA-FLOW-REF",
                senderName = "Ngozi Adewale",
                status = OrderStatus.PENDING_VERIFICATION.name,
                createdAt = System.currentTimeMillis() - 3 * 60_000L,
                verificationNote = "Awaiting arrival activation"
            )
        )
        pumpLooper(10)
    }

    @Test
    fun launchActivatedArrivalCardUssdPortal_blocksBeforeActivation() = runBlocking {
        val oid = "ORD-PORTAL-LOCK-1"
        seedArrivalOrder(oid)

        var ok = true
        var msg = ""
        viewModel.launchActivatedArrivalCardUssdPortal(oid) { success, _, _, resultMsg ->
            ok = success
            msg = resultMsg
        }
        pumpLooper(4)
        assertFalse("Unactivated order must block Card/USSD/Bank portal", ok)
        assertTrue(msg.contains("LOCKED", ignoreCase = true))
    }

    @Test
    fun fullFlow_adminActivatesAllMethods_paystackIssuesPin_adminSendsPinToResumeEscrowCountdown() = runBlocking {
        val oid = "ORD-PIN-FLOW-77"
        seedArrivalOrder(oid, amount = 42_000.0)

        composeRule.setContent {
            val orders by viewModel.allOrders.collectAsState()
            MyApplicationTheme(darkTheme = false) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    AdminArrivalPaymentMonitorDashboard(
                        viewModel = viewModel,
                        orders = orders
                    )
                }
            }
        }

        // 1. Admin inputs Order ID -> reveals customer info + inline Payment Activation button
        composeRule.onNodeWithTag("admin_monitor_order_or_customer_input")
            .performScrollTo()
            .performTextInput(oid)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_monitor_matched_preview")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("admin_monitor_inline_activate_btn")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        pumpLooper(12)
        composeRule.waitForIdle()

        val activatedOrd = viewModel.allOrders.value.first { it.orderId == oid }
        assertTrue("Order must be activated", activatedOrd.arrivalPaymentActivated)
        assertTrue("Saved Card must be unlocked", activatedOrd.arrivalSavedCardUnlocked)

        // 2. Paystack confirms payment -> immediately issues 4-digit Payment Confirmation PIN
        var issuedPin = ""
        var settledOk = false
        viewModel.confirmPaystackWebhookSettlement(
            orderId = oid,
            reference = activatedOrd.paymentReference,
            paidAmountNaira = 42_000.0,
            channelLabel = "card"
        ) { ok, pin, _ ->
            settledOk = ok
            issuedPin = pin
        }
        pumpLooper(12)
        composeRule.waitForIdle()

        assertTrue("Paystack settlement must succeed", settledOk)
        assertEquals("Paystack must issue a 4-digit PIN", 4, issuedPin.length)
        val paidOrd = viewModel.allOrders.value.first { it.orderId == oid }
        assertEquals(CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY, paidOrd.cashlessState)
        assertEquals(issuedPin, paidOrd.customerDeliveryOtpPlain)

        // 3. Admin PIN Verification box is now active in the SAME Payment Activation & Monitoring page
        composeRule.onNodeWithTag("admin_pin_verification_box_$oid")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("admin_pin_send_btn_$oid")
            .assertIsNotEnabled()

        // Wrong PIN rejected -> stays awaiting PIN & shows "WRONG NUMBER" inline error
        val wrongPin = if (issuedPin == "0000") "1111" else "0000"
        composeRule.onNodeWithTag("admin_pin_input_$oid")
            .performTextInput(wrongPin)
        composeRule.onNodeWithTag("admin_pin_send_btn_$oid")
            .assertIsEnabled()
            .performClick()
        pumpLooper(8)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_pin_error_$oid")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("WRONG NUMBER", substring = true)
            .assertTextContains("enter the verified number", substring = true)
        assertEquals(
            CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY,
            viewModel.allOrders.value.first { it.orderId == oid }.cashlessState
        )

        // Correct 4-digit PIN sent to Paystack -> clears error & resumes 1-hour escrow lock & countdown
        val beforeVerifyMs = System.currentTimeMillis()
        composeRule.onNodeWithTag("admin_pin_input_$oid")
            .performTextReplacement(issuedPin)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_pin_error_$oid").assertDoesNotExist()
        composeRule.onNodeWithTag("admin_pin_send_btn_$oid")
            .performClick()
        pumpLooper(12)
        composeRule.waitForIdle()

        val verifiedOrd = viewModel.allOrders.value.first { it.orderId == oid }
        assertEquals(CashlessEscrowState.IN_ESCROW_1HR_INSPECTION, verifiedOrd.cashlessState)
        assertEquals(EscrowStatus.DELIVERY_CONFIRMED, verifiedOrd.escrowStatus)
        assertTrue(
            "1-hour escrow countdown must be active",
            verifiedOrd.escrowExpiresAtMs > beforeVerifyMs + 50 * 60_000L
        )
        composeRule.onNodeWithTag("admin_pin_verified_badge_$oid")
            .performScrollTo()
            .assertIsDisplayed()
        Unit
    }

    @Test
    fun customerOrderTracking_activatedSheetShowsAllMethodsAndPortalButton_andDisplays4DigitPinBanner() {
        val oid = "ORD-TRACK-ACT-9"
        val activatedOrder = Order(
            orderId = oid,
            customerId = "cust-track",
            customerName = "Ngozi",
            customerEmail = "ngozi@example.com",
            customerPhone = "08031234567",
            deliveryAddress = "14 VI, Lagos",
            itemsSummary = "1x Classic Tote",
            totalAmount = 42_000.0,
            paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
            paymentAccount = "Doorstep Delivery Batch #1",
            paymentReference = "POA-ACT-9",
            senderName = "Ngozi",
            status = OrderStatus.PENDING_VERIFICATION,
            cashlessPaymentMode = CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT,
            arrivalPaymentActivated = true,
            arrivalSavedCardUnlocked = true,
            arrivalActivationBatchCount = 1,
            virtualBankName = "Paystack-Titan",
            virtualAccountNumber = "9911223344",
            doorstepPaymentUrl = "https://checkout.paystack.com/test-portal"
        )
        val paidWithPinOrder = activatedOrder.copy(
            isCreditAlertConfirmed = true,
            cashlessState = CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY,
            escrowStatus = EscrowStatus.HELD,
            customerDeliveryOtpPlain = "4829"
        )
        var cardPortalLaunched = false

        composeRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DoorstepCashlessPaymentSheet(
                        order = activatedOrder,
                        onGenerateDoorstepChannel = {},
                        onCheckPaymentStatus = {},
                        onLaunchCardUssdPortal = { cardPortalLaunched = true }
                    )
                    CustomerDeliveryOtpBanner(order = paidWithPinOrder)
                }
            }
        }

        // All exact checkout payment methods activated & clickable
        composeRule.onNodeWithTag("doorstep_mode_transfer_$oid").assertIsEnabled()
        composeRule.onNodeWithTag("doorstep_mode_qr_$oid").assertIsEnabled()
        composeRule.onNodeWithTag("doorstep_mode_card_ussd_$oid").assertIsEnabled()
        composeRule.onNodeWithTag("open_activated_card_ussd_portal_$oid")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        assertTrue("Tapping Card/USSD/Bank portal button must launch portal", cardPortalLaunched)

        // 4-Digit Payment Confirmation PIN banner displays immediately upon confirmation
        composeRule.onNodeWithTag("customer_delivery_otp_banner_$oid")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("4-DIGIT PAYMENT CONFIRMATION PIN", substring = false)
            .assertIsDisplayed()
        composeRule.onNodeWithTag("customer_delivery_otp_code_$oid")
            .assertTextContains("4829", substring = false)
    }
}
