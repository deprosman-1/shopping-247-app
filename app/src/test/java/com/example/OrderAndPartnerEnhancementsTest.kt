package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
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
import com.example.data.model.CartItem
import com.example.data.model.CreditVerificationStatus
import com.example.data.model.EscrowStatus
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PartnerAgreementStatus
import com.example.data.model.PartnerOrganization
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.ProductColor
import com.example.data.model.computePartnerMouProfitAnalysis
import com.example.data.remote.PaystackOneTimeAccountResult
import com.example.ui.components.OrderOneHourActionWindowCard
import com.example.ui.components.OrderPodPaystackAccountCard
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
@Config(sdk = [36], qualifiers = "w480dp-h1600dp")
class OrderAndPartnerEnhancementsTest {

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
            delay(35)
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
    fun oneHourWindow_helperAndButtons_enableBeforeExpiryAndInactivateAfterExpiry() {
        val now = System.currentTimeMillis()
        val freshOrder = Order(
            orderId = "ORD-FRESH-1",
            customerId = "cust-fresh",
            customerName = "Promise",
            customerEmail = "promise@example.com",
            customerPhone = "08012345678",
            deliveryAddress = "12 Admiralty Way, Lagos",
            itemsSummary = "1x Linen Shirt",
            totalAmount = 25_000.0,
            paymentMethod = PaymentMethod.PAYSTACK,
            paymentAccount = "Paystack",
            paymentReference = "PSK-FRESH-1",
            senderName = "Promise",
            status = OrderStatus.PENDING_VERIFICATION,
            createdAt = now - 5 * 60_000L
        )
        val expiredOrder = freshOrder.copy(
            orderId = "ORD-EXPIRED-1",
            createdAt = now - (61 * 60_000L)
        )

        assertTrue(MainViewModel.canModifyOrCancelOrderWithinOneHour(freshOrder, now))
        assertTrue(MainViewModel.remainingOrderModificationWindowMs(freshOrder, now) > 50 * 60_000L)
        assertFalse(MainViewModel.canModifyOrCancelOrderWithinOneHour(expiredOrder, now))
        assertEquals(0L, MainViewModel.remainingOrderModificationWindowMs(expiredOrder, now))

        composeRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                OrderOneHourActionWindowCard(
                    order = freshOrder,
                    catalogProducts = emptyList(),
                    onSubstituteOrder = { _, _ -> },
                    onEditOrderDetails = { _, _ -> },
                    onCancelOrder = { _ -> }
                )
            }
        }
        // Instant online payment orders allow Change & Cancel within 1 hour, but NOT item substitution
        assertFalse(MainViewModel.canSubstituteOrderWithinOneHour(freshOrder, now))
        composeRule.onNodeWithTag("order_substitute_button_ORD-FRESH-1").assertIsNotEnabled()
        composeRule.onNodeWithTag("order_change_details_button_ORD-FRESH-1").assertIsEnabled()
        composeRule.onNodeWithTag("order_one_hour_cancel_button_ORD-FRESH-1").assertIsEnabled()
        composeRule.onNodeWithTag("order_substitution_poa_only_note_ORD-FRESH-1").assertExists()
    }

    @Test
    fun oneHourWindow_expiredOrder_automaticallyDisablesButtons() {
        val expiredOrder = Order(
            orderId = "ORD-EXPIRED-UI",
            customerId = "cust-exp",
            customerName = "Promise",
            customerEmail = "promise@example.com",
            customerPhone = "08012345678",
            deliveryAddress = "12 Admiralty Way, Lagos",
            itemsSummary = "1x Classic Watch",
            totalAmount = 40_000.0,
            paymentMethod = PaymentMethod.OPAY,
            paymentAccount = "OPay ODIYA",
            paymentReference = "OPY-EXP-1",
            senderName = "Promise",
            status = OrderStatus.CONFIRMED,
            createdAt = System.currentTimeMillis() - (65 * 60_000L)
        )

        composeRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                OrderOneHourActionWindowCard(
                    order = expiredOrder,
                    catalogProducts = emptyList(),
                    onSubstituteOrder = { _, _ -> },
                    onEditOrderDetails = { _, _ -> },
                    onCancelOrder = { _ -> }
                )
            }
        }
        composeRule.onNodeWithTag("order_substitute_button_ORD-EXPIRED-UI").assertIsNotEnabled()
        composeRule.onNodeWithTag("order_change_details_button_ORD-EXPIRED-UI").assertIsNotEnabled()
        composeRule.onNodeWithTag("order_one_hour_cancel_button_ORD-EXPIRED-UI").assertIsNotEnabled()
    }

    @Test
    fun paymentOnDelivery_isZeroCashAndDisplaysPaystackOneTimeAccountCard() {
        assertTrue(PaymentMethod.CASH_ON_DELIVERY.title.contains("Cashless", ignoreCase = true))
        assertTrue(PaymentMethod.CASH_ON_DELIVERY.subtitle.contains("Zero cash", ignoreCase = true))
        assertTrue(PaymentMethod.CASH_ON_DELIVERY.subtitle.contains("Paystack", ignoreCase = true))

        val podOrder = Order(
            orderId = "ORD-POD-77",
            customerId = "cust-pod",
            customerName = "Amaka",
            customerEmail = "amaka@example.com",
            customerPhone = "08022223333",
            deliveryAddress = "Plot 9 Abuja",
            itemsSummary = "1x Designer Bag",
            totalAmount = 68_000.0,
            paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
            paymentAccount = "Paystack One-Time Account on Delivery",
            paymentReference = "POD-ORDPOD77-999",
            senderName = "Amaka",
            status = OrderStatus.PENDING_VERIFICATION,
            isCreditAlertConfirmed = false
        )
        val accountInfo = PaystackOneTimeAccountResult(
            success = true,
            accountNumber = "9900112233",
            bankName = "Titan Paystack Bank",
            accountName = "ODIYA POD Checkout",
            reference = "POD-ORDPOD77-999",
            expiresAt = "Expires in 60 mins"
        )

        composeRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                OrderPodPaystackAccountCard(
                    order = podOrder,
                    generatedAccount = accountInfo,
                    onGenerateOneTimeAccount = {}
                )
            }
        }
        composeRule.onNodeWithText("9900112233", substring = true).assertExists()
        composeRule.onNodeWithText("Titan Paystack Bank", substring = true).assertExists()
    }

    @Test
    fun computePartnerMouProfitAnalysis_calculatesFxCostsTaxAndBreakEvenAccurately() {
        val analysis = computePartnerMouProfitAnalysis(
            usdToNgnRate = 1600.0,
            projectedUnitsPerMonth = 50,
            averageUnitPriceNaira = 20_000.0,
            monthlyHostingFeeNaira = 30_000.0,
            commissionPercent = 10.0,
            staffPaymentMonthlyNaira = 40_000.0,
            equipmentMaintenanceMonthlyNaira = 10_000.0,
            otherOperatingCostMonthlyNaira = 10_000.0,
            taxRatePercent = 10.0
        )

        // GMV = 1,000,000; Commission = 100,000; Hosting = 30,000; Revenue = 130,000
        // Costs = 60,000; Pre-tax = 70,000; Tax (10%) = 7,000; Post-tax = 63,000
        assertEquals(1_000_000.0, analysis.grossMerchandiseValueNaira, 0.01)
        assertEquals(100_000.0, analysis.commissionRevenueNaira, 0.01)
        assertEquals(130_000.0, analysis.totalMonthlyRevenueNaira, 0.01)
        assertEquals(60_000.0, analysis.totalRunningCostNaira, 0.01)
        assertEquals(70_000.0, analysis.preTaxNetProfitNaira, 0.01)
        assertEquals(7_000.0, analysis.taxAmountNaira, 0.01)
        assertEquals(63_000.0, analysis.postTaxNetProfitNaira, 0.01)
        assertEquals(63_000.0 / 1600.0, analysis.postTaxNetProfitUsd, 0.01)
        // Break-even shortfall after 30k hosting = 30k / (20k * 10% = 2k/unit) = 15 units
        assertEquals(15, analysis.breakEvenUnitsNeeded)
    }

    @Test
    fun mixedPartnerCart_splitPlanPreservesDistinctiveIdentifiers() {
        val partnerA = PartnerOrganization(
            id = "PRT-A",
            businessName = "Zaria Looms",
            ownerName = "Hauwa",
            ownerPhone = "08011112222",
            businessAddress = "Zaria",
            primaryCategory = "Clothes",
            agreementDate = "01 Dec 2026",
            stipulatedCommissionPercent = 10.0,
            status = PartnerAgreementStatus.FINALIZED,
            paystackSubaccountCode = "ACCT_ZARIA01",
            partnerIdentifierLabel = "ZAR-01",
            partnerIdentifierIcon = "⭐"
        )
        val partnerB = PartnerOrganization(
            id = "PRT-B",
            businessName = "Lekki Footwear",
            ownerName = "Chidi",
            ownerPhone = "08033334444",
            businessAddress = "Lekki",
            primaryCategory = "Shoes",
            agreementDate = "01 Dec 2026",
            stipulatedCommissionPercent = 15.0,
            status = PartnerAgreementStatus.FINALIZED,
            paystackSubaccountCode = "ACCT_LEKKI02",
            partnerIdentifierLabel = "LEK-02",
            partnerIdentifierIcon = "💎"
        )

        val prodA = Product(
            id = "p-a",
            title = "Silk Tunic",
            category = "Clothes",
            brand = "Zaria",
            availableSizes = listOf("L"),
            availableColors = listOf(ProductColor("Gold", "#F59E0B")),
            basePrice = 20_000.0,
            stockQuantity = 10,
            imageUrl = "",
            description = "Desc",
            partnerId = partnerA.id,
            partnerName = partnerA.businessName,
            partnerCommissionPercent = 10.0,
            partnerIdentifierLabel = partnerA.partnerIdentifierLabel,
            partnerIdentifierIcon = partnerA.partnerIdentifierIcon
        )
        val prodB = Product(
            id = "p-b",
            title = "Leather Loafers",
            category = "Shoes",
            brand = "Lekki",
            availableSizes = listOf("42"),
            availableColors = listOf(ProductColor("Black", "#000000")),
            basePrice = 40_000.0,
            stockQuantity = 10,
            imageUrl = "",
            description = "Desc",
            partnerId = partnerB.id,
            partnerName = partnerB.businessName,
            partnerCommissionPercent = 15.0,
            partnerIdentifierLabel = partnerB.partnerIdentifierLabel,
            partnerIdentifierIcon = partnerB.partnerIdentifierIcon
        )

        val cart = listOf(
            CartItem(
                product = prodA,
                quantity = 1,
                selectedBrand = prodA.brand,
                selectedSize = "L",
                selectedColor = ProductColor("Gold", "#F59E0B"),
                unitPrice = prodA.basePrice
            ),
            CartItem(
                product = prodB,
                quantity = 1,
                selectedBrand = prodB.brand,
                selectedSize = "42",
                selectedColor = ProductColor("Black", "#000000"),
                unitPrice = prodB.basePrice
            )
        )

        val plan = viewModel.paystackGateway.calculatePaystackSplitPlan(
            cartItems = cart,
            partners = listOf(partnerA, partnerB),
            deliveryFeeNaira = 0.0
        )

        assertTrue(plan.hasActiveSubaccountSplit)
        assertEquals(2, plan.allocations.size)
        val allocA = plan.allocations.first { it.partnerId == "PRT-A" }
        val allocB = plan.allocations.first { it.partnerId == "PRT-B" }
        assertEquals("⭐ ZAR-01", "${allocA.partnerIdentifierIcon} ${allocA.partnerIdentifierLabel}")
        assertEquals("💎 LEK-02", "${allocB.partnerIdentifierIcon} ${allocB.partnerIdentifierLabel}")
        assertEquals("ACCT_ZARIA01", allocA.subaccountCode)
        assertEquals("ACCT_LEKKI02", allocB.subaccountCode)
    }

    @Test
    fun podOrder_appliesOneHourEscrowOnConfirmation_andDisplaysTimer() = runBlocking {
        val podItem = Product(
            id = "prod-pod-escrow-1",
            title = "Smart Blender Pro",
            category = "Electronics",
            brand = "Shoppapp",
            availableBrands = listOf("Shoppapp"),
            availableSizes = listOf("Standard"),
            availableColors = listOf(ProductColor("Silver", "#94A3B8")),
            basePrice = 45_000.0,
            stockQuantity = 10,
            imageUrl = "",
            description = "Tested appliance"
        )
        viewModel.repository.saveProduct(podItem)
        viewModel.addToCart(podItem, "Shoppapp", "Standard", ProductColor("Silver", "#94A3B8"))

        var podOrderId = ""
        viewModel.placeOrder(
            customerName = "Uche Nnadi",
            customerEmail = "uche@example.com",
            customerPhone = "08033334444",
            deliveryAddress = "Wuse II, Abuja",
            paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
            paymentAccountOrTerminal = "Paystack One-Time Account on Delivery",
            paymentReference = "POD-UCHE-01",
            senderName = "Uche Nnadi",
            deliveryConditionTitle = "Standard Delivery",
            deliveryFeeAmount = 0.0,
            isCreditAlertReceived = false,
            onSuccess = { podOrderId = it.orderId },
            onFailure = {}
        )
        repeat(12) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(40)
        }

        val initialOrder = viewModel.allOrders.value.first { it.orderId == podOrderId }
        assertEquals(EscrowStatus.NONE, initialOrder.escrowStatus)

        val confirmStartMs = System.currentTimeMillis()
        var riderConfirmed = false
        viewModel.confirmPodPaymentByDispatchRider(podOrderId, "Customer paid via Paystack 1-time acct") { ok, _ ->
            riderConfirmed = ok
        }
        repeat(14) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(45)
        }
        assertTrue(riderConfirmed)

        val oneHourMs = MainViewModel.ONE_HOUR_INSPECTION_ESCROW_MS
        val afterConfirmOrder = viewModel.allOrders.value.first { it.orderId == podOrderId }
        val heldEntry = viewModel.escrowLedger.value.first { it.orderId == podOrderId }
        assertEquals(EscrowStatus.HELD, afterConfirmOrder.escrowStatus)
        assertEquals(EscrowStatus.HELD, heldEntry.status)
        assertTrue(
            "POD Escrow hold must be 1 hour",
            heldEntry.releaseAfterAt in (confirmStartMs + oneHourMs - 10_000L)..(System.currentTimeMillis() + oneHourMs + 10_000L)
        )
        assertTrue(
            heldEntry.note.contains("1-Hour", ignoreCase = true) ||
                heldEntry.note.contains("1 hour", ignoreCase = true)
        )

        // At +59m, Escrow must stay HELD for the full 1-hour inspection window
        viewModel.processExpiredEscrowReleasesLocalAndCloud(nowMillis = heldEntry.releaseAfterAt - 60_000L)
        repeat(8) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(35)
        }
        assertEquals(EscrowStatus.HELD, viewModel.escrowLedger.value.first { it.orderId == podOrderId }.status)

        // Verify live 1-Hour Inspection Escrow countdown renders on OrderPodPaystackAccountCard
        composeRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                OrderPodPaystackAccountCard(
                    order = afterConfirmOrder,
                    generatedAccount = null,
                    onGenerateOneTimeAccount = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pod_inspection_escrow_timer_$podOrderId").assertExists()

        // After 1 hour passes, POD Escrow auto-releases cleanly to Shoppapp & Partner split accounts
        viewModel.processExpiredEscrowReleasesLocalAndCloud(nowMillis = heldEntry.releaseAfterAt + 1_000L)
        repeat(10) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(40)
        }
        val releasedEntry = viewModel.escrowLedger.value.first { it.orderId == podOrderId }
        assertEquals(EscrowStatus.RELEASED, releasedEntry.status)
    }

    @Test
    fun paystackCompatibleChannels_excludeMoniepointAndPalmpay_andVerifyCureWindow() = runBlocking {
        // Moniepoint & PalmPay are excluded from Paystack-compatible checkout options
        assertFalse(PaymentMethod.MONIEPOINT.isPaystackCompatibleOption)
        assertFalse(PaymentMethod.PALMPAY.isPaystackCompatibleOption)
        assertTrue(PaymentMethod.PAYSTACK.isPaystackCompatibleOption)
        assertTrue(PaymentMethod.OPAY.isPaystackCompatibleOption)
        assertTrue(PaymentMethod.SAVED_CARD.isPaystackCompatibleOption)
        assertTrue(PaymentMethod.CASH_ON_DELIVERY.isPaystackCompatibleOption)

        val item = Product(
            id = "prod-cure-1",
            title = "Shoppapp Signature Loafers",
            category = "Shoes",
            brand = "Shoppapp",
            availableBrands = listOf("Shoppapp"),
            availableSizes = listOf("42"),
            availableColors = listOf(ProductColor("Black", "#111827")),
            basePrice = 30_000.0,
            stockQuantity = 10,
            imageUrl = "",
            description = "Leather loafers"
        )
        viewModel.repository.saveProduct(item)
        val dao = DeprosDatabase.getDatabase(app).dao()

        // 1. Failed/Declined payment within 1-hour cure window cures into 24h Escrow upon credit alert
        viewModel.addToCart(item, "Shoppapp", "42", ProductColor("Black", "#111827"))
        var withinCureId = ""
        viewModel.placeOrder(
            customerName = "Bisi Ade",
            customerEmail = "bisi@shoppapp.store",
            customerPhone = "08011112222",
            deliveryAddress = "Ikeja, Lagos",
            paymentMethod = PaymentMethod.PAYSTACK,
            paymentAccountOrTerminal = "Paystack One-Time Acct",
            paymentReference = "PSK-CURE-1",
            senderName = "Bisi Ade",
            deliveryConditionTitle = "Standard",
            deliveryFeeAmount = 0.0,
            isCreditAlertReceived = false,
            creditVerificationStatus = CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED,
            onSuccess = { withinCureId = it.orderId },
            onFailure = {}
        )
        repeat(12) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(40)
        }
        assertTrue(withinCureId.isNotBlank())
        assertFalse(viewModel.escrowLedger.value.any { it.orderId == withinCureId })

        viewModel.recordOrderCreditAlertReceived(withinCureId, "Network Restored Credit", enforceFailedCureWindow = true)
        repeat(14) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(40)
        }
        val curedOrder = viewModel.allOrders.value.first { it.orderId == withinCureId }
        assertTrue(curedOrder.isCreditAlertConfirmed)
        assertEquals(CreditVerificationStatus.CONFIRMED_CREDITED, curedOrder.creditVerificationStatus)
        assertEquals(EscrowStatus.HELD, curedOrder.escrowStatus)

        // 2. Failed/Declined payment PAST 1-hour cure window stays uncredited & excluded from Escrow
        viewModel.addToCart(item, "Shoppapp", "42", ProductColor("Black", "#111827"))
        var expiredCureId = ""
        viewModel.placeOrder(
            customerName = "Sadiq Musa",
            customerEmail = "sadiq@shoppapp.store",
            customerPhone = "08022223333",
            deliveryAddress = "Abuja",
            paymentMethod = PaymentMethod.OPAY,
            paymentAccountOrTerminal = "Paystack One-Time Acct",
            paymentReference = "PSK-CURE-2",
            senderName = "Sadiq Musa",
            deliveryConditionTitle = "Standard",
            deliveryFeeAmount = 0.0,
            isCreditAlertReceived = false,
            creditVerificationStatus = CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED,
            onSuccess = { expiredCureId = it.orderId },
            onFailure = {}
        )
        repeat(12) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(40)
        }
        assertTrue(expiredCureId.isNotBlank())
        val existingEntity = dao.getOrderById(expiredCureId)!!
        dao.insertOrder(existingEntity.copy(createdAt = System.currentTimeMillis() - (75L * 60L * 1000L)))
        repeat(10) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(40)
        }

        viewModel.recordOrderCreditAlertReceived(expiredCureId, "Late Credit", enforceFailedCureWindow = true)
        repeat(14) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(40)
        }
        val expiredOrder = viewModel.allOrders.value.first { it.orderId == expiredCureId }
        assertFalse(expiredOrder.isCreditAlertConfirmed)
        assertEquals(CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED, expiredOrder.creditVerificationStatus)
        assertEquals(EscrowStatus.NONE, expiredOrder.escrowStatus)
        assertFalse(viewModel.escrowLedger.value.any { it.orderId == expiredCureId })
    }

    @Test
    fun oneHourSubstitution_onlyForPayOnArrival_andOverridesInitialReceiptNotification() = runBlocking {
        com.example.util.ShopNotificationHelper.clearCustomerNotifications(app)
        val dao = DeprosDatabase.getDatabase(app).dao()
        val now = System.currentTimeMillis()
        val poaOrderId = "ORD-POA-SUB-1"
        val onlineOrderId = "ORD-ONL-SUB-1"

        val poaAddr = "15 Allen Avenue, Ikeja, Lagos [Delivery: Express Doorstep (Lagos, 6–12 hrs) (₦3,000)]"
        val onlineAddr = "22 Wuse II, Abuja [Delivery: Standard Doorstep (Abuja, 1–2 days) (₦2,000)]"
        dao.insertOrder(
            com.example.data.local.OrderEntity(
                orderId = poaOrderId,
                customerId = "cust-poa",
                customerName = "Chidi Okafor",
                customerEmail = "chidi@example.com",
                customerPhone = "08030001122",
                deliveryAddress = poaAddr,
                itemsSummary = "1x Classic Shirt @ ₦15000",
                totalAmount = 18000.0,
                profit = 2700.0,
                paymentMethod = PaymentMethod.CASH_ON_DELIVERY.name,
                paymentAccount = "Generate Doorstep 1-Time Account",
                paymentReference = "POA-SUB-1",
                senderName = "Chidi Okafor",
                status = OrderStatus.PENDING_VERIFICATION.name,
                createdAt = now - 5 * 60_000L,
                verificationNote = "Awaiting arrival"
            )
        )
        dao.insertOrder(
            com.example.data.local.OrderEntity(
                orderId = onlineOrderId,
                customerId = "cust-onl",
                customerName = "Zainab Bello",
                customerEmail = "zainab@example.com",
                customerPhone = "08090003344",
                deliveryAddress = onlineAddr,
                itemsSummary = "1x Silk Scarf @ ₦12000",
                totalAmount = 14000.0,
                profit = 2100.0,
                paymentMethod = PaymentMethod.PAYSTACK.name,
                paymentAccount = "Paystack One-Time Virtual Account",
                paymentReference = "PSK-ONL-1",
                senderName = "Zainab Bello",
                status = OrderStatus.CONFIRMED.name,
                createdAt = now - 5 * 60_000L,
                verificationNote = "Paid online"
            )
        )
        repeat(10) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(35)
        }

        // Seed initial order submission receipt notifications for both orders
        com.example.util.ShopNotificationHelper.notifyComprehensiveOrderSubmitted(
            context = app,
            orderId = poaOrderId,
            customerName = "Chidi Okafor",
            customerPhone = "08030001122",
            itemsSummary = "1x Classic Shirt @ ₦15000",
            amountText = "₦18,000",
            deliveryAddress = poaAddr,
            deliveryCondition = "Express Doorstep (Lagos, 6–12 hrs) (₦3,000)",
            isPickupStation = false,
            paymentProcessLabel = "Generate Doorstep 1-Time Account"
        )
        com.example.util.ShopNotificationHelper.notifyComprehensiveOrderSubmitted(
            context = app,
            orderId = onlineOrderId,
            customerName = "Zainab Bello",
            customerPhone = "08090003344",
            itemsSummary = "1x Silk Scarf @ ₦12000",
            amountText = "₦14,000",
            deliveryAddress = onlineAddr,
            deliveryCondition = "Standard Doorstep (Abuja, 1–2 days) (₦2,000)",
            isPickupStation = false,
            paymentProcessLabel = "Paystack Card / Bank / USSD",
            isConfirmedPaid = true
        )

        val replacement = Product(
            id = "prod-sub-99",
            title = "Executive Polo",
            category = "CLOTHES",
            brand = "ODIYA",
            availableSizes = listOf("L"),
            availableColors = listOf(ProductColor("Navy", "#1E3A8A")),
            basePrice = 22_000.0,
            stockQuantity = 10,
            imageUrl = "",
            description = "Premium polo"
        )

        // 1. Instant Online Payment order must REJECT substitution
        var onlineSubOk = true
        var onlineSubMsg = ""
        viewModel.substituteOrModifyOrderWithinOneHour(
            orderId = onlineOrderId,
            substituteProduct = replacement
        ) { ok, msg ->
            onlineSubOk = ok
            onlineSubMsg = msg
        }
        assertFalse("Instant online payment order must NOT allow substitution", onlineSubOk)
        assertTrue(onlineSubMsg.contains("Payment on Arrival", ignoreCase = true))

        // 2. Pay-on-Arrival order must ALLOW substitution within 1 hour & OVERRIDE initial receipt notification
        var poaSubOk = false
        viewModel.substituteOrModifyOrderWithinOneHour(
            orderId = poaOrderId,
            substituteProduct = replacement,
            note = "Size L please"
        ) { ok, _ -> poaSubOk = ok }
        repeat(10) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(40)
        }
        assertTrue("PoA order must allow substitution within 1 hour", poaSubOk)
        val updatedPoaOrder = viewModel.allOrders.value.first { it.orderId == poaOrderId }
        assertTrue(updatedPoaOrder.itemsSummary.contains("Executive Polo"))
        assertEquals(25_000.0, updatedPoaOrder.totalAmount, 0.01) // ₦22,000 + ₦3,000 delivery fee

        val poaNotices = com.example.util.ShopNotificationHelper.customerNotifications.value.filter {
            it.referenceId == poaOrderId && it.category == "ORDER"
        }
        assertEquals("Initial order receipt notification must be overridden (no duplicate)", 1, poaNotices.size)
        assertEquals("UPDATED ORDER SUBSTITUTED SUBMISSION RECEIVED, AWAITING DOORSTEP PAYMENT: $poaOrderId", poaNotices.first().title)
        assertTrue(poaNotices.first().body.contains("Executive Polo"))
        assertTrue(poaNotices.first().body.contains("₦25,000"))

        // 3. Instant Online Payment order MUST ALLOW cancel within 1 hour & OVERRIDE initial receipt notification
        var onlineCancelOk = false
        viewModel.cancelCustomerOrder(onlineOrderId, "Changed my mind") { ok, _ -> onlineCancelOk = ok }
        repeat(12) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(40)
        }
        assertTrue("Instant online payment order must allow cancel within 1 hour", onlineCancelOk)
        val onlineOrderNotices = com.example.util.ShopNotificationHelper.customerNotifications.value.filter {
            it.referenceId == onlineOrderId && it.category == "ORDER"
        }
        assertEquals("Initial online order receipt notification must be overridden by cancel receipt", 1, onlineOrderNotices.size)
        assertEquals("Cancelled Order Receipt: $onlineOrderId", onlineOrderNotices.first().title)
        assertTrue(onlineOrderNotices.first().body.contains("Changed my mind"))
    }

    @Test
    fun oneHourWindow_payOnArrivalOrder_enablesSubstituteChangeAndCancelButtons() {
        val now = System.currentTimeMillis()
        val poaOrder = Order(
            orderId = "ORD-POA-UI-1",
            customerId = "cust-poa-ui",
            customerName = "Ngozi",
            customerEmail = "ngozi@example.com",
            customerPhone = "08011112222",
            deliveryAddress = "5 Admiralty Way, Lagos",
            itemsSummary = "1x Handbag",
            totalAmount = 30_000.0,
            paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
            paymentAccount = "Generate Doorstep 1-Time Account",
            paymentReference = "POA-UI-1",
            senderName = "Ngozi",
            status = OrderStatus.PENDING_VERIFICATION,
            createdAt = now - 5 * 60_000L,
            cashlessPaymentMode = com.example.data.model.CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT
        )
        assertTrue(MainViewModel.canSubstituteOrderWithinOneHour(poaOrder, now))
        composeRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                OrderOneHourActionWindowCard(
                    order = poaOrder,
                    catalogProducts = emptyList(),
                    onSubstituteOrder = { _, _ -> },
                    onEditOrderDetails = { _, _ -> },
                    onCancelOrder = { _ -> }
                )
            }
        }
        composeRule.onNodeWithTag("order_substitute_button_ORD-POA-UI-1").assertIsEnabled()
        composeRule.onNodeWithTag("order_change_details_button_ORD-POA-UI-1").assertIsEnabled()
        composeRule.onNodeWithTag("order_one_hour_cancel_button_ORD-POA-UI-1").assertIsEnabled()
    }

    @Test
    fun multiProductSubstitution_overridesInitialPriceUpdatesPaystackBatchAndAllNotifications() = runBlocking {
        com.example.util.ShopNotificationHelper.clearCustomerNotifications(app)
        val dao = DeprosDatabase.getDatabase(app).dao()
        val now = System.currentTimeMillis()
        val oid = "ORD-MULTI-SUB-9"
        val addr = "10 Okpara Avenue, Enugu [Delivery: Pickup Station Standard (Enugu, 2–3 days) (₦3,000)]"

        dao.insertOrder(
            com.example.data.local.OrderEntity(
                orderId = oid,
                customerId = "cust-ms",
                customerName = "Ebele Okoro",
                customerEmail = "ebele@example.com",
                customerPhone = "08034445566",
                deliveryAddress = addr,
                itemsSummary = "1x Old Cap @ ₦17,000",
                totalAmount = 20_000.0,
                profit = 3_000.0,
                paymentMethod = PaymentMethod.CASH_ON_DELIVERY.name,
                paymentAccount = "Wema Bank: 0123456789 (Old Amount)",
                paymentReference = "OLD-REF-20K",
                senderName = "Ebele Okoro",
                status = OrderStatus.PENDING_VERIFICATION.name,
                createdAt = now - 4 * 60_000L,
                verificationNote = "Awaiting pickup payment"
            )
        )
        repeat(10) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(35)
        }
        val parentOrder = viewModel.allOrders.value.first { it.orderId == oid }
        val stn = com.example.util.DeliveryZoneHelper.defaultPickupStations.first { it.id == "stn_enugu_ind" }
        val batch = viewModel.createOrSplitOrderPickupBatch(parentOrder, 1, "1x Old Cap", 20_000.0, stn)

        val polo = Product(
            id = "p-polo-1",
            title = "Royal Polo",
            category = "CLOTHES",
            brand = "ODIYA",
            availableSizes = listOf("M", "L"),
            availableColors = listOf(ProductColor("Navy", "#1E3A8A")),
            basePrice = 15_000.0,
            costPrice = 10_000.0,
            stockQuantity = 10,
            imageUrl = "",
            description = "Breathable cotton polo"
        )
        val belt = Product(
            id = "p-belt-2",
            title = "Italian Belt",
            category = "ACCESSORIES",
            brand = "LUXE",
            availableSizes = listOf("Standard"),
            availableColors = listOf(ProductColor("Black", "#111827")),
            basePrice = 8_000.0,
            costPrice = 5_000.0,
            stockQuantity = 6,
            imageUrl = "",
            description = "Genuine leather belt"
        )
        val subItems = listOf(
            com.example.data.model.SubstitutedOrderItem(product = polo, quantity = 2, selectedSize = "L", unitPrice = 15_000.0),
            com.example.data.model.SubstitutedOrderItem(product = belt, quantity = 1, unitPrice = 8_000.0)
        )

        var ok = false
        var msg = ""
        viewModel.substituteOrModifyOrderWithinOneHour(
            orderId = oid,
            substituteItems = subItems,
            note = "Call on arrival"
        ) { success, resultMsg ->
            ok = success
            msg = resultMsg
        }
        repeat(12) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(40)
        }
        assertTrue("Multi-product substitution should succeed: $msg", ok)

        // Updated payable amount = (2 * 15,000) + 8,000 + 3,000 preserved delivery = 41,000
        val updatedOrd = viewModel.allOrders.value.first { it.orderId == oid }
        assertEquals(41_000.0, updatedOrd.totalAmount, 0.01)
        assertTrue(updatedOrd.itemsSummary.contains("2x Royal Polo"))
        assertTrue(updatedOrd.itemsSummary.contains("1x Italian Belt"))
        assertTrue("Paystack reference must refresh after price override", updatedOrd.paymentReference != "OLD-REF-20K")
        assertTrue("Payment account note must reflect updated payable", updatedOrd.paymentAccount.contains("₦41,000"))

        // Linked pickup batch must also reflect the updated payable amount and clear stale Paystack account
        val updatedBatch = viewModel.orderPickupBatches.value.first { it.batchOrderId == batch.batchOrderId }
        assertEquals(41_000.0, updatedBatch.amountNaira, 0.01)
        assertEquals("", updatedBatch.paystackOneTimeAccountNumber)

        // Overridden order receipt notification must reflect updated payable ₦41,000
        val receipt = com.example.util.ShopNotificationHelper.customerNotifications.value.firstOrNull {
            it.referenceId == oid && it.dedupKey == "order_receipt_override_$oid"
        }
        assertTrue("Overridden order receipt notification must exist", receipt != null)
        assertTrue(receipt!!.body.contains("₦41,000"))
        assertTrue(receipt.body.contains("Royal Polo"))
        assertTrue(receipt.body.contains("Italian Belt"))
        assertTrue(receipt.body.contains("overridden", ignoreCase = true))

        // Paystack exact-kobo webhook must REJECT the old ₦20,000 amount!
        var oldAmtAccepted = true
        viewModel.confirmPaystackWebhookSettlement(
            orderId = oid,
            reference = updatedOrd.paymentReference,
            paidAmountNaira = 20_000.0
        ) { settled, _, _ -> oldAmtAccepted = settled }
        repeat(8) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(30)
        }
        assertFalse("Paystack webhook must reject old ₦20,000 amount after price override", oldAmtAccepted)
    }

    @Test
    fun storefrontSubstitutionDialog_browsesFiltersSelectsMultipleProductsAndShowsLivePayableAmount() {
        val now = System.currentTimeMillis()
        val poaOrder = Order(
            orderId = "ORD-SF-UI-1",
            customerId = "cust-sf",
            customerName = "Bola",
            customerEmail = "bola@example.com",
            customerPhone = "08011223344",
            deliveryAddress = "5 Lekki Phase 1, Lagos [Delivery: Express Doorstep (₦2,000)]",
            itemsSummary = "1x Old Tee",
            totalAmount = 12_000.0,
            paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
            paymentAccount = "Generate Doorstep 1-Time Account",
            paymentReference = "SF-1",
            senderName = "Bola",
            status = OrderStatus.PENDING_VERIFICATION,
            createdAt = now - 3 * 60_000L,
            cashlessPaymentMode = com.example.data.model.CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT
        )
        val prodA = Product(
            id = "sf_prod_a",
            title = "Ankara Blazer",
            category = "CLOTHES",
            brand = "ODIYA",
            availableSizes = listOf("M", "L"),
            availableColors = listOf(ProductColor("Gold", "#D4AF37")),
            basePrice = 18_000.0,
            stockQuantity = 5,
            imageUrl = "",
            description = "Tailored blazer"
        )
        val prodB = Product(
            id = "sf_prod_b",
            title = "Leather Tote",
            category = "BAGS",
            brand = "LUXE",
            availableSizes = listOf("Standard"),
            availableColors = listOf(ProductColor("Brown", "#6B4226")),
            basePrice = 14_000.0,
            stockQuantity = 4,
            imageUrl = "",
            description = "Everyday leather tote"
        )
        var capturedItems: List<com.example.data.model.SubstitutedOrderItem> = emptyList()

        composeRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                OrderOneHourActionWindowCard(
                    order = poaOrder,
                    catalogProducts = listOf(prodA, prodB),
                    onSubstituteOrder = { _, _ -> },
                    onSubstituteOrderItems = { items, _ -> capturedItems = items },
                    onEditOrderDetails = { _, _ -> },
                    onCancelOrder = { _ -> }
                )
            }
        }

        // Open full-access storefront substitution sheet without leaving page
        composeRule.onNodeWithTag("order_substitute_button_ORD-SF-UI-1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("storefront_substitution_dialog_ORD-SF-UI-1").assertExists()

        // Select both products and increment prodA qty to 2 -> (2*18k + 14k) + 2k delivery = ₦52,000
        composeRule.onNodeWithTag("storefront_sub_add_sf_prod_a").performClick()
        composeRule.onNodeWithTag("storefront_sub_inc_sf_prod_a").performClick()
        composeRule.onNodeWithTag("storefront_sub_add_sf_prod_b").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("storefront_sub_new_payable_amount")
            .assertExists()
            .assertTextContains("₦52,000", substring = true)
        composeRule.onNodeWithTag("storefront_sub_confirm_button")
            .assertTextContains("₦52,000", substring = true)

        composeRule.onNodeWithTag("storefront_sub_confirm_button").performClick()
        composeRule.waitForIdle()
        assertEquals(2, capturedItems.size)
        assertEquals(50_000.0, capturedItems.sumOf { it.lineTotal }, 0.01)
    }

    @Test
    fun checkoutPaymentGroups_strictlyIsolatePayNowOnlineAndPaymentOnArrival_viceVersa() = runBlocking {
        // 1. Model-level eligibility & restriction checks
        assertEquals(
            listOf(
                com.example.data.model.CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT,
                com.example.data.model.CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK
            ),
            com.example.data.model.CashlessPaymentMode.eligibleModesFor(
                com.example.data.model.CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL
            )
        )
        assertEquals(
            listOf(
                com.example.data.model.CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT,
                com.example.data.model.CashlessPaymentMode.ONLINE_CARD_USSD
            ),
            com.example.data.model.CashlessPaymentMode.eligibleModesFor(
                com.example.data.model.CheckoutPaymentGroup.PAY_NOW_ONLINE
            )
        )
        // Payment on Arrival restricts ALL online options
        assertTrue(com.example.data.model.CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT.isAllowedForGroup(com.example.data.model.CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL))
        assertTrue(com.example.data.model.CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK.isAllowedForGroup(com.example.data.model.CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL))
        assertFalse(com.example.data.model.CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT.isAllowedForGroup(com.example.data.model.CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL))
        assertFalse(com.example.data.model.CashlessPaymentMode.ONLINE_CARD_USSD.isAllowedForGroup(com.example.data.model.CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL))
        assertFalse(com.example.data.model.CashlessPaymentMode.SAVED_CARD.isAllowedForGroup(com.example.data.model.CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL))
        assertFalse(com.example.data.model.CashlessPaymentMode.WALLET.isAllowedForGroup(com.example.data.model.CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL))
        // Pay Now Online restricts ALL doorstep/arrival options
        assertTrue(com.example.data.model.CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT.isAllowedForGroup(com.example.data.model.CheckoutPaymentGroup.PAY_NOW_ONLINE))
        assertTrue(com.example.data.model.CashlessPaymentMode.ONLINE_CARD_USSD.isAllowedForGroup(com.example.data.model.CheckoutPaymentGroup.PAY_NOW_ONLINE))
        assertFalse(com.example.data.model.CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT.isAllowedForGroup(com.example.data.model.CheckoutPaymentGroup.PAY_NOW_ONLINE))
        assertFalse(com.example.data.model.CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK.isAllowedForGroup(com.example.data.model.CheckoutPaymentGroup.PAY_NOW_ONLINE))

        // 2. ViewModel rejects cross-group submission in both directions
        var onlineUnderArrivalOk = true
        var onlineUnderArrivalMsg = ""
        viewModel.startCashlessPaystackOrder(
            customerName = "Ada",
            customerEmail = "ada@example.com",
            customerPhone = "08012345678",
            deliveryAddress = "10 Allen Ave, Ikeja, Lagos",
            deliveryZoneLabel = "Lagos Mainland",
            cashlessMode = com.example.data.model.CashlessPaymentMode.ONLINE_CARD_USSD,
            deliveryConditionTitle = "Standard Doorstep",
            deliveryFeeAmount = 2000.0,
            expectedPaymentGroup = com.example.data.model.CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL
        ) { ok, _, _, msg ->
            onlineUnderArrivalOk = ok
            onlineUnderArrivalMsg = msg
        }
        repeat(6) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(25)
        }
        assertFalse("Online Card/USSD must be blocked under Payment on Arrival", onlineUnderArrivalOk)
        assertTrue(onlineUnderArrivalMsg.contains("restricted", ignoreCase = true))

        var doorstepUnderOnlineOk = true
        var doorstepUnderOnlineMsg = ""
        viewModel.startCashlessPaystackOrder(
            customerName = "Ada",
            customerEmail = "ada@example.com",
            customerPhone = "08012345678",
            deliveryAddress = "10 Allen Ave, Ikeja, Lagos",
            deliveryZoneLabel = "Lagos Mainland",
            cashlessMode = com.example.data.model.CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK,
            deliveryConditionTitle = "Standard Doorstep",
            deliveryFeeAmount = 2000.0,
            expectedPaymentGroup = com.example.data.model.CheckoutPaymentGroup.PAY_NOW_ONLINE
        ) { ok, _, _, msg ->
            doorstepUnderOnlineOk = ok
            doorstepUnderOnlineMsg = msg
        }
        repeat(6) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(25)
        }
        assertFalse("Doorstep QR/Link must be blocked under Pay Now Online", doorstepUnderOnlineOk)
        assertTrue(doorstepUnderOnlineMsg.contains("restricted", ignoreCase = true))

        var generateDoorstepWithOnlineOk = true
        viewModel.generateDoorstepPaystackPayment(
            orderId = "ORD-NONEXIST",
            doorstepMode = com.example.data.model.CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT
        ) { ok, _, _ -> generateDoorstepWithOnlineOk = ok }
        assertFalse("generateDoorstepPaystackPayment must reject online modes", generateDoorstepWithOnlineOk)
    }

    @Test
    fun payOnArrival_coversLagosMainlandAndSouthWestExpress() {
        val mainlandZone = com.example.util.DeliveryZoneHelper.zones.first { it.id == "zone_lagos_mainland" }
        val southWestZone = com.example.util.DeliveryZoneHelper.zones.first { it.id == "zone_southwest" }
        val intlZone = com.example.util.DeliveryZoneHelper.zones.first { it.id == "zone_intl" }

        assertTrue("Lagos Mainland must be covered for Pay on Arrival", mainlandZone.isPayOnArrivalCovered)
        assertTrue("South-West Express must be covered for Pay on Arrival", southWestZone.isPayOnArrivalCovered)
        assertFalse("International zone must NOT be covered for Pay on Arrival", intlZone.isPayOnArrivalCovered)

        val defaultCsv = com.example.data.model.PayOnArrivalEligibilityConfig.DEFAULT_ELIGIBLE_ZONES_CSV
        assertTrue(defaultCsv.contains("Lagos Mainland", ignoreCase = true))
        assertTrue(defaultCsv.contains("South-West Express", ignoreCase = true))

        val (mainlandPoaOk, _) = viewModel.checkPayOnArrivalEligibility(25_000.0, mainlandZone.zoneName)
        val (southWestPoaOk, _) = viewModel.checkPayOnArrivalEligibility(25_000.0, southWestZone.zoneName)
        assertTrue("Lagos Mainland Same-Day must pass PoA check", mainlandPoaOk)
        assertTrue("South-West Express must pass PoA check", southWestPoaOk)
        assertTrue("Lagos Mainland must allow Doorstep Delivery", viewModel.isDoorstepDeliveryEligibleForZone(mainlandZone.zoneName))
        assertTrue("South-West Express must allow Doorstep Delivery", viewModel.isDoorstepDeliveryEligibleForZone(southWestZone.zoneName))
        assertFalse("International zone must NOT allow Doorstep Delivery", viewModel.isDoorstepDeliveryEligibleForZone(intlZone.zoneName))
    }

    @Test
    fun nonPayOnArrivalZone_blocksDoorstepDelivery_allowsPickupExpressAndVip() = runBlocking {
        // 1. Model-level delivery option filter
        assertFalse(
            "Doorstep Delivery must be blocked when zone is not covered for Pay on Arrival",
            com.example.data.model.PayOnArrivalEligibilityConfig.isDeliveryOptionAllowedForZone("cond_doorstep", false)
        )
        assertTrue(
            "Pickup Station must remain eligible for non-PoA zones",
            com.example.data.model.PayOnArrivalEligibilityConfig.isDeliveryOptionAllowedForZone("cond_pickup", false)
        )
        assertTrue(
            "Express Same-Day must remain eligible for non-PoA zones",
            com.example.data.model.PayOnArrivalEligibilityConfig.isDeliveryOptionAllowedForZone("cond_express", false)
        )
        assertTrue(
            "VIP Special Package must remain eligible for non-PoA zones",
            com.example.data.model.PayOnArrivalEligibilityConfig.isDeliveryOptionAllowedForZone("cond_vip", false)
        )

        // 2. Disable a domestic zone for Pay on Arrival and confirm Doorstep is blocked too
        val targetZone = viewModel.deliveryZones.value.first { it.id == "zone_north" }
        val originalCoverage = targetZone.isPayOnArrivalCovered
        viewModel.toggleDeliveryZonePayOnArrivalCoverage(targetZone.id, false)
        try {
            assertFalse(
                "Disabling PoA coverage must disable Doorstep Delivery for that zone",
                viewModel.isDoorstepDeliveryEligibleForZone(targetZone.zoneName)
            )
            // Also verify Doorstep submission is rejected in ViewModel even under Pay Now Online
            viewModel.addToCart(
                product = Product(
                    id = "prod-doorstep-guard-1",
                    title = "Leather Tote",
                    category = "BAGS",
                    brand = "ODIYA",
                    availableSizes = listOf("One Size"),
                    availableColors = listOf(ProductColor("Tan", "#D97706")),
                    basePrice = 15_000.0,
                    stockQuantity = 5,
                    imageUrl = "",
                    description = "Tote bag"
                ),
                quantity = 1
            )
            var doorstepOrderOk = true
            var doorstepOrderMsg = ""
            viewModel.startCashlessPaystackOrder(
                customerName = "Bola",
                customerEmail = "bola@example.com",
                customerPhone = "08022223333",
                deliveryAddress = "14 Ahmadu Bello Way, Kaduna",
                deliveryZoneLabel = targetZone.zoneName,
                cashlessMode = com.example.data.model.CashlessPaymentMode.ONLINE_CARD_USSD,
                deliveryConditionTitle = "Standard Doorstep",
                deliveryFeeAmount = 2500.0,
                expectedPaymentGroup = com.example.data.model.CheckoutPaymentGroup.PAY_NOW_ONLINE
            ) { ok, _, _, msg ->
                doorstepOrderOk = ok
                doorstepOrderMsg = msg
            }
            repeat(6) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                delay(25)
            }
            assertFalse("Doorstep Delivery order must be rejected for non-PoA zone", doorstepOrderOk)
            assertTrue(
                "Rejection message should mention Doorstep Delivery & eligible alternatives: $doorstepOrderMsg",
                doorstepOrderMsg.contains("Doorstep", ignoreCase = true) &&
                    doorstepOrderMsg.contains("Pickup Station", ignoreCase = true)
            )
        } finally {
            viewModel.toggleDeliveryZonePayOnArrivalCoverage(targetZone.id, originalCoverage)
        }
    }
}
