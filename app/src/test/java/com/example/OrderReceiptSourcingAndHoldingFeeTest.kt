package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DeprosDatabase
import com.example.data.model.ArrivalPaymentChannel
import com.example.data.model.CashlessPaymentMode
import com.example.data.model.CheckoutPaymentGroup
import com.example.data.model.Order
import com.example.data.model.OrderArrivalEstimator
import com.example.data.model.OrderPickupBatch
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PickupMilestoneStage
import com.example.data.model.PickupStationPolicy
import com.example.data.model.ProductSourcingOrigin
import com.example.ui.screens.CheckoutScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.util.DeliveryZoneHelper
import com.example.util.PickupStationCountdownProcessor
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
@Config(sdk = [36], qualifiers = "w480dp-h1600dp")
class OrderReceiptSourcingAndHoldingFeeTest {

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
        try { viewModel.endLiveCall() } catch (_: Exception) {}
        try { viewModel.viewModelScope.cancel() } catch (_: Exception) {}
        DeprosDatabase.resetInstanceForTests(app)
    }

    private fun pumpLooper(cycles: Int = 8) = runBlocking {
        repeat(cycles) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(30)
        }
    }

    @Test
    fun checkoutScreen_displaysPriceBargainBoxHeaderAndUnlockRuleSummaryWithoutLeakingBrackets() {
        viewModel.updateBargainConfig(
            isActive = true,
            designatedCategory = "All",
            minThreshold = 10_000.0,
            minDeductibleAmount = 10.0,
            maxDeductibleAmount = 100.0,
            stepAmount = 5.0
        )
        val product = viewModel.allProducts.value.first()
        viewModel.addToCart(product) { _, _ -> }
        pumpLooper(4)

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

        composeRule.onNodeWithTag("checkout_bargain_box_header")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("PRICE BARGAIN BOX", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_bargain_unlock_rule_summary")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Rule to Unlock:", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_bargain_box")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun checkoutStatusStep_removesForwardWordPdfButtons_andDisplaysArrivalDate() {
        val sampleProduct = viewModel.allProducts.value.first().copy(
            sourcingOrigin = ProductSourcingOrigin.LOCAL_SOURCED
        )
        viewModel.addToCart(sampleProduct) { _, _ -> }
        viewModel.saveCustomerDeliveryInfo("Tunde Buyer", "08012345678", "22 Allen Ave, Ikeja")
        pumpLooper(4)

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

        composeRule.onNodeWithTag("send_orders_and_receipt_button")
            .performScrollTo()
            .performClick()
        pumpLooper(14)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("checkout_order_arrival_date_row")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Within 14 working days", substring = true)
            .performScrollTo()
            .assertIsDisplayed()

        // Removed forwarding buttons MUST NOT exist
        composeRule.onNodeWithTag("checkout_word_share_button").assertDoesNotExist()
        composeRule.onNodeWithTag("checkout_share_pdf_button").assertDoesNotExist()
        composeRule.onNodeWithText("Forward Payment Receipt Directly to Shoppapp", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Forward Word (.doc)", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Forward PDF (.pdf)", substring = true).assertDoesNotExist()
    }

    @Test
    fun orderArrivalEstimator_calculates14WorkingDaysLocalVs1MonthOverseas() {
        val now = 1_760_000_000_000L
        val localOrder = Order(
            orderId = "ORD-LOCAL-1",
            customerId = "cust-1",
            customerName = "Local Customer",
            customerEmail = "local@example.com",
            customerPhone = "08011111111",
            itemsSummary = "1x Classic Polo [Sourcing:LOCAL_SOURCED]",
            totalAmount = 12_000.0,
            profit = 2_000.0,
            paymentMethod = PaymentMethod.PAYSTACK,
            paymentAccount = "Paystack",
            paymentReference = "REF-LOC-1",
            senderName = "Local Customer",
            status = OrderStatus.CONFIRMED,
            deliveryAddress = "Lagos",
            createdAt = now,
            sourcingOrigin = ProductSourcingOrigin.LOCAL_SOURCED
        )
        val overseasOrder = localOrder.copy(
            orderId = "ORD-OVERSEAS-1",
            itemsSummary = "1x Imported Drone [Sourcing:OVERSEAS_SOURCED]",
            sourcingOrigin = ProductSourcingOrigin.OVERSEAS_SOURCED
        )

        val localEst = OrderArrivalEstimator.resolveArrivalEstimate(localOrder)
        assertEquals(ProductSourcingOrigin.LOCAL_SOURCED, localEst.sourcingOrigin)
        assertTrue(localEst.arrivalWindowSummary.contains("14 working days", ignoreCase = true))

        val overseasEst = OrderArrivalEstimator.resolveArrivalEstimate(overseasOrder)
        assertEquals(ProductSourcingOrigin.OVERSEAS_SOURCED, overseasEst.sourcingOrigin)
        assertTrue(overseasEst.arrivalWindowSummary.contains("1 month", ignoreCase = true))
        assertTrue(overseasEst.estimatedLatestDateMillis > localEst.estimatedLatestDateMillis)
    }

    @Test
    fun pickupStationCountdown_autoCapturesHoldingFeeForPoaAfter5Days_andAutoCancelsInstantOnlineAtDay5() = runBlocking {
        val dao = DeprosDatabase.getDatabase(app).dao()
        val arrivedAt = 1_760_000_000_000L
        // +6 working days elapsed -> enters 3-day grace period for POA, exceeds 5-day window for Instant Online
        val checkAtDay6 = PickupStationPolicy.addWorkingDays(arrivedAt, 6) + 3_600_000L

        val poaOrderId = "ORD-POA-HOLD-1"
        val onlineOrderId = "ORD-ONLINE-CAN-1"

        val poaEntity = com.example.data.local.OrderEntity(
            orderId = poaOrderId,
            customerId = "cust-poa",
            customerName = "POA Buyer",
            customerEmail = "poa@example.com",
            customerPhone = "08022223333",
            deliveryAddress = "Ikeja Pickup Hub",
            itemsSummary = "1x Smart Watch",
            totalAmount = 20_000.0,
            profit = 3_000.0,
            paymentMethod = PaymentMethod.CASH_ON_DELIVERY.name,
            paymentAccount = "POA",
            paymentReference = "REF-POA",
            senderName = "POA Buyer",
            status = OrderStatus.CONFIRMED.name,
            createdAt = arrivedAt,
            verificationNote = "Pending arrival"
        )
        val onlineEntity = poaEntity.copy(
            orderId = onlineOrderId,
            customerId = "cust-online",
            customerName = "Online Buyer",
            customerEmail = "online@example.com",
            paymentMethod = PaymentMethod.PAYSTACK.name,
            paymentReference = "REF-ONLINE",
            paymentAccount = "Paystack",
            senderName = "Online Buyer",
            verificationNote = "Paid online"
        )
        dao.insertOrder(poaEntity)
        dao.insertOrder(onlineEntity)

        DeliveryZoneHelper.saveLatePickupFeeNaira(app, 2_500.0)
        val poaBatch = OrderPickupBatch(
            batchOrderId = "$poaOrderId-B1",
            parentOrderId = poaOrderId,
            batchNumber = 1,
            stationId = "stn-ikeja",
            stationName = "Ikeja Pickup Hub",
            stationAddress = "Allen Ave",
            stationState = "Lagos",
            itemSummary = "1x Smart Watch",
            amountNaira = 20_000.0,
            milestoneStage = PickupMilestoneStage.READY_FOR_PICKUP,
            arrivedStationAtMillis = arrivedAt
        )
        val onlineBatch = poaBatch.copy(
            batchOrderId = "$onlineOrderId-B1",
            parentOrderId = onlineOrderId,
            milestoneStage = PickupMilestoneStage.READY_FOR_PICKUP,
            arrivedStationAtMillis = arrivedAt
        )
        DeliveryZoneHelper.saveOrderPickupBatches(app, listOf(poaBatch, onlineBatch))

        val evalRes = PickupStationCountdownProcessor.evaluateAndNotifyAll(app, nowMillis = checkAtDay6)
        assertTrue(
            "POA batch entering days 5..7 must auto-capture holding fee",
            evalRes.holdingFeeCapturedBatchIds.contains(poaBatch.batchOrderId)
        )
        val updatedPoaBatch = evalRes.updatedBatches.first { it.batchOrderId == poaBatch.batchOrderId }
        assertTrue(updatedPoaBatch.holdingFeeCaptured)
        assertEquals(2_500.0, updatedPoaBatch.lateFeeAppliedNaira, 0.01)
        assertEquals(22_500.0, dao.getOrderById(poaOrderId)!!.totalAmount, 0.01)

        // Instant Payment Online order MUST auto-cancel at day 5+ with NO holding fee
        val updatedOnlineBatch = evalRes.updatedBatches.first { it.batchOrderId == onlineBatch.batchOrderId }
        assertEquals(PickupMilestoneStage.CANCELLED_UNCOLLECTED, updatedOnlineBatch.milestoneStage)
        assertEquals(0.0, updatedOnlineBatch.lateFeeAppliedNaira, 0.01)
        assertFalse(updatedOnlineBatch.holdingFeeCaptured)
        assertTrue(evalRes.autoCancelledOrderIds.contains(onlineOrderId))
        assertEquals(OrderStatus.CANCELLED.name, dao.getOrderById(onlineOrderId)!!.status)
    }
}
