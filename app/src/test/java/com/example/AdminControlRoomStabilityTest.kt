package com.example

import android.app.Application
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DeprosDatabase
import com.example.data.local.OrderEntity
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.ui.screens.AdminControlRoomScreen
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class AdminControlRoomStabilityTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var viewModel: MainViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        viewModel = MainViewModel(app)
        pumpLooper(4)
    }

    @After
    fun tearDown() {
        runCatching { viewModel.viewModelScope.cancel() }
    }

    private fun pumpLooper(iterations: Int = 5) {
        repeat(iterations) {
            shadowOf(Looper.getMainLooper()).idleFor(100, TimeUnit.MILLISECONDS)
        }
    }

    private fun seedBulkOrders(count: Int = 30) = runBlocking {
        val dao = DeprosDatabase.getDatabase(app).dao()
        val now = System.currentTimeMillis()
        for (i in 1..count) {
            val custNum = (i % 10) + 1
            val isOnline = i % 2 == 0
            val isPickup = i % 3 == 0
            val orderId = "ORD-STRESS-${i.toString().padStart(3, '0')}"
            dao.insertOrder(
                OrderEntity(
                    orderId = orderId,
                    customerId = "cust_stress_$custNum",
                    customerName = "Stress Customer $custNum",
                    customerEmail = "stress$custNum@example.com",
                    customerPhone = "0803000${custNum.toString().padStart(4, '0')}",
                    deliveryAddress = if (isPickup) "Pickup Station - Ikeja Hub" else "12 Broad St, Lagos",
                    itemsSummary = "1x Classic Sneaker (Apex, 42, Black) @ ₦25,000 each = ₦25,000",
                    totalAmount = 25_000.0 + (i * 500.0),
                    profit = 5_000.0,
                    paymentMethod = if (isOnline) PaymentMethod.PAYSTACK.name else PaymentMethod.CASH_ON_DELIVERY.name,
                    paymentAccount = if (isOnline) "Paystack Verified" else "Generate Arrival 1-Time Account",
                    paymentReference = "REF-STRESS-$i",
                    senderName = "Stress Customer $custNum",
                    status = if (isOnline) OrderStatus.CONFIRMED.name else OrderStatus.PENDING_VERIFICATION.name,
                    createdAt = now - (i * 60_000L),
                    verificationNote = if (isOnline) "Online settled" else "Awaiting arrival activation"
                )
            )
        }
        repeat(10) {
            shadowOf(Looper.getMainLooper()).idle()
            delay(25L)
        }
    }

    @Test
    fun clickingTab15_staysOnDeliveryAndPaymentMonitor_paginatesAndScrollsSmoothly() {
        assertTrue(viewModel.verifyAdminPassword(viewModel.adminPassword.value))
        seedBulkOrders(30)

        composeRule.setContent {
            MyApplicationTheme {
                AdminControlRoomScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        // Scroll horizontally to Tab 15 and tap it directly
        composeRule.onNodeWithTag("admin_delivery_payment_monitor_tab")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        // Must stay on Tab 15 (must NOT clamp to Tab 14 Escrow Ledger)
        assertEquals(15, viewModel.adminSelectedTab.value)
        composeRule.onNodeWithTag("admin_fullscreen_title")
            .assertIsDisplayed()
            .assertTextContains("Delivery & Payment Monitor", substring = true)

        // LazyColumn monitor dashboard renders immediately and paginates at 20 orders
        composeRule.onNodeWithTag("admin_arrival_payment_monitor_dashboard")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("admin_arrival_payment_monitor_dashboard")
            .performScrollToNode(hasTestTag("admin_monitor_load_more_btn"))
        composeRule.onNodeWithTag("admin_monitor_load_more_btn")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        // Switch to Customer Tracking Folders mode and verify large list renders cleanly
        composeRule.onNodeWithTag("admin_arrival_payment_monitor_dashboard")
            .performScrollToNode(hasTestTag("admin_monitor_section_centralized_folders"))
        composeRule.onNodeWithTag("admin_monitor_section_centralized_folders")
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("centralized_customer_tracking_dashboard")
            .assertIsDisplayed()
    }

    @Test
    fun switchingAcrossAllAdminTabs_zeroCrashesAndFullScreenNavigationWorks() {
        assertTrue(viewModel.verifyAdminPassword(viewModel.adminPassword.value))
        seedBulkOrders(12)

        composeRule.setContent {
            MyApplicationTheme {
                AdminControlRoomScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        val allTabs = listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15)
        allTabs.forEach { tab ->
            viewModel.selectAdminTab(tab)
            assertEquals("Tab $tab must not be clamped", tab, viewModel.adminSelectedTab.value)
            composeRule.waitForIdle()
            pumpLooper(2)
        }

        // Tab 15 dashboard must render cleanly
        composeRule.onNodeWithTag("admin_arrival_payment_monitor_dashboard")
            .assertIsDisplayed()
    }
}
