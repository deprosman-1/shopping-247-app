package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DeprosDatabase
import com.example.data.model.CashlessEscrowState
import com.example.data.model.EscrowStatus
import com.example.data.model.HostingPeriodUnit
import com.example.data.model.Order
import com.example.data.model.PaymentMethod
import com.example.data.model.PickupStationPolicy
import com.example.data.model.Product
import com.example.data.model.ProductColor
import com.example.data.model.RefundReasonCategory
import com.example.data.model.RefundSettlementChoice
import com.example.data.model.ReturnRefundStatus
import com.example.data.model.UnfreezeReleaseBasis
import com.example.ui.components.AdminCentralizedCustomerTrackingDashboard
import com.example.ui.components.RequestRefundClaimDialog
import com.example.ui.screens.AuthScreen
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
@Config(sdk = [36], qualifiers = "w480dp-h1200dp")
class ReturnPolicyUnfreezeAndImageVerificationTest {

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

    private fun createPaidPartnerOrder(): Pair<String, Order> {
        var partnerId = ""
        viewModel.submitPartnerAgreementApplication(
            businessName = "Kano Gadgets Ltd",
            ownerName = "Musa Ibrahim",
            ownerPhone = "08091112222",
            businessAddress = "Ikeja, Lagos",
            primaryCategory = "Electronics",
            opayAccountNumber = "",
            opayAccountName = "Kano Gadgets Ltd",
            moniepointAccountNumber = "",
            moniepointAccountName = "Kano Gadgets Ltd",
            agreementDate = "21 Dec 2026",
            hostingDuration = "12 Months",
            agreedQuantityPerPeriod = 20,
            periodUnit = HostingPeriodUnit.PER_MONTH,
            monthlyHostingPayment = 10_000.0,
            stipulatedCommissionPercent = 10.0,
            partnerSignatureName = "Musa Ibrahim",
            partnerSignatureStrokes = "0.1:0.2,0.8:0.8",
            paystackBankCode = "058",
            paystackAccountNumber = "0123456789",
            paystackAccountName = "Kano Gadgets Ltd",
            paystackSubaccountCode = "ACCT_policy_sub",
            isBusinessAccountVerified = true,
            verifiedBusinessBankName = "GTBank",
            residualBalanceNaira = 100_000.0,
            partnerIdentifierLabel = "KanoBadge",
            partnerIdentifierIcon = "🏷️"
        ) { org ->
            partnerId = org.id
        }
        pumpLooper(4)
        viewModel.finalizePartnerAgreement(
            partnerId = partnerId,
            adminSignatoryName = "Shoppapp Chief Admin",
            adminStrokes = "0.2:0.2,0.9:0.7",
            commissionPercent = 10.0,
            agreedQtyPerPeriod = 20,
            periodUnit = HostingPeriodUnit.PER_MONTH,
            monthlyHostingPayment = 10_000.0,
            hostingDuration = "12 Months",
            opayNumber = "",
            opayName = "Kano Gadgets Ltd",
            moniepointNumber = "",
            moniepointName = "Kano Gadgets Ltd",
            paystackBankCode = "058",
            paystackAccountNumber = "0123456789",
            paystackAccountName = "Kano Gadgets Ltd",
            paystackSubaccountCode = "ACCT_policy_sub"
        ) { _, _ -> }
        pumpLooper(4)

        val prod = Product(
            id = "policy-prod-01",
            title = "Studio Wireless Headphones",
            category = "Electronics",
            brand = "Shoppapp",
            availableBrands = listOf("Shoppapp"),
            availableSizes = listOf("Standard"),
            availableColors = listOf(ProductColor("Black", "#111827")),
            basePrice = 50_000.0,
            stockQuantity = 10,
            imageUrl = viewModel.allProducts.value.firstOrNull()?.imageUrl.orEmpty(),
            description = "Studio Wireless Headphones by Kano Gadgets Ltd",
            partnerId = partnerId,
            partnerName = "Kano Gadgets Ltd",
            partnerCommissionPercent = 10.0
        )
        runBlocking {
            viewModel.repository.saveProduct(prod)
        }
        pumpLooper(4)
        viewModel.addToCart(prod, "Shoppapp", "Standard", ProductColor("Black", "#111827")) { _, _ -> }
        pumpLooper(3)

        var placed: Order? = null
        viewModel.placeOrder(
            customerName = "Tolu Adeyemi",
            customerEmail = "tolu@shoppapp.store",
            customerPhone = "08023334444",
            deliveryAddress = "Lekki Phase 1, Lagos",
            paymentMethod = PaymentMethod.PAYSTACK,
            paymentAccountOrTerminal = "Paystack 1-Time",
            paymentReference = "PSK-POL-01",
            senderName = "Tolu Adeyemi",
            deliveryConditionTitle = "Standard",
            deliveryFeeAmount = 0.0,
            onSuccess = { placed = it },
            onFailure = {}
        )
        pumpLooper(6)
        val ord = placed!!
        viewModel.recordOrderCreditAlertReceived(ord.orderId, "PSK-POL-01")
        pumpLooper(4)
        return partnerId to ord
    }

    @Test
    fun refundImageVerification_acceptsExactAndScreenshot_rejectsWrongOrLookalikeOnSend() {
        val (_, ord) = createPaidPartnerOrder()
        val prod = viewModel.allProducts.value.first { it.id == "policy-prod-01" }

        // Exact image URL and screenshot succeed
        val (exactOk, _) = viewModel.verifyDeliveredProductEvidenceUri(ord, prod.imageUrl, "IMAGE")
        assertTrue(exactOk)
        val (screenshotOk, _) = viewModel.verifyDeliveredProductEvidenceUri(ord, "content://media/external/images/Screenshot_20261221_headphones.png", "IMAGE")
        assertTrue(screenshotOk)

        // Wrong / look-alike / different catalog image fails with exact required text
        val (wrongOk, wrongMsg) = viewModel.verifyDeliveredProductEvidenceUri(ord, "file:///storage/emulated/0/Download/wrong_lookalike_sneaker.jpg", "IMAGE")
        assertFalse(wrongOk)
        assertTrue(wrongMsg.contains("wrong image upload", ignoreCase = true))

        // Verify UI dialog 2-page flow rejects wrong image on SEND click
        var submittedClaim = false
        composeRule.setContent {
            MyApplicationTheme {
                RequestRefundClaimDialog(
                    order = ord,
                    onVerifyEvidenceUri = { uri, media ->
                        viewModel.verifyDeliveredProductEvidenceUri(ord, uri.ifBlank { "file:///tmp/wrong_lookalike_product.jpg" }, media)
                    },
                    onDismiss = {},
                    onSubmitClaim = { _, _, _, _, _, _, _, _ -> submittedClaim = true }
                )
            }
        }
        composeRule.onNodeWithTag("refund_attached_policy_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("refund_evidence_guidance_banner").performScrollTo().assertIsDisplayed()

        // Go to Page 2 (Conventional Bank Account Details)
        composeRule.onNodeWithTag("refund_next_page_button").performClick()
        composeRule.onNodeWithTag("refund_page_2_header").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("refund_bank_name_input").performScrollTo().performTextReplacement("GTBank")
        composeRule.onNodeWithTag("refund_account_number_input").performScrollTo().performTextReplacement("0123456789")
        composeRule.onNodeWithTag("refund_account_name_input").performScrollTo().performTextReplacement("Tolu Adeyemi")

        // Click SEND -> wrong image rejected with "wrong image upload"
        composeRule.onNodeWithTag("customer_refund_send_button").performClick()
        composeRule.onNodeWithTag("refund_wrong_image_error")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("wrong image upload", substring = true, ignoreCase = true)
        assertFalse(submittedClaim)
    }

    @Test
    fun customerMinorIssueUnfreezeRelease_issuesPaystack4DigitPin_andCompletesSplitOnConfirmation() {
        val (partnerId, ord) = createPaidPartnerOrder()

        // Customer submits valid refund request with screenshot & bank details -> frozen 7-day SLA
        var freezeOk = false
        var freezeMsg = ""
        viewModel.submitCustomerRefundDisputeFreeze(
            orderId = ord.orderId,
            selectedReasons = listOf(RefundReasonCategory.ORDER_DISCREPANCY),
            additionalDetails = "Minor color tint question before Admin explanation",
            proofUri = "content://media/external/images/Screenshot_20261221_studio_headphones.png",
            proofMediaType = "IMAGE",
            refundChoice = RefundSettlementChoice.DIRECT_ACCOUNT_CREDIT,
            bankName = "Zenith Bank",
            accountNumber = "2001234567",
            accountName = "Tolu Adeyemi",
            requireProofImage = true
        ) { ok, msg ->
            freezeOk = ok
            freezeMsg = msg
        }
        pumpLooper(10)
        assertTrue("Expected freezeOk=true but got false: $freezeMsg (allOrders=${viewModel.allOrders.value.map { it.orderId }})", freezeOk)

        val disputeReq = viewModel.returnRequests.value.first { it.orderId == ord.orderId }
        assertTrue(disputeReq.slaExpiresAt >= disputeReq.frozenAt + (6L * 86_400_000L))
        assertTrue(disputeReq.slaExpiresAt <= disputeReq.frozenAt + (8L * 86_400_000L))

        // Open Customer Refund Dialog showing UNFREEZE/RELEASE section & click UNFREEZE/RELEASE
        composeRule.setContent {
            MyApplicationTheme {
                RequestRefundClaimDialog(
                    order = ord.copy(escrowStatus = EscrowStatus.DISPUTED, disputeFlag = true),
                    existingReturnRequest = disputeReq,
                    onRequestUnfreezePin = { onRes ->
                        viewModel.requestCustomerUnfreezeReleasePin(ord.orderId, onResult = onRes)
                    },
                    onConfirmUnfreezePin = { pin, onRes ->
                        viewModel.confirmCustomerUnfreezePinWithPaystack(ord.orderId, pin, onRes)
                    },
                    onDismiss = {},
                    onSubmitClaim = { _, _, _, _, _, _, _, _ -> }
                )
            }
        }

        composeRule.onNodeWithTag("customer_refund_unfreeze_release_button")
            .performScrollTo()
            .performClick()
        pumpLooper(4)

        val pinIssued = viewModel.returnRequests.value.first { it.orderId == ord.orderId }.unfreezePinIssued
        assertEquals(4, pinIssued.length)
        composeRule.onNodeWithTag("customer_unfreeze_pin_display")
            .performScrollTo()
            .assertTextContains(pinIssued, substring = true)

        // Wrong PIN is rejected
        composeRule.onNodeWithTag("customer_unfreeze_pin_input").performScrollTo().performTextReplacement("0000")
        composeRule.onNodeWithTag("customer_unfreeze_pin_send_btn").performScrollTo().performClick()
        pumpLooper(3)
        if (pinIssued != "0000") {
            composeRule.onNodeWithTag("customer_unfreeze_pin_error")
                .assertTextContains("WRONG NUMBER", substring = true, ignoreCase = true)
        }

        // Exact Paystack 4-digit PIN completes unfreeze & Shoppapp/Partner split
        composeRule.onNodeWithTag("customer_unfreeze_pin_input").performScrollTo().performTextReplacement(pinIssued)
        composeRule.onNodeWithTag("customer_unfreeze_pin_send_btn").performScrollTo().performClick()
        pumpLooper(6)

        val releasedOrd = viewModel.allOrders.value.first { it.orderId == ord.orderId }
        assertEquals(EscrowStatus.RELEASED, releasedOrd.escrowStatus)
        assertEquals(CashlessEscrowState.RELEASED, releasedOrd.cashlessState)
        assertTrue(viewModel.escrowPayouts.value.any { it.orderId == ord.orderId && it.recipientType == "ADMIN" })
        assertTrue(viewModel.escrowPayouts.value.any { it.orderId == ord.orderId && it.recipientType == "PARTNER" && it.partnerId == partnerId })
    }

    @Test
    fun adminDashboardDeclineUnfreezeRelease_enforcesPolicyBreachGate_andCompletesSplitWithPin() {
        val (partnerId, ord) = createPaidPartnerOrder()

        var freezeOk = false
        var freezeMsg = ""
        viewModel.submitCustomerRefundDisputeFreeze(
            orderId = ord.orderId,
            selectedReasons = listOf(RefundReasonCategory.PHYSICAL_DAMAGE_TRANSPORT),
            additionalDetails = "Cracked screen claimed",
            proofUri = "content://media/external/images/Screenshot_order_product.png",
            proofMediaType = "IMAGE",
            refundChoice = RefundSettlementChoice.DIRECT_ACCOUNT_CREDIT,
            bankName = "Access Bank",
            accountNumber = "0011223344",
            accountName = "Tolu Adeyemi",
            requireProofImage = true
        ) { ok, msg ->
            freezeOk = ok
            freezeMsg = msg
        }
        pumpLooper(10)
        assertTrue("Expected freezeOk=true but got false: $freezeMsg", freezeOk)

        // Governance gate: null policy-breach basis is rejected under Section (a) mandate
        var blockedOk = true
        var blockedMsg = ""
        viewModel.requestAdminDeclineUnfreezePin(ord.orderId, null, "No valid breach") { ok, _, msg ->
            blockedOk = ok
            blockedMsg = msg
        }
        assertFalse(blockedOk)
        assertTrue(blockedMsg.contains("ONLY ON THE BASIS OF BREACH", ignoreCase = true))

        // Render AdminCentralizedCustomerTrackingDashboard, trigger Admin UNFREEZE/RELEASE with Section (d) breach
        composeRule.setContent {
            MyApplicationTheme {
                val liveOrders by viewModel.allOrders.collectAsState()
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    AdminCentralizedCustomerTrackingDashboard(
                        viewModel = viewModel,
                        orders = liveOrders,
                        unlockedOrderId = ord.orderId
                    )
                }
            }
        }

        // Customer folder is already expanded because the Paystack online payment unlocked it
        val expectedFolderTag = ord.customerId.ifBlank { ord.customerPhone }
            .trim()
            .lowercase(java.util.Locale.US)
            .replace(Regex("[^a-z0-9]"), "_")
            .take(28)
            .ifBlank { "cust" }
        composeRule.onNodeWithTag("central_customer_folder_$expectedFolderTag").assertExists()
        pumpLooper(2)

        // Select Section (d) breach chip & click UNFREEZE/RELEASE
        composeRule.onNodeWithTag("central_breach_chip_${ord.orderId}_${UnfreezeReleaseBasis.UNRELATED_OR_CUSTOMER_DAMAGE_SECTION_D.name}")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("central_unfreeze_note_${ord.orderId}")
            .performScrollTo()
            .performTextReplacement("Physical drop damage caused by customer handling")
        composeRule.onNodeWithTag("central_unfreeze_release_btn_${ord.orderId}")
            .performScrollTo()
            .performClick()
        pumpLooper(5)

        val adminPin = viewModel.returnRequests.value.first { it.orderId == ord.orderId }.unfreezePinIssued
        assertEquals(4, adminPin.length)
        composeRule.onNodeWithTag("central_unfreeze_pin_display_${ord.orderId}")
            .performScrollTo()
            .assertTextContains(adminPin, substring = true)

        composeRule.onNodeWithTag("central_unfreeze_pin_input_${ord.orderId}")
            .performScrollTo()
            .performTextReplacement(adminPin)
        composeRule.onNodeWithTag("central_unfreeze_pin_send_btn_${ord.orderId}")
            .performScrollTo()
            .performClick()
        pumpLooper(6)

        val settledReq = viewModel.returnRequests.value.first { it.orderId == ord.orderId }
        assertEquals(ReturnRefundStatus.DECLINED, settledReq.status)
        assertTrue(settledReq.unfreezePayoutRef.startsWith("PSK-UNFRZ-"))
        val settledOrder = viewModel.allOrders.value.first { it.orderId == ord.orderId }
        assertEquals(EscrowStatus.RELEASED, settledOrder.escrowStatus)
        assertTrue(viewModel.escrowPayouts.value.any { it.orderId == ord.orderId && it.recipientType == "ADMIN" })
        assertTrue(viewModel.escrowPayouts.value.any { it.orderId == ord.orderId && it.recipientType == "PARTNER" && it.partnerId == partnerId })
    }

    @Test
    fun postSignUpPolicyDialog_displaysUpdatedPolicyAndRequiresIReadAndAccept() {
        var signedUp = false
        viewModel.signUp(
            name = "Adaobi Nwosu",
            pass = "StrongPass#2026",
            phone = "08055556666",
            address = "12 Admiralty Way, Lekki",
            email = "adaobi@shoppapp.store",
            onSuccess = { signedUp = true },
            onError = {}
        )
        pumpLooper(8)
        assertTrue(signedUp)
        assertTrue(viewModel.pendingPostSignUpPolicyPrompt.value)
        assertFalse(viewModel.hasAcceptedGeneralPolicy.value)
        assertTrue(PickupStationPolicy.RETURN_POLICY_RULES.any { it.contains("7 days") })
        assertTrue(PickupStationPolicy.RETURN_POLICY_RULES.any { it.contains("24 hours") })

        composeRule.setContent {
            MyApplicationTheme {
                AuthScreen(viewModel = viewModel)
            }
        }
        composeRule.onNodeWithTag("post_signup_policy_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("policy_i_read_and_accept_button")
            .assertIsDisplayed()
            .performClick()
        pumpLooper(4)

        assertTrue(viewModel.hasAcceptedGeneralPolicy.value)
        assertFalse(viewModel.pendingPostSignUpPolicyPrompt.value)
    }
}
