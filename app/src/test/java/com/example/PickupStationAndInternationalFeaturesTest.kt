package com.example

import android.app.Application
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DeprosDatabase
import com.example.data.local.OrderEntity
import com.example.data.model.Order
import com.example.data.model.OrderPickupBatch
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PickupMilestoneStage
import com.example.data.model.PickupStation
import com.example.data.model.PickupStationPolicy
import com.example.ui.components.ChangeDeliveryAndPickupStationDialog
import com.example.ui.components.CustomerPreOrdersList
import com.example.ui.components.PickupStationConditionsAndReturnPolicyCard
import com.example.ui.screens.HomeScreen
import com.example.util.DeliveryZoneHelper
import com.example.util.PickupStationCountdownProcessor
import com.example.util.ShopNotificationHelper
import com.example.util.StoreCurrency
import com.example.util.WebPortalExporter
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PickupStationAndInternationalFeaturesTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var app: Application
    private lateinit var viewModel: MainViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("depros_admin_settings", android.content.Context.MODE_PRIVATE)
            .edit().clear().commit()
        app.getSharedPreferences("depros_shop_notifications", android.content.Context.MODE_PRIVATE)
            .edit().clear().commit()
        app.getSharedPreferences("depros_secure_vault", android.content.Context.MODE_PRIVATE)
            .edit().clear().commit()
        ShopNotificationHelper.refreshCustomerNotifications(app)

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

    private fun pumpLooper() = runBlocking {
        repeat(8) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(35)
        }
    }

    @Test
    fun eyeCarePanel_closesCleanlyViaDoneAndCloseButtons() {
        composeRule.setContent {
            HomeScreen(viewModel = viewModel)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_eye_care_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("eye_care_control_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("eye_care_done_button").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("eye_care_control_panel").fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("home_eye_care_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("eye_care_control_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("eye_care_close_button").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("eye_care_control_panel").fetchSemanticsNodes().size)
    }

    @Test
    fun preOrderUploadedImage_opensInAppZoomDialogAndClosesToSamePageWithoutSupabaseIntent() {
        val submitted = viewModel.submitPreOrderRequest(
            productName = "Custom Gown",
            brandName = "ODIYA Couture",
            category = "CLOTHES",
            photoUrl = "https://demo.supabase.co/storage/v1/object/public/shop-receipts/pre_1.jpg"
        )
        assertTrue(submitted)
        pumpLooper()
        val reqId = viewModel.preOrderRequests.value.first().id

        composeRule.setContent {
            CustomerPreOrdersList(viewModel = viewModel)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("preorder_item_media_$reqId").performClick()
        composeRule.waitForIdle()

        val externalIntent = Shadows.shadowOf(app).nextStartedActivity
        assertNull("Opening pre-order image must stay in-app without Supabase redirect", externalIntent)

        composeRule.onNodeWithTag("zoomable_image_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("zoom_dialog_close_button").performClick()
        composeRule.waitForIdle()

        assertEquals(0, composeRule.onAllNodesWithTag("zoomable_image_dialog").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("preorder_item_media_$reqId").assertIsDisplayed()
        assertNull("No external browser redirect should happen upon closing pre-order image", Shadows.shadowOf(app).nextStartedActivity)
    }

    @Test
    fun pickupStationNigeriaStates_adminCrud_andWorkingDayCountdownAutoCancel() {
        assertEquals(37, DeliveryZoneHelper.allNigeriaStates.size)
        assertTrue(DeliveryZoneHelper.allNigeriaStates.contains("Kano"))
        assertTrue(DeliveryZoneHelper.allNigeriaStates.contains("FCT Abuja"))

        viewModel.addOrUpdatePickupStation(
            state = "Kano",
            stationName = "ODIYA Sabon Gari Hub",
            address = "12 France Road, Kano",
            contactPhone = "+2348091112233"
        )
        viewModel.updatePickupLateFeeNaira(3500.0)
        assertEquals(3500.0, viewModel.pickupLateFeeNaira.value, 0.01)
        assertTrue(viewModel.pickupStations.value.any { it.state == "Kano" && it.stationName == "ODIYA Sabon Gari Hub" })

        val mondayCal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 4, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val mondayNextCal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 11, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val elapsedWorkingDays = PickupStationPolicy.countWorkingDaysElapsed(
            mondayCal.timeInMillis,
            mondayNextCal.timeInMillis
        )
        assertEquals(5, elapsedWorkingDays)

        val tenWorkingDaysAgoCal = Calendar.getInstance().apply {
            timeInMillis = System.currentTimeMillis()
            add(Calendar.DAY_OF_YEAR, -14)
        }
        val orderId = "ORD-PU-888"
        val dao = DeprosDatabase.getDatabase(app).dao()
        runBlocking {
            dao.insertOrder(
                OrderEntity(
                    orderId = orderId,
                    customerId = "cust-1",
                    customerName = "Musa Ibrahim",
                    customerEmail = "",
                    customerPhone = "08090001122",
                    deliveryAddress = "12 France Road, Kano",
                    itemsSummary = "2x Senator Set",
                    totalAmount = 60000.0,
                    profit = 9000.0,
                    paymentMethod = PaymentMethod.PAYSTACK.name,
                    paymentAccount = "Paystack One-Time Virtual Account",
                    paymentReference = "PSK-PU-888",
                    senderName = "Musa Ibrahim",
                    status = OrderStatus.CONFIRMED.name,
                    createdAt = tenWorkingDaysAgoCal.timeInMillis,
                    verificationNote = "Awaiting pickup"
                )
            )
        }
        val expiredBatch = OrderPickupBatch(
            batchOrderId = "$orderId-B1",
            parentOrderId = orderId,
            batchNumber = 1,
            stationId = "stn_kano",
            stationName = "ODIYA Sabon Gari Hub",
            stationState = "Kano",
            itemSummary = "2x Senator Set",
            amountNaira = 60000.0,
            milestoneStage = PickupMilestoneStage.READY_FOR_PICKUP,
            arrivedStationAtMillis = tenWorkingDaysAgoCal.timeInMillis
        )
        DeliveryZoneHelper.saveOrderPickupBatches(app, listOf(expiredBatch))

        runBlocking {
            PickupStationCountdownProcessor.evaluateAndNotifyAll(app)
        }
        val updatedBatch = DeliveryZoneHelper.loadOrderPickupBatches(app).first()
        assertEquals(PickupMilestoneStage.CANCELLED_UNCOLLECTED, updatedBatch.milestoneStage)

        val cancelledOrder = runBlocking { dao.getOrderById(orderId) }
        assertEquals(OrderStatus.CANCELLED.name, cancelledOrder?.status)

        val notifications = ShopNotificationHelper.customerNotifications.value
        assertTrue(notifications.any { it.body.contains("Order Cancelled, reorder products") || it.title.contains("Order Cancelled, reorder products") })
    }

    @Test
    fun multiBatchNotifications_andConditionsReturnPolicyCardRenderAccurately() {
        val baseOrder = Order(
            orderId = "ORD-MULTI-50",
            customerId = "cust-50",
            customerName = "Chidinma Eze",
            customerEmail = "",
            customerPhone = "08051112233",
            deliveryAddress = "Owerri Station",
            itemsSummary = "2x Sneakers, 1x Watch",
            totalAmount = 95000.0,
            paymentMethod = PaymentMethod.PAYSTACK,
            paymentAccount = "Paystack One-Time Virtual Account",
            paymentReference = "PSK-MULTI-50",
            senderName = "Chidinma Eze"
        )
        val stn = viewModel.selectedPickupStation.value
        val b1 = viewModel.createOrSplitOrderPickupBatch(baseOrder, 1, "Batch 1: Sneakers", 60000.0, stn)
        val b2 = viewModel.createOrSplitOrderPickupBatch(baseOrder, 2, "Batch 2: Watch", 35000.0, stn)
        assertEquals("ORD-MULTI-50-B1", b1.batchOrderId)
        assertEquals("ORD-MULTI-50-B2", b2.batchOrderId)

        val unreadBefore = ShopNotificationHelper.unreadCustomerNotificationCount.value
        viewModel.advancePickupBatchMilestone(b1.batchOrderId, PickupMilestoneStage.ARRIVED_AIRPORT) { _, _ -> }
        viewModel.advancePickupBatchMilestone(b1.batchOrderId, PickupMilestoneStage.PICKED_UP_BY_COURIER) { _, _ -> }
        viewModel.advancePickupBatchMilestone(b1.batchOrderId, PickupMilestoneStage.ARRIVED_WAREHOUSE_SORTING) { _, _ -> }
        viewModel.advancePickupBatchMilestone(b1.batchOrderId, PickupMilestoneStage.ARRIVED_PICKUP_STATION) { _, _ -> }
        viewModel.advancePickupBatchMilestone(b1.batchOrderId, PickupMilestoneStage.READY_FOR_PICKUP) { _, _ -> }
        val unreadAfter = ShopNotificationHelper.unreadCustomerNotificationCount.value
        assertTrue("All pickup station milestones must increment customer unread badge", unreadAfter >= unreadBefore + 5)

        composeRule.setContent {
            PickupStationConditionsAndReturnPolicyCard(
                lateFeeNaira = 2500.0,
                initiallyExpanded = true
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("pickup_station_conditions_policy_card").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("30 working days", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("24 hour", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("Paystack", substring = true).fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun internationalUpgrades_currencyFormatting_recentlyViewed_andWebPaginationWork() {
        viewModel.selectCurrency(StoreCurrency.USD)
        val usdPrice = viewModel.formatDisplayPrice(155000.0)
        assertTrue("USD price should start with $", usdPrice.startsWith("$"))

        val firstProduct = runBlocking { withTimeout(3000) { viewModel.allProducts.first { it.isNotEmpty() } } }.first()
        viewModel.openProductDetails(firstProduct)
        pumpLooper()
        val recent = runBlocking { withTimeout(3000) { viewModel.recentlyViewedProducts.first { it.isNotEmpty() } } }
        assertEquals(firstProduct.id, recent.firstOrNull()?.id)

        val html = WebPortalExporter.buildStorePortalHtml(
            sbUrl = "https://demo.supabase.co",
            sbKey = "anon_key",
            storeName = "ODIYA"
        )
        assertTrue(html.contains("loadMoreCatalogProducts"))
        assertTrue(html.contains("catalogLoadMoreBox"))
        assertTrue(html.contains("CATALOG_PAGE_SIZE = 100"))
        assertTrue(html.contains("oneTapOpenStrip"))
        assertTrue(html.contains("handleOneTapNativeOpen"))
        assertTrue(html.contains("const primaryNativeHref = isChromeAndroid ? androidIntentLink : customSchemeLink;"))
    }

    @Test
    fun homeLinkIcon_opensOneClickShareHero_andTopOpenButtonFiresViewIntent() {
        composeRule.setContent {
            HomeScreen(viewModel = viewModel)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_app_link_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("share_app_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("share_one_click_link_hero_card").assertIsDisplayed()

        val shadowApp = Shadows.shadowOf(app)
        shadowApp.clearNextStartedActivities()
        composeRule.onNodeWithTag("share_open_link_one_click_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        val launched = shadowApp.nextStartedActivity
        assertTrue("1-click open button must start ACTION_VIEW or chooser intent", launched != null)
    }

    @Test
    fun supabaseInstantPushNotifications_deliverDeduplicatedAndShowSupabaseInboxBanner() {
        ShopNotificationHelper.clearCustomerNotifications(app)

        var ok = false
        var msg = ""
        viewModel.sendCustomSupabasePushBroadcast(
            title = "Supabase Flash Deal",
            message = "Instant 25% off delivered over Supabase Realtime!",
            targetPhone = ""
        ) { success, resultMsg ->
            ok = success
            msg = resultMsg
        }
        assertTrue(ok)
        assertTrue(msg.contains("Supabase", ignoreCase = true))

        // Calling deliverSupabasePushNotification with same dedupKey must deduplicate
        ShopNotificationHelper.deliverSupabasePushNotification(
            context = app,
            id = "sb_push_dedup_1",
            dedupKey = "sb_dedup_key_test",
            title = "Order Confirmed via Supabase",
            body = "Paystack payment verified instantaneously.",
            category = "PAYMENT",
            referenceId = "ORD-SB-100"
        )
        ShopNotificationHelper.deliverSupabasePushNotification(
            context = app,
            id = "sb_push_dedup_1",
            dedupKey = "sb_dedup_key_test",
            title = "Order Confirmed via Supabase",
            body = "Paystack payment verified instantaneously.",
            category = "PAYMENT",
            referenceId = "ORD-SB-100"
        )

        val notifications = ShopNotificationHelper.customerNotifications.value
        assertEquals(1, notifications.count { it.dedupKey == "sb_dedup_key_test" })
        assertTrue(notifications.any { it.title == "Supabase Flash Deal" })

        val sqlScript = com.example.data.remote.SupabaseSyncService().generateSupabaseSqlSchema()
        assertTrue(sqlScript.contains("CREATE TABLE IF NOT EXISTS public.customer_notifications"))
        assertTrue(sqlScript.contains("ALTER PUBLICATION supabase_realtime ADD TABLE public.customer_notifications"))

        composeRule.setContent {
            com.example.ui.screens.CustomerInboxPage(viewModel = viewModel)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("customer_supabase_push_status_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("customer_sync_supabase_push_button").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Supabase", substring = true).fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun signupPickupStationSelection_andRelocationUpdatesAddressZoneAndPersistsAcrossSignIn() {
        val abujaStation = DeliveryZoneHelper.defaultPickupStations.first { it.id == "stn_abuja_wuse" }
        val enuguStation = DeliveryZoneHelper.defaultPickupStations.first { it.id == "stn_enugu_ind" }
        val lagosIkejaStation = DeliveryZoneHelper.defaultPickupStations.first { it.id == "stn_lagos_ikeja" }

        var signedUp = false
        var signUpErr = ""
        viewModel.signUp(
            name = "Amaka Okafor",
            pass = "OdiyaPass123",
            phone = "08031234567",
            address = "24 Aminu Kano Crescent, Wuse II, Abuja",
            preferredPickupStation = abujaStation,
            onSuccess = { signedUp = true },
            onError = { signUpErr = it }
        )
        pumpLooper()

        assertTrue("Expected signup to succeed, got: $signUpErr", signedUp)
        assertEquals("stn_abuja_wuse", viewModel.selectedPickupStation.value.id)
        assertEquals("zone_abuja", viewModel.selectedDeliveryZone.value.id)
        val initialDefaultAddr = viewModel.savedAddresses.value.firstOrNull { it.isDefault }
        assertEquals("stn_abuja_wuse", initialDefaultAddr?.pickupStationId)
        assertEquals("24 Aminu Kano Crescent, Wuse II, Abuja", initialDefaultAddr?.streetAddress)

        // Relocate to Enugu and update delivery address + pickup station
        var relocated = false
        var relocateMsg = ""
        viewModel.updateDeliveryAddressAndPickupStationForRelocation(
            newDeliveryAddress = "10 Okpara Avenue, Independence Layout, Enugu",
            newPickupStation = enuguStation
        ) { ok, msg ->
            relocated = ok
            relocateMsg = msg
        }
        pumpLooper()

        assertTrue("Relocation should succeed: $relocateMsg", relocated)
        assertEquals("10 Okpara Avenue, Independence Layout, Enugu", viewModel.currentCustomer.value?.deliveryAddress)
        assertEquals("10 Okpara Avenue, Independence Layout, Enugu", viewModel.savedDeliveryInfo.value.deliveryAddress)
        assertEquals("stn_enugu_ind", viewModel.selectedPickupStation.value.id)
        assertEquals("zone_south_east_south", viewModel.selectedDeliveryZone.value.id)
        val relocatedDefaultAddr = viewModel.savedAddresses.value.firstOrNull { it.isDefault }
        assertEquals("stn_enugu_ind", relocatedDefaultAddr?.pickupStationId)
        assertEquals("Enugu", relocatedDefaultAddr?.pickupStationState)

        // Sign out, switch active guest station, then sign back in and confirm relocated station restores
        viewModel.signOut()
        viewModel.selectPickupStation(lagosIkejaStation)
        assertEquals("stn_lagos_ikeja", viewModel.selectedPickupStation.value.id)

        var signedBackIn = false
        viewModel.signIn(
            phoneOrEmail = "08031234567",
            pass = "OdiyaPass123",
            onSuccess = { signedBackIn = true },
            onError = {}
        )
        pumpLooper()

        assertTrue("Expected customer signIn to succeed", signedBackIn)
        assertEquals("stn_enugu_ind", viewModel.selectedPickupStation.value.id)
    }

    @Test
    fun pickupStationDropdown_andChangeLocationDialog_allowSelectingStationAndSavingRelocation() {
        val abujaStation = DeliveryZoneHelper.defaultPickupStations.first { it.id == "stn_abuja_wuse" }
        var capturedAddress = ""
        var capturedStation: PickupStation? = null

        composeRule.setContent {
            ChangeDeliveryAndPickupStationDialog(
                initialFullName = "Amaka Okafor",
                initialPhone = "08031234567",
                initialAddress = "24 Wuse II, Abuja",
                stations = DeliveryZoneHelper.defaultPickupStations,
                initialStation = abujaStation,
                onDismiss = {},
                onConfirmRelocation = { _, _, newAddress, newStation ->
                    capturedAddress = newAddress
                    capturedStation = newStation
                }
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("relocation_delivery_pickup_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("relocation_address_input").performTextReplacement("55 Okpara Avenue, Enugu")
        composeRule.onNodeWithTag("relocation_pickup_station_dropdown").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("relocation_pickup_station_dropdown_item_stn_enugu_ind").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("confirm_relocation_save_button").performClick()
        composeRule.waitForIdle()

        assertEquals("55 Okpara Avenue, Enugu", capturedAddress)
        assertEquals("stn_enugu_ind", capturedStation?.id)
    }

    @Test
    fun comprehensiveOrderSubmissionNotification_includesAllOrderBatchConditionAndPaymentDetails() {
        ShopNotificationHelper.clearCustomerNotifications(app)
        val firstProduct = runBlocking { withTimeout(3000) { viewModel.allProducts.first { it.isNotEmpty() } } }.first()
        viewModel.addToCart(firstProduct)
        // Enable nationwide PoA coverage so Doorstep Pay-on-Arrival submission succeeds regardless of default limits
        viewModel.updatePayOnArrivalEligibilitySettings(
            minNaira = 0.0,
            maxNaira = 50_000_000.0,
            zonesCsv = "Abuja,Lagos,Port Harcourt,Rivers,Enugu,Kano"
        )
        pumpLooper()

        var submittedOrder: Order? = null
        var ok = false
        viewModel.startCashlessPaystackOrder(
            cashlessMode = com.example.data.model.CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT,
            customerName = "Adaeze Nwosu",
            customerEmail = "adaeze@example.com",
            customerPhone = "08035554433",
            deliveryAddress = "14 Admiralty Way, Lekki Phase 1, Lagos",
            deliveryZoneLabel = "Lagos",
            deliveryConditionTitle = "Express Same-Day Doorstep (Lagos Zone, 6–12 hrs)",
            deliveryFeeAmount = 3500.0,
            useWalletBalance = false
        ) { success, order, _, _ ->
            ok = success
            submittedOrder = order
        }
        pumpLooper()

        assertTrue("Expected Doorstep PoA order submission to succeed", ok)
        val oid = submittedOrder?.orderId.orEmpty()
        assertTrue(oid.isNotBlank())

        val notice = ShopNotificationHelper.customerNotifications.value.firstOrNull {
            it.title == "ORDER SUBMISSION RECEIVED AND CONFIRMED: $oid" ||
                it.title == "Order Submitted: $oid"
        }
        assertTrue("Comprehensive order submission notification must be recorded", notice != null)
        val body = notice!!.body
        assertTrue(body.contains("Adaeze Nwosu"))
        assertTrue(body.contains("08035554433"))
        assertTrue(body.contains(firstProduct.title))
        assertTrue(body.contains("14 Admiralty Way, Lekki Phase 1, Lagos"))
        assertTrue(body.contains("Express Same-Day Doorstep (Lagos Zone, 6–12 hrs)"))
        assertTrue(body.contains("Batch A (1 of 1)"))
        assertTrue(body.contains("Date of Arrival:"))
        assertTrue(body.contains("Countdown Pickup Timeline:"))
        assertTrue(body.contains("Generate Doorstep 1-Time Account"))

        // Also verify Doorstep QR / SMS Link payment process formatting
        val (qrTitle, qrBody) = ShopNotificationHelper.buildComprehensiveOrderSubmissionMessage(
            orderId = "ORD-QR-77",
            customerName = "Tunde Bakare",
            customerPhone = "08021113344",
            itemsSummary = "1x Leather Bag",
            amountText = "₦25,000",
            deliveryAddress = "9 Wuse II, Abuja [Delivery: Standard Doorstep (Abuja, 1–2 days) (₦2,000)]",
            deliveryCondition = "",
            isPickupStation = false,
            paymentProcessLabel = ShopNotificationHelper.formatPaymentProcessLabel("PAY_ON_ARRIVAL_QR_LINK")
        )
        assertTrue(qrTitle.contains("ORD-QR-77"))
        assertTrue(qrBody.contains("Doorstep QR / SMS Link"))
        assertTrue(qrBody.contains("Standard Doorstep (Abuja, 1–2 days) (₦2,000)"))
        assertTrue(qrBody.contains("9 Wuse II, Abuja"))
    }

    @Test
    fun pickupStationArrivalAndCountdownNotifications_includeChosenDeliveryConditionBatchAndTimeline() {
        ShopNotificationHelper.clearCustomerNotifications(app)
        val oid = "ORD-PU-FULL-99"
        val dao = DeprosDatabase.getDatabase(app).dao()
        val fullAddress = "10 Okpara Avenue, Enugu [Delivery: Pickup Station Standard (Enugu, 2–3 working days) (₦1,500)]"
        runBlocking {
            dao.insertOrder(
                OrderEntity(
                    orderId = oid,
                    customerId = "cust-99",
                    customerName = "Kemi Adeyemi",
                    customerEmail = "kemi@example.com",
                    customerPhone = "08067778899",
                    deliveryAddress = fullAddress,
                    itemsSummary = "2x Ankara Dress, 1x Heels",
                    totalAmount = 75000.0,
                    profit = 12000.0,
                    paymentMethod = PaymentMethod.PAYSTACK.name,
                    paymentAccount = "One-Time Bank Transfer",
                    paymentReference = "PSK-PU-99",
                    senderName = "Kemi Adeyemi",
                    status = OrderStatus.CONFIRMED.name,
                    createdAt = System.currentTimeMillis(),
                    verificationNote = "Pickup Station Order"
                )
            )
        }
        pumpLooper()

        val parentOrder = Order(
            orderId = oid,
            customerId = "cust-99",
            customerName = "Kemi Adeyemi",
            customerEmail = "kemi@example.com",
            customerPhone = "08067778899",
            deliveryAddress = fullAddress,
            itemsSummary = "2x Ankara Dress, 1x Heels",
            totalAmount = 75000.0,
            paymentMethod = PaymentMethod.PAYSTACK,
            paymentAccount = "One-Time Bank Transfer",
            paymentReference = "PSK-PU-99",
            senderName = "Kemi Adeyemi"
        )
        val stn = DeliveryZoneHelper.defaultPickupStations.first { it.id == "stn_enugu_ind" }
        val b1 = viewModel.createOrSplitOrderPickupBatch(parentOrder, 1, "2x Ankara Dress", 50000.0, stn)
        viewModel.createOrSplitOrderPickupBatch(parentOrder, 2, "1x Heels", 25000.0, stn)

        val arrivedMs = System.currentTimeMillis() - (2L * 24L * 60L * 60L * 1000L)
        viewModel.advancePickupBatchMilestone(b1.batchOrderId, PickupMilestoneStage.ARRIVED_PICKUP_STATION, nowMillis = arrivedMs) { _, _ -> }
        pumpLooper()

        val arrivedNotice = ShopNotificationHelper.customerNotifications.value.firstOrNull {
            it.title.contains("Arrived at Pickup Station: ${b1.batchOrderId}") && it.title.contains("Batch A (1 of 2)")
        }
        assertTrue("Arrival notification with Batch A (1 of 2) must be recorded", arrivedNotice != null)
        val arrivedBody = arrivedNotice!!.body
        assertTrue(arrivedBody.contains("Kemi Adeyemi"))
        assertTrue(arrivedBody.contains("08067778899"))
        assertTrue(arrivedBody.contains("2x Ankara Dress"))
        assertTrue(arrivedBody.contains(stn.stationName))
        assertTrue(arrivedBody.contains(stn.address))
        assertTrue(arrivedBody.contains("Pickup Station Standard (Enugu, 2–3 working days) (₦1,500)"))
        assertTrue(arrivedBody.contains("Batch A (1 of 2)"))
        assertTrue(arrivedBody.contains("Date of Arrival:"))
        assertTrue(arrivedBody.contains("WAT"))
        assertTrue(arrivedBody.contains("Countdown Pickup Timeline:"))
        assertTrue(arrivedBody.contains("5 working days free pickup"))
        assertTrue(arrivedBody.contains("Payment Process:"))
        assertTrue(arrivedBody.contains("One-Time Bank Transfer"))

        // Verify READY_FOR_PICKUP also carries all details
        viewModel.advancePickupBatchMilestone(b1.batchOrderId, PickupMilestoneStage.READY_FOR_PICKUP, nowMillis = arrivedMs) { _, _ -> }
        pumpLooper()
        val readyNotice = ShopNotificationHelper.customerNotifications.value.firstOrNull {
            it.title.contains("Ready for Pickup: ${b1.batchOrderId}") && it.title.contains("Batch A (1 of 2)")
        }
        assertTrue("Ready for pickup notification must include Batch A (1 of 2)", readyNotice != null)
        assertTrue(readyNotice!!.body.contains("Pickup Station Standard (Enugu, 2–3 working days) (₦1,500)"))

        // Verify PickupStationCountdownProcessor includes batch label, arrival date, station address, and delivery condition
        val reminderNow = arrivedMs + (4L * 24L * 60L * 60L * 1000L)
        runBlocking {
            PickupStationCountdownProcessor.evaluateAndNotifyAll(app, nowMillis = reminderNow)
        }
        val reminder = ShopNotificationHelper.customerNotifications.value.firstOrNull {
            it.dedupKey.startsWith("pickup_cd_${b1.batchOrderId}_")
        }
        assertTrue("Countdown reminder must be recorded", reminder != null)
        assertTrue(reminder!!.title.contains("Batch A (1 of 2)"))
        assertTrue(reminder.body.contains("Pickup Station Standard (Enugu, 2–3 working days) (₦1,500)"))
        assertTrue(reminder.body.contains(stn.address))
        assertTrue(reminder.body.contains("Date of Arrival:"))
    }
}
