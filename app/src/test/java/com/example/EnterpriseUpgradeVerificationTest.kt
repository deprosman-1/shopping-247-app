package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DeprosDatabase
import com.example.data.model.CartItem
import com.example.data.model.CashlessPaymentMode
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PartnerAgreementStatus
import com.example.data.model.PartnerOrganization
import com.example.data.model.Product
import com.example.data.model.ProductColor
import com.example.data.remote.PaystackGatewayService
import com.example.util.DeliveryZoneHelper
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w480dp-h2400dp")
class EnterpriseUpgradeVerificationTest {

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
        } catch (_: Exception) {
        }
        DeprosDatabase.resetInstanceForTests(app)
    }

    private suspend fun pumpLooper(cycles: Int = 10) {
        repeat(cycles) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(40)
        }
    }

    private fun seedSingleUnitProduct(id: String = "prod-lock-unit-1", stock: Int = 1): Product {
        return Product(
            id = id,
            title = "Port Harcourt Heritage Chronograph",
            category = "Watches",
            brand = "Shoppapp",
            description = "Limited single-unit luxury timepiece",
            costPrice = 30_000.0,
            basePrice = 50_000.0,
            stockQuantity = stock,
            imageUrl = "",
            availableBrands = listOf("Shoppapp"),
            availableSizes = listOf("42mm"),
            availableColors = listOf(ProductColor("Gold", "#D4AF37"))
        )
    }

    @Test
    fun guestBrowsing_atomicCartLock_preventsDoubleHold_autoExpires_andTransfersOnSignUp() = runBlocking {
        // 1. Open guest browsing allowed without logged-in account
        assertNull(viewModel.currentCustomer.value)
        val prod = seedSingleUnitProduct(id = "prod-guest-lock-1", stock = 1)

        // Another shopper holds the 1 available unit in their cart -> current shopper sees Reserved in Another Cart
        viewModel.applyExternalCartReservationLock(
            productId = prod.id,
            otherHolderId = "other_session_99",
            quantity = 1,
            ttlMs = 15L * 60_000L
        )
        assertTrue(viewModel.isReservedInAnotherCart(prod))
        assertEquals(0, viewModel.availableStockForCurrentSession(prod))

        var doubleHoldOk = true
        var doubleHoldMsg = ""
        viewModel.addToCart(prod) { ok, msg ->
            doubleHoldOk = ok
            doubleHoldMsg = msg
        }
        assertFalse(doubleHoldOk)
        assertTrue(doubleHoldMsg.contains("Reserved in Another Cart", ignoreCase = true))

        // 2. Auto-expiry sweep releases stock back to catalog after 15 mins
        val expiredRemoved = viewModel.sweepExpiredCartLocks(nowMs = System.currentTimeMillis() + 16L * 60_000L)
        assertEquals(1, expiredRemoved)
        assertFalse(viewModel.isReservedInAnotherCart(prod))
        assertEquals(1, viewModel.availableStockForCurrentSession(prod))

        // 3. Guest adds item & gets a 15-minute reservation lock, then signs up and lock transfers seamlessly
        var guestAddOk = false
        viewModel.addToCart(prod) { ok, _ -> guestAddOk = ok }
        pumpLooper(4)
        assertTrue(guestAddOk)
        assertTrue(viewModel.currentSessionLockExpiresAt(prod.id) > System.currentTimeMillis())

        val riversHub = DeliveryZoneHelper.stationsForState(
            DeliveryZoneHelper.defaultPickupStations,
            "Rivers"
        ).first()

        var signUpOk = false
        viewModel.signUp(
            name = "Amaka Nnadi",
            pass = "Password123!",
            phone = "08031234567",
            address = "18 Peter Odili Road, Trans-Amadi",
            email = "amaka.rivers@shoppapp.ng",
            preferredPickupStation = riversHub,
            state = "Rivers",
            deliveryZoneTier = DeliveryZoneHelper.areaTiers.first(),
            deliveryConditionId = "cond_vip",
            onSuccess = { signUpOk = true },
            onError = { }
        )
        pumpLooper(12)
        assertTrue(signUpOk)
        val custId = viewModel.currentCustomer.value!!.id
        assertTrue(viewModel.cartLocks.value.any {
            it.productId == prod.id && it.reservedBySessionOrUser == custId && it.quantity == 1
        })
    }

    @Test
    fun nigeriaStates_riversPickupStations_zoneTiers_andAdminVipDeliveryConfig_workCleanly() = runBlocking {
        // 36 Nigerian States + FCT (Abuja) == 37 entries
        assertEquals(37, DeliveryZoneHelper.allNigeriaStates.size)
        assertTrue(DeliveryZoneHelper.allNigeriaStates.contains("Rivers"))
        assertTrue(DeliveryZoneHelper.allNigeriaStates.contains("FCT Abuja"))

        // Rivers sample hubs include Rukpokwu / Eliozu Hub and GRA Phase 2 Hub with hours & holiday status
        val riversStations = DeliveryZoneHelper.stationsForState(DeliveryZoneHelper.defaultPickupStations, "Rivers")
        assertTrue(riversStations.any { it.stationName.contains("Rukpokwu", ignoreCase = true) })
        assertTrue(riversStations.any { it.stationName.contains("GRA Phase 2", ignoreCase = true) })
        assertTrue(riversStations.all { it.workingDaysHours.isNotBlank() && it.publicHolidayStatus.isNotBlank() })

        // Admin configures VIP Special Package price & rules
        viewModel.updateVipPackageConfig(
            priceNaira = 12_500.0,
            rules = "Luxury satin hamper box + same-day concierge dispatch to Port Harcourt & Abuja VIP venues."
        )
        pumpLooper(4)

        val vipOpt = viewModel.deliveryOptions.value.first { it.id == "cond_vip" }
        assertEquals(12_500.0, vipOpt.price, 0.01)
        assertTrue(vipOpt.rules.contains("Luxury satin hamper box"))
        assertEquals(12_500.0, viewModel.storeProfile.value.vipPackagePriceNaira, 0.01)
    }

    @Test
    fun deleteMyAccount_enforcesConfirmationOrPassword_andBlocksWhenEscrowOrderActive() = runBlocking {
        val station = DeliveryZoneHelper.stationsForState(DeliveryZoneHelper.defaultPickupStations, "Lagos").first()
        var signedUp = false
        viewModel.signUp(
            name = "Tunde Bakare",
            pass = "MySecretPass#1",
            phone = "08099887766",
            address = "5 Bode Thomas Street, Surulere",
            email = "tunde@shoppapp.ng",
            preferredPickupStation = station,
            state = "Lagos",
            deliveryZoneTier = DeliveryZoneHelper.areaTiers.first(),
            deliveryConditionId = "cond_doorstep",
            onSuccess = { signedUp = true },
            onError = { }
        )
        pumpLooper(12)
        assertTrue(signedUp)

        // Wrong confirmation text & wrong password -> rejected
        var badConfirmOk = true
        var badConfirmMsg = ""
        viewModel.deleteCurrentCustomerAccount(confirmationInput = "NOPE", passwordInput = "wrong") { ok, msg ->
            badConfirmOk = ok
            badConfirmMsg = msg
        }
        assertFalse(badConfirmOk)
        assertTrue(badConfirmMsg.contains("DELETE", ignoreCase = true))

        // Place an order locked in Escrow -> Account deletion MUST be blocked by Escrow Safety Lock
        val prod = seedSingleUnitProduct(id = "prod-del-lock-1", stock = 5)
        viewModel.addToCart(prod)
        pumpLooper(4)
        var orderPlaced: Order? = null
        viewModel.startCashlessPaystackOrder(
            customerName = "Tunde Bakare",
            customerEmail = "tunde@shoppapp.ng",
            customerPhone = "08099887766",
            deliveryAddress = "5 Bode Thomas Street, Surulere, Lagos",
            deliveryZoneLabel = "Lagos",
            cashlessMode = CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT,
            deliveryConditionTitle = "Standard Doorstep Delivery",
            deliveryFeeAmount = 3_000.0
        ) { _, ord, _, _ -> orderPlaced = ord }
        pumpLooper(12)
        assertNotNull(orderPlaced)

        var escrowBlockedOk = true
        var escrowBlockedMsg = ""
        viewModel.deleteCurrentCustomerAccount(confirmationInput = "DELETE") { ok, msg ->
            escrowBlockedOk = ok
            escrowBlockedMsg = msg
        }
        assertFalse(escrowBlockedOk)
        assertTrue(escrowBlockedMsg.contains("Escrow Safety Lock", ignoreCase = true))

        // Release order so no active escrow or transit orders remain -> deletion succeeds
        viewModel.updateOrderStatus(orderPlaced!!.orderId, OrderStatus.DELIVERED, "Delivered")
        pumpLooper(10)
        val delivered = viewModel.allOrders.value.first { it.orderId == orderPlaced!!.orderId }
        viewModel.processExpiredEscrowReleasesLocalAndCloud(nowMillis = delivered.escrowExpiresAtMs + 1_000L)
        pumpLooper(12)

        var deletedOk = false
        viewModel.deleteCurrentCustomerAccount(confirmationInput = "", passwordInput = "MySecretPass#1") { ok, _ ->
            deletedOk = ok
        }
        pumpLooper(12)
        assertTrue(deletedOk)
        assertNull(viewModel.currentCustomer.value)
    }

    @Test
    fun customerEscrowFlowTimestamps_dailySalesAggregates_andMouPercentageSplit_areAccurate() = runBlocking {
        val partner = PartnerOrganization(
            id = "PRT-MOU-20",
            businessName = "Naija Couture Hub",
            ownerName = "Chika",
            ownerPhone = "08055554444",
            businessAddress = "Port Harcourt",
            primaryCategory = "Clothes",
            agreementDate = "2026-12-01",
            stipulatedCommissionPercent = 15.0,
            paystackSubaccountCode = "ACCT_mou_15",
            status = PartnerAgreementStatus.FINALIZED
        )
        val partnerProduct = Product(
            id = "prod-mou-split-1",
            title = "Senator Agbada Royal Set",
            category = "Clothes",
            brand = "Naija Couture",
            description = "Handwoven ceremonial attire",
            costPrice = 60_000.0,
            basePrice = 100_000.0,
            stockQuantity = 10,
            imageUrl = "",
            partnerId = partner.id,
            partnerName = partner.businessName,
            partnerCommissionPercent = 15.0,
            availableBrands = listOf("Naija Couture"),
            availableSizes = listOf("L"),
            availableColors = listOf(ProductColor("Navy", "#1E3A8A"))
        )

        // Preserve MOU percentage split formula (15% Admin commission, 85% Partner share on ₦100,000 + ₦3,000 delivery)
        val splitPlan = PaystackGatewayService().calculatePaystackSplitPlan(
            cartItems = listOf(
                CartItem(
                    product = partnerProduct,
                    selectedBrand = "Naija Couture",
                    selectedSize = "L",
                    selectedColor = ProductColor("Navy", "#1E3A8A"),
                    unitPrice = 100_000.0,
                    quantity = 1
                )
            ),
            partners = listOf(partner),
            deliveryFeeNaira = 3_000.0,
            applyDueHostingFeeOffset = false
        )
        assertEquals(15_000.0, splitPlan.shoppappCommissionNaira, 0.01)
        assertEquals(85_000.0, splitPlan.totalPartnerNetNaira, 0.01)

        // Seed an order and confirm Paystack settlement -> populates Escrow Flow (YYYY-MM-DD HH:MM) & Daily Sales
        viewModel.addToCart(partnerProduct)
        pumpLooper(4)
        var ord: Order? = null
        viewModel.startCashlessPaystackOrder(
            customerName = "Ibrahim Musa",
            customerEmail = "ibrahim@shoppapp.ng",
            customerPhone = "08022223333",
            deliveryAddress = "Wuse II, Abuja",
            deliveryZoneLabel = "FCT Abuja",
            cashlessMode = CashlessPaymentMode.ONLINE_CARD_USSD,
            deliveryConditionTitle = "Standard Doorstep Delivery",
            deliveryFeeAmount = 3_000.0
        ) { _, created, _, _ -> ord = created }
        pumpLooper(12)
        assertNotNull(ord)

        var paidOk = false
        viewModel.confirmStaffPosPaymentAndLockEscrow(
            orderId = ord!!.orderId,
            staffName = "Paystack Gateway",
            channelUsed = "Paystack Card",
            referenceOverride = "PSK-ESC-${ord!!.orderId}"
        ) { ok, _, _ -> paidOk = ok }
        pumpLooper(12)
        assertTrue(paidOk)

        val summaries = viewModel.computeCustomerEscrowSummaries()
        val ibrahimRow = summaries.firstOrNull { it.customerName == "Ibrahim Musa" }
        assertNotNull(ibrahimRow)
        assertTrue(ibrahimRow!!.ongoingEscrowNaira >= 100_000.0)
        assertTrue(ibrahimRow.latestTimestampFormatted.matches(Regex("""\d{4}-\d{2}-\d{2} \d{2}:\d{2}""")))
        assertTrue(ibrahimRow.transactions.isNotEmpty())

        val dailyReport = viewModel.computeDailySalesAggregates(viewModel.formatYmd(System.currentTimeMillis()))
        assertTrue(dailyReport.totalDailySalesAllCustomers >= 100_000.0)
        assertEquals(1, dailyReport.orderCount)
        assertEquals(1, dailyReport.perCustomerSales.size)

        // Confirm Uniform Paystack architecture (all active CashlessPaymentMode entries are Paystack/Wallet only, zero OPay/Moniepoint/PalmPay manual channels)
        assertFalse(CashlessPaymentMode.entries.any { it.name.contains("OPAY") || it.name.contains("MONIEPOINT") || it.name.contains("PALMPAY") })
    }
}
