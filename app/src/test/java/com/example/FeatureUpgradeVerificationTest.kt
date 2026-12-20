package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DeprosDatabase
import com.example.data.local.ProductEntity
import com.example.data.model.HostingPeriodUnit
import com.example.data.model.PartnerAgreementStatus
import com.example.data.model.PartnershipInterestStatus
import com.example.data.model.PaymentMethod
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.Product
import com.example.data.model.ProductColor
import com.example.data.model.ProductVariantPrice
import com.example.data.model.AppUpdateManifest
import com.example.data.model.CreditVerificationStatus
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.StoreProfileConfig
import com.example.data.remote.LiveCallMode
import com.example.data.remote.LiveCallPhase
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.ProductStandardCard
import com.example.ui.components.ReceiptViewDialog
import com.example.ui.screens.AdminControlRoomScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CartScreen
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.CustomerPartnershipPage
import com.example.ui.screens.HelpSupportScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LiveCallScreen
import com.example.ui.screens.OrdersReceiptsScreen
import com.example.ui.screens.PartnerPortalScreen
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.util.OrderSlipFormatter
import com.example.util.PartnerDocumentExporter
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
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w480dp-h2400dp")
class FeatureUpgradeVerificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var viewModel: MainViewModel
    private lateinit var dao: com.example.data.local.DeprosDao

    @Before
    fun setUp() = runBlocking {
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
        } catch (_: Exception) {}
        try {
            viewModel.viewModelScope.cancel()
        } catch (_: Exception) {}
        DeprosDatabase.resetInstanceForTests(app)
    }

    private suspend fun pumpLooper(cycles: Int = 8) {
        repeat(cycles) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(40)
        }
    }

    @Test
    fun liveChatMode_connectsWithoutMicPermissionAndArchivesChatHistory() = runBlocking {
        viewModel.saveCustomerDeliveryInfo("Adaeze Okafor", "+2348091112233", "10 Admiralty Way, Lekki")
        pumpLooper(4)

        viewModel.startCustomerLiveCall(
            mode = LiveCallMode.CHAT,
            topic = "Order & Payment Assistance"
        )
        pumpLooper(4)

        val stateAfterStart = viewModel.liveCallState.value
        assertEquals(LiveCallMode.CHAT, stateAfterStart.mode)
        assertEquals(LiveCallPhase.CONNECTED, stateAfterStart.phase)
        assertTrue(stateAfterStart.chatMessages.isNotEmpty())

        viewModel.sendLiveCallChatMessage("Hello ODIYA Admin, please confirm my Moniepoint transfer.")
        pumpLooper(4)

        assertTrue(
            viewModel.liveCallState.value.chatMessages.any {
                it.text.contains("Moniepoint transfer") && !it.isFromAdmin
            }
        )
        assertTrue(
            viewModel.customerChatHistory.value.any {
                it.text.contains("Moniepoint transfer")
            }
        )

        viewModel.openAdminLiveChatSession(customerName = "Adaeze Okafor", customerPhone = "+2348091112233")
        pumpLooper(4)
        val adminChatState = viewModel.liveCallState.value
        assertEquals(LiveCallMode.CHAT, adminChatState.mode)
        assertTrue(adminChatState.isAdminRole)
        assertEquals("Adaeze Okafor", adminChatState.peerName)
    }

    @Test
    fun partnershipInterestToMainMouWithNextOfKinAndPdfExport() = runBlocking {
        var signedUp = false
        viewModel.signUp(
            name = "Zainab Musa",
            pass = "secret123",
            phone = "+2348034445566",
            address = "15 Ahmadu Bello Way, Kaduna",
            onSuccess = { signedUp = true },
            onError = {}
        )
        repeat(15) {
            if (signedUp) return@repeat
            pumpLooper(4)
        }
        assertTrue(signedUp)

        viewModel.notifyPartnershipInterestClicked()
        var reqSubmitted = false
        viewModel.submitPartnershipInterestRequest(
            customerName = "Zainab Musa",
            customerPhone = "+2348034445566",
            customerEmail = "zainab@arewacraft.ng",
            businessName = "Arewa Craft Collections",
            officeAddress = "Shop 8 Ali Akilu Plaza, Kaduna",
            productCategories = listOf("Clothes", "Processed Foods/Pastries"),
            note = "Ready for weekly dispatch",
            onComplete = { ok, _ -> reqSubmitted = ok }
        )
        pumpLooper(6)
        assertTrue(reqSubmitted)

        val request = viewModel.partnershipInterestRequests.value.firstOrNull {
            it.businessName == "Arewa Craft Collections"
        }
        assertNotNull(request)
        assertEquals(PartnershipInterestStatus.PENDING, request!!.status)

        viewModel.replyPartnershipInterest(
            requestId = request.id,
            accept = true,
            adminReply = "Welcome onboard! Kindly sign the MOU and supply Next of Kin details."
        )
        pumpLooper(4)

        val accepted = viewModel.partnershipInterestRequests.value.first { it.id == request.id }
        assertEquals(PartnershipInterestStatus.ACCEPTED, accepted.status)

        viewModel.openAcceptedPartnershipForm(accepted)
        pumpLooper(2)
        assertEquals(accepted.id, viewModel.pendingPartnershipDraft.value?.id)
        assertEquals(AppScreen.PARTNER_PORTAL, viewModel.currentScreen.value)

        var createdPartnerId = ""
        viewModel.submitPartnerAgreementApplication(
            businessName = accepted.businessName,
            ownerName = accepted.customerName,
            ownerPhone = accepted.customerPhone,
            businessAddress = accepted.officeAddress,
            primaryCategory = accepted.productCategories.first(),
            opayAccountNumber = "8034445566",
            opayAccountName = "Arewa Craft Collections",
            moniepointAccountNumber = "9034445566",
            moniepointAccountName = "Arewa Craft Collections",
            agreementDate = "26 Nov 2026",
            hostingDuration = "6 Months",
            agreedQuantityPerPeriod = 25,
            periodUnit = HostingPeriodUnit.PER_MONTH,
            monthlyHostingPayment = 20000.0,
            stipulatedCommissionPercent = 15.0,
            partnerSignatureName = "Zainab Musa",
            partnerSignatureStrokes = "0.1,0.1;0.7,0.8",
            nextOfKinName = "Sadiq Musa",
            nextOfKinGender = "Male",
            nextOfKinPhone = "08022334455, 08099887766",
            customerId = viewModel.currentCustomer.value?.id.orEmpty()
        ) { created ->
            createdPartnerId = created.id
        }
        pumpLooper(6)
        assertTrue(createdPartnerId.isNotBlank())

        var finalized = false
        viewModel.finalizePartnerAgreement(
            partnerId = createdPartnerId,
            adminSignatoryName = "ODIYA Admin",
            adminStrokes = "0.2,0.2;0.8,0.7",
            commissionPercent = 15.0,
            agreedQtyPerPeriod = 25,
            periodUnit = HostingPeriodUnit.PER_MONTH,
            monthlyHostingPayment = 20000.0,
            hostingDuration = "6 Months",
            opayNumber = "8034445566",
            opayName = "Arewa Craft Collections",
            moniepointNumber = "9034445566",
            moniepointName = "Arewa Craft Collections"
        ) { ok, _ -> finalized = ok }
        pumpLooper(6)
        assertTrue(finalized)

        val partnerOrg = viewModel.partnerOrganizations.value.first { it.id == createdPartnerId }
        assertEquals(PartnerAgreementStatus.FINALIZED, partnerOrg.status)
        assertEquals("Sadiq Musa", partnerOrg.nextOfKinName)
        assertEquals("Male", partnerOrg.nextOfKinGender)
        assertEquals("08022334455, 08099887766", partnerOrg.nextOfKinPhone)

        val pdfStream = ByteArrayOutputStream()
        PartnerDocumentExporter.writePartnerMouPdf(
            outputStream = pdfStream,
            partner = partnerOrg,
            storeProfile = viewModel.storeProfile.value
        )
        val pdfBytes = pdfStream.toByteArray()
        val pdfText = String(pdfBytes)
        assertTrue(pdfBytes.size > 300)
        assertTrue(pdfText.startsWith("%PDF"))
        assertTrue(pdfText.contains("Sadiq Musa"))
    }

    @Test
    fun directPortalPaymentAndForwardedWordPdfReceiptLogsPersist() = runBlocking {
        val productEntity = ProductEntity(
            id = "portal-prod-1",
            title = "Fresh Strawberries Box",
            category = "Fruits/Vegetables",
            brand = "ODIYA Farms",
            availableBrands = "ODIYA Farms",
            availableSizes = "1Kg",
            availableColorsJson = "Red|#DC2626",
            basePrice = 12500.0,
            discountPercent = 0,
            stockQuantity = 10,
            imageUrl = "",
            model3dType = "FOOD",
            description = "Fresh farm strawberries",
            rating = 4.9,
            reviewCount = 12,
            sku = "SKU-FRUIT-1",
            costPrice = 8000.0,
            expiryMonthsRemaining = 2,
            createdAt = System.currentTimeMillis()
        )
        dao.insertProduct(productEntity)
        pumpLooper(6)

        val product = viewModel.allProducts.value.first { it.id == "portal-prod-1" }
        var added = false
        viewModel.addToCart(product, brand = "ODIYA Farms", size = "1Kg", color = ProductColor("Red", "#DC2626"), quantity = 1) { ok, _ ->
            added = ok
        }
        pumpLooper(4)
        assertTrue(added)

        var placedOrder: com.example.data.model.Order? = null
        viewModel.processDirectPortalPayment(
            customerName = "Chika Eze",
            customerEmail = "chika@example.com",
            customerPhone = "08088776655",
            deliveryAddress = "22 Awolowo Rd, Ikoyi",
            paymentMethod = PaymentMethod.OPAY,
            portalAccountNumber = "8100001122",
            portalAccountName = "ODIYA STORES",
            senderName = "Chika Eze",
            deliveryConditionTitle = "Express Delivery",
            deliveryFeeAmount = 1500.0,
            simulateCreditAlertReceived = true,
            simulateNetworkDelay = false,
            onSuccess = { placedOrder = it },
            onFailure = {}
        )
        pumpLooper(8)

        assertNotNull(placedOrder)
        assertEquals(PaymentMethod.OPAY, placedOrder!!.paymentMethod)

        viewModel.recordForwardedReceiptToShoppapp(placedOrder!!, "WORD")
        viewModel.recordForwardedReceiptToShoppapp(placedOrder!!, "PDF")
        pumpLooper(4)

        val logs = viewModel.forwardedReceipts.value
        assertEquals(2, logs.count { it.orderId == placedOrder!!.orderId })
        assertTrue(logs.any { it.orderId == placedOrder!!.orderId && it.format == "WORD" })
        assertTrue(logs.any { it.orderId == placedOrder!!.orderId && it.format == "PDF" })
    }

    @Test
    fun uiSmoke_liveChatStage_customerPartnershipPage_adminDropdown_andNextOfKinInputs() {
        runBlocking {
            viewModel.startCustomerLiveCall(LiveCallMode.CHAT, "General Inquiry")
            pumpLooper(4)
        }
        composeRule.setContent {
            MyApplicationTheme {
                LiveCallScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("live_chat_stage_container").assertIsDisplayed()
        composeRule.onNodeWithTag("live_chat_message_input").assertIsDisplayed()
        composeRule.onNodeWithTag("live_chat_send_button").assertIsDisplayed()
    }

    @Test
    fun uiSmoke_customerPartnershipAmInterestedRevealsForm() {
        composeRule.setContent {
            MyApplicationTheme {
                CustomerPartnershipPage(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("customer_partnership_interested_button").assertIsDisplayed()
        composeRule.onNodeWithTag("customer_partnership_interested_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("partnership_interest_send_button").assertIsDisplayed()
    }

    @Test
    fun uiSmoke_partnerPortalDisplaysNextOfKinFields() {
        composeRule.setContent {
            MyApplicationTheme {
                PartnerPortalScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("partner_nok_name_input").assertExists()
        composeRule.onNodeWithTag("partner_nok_phone_input").assertExists()
    }

    @Test
    fun uiSmoke_adminControlRoomDisplaysAlphabeticalCustomerDropdown() {
        runBlocking {
            assertTrue(viewModel.verifyAdminPassword(viewModel.adminPassword.value))
            pumpLooper(4)
        }
        composeRule.setContent {
            MyApplicationTheme {
                AdminControlRoomScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Customer Order Files", substring = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_customer_alphabetical_dropdown").assertExists()
    }

    @Test
    fun uiSmoke_homeScreenRemovesPartnershipFormNoticeFromAppfront() {
        composeRule.setContent {
            MyApplicationTheme {
                HomeScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_partner_portal_banner").assertDoesNotExist()
        composeRule.onNodeWithText("Sign MOU & host categorized products", substring = true).assertDoesNotExist()
    }

    @Test
    fun uiSmoke_adminCounterSignaturePadActivatesAfterPartnerSignsAndSubmits() {
        var createdPartnerId = ""
        runBlocking {
            assertTrue(viewModel.verifyAdminPassword(viewModel.adminPassword.value))
            viewModel.submitPartnerAgreementApplication(
                businessName = "Zaria Silk Atelier",
                ownerName = "Amina Bello",
                ownerPhone = "08031112222",
                businessAddress = "Plot 9, Ahmadu Bello Way",
                primaryCategory = "Clothes",
                opayAccountNumber = "8031112222",
                opayAccountName = "Zaria Silk Atelier",
                moniepointAccountNumber = "9031112222",
                moniepointAccountName = "Zaria Silk Atelier",
                agreementDate = "26 Nov 2026",
                hostingDuration = "6 Months",
                agreedQuantityPerPeriod = 20,
                periodUnit = HostingPeriodUnit.PER_MONTH,
                monthlyHostingPayment = 15000.0,
                stipulatedCommissionPercent = 10.0,
                partnerSignatureName = "Amina Bello",
                partnerSignatureStrokes = "0.1,0.2;0.7,0.8",
                nextOfKinName = "Ibrahim Bello",
                nextOfKinGender = "Male",
                nextOfKinPhone = "08055566677",
                customerId = "cust_zaria"
            ) { created ->
                createdPartnerId = created.id
            }
            pumpLooper(6)
        }
        assertTrue(createdPartnerId.isNotBlank())

        composeRule.setContent {
            MyApplicationTheme {
                AdminControlRoomScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_partners_hub_tab")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Partner Signed & Submitted", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("admin_mou_counter_sig_$createdPartnerId")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun uiSmoke_homeScreenEyeCareControlAndCompactBannersWithoutOfficialBar() {
        composeRule.setContent {
            MyApplicationTheme {
                HomeScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_customer_credentials_bar").assertDoesNotExist()
        composeRule.onNodeWithTag("official_installed_horizontal_bar").assertDoesNotExist()
        composeRule.onNodeWithTag("home_top_clock_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("home_upper_controls_row").assertIsDisplayed()
        composeRule.onNodeWithTag("horizontal_category_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("home_eye_care_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("eye_care_control_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("eye_care_switch").performClick()
        composeRule.waitForIdle()
        assertTrue(viewModel.eyeCareEnabled.value)

        viewModel.setEyeCareBrightness(0.55f)
        assertEquals(0.55f, viewModel.eyeCareBrightness.value, 0.01f)
    }

    @Test
    fun uiSmoke_categoriesScreenSelectsCategoryDirectly() {
        composeRule.setContent {
            MyApplicationTheme {
                CategoriesScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("categories_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("category_page_item_clothes").performClick()
        composeRule.waitForIdle()

        assertEquals("Clothes", viewModel.selectedCategory.value)
        assertEquals(AppScreen.HOME, viewModel.currentScreen.value)
    }

    @Test
    fun uiSmoke_cartScreenShowsProceedToPaymentPageAndSummary() {
        runBlocking {
            val sampleProduct = viewModel.allProducts.value.first()
            viewModel.addToCart(sampleProduct) { _, _ -> }
            pumpLooper(4)
        }

        composeRule.setContent {
            MyApplicationTheme {
                CartScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Proceed to Payment Page").assertIsDisplayed()
        composeRule.onNodeWithTag("cart_summary_breakdown_card").assertExists()
    }

    @Test
    fun uiSmoke_productDetailStrictlyGatesReviewToExactDeliveredProduct() {
        val watchProduct = com.example.data.model.Product(
            id = "p_watch_1",
            title = "Luxury Wristwatch",
            category = "Watches",
            brand = "Odiya",
            availableSizes = listOf("Standard"),
            availableColors = listOf(ProductColor("Gold", "#F59E0B")),
            basePrice = 45000.0,
            imageUrl = "",
            description = "Luxury watch",
            stockQuantity = 10
        )
        val bagProduct = com.example.data.model.Product(
            id = "p_bag_1",
            title = "Bag",
            category = "Bags",
            brand = "Odiya",
            availableSizes = listOf("Medium"),
            availableColors = listOf(ProductColor("Black", "#000000")),
            basePrice = 25000.0,
            imageUrl = "",
            description = "Classic bag",
            stockQuantity = 10
        )
        val leatherBagProduct = com.example.data.model.Product(
            id = "p_leather_bag_1",
            title = "Leather Bag",
            category = "Bags",
            brand = "Odiya",
            availableSizes = listOf("Large"),
            availableColors = listOf(ProductColor("Brown", "#78350F")),
            basePrice = 35000.0,
            imageUrl = "",
            description = "Leather bag",
            stockQuantity = 10
        )

        runBlocking {
            val order = com.example.data.local.OrderEntity(
                orderId = "ORD-STRICT-1",
                customerId = "",
                customerName = "Chidi Okafor",
                customerEmail = "chidi@example.com",
                customerPhone = "08012345678",
                deliveryAddress = "Lagos",
                itemsSummary = "1x Leather Bag (Black)",
                totalAmount = 35000.0,
                profit = 8000.0,
                paymentMethod = PaymentMethod.OPAY.title,
                paymentAccount = "8012345678",
                paymentReference = "REF-STRICT-1",
                senderName = "Chidi Okafor",
                status = com.example.data.model.OrderStatus.DELIVERED.name,
                createdAt = System.currentTimeMillis(),
                verificationNote = "Delivered"
            )
            dao.insertOrder(order)
            pumpLooper(4)
        }

        // Substring trap: "Bag" must NOT unlock when only "Leather Bag" or "Luxury Wristwatch" was delivered
        assertTrue(viewModel.hasVerifiedDeliveredPurchaseForProduct(leatherBagProduct))
        org.junit.Assert.assertFalse(viewModel.hasVerifiedDeliveredPurchaseForProduct(bagProduct))
        org.junit.Assert.assertFalse(viewModel.hasVerifiedDeliveredPurchaseForProduct(watchProduct))

        runBlocking {
            viewModel.openProductDetails(bagProduct)
            pumpLooper(2)
        }

        composeRule.setContent {
            MyApplicationTheme {
                ProductDetailScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reviews_locked_notice")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Ratings & Views Locked", substring = true)
            .assertIsDisplayed()

        // Logged-in different customer must NOT inherit a delivered order even if order.customerId was blank
        runBlocking {
            viewModel.signUp(
                name = "Bola Ade",
                pass = "Password1!",
                phone = "08099998888",
                email = "bola@example.com",
                onSuccess = {},
                onError = {}
            )
            pumpLooper(4)
        }
        org.junit.Assert.assertFalse(viewModel.hasVerifiedDeliveredPurchaseForProduct(leatherBagProduct))
    }

    @Test
    fun uiSmoke_helpSupportFaqReflectsCurrentLoyaltyTerms() {
        composeRule.setContent {
            MyApplicationTheme {
                HelpSupportScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNode(hasScrollToIndexAction())
            .performScrollToNode(hasText("How do Loyalty Points & Referral Credits work?", substring = true))
        composeRule.onNodeWithText("How do Loyalty Points & Referral Credits work?", substring = true)
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNode(hasScrollToIndexAction())
            .performScrollToNode(hasText("Regular Customer 5th-Patronage Loyalty Reward", substring = true))
        composeRule.onNodeWithText("Regular Customer 5th-Patronage Loyalty Reward", substring = true)
            .assertIsDisplayed()
    }

    @Test
    fun partnerPortal_supportsMultipleCategoriesAndMouSampleProductImage() {
        var createdPartner: com.example.data.model.PartnerOrganization? = null
        runBlocking {
            viewModel.submitPartnerAgreementApplication(
                businessName = "Kano Crafts Ltd",
                ownerName = "Yusuf Musa",
                ownerPhone = "08022233344",
                businessAddress = "Suite 3, Kano",
                primaryCategory = "Clothes, Bags",
                opayAccountNumber = "8022233344",
                opayAccountName = "Kano Crafts Ltd",
                moniepointAccountNumber = "9022233344",
                moniepointAccountName = "Kano Crafts Ltd",
                agreementDate = "27 Nov 2026",
                hostingDuration = "12 Months",
                agreedQuantityPerPeriod = 30,
                periodUnit = HostingPeriodUnit.PER_MONTH,
                monthlyHostingPayment = 15000.0,
                stipulatedCommissionPercent = 10.0,
                partnerSignatureName = "Yusuf Musa",
                partnerSignatureStrokes = "0.1,0.1;0.6,0.6",
                selectedCategories = listOf("Clothes", "Bags"),
                sampleProductName = "Handwoven Tote Bag",
                sampleProductImageUrl = "content://media/picker/109"
            ) { created ->
                createdPartner = created
            }
            pumpLooper(4)
        }
        assertNotNull(createdPartner)
        assertEquals(listOf("Clothes", "Bags"), createdPartner!!.selectedCategories)
        assertEquals("Handwoven Tote Bag", createdPartner!!.sampleProductName)
        assertEquals("content://media/picker/109", createdPartner!!.sampleProductImageUrl)

        composeRule.setContent {
            MyApplicationTheme {
                PartnerPortalScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("partner_mou_pick_image_button")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun adminAnalytics_displaysUsdToNgnFxAnalysisCardAndUpdatesRate() {
        viewModel.setManualUsdToNgnRate(1625.0)
        runBlocking {
            assertTrue(viewModel.verifyAdminPassword(viewModel.adminPassword.value))
            pumpLooper(4)
        }

        composeRule.setContent {
            MyApplicationTheme {
                AdminControlRoomScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Sales Analytics", substring = true)
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("analytics_usd_fx_card").assertIsDisplayed()
        composeRule.onNodeWithTag("analytics_refresh_fx_button").assertIsDisplayed()
        composeRule.onNodeWithTag("analytics_sim_discount_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("analytics_sim_promo_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("analytics_sim_bargain_input").performScrollTo().assertIsDisplayed()
        assertEquals(1625.0, viewModel.usdToNgnRate.value, 0.01)
    }

    @Test
    fun adminProductEntry_showsFxProfitAnalysisAndRecommendedPrice() {
        viewModel.setManualUsdToNgnRate(1600.0)
        runBlocking {
            assertTrue(viewModel.verifyAdminPassword(viewModel.adminPassword.value))
            pumpLooper(4)
        }

        composeRule.setContent {
            MyApplicationTheme {
                AdminControlRoomScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Add New Product", substring = true)
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_cost_usd_input")
            .performScrollTo()
            .performTextInput("10")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_price_fixing_profit_box")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("admin_sim_discount_input")
            .performScrollTo()
            .performTextInput("5")
        composeRule.onNodeWithTag("admin_sim_bargain_input")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("admin_apply_recommended_price_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("profit_analysis_usd_summary")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun orderSlipFormatter_andReceiptDialog_displayIndividualProductsPricesAndExpandToggle() {
        val sampleOrder = com.example.data.model.Order(
            orderId = "ORD-SLIP-777",
            customerId = "cust-777",
            customerName = "Ngozi Nwosu",
            customerEmail = "ngozi@example.com",
            customerPhone = "08011223344",
            deliveryAddress = "44 Allen Avenue, Ikeja [Delivery: Flat Shipping Fee (₦2,000)]",
            itemsSummary = "2x Silk Gown (ODIYA, L, Red) @ ₦15,000 each = ₦30,000; 1x Leather Handbag (ODIYA, M, Black) @ ₦20,000 each = ₦20,000",
            totalAmount = 52000.0,
            profit = 12000.0,
            paymentMethod = PaymentMethod.OPAY,
            paymentAccount = "8123456789",
            paymentReference = "REF-SLIP-777",
            senderName = "Ngozi Nwosu",
            status = com.example.data.model.OrderStatus.CONFIRMED,
            verificationNote = "Order & Payment Confirmed by Admin Cashier"
        )

        val parsed = OrderSlipFormatter.parseOrderSlipDetails(sampleOrder)
        assertEquals(2, parsed.items.size)
        assertEquals("2x Silk Gown (ODIYA, L, Red)", parsed.items[0].titleAndSpecs)
        assertEquals("₦15,000", parsed.items[0].unitPriceText)
        assertEquals("₦30,000", parsed.items[0].lineTotalText)
        assertEquals("Flat Shipping Fee (₦2,000)", parsed.deliveryConditionAndFee)
        assertEquals("44 Allen Avenue, Ikeja", parsed.cleanDeliveryAddress)

        composeRule.setContent {
            MyApplicationTheme {
                ReceiptViewDialog(
                    order = sampleOrder,
                    storeProfile = viewModel.storeProfile.value,
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("receipt_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("receipt_items_breakdown").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("1. 2x Silk Gown (ODIYA, L, Red)", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("₦30,000", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Flat Shipping Fee (₦2,000)").assertIsDisplayed()
        composeRule.onNodeWithTag("receipt_expand_toggle_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("receipt_dialog").assertIsDisplayed()
    }

    @Test
    fun adminFlatShippingFee_editAndActivateReflectsInCartAndDeliveryTab() {
        runBlocking {
            assertTrue(viewModel.verifyAdminPassword(viewModel.adminPassword.value))
            viewModel.updateFlatShippingFee(amount = 2500.0, isActive = true)
            pumpLooper(4)

            val cfg = viewModel.flatShippingFeeConfig.value
            assertTrue(cfg.isActive)
            assertEquals(2500.0, cfg.amount, 0.01)

            val sampleProduct = viewModel.allProducts.value.first()
            viewModel.addToCart(sampleProduct) { _, _ -> }
            pumpLooper(4)
        }

        composeRule.setContent {
            MyApplicationTheme {
                CartScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Flat Shipping Fee (Active)", substring = true).assertIsDisplayed()
    }

    @Test
    fun ordersReceiptsScreen_supportsExpandToggleAndSearchDropdownFiltering() {
        runBlocking {
            dao.insertOrder(
                com.example.data.local.OrderEntity(
                    orderId = "ORD-SEARCH-101",
                    customerId = "",
                    customerName = "Tunde Bakare",
                    customerEmail = "tunde@example.com",
                    customerPhone = "08022223333",
                    deliveryAddress = "12 Marina, Lagos",
                    itemsSummary = "1x Classic Loafers (ODIYA, 42, Brown) @ ₦28,000 each = ₦28,000",
                    totalAmount = 29500.0,
                    profit = 6000.0,
                    paymentMethod = PaymentMethod.MONIEPOINT.title,
                    paymentAccount = "9011223344",
                    paymentReference = "MONIE-101",
                    senderName = "Tunde Bakare",
                    status = com.example.data.model.OrderStatus.CONFIRMED.name,
                    createdAt = System.currentTimeMillis(),
                    verificationNote = "Confirmed"
                )
            )
            pumpLooper(6)
        }

        composeRule.setContent {
            MyApplicationTheme {
                OrdersReceiptsScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("orders_receipt_search_dropdown").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("orders_header_expand_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("expanded_receipt_details_ORD-SEARCH-101").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun adminControlRoom_hangingCustomerAlertsStayPinnedUntilClickedAndOpenTarget() {
        runBlocking {
            assertTrue(viewModel.verifyAdminPassword(viewModel.adminPassword.value))
            dao.insertOrder(
                com.example.data.local.OrderEntity(
                    orderId = "ORD-HANG-900",
                    customerId = "cust_hang",
                    customerName = "Amaka Eze",
                    customerEmail = "amaka@example.com",
                    customerPhone = "08055443322",
                    deliveryAddress = "5 Wuse II, Abuja",
                    itemsSummary = "1x Royal Tote @ ₦40,000 each = ₦40,000",
                    totalAmount = 41500.0,
                    profit = 9000.0,
                    paymentMethod = PaymentMethod.OPAY.title,
                    paymentAccount = "8123456789",
                    paymentReference = "OPAY-HANG-900",
                    senderName = "Amaka Eze",
                    status = com.example.data.model.OrderStatus.PENDING_VERIFICATION.name,
                    createdAt = System.currentTimeMillis(),
                    verificationNote = "Pending Admin Review"
                )
            )
            viewModel.saveCustomerDeliveryInfo("Bola Adesanya", "08033334444", "Victoria Island, Lagos")
            viewModel.submitSupportTicket(
                subject = "Need Receipt Check",
                message = "Please verify my PalmPay transfer."
            ) { _, _ -> }
            pumpLooper(6)
        }

        val alerts = viewModel.hangingAdminAlerts.value
        assertTrue(alerts.any { it.customerName == "Amaka Eze" && it.alertKey == "order_ORD-HANG-900" })
        val ticketAlert = alerts.firstOrNull { it.customerName == "Bola Adesanya" }
        assertNotNull(ticketAlert)

        composeRule.setContent {
            MyApplicationTheme {
                AdminControlRoomScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_hanging_alerts_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_hanging_alert_order_ORD-HANG-900").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_hanging_alert_${ticketAlert!!.alertKey}").performClick()
        composeRule.waitForIdle()

        // Message dialog opens for clicked ticket alert and alert disappears from hanging bar
        composeRule.onNodeWithTag("admin_alert_message_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_alert_dialog_message_body")
            .assertIsDisplayed()
            .assertTextContains("Please verify my PalmPay transfer.", substring = true)
        org.junit.Assert.assertFalse(viewModel.hangingAdminAlerts.value.any { it.alertKey == ticketAlert.alertKey })
        // Order alert remains pinned until clicked
        assertTrue(viewModel.hangingAdminAlerts.value.any { it.alertKey == "order_ORD-HANG-900" })
    }

    @Test
    fun paystackCheckout_supportsReceiptAttachmentBeforeAndAfterGatewayLaunch() = runBlocking {
        val sampleProduct = viewModel.allProducts.value.first()
        var added = false
        viewModel.addToCart(sampleProduct) { ok, _ -> added = ok }
        pumpLooper(4)
        assertTrue(added)

        // 1. Pre-attached receipt passed into initiatePaystackCheckout
        var callbackDone = false
        viewModel.initiatePaystackCheckout(
            customerName = "Kemi Adeyemi",
            customerPhone = "08099887766",
            deliveryAddress = "18 Victoria Island, Lagos",
            senderName = "Kemi Adeyemi",
            deliveryConditionTitle = "Standard Delivery",
            deliveryFeeAmount = 1500.0,
            receiptImageUrl = "content://media/external/images/paystack_initial.png",
            onReadyToOpenUrl = { _, _, _ -> callbackDone = true },
            onFailure = { callbackDone = true }
        )
        repeat(15) {
            if (viewModel.paystackCheckoutState.value.orderId.isNotBlank() && callbackDone) return@repeat
            pumpLooper(4)
        }
        val orderId = viewModel.paystackCheckoutState.value.orderId
        assertTrue(orderId.isNotBlank())
        val initialOrder = viewModel.allOrders.value.firstOrNull { it.orderId == orderId }
        assertNotNull(initialOrder)
        assertEquals(PaymentMethod.PAYSTACK, initialOrder!!.paymentMethod)
        assertEquals("content://media/external/images/paystack_initial.png", initialOrder.receiptImageUrl)

        // 2. Attaching/updating a Paystack receipt image/PDF after gateway return updates the same order
        var attachOk = false
        viewModel.attachReceiptToPaystackOrder(
            orderId = orderId,
            receiptImageUrl = "file:///data/user/0/com.example/files/shared_receipts/paystack_slip.jpg",
            senderName = "Kemi Adeyemi",
            paymentReference = "PSK-REF-9911"
        ) { ok, _ ->
            attachOk = ok
        }
        pumpLooper(6)
        assertTrue(attachOk)

        val updatedOrder = viewModel.allOrders.value.firstOrNull { it.orderId == orderId }
        assertNotNull(updatedOrder)
        assertEquals("file:///data/user/0/com.example/files/shared_receipts/paystack_slip.jpg", updatedOrder!!.receiptImageUrl)
        assertEquals("PSK-REF-9911", updatedOrder.paymentReference)
        assertTrue(updatedOrder.verificationNote.contains("Paystack", ignoreCase = true))
    }

    @Test
    fun appUpdateDetection_triggersPopupAndNotificationForOlderBuildsAndReOpensForNewerVersions() = runBlocking {
        val (installedCode, installedName) = viewModel.getInstalledAppVersion()

        // 1. Version comparison handles higher build code AND newer versionName on equal build code
        assertTrue(viewModel.isRemoteAppVersionNewer(installedCode + 1, "9.0", installedCode, installedName))
        assertTrue(viewModel.isRemoteAppVersionNewer(installedCode, "$installedName.1", installedCode, installedName))
        org.junit.Assert.assertFalse(viewModel.isRemoteAppVersionNewer(installedCode, installedName, installedCode, installedName))
        org.junit.Assert.assertFalse(viewModel.isRemoteAppVersionNewer((installedCode - 1).coerceAtLeast(1), "0.9", installedCode, installedName))

        // 2. Receiving a newer manifest sets popup state + release notes + notification tracking
        val firstManifest = AppUpdateManifest(
            versionCode = installedCode + 1,
            versionName = "2.0.0",
            releaseNotes = "Paystack receipt upload and faster checkout.",
            downloadUrl = "https://github.com/odiya/app/releases/download/v2.0.0/odiya.apk"
        )
        val foundFirst = viewModel.evaluateAppUpdateStatusAndNotify(
            remoteManifest = firstManifest,
            showPopupIfNew = true
        )
        pumpLooper(2)

        assertTrue(foundFirst)
        assertTrue(viewModel.updateAvailable.value)
        assertEquals("2.0.0", viewModel.latestVersionName.value)
        assertEquals("Paystack receipt upload and faster checkout.", viewModel.releaseNotes.value)
        assertEquals("https://github.com/odiya/app/releases/download/v2.0.0/odiya.apk", viewModel.updateDownloadUrl.value)

        // 3. Dismissing hides current signature, without blocking subsequent releases
        val adminPrefs = app.getSharedPreferences("depros_admin_settings", Context.MODE_PRIVATE)
        assertEquals(installedCode + 1, adminPrefs.getInt("last_notified_update_code", 0))
        viewModel.updateStoreProfile(
            viewModel.storeProfile.value.copy(
                latestAppVersionCode = installedCode + 1,
                latestAppVersionName = "2.0.0"
            ),
            syncToCloud = false
        )
        viewModel.dismissUpdateDialog()
        org.junit.Assert.assertFalse(viewModel.updateAvailable.value)

        // Same version should stay dismissed unless forced
        viewModel.evaluateAppUpdateStatusAndNotify(remoteManifest = firstManifest, showPopupIfNew = true)
        org.junit.Assert.assertFalse(viewModel.updateAvailable.value)

        // Newer version re-triggers popup & notification
        val secondManifest = AppUpdateManifest(
            versionCode = installedCode + 2,
            versionName = "2.1.0",
            releaseNotes = "Instant update notifications enabled.",
            downloadUrl = "https://github.com/odiya/app/releases/download/v2.1.0/odiya.apk"
        )
        val foundSecond = viewModel.evaluateAppUpdateStatusAndNotify(
            remoteManifest = secondManifest,
            showPopupIfNew = true
        )
        pumpLooper(2)

        assertTrue(foundSecond)
        assertTrue(viewModel.updateAvailable.value)
        assertEquals("2.1.0", viewModel.latestVersionName.value)
        assertEquals("Instant update notifications enabled.", viewModel.releaseNotes.value)
        assertEquals(installedCode + 2, adminPrefs.getInt("last_notified_update_code", 0))
    }

    @Test
    fun uiSmoke_appUpdateDialogDisplaysVersionNotesAndUpdateButton() {
        composeRule.setContent {
            MyApplicationTheme {
                AppUpdateDialog(
                    latestVersionName = "2.5.0",
                    releaseNotes = "Faster live cloud sync and upgrade prompt.",
                    updateUrl = "https://github.com/odiya/app/releases/download/v2.5.0/odiya.apk",
                    installedVersionName = "1.2",
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("app_update_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Installed: v1.2 → New: v2.5.0").assertIsDisplayed()
        composeRule.onNodeWithText("Faster live cloud sync and upgrade prompt.").assertIsDisplayed()
    }

    @Test
    fun merchantReceiptAutoCapture_ignoresOdiyaClipboard_capturesCopiedReceiptAndRendersSlip() = runBlocking {
        val sampleProduct = viewModel.allProducts.value.first()
        viewModel.addToCart(sampleProduct) { _, _ -> }
        pumpLooper(4)
        viewModel.navigateTo(AppScreen.CHECKOUT)
        pumpLooper(2)

        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager

        // 1. ODIYA's own copied account/amount clipboard entries must NOT be mistaken for a receipt
        com.example.util.MerchantAppLauncher.copyAccountToClipboard(app, "9012345678", "15000.00")
        var foundOwnCopy: Boolean? = null
        viewModel.checkClipboardForMerchantReceiptOnReturn(app, forceCheck = true) { ok, _ ->
            foundOwnCopy = ok
        }
        repeat(10) {
            if (foundOwnCopy != null) return@repeat
            pumpLooper(4)
        }
        org.junit.Assert.assertFalse(foundOwnCopy ?: true)
        org.junit.Assert.assertNull(viewModel.pendingSharedReceipt.value)

        // 2. Copied OPay / Moniepoint / PalmPay receipt text triggers automatic receipt slip rendering & capture
        val receiptText = """
            OPay Transaction Receipt
            Transfer Successful
            Amount: ₦15,000.00
            Sender Name: Chinedu Okafor
            Session ID: OPAY-9988776655
            Beneficiary: ODIYA STORES
        """.trimIndent()
        cm.setPrimaryClip(android.content.ClipData.newPlainText("OPay Receipt", receiptText))

        var foundReceipt: Boolean? = null
        viewModel.checkClipboardForMerchantReceiptOnReturn(app, forceCheck = false) { ok, _ ->
            foundReceipt = ok
        }
        repeat(15) {
            if (foundReceipt != null && viewModel.pendingSharedReceipt.value != null) return@repeat
            pumpLooper(4)
        }
        assertTrue(foundReceipt == true)
        val captured = viewModel.pendingSharedReceipt.value
        assertNotNull(captured)
        assertEquals(PaymentMethod.OPAY, captured!!.detectedPaymentMethod)
        assertEquals("OPAY-9988776655", captured.extractedReference)
        assertEquals("Chinedu Okafor", captured.extractedSender)
        assertTrue(captured.receiptUri.startsWith("file://"))
        val savedFile = java.io.File(android.net.Uri.parse(captured.receiptUri).path!!)
        assertTrue(savedFile.exists() && savedFile.length() > 500L)
    }

    @Test
    fun uiSmoke_checkoutDisplaysCashlessSummaryCardWithoutManualReceiptUploadBoxes() {
        runBlocking {
            val sampleProduct = viewModel.allProducts.value.first()
            viewModel.addToCart(sampleProduct) { _, _ -> }
            viewModel.saveCustomerDeliveryInfo("Amina Yusuf", "08011223344", "10 Ikeja GRA, Lagos")
            pumpLooper(4)
        }

        composeRule.setContent {
            MyApplicationTheme {
                com.example.ui.screens.CheckoutScreen(viewModel = viewModel)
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

        composeRule.onNodeWithTag("checkout_cashless_summary_card")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("NO MANUAL RECEIPT UPLOAD REQUIRED", substring = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_upload_receipt_box").assertDoesNotExist()
        composeRule.onNodeWithTag("receipt_sender_name_input").assertDoesNotExist()
        composeRule.onNodeWithTag("receipt_reference_input").assertDoesNotExist()
        composeRule.onNodeWithTag("send_orders_and_receipt_button")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun appVersion_reportsBuild4Version21_inViewModelAndAuthScreen() {
        val (buildCode, versionName) = viewModel.getInstalledAppVersion()
        assertEquals(4, buildCode)
        assertEquals("2.1", versionName)

        viewModel.openCustomerAccountShortcut()
        composeRule.setContent {
            MyApplicationTheme {
                AuthScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_installed_version_badge")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("v2.1 (Build 4)", substring = true)
    }

    @Test
    fun appVersion_reportsBuild4Version21_inHelpSupportScreen() {
        composeRule.setContent {
            MyApplicationTheme {
                HelpSupportScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("help_installed_version_badge")
            .assertIsDisplayed()
            .assertTextContains("v2.1 (Build 4)", substring = true)
    }

    @Test
    fun shareToOdiya_persistsSharedImageWithoutDuplicationAndNavigatesToCheckout() = runBlocking {
        val sampleProduct = viewModel.allProducts.value.first()
        viewModel.addToCart(sampleProduct) { _, _ -> }
        pumpLooper(4)

        val sharedDir = java.io.File(app.filesDir, "shared_receipts").apply { mkdirs() }
        sharedDir.listFiles()?.forEach { it.delete() }
        val prePersistedFile = java.io.File(sharedDir, "opay_share_once.jpg").apply {
            writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 10, 20, 30, 40))
        }
        val persistedUri = com.example.util.SharedReceiptHelper.persistSharedReceiptToAppStorage(
            context = app,
            sourceUri = android.net.Uri.fromFile(prePersistedFile),
            mimeTypeHint = "image/jpeg"
        )
        assertEquals(android.net.Uri.fromFile(prePersistedFile), persistedUri)

        viewModel.handleIncomingSharedReceipt(
            context = app,
            streamUris = listOf(persistedUri!!),
            mimeTypeHint = "image/jpeg",
            sharedText = "OPay Receipt Session ID: OPAY-776655",
            sharedSubject = "OPay Receipt"
        ) {}
        repeat(15) {
            if (viewModel.pendingSharedReceipt.value != null && viewModel.currentScreen.value == AppScreen.CHECKOUT) return@repeat
            pumpLooper(4)
        }

        assertEquals(AppScreen.CHECKOUT, viewModel.currentScreen.value)
        assertEquals(android.net.Uri.fromFile(prePersistedFile).toString(), viewModel.pendingSharedReceipt.value?.receiptUri)
        assertEquals(1, sharedDir.listFiles()?.size)
    }

    @Test
    fun security_longPressHomeOdiyaLogoDoesNotOpenAdminControlRoom_andPublicSignupNeverGrantsAdmin() = runBlocking {
        viewModel.navigateToHome()
        pumpLooper(2)

        composeRule.setContent {
            MyApplicationTheme {
                HomeScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_brand_logo_box").assertIsDisplayed()
        composeRule.onNodeWithTag("home_brand_logo_box").performTouchInput { longClick() }
        composeRule.waitForIdle()

        assertEquals(AppScreen.HOME, viewModel.currentScreen.value)
        assertFalse(viewModel.isAdminUnlocked.value)

        // Public customer signup containing "admin" must NEVER set isAdmin = true
        var signupOk = false
        viewModel.signUp(
            name = "Odiya Admin Tester",
            pass = "custpass123",
            phone = "+2348091234567",
            address = "Lagos",
            onSuccess = { signupOk = true },
            onError = {}
        )
        repeat(15) {
            if (signupOk) return@repeat
            pumpLooper(4)
        }
        assertTrue(signupOk)
        assertFalse(viewModel.currentCustomer.value?.isAdmin == true)
        assertFalse(viewModel.isAdminUnlocked.value)

        // Admin sign-in via Sign In portal with admin identifier (shoppapp-admin / legacy odiya-admin) works cleanly
        viewModel.signOut()
        pumpLooper(2)
        var adminSignInOk = false
        viewModel.signIn(
            phoneOrEmail = "shoppapp-admin",
            pass = viewModel.adminPassword.value,
            onSuccess = { adminSignInOk = true },
            onError = {}
        )
        repeat(10) {
            if (adminSignInOk) return@repeat
            pumpLooper(3)
        }
        assertTrue(adminSignInOk)
        assertTrue(viewModel.isAdminUnlocked.value)
        assertEquals(AppScreen.ADMIN_CONTROL_ROOM, viewModel.currentScreen.value)
    }

    @Test
    fun security_newAdminEntryPointsInAuthScreenOpenLockedAdminControlRoom() {
        runBlocking {
            viewModel.lockAdmin()
            viewModel.openCustomerAccountShortcut()
            pumpLooper(2)
        }

        composeRule.setContent {
            MyApplicationTheme {
                AuthScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        // 1. Long-press on "ODIYA App Version" card opens locked Admin Control Room
        composeRule.onNodeWithTag("auth_installed_version_badge")
            .performScrollTo()
            .assertIsDisplayed()
            .performTouchInput { longClick() }
        composeRule.waitForIdle()

        assertEquals(AppScreen.ADMIN_CONTROL_ROOM, viewModel.currentScreen.value)
        assertFalse(viewModel.isAdminUnlocked.value)

        // 2. "Admin Control Room" vault button in Sign-In tab opens locked Admin Control Room
        runBlocking {
            viewModel.navigateTo(AppScreen.AUTH)
            pumpLooper(2)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("account_menu_welcome").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_admin_vault_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        assertEquals(AppScreen.ADMIN_CONTROL_ROOM, viewModel.currentScreen.value)
        assertFalse(viewModel.isAdminUnlocked.value)
    }

    @Test
    fun checkout_clipboardCopiesAccountAndAmountWithInstruction_andPosAllowsOptionalReceiptSubmission() {
        runBlocking {
            viewModel.updateStoreProfile(
                viewModel.storeProfile.value.copy(
                    opayAccountNumber = "9630123456",
                    opayAccountName = "Shoppapp Enterprise"
                ),
                syncToCloud = false
            )
            val sampleProduct = viewModel.allProducts.value.first()
            viewModel.addToCart(sampleProduct) { _, _ -> }
            viewModel.saveCustomerDeliveryInfo("Tunde Ade", "08011223344", "15 Lekki Phase 1, Lagos")
            pumpLooper(5)
        }

        composeRule.setContent {
            MyApplicationTheme {
                com.example.ui.screens.CheckoutScreen(viewModel = viewModel)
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

        composeRule.onNodeWithTag("checkout_mode_a_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_online_boxes_row").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_online_box_saved_cards").assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_mode_a_virtual_account").assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_mode_a_card_ussd").assertIsDisplayed()
        // Mode B must NOT be visible while Pay Now Online is selected
        composeRule.onNodeWithTag("checkout_mode_b_section").assertDoesNotExist()
        composeRule.onNodeWithTag("checkout_arrival_boxes_row").assertDoesNotExist()
        composeRule.onNodeWithTag("checkout_cashless_summary_card").performScrollTo().assertIsDisplayed()

        // Zero manual transfer receipt upload controls
        composeRule.onNodeWithTag("upload_receipt_picker_button").assertDoesNotExist()
        composeRule.onNodeWithTag("upload_receipt_pdf_button").assertDoesNotExist()

        // Switch to Payment on Arrival (Tunde Ade is in Lagos & cart qualifies)
        composeRule.onNodeWithTag("checkout_payment_group_arrival")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        // Pay Now Online boxes must now be hidden
        composeRule.onNodeWithTag("checkout_mode_a_section").assertDoesNotExist()
        composeRule.onNodeWithTag("checkout_online_boxes_row").assertDoesNotExist()
        // Only Pickup Station & Doorstep Delivery boxes shown side by side
        composeRule.onNodeWithTag("checkout_arrival_boxes_row").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_arrival_box_pickup_station").assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_arrival_box_doorstep").assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_arrival_saved_card_fallback").performScrollTo().assertIsDisplayed()

        // Select Mode B Doorstep One-Time Virtual Account
        composeRule.onNodeWithTag("checkout_mode_b_virtual_account")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("send_orders_and_receipt_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        runBlocking { pumpLooper(8) }

        composeRule.onNodeWithText("ORDER DECLINED").assertDoesNotExist()
        composeRule.onNodeWithTag("confirmation_categorical_title")
            .assertTextContains("ORDER SUBMISSION RECEIVED, AWAITING PICKUP STATION PAYMENT", substring = true)
        composeRule.onNodeWithTag("confirmation_categorical_subtitle")
            .assertTextContains("Awaiting digital payment at Pickup Station", substring = true)
        assertTrue(viewModel.allOrders.value.any {
            it.paymentMethod == PaymentMethod.CASH_ON_DELIVERY &&
                it.cashlessPaymentMode == com.example.data.model.CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT &&
                it.customerName == "Tunde Ade"
        })
    }

    @Test
    fun adminControlRoom_singleClickOnAnyScrollableTabOpensAndExitsFullScreen() {
        runBlocking {
            assertTrue(viewModel.verifyAdminPassword(viewModel.adminPassword.value))
            pumpLooper(4)
        }

        composeRule.setContent {
            MyApplicationTheme {
                AdminControlRoomScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        val expectedTabs = listOf(
            "admin_live_catalog_uploads_tab" to "Live Store Catalog Cloud Uploads",
            "admin_customer_order_file_tab" to "Customer Order Files",
            "admin_payment_receipts_tab" to "Payment Receipts",
            "admin_sales_analytics_tab" to "Sales Analytics",
            "admin_supabase_cloud_tab" to "Supabase Cloud",
            "admin_delivery_options_tab" to "Delivery Options",
            "admin_promo_activation_tab" to "Promo Activation",
            "admin_pre_orders_tab" to "Pre-Orders",
            "admin_store_security_tab" to "Store & Security",
            "admin_partners_hub_tab" to "Partners",
            "admin_returns_support_tab" to "Returns, Reviews & Support",
            "admin_live_call_tab" to "Live Audio/Video",
            "admin_expiry_low_stock_tab" to "Expiry & Low Stock",
            "admin_add_new_products_tab" to "Add New Products"
        )

        expectedTabs.forEach { (tabTag, titlePrefix) ->
            composeRule.onNodeWithTag(tabTag)
                .performScrollTo()
                .performClick()
            composeRule.waitForIdle()

            assertTrue(viewModel.isFullScreen.value)
            composeRule.onNodeWithTag("admin_fullscreen_header").assertIsDisplayed()
            composeRule.onNodeWithTag("admin_fullscreen_title")
                .assertTextContains(titlePrefix, substring = true)

            composeRule.onNodeWithTag("admin_exit_fullscreen_button").performClick()
            composeRule.waitForIdle()
            assertFalse(viewModel.isFullScreen.value)
        }
    }

    @Test
    fun cartScreen_narrowPhoneShowsFullProceedToPaymentPageWithoutTruncation() {
        runBlocking {
            val sampleProduct = viewModel.allProducts.value.first()
            viewModel.addToCart(sampleProduct) { _, _ -> }
            pumpLooper(4)
        }

        composeRule.setContent {
            MyApplicationTheme {
                Box(modifier = Modifier.width(340.dp)) {
                    CartScreen(viewModel = viewModel)
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("proceed_to_checkout_button")
            .assertIsDisplayed()
            .assertTextContains("Proceed to Payment Page", substring = false)
    }

    @Test
    fun productVariantModel_supportsColorImagesBrandVariantsAndSummaryFormat() {
        val variants = listOf(
            ProductVariantPrice(
                brand = "Nike",
                size = "42",
                colorName = "Red",
                amount = 45000.0,
                colorHex = "#EF4444",
                imageUrl = "https://cdn.example.com/shoe_red.jpg"
            ),
            ProductVariantPrice(
                brand = "Adidas",
                size = "43",
                colorName = "Crimson",
                amount = 52000.0,
                colorHex = "#DC2626",
                imageUrl = "https://cdn.example.com/shoe_crimson.jpg"
            )
        )
        val encoded = ProductVariantPrice.encodeListToJson(variants)
        val decoded = ProductVariantPrice.decodeListFromJson(encoded)
        assertEquals(2, decoded.size)
        assertEquals("https://cdn.example.com/shoe_red.jpg", decoded[0].imageUrl)
        assertEquals("https://cdn.example.com/shoe_crimson.jpg", decoded[1].imageUrl)

        val product = Product(
            id = "p_color_brand_1",
            title = "Runner Pro",
            category = "Shoes",
            brand = "Nike",
            availableBrands = listOf("Nike", "Adidas"),
            availableSizes = listOf("42", "43"),
            availableColors = listOf(
                ProductColor("Red", "#EF4444"),
                ProductColor("Crimson", "#DC2626")
            ),
            basePrice = 45000.0,
            stockQuantity = 10,
            imageUrl = "https://cdn.example.com/shoe_base.jpg",
            description = "Pro runner",
            variantPrices = decoded
        )

        assertEquals(
            "https://cdn.example.com/shoe_red.jpg",
            product.resolveColorImageUrl("Red", "Nike", "42")
        )
        assertEquals(
            "https://cdn.example.com/shoe_crimson.jpg",
            product.resolveColorImageUrl("Crimson", "Adidas", "43")
        )
        assertEquals(1, product.variantsForBrand("Adidas").size)
        assertEquals(
            "(Adidas/Crimson, 43, ₦52,000)",
            product.formatVariantSummary("Adidas", "Crimson", "43", "₦52,000")
        )
    }

    @Test
    fun catalogCard_clickColorDotUpdatesDisplayedColorAndPrice() {
        val multiColorProduct = Product(
            id = "p_catalog_multi_1",
            title = "Studio Sneaker",
            category = "Shoes",
            brand = "Nike",
            availableBrands = listOf("Nike", "Adidas"),
            availableSizes = listOf("42", "43"),
            availableColors = listOf(
                ProductColor("Red", "#EF4444"),
                ProductColor("Crimson", "#DC2626")
            ),
            basePrice = 45000.0,
            stockQuantity = 12,
            imageUrl = "https://cdn.example.com/sneaker_red.jpg",
            description = "Multi color sneaker",
            variantPrices = listOf(
                ProductVariantPrice("Nike", "42", "Red", 45000.0, "#EF4444", "https://cdn.example.com/sneaker_red.jpg"),
                ProductVariantPrice("Nike", "42", "Crimson", 52000.0, "#DC2626", "https://cdn.example.com/sneaker_crimson.jpg")
            )
        )

        composeRule.setContent {
            MyApplicationTheme {
                ProductStandardCard(
                    product = multiColorProduct,
                    onClick = {},
                    onAddToCart = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("card_active_color_badge_${multiColorProduct.id}", useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText("Red", substring = false, useUnmergedTree = true)
            .assertIsDisplayed()

        composeRule.onNodeWithTag("card_color_dot_${multiColorProduct.id}_Crimson", useUnmergedTree = true)
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Crimson", substring = false, useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText("₦52,000", substring = false, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun productDetailScreen_selectingBrandDisplaysBrandColorSizeAmountAndSwitchesColor() {
        val multiColorProduct = Product(
            id = "p_catalog_multi_2",
            title = "Studio Sneaker Detail",
            category = "Shoes",
            brand = "Nike",
            availableBrands = listOf("Nike", "Adidas"),
            availableSizes = listOf("42", "43"),
            availableColors = listOf(
                ProductColor("Red", "#EF4444"),
                ProductColor("Crimson", "#DC2626")
            ),
            basePrice = 45000.0,
            stockQuantity = 12,
            imageUrl = "https://cdn.example.com/sneaker_red.jpg",
            description = "Multi color sneaker",
            variantPrices = listOf(
                ProductVariantPrice("Nike", "42", "Red", 45000.0, "#EF4444", "https://cdn.example.com/sneaker_red.jpg"),
                ProductVariantPrice("Adidas", "43", "Crimson", 52000.0, "#DC2626", "https://cdn.example.com/sneaker_crimson.jpg")
            )
        )

        runBlocking {
            viewModel.openProductDetails(multiColorProduct)
            pumpLooper(2)
        }

        composeRule.setContent {
            MyApplicationTheme {
                ProductDetailScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("detail_brand_chip_Adidas")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("detail_brand_variants_display")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onAllNodesWithText("(Adidas/Crimson, 43, ₦52,000)", substring = true, useUnmergedTree = true)
            .onFirst()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("detail_selected_variant_format", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("detail_active_color_image_badge", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onAllNodesWithText("Adidas/Crimson", substring = true, useUnmergedTree = true)
            .onFirst()
            .assertIsDisplayed()
    }

    @Test
    fun sharedReceiptHelper_ingestsWordDocDocxAndPdfInvoicesIntoCheckoutPreviewImages() = runBlocking {
        val sampleProduct = viewModel.allProducts.value.first()
        viewModel.addToCart(sampleProduct) { _, _ -> }
        pumpLooper(4)

        val testOrder = Order(
            orderId = "ORD-WORDPDF1",
            customerId = "CUST-1",
            customerName = "Ngozi Eze",
            customerEmail = "ngozi@example.com",
            customerPhone = "08034567890",
            deliveryAddress = "12 Wuse II, Abuja",
            itemsSummary = "${sampleProduct.title} x1",
            totalAmount = 18500.0,
            paymentMethod = PaymentMethod.MONIEPOINT,
            paymentAccount = "Moniepoint: 5012345678",
            paymentReference = "MONIE-REF-991122",
            senderName = "Ngozi Eze"
        )

        // 1. HTML-Word (.doc) invoice ingestion extracts metadata & produces viewable JPEG slip
        val docUri = com.example.util.WordInvoiceExporter.generateAndGetUri(app, testOrder, StoreProfileConfig())
        assertNotNull(docUri)
        val wordIngested = com.example.util.SharedReceiptHelper.ingestReceiptUri(
            context = app,
            sourceUri = docUri!!,
            mimeTypeHint = "application/msword"
        )
        assertNotNull(wordIngested)
        assertEquals("WORD", wordIngested!!.sourceFormat)
        val wordImgFile = java.io.File(wordIngested.displayImageUri.path!!)
        assertTrue(wordImgFile.exists() && wordImgFile.length() > 500L)

        // 2. OOXML Word (.docx) ZIP ingestion extracts document.xml & produces viewable JPEG slip
        val docxFile = java.io.File(app.cacheDir, "merchant_sample.docx")
        java.util.zip.ZipOutputStream(docxFile.outputStream()).use { zos ->
            zos.putNextEntry(java.util.zip.ZipEntry("word/document.xml"))
            val xml = """
                <w:document><w:body>
                <w:p><w:r><w:t>PalmPay Transaction Receipt</w:t></w:r></w:p>
                <w:p><w:r><w:t>Amount: ₦42,500</w:t></w:r></w:p>
                <w:p><w:r><w:t>Sender Name: Ibrahim Bello</w:t></w:r></w:p>
                <w:p><w:r><w:t>Session ID: PALM-77889900</w:t></w:r></w:p>
                </w:body></w:document>
            """.trimIndent()
            zos.write(xml.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        val docxIngested = com.example.util.SharedReceiptHelper.ingestReceiptUri(
            context = app,
            sourceUri = android.net.Uri.fromFile(docxFile),
            mimeTypeHint = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        )
        assertNotNull(docxIngested)
        assertEquals("WORD", docxIngested!!.sourceFormat)
        assertEquals(PaymentMethod.PALMPAY, docxIngested.parsedText.detectedPaymentMethod)
        assertEquals("Ibrahim Bello", docxIngested.parsedText.extractedSender)
        assertEquals("PALM-77889900", docxIngested.parsedText.extractedReference)

        // 3. Incoming share via handleIncomingSharedReceipt with Word file routes to Checkout
        viewModel.handleIncomingSharedReceipt(
            context = app,
            streamUris = listOf(android.net.Uri.fromFile(docxFile)),
            mimeTypeHint = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            sharedText = null,
            sharedSubject = "PalmPay Word Receipt"
        ) {}
        repeat(20) {
            if (viewModel.pendingSharedReceipt.value?.extractedReference == "PALM-77889900" &&
                viewModel.currentScreen.value == AppScreen.CHECKOUT
            ) return@repeat
            pumpLooper(4)
        }
        assertEquals(AppScreen.CHECKOUT, viewModel.currentScreen.value)
        assertEquals("PALM-77889900", viewModel.pendingSharedReceipt.value?.extractedReference)
        assertTrue(viewModel.pendingSharedReceipt.value?.receiptUri?.startsWith("file://") == true)
    }

    @Test
    fun cashlessCheckout_modeSwitchingAndEligibilityBannerWorkWithZeroReceiptDialogs() {
        runBlocking {
            val sampleProduct = viewModel.allProducts.value.first()
            viewModel.addToCart(sampleProduct) { _, _ -> }
            viewModel.saveCustomerDeliveryInfo("Adaobi Nwosu", "08099887766", "14 Victoria Island, Lagos")
            pumpLooper(5)
        }

        composeRule.setContent {
            MyApplicationTheme {
                com.example.ui.screens.CheckoutScreen(viewModel = viewModel)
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

        composeRule.onNodeWithTag("direct_portal_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("checkout_upload_receipt_box").assertDoesNotExist()

        composeRule.onNodeWithTag("checkout_online_box_saved_cards")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("checkout_saved_cards_section")
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.onNodeWithTag("checkout_mode_a_card_ussd")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("paystack_save_card_switch")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        // Mode B is hidden while Pay Now Online is selected
        composeRule.onNodeWithTag("checkout_mode_b_qr_link").assertDoesNotExist()

        composeRule.onNodeWithTag("checkout_payment_group_arrival")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        // Mode A is hidden while Payment on Arrival is selected
        composeRule.onNodeWithTag("checkout_mode_a_card_ussd").assertDoesNotExist()
        composeRule.onNodeWithTag("pay_on_arrival_eligibility_banner")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_arrival_box_pickup_station")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("checkout_mode_b_qr_link")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("send_orders_and_receipt_button")
            .performScrollTo()
            .assertTextContains("Pickup Station QR / SMS Link", substring = true)
    }

    @Test
    fun paystackCardConfiguration_andCallbackSanitization_blocksSupabaseRedirect() {
        assertEquals(
            "depros://paystack-callback",
            com.example.data.remote.PaystackGatewayService.sanitizeAndroidCallbackUrl(
                "https://xyzcompany.supabase.co/functions/v1/paystack-webhook"
            )
        )
        assertEquals(
            "depros://paystack-callback",
            com.example.data.remote.PaystackGatewayService.sanitizeAndroidCallbackUrl(
                "https://supabase.com/dashboard/project/abc"
            )
        )
        assertEquals(
            "depros://paystack-callback",
            com.example.data.remote.PaystackGatewayService.sanitizeAndroidCallbackUrl("")
        )
        assertEquals(
            "depros://paystack-callback",
            com.example.data.remote.PaystackGatewayService.sanitizeAndroidCallbackUrl("depros://paystack-callback")
        )

        val cardOnlyChannels = viewModel.paystackGateway.resolvePaystackChannels(
            channelMode = com.example.data.model.PaystackPaymentChannelMode.CARD_ONLY,
            cardPaymentEnabled = true,
            preferredChannelsCsv = "card,bank,ussd,bank_transfer"
        )
        assertEquals(listOf("card"), cardOnlyChannels)

        val cardAndTransferChannels = viewModel.paystackGateway.resolvePaystackChannels(
            channelMode = com.example.data.model.PaystackPaymentChannelMode.CARD_AND_TRANSFER,
            cardPaymentEnabled = true,
            preferredChannelsCsv = "card,bank,ussd,bank_transfer"
        )
        assertEquals(listOf("card", "bank_transfer", "bank"), cardAndTransferChannels)

        val allChannels = viewModel.paystackGateway.resolvePaystackChannels(
            channelMode = com.example.data.model.PaystackPaymentChannelMode.ALL_CHANNELS,
            cardPaymentEnabled = true,
            preferredChannelsCsv = "bank,ussd"
        )
        assertTrue(allChannels.containsAll(listOf("card", "bank", "bank_transfer", "ussd", "qr")))
        val sqlSchema = com.example.data.remote.SupabaseSyncService().generateSupabaseSqlSchema()
        assertTrue(sqlSchema.contains("card,bank,bank_transfer,ussd,qr,payattitude"))
        assertTrue(sqlSchema.contains("customer_email TEXT DEFAULT ''"))
        assertTrue(sqlSchema.contains("payment_mode TEXT DEFAULT 'ALL_CHANNELS'"))

        viewModel.updateStoreProfile(
            viewModel.storeProfile.value.copy(
                paystackCallbackUrl = "https://demo.supabase.co/auth/v1/callback",
                paystackCardPaymentEnabled = true,
                paystackAcceptedCardBrands = "Mastercard, Verve, Visa"
            ),
            syncToCloud = false
        )
        assertEquals("depros://paystack-callback", viewModel.storeProfile.value.paystackCallbackUrl)
        assertTrue(viewModel.storeProfile.value.paystackCardPaymentEnabled)
        assertEquals("Mastercard, Verve, Visa", viewModel.storeProfile.value.paystackAcceptedCardBrands)

        assertEquals(
            "customer.07012345678@shoppapp.store",
            com.example.data.remote.PaystackGatewayService.formatShoppappCustomerEmail("07012345678")
        )
        assertEquals(
            "customer.07012345678@shoppapp.store",
            com.example.data.remote.PaystackGatewayService.formatShoppappCustomerEmail("+234 701 234 5678")
        )
        assertEquals(
            "customer.07012345678@shoppapp.store",
            viewModel.paystackGateway.buildCustomerReceiptEmail(
                customerPhone = "07012345678",
                supportEmail = "orders@shoppapp.store",
                reference = "PSKODY-123"
            )
        )
    }

    @Test
    fun opayMoniepointPalmpay_pdfAndWordReceipts_autoPasteIntoCheckoutEvenAfterPriorPaystackOrder() {
        runBlocking {
            val sampleProduct = viewModel.allProducts.value.first()
            viewModel.addToCart(sampleProduct) { _, _ -> }
            viewModel.saveCustomerDeliveryInfo("Chidi Okeke", "08033445566", "22 Allen Avenue, Ikeja, Lagos")
            pumpLooper(5)

            // Seed a prior Paystack order + active paystackCheckoutState before the customer switches to OPay/Moniepoint/PalmPay
            viewModel.initiatePaystackCheckout(
                customerName = "Chidi Okeke",
                customerPhone = "08033445566",
                deliveryAddress = "22 Allen Avenue, Ikeja, Lagos",
                senderName = "Chidi Okeke",
                deliveryConditionTitle = "Standard Delivery",
                deliveryFeeAmount = 2500.0,
                paymentChannelMode = com.example.data.model.PaystackPaymentChannelMode.CARD_ONLY,
                onReadyToOpenUrl = { _, _, _ -> },
                onFailure = {}
            )
            pumpLooper(6)
        }

        // Verify all 3 merchant banks (PalmPay PDF, Moniepoint Word, OPay PDF) paste cleanly into Checkout upload box even when paystackCheckoutState had an order
        val combinations = listOf(
            Triple(PaymentMethod.PALMPAY, "PDF", "${PaymentMethod.PALMPAY.title} (PDF)"),
            Triple(PaymentMethod.PALMPAY, "WORD", "${PaymentMethod.PALMPAY.title} (WORD)"),
            Triple(PaymentMethod.MONIEPOINT, "PDF", "${PaymentMethod.MONIEPOINT.title} (PDF)"),
            Triple(PaymentMethod.OPAY, "WORD", "${PaymentMethod.OPAY.title} (WORD)")
        )

        runBlocking {
            combinations.forEachIndexed { idx, (method, fmt, expectedLabel) ->
                var callbackOk = false
                viewModel.generateAndAttachMerchantPortalReceipt(
                    context = app,
                    format = fmt,
                    paymentMethod = method,
                    accountNumber = "9012345678",
                    accountName = "ODIYA STORE",
                    customerName = "Chidi Okeke",
                    customerPhone = "08033445566",
                    deliveryAddress = "22 Allen Avenue, Ikeja, Lagos",
                    payableAmount = 25000.0,
                    senderName = "Chidi Okeke",
                    paymentReference = "MCH-${method.name}-$idx"
                ) { ok, _ -> callbackOk = ok }
                repeat(30) {
                    if (callbackOk && viewModel.pendingSharedReceipt.value?.sourceAppLabel == expectedLabel) return@repeat
                    pumpLooper(4)
                }
                assertTrue("Expected $expectedLabel callback success", callbackOk)
                assertEquals(expectedLabel, viewModel.pendingSharedReceipt.value?.sourceAppLabel)
                assertEquals(method, viewModel.pendingSharedReceipt.value?.detectedPaymentMethod)
                assertEquals("", viewModel.paystackCheckoutState.value.orderId)
                assertTrue(viewModel.pendingSharedReceipt.value?.receiptUri?.startsWith("file://") == true)
            }
        }
    }

    @Test
    fun checkoutAndHelpSupport_displayOfficialPaymentAccountsPaystackAndCardPrivacyPolicy() {
        runBlocking {
            val sampleProduct = viewModel.allProducts.value.first()
            viewModel.addToCart(sampleProduct) { _, _ -> }
            viewModel.saveCustomerDeliveryInfo("Amaka Obi", "08011223344", "5 Adeola Odeku, Lagos")
            pumpLooper(5)
        }

        composeRule.setContent {
            MyApplicationTheme {
                com.example.ui.screens.CheckoutScreen(viewModel = viewModel)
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

        composeRule.onNodeWithTag("checkout_merchant_instruction_card")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("CHOOSE THE RIGHT PAYMENT RAIL", substring = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_mode_a_virtual_account")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_mode_a_admin_conventional")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_mode_a_card_ussd")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("paystack_save_card_switch")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_mode_b_virtual_account")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_mode_b_qr_link")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun helpSupport_privacyPolicyDisclosesPaystackCardUsage() {
        composeRule.setContent {
            MyApplicationTheme {
                HelpSupportScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Privacy & Terms", substring = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Card & Gateway Payments via Paystack", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Mastercard, Verve, Visa", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun completedOrderReceipt_resetsCleanlyWhenAddingNewItem_soNewOrderDoesNotRequireAppRestart() {
        val products = viewModel.allProducts.value
        val firstProduct = products.first()
        val secondProduct = products.drop(1).firstOrNull() ?: firstProduct

        // First order completes via Paystack verification
        var firstOrder: Order? = null
        runBlocking {
            viewModel.addToCart(firstProduct) { _, _ -> }
            viewModel.saveCustomerDeliveryInfo("Tunde Adebayo", "08022334455", "14 Marina, Lagos")
            pumpLooper(5)
            viewModel.placeOrder(
                customerName = "Tunde Adebayo",
                customerEmail = "customer.08022334455@odiya.store",
                customerPhone = "08022334455",
                deliveryAddress = "14 Marina, Lagos",
                paymentMethod = PaymentMethod.PAYSTACK,
                paymentAccountOrTerminal = "Paystack Merchant",
                paymentReference = "PSKODY-RESET-001",
                senderName = "Tunde Adebayo",
                deliveryConditionTitle = "Standard Delivery",
                deliveryFeeAmount = 1500.0,
                onSuccess = { firstOrder = it },
                onFailure = {}
            )
            pumpLooper(6)
        }
        val placed = firstOrder ?: error("Expected first order")
        viewModel.recordOrderCreditAlertReceived(placed.orderId, "Paystack Verified (card • PSKODY-RESET-001)")
        runBlocking { pumpLooper(6) }

        // Customer returns Home, adds another product, and navigates back to Checkout WITHOUT restarting the app
        viewModel.completeAndResetCheckoutReceiptSession()
        viewModel.addToCart(secondProduct) { _, _ -> }
        viewModel.navigateTo(AppScreen.CHECKOUT)
        runBlocking { pumpLooper(4) }

        composeRule.setContent {
            MyApplicationTheme {
                com.example.ui.screens.CheckoutScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        // Checkout must open on Step 1 (Delivery Conditions), NOT the old Order & Payment Confirmation Receipt
        composeRule.onNodeWithTag("payment_confirmed_status_card").assertDoesNotExist()
        composeRule.onNodeWithText("Proceed with Delivery", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        assertEquals("", viewModel.paystackCheckoutState.value.orderId)
        assertFalse(viewModel.paystackCheckoutState.value.isVerifiedPaid)
    }

    @Test
    fun receiptSubmission_staysPendingWithoutConfirmedTick_untilCreditConfirmationPromotesToConfirmed() {
        val sampleProduct = viewModel.allProducts.value.first()
        var pendingOrder: Order? = null
        runBlocking {
            viewModel.addToCart(sampleProduct) { _, _ -> }
            viewModel.saveCustomerDeliveryInfo("Ngozi Okafor", "07033445566", "12 New Haven, Enugu")
            pumpLooper(5)
            viewModel.placeOrder(
                customerName = "Ngozi Okafor",
                customerEmail = "customer.07033445566@odiya.store",
                customerPhone = "07033445566",
                deliveryAddress = "12 New Haven, Enugu",
                paymentMethod = PaymentMethod.OPAY,
                paymentAccountOrTerminal = "OPay: 9012345678 (ODIYA)",
                paymentReference = "OPAY-PEND-771",
                senderName = "Ngozi Okafor",
                deliveryConditionTitle = "Standard Delivery",
                deliveryFeeAmount = 1500.0,
                receiptImageUrl = "file:///tmp/opay_receipt.jpg",
                onSuccess = { pendingOrder = it },
                onFailure = {}
            )
            pumpLooper(6)
        }
        val ord = pendingOrder ?: error("Expected pending order")
        assertEquals(OrderStatus.PENDING_VERIFICATION, ord.status)
        assertFalse(ord.isCreditAlertConfirmed)
        assertEquals(CreditVerificationStatus.PENDING_CREDIT, ord.creditVerificationStatus)

        // Verify stepper does NOT show Confirmed as completed before ODIYA is credited
        composeRule.setContent {
            MyApplicationTheme {
                com.example.ui.components.OrderProgressStepper(
                    status = ord.status,
                    creditVerificationStatus = ord.creditVerificationStatus
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("order_stepper_step_0_completed").assertIsDisplayed()
        composeRule.onNodeWithTag("order_stepper_step_1_pending").assertIsDisplayed()
        composeRule.onNodeWithTag("order_stepper_step_1_completed").assertDoesNotExist()

        // Once Paystack / Supabase / Bank credit alert confirms ODIYA is credited:
        // Status promotes automatically to CONFIRMED + Admin Payment Confirmed turns ON
        viewModel.recordOrderCreditAlertReceived(ord.orderId, "Paystack Verified (bank • PSKODY-771)")
        runBlocking { pumpLooper(8) }

        val updated = viewModel.allOrders.value.first { it.orderId == ord.orderId }
        assertEquals(OrderStatus.CONFIRMED, updated.status)
        assertTrue(updated.isCreditAlertConfirmed)
        assertEquals(CreditVerificationStatus.CONFIRMED_CREDITED, updated.creditVerificationStatus)
    }

    @Test
    fun brandSplash_coversBottomNavigationBarOnLaunchUntilDismissed() {
        composeRule.setContent {
            MyApplicationTheme {
                DeprosApp(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        // During launch splash, bottom shortcut bar must NOT render uncovered over/around the splash
        composeRule.onNodeWithTag("fullscreen_brand_splash").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_nav_bar").assertDoesNotExist()

        // Tapping splash enters the storefront and reveals bottom shortcuts cleanly
        composeRule.onNodeWithTag("fullscreen_brand_splash").performClick()
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("bottom_nav_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_home").assertIsDisplayed()
    }

    @Test
    fun customerNotificationBadge_showsFigureAndTickGoodOnBottomAccountShortcut() {
        runBlocking {
            com.example.util.ShopNotificationHelper.clearCustomerNotifications(app)
            com.example.util.ShopNotificationHelper.notifyPromoActivated(
                context = app,
                title = "Weekend Flash Sale",
                discountPercent = 20,
                category = "All"
            )
            com.example.util.ShopNotificationHelper.notifyOrderStatusChange(
                context = app,
                orderId = "ORD-BADGE-001",
                newStatus = OrderStatus.CONFIRMED
            )
            com.example.util.ShopNotificationHelper.notifyCustomerLiveMessage(
                context = app,
                senderName = "ODIYA Admin",
                messageText = "Your item is packed for delivery!",
                roomId = "room_badge_1"
            )
            pumpLooper(4)
        }
        viewModel.refreshCustomerNotifications()
        assertEquals(3, viewModel.customerNotificationCount.value)

        composeRule.setContent {
            MyApplicationTheme {
                DeprosApp(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        // Dismiss launch splash to inspect the bottom Customer shortcut badge
        composeRule.onNodeWithTag("fullscreen_brand_splash").performClick()
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_account", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("nav_account_notification_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("nav_account_tick_good", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("nav_account_badge_count", useUnmergedTree = true)
            .assertTextContains("3")

        // Marking all read clears the badge count cleanly
        viewModel.markAllCustomerNotificationsRead()
        runBlocking { pumpLooper(4) }
        composeRule.waitForIdle()
        assertEquals(0, viewModel.customerNotificationCount.value)
        composeRule.onNodeWithTag("nav_account_notification_badge", useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun appLinkAndQrCode_openOnSingleClick() {
        // Test 1: WebPortalExporter.openSingleClickLinkOrQr opens Direct App Link (depros://) directly in 1 click
        val shadowApp = Shadows.shadowOf(app)
        shadowApp.clearNextStartedActivities()
        val openedAppLink = com.example.util.WebPortalExporter.openSingleClickLinkOrQr(
            context = app,
            rawUrl = "depros://connect?sb_url=https%3A%2F%2Fdemo.supabase.co&sb_key=anon123"
        )
        assertTrue(openedAppLink)
        val startedAppIntent = shadowApp.nextStartedActivity
        assertNotNull(startedAppIntent)
        assertEquals(android.content.Intent.ACTION_VIEW, startedAppIntent.action)
        assertEquals("depros", startedAppIntent.data?.scheme)

        // Test 2: Single-clicking QR Code Box and Shareable Link card inside ShareAppDialog launches ACTION_VIEW immediately
        composeRule.setContent {
            MyApplicationTheme {
                com.example.ui.components.ShareAppDialog(
                    onDismiss = {},
                    viewModel = viewModel
                )
            }
        }
        composeRule.waitForIdle()

        fun extractViewIntent(started: android.content.Intent?): android.content.Intent? {
            if (started == null) return null
            if (started.action == android.content.Intent.ACTION_CHOOSER) {
                @Suppress("DEPRECATION")
                return started.getParcelableExtra(android.content.Intent.EXTRA_INTENT)
            }
            return started
        }

        shadowApp.clearNextStartedActivities()
        composeRule.onNodeWithTag("share_qr_code_box")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        val qrStartedIntent = extractViewIntent(shadowApp.nextStartedActivity)
        assertNotNull("Expected single click on QR code to launch ACTION_VIEW intent", qrStartedIntent)
        assertEquals(android.content.Intent.ACTION_VIEW, qrStartedIntent!!.action)

        shadowApp.clearNextStartedActivities()
        composeRule.onNodeWithTag("share_app_link_card")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        val linkStartedIntent = extractViewIntent(shadowApp.nextStartedActivity)
        assertNotNull("Expected single click on Shareable Link card to launch ACTION_VIEW intent", linkStartedIntent)
        assertEquals(android.content.Intent.ACTION_VIEW, linkStartedIntent!!.action)

        shadowApp.clearNextStartedActivities()
        composeRule.onNodeWithTag("share_direct_app_link_card")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        val directStartedIntent = shadowApp.nextStartedActivity
        assertNotNull("Expected single click on Direct App Link card to launch ACTION_VIEW intent", directStartedIntent)
        assertEquals(android.content.Intent.ACTION_VIEW, directStartedIntent.action)
        assertEquals("depros", directStartedIntent.data?.scheme)
    }
}
