package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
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
        composeRule.onNodeWithTag("order_substitute_button_ORD-FRESH-1").assertIsEnabled()
        composeRule.onNodeWithTag("order_change_details_button_ORD-FRESH-1").assertIsEnabled()
        composeRule.onNodeWithTag("order_one_hour_cancel_button_ORD-FRESH-1").assertIsEnabled()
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
}
