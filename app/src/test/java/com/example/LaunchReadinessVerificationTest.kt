package com.example

import android.app.Application
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Looper
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DeprosDatabase
import com.example.data.local.ProductEntity
import com.example.data.model.CheckoutPaymentOutcome
import com.example.data.model.CreditVerificationStatus
import com.example.data.model.HostingPeriodUnit
import com.example.data.model.OfflinePreOrderPaymentStatus
import com.example.data.model.Order
import com.example.data.model.PaymentMethod
import com.example.data.model.PreOrderFulfillmentSource
import com.example.data.model.PreOrderStatus
import com.example.util.MerchantAppLauncher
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
class LaunchReadinessVerificationTest {

    private lateinit var app: Application
    private lateinit var viewModel: MainViewModel
    private lateinit var dao: com.example.data.local.DeprosDao

    @Before
    fun setup() = runBlocking {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("smartshop_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        app.getSharedPreferences("depros_admin_settings", Context.MODE_PRIVATE).edit().clear().commit()
        dao = DeprosDatabase.getDatabase(app).dao()
        viewModel = MainViewModel(app)
        pumpLooper()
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

    private suspend fun pumpLooper(cycles: Int = 10) {
        repeat(cycles) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(40)
        }
    }

    private suspend fun pumpUntil(timeoutMs: Long = 5000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!condition() && System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(25)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun adminExclusiveOfflinePreOrder_neverTouchesCart_andSupportsPrivatePartnerSourcing() = runBlocking {
        val ok = viewModel.submitPreOrderRequest(
            productName = "Bespoke Gold Bridal Heels",
            brandName = "Atelier Lagos",
            category = "Shoes",
            preferredSize = "EU 40",
            preferredColor = "Champagne Gold",
            targetBudget = 95000.0,
            description = "Custom hand-beaded heel strap",
            customerNameOverride = "Tolu Ade",
            customerPhoneOverride = "08033334444",
            quantity = 2,
            deliveryAddress = "Plot 8 Admiralty Way, Lekki Phase 1, Lagos"
        )
        assertTrue(ok)
        pumpLooper(6)

        assertTrue("Pre-orders must never be added to standard cart", viewModel.cartItems.value.isEmpty())
        val req = viewModel.preOrderRequests.value.firstOrNull { it.productName == "Bespoke Gold Bridal Heels" }
        assertNotNull(req)
        requireNotNull(req)
        assertEquals(2, req.quantity)
        assertEquals("Plot 8 Admiralty Way, Lekki Phase 1, Lagos", req.deliveryAddress)
        assertEquals("OFFLINE_ONLY", req.paymentChannel)
        assertEquals(PreOrderFulfillmentSource.ADMIN_DIRECT, req.fulfillmentSource)
        assertEquals(OfflinePreOrderPaymentStatus.PENDING_OFFLINE, req.offlinePaymentStatus)

        viewModel.updatePreOrderResponse(
            requestId = req.id,
            adminResponseText = "Sourced privately for central fulfillment — settle offline via Admin Desk.",
            quotedPrice = 92000.0,
            status = PreOrderStatus.CONFIRMED_AVAILABLE,
            fulfillmentSource = PreOrderFulfillmentSource.PARTNER_SOURCED,
            internalSourcedPartnerId = "partner_internal_01",
            internalSourcedPartnerName = "Heritage Leather Hub",
            offlinePaymentStatus = OfflinePreOrderPaymentStatus.PAID_OFFLINE_CONFIRMED,
            adminNotes = "Private partner batch delivered to central warehouse"
        )
        pumpLooper(6)

        val updated = viewModel.preOrderRequests.value.first { it.id == req.id }
        assertEquals(PreOrderFulfillmentSource.PARTNER_SOURCED, updated.fulfillmentSource)
        assertEquals("partner_internal_01", updated.internalSourcedPartnerId)
        assertEquals(OfflinePreOrderPaymentStatus.PAID_OFFLINE_CONFIRMED, updated.offlinePaymentStatus)
        assertEquals("OFFLINE_ONLY", updated.paymentChannel)
    }

    @Test
    fun sensitiveClipboard_marksExtraIsSensitive_andAutoClearsOnPaymentExpiryAndSignOut() = runBlocking {
        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val copiedAmt = MerchantAppLauncher.copyAmountToClipboard(app, "45000")
        assertTrue(copiedAmt)
        val amtClip = cm.primaryClip
        assertNotNull(amtClip)
        val sensitiveKey = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ClipDescription.EXTRA_IS_SENSITIVE
        } else {
            "android.content.extra.IS_SENSITIVE"
        }
        assertTrue(amtClip!!.description.extras?.getBoolean(sensitiveKey, false) == true)

        val copiedAcct = MerchantAppLauncher.copyAccountToClipboard(app, "9012345678", "45000")
        assertTrue(copiedAcct)
        assertEquals("9012345678", cm.primaryClip?.getItemAt(0)?.text?.toString())

        // Clearing on session expiry wipes clipboard immediately
        viewModel.clearPaymentClipboardOnSessionExpiry()
        val afterExpiry = cm.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
        assertTrue("Clipboard should be empty after expiry", afterExpiry.isBlank())

        // Re-copy and verify signOut also clears clipboard
        MerchantAppLauncher.copyAccountToClipboard(app, "9012345678", "45000")
        assertEquals("9012345678", cm.primaryClip?.getItemAt(0)?.text?.toString())
        viewModel.signOut()
        pumpLooper(4)
        val afterSignOut = cm.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
        assertTrue("Clipboard should be empty after signOut", afterSignOut.isBlank())
    }

    @Test
    fun exactAmountEnforcement_declinesUnderAndOverPayments() = runBlocking {
        val (underOk, underMsg) = viewModel.validateExactPayableAmount(expectedNaira = 25000.0, paidNaira = 24500.0)
        assertFalse(underOk)
        assertTrue(underMsg.contains("LESS THAN", ignoreCase = true))

        val (overOk, overMsg) = viewModel.validateExactPayableAmount(expectedNaira = 25000.0, paidNaira = 26000.0)
        assertFalse(overOk)
        assertTrue(overMsg.contains("ABOVE", ignoreCase = true))

        val (exactOk, _) = viewModel.validateExactPayableAmount(expectedNaira = 25000.0, paidNaira = 25000.0)
        assertTrue(exactOk)

        viewModel.markCheckoutPaymentFailedForNetworkOrDecline(
            orderId = "ORD-MISMATCH-01",
            reason = underMsg,
            isNetworkDisruption = false,
            paidNaira = 24500.0,
            expectedNaira = 25000.0,
            reference = "PSK_TEST_MISMATCH",
            channel = "Paystack Virtual Account"
        )
        pumpLooper(4)

        val outcomeState = viewModel.checkoutPaymentOutcomes.value["ORD-MISMATCH-01"]
        assertNotNull(outcomeState)
        assertEquals(CheckoutPaymentOutcome.FAILED_TRANSACTION, outcomeState?.outcome)
        assertTrue(outcomeState?.isAmountMismatch == true)
    }

    @Test
    fun accountDeletion_isBlockedDuringActiveEscrow_andAllowedAfterRelease() = runBlocking {
        var registered = false
        var signUpDone = false
        viewModel.signUp(
            name = "Zainab Musa",
            pass = "Secure123!",
            phone = "08099887766",
            address = "14 Maitama Crescent, Abuja",
            email = "zainab@example.com",
            onSuccess = {
                registered = true
                signUpDone = true
            },
            onError = { signUpDone = true }
        )
        pumpUntil { signUpDone }
        assertTrue(registered)

        val prod = ProductEntity(
            id = "prod-escrow-guard",
            title = "Ankara Tote",
            category = "Bags",
            brand = "LagosCraft",
            availableBrands = "LagosCraft",
            availableSizes = "Standard",
            availableColorsJson = "Blue|#1E40AF",
            basePrice = 18000.0,
            discountPercent = 0,
            stockQuantity = 10,
            imageUrl = "",
            model3dType = "BAG",
            description = "Structured tote",
            rating = 4.9,
            reviewCount = 4,
            sku = "SKU-TOTE-1",
            costPrice = 14000.0,
            expiryMonthsRemaining = 12,
            createdAt = System.currentTimeMillis()
        )
        dao.insertProducts(listOf(prod))
        pumpUntil { viewModel.allProducts.value.any { it.id == "prod-escrow-guard" } }

        val liveProd = viewModel.allProducts.value.first { it.id == "prod-escrow-guard" }
        viewModel.addToCart(liveProd, quantity = 1)
        pumpLooper(4)

        var placedOrder: Order? = null
        var placeDone = false
        var placeErr = ""
        viewModel.placeOrder(
            customerName = "Zainab Musa",
            customerEmail = "zainab@example.com",
            customerPhone = "08099887766",
            deliveryAddress = "14 Maitama Crescent, Abuja",
            paymentMethod = PaymentMethod.PAYSTACK,
            paymentAccountOrTerminal = "9900112233",
            paymentReference = "PSK-GUARD-1",
            senderName = "Zainab Musa",
            deliveryConditionTitle = "Standard Doorstep",
            deliveryFeeAmount = 2000.0,
            isCreditAlertReceived = true,
            creditVerificationStatus = CreditVerificationStatus.CONFIRMED_CREDITED,
            onSuccess = {
                placedOrder = it
                placeDone = true
            },
            onFailure = {
                placeErr = it
                placeDone = true
            }
        )
        pumpUntil { placeDone && viewModel.allOrders.value.any { it.orderId == placedOrder?.orderId } }
        assertNotNull("Order placement failed: $placeErr", placedOrder)

        val blockers = viewModel.getBlockingAccountDeletionOrders()
        assertTrue("Active escrow order must block deletion", blockers.any { it.orderId == placedOrder!!.orderId })

        var deleteAttemptOk = true
        var deleteAttemptMsg = ""
        var deleteAttemptDone = false
        viewModel.deleteCurrentCustomerAccount { ok, msg ->
            deleteAttemptOk = ok
            deleteAttemptMsg = msg
            deleteAttemptDone = true
        }
        pumpUntil { deleteAttemptDone }
        assertFalse(deleteAttemptOk)
        assertTrue(deleteAttemptMsg.contains("blocked", ignoreCase = true))
        assertNotNull(viewModel.currentCustomer.value)

        // Release escrow and verify deletion succeeds
        var releasedOk = false
        var releaseDone = false
        var releaseMsg = ""
        viewModel.adminReleaseEscrowForOrder(placedOrder!!.orderId) { ok, msg ->
            releasedOk = ok
            releaseMsg = msg
            releaseDone = true
        }
        pumpUntil { releaseDone }
        assertTrue("Release failed: $releaseMsg", releasedOk)

        var deletedOk = false
        var deletedDone = false
        var deletedMsg = ""
        viewModel.deleteCurrentCustomerAccount { ok, msg ->
            deletedOk = ok
            deletedMsg = msg
            deletedDone = true
        }
        pumpUntil { deletedDone }
        assertTrue("Deletion failed (done=$deletedDone): $deletedMsg", deletedOk)
        assertEquals(null, viewModel.currentCustomer.value)
    }

    @Test
    fun partnerMouAgreement_strictlyGatesOfferFlags_andPreservesSku() = runBlocking {
        var partnerId = ""
        viewModel.submitPartnerAgreementApplication(
            businessName = "Ibadan Looms",
            ownerName = "Seyi Ogunleye",
            ownerPhone = "08022446688",
            businessAddress = "Bodija Market, Ibadan",
            primaryCategory = "Clothes",
            opayAccountNumber = "8022446688",
            opayAccountName = "Ibadan Looms",
            moniepointAccountNumber = "9022446688",
            moniepointAccountName = "Ibadan Looms",
            agreementDate = "13 Dec 2026",
            hostingDuration = "6 Months",
            agreedQuantityPerPeriod = 25,
            periodUnit = HostingPeriodUnit.PER_MONTH,
            monthlyHostingPayment = 15000.0,
            stipulatedCommissionPercent = 12.0,
            partnerSignatureName = "Seyi Ogunleye",
            partnerSignatureStrokes = "0.1,0.1;0.9,0.9",
            bargainAgreed = true,
            promoAgreed = false,
            loyaltyAgreed = false
        ) { partner ->
            partnerId = partner.id
        }
        pumpLooper(4)

        var finalized = false
        viewModel.finalizePartnerAgreement(
            partnerId = partnerId,
            adminSignatoryName = "Shoppapp Admin",
            adminStrokes = "0.2,0.2;0.8,0.8",
            commissionPercent = 12.0,
            agreedQtyPerPeriod = 25,
            periodUnit = HostingPeriodUnit.PER_MONTH,
            monthlyHostingPayment = 15000.0,
            hostingDuration = "6 Months",
            opayNumber = "8022446688",
            opayName = "Ibadan Looms",
            moniepointNumber = "9022446688",
            moniepointName = "Ibadan Looms"
        ) { ok, _ ->
            finalized = ok
        }
        pumpLooper(4)
        assertTrue(finalized)

        var stagedOk = false
        viewModel.submitPartnerProductToAdminStaging(
            partnerId = partnerId,
            category = "Clothes",
            productName = "Aso-Oke Agbada Set",
            brand = "Ibadan Looms",
            quantity = 12,
            sizesCsv = "L,XL",
            colors = listOf(com.example.data.model.ProductColor("Indigo", "#1E3A8A")),
            sellingPrice = 55000.0,
            promoDiscountPercent = 0,
            commissionPercent = 12.0,
            pickedImageUriString = "",
            description = "Handwoven agbada ceremonial wear",
            batchNumber = "BATCH-IBD-01",
            partnerProductId = "IBD-AGB-778",
            isBargainActive = true,
            isPromoActive = true,
            isLoyaltyActive = true
        ) { ok, _ ->
            stagedOk = ok
        }
        pumpLooper(6)
        assertTrue(stagedOk)

        val staged = viewModel.partnerSubmissions.value.first { it.partnerProductId == "IBD-AGB-778" }
        assertTrue("Bargain agreed in MOU should remain active", staged.isBargainActive)
        assertFalse("Promo not agreed in MOU must be forced false", staged.isPromoActive)
        assertFalse("Loyalty not agreed in MOU must be forced false", staged.isLoyaltyActive)

        var loyaltyToggleOk = true
        viewModel.togglePartnerProductOfferFlag(
            partnerId = partnerId,
            productId = staged.partnerProductId,
            offerType = "LOYALTY",
            enabled = true
        ) { ok, _ ->
            loyaltyToggleOk = ok
        }
        assertFalse("Toggling unapproved MOU loyalty flag must be blocked", loyaltyToggleOk)

        var bargainToggleOk = false
        viewModel.togglePartnerProductOfferFlag(
            partnerId = partnerId,
            productId = staged.partnerProductId,
            offerType = "BARGAIN",
            enabled = false
        ) { ok, _ ->
            bargainToggleOk = ok
        }
        assertTrue(bargainToggleOk)
        assertFalse(viewModel.partnerSubmissions.value.first { it.id == staged.id }.isBargainActive)
    }

    @Test
    fun ugcSafetyControls_recordReports_andFilterBlockedSenders() = runBlocking {
        viewModel.reportChatUserOrMessage(
            senderName = "SpamVendor99",
            messageId = "msg-99",
            messageText = "Send money outside escrow",
            reason = "Off-platform payment scam"
        )
        viewModel.blockChatSender("SpamVendor99")
        pumpLooper(4)

        assertTrue(viewModel.blockedChatSenders.value.contains("SpamVendor99"))
        assertTrue(viewModel.ugcSafetyReports.value.any { it.messageId == "msg-99" && it.reason.contains("scam", ignoreCase = true) })

        viewModel.unblockChatSender("SpamVendor99")
        pumpLooper(4)
        assertFalse(viewModel.blockedChatSenders.value.contains("SpamVendor99"))
    }
}
