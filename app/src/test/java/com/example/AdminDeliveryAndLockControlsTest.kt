package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DeprosDatabase
import com.example.ui.screens.AdminControlRoomScreen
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
@Config(sdk = [36], qualifiers = "w480dp-h2400dp")
class AdminDeliveryAndLockControlsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var viewModel: MainViewModel

    @Before
    fun setUp() {
        runBlocking {
            app = ApplicationProvider.getApplicationContext()
            app.getSharedPreferences("smartshop_prefs", Context.MODE_PRIVATE).edit().clear().commit()
            app.getSharedPreferences("depros_admin_settings", Context.MODE_PRIVATE).edit().clear().commit()
            viewModel = MainViewModel(app)
            pumpLooper()
        }
    }

    @After
    fun tearDown() {
        try {
            viewModel.viewModelScope.cancel()
        } catch (_: Exception) {}
        DeprosDatabase.resetInstanceForTests(app)
    }

    private suspend fun pumpLooper(cycles: Int = 8) {
        repeat(cycles) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(35)
        }
    }

    @Test
    fun lockStates_deliveryConditions_zonesCoverage_andPickupStationsPersistAcrossRestart() {
        runBlocking {
            // 1. Toggle & verify lock states for all fee boxes, VAT%, and Pickup Holding Fee
            assertFalse(viewModel.isFlatShippingFeeLocked.value)
            assertTrue(viewModel.toggleFlatShippingFeeLock())
            assertTrue(viewModel.toggleDeliveryOptionFeeLock("cond_doorstep"))
            assertTrue(viewModel.toggleDeliveryZoneFeeLock("zone_lagos_mainland"))
            assertTrue(viewModel.toggleVatPercentLock())
            assertTrue(viewModel.togglePickupHoldingFeeLock())
            assertTrue(viewModel.togglePoaMinAmountLock())
            assertTrue(viewModel.togglePoaMaxAmountLock())
            assertTrue(viewModel.togglePoaCoverageAreaLock())

            // Locked PoA eligibility fields ignore overwrite attempts until unlocked
            val prevMin = viewModel.storeProfile.value.payOnArrivalMinNaira
            viewModel.updatePayOnArrivalEligibilitySettings(minNaira = 9999.0, maxNaira = 10000.0, zonesCsv = "LockedOnly")
            assertEquals(prevMin, viewModel.storeProfile.value.payOnArrivalMinNaira, 0.5)
            assertFalse(viewModel.togglePoaMinAmountLock())
            assertFalse(viewModel.togglePoaMaxAmountLock())
            assertFalse(viewModel.togglePoaCoverageAreaLock())

            // 2. Edit & add Delivery Speed & Service Condition
            viewModel.updateDeliveryOption(
                id = "cond_doorstep",
                newTitle = "Priority Doorstep Courier",
                newPrice = 3200.0,
                newRules = "OTP verified at doorstep",
                newDescription = "Next-day doorstep delivery"
            )
            val addedCond = viewModel.addDeliveryOption(
                title = "Sunday Special Dispatch",
                price = 6500.0,
                description = "Weekend concierge dispatch",
                rules = "Lagos & Abuja only"
            )
            assertNotNull(addedCond)

            // 3. Edit Minimum Checkout Amount for Pay on Delivery & Zone Coverage
            viewModel.updatePayOnArrivalEligibilitySettings(
                minNaira = 5000.0,
                maxNaira = 250000.0,
                zonesCsv = "Lagos, Abuja, Rivers"
            )
            assertFalse(viewModel.checkPayOnArrivalEligibility(4500.0, "Lagos").first)
            assertTrue(viewModel.checkPayOnArrivalEligibility(6000.0, "Lagos").first)

            // Disable Pay on Arrival coverage on Northern Region zone directly
            viewModel.updateDeliveryZoneConfig(
                id = "zone_north",
                zoneName = "Northern Region Express",
                statesSummary = "Kano, Kaduna, Abuja Corridor",
                fee = 5500.0,
                etaLabel = "48 Hours",
                isPayOnArrivalCovered = false
            )
            assertFalse(viewModel.checkPayOnArrivalEligibility(25000.0, "Northern Region Express").first)

            // 4. Edit & Add Configured Nigerian Pickup Stations
            val existingStation = viewModel.pickupStations.value.first()
            viewModel.addOrUpdatePickupStation(
                id = existingStation.id,
                state = existingStation.state,
                stationName = "${existingStation.stationName} Updated",
                address = existingStation.address,
                contactPhone = "+2348012345678",
                zoneTier = "Zone A: Core/Same Area",
                workingDaysHours = "Mon–Sat: 7:30 AM – 7:00 PM"
            )
            viewModel.addOrUpdatePickupStation(
                id = null,
                state = "Delta",
                stationName = "Shoppapp Warri Central Hub",
                address = "10 Effurun-Sapele Road, Warri",
                contactPhone = "+2348099887766"
            )

            pumpLooper(4)

            // Recreate ViewModel to verify all persisted across app restart
            viewModel.viewModelScope.cancel()
            val reloaded = MainViewModel(app)
            viewModel = reloaded
            pumpLooper(6)

            assertTrue(reloaded.isFlatShippingFeeLocked.value)
            assertTrue(reloaded.deliveryOptionFeeLocks.value["cond_doorstep"] == true)
            assertTrue(reloaded.deliveryZoneFeeLocks.value["zone_lagos_mainland"] == true)
            assertTrue(reloaded.isVatPercentLocked.value)
            assertTrue(reloaded.isPickupHoldingFeeLocked.value)
            assertFalse(reloaded.isPoaMinAmountLocked.value)
            assertTrue(reloaded.togglePoaMinAmountLock())
            assertTrue(reloaded.togglePoaMaxAmountLock())
            assertTrue(reloaded.togglePoaCoverageAreaLock())

            val reloadedAfterPoaLocks = MainViewModel(app)
            assertTrue(reloadedAfterPoaLocks.isPoaMinAmountLocked.value)
            assertTrue(reloadedAfterPoaLocks.isPoaMaxAmountLocked.value)
            assertTrue(reloadedAfterPoaLocks.isPoaCoverageAreaLocked.value)
            reloadedAfterPoaLocks.viewModelScope.cancel()

            val editedOpt = reloaded.deliveryOptions.value.first { it.id == "cond_doorstep" }
            assertEquals("Priority Doorstep Courier", editedOpt.title)
            assertEquals(3200.0, editedOpt.price, 0.5)
            assertEquals("Next-day doorstep delivery", editedOpt.description)
            assertTrue(reloaded.deliveryOptions.value.any { it.title == "Sunday Special Dispatch" })

            assertEquals(5000.0, reloaded.storeProfile.value.payOnArrivalMinNaira, 0.5)
            val northZone = reloaded.deliveryZones.value.first { it.id == "zone_north" }
            assertEquals(5500.0, northZone.fee, 0.5)
            assertEquals("48 Hours", northZone.etaLabel)
            assertFalse(northZone.isPayOnArrivalCovered)

            assertTrue(reloaded.pickupStations.value.any { it.id == existingStation.id && it.stationName.endsWith("Updated") })
            assertTrue(reloaded.pickupStations.value.any { it.stationName == "Shoppapp Warri Central Hub" && it.state == "Delta" })
        }
    }

    @Test
    fun adminControlRoomDeliveryTab_lockButtons_zoneCoverage_poaMin_andPickupAddMoreWorkInUi() {
        runBlocking {
            assertTrue(viewModel.verifyAdminPassword(viewModel.adminPassword.value))
            viewModel.selectAdminTab(5)
            pumpLooper(4)
        }

        composeRule.setContent {
            MyApplicationTheme {
                AdminControlRoomScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        // Ensure Delivery Options tab is active
        composeRule.onNodeWithTag("admin_delivery_options_tab").performClick()
        composeRule.waitForIdle()

        fun scrollToTag(tag: String) {
            composeRule.onNodeWithTag("admin_delivery_options_lazy_column")
                .performScrollToNode(hasTestTag(tag))
            composeRule.waitForIdle()
        }

        // 1. Flat Shipping Fee Lock Button locks the box (readOnly blocks edits)
        scrollToTag("admin_flat_shipping_lock_button")
        composeRule.onNodeWithTag("admin_flat_shipping_lock_button")
            .assertIsDisplayed()
            .assertTextContains("Lock", substring = true)
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_flat_shipping_lock_button")
            .assertTextContains("Locked", substring = true)
        assertTrue(viewModel.isFlatShippingFeeLocked.value)

        // 2. Delivery Speed & Service Condition Lock button & editing
        scrollToTag("delivery_option_price_lock_cond_doorstep")
        composeRule.onNodeWithTag("delivery_option_price_lock_cond_doorstep")
            .performClick()
        composeRule.waitForIdle()
        assertTrue(viewModel.deliveryOptionFeeLocks.value["cond_doorstep"] == true)

        // 3. International Checkout VAT / Tax (%) Lock button
        scrollToTag("admin_vat_lock_button")
        composeRule.onNodeWithTag("admin_vat_lock_button").performClick()
        composeRule.waitForIdle()
        assertTrue(viewModel.isVatPercentLocked.value)

        // 4. Edit Minimum Checkout Amount for Payment on Delivery & test lock buttons on all 3 boxes
        scrollToTag("admin_poa_min_input")
        composeRule.onNodeWithTag("admin_poa_min_input").performTextReplacement("4500")
        composeRule.onNodeWithTag("admin_poa_save_button").performClick()
        composeRule.waitForIdle()
        assertEquals(4500.0, viewModel.storeProfile.value.payOnArrivalMinNaira, 0.5)

        scrollToTag("admin_poa_min_lock_button")
        composeRule.onNodeWithTag("admin_poa_min_lock_button").performClick()
        scrollToTag("admin_poa_max_lock_button")
        composeRule.onNodeWithTag("admin_poa_max_lock_button").performClick()
        scrollToTag("admin_poa_zones_lock_button")
        composeRule.onNodeWithTag("admin_poa_zones_lock_button").performClick()
        composeRule.waitForIdle()
        assertTrue(viewModel.isPoaMinAmountLocked.value)
        assertTrue(viewModel.isPoaMaxAmountLocked.value)
        assertTrue(viewModel.isPoaCoverageAreaLocked.value)

        // 5. Toggle Delivery Zone Pay on Arrival Coverage & Fee Lock
        scrollToTag("admin_zone_fee_lock_zone_lagos_mainland")
        composeRule.onNodeWithTag("admin_zone_fee_lock_zone_lagos_mainland").performClick()
        composeRule.waitForIdle()
        assertTrue(viewModel.deliveryZoneFeeLocks.value["zone_lagos_mainland"] == true)

        scrollToTag("admin_zone_coverage_zone_abuja")
        composeRule.onNodeWithTag("admin_zone_coverage_zone_abuja")
            .performTextReplacement("FCT Abuja, Suleja, Gwagwalada")
        composeRule.onNodeWithTag("admin_zone_save_zone_abuja").performClick()
        composeRule.waitForIdle()
        val updatedAbuja = viewModel.deliveryZones.value.first { it.id == "zone_abuja" }
        assertTrue(updatedAbuja.statesSummary.contains("Gwagwalada"))

        // 6. Lock Shoppapp Pickup Station Holding Fee
        scrollToTag("admin_pickup_late_fee_lock_button")
        composeRule.onNodeWithTag("admin_pickup_late_fee_lock_button").performClick()
        composeRule.waitForIdle()
        assertTrue(viewModel.isPickupHoldingFeeLocked.value)

        // 7. Configured Nigerian Pickup Stations: Add More button & Inline Edit
        scrollToTag("admin_pickup_stations_add_more_button")
        composeRule.onNodeWithTag("admin_pickup_stations_add_more_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_pickup_station_name_input").performTextInput("Shoppapp Calabar Hub")
        composeRule.onNodeWithTag("admin_pickup_station_address_input").performTextInput("15 Marian Road, Calabar")
        composeRule.onNodeWithTag("admin_add_pickup_station_button").performClick()
        composeRule.waitForIdle()
        assertTrue(viewModel.pickupStations.value.any { it.stationName == "Shoppapp Calabar Hub" })

        val addedStationId = viewModel.pickupStations.value.first { it.stationName == "Shoppapp Calabar Hub" }.id
        scrollToTag("admin_edit_pickup_station_$addedStationId")
        composeRule.onNodeWithTag("admin_edit_pickup_station_$addedStationId").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_edit_station_name_$addedStationId")
            .performTextReplacement("Shoppapp Calabar Flagship Hub")
        composeRule.onNodeWithTag("admin_save_inline_station_$addedStationId").performClick()
        composeRule.waitForIdle()
        assertTrue(viewModel.pickupStations.value.any { it.id == addedStationId && it.stationName == "Shoppapp Calabar Flagship Hub" })
    }

    @Test
    fun deliveryZoneAndEtaCalculator_statesCitiesAndCityAliasesAllowPayOnArrivalEligibility() {
        runBlocking {
            // Default covers all domestic zones across all Nigerian states & cities
            assertTrue(viewModel.checkPayOnArrivalEligibility(5000.0, "South-West Express • Ogun, Oyo (Ibadan), Osun, Ondo, Ekiti, Kwara").first)
            assertTrue(viewModel.checkPayOnArrivalEligibility(5000.0, "Northern Region Express • Kano, Kaduna, Plateau, Bauchi, Borno").first)
            assertTrue(viewModel.checkPayOnArrivalEligibility(5000.0, "South-South & South-East Hub • Rivers, Delta, Edo, Anambra, Enugu").first)
            assertTrue(viewModel.checkPayOnArrivalEligibility(5000.0, "Shoppapp Pickup Station Delivery • All Nigerian States & FCT Hubs").first)
            assertFalse(viewModel.checkPayOnArrivalEligibility(5000.0, "International DHL / FedEx Air • UK, US, Canada").first)

            // Setting Admin CSV with city spelling like "Abuja, Lagos, Porthar-court" & amount bounds 500..5000
            viewModel.updatePayOnArrivalEligibilitySettings(
                minNaira = 500.0,
                maxNaira = 5000.0,
                zonesCsv = "Abuja, Lagos, Porthar-court"
            )
            val ssZone = viewModel.deliveryZones.value.first { it.id == "zone_south_east_south" }
            assertTrue(ssZone.isPayOnArrivalCovered)
            assertFalse(viewModel.checkPayOnArrivalEligibility(400.0, "South-South & South-East Hub").first)
            assertTrue(viewModel.checkPayOnArrivalEligibility(500.0, "South-South & South-East Hub").first)
            assertTrue(viewModel.checkPayOnArrivalEligibility(5000.0, "Port Harcourt, Rivers").first)
            assertFalse(viewModel.checkPayOnArrivalEligibility(5500.0, "Abuja FCT Express").first)
        }
    }
}
