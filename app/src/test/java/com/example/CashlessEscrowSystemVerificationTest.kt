package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DeprosDatabase
import com.example.data.model.CashlessEscrowState
import com.example.data.model.CashlessPaymentMode
import com.example.data.model.EscrowStatus
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PartnerAgreementStatus
import com.example.data.model.PartnerOrganization
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.ProductColor
import com.example.ui.components.CustomerDeliveryOtpBanner
import com.example.ui.components.CustomerOneTimeVirtualAccountCard
import com.example.ui.components.DoorstepCashlessPaymentSheet
import com.example.ui.components.OneHourInspectionCountdownCard
import com.example.ui.components.RiderOtpHandoverModal
import com.example.ui.theme.MyApplicationTheme
import com.example.util.ShopNotificationHelper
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
class CashlessEscrowSystemVerificationTest {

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
        pumpLooper()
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

    private suspend fun seedPartnerProduct(
        id: String = "prod-cashless-1",
        price: Double = 50_000.0,
        partnerId: String = "PRT-CASH-1",
        partnerName: String = "Zaria Looms",
        commissionPct: Double = 15.0
    ): Product {
        var registeredPartnerId = partnerId
        viewModel.submitPartnerAgreementApplication(
            businessName = partnerName,
            ownerName = "Amina Bello",
            ownerPhone = "08011223344",
            businessAddress = "Ikeja, Lagos",
            primaryCategory = "Electronics",
            opayAccountNumber = "",
            opayAccountName = partnerName,
            moniepointAccountNumber = "",
            moniepointAccountName = partnerName,
            agreementDate = "01 Dec 2026",
            hostingDuration = "6 Months",
            agreedQuantityPerPeriod = 20,
            periodUnit = com.example.data.model.HostingPeriodUnit.PER_MONTH,
            monthlyHostingPayment = 0.0,
            stipulatedCommissionPercent = commissionPct,
            partnerSignatureName = "Amina Bello",
            partnerSignatureStrokes = "SIG_AMINA",
            paystackBankCode = "058",
            paystackAccountNumber = "0123456789",
            paystackAccountName = partnerName,
            paystackSubaccountCode = "ACCT_ZARIA001"
        ) { savedOrg ->
            registeredPartnerId = savedOrg.id
        }
        pumpLooper(4)
        viewModel.updatePartnerSubaccountSplitRuleWithPin(
            partnerId = registeredPartnerId,
            businessName = partnerName,
            subaccountCode = "ACCT_ZARIA001",
            recipientCode = "RCP_ZARIA001",
            bankName = "GTBank",
            accountNumber = "0123456789",
            splitType = "percentage",
            splitValue = 100.0 - commissionPct,
            adminPin = "2468"
        ) { _, _ -> }

        val product = Product(
            id = id,
            title = "JumiaPay Smartwatch Pro",
            category = "Electronics",
            brand = "Shoppapp",
            availableBrands = listOf("Shoppapp"),
            availableSizes = listOf("44mm"),
            availableColors = listOf(ProductColor("Midnight", "#111827")),
            basePrice = price,
            stockQuantity = 20,
            imageUrl = "",
            description = "Smartwatch with 1-hr inspection warranty",
            partnerId = registeredPartnerId,
            partnerName = partnerName,
            partnerCommissionPercent = commissionPct
        )
        viewModel.repository.saveProduct(product)
        pumpLooper(4)
        return product
    }

    @Test
    fun payNowVirtualAccount_webhookSecurityChecks_andOtpHandover_startOneHourInspection() = runBlocking {
        val prod = seedPartnerProduct(id = "prod-mode-a", price = 50_000.0)
        viewModel.addToCart(prod, "Shoppapp", "44mm", ProductColor("Midnight", "#111827"))
        pumpLooper()

        var ok = false
        var createdOrder: Order? = null
        var done = false
        viewModel.startCashlessPaystackOrder(
            customerName = "Chinedu Obi",
            customerEmail = "chinedu@shoppapp.ng",
            customerPhone = "08031112233",
            deliveryAddress = "10 Admiralty Way, Lekki, Lagos",
            deliveryZoneLabel = "Lagos",
            cashlessMode = CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT,
            deliveryConditionTitle = "Standard",
            deliveryFeeAmount = 0.0
        ) { success, ord, _, _ ->
            ok = success
            createdOrder = ord
            done = true
        }
        repeat(60) {
            if (!done) pumpLooper(2)
        }

        assertNotNull(createdOrder)
        assertFalse("Must not fabricate a fake Paystack account when Supabase Edge Function is not connected", ok)
        val orderId = createdOrder!!.orderId
        assertEquals(CashlessEscrowState.UNPAID, createdOrder!!.cashlessState)
        assertEquals(CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT, createdOrder!!.cashlessPaymentMode)

        // 1. Webhook rejects wrong currency & mismatched kobo amount
        var wrongCurrencyAccepted = true
        viewModel.confirmPaystackWebhookSettlement(
            orderId = orderId,
            reference = createdOrder!!.paymentReference,
            paidAmountNaira = 50_000.0,
            currency = "USD"
        ) { settled, _, _ -> wrongCurrencyAccepted = settled }
        pumpLooper(8)
        assertFalse(wrongCurrencyAccepted)
        assertTrue(viewModel.escrowAuditLogs.value.any { it.orderId == orderId && it.action == "PAYMENT_AMOUNT_MISMATCH_BLOCKED" })

        var shortPayAccepted = true
        viewModel.confirmPaystackWebhookSettlement(
            orderId = orderId,
            reference = createdOrder!!.paymentReference,
            paidAmountNaira = 49_500.0,
            currency = "NGN"
        ) { settled, _, _ -> shortPayAccepted = settled }
        pumpLooper(8)
        assertFalse(shortPayAccepted)

        // 2. Valid webhook settles payment -> locks escrow + generates 4-digit OTP hash
        var validSettled = false
        var otpPlain = ""
        viewModel.confirmPaystackWebhookSettlement(
            orderId = orderId,
            reference = createdOrder!!.paymentReference,
            paidAmountNaira = 50_000.0,
            currency = "NGN",
            channelLabel = "dedicated_nuban"
        ) { settled, otp, _ ->
            validSettled = settled
            otpPlain = otp
        }
        pumpLooper(16)

        assertTrue(validSettled)
        assertEquals(4, otpPlain.length)
        assertTrue(otpPlain.all { it.isDigit() })

        val afterWebhook = viewModel.allOrders.value.first { it.orderId == orderId }
        assertEquals(CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY, afterWebhook.cashlessState)
        assertEquals(EscrowStatus.HELD, afterWebhook.escrowStatus)
        assertTrue(afterWebhook.deliveryOtpHash.length == 64)
        assertEquals(otpPlain, afterWebhook.customerDeliveryOtpPlain)

        // Idempotent replay returns exact same OTP without resetting state or duplicating audit
        var replayOtp = ""
        viewModel.confirmPaystackWebhookSettlement(
            orderId = orderId,
            reference = createdOrder!!.paymentReference,
            paidAmountNaira = 50_000.0,
            currency = "NGN"
        ) { _, otp, _ -> replayOtp = otp }
        pumpLooper(8)
        assertEquals(otpPlain, replayOtp)

        // 3. Invalid 4-digit OTP rejected by rider handover
        val wrongOtp = if (otpPlain == "1234") "5678" else "1234"
        var wrongOtpPassed = true
        viewModel.submitRiderDeliveryOtp(orderId, wrongOtp, "6.4474, 3.4723") { passed, _ ->
            wrongOtpPassed = passed
        }
        pumpLooper(10)
        assertFalse(wrongOtpPassed)
        assertTrue(viewModel.escrowAuditLogs.value.any { it.orderId == orderId && it.action == "DELIVERY_OTP_REJECTED" })

        // 4. Correct 4-digit OTP verifies handover -> starts 1-Hour Product Inspection Escrow
        val handoverStartMs = System.currentTimeMillis()
        var otpVerified = false
        viewModel.submitRiderDeliveryOtp(orderId, otpPlain, "6.4474, 3.4723") { passed, _ ->
            otpVerified = passed
        }
        pumpLooper(14)
        assertTrue(otpVerified)

        val inspectingOrder = viewModel.allOrders.value.first { it.orderId == orderId }
        assertEquals(CashlessEscrowState.IN_ESCROW_1HR_INSPECTION, inspectingOrder.cashlessState)
        assertEquals(OrderStatus.DELIVERED, inspectingOrder.status)
        assertEquals("6.4474, 3.4723", inspectingOrder.otpGpsCoords)
        assertTrue(inspectingOrder.deliveredAtMs >= handoverStartMs)
        assertEquals(inspectingOrder.deliveredAtMs + MainViewModel.ONE_HOUR_INSPECTION_ESCROW_MS, inspectingOrder.escrowExpiresAtMs)

        // 5. Early satisfaction release triggers immediate split payouts for Admin & Partner
        var earlyReleased = false
        viewModel.verifyProductAndReleaseEscrowEarly(orderId) { rel, _ -> earlyReleased = rel }
        pumpLooper(14)
        assertTrue(earlyReleased)

        val releasedOrder = viewModel.allOrders.value.first { it.orderId == orderId }
        assertEquals(CashlessEscrowState.RELEASED, releasedOrder.cashlessState)
        assertEquals(EscrowStatus.RELEASED, releasedOrder.escrowStatus)
        val payouts = viewModel.escrowPayouts.value.filter { it.orderId == orderId }
        assertEquals(2, payouts.size)
        assertTrue(payouts.any { it.recipientType == "ADMIN" && it.amountNaira == 7_500.0 })
        assertTrue(payouts.any { it.recipientType == "PARTNER" && it.amountNaira == 42_500.0 })
    }

    @Test
    fun payOnArrivalEligibility_disputeFreezeHaltsReleaseAndRefundsViaPaystack_andPinProtectsAdminOverrides() = runBlocking {
        // Eligibility checks: < ₦2,000, > ₦200,000, or unsupported zone blocked
        assertFalse(viewModel.checkPayOnArrivalEligibility(1_500.0, "Lagos").first)
        assertFalse(viewModel.checkPayOnArrivalEligibility(250_000.0, "Lagos").first)
        assertFalse(viewModel.checkPayOnArrivalEligibility(25_000.0, "Remote Mars Colony").first)
        assertTrue(viewModel.checkPayOnArrivalEligibility(30_000.0, "Victoria Island, Lagos").first)

        val prod = seedPartnerProduct(id = "prod-doorstep-dispute", price = 30_000.0)
        viewModel.addToCart(prod, "Shoppapp", "44mm", ProductColor("Midnight", "#111827"))
        pumpLooper()

        // Placing < 2,000 Pay on Arrival fails; valid 30,000 in Lagos succeeds as UNPAID
        var doorstepOrder: Order? = null
        viewModel.startCashlessPaystackOrder(
            customerName = "Ngozi Agu",
            customerEmail = "ngozi@shoppapp.ng",
            customerPhone = "08023334455",
            deliveryAddress = "20 Herbert Macaulay, Lagos",
            deliveryZoneLabel = "Lagos",
            cashlessMode = CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK,
            deliveryConditionTitle = "Standard",
            deliveryFeeAmount = 0.0
        ) { _, ord, _, _ -> doorstepOrder = ord }
        pumpLooper(16)

        assertNotNull(doorstepOrder)
        val orderId = doorstepOrder!!.orderId
        assertEquals(CashlessEscrowState.UNPAID, doorstepOrder!!.cashlessState)
        assertEquals(PaymentMethod.CASH_ON_DELIVERY, doorstepOrder!!.paymentMethod)

        // Generate Doorstep Paystack channel -> confirm via webhook -> verify OTP
        viewModel.generateDoorstepPaystackPayment(orderId, CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK) { _, _, _ -> }
        pumpLooper(10)
        var otp = ""
        viewModel.confirmPaystackWebhookSettlement(orderId, doorstepOrder!!.paymentReference, 30_000.0, "NGN") { _, issued, _ ->
            otp = issued
        }
        pumpLooper(12)
        viewModel.submitRiderDeliveryOtp(orderId, otp) { _, _ -> }
        pumpLooper(12)

        // Within 1-hour inspection window, freeze dispute requires photo & halts auto-release
        var blockedNoPhoto = true
        viewModel.freezeEscrowDisputeWithinOneHour(
            orderId = orderId,
            faultCategory = "Damaged Screen",
            reason = "Cracked glass upon unboxing",
            photoUri = ""
        ) { ok, _ -> blockedNoPhoto = ok }
        pumpLooper(8)
        assertFalse(blockedNoPhoto)

        var frozenOk = false
        viewModel.freezeEscrowDisputeWithinOneHour(
            orderId = orderId,
            faultCategory = "Damaged Screen",
            reason = "Cracked glass upon unboxing",
            photoUri = "content://media/dispute_screen.jpg"
        ) { ok, _ -> frozenOk = ok }
        pumpLooper(14)
        assertTrue(frozenOk)

        val frozenOrder = viewModel.allOrders.value.first { it.orderId == orderId }
        assertEquals(CashlessEscrowState.DISPUTED_HOLD, frozenOrder.cashlessState)
        assertTrue(frozenOrder.disputeFlag)

        // Cron expiry & Admin Force Release with PIN must BOTH be blocked while DISPUTED_HOLD is active
        viewModel.processExpiredEscrowReleasesLocalAndCloud(nowMillis = frozenOrder.escrowExpiresAtMs + 60_000L)
        pumpLooper(10)
        assertEquals(CashlessEscrowState.DISPUTED_HOLD, viewModel.allOrders.value.first { it.orderId == orderId }.cashlessState)

        var wrongPinReleased = true
        viewModel.adminForceReleaseEscrowWithPin(orderId, "0000") { ok, _ -> wrongPinReleased = ok }
        pumpLooper(6)
        assertFalse(wrongPinReleased)
        assertTrue(viewModel.escrowAuditLogs.value.any { it.orderId == orderId && it.action == "FORCE_RELEASE_PIN_REJECTED" })

        var disputedForceReleaseOk = true
        viewModel.adminForceReleaseEscrowWithPin(orderId, "2468") { ok, _ -> disputedForceReleaseOk = ok }
        pumpLooper(6)
        assertFalse(disputedForceReleaseOk)

        // Partner Subaccount Split edit rejects wrong PIN, succeeds with valid PIN 2468
        val activePartnerId = viewModel.partnerOrganizations.value.first().id
        var splitBadPin = true
        viewModel.updatePartnerSubaccountSplitRuleWithPin(
            partnerId = activePartnerId,
            businessName = "Zaria Looms",
            subaccountCode = "ACCT_NEW01",
            recipientCode = "RCP_NEW01",
            bankName = "GTBank",
            accountNumber = "0123456789",
            splitType = "percentage",
            splitValue = 80.0,
            adminPin = "9999"
        ) { ok, _ -> splitBadPin = ok }
        assertFalse(splitBadPin)

        var splitGoodPin = false
        viewModel.updatePartnerSubaccountSplitRuleWithPin(
            partnerId = activePartnerId,
            businessName = "Zaria Looms",
            subaccountCode = "ACCT_NEW01",
            recipientCode = "RCP_NEW01",
            bankName = "GTBank",
            accountNumber = "0123456789",
            splitType = "percentage",
            splitValue = 80.0,
            adminPin = "2468"
        ) { ok, _ -> splitGoodPin = ok }
        assertTrue(splitGoodPin)
        assertEquals("ACCT_NEW01", viewModel.partnerSubaccountRules.value.first { it.partnerId == activePartnerId }.subaccountCode)

        // Execute verified return Paystack refund -> REFUNDED
        var refunded = false
        viewModel.executeVerifiedReturnPaystackRefund(orderId, "Damaged parcel returned") { ok, _ -> refunded = ok }
        pumpLooper(12)
        assertTrue(refunded)
        assertEquals(CashlessEscrowState.REFUNDED, viewModel.allOrders.value.first { it.orderId == orderId }.cashlessState)
        assertEquals(EscrowStatus.REFUNDED, viewModel.allOrders.value.first { it.orderId == orderId }.escrowStatus)
    }

    @Test
    fun zeroActionAutoReleaseAtOneHourExpiry_andCashlessUiComponentsRenderAccurately() = runBlocking {
        val prod = seedPartnerProduct(id = "prod-cron-auto", price = 40_000.0)
        viewModel.addToCart(prod, "Shoppapp", "44mm", ProductColor("Midnight", "#111827"))
        pumpLooper()

        var cronOrder: Order? = null
        viewModel.startCashlessPaystackOrder(
            customerName = "Sadiq Danjuma",
            customerEmail = "sadiq@shoppapp.ng",
            customerPhone = "08055556677",
            deliveryAddress = "Wuse II, Abuja",
            deliveryZoneLabel = "Abuja",
            cashlessMode = CashlessPaymentMode.ONLINE_CARD_USSD,
            deliveryConditionTitle = "Standard",
            deliveryFeeAmount = 0.0
        ) { _, ord, _, _ -> cronOrder = ord }
        pumpLooper(14)

        val orderId = cronOrder!!.orderId
        var otp = ""
        viewModel.confirmPaystackWebhookSettlement(orderId, cronOrder!!.paymentReference, 40_000.0, "NGN", "card") { _, issued, _ ->
            otp = issued
        }
        pumpLooper(12)
        val awaitingDelivery = viewModel.allOrders.value.first { it.orderId == orderId }
        assertEquals(CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY, awaitingDelivery.cashlessState)

        viewModel.submitRiderDeliveryOtp(orderId, otp) { _, _ -> }
        pumpLooper(12)

        val inspecting = viewModel.allOrders.value.first { it.orderId == orderId }
        assertEquals(CashlessEscrowState.IN_ESCROW_1HR_INSPECTION, inspecting.cashlessState)

        // Verify Inspection Countdown Card, OTP Banner, and Virtual Account Card render accurately
        composeRule.setContent {
            MyApplicationTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    CustomerOneTimeVirtualAccountCard(
                        bankName = "Paystack-Titan",
                        accountNumber = "9988776655",
                        accountName = "Shoppapp / Sadiq",
                        amountNaira = 40_000.0,
                        expiresAtMs = System.currentTimeMillis() + 30 * 60_000L,
                        reference = "CSH-UI-01",
                        isPaymentConfirmed = true
                    )
                    CustomerDeliveryOtpBanner(order = awaitingDelivery)
                    DoorstepCashlessPaymentSheet(
                        order = awaitingDelivery.copy(
                            paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
                            cashlessState = CashlessEscrowState.UNPAID,
                            isCreditAlertConfirmed = false
                        ),
                        onGenerateDoorstepChannel = {},
                        onCheckPaymentStatus = {}
                    )
                    OneHourInspectionCountdownCard(
                        order = inspecting,
                        onVerifyReleaseEarly = {},
                        onFreezeDisputeWithPhoto = { _, _, _ -> }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("one_time_virtual_account_card").assertIsDisplayed()
        composeRule.onNodeWithTag("virtual_account_live_status").assertTextContains("Payment Confirmed", substring = true)
        composeRule.onNodeWithTag("customer_delivery_otp_banner_$orderId").assertIsDisplayed()
        composeRule.onNodeWithTag("doorstep_cashless_sheet_$orderId").assertExists()
        composeRule.onNodeWithTag("inspection_countdown_card_$orderId").assertExists()
        composeRule.onNodeWithTag("verify_release_early_button_$orderId").assertIsEnabled()
        composeRule.onNodeWithTag("request_return_dispute_button_$orderId").assertIsEnabled()

        // Before 1 hour passes -> stays HELD
        viewModel.processExpiredEscrowReleasesLocalAndCloud(nowMillis = inspecting.escrowExpiresAtMs - 10_000L)
        pumpLooper(8)
        assertEquals(CashlessEscrowState.IN_ESCROW_1HR_INSPECTION, viewModel.allOrders.value.first { it.orderId == orderId }.cashlessState)

        // At 00:00 (after 1 hour) -> zero-action auto-releases & disburses Admin + Partner splits
        viewModel.processExpiredEscrowReleasesLocalAndCloud(nowMillis = inspecting.escrowExpiresAtMs + 1_000L)
        pumpLooper(12)
        val released = viewModel.allOrders.value.first { it.orderId == orderId }
        assertEquals(CashlessEscrowState.RELEASED, released.cashlessState)
        assertEquals(EscrowStatus.RELEASED, released.escrowStatus)
        assertTrue(viewModel.escrowPayouts.value.any { it.orderId == orderId && it.triggerSource == "cron" })
    }

    @Test
    fun opayMoniepointAdminConventionalAccount_confirmsWithPin_locksInEscrow_andReleasesAfterOneHour() = runBlocking {
        viewModel.updateStoreProfile(
            viewModel.storeProfile.value.copy(
                extraBankName = "Zenith Bank",
                extraBankAccountNumber = "1011223344",
                extraBankAccountName = "Shoppapp",
                opayAccountNumber = "8123456789",
                opayAccountName = "Shoppapp OPay",
                moniepointAccountNumber = "5566778899",
                moniepointAccountName = "Shoppapp Moniepoint"
            ),
            syncToCloud = false
        )
        pumpLooper(4)

        val prod = seedPartnerProduct(id = "prod-opay-conv-1", price = 60_000.0)
        viewModel.addToCart(prod, "Shoppapp", "44mm", ProductColor("Midnight", "#111827"))
        pumpLooper()

        var startedOk = false
        var convOrder: Order? = null
        viewModel.startCashlessPaystackOrder(
            customerName = "Bola Adesina",
            customerEmail = "bola@shoppapp.ng",
            customerPhone = "08060001122",
            deliveryAddress = "14 Allen Avenue, Ikeja, Lagos",
            deliveryZoneLabel = "Lagos",
            cashlessMode = CashlessPaymentMode.ONLINE_ADMIN_CONVENTIONAL_OPAY_MONIEPOINT,
            deliveryConditionTitle = "Standard",
            deliveryFeeAmount = 0.0
        ) { ok, ord, _, _ ->
            startedOk = ok
            convOrder = ord
        }
        pumpLooper(14)

        assertTrue(startedOk)
        assertNotNull(convOrder)
        val orderId = convOrder!!.orderId
        assertEquals(CashlessPaymentMode.ONLINE_ADMIN_CONVENTIONAL_OPAY_MONIEPOINT, convOrder!!.cashlessPaymentMode)
        assertEquals("Zenith Bank", convOrder!!.virtualBankName)
        assertEquals("1011223344", convOrder!!.virtualAccountNumber)
        assertEquals(CashlessEscrowState.UNPAID, convOrder!!.cashlessState)

        // Customer notifies Admin that OPay/Moniepoint transfer was sent
        var notifiedOk = false
        viewModel.notifyAdminConventionalTransferSent(orderId, "OPay") { ok, _ -> notifiedOk = ok }
        pumpLooper(6)
        assertTrue(notifiedOk)
        assertTrue(viewModel.escrowAuditLogs.value.any { it.orderId == orderId && it.action == "CUSTOMER_SENT_CONVENTIONAL_TRANSFER_ALERT" })

        // Wrong PIN rejected
        var wrongPinOk = true
        viewModel.confirmAdminConventionalTransferIntoEscrow(orderId, "OPay", "9999") { ok, _, _ -> wrongPinOk = ok }
        pumpLooper(6)
        assertFalse(wrongPinOk)
        assertEquals(CashlessEscrowState.UNPAID, viewModel.allOrders.value.first { it.orderId == orderId }.cashlessState)

        // Valid PIN 2468 locks into Escrow & issues 4-digit OTP
        var confirmedOk = false
        var issuedOtp = ""
        viewModel.confirmAdminConventionalTransferIntoEscrow(orderId, "OPay -> Admin Conventional", "2468") { ok, otp, _ ->
            confirmedOk = ok
            issuedOtp = otp
        }
        pumpLooper(14)
        assertTrue(confirmedOk)
        assertEquals(4, issuedOtp.length)

        val locked = viewModel.allOrders.value.first { it.orderId == orderId }
        assertEquals(CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY, locked.cashlessState)
        assertEquals(EscrowStatus.HELD, locked.escrowStatus)
        assertTrue(locked.isCreditAlertConfirmed)

        // Handover via 4-digit OTP starts 1-Hour Product Inspection Escrow
        var otpOk = false
        viewModel.submitRiderDeliveryOtp(orderId, issuedOtp, "6.6018, 3.3515") { ok, _ -> otpOk = ok }
        pumpLooper(12)
        assertTrue(otpOk)

        val inspecting = viewModel.allOrders.value.first { it.orderId == orderId }
        assertEquals(CashlessEscrowState.IN_ESCROW_1HR_INSPECTION, inspecting.cashlessState)

        // Released after 1 hour with Admin & Partner splits
        viewModel.processExpiredEscrowReleasesLocalAndCloud(nowMillis = inspecting.escrowExpiresAtMs + 1_000L)
        pumpLooper(12)
        val released = viewModel.allOrders.value.first { it.orderId == orderId }
        assertEquals(CashlessEscrowState.RELEASED, released.cashlessState)
        assertEquals(EscrowStatus.RELEASED, released.escrowStatus)
        val payouts = viewModel.escrowPayouts.value.filter { it.orderId == orderId }
        assertEquals(2, payouts.size)
        assertTrue(payouts.any { it.recipientType == "ADMIN" && it.amountNaira == 9_000.0 })
        assertTrue(payouts.any { it.recipientType == "PARTNER" && it.amountNaira == 51_000.0 })
    }

    @Test
    fun `conventional bank transfer and admin confirm orders lock in escrow and release to Shoppapp after 1 hour`() = runBlocking {
        val currentProfile = viewModel.storeProfile.value
        viewModel.updateStoreProfile(
            currentProfile.copy(
                extraBankName = "GTBank",
                extraBankAccountNumber = "0123456789",
                extraBankAccountName = "Shoppapp Enterprises",
                moniepointAccountNumber = "8881112223"
            ),
            syncToCloud = false
        )
        val prod = seedPartnerProduct(id = "prod-gtb-conv-1", price = 40_000.0)
        viewModel.addToCart(prod, "Shoppapp", "Standard", ProductColor("Black", "#000000"))
        pumpLooper()

        // Order starts in ONLINE_ONE_TIME_ACCOUNT, then customer pays Admin account via Moniepoint/Conventional Bank
        var placedOrder: Order? = null
        viewModel.startCashlessPaystackOrder(
            customerName = "Chinedu Okafor",
            customerEmail = "chinedu@shoppapp.ng",
            customerPhone = "08077778888",
            deliveryAddress = "52 Admiralty Way, Lekki Phase 1, Lagos",
            deliveryZoneLabel = "Lagos",
            cashlessMode = CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT,
            deliveryConditionTitle = "Standard",
            deliveryFeeAmount = 0.0
        ) { _, ord, _, _ ->
            placedOrder = ord
        }
        pumpLooper(12)
        assertNotNull(placedOrder)
        val orderId = placedOrder!!.orderId

        var alertedOk = false
        viewModel.notifyAdminConventionalTransferSent(orderId, "Moniepoint / GTBank") { ok, _ ->
            alertedOk = ok
        }
        pumpLooper(6)
        assertTrue(alertedOk)
        val switchedOrder = viewModel.allOrders.value.first { it.orderId == orderId }
        assertEquals(CashlessPaymentMode.ONLINE_ADMIN_CONVENTIONAL_OPAY_MONIEPOINT, switchedOrder.cashlessPaymentMode)

        // Admin confirms from Orders Tab (CONFIRMED -> DELIVERED) without bypassing Escrow
        viewModel.updateOrderStatus(orderId, OrderStatus.CONFIRMED, "Verified GTBank credit alert")
        pumpLooper(12)
        val afterConfirm = viewModel.allOrders.value.first { it.orderId == orderId }
        assertEquals(EscrowStatus.HELD, afterConfirm.escrowStatus)
        assertEquals(CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY, afterConfirm.cashlessState)
        assertEquals(4, afterConfirm.customerDeliveryOtpPlain.length)
        assertTrue(viewModel.escrowLedger.value.any { it.orderId == orderId && it.status == EscrowStatus.HELD })

        // Marking DELIVERED activates 1-Hour Escrow timer
        viewModel.updateOrderStatus(orderId, OrderStatus.DELIVERED, "Handed over at Lekki")
        pumpLooper(12)
        val afterDeliver = viewModel.allOrders.value.first { it.orderId == orderId }
        assertEquals(EscrowStatus.DELIVERY_CONFIRMED, afterDeliver.escrowStatus)
        assertEquals(CashlessEscrowState.IN_ESCROW_1HR_INSPECTION, afterDeliver.cashlessState)
        assertTrue(afterDeliver.escrowExpiresAtMs >= afterDeliver.deliveredAtMs + MainViewModel.ONE_HOUR_INSPECTION_ESCROW_MS - 1_000L)

        // Auto-release after 1 hour settles to Shoppapp account
        viewModel.processExpiredEscrowReleasesLocalAndCloud(nowMillis = afterDeliver.escrowExpiresAtMs + 1_000L)
        pumpLooper(12)
        val afterRelease = viewModel.allOrders.value.first { it.orderId == orderId }
        assertEquals(EscrowStatus.RELEASED, afterRelease.escrowStatus)
        assertEquals(CashlessEscrowState.RELEASED, afterRelease.cashlessState)
    }

    @Test
    fun `repeated failed Paystack alerts are rate-limited and do not flood customer notifications`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val orderId = "ORD-FAIL-THROTTLE-1"
        ShopNotificationHelper.clearFailedPaymentCooldown(ctx, orderId)
        val beforeCount = ShopNotificationHelper.customerNotifications.value.count { it.referenceId == orderId }

        repeat(5) {
            ShopNotificationHelper.notifyPaymentFailedUncredited(
                context = ctx,
                orderId = orderId,
                portalTitle = "Paystack (card)",
                amountText = "₦25,000",
                isNetworkDelay = false
            )
        }
        ShopNotificationHelper.notifyOrderStatusChange(
            context = ctx,
            orderId = orderId,
            newStatus = OrderStatus.PENDING_VERIFICATION,
            note = "ORDER & PAYMENT FAILED — Paystack attempt failed (card)"
        )

        val duringCooldownCount = ShopNotificationHelper.customerNotifications.value.count { it.referenceId == orderId }
        assertEquals(beforeCount + 1, duringCooldownCount)
        assertTrue(ShopNotificationHelper.shouldThrottleFailedPaymentNotification(ctx, orderId))

        // Confirming payment clears the cooldown
        ShopNotificationHelper.notifyPaymentConfirmedReceipt(
            context = ctx,
            orderId = orderId,
            portalTitle = "OPay -> Admin Bank",
            amountText = "₦25,000"
        )
        assertFalse(ShopNotificationHelper.shouldThrottleFailedPaymentNotification(ctx, orderId))
    }
}
