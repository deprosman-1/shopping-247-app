package com.example

import android.app.Application
import android.os.Looper
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.CreditVerificationStatus
import com.example.data.model.EscrowStatus
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.ProductColor
import com.example.data.model.ReturnRefundStatus
import com.example.data.model.WalletTransactionType
import com.example.data.remote.PaystackAuthorizationToken
import com.example.data.remote.SupabaseSyncService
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
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class JumiaPayEscrowWalletAndReceiptFlowTest {

    private lateinit var app: Application
    private lateinit var viewModel: MainViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("depros_admin_settings", android.content.Context.MODE_PRIVATE)
            .edit().clear().commit()
        val cm = app.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
        val activeNet = cm?.activeNetwork
        if (cm != null && activeNet != null) {
            val caps = org.robolectric.shadows.ShadowNetworkCapabilities.newInstance()
            Shadows.shadowOf(caps).addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
            Shadows.shadowOf(cm).setNetworkCapabilities(activeNet, caps)
        }
        ShopNotificationHelper.refreshCustomerNotifications(app)
        viewModel = MainViewModel(app)
        pumpLooper()
    }

    @After
    fun tearDown() {
        try {
            viewModel.viewModelScope.cancel()
        } catch (_: Exception) {
        }
        com.example.data.local.DeprosDatabase.resetInstanceForTests(app)
    }

    private fun pumpLooper(cycles: Int = 12) = runBlocking {
        repeat(cycles) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(45)
        }
    }

    private suspend fun seedTestProduct(id: String = "prod-escrow-1", price: Double = 25000.0): Product {
        val product = Product(
            id = id,
            title = "ODIYA Royal Sneakers",
            category = "Shoes",
            brand = "ODIYA",
            availableBrands = listOf("ODIYA"),
            availableSizes = listOf("42"),
            availableColors = listOf(ProductColor("Black", "#111827")),
            basePrice = price,
            stockQuantity = 25,
            imageUrl = "",
            description = "Escrow verification test item"
        )
        viewModel.repository.saveProduct(product)
        return product
    }

    @Test
    fun cartAndCheckoutSnapshot_surviveRecreationAndSubmitOrderWithReceiptAtomically() = runBlocking {
        val prod = seedTestProduct("prod-opay-persist", 18000.0)
        viewModel.addToCart(prod, "ODIYA", "42", ProductColor("Black", "#111827"))
        viewModel.saveCustomerDeliveryInfo("Tunde Bakare", "08031112233", "12 Marina Road, Lagos")
        viewModel.updateCheckoutSnapshot {
            it.copy(
                paymentMethodName = PaymentMethod.OPAY.name,
                senderName = "Tunde Bakare",
                paymentReference = "OPAY-TEST-9911",
                receiptUri = "content://media/external/images/opay_receipt.jpg"
            )
        }
        pumpLooper()

        assertEquals(1, viewModel.cartItems.value.size)

        // Simulate ViewModel / Activity restart when returning from OPay Share -> ODIYA
        viewModel.viewModelScope.cancel()
        val restoredVm = MainViewModel(app)
        pumpLooper()

        val restoredCart = restoredVm.reloadPersistedCartIfEmpty()
        assertEquals(1, restoredCart.size)
        assertEquals("prod-opay-persist", restoredCart.first().product.id)
        assertEquals(PaymentMethod.OPAY.name, restoredVm.checkoutSnapshot.value.paymentMethodName)

        var submitMsg = ""
        var createdOrder: Order? = null
        restoredVm.submitOrderAndPaymentReceiptAtomically(
            customerName = "Tunde Bakare",
            customerEmail = "tunde@odiya.shop",
            customerPhone = "08031112233",
            deliveryAddress = "12 Marina Road, Lagos",
            paymentMethod = PaymentMethod.OPAY,
            paymentAccountOrTerminal = "9012345678 (ODIYA)",
            paymentReference = "OPAY-TEST-9911",
            senderName = "Tunde Bakare",
            deliveryConditionTitle = "Express Delivery",
            deliveryFeeAmount = 2000.0,
            receiptImageUrl = "content://media/external/images/opay_receipt.jpg"
        ) { _, order, msg ->
            createdOrder = order
            submitMsg = msg
        }
        pumpLooper(20)

        assertNotNull("Order must be created with cart items intact", createdOrder)
        assertTrue(createdOrder!!.itemsSummary.contains("ODIYA Royal Sneakers"))
        assertEquals(20000.0, createdOrder!!.totalAmount, 0.01)
        assertFalse(submitMsg.contains("empty", ignoreCase = true))

        // Uncredited order must NOT emit ORDER & PAYMENT CONFIRMED
        assertFalse(createdOrder!!.isCreditAlertConfirmed)
        assertEquals(CreditVerificationStatus.PENDING_CREDIT, createdOrder!!.creditVerificationStatus)
        val notificationsBeforeCredit = ShopNotificationHelper.customerNotifications.value
        assertFalse(notificationsBeforeCredit.any { it.title.contains("ORDER & PAYMENT CONFIRMED") })

        // Verify Case 1: if Paystack/Portal created pendingOrderId & cleared cart, attaching receipt later still succeeds
        restoredVm.updateCheckoutSnapshot { it.copy(pendingOrderId = createdOrder!!.orderId) }
        var case1Order: Order? = null
        restoredVm.submitOrderAndPaymentReceiptAtomically(
            customerName = "Tunde Bakare",
            customerEmail = "tunde@odiya.shop",
            customerPhone = "08031112233",
            deliveryAddress = "12 Marina Road, Lagos",
            paymentMethod = PaymentMethod.PAYSTACK,
            paymentAccountOrTerminal = "Paystack Gateway",
            paymentReference = "PSK-TEST-9911",
            senderName = "Tunde Bakare",
            deliveryConditionTitle = "Express Delivery",
            deliveryFeeAmount = 2000.0,
            receiptImageUrl = "content://media/external/images/paystack_receipt.pdf"
        ) { _, ord, _ ->
            case1Order = ord
        }
        pumpLooper(16)
        assertNotNull(case1Order)
        assertEquals(createdOrder!!.orderId, case1Order!!.orderId)
        assertEquals("content://media/external/images/paystack_receipt.pdf", case1Order!!.receiptImageUrl)

        restoredVm.viewModelScope.cancel()
    }

    @Test
    fun creditVerification_neverFakesConfirmation_andLocksEscrowOnlyWhenCredited() = runBlocking {
        val prod = seedTestProduct("prod-verify-gate", 30000.0)
        viewModel.addToCart(prod, "ODIYA", "42", ProductColor("Black", "#111827"))
        pumpLooper()

        var pendingOrder: Order? = null
        viewModel.submitOrderAndPaymentReceiptAtomically(
            customerName = "Chinedu Okafor",
            customerEmail = "chinedu@odiya.shop",
            customerPhone = "08090001122",
            deliveryAddress = "Wuse II, Abuja",
            paymentMethod = PaymentMethod.MONIEPOINT,
            paymentAccountOrTerminal = "5001122334 (ODIYA)",
            paymentReference = "MNP-REF-7722",
            senderName = "Chinedu Okafor",
            deliveryConditionTitle = "Interstate Air",
            deliveryFeeAmount = 3000.0,
            receiptImageUrl = "content://media/external/images/mnp.jpg"
        ) { _, ord, _ -> pendingOrder = ord }
        pumpLooper(16)

        assertNotNull(pendingOrder)
        val oid = pendingOrder!!.orderId
        assertFalse(pendingOrder!!.isCreditAlertConfirmed)
        assertEquals(EscrowStatus.NONE, pendingOrder!!.escrowStatus)

        // Retrying while account is not credited must NOT confirm payment
        var retryResult = true
        viewModel.retryFailedOrderCreditCheck(oid) { ok, _ -> retryResult = ok }
        pumpLooper(16)
        assertFalse(retryResult)
        assertFalse(ShopNotificationHelper.customerNotifications.value.any { it.title.contains("ORDER & PAYMENT CONFIRMED ($oid)") })

        // Now Paystack/Supabase confirms ODIYA account credit
        viewModel.recordOrderCreditAlertReceived(oid, "Paystack & Supabase Webhook Confirmed")
        pumpLooper(16)

        val creditedOrder = viewModel.allOrders.value.first { it.orderId == oid }
        assertTrue(creditedOrder.isCreditAlertConfirmed)
        assertEquals(CreditVerificationStatus.CONFIRMED_CREDITED, creditedOrder.creditVerificationStatus)
        assertEquals(EscrowStatus.HELD, creditedOrder.escrowStatus)
        assertTrue(viewModel.escrowLedger.value.any { it.orderId == oid && it.status == EscrowStatus.HELD })
        assertEquals(33000.0, viewModel.userWallet.value.lockedEscrowNaira, 0.01)
        assertTrue(ShopNotificationHelper.customerNotifications.value.any { it.title == "ORDER & PAYMENT CONFIRMED ($oid)" })
    }

    @Test
    fun savedTokenizedCards_escrowRelease_walletRefunds_checkoutDebit_andWithdrawal() = runBlocking {
        // 1. Tokenized Card stores only auth token & last4 (no raw card PAN / CVV)
        viewModel.saveTokenizedCardFromVerify(
            token = PaystackAuthorizationToken(
                authorizationCode = "AUTH_88xk99token",
                cardBrand = "visa",
                last4 = "4242",
                expMonth = "09",
                expYear = "2029",
                bankName = "GTBank",
                signature = "SIG_001",
                reusable = true
            ),
            customerName = "Amaka Eze",
            customerPhone = "08022223333",
            customerEmail = "amaka@odiya.shop"
        )
        pumpLooper()

        val cards = viewModel.savedPaymentCards.value
        assertEquals(1, cards.size)
        assertEquals("AUTH_88xk99token", cards.first().authorizationCode)
        assertEquals("4242", cards.first().last4)
        val rawPrefs = app.getSharedPreferences("depros_admin_settings", android.content.Context.MODE_PRIVATE)
            .getString("saved_payment_cards_json", "").orEmpty()
        assertFalse(rawPrefs.contains("cvv", ignoreCase = true))

        // 2. Confirm Delivery & Release Escrow transitions HELD -> RELEASED
        val prod = seedTestProduct("prod-escrow-flow", 15000.0)
        viewModel.addToCart(prod, "ODIYA", "42", ProductColor("Black", "#111827"))
        var escOrderId = ""
        viewModel.placeOrder(
            customerName = "Amaka Eze",
            customerEmail = "amaka@odiya.shop",
            customerPhone = "08022223333",
            deliveryAddress = "Ikeja, Lagos",
            paymentMethod = PaymentMethod.PAYSTACK,
            paymentAccountOrTerminal = "Paystack",
            paymentReference = "PSK-ESC-1001",
            senderName = "Amaka Eze",
            deliveryConditionTitle = "Standard",
            deliveryFeeAmount = 0.0,
            isCreditAlertReceived = true,
            creditVerificationStatus = CreditVerificationStatus.CONFIRMED_CREDITED,
            onSuccess = { escOrderId = it.orderId },
            onFailure = {}
        )
        pumpLooper(16)
        assertEquals(EscrowStatus.HELD, viewModel.allOrders.value.first { it.orderId == escOrderId }.escrowStatus)

        var releasedOk = false
        viewModel.confirmOrderDeliveryAndReleaseEscrow(escOrderId) { ok, _ -> releasedOk = ok }
        pumpLooper(16)
        assertTrue(releasedOk)
        assertEquals(EscrowStatus.RELEASED, viewModel.allOrders.value.first { it.orderId == escOrderId }.escrowStatus)
        assertEquals(0.0, viewModel.userWallet.value.lockedEscrowNaira, 0.01)

        // 3. Cancel prepaid order -> Refund credited to internal ODIYA Wallet
        viewModel.addToCart(prod, "ODIYA", "42", ProductColor("Black", "#111827"))
        var cancelOrderId = ""
        viewModel.placeOrder(
            customerName = "Amaka Eze",
            customerEmail = "amaka@odiya.shop",
            customerPhone = "08022223333",
            deliveryAddress = "Ikeja, Lagos",
            paymentMethod = PaymentMethod.OPAY,
            paymentAccountOrTerminal = "OPay",
            paymentReference = "OPAY-REF-2002",
            senderName = "Amaka Eze",
            deliveryConditionTitle = "Standard",
            deliveryFeeAmount = 0.0,
            isCreditAlertReceived = true,
            creditVerificationStatus = CreditVerificationStatus.CONFIRMED_CREDITED,
            onSuccess = { cancelOrderId = it.orderId },
            onFailure = {}
        )
        pumpLooper(16)
        var cancelledOk = false
        viewModel.cancelCustomerOrder(cancelOrderId, "Ordered wrong size") { ok, _ -> cancelledOk = ok }
        pumpLooper(16)

        assertTrue(cancelledOk)
        assertEquals(15000.0, viewModel.userWallet.value.balanceNaira, 0.01)
        assertEquals(EscrowStatus.REFUNDED, viewModel.allOrders.value.first { it.orderId == cancelOrderId }.escrowStatus)
        assertTrue(viewModel.walletTransactions.value.any { it.orderId == cancelOrderId && it.type == WalletTransactionType.REFUND_CREDIT })

        // 4. Approve return refund on another prepaid order -> Wallet balance increases again
        viewModel.addToCart(prod, "ODIYA", "42", ProductColor("Black", "#111827"))
        var retOrderId = ""
        viewModel.placeOrder(
            customerName = "Amaka Eze",
            customerEmail = "amaka@odiya.shop",
            customerPhone = "08022223333",
            deliveryAddress = "Ikeja, Lagos",
            paymentMethod = PaymentMethod.PALMPAY,
            paymentAccountOrTerminal = "PalmPay",
            paymentReference = "PALM-RET-3003",
            senderName = "Amaka Eze",
            deliveryConditionTitle = "Standard",
            deliveryFeeAmount = 0.0,
            isCreditAlertReceived = true,
            creditVerificationStatus = CreditVerificationStatus.CONFIRMED_CREDITED,
            onSuccess = { retOrderId = it.orderId },
            onFailure = {}
        )
        pumpLooper(16)
        viewModel.confirmOrderDeliveryAndReleaseEscrow(retOrderId)
        pumpLooper(12)
        viewModel.submitReturnRefundRequest(retOrderId, "Wrong color delivered", "Requested exchange") { _, _ -> }
        pumpLooper(12)
        val returnReqId = viewModel.returnRequests.value.first { it.orderId == retOrderId }.id
        viewModel.updateReturnRefundStatus(returnReqId, ReturnRefundStatus.REFUNDED, "Verified & refunded to wallet")
        pumpLooper(16)
        assertEquals(30000.0, viewModel.userWallet.value.balanceNaira, 0.01)

        // 5. Reuse Wallet Balance at Checkout -> Confirms order and debits 15,000
        viewModel.addToCart(prod, "ODIYA", "42", ProductColor("Black", "#111827"))
        var walletOrder: Order? = null
        var walletPayOk = false
        viewModel.submitOrderAndPaymentReceiptAtomically(
            customerName = "Amaka Eze",
            customerEmail = "amaka@odiya.shop",
            customerPhone = "08022223333",
            deliveryAddress = "Ikeja, Lagos",
            paymentMethod = PaymentMethod.WALLET,
            paymentAccountOrTerminal = "ODIYA In-App Wallet",
            paymentReference = "",
            senderName = "Amaka Eze",
            deliveryConditionTitle = "Standard",
            deliveryFeeAmount = 0.0,
            receiptImageUrl = "",
            useWalletBalance = true,
            walletAppliedNaira = 15000.0
        ) { ok, ord, _ ->
            walletPayOk = ok
            walletOrder = ord
        }
        pumpLooper(20)
        assertTrue(walletPayOk)
        assertNotNull(walletOrder)
        assertEquals(PaymentMethod.WALLET, walletOrder!!.paymentMethod)
        assertEquals(15000.0, viewModel.userWallet.value.balanceNaira, 0.01)
        assertTrue(viewModel.walletTransactions.value.any { it.orderId == walletOrder!!.orderId && it.type == WalletTransactionType.ORDER_DEBIT })

        // 6. Bank Withdrawal Request debits remaining wallet balance cleanly
        var withdrawOk = false
        viewModel.requestWalletBankWithdrawal("GTBank", "0123456789", "Amaka Eze", 5000.0) { ok, _ -> withdrawOk = ok }
        pumpLooper(16)
        assertTrue(withdrawOk)
        assertEquals(10000.0, viewModel.userWallet.value.balanceNaira, 0.01)
        assertEquals(5000.0, viewModel.userWallet.value.totalWithdrawnNaira, 0.01)
        assertTrue(viewModel.walletTransactions.value.any { it.type == WalletTransactionType.WITHDRAWAL_REQUEST && it.amountNaira == 5000.0 })
    }

    @Test
    fun supabaseSchemaAndRpc_includeEscrowWalletSavedCards_andZeroFirebaseFcm() {
        val sql = viewModel.repository.supabaseSync.generateSupabaseSqlSchema()
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS public.saved_payment_cards"))
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS public.escrow_ledger"))
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS public.user_wallets"))
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS public.wallet_transactions"))
        assertTrue(sql.contains("release_escrow_for_order"))
        assertTrue(sql.contains("credit_wallet_refund"))
        assertTrue(sql.contains("debit_wallet_for_order"))
        assertFalse(sql.contains("fcm_token"))
    }

    @Test
    fun adminEscrowLedger_releaseRefundAndTabSelectionWorkCorrectly() = runBlocking {
        viewModel.selectAdminTab(14)
        assertEquals(14, viewModel.adminSelectedTab.value)

        val prod = seedTestProduct("prod-admin-escrow", 20000.0)
        viewModel.addToCart(prod, "ODIYA", "42", ProductColor("Black", "#111827"))
        var relOrderId = ""
        viewModel.placeOrder(
            customerName = "Bola Adesina",
            customerEmail = "bola@odiya.shop",
            customerPhone = "08055556666",
            deliveryAddress = "Lekki, Lagos",
            paymentMethod = PaymentMethod.PAYSTACK,
            paymentAccountOrTerminal = "Paystack",
            paymentReference = "PSK-ADM-REL-1",
            senderName = "Bola Adesina",
            deliveryConditionTitle = "Standard",
            deliveryFeeAmount = 0.0,
            isCreditAlertReceived = true,
            creditVerificationStatus = CreditVerificationStatus.CONFIRMED_CREDITED,
            onSuccess = { relOrderId = it.orderId },
            onFailure = {}
        )
        pumpLooper(16)
        assertEquals(EscrowStatus.HELD, viewModel.escrowLedger.value.first { it.orderId == relOrderId }.status)

        var relOk = false
        viewModel.adminReleaseEscrowForOrder(relOrderId, "Verified by Admin") { ok, _ -> relOk = ok }
        pumpLooper(16)
        assertTrue(relOk)
        assertEquals(EscrowStatus.RELEASED, viewModel.escrowLedger.value.first { it.orderId == relOrderId }.status)
        assertEquals(OrderStatus.DELIVERED, viewModel.allOrders.value.first { it.orderId == relOrderId }.status)

        viewModel.addToCart(prod, "ODIYA", "42", ProductColor("Black", "#111827"))
        var refOrderId = ""
        viewModel.placeOrder(
            customerName = "Bola Adesina",
            customerEmail = "bola@odiya.shop",
            customerPhone = "08055556666",
            deliveryAddress = "Lekki, Lagos",
            paymentMethod = PaymentMethod.PAYSTACK,
            paymentAccountOrTerminal = "Paystack",
            paymentReference = "PSK-ADM-REF-2",
            senderName = "Bola Adesina",
            deliveryConditionTitle = "Standard",
            deliveryFeeAmount = 0.0,
            isCreditAlertReceived = true,
            creditVerificationStatus = CreditVerificationStatus.CONFIRMED_CREDITED,
            onSuccess = { refOrderId = it.orderId },
            onFailure = {}
        )
        pumpLooper(16)
        assertEquals(20000.0, viewModel.userWallet.value.lockedEscrowNaira, 0.01)

        var refOk = false
        viewModel.adminRefundEscrowToWallet(refOrderId, "Dispute resolved in buyer favor") { ok, _ -> refOk = ok }
        pumpLooper(16)
        assertTrue(refOk)
        assertEquals(EscrowStatus.REFUNDED, viewModel.escrowLedger.value.first { it.orderId == refOrderId }.status)
        assertEquals(OrderStatus.CANCELLED, viewModel.allOrders.value.first { it.orderId == refOrderId }.status)
        assertEquals(20000.0, viewModel.userWallet.value.balanceNaira, 0.01)
        assertEquals(0.0, viewModel.userWallet.value.lockedEscrowNaira, 0.01)
    }

    @Test
    fun escrowAutoRelease_reducesWindowTo24Hours_staysHeldOnDeliveredAndAutoReleasesAfterOneDay() = runBlocking {
        val prod = seedTestProduct("prod-24h-escrow", 24000.0)
        viewModel.addToCart(prod, "ODIYA", "42", ProductColor("Black", "#111827"))

        val beforeOrderMs = System.currentTimeMillis()
        var orderId = ""
        viewModel.placeOrder(
            customerName = "Kemi Lawal",
            customerEmail = "kemi@odiya.shop",
            customerPhone = "08044445555",
            deliveryAddress = "Victoria Island, Lagos",
            paymentMethod = PaymentMethod.PAYSTACK,
            paymentAccountOrTerminal = "Paystack",
            paymentReference = "PSK-24H-9001",
            senderName = "Kemi Lawal",
            deliveryConditionTitle = "Express",
            deliveryFeeAmount = 0.0,
            isCreditAlertReceived = true,
            creditVerificationStatus = CreditVerificationStatus.CONFIRMED_CREDITED,
            onSuccess = { orderId = it.orderId },
            onFailure = {}
        )
        pumpLooper(16)

        val oneDayMs = 24L * 60L * 60L * 1000L
        val twoDaysMs = 2L * oneDayMs
        val placedOrder = viewModel.allOrders.value.first { it.orderId == orderId }
        val ledgerEntry = viewModel.escrowLedger.value.first { it.orderId == orderId }
        assertEquals(EscrowStatus.HELD, placedOrder.escrowStatus)
        assertTrue(
            "Escrow deadline must be within ~24h (not 7 days)",
            placedOrder.escrowReleaseAt in (beforeOrderMs + oneDayMs - 10_000L)..(System.currentTimeMillis() + twoDaysMs)
        )
        assertTrue(ledgerEntry.releaseAfterAt <= System.currentTimeMillis() + oneDayMs + 10_000L)

        // Marking Order DELIVERED by Admin must NOT auto-release Escrow immediately; it stays HELD with 24h cap
        viewModel.updateOrderStatus(orderId, OrderStatus.DELIVERED, "Delivered by courier")
        pumpLooper(16)
        val deliveredOrder = viewModel.allOrders.value.first { it.orderId == orderId }
        val heldAfterDelivered = viewModel.escrowLedger.value.first { it.orderId == orderId }
        assertEquals(OrderStatus.DELIVERED, deliveredOrder.status)
        assertEquals(EscrowStatus.HELD, deliveredOrder.escrowStatus)
        assertEquals(EscrowStatus.HELD, heldAfterDelivered.status)
        assertEquals(24000.0, viewModel.userWallet.value.lockedEscrowNaira, 0.01)

        // At +23 hours (before 24h expires), funds must remain HELD
        viewModel.processExpiredEscrowReleasesLocalAndCloud(nowMillis = heldAfterDelivered.releaseAfterAt - 60_000L)
        pumpLooper(8)
        assertEquals(EscrowStatus.HELD, viewModel.escrowLedger.value.first { it.orderId == orderId }.status)

        // Once 24 hours pass (now >= releaseAfterAt), Escrow automatically releases
        viewModel.processExpiredEscrowReleasesLocalAndCloud(nowMillis = heldAfterDelivered.releaseAfterAt + 1_000L)
        pumpLooper(12)
        val releasedEntry = viewModel.escrowLedger.value.first { it.orderId == orderId }
        assertEquals(EscrowStatus.RELEASED, releasedEntry.status)
        assertEquals(EscrowStatus.RELEASED, viewModel.allOrders.value.first { it.orderId == orderId }.escrowStatus)
        assertTrue(releasedEntry.note.contains("24-hour"))
        assertEquals(0.0, viewModel.userWallet.value.lockedEscrowNaira, 0.01)
    }
}
