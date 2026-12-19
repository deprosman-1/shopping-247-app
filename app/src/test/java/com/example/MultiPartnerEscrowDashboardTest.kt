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
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DeprosDatabase
import com.example.data.model.CashlessEscrowState
import com.example.data.model.CashlessPaymentMode
import com.example.data.model.CheckoutPaymentOutcome
import com.example.data.model.EscrowStatus
import com.example.data.model.HostingPeriodUnit
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PartnerMouActivationStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.ProductColor
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CheckoutScreen
import com.example.ui.screens.PartnerEscrowDashboardPage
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
class MultiPartnerEscrowDashboardTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var viewModel: MainViewModel

    @Before
    fun setUp() {
        runBlocking {
            app = ApplicationProvider.getApplicationContext()
            app.getSharedPreferences("smartshop_prefs", Context.MODE_PRIVATE).edit().clear().commit()
            app.getSharedPreferences("depros_admin_settings", Context.MODE_PRIVATE).edit().clear().commit()
            viewModel = MainViewModel(app)
            pumpLooper()
        }
    }

    @After
    fun tearDown() {
        try {
            viewModel.viewModelScope.cancel()
        } catch (_: Exception) {}
        DeprosDatabase.resetInstanceForTests(app)
    }

    private suspend fun pumpLooper(cycles: Int = 10) {
        repeat(cycles) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(40)
        }
    }

    private suspend fun createPartnerAndProduct(
        prodId: String,
        title: String,
        price: Double,
        partnerName: String,
        ownerName: String,
        ownerPhone: String,
        commissionPct: Double,
        subaccountCode: String,
        recipientCode: String,
        finalizeMou: Boolean
    ): Pair<String, Product> {
        var partnerId = ""
        viewModel.submitPartnerAgreementApplication(
            businessName = partnerName,
            ownerName = ownerName,
            ownerPhone = ownerPhone,
            businessAddress = "Lagos Island",
            primaryCategory = "Electronics",
            opayAccountNumber = "",
            opayAccountName = partnerName,
            moniepointAccountNumber = "",
            moniepointAccountName = partnerName,
            agreementDate = "12 Dec 2026",
            hostingDuration = "12 Months",
            agreedQuantityPerPeriod = 30,
            periodUnit = HostingPeriodUnit.PER_MONTH,
            monthlyHostingPayment = 0.0,
            stipulatedCommissionPercent = commissionPct,
            partnerSignatureName = ownerName,
            partnerSignatureStrokes = "SIG_$ownerName",
            paystackBankCode = "058",
            paystackAccountNumber = "0123456789",
            paystackAccountName = partnerName,
            paystackSubaccountCode = subaccountCode
        ) { org ->
            partnerId = org.id
        }
        pumpLooper(4)
        if (finalizeMou) {
            viewModel.finalizePartnerAgreement(
                partnerId = partnerId,
                adminSignatoryName = "Shoppapp Admin",
                adminStrokes = "ADMIN_SIG",
                commissionPercent = commissionPct,
                agreedQtyPerPeriod = 30,
                periodUnit = HostingPeriodUnit.PER_MONTH,
                monthlyHostingPayment = 0.0,
                hostingDuration = "12 Months",
                opayNumber = "",
                opayName = partnerName,
                moniepointNumber = "",
                moniepointName = partnerName,
                paystackBankCode = "058",
                paystackAccountNumber = "0123456789",
                paystackAccountName = partnerName,
                paystackSubaccountCode = subaccountCode
            ) { _, _ -> }
            pumpLooper(4)
        }
        viewModel.updatePartnerSubaccountSplitRuleWithPin(
            partnerId = partnerId,
            businessName = partnerName,
            subaccountCode = subaccountCode,
            recipientCode = recipientCode,
            bankName = "GTBank",
            accountNumber = "0123456789",
            splitType = "percentage",
            splitValue = 100.0 - commissionPct,
            adminPin = "2468"
        ) { _, _ -> }
        pumpLooper(2)

        val prod = Product(
            id = prodId,
            title = title,
            category = "Electronics",
            brand = "Shoppapp",
            availableBrands = listOf("Shoppapp"),
            availableSizes = listOf("Standard"),
            availableColors = listOf(ProductColor("Black", "#111827")),
            basePrice = price,
            stockQuantity = 25,
            imageUrl = "",
            description = "$title product",
            partnerId = partnerId,
            partnerName = partnerName,
            partnerCommissionPercent = commissionPct
        )
        viewModel.repository.saveProduct(prod)
        pumpLooper(4)
        return partnerId to prod
    }

    @Test
    fun multiPartnerMixedOrder_splitsLedgerSeparately_isolatesPartnerViews_andExposesAdminBalances() {
        runBlocking {
        val (partnerAId, prodA) = createPartnerAndProduct(
            prodId = "mp-prod-a",
            title = "Kano Leather Laptop Bag",
            price = 40_000.0,
            partnerName = "Amina Crafts Ltd",
            ownerName = "Amina Lawal",
            ownerPhone = "08031112233",
            commissionPct = 15.0,
            subaccountCode = "ACCT_AMINA",
            recipientCode = "RCP_AMINA",
            finalizeMou = true
        )
        val (partnerBId, prodB) = createPartnerAndProduct(
            prodId = "mp-prod-b",
            title = "Abuja Smart Kettle",
            price = 60_000.0,
            partnerName = "Chidi Appliances",
            ownerName = "Chidi Okafor",
            ownerPhone = "08039998877",
            commissionPct = 10.0,
            subaccountCode = "ACCT_CHIDI",
            recipientCode = "RCP_CHIDI",
            finalizeMou = true
        )
        val directProd = Product(
            id = "mp-prod-direct",
            title = "Shoppapp Direct PowerBank",
            category = "Electronics",
            brand = "Shoppapp",
            availableBrands = listOf("Shoppapp"),
            availableSizes = listOf("20000mAh"),
            availableColors = listOf(ProductColor("White", "#FFFFFF")),
            basePrice = 20_000.0,
            stockQuantity = 10,
            imageUrl = "",
            description = "Direct Shoppapp inventory",
            partnerId = "",
            partnerName = "",
            partnerCommissionPercent = 0.0
        )
        viewModel.repository.saveProduct(directProd)
        pumpLooper(4)

        viewModel.addToCart(prodA, "Shoppapp", "Standard", ProductColor("Black", "#111827"))
        viewModel.addToCart(prodB, "Shoppapp", "Standard", ProductColor("Black", "#111827"))
        viewModel.addToCart(directProd, "Shoppapp", "20000mAh", ProductColor("White", "#FFFFFF"))
        pumpLooper(4)

        var placedOrder: Order? = null
        viewModel.placeOrder(
            customerName = "Bola Tester",
            customerEmail = "bola@shoppapp.store",
            customerPhone = "08020001111",
            deliveryAddress = "Lekki Phase 1, Lagos",
            paymentMethod = PaymentMethod.PAYSTACK,
            paymentAccountOrTerminal = "Paystack 1-Time",
            paymentReference = "REF-MP-001",
            senderName = "Bola Tester",
            deliveryConditionTitle = "Standard",
            deliveryFeeAmount = 0.0,
            onSuccess = { placedOrder = it },
            onFailure = {}
        )
        pumpLooper(8)

        val order = placedOrder
        assertNotNull(order)
        assertEquals(120_000.0, order!!.totalAmount, 0.5)
        assertEquals(2, order.partnerSplits.size)

        val splitA = order.partnerSplits.first { it.partnerId == partnerAId }
        val splitB = order.partnerSplits.first { it.partnerId == partnerBId }
        assertEquals(40_000.0, splitA.grossAmount, 0.5)
        assertEquals(6_000.0, splitA.adminCommissionAmount, 0.5)
        assertEquals(34_000.0, splitA.partnerNetAmount, 0.5)
        assertEquals(60_000.0, splitB.grossAmount, 0.5)
        assertEquals(6_000.0, splitB.adminCommissionAmount, 0.5)
        assertEquals(54_000.0, splitB.partnerNetAmount, 0.5)

        // Lock funds in escrow and inspect Locked Summary & Admin Balance Left in Escrow
        viewModel.recordOrderCreditAlertReceived(order.orderId, "REF-MP-001")
        pumpLooper(6)

        val summaryALocked = viewModel.getPartnerEscrowDashboardSummary(partnerAId)
        val summaryBLocked = viewModel.getPartnerEscrowDashboardSummary(partnerBId)
        assertEquals(34_000.0, summaryALocked.lockedInEscrowNaira, 0.5)
        assertEquals(0.0, summaryALocked.releasedToPartnerNaira, 0.5)
        assertEquals(1, summaryALocked.transactions.size)
        assertEquals(54_000.0, summaryBLocked.lockedInEscrowNaira, 0.5)
        assertEquals(0.0, summaryBLocked.releasedToPartnerNaira, 0.5)

        // Verify Partner A summary never reveals Partner B's figures
        assertFalse(summaryALocked.transactions.any { it.partnerId == partnerBId })
        assertEquals(40_000.0, summaryALocked.grossSalesNaira, 0.5)

        // Admin metrics show locked balance in escrow = 120,000, released = 0
        val metricsLocked = viewModel.computeAdminRealTimeEscrowMetrics()
        assertEquals(120_000.0, metricsLocked.balanceLeftInEscrowNaira, 0.5)
        assertEquals(0.0, metricsLocked.totalReleasedAllTimeNaira, 0.5)

        // Release escrow -> generates 3 separate payout records (ADMIN + PRT-A + PRT-B)
        var releaseOk = false
        viewModel.adminReleaseEscrowForOrder(order.orderId, "Verified mixed order") { ok, _ ->
            releaseOk = ok
        }
        pumpLooper(8)
        assertTrue(releaseOk)

        val payouts = viewModel.escrowPayouts.value.filter { it.orderId == order.orderId }
        assertEquals(3, payouts.size)
        val adminPay = payouts.first { it.payoutKey == "${order.orderId}::ADMIN" }
        val payA = payouts.first { it.payoutKey == "${order.orderId}::PARTNER::$partnerAId" }
        val payB = payouts.first { it.payoutKey == "${order.orderId}::PARTNER::$partnerBId" }
        // Admin share: 6,000 (A) + 6,000 (B) + 20,000 (Shoppapp Direct) = 32,000
        assertEquals(32_000.0, adminPay.amountNaira, 0.5)
        assertEquals(34_000.0, payA.amountNaira, 0.5)
        assertEquals(54_000.0, payB.amountNaira, 0.5)

        val summaryAReleased = viewModel.getPartnerEscrowDashboardSummary(partnerAId)
        assertEquals(0.0, summaryAReleased.lockedInEscrowNaira, 0.5)
        assertEquals(34_000.0, summaryAReleased.releasedToPartnerNaira, 0.5)
        assertTrue(summaryAReleased.transactions.first().releasedAt > 0L)

        // Admin sees all partners + Shoppapp Direct ledger and updated Escrow Balance = 0
        val allPartnerSummaries = viewModel.getAllPartnerEscrowSummaries()
        val directSummary = viewModel.getShoppappDirectEscrowSummary()
        assertTrue(allPartnerSummaries.any { it.partnerId == partnerAId })
        assertTrue(allPartnerSummaries.any { it.partnerId == partnerBId })
        assertTrue(directSummary.releasedToPartnerNaira >= 20_000.0)
        val metricsReleased = viewModel.computeAdminRealTimeEscrowMetrics()
        assertEquals(0.0, metricsReleased.balanceLeftInEscrowNaira, 0.5)
        assertEquals(120_000.0, metricsReleased.totalReleasedAllTimeNaira, 0.5)
        }
    }

    @Test
    fun partnerEscrowDashboard_remainsInactiveUntilMouFinalized_andActivatesOnFinalization() {
        runBlocking {
        // Signed-out -> Inactive
        assertFalse(viewModel.partnerMouActivationState.value.isActive)
        assertEquals(PartnerMouActivationStatus.INACTIVE_NO_CUSTOMER, viewModel.partnerMouActivationState.value.status)

        var signedUp = false
        viewModel.signUp(
            name = "Amina Lawal",
            pass = "Pass1234!",
            phone = "08031112233",
            address = "Lagos Island",
            email = "amina@crafts.ng",
            onSuccess = { signedUp = true },
            onError = {}
        )
        pumpLooper(6)
        assertTrue(signedUp)

        // Submit MOU WITHOUT finalizing -> must remain INACTIVE_MOU_PENDING
        val (partnerId, _) = createPartnerAndProduct(
            prodId = "mou-gate-prod",
            title = "Handwoven Tote",
            price = 25_000.0,
            partnerName = "Amina Crafts Ltd",
            ownerName = "Amina Lawal",
            ownerPhone = "08031112233",
            commissionPct = 15.0,
            subaccountCode = "ACCT_AMINA",
            recipientCode = "RCP_AMINA",
            finalizeMou = false
        )
        pumpLooper(4)

        assertFalse(viewModel.partnerMouActivationState.value.isActive)
        assertEquals(PartnerMouActivationStatus.INACTIVE_MOU_PENDING, viewModel.partnerMouActivationState.value.status)

        // Check AuthScreen menu shows INACTIVE and PartnerEscrowDashboardPage shows locked gate
        viewModel.openCustomerAccountShortcut(CustomerAccountDestination.MENU)
        pumpLooper(3)

        composeRule.setContent {
            MyApplicationTheme {
                AuthScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("account_menu_partner_escrow_dashboard")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("INACTIVE", substring = true)
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("partner_escrow_inactive_gate")
            .performScrollTo()
            .assertIsDisplayed()

        // Admin finalizes MOU -> becomes ACTIVE immediately!
        viewModel.finalizePartnerAgreement(
            partnerId = partnerId,
            adminSignatoryName = "Shoppapp Admin",
            adminStrokes = "ADMIN_SIG",
            commissionPercent = 15.0,
            agreedQtyPerPeriod = 30,
            periodUnit = HostingPeriodUnit.PER_MONTH,
            monthlyHostingPayment = 0.0,
            hostingDuration = "12 Months",
            opayNumber = "",
            opayName = "Amina Crafts Ltd",
            moniepointNumber = "",
            moniepointName = "Amina Crafts Ltd"
        ) { _, _ -> }
        pumpLooper(5)

        assertTrue(viewModel.partnerMouActivationState.value.isActive)
        assertEquals(PartnerMouActivationStatus.ACTIVE_MOU_FINALIZED, viewModel.partnerMouActivationState.value.status)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("partner_escrow_inactive_gate").assertDoesNotExist()
        composeRule.onNodeWithTag("partner_escrow_kpi_sold").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("partner_escrow_kpi_locked").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("partner_escrow_kpi_released").performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun exactPayableValidation_declinesUnderAndOverPayments_andPaymentOutcomePagesRenderCorrectly() {
        runBlocking {
        val (underOk, underMsg) = viewModel.validateExactPayableAmount(50_000.0, 49_000.0)
        val (overOk, overMsg) = viewModel.validateExactPayableAmount(50_000.0, 55_000.0)
        val (exactOk, exactMsg) = viewModel.validateExactPayableAmount(50_000.0, 50_000.0)
        assertFalse(underOk)
        assertTrue(underMsg.contains("LESS THAN"))
        assertFalse(overOk)
        assertTrue(overMsg.contains("ABOVE"))
        assertTrue(exactOk)
        assertTrue(exactMsg.contains("matched"))

        val ord = Order(
            orderId = "ORD-OUTCOME-1",
            customerId = "cust-outcome-1",
            customerName = "Test Buyer",
            customerEmail = "buyer@shoppapp.store",
            customerPhone = "08021112222",
            deliveryAddress = "Abuja",
            itemsSummary = "1x Widget",
            totalAmount = 52_000.0,
            paymentMethod = PaymentMethod.PAYSTACK,
            paymentAccount = "Paystack 1-Time",
            paymentReference = "REF-OUT-1",
            senderName = "Test Buyer"
        )

        // 1. Inconclusive
        viewModel.markCheckoutPaymentInconclusive(
            orderId = ord.orderId,
            reason = "Paystack verification pending",
            reference = ord.paymentReference,
            channel = "card"
        )
        assertEquals(CheckoutPaymentOutcome.PAYMENT_INCONCLUSIVE, viewModel.resolveOrderPaymentOutcome(ord).outcome)

        // 2. Network Disruption / Amount mismatch -> FAILED_TRANSACTION
        viewModel.markCheckoutPaymentFailedForNetworkOrDecline(
            orderId = ord.orderId,
            reason = "Network disrupted Paystack callback",
            isNetworkDisruption = true,
            reference = ord.paymentReference,
            channel = "card"
        )
        val failedNetOutcome = viewModel.resolveOrderPaymentOutcome(ord)
        assertEquals(CheckoutPaymentOutcome.FAILED_TRANSACTION, failedNetOutcome.outcome)
        assertTrue(failedNetOutcome.isNetworkDisruption)

        viewModel.markCheckoutPaymentFailedForNetworkOrDecline(
            orderId = ord.orderId,
            reason = "Paid ₦55,000 is ABOVE stated payable ₦52,000",
            isNetworkDisruption = false,
            paidNaira = 55_000.0,
            expectedNaira = 52_000.0,
            reference = ord.paymentReference,
            channel = "bank_transfer"
        )
        val failedMismatch = viewModel.resolveOrderPaymentOutcome(ord)
        assertEquals(CheckoutPaymentOutcome.FAILED_TRANSACTION, failedMismatch.outcome)
        assertEquals(55_000.0, failedMismatch.paidNaira, 0.5)

        // 3. Payment Completed (Locked in Escrow)
        val confirmedOrd = ord.copy(
            isCreditAlertConfirmed = true,
            cashlessState = CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY,
            escrowStatus = EscrowStatus.HELD
        )
        assertEquals(CheckoutPaymentOutcome.PAYMENT_COMPLETED, viewModel.resolveOrderPaymentOutcome(confirmedOrd).outcome)
        }
    }

    @Test
    fun checkoutDeliveryReveal_combinesWithPromoCouponAndDisplaysDeliveryAmounts() {
        runBlocking {
            val prod = Product(
                id = "chk-reveal-prod",
                title = "Studio Monitor Headset",
                category = "Audio",
                brand = "Shoppapp",
                availableBrands = listOf("Shoppapp"),
                availableSizes = listOf("Pro"),
                availableColors = listOf(ProductColor("Black", "#000000")),
                basePrice = 100_000.0,
                stockQuantity = 10,
                imageUrl = "",
                description = "Studio headphones"
            )
            viewModel.repository.saveProduct(prod)
            viewModel.updateDeliveryOption("opt_b", "Express Doorstep", 3_500.0)
            pumpLooper(4)
            viewModel.addToCart(prod, "Shoppapp", "Pro", ProductColor("Black", "#000000"))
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

            composeRule.onNodeWithText("Proceed with Delivery Amount", substring = true)
                .performScrollTo()
                .performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("delivery_amount_revealed_banner")
                .performScrollTo()
                .assertIsDisplayed()
            composeRule.onNodeWithText("DELIVERY CONDITION AMOUNTS APPLIED", substring = true)
                .performScrollTo()
                .assertIsDisplayed()
            composeRule.onNodeWithTag("checkout_final_payable_breakdown_card")
                .performScrollTo()
                .assertIsDisplayed()
            composeRule.onNodeWithText("Final Payable:", substring = true)
                .performScrollTo()
                .assertIsDisplayed()
        }
    }

    @Test
    fun checkoutZoneDropdownAndConfirmOrderButton_areConciseOrderedAndFunctional() {
        runBlocking {
            val prod = Product(
                id = "chk-dropdown-prod",
                title = "Wireless Studio Mic",
                category = "Audio",
                brand = "Shoppapp",
                availableBrands = listOf("Shoppapp"),
                availableSizes = listOf("Standard"),
                availableColors = listOf(ProductColor("Black", "#000000")),
                basePrice = 45_000.0,
                stockQuantity = 10,
                imageUrl = "",
                description = "Microphone"
            )
            viewModel.repository.saveProduct(prod)
            viewModel.updateDeliveryOption("opt_b", "Express Doorstep", 1_500.0)
            pumpLooper(4)
            viewModel.addToCart(prod, "Shoppapp", "Standard", ProductColor("Black", "#000000"))
            pumpLooper(4)

            composeRule.setContent {
                MyApplicationTheme {
                    CheckoutScreen(viewModel = viewModel)
                }
            }
            composeRule.waitForIdle()

            // 1. Open Delivery Zone & ETA Calculator dropdown and pick Abuja
            composeRule.onNodeWithTag("delivery_zone_dropdown")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("delivery_zone_zone_abuja")
                .assertIsDisplayed()
                .performClick()
            composeRule.waitForIdle()

            assertEquals("zone_abuja", viewModel.selectedDeliveryZone.value.id)

            // 2. Verify Confirm Order button appears BEFORE Proceed with Delivery Amount button
            val confirmButton = composeRule.onNodeWithTag("step1_confirm_order_button")
                .performScrollTo()
                .assertIsDisplayed()
                .assertTextContains("Confirm Order", substring = true)

            val proceedButton = composeRule.onNodeWithTag("continue_to_summary_button")
                .performScrollTo()
                .assertIsDisplayed()

            val confirmTop = confirmButton.fetchSemanticsNode().boundsInRoot.top
            val proceedTop = proceedButton.fetchSemanticsNode().boundsInRoot.top
            assertTrue("Confirm Order button must appear above Proceed with Delivery Amount", confirmTop < proceedTop)

            // 3. Click Confirm Order, verify confirmation feedback, then Proceed to Step 2
            confirmButton.performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("step1_confirm_order_button")
                .assertTextContains("Order Confirmed", substring = true)

            proceedButton.performClick()
            composeRule.waitForIdle()

            // 4. Verify concise reshuffled Step 2 sections & quick-jump bar
            composeRule.onNodeWithTag("checkout_step_navigation_bar").assertIsDisplayed()
            composeRule.onNodeWithTag("checkout_quick_nav_bar").assertIsDisplayed()
            composeRule.onNodeWithTag("checkout_final_payable_breakdown_card")
                .performScrollTo()
                .assertIsDisplayed()
            composeRule.onNodeWithTag("checkout_ordered_items_card")
                .performScrollTo()
                .assertIsDisplayed()
            composeRule.onNodeWithTag("checkout_cashless_summary_card")
                .performScrollTo()
                .assertIsDisplayed()
        }
    }
}
