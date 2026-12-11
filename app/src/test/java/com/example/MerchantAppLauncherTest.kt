package com.example

import android.app.Application
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.ResolveInfo
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DeprosDatabase
import com.example.data.local.ProductEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.ProductColor
import com.example.ui.screens.CheckoutScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.util.ActiveMerchantPaymentOverlay
import com.example.util.MerchantAppLauncher
import com.example.util.MerchantClipboardActionReceiver
import com.example.util.MerchantPaymentOverlayManager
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowPackageManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w480dp-h2400dp")
class MerchantAppLauncherTest {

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
        MerchantPaymentOverlayManager.clearOverlay(app)
        try {
            viewModel.endLiveCall()
        } catch (_: Exception) {}
        try {
            viewModel.viewModelScope.cancel()
        } catch (_: Exception) {}
        DeprosDatabase.resetInstanceForTests(app)
    }

    private suspend fun pumpLooper(cycles: Int = 6) {
        repeat(cycles) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(35)
        }
    }

    private fun installFakeMerchantApp(shadowPm: ShadowPackageManager, packageName: String, activityName: String) {
        val pkgInfo = PackageInfo().apply {
            this.packageName = packageName
            applicationInfo = ApplicationInfo().apply {
                this.packageName = packageName
            }
        }
        shadowPm.installPackage(pkgInfo)
        val comp = ComponentName(packageName, activityName)
        val activityInfo = ActivityInfo().apply {
            this.packageName = packageName
            this.name = activityName
            applicationInfo = pkgInfo.applicationInfo
            exported = true
        }
        shadowPm.addOrUpdateActivity(activityInfo)
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            setPackage(packageName)
        }
        val resolveInfo = ResolveInfo().apply {
            this.activityInfo = activityInfo
        }
        @Suppress("DEPRECATION")
        shadowPm.addResolveInfoForIntent(mainIntent, resolveInfo)
    }

    @Test
    fun installedMerchantApps_launchDirectlyWithEmbeddedShoppappDetailsAndNeverOpenGooglePlay() {
        val shadowPm = Shadows.shadowOf(app.packageManager)
        installFakeMerchantApp(shadowPm, "team.opay.pay", "team.opay.pay.MainActivity")
        installFakeMerchantApp(shadowPm, "com.moniepoint.personal", "com.moniepoint.personal.MainActivity")
        installFakeMerchantApp(shadowPm, "com.transsnet.palmpay", "com.transsnet.palmpay.MainActivity")

        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val capturedClips = mutableListOf<String>()
        val listener = ClipboardManager.OnPrimaryClipChangedListener {
            cm.primaryClip?.getItemAt(0)?.text?.toString()?.let { capturedClips.add(it) }
        }
        cm.addPrimaryClipChangedListener(listener)

        val opayResult = MerchantAppLauncher.launchInstalledMerchantApp(
            context = app,
            method = PaymentMethod.OPAY,
            accountNumber = "8123456789",
            accountName = "SHOPPAPP ENTERPRISE",
            storeName = "Shoppapp",
            payableAmount = 45000.0
        )
        cm.removePrimaryClipChangedListener(listener)
        assertTrue(opayResult.launchedInstalledApp)
        assertEquals("team.opay.pay", opayResult.installedPackageName)
        assertTrue(opayResult.clipboardSet)
        assertEquals("8123456789", opayResult.embeddedAccountNumber)
        assertEquals("45000.00", opayResult.embeddedPlainAmount)

        assertTrue(capturedClips.contains("45000.00"))
        assertTrue(capturedClips.contains("8123456789"))
        assertEquals("8123456789", cm.primaryClip?.getItemAt(0)?.text?.toString())

        val overlay = MerchantPaymentOverlayManager.activeOverlay.value
        assertNotNull(overlay)
        assertEquals("8123456789", overlay?.accountNumber)
        assertEquals("45000.00", overlay?.plainAmount)
        assertTrue(overlay?.formattedAmount?.contains("45,000") == true)

        val launchedIntent = Shadows.shadowOf(app).nextStartedActivity
        assertNotNull(launchedIntent)
        assertEquals("team.opay.pay", launchedIntent.component?.packageName ?: launchedIntent.`package`)
        assertEquals("8123456789", launchedIntent.getStringExtra("shoppapp_account_number"))
        assertEquals("45000.00", launchedIntent.getStringExtra("shoppapp_payable_amount"))
        assertEquals("8123456789", launchedIntent.getStringExtra("account_number"))
        assertEquals("45000.00", launchedIntent.getStringExtra("amount"))

        assertEquals(
            "com.moniepoint.personal",
            MerchantAppLauncher.findInstalledMerchantPackage(app, PaymentMethod.MONIEPOINT)
        )
        assertEquals(
            "com.transsnet.palmpay",
            MerchantAppLauncher.findInstalledMerchantPackage(app, PaymentMethod.PALMPAY)
        )
    }

    @Test
    fun pipEmbeddedOverlayCard_andClipboardActionReceiver_exposeAccountNumberAndAmountInFigures() {
        val overlay = ActiveMerchantPaymentOverlay(
            merchantTitle = "OPay",
            packageName = "team.opay.pay",
            accountNumber = "9012345678",
            accountName = "SHOPPAPP ENTERPRISE",
            storeName = "Shoppapp",
            payableAmount = 27500.0,
            formattedAmount = "₦27,500.00",
            plainAmount = "27500.00"
        )

        composeRule.setContent {
            MyApplicationTheme {
                EmbeddedMerchantPipOverlayCard(overlay = overlay)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("pip_embedded_payment_card").assertIsDisplayed()
        composeRule.onNodeWithText("9012345678").assertIsDisplayed()
        composeRule.onNodeWithText("₦27,500.00").assertIsDisplayed()

        val receiver = MerchantClipboardActionReceiver()
        val copyAmtIntent = Intent(MerchantClipboardActionReceiver.ACTION_COPY_MERCHANT_DETAIL).apply {
            putExtra(MerchantClipboardActionReceiver.EXTRA_COPY_LABEL, "Payable Amount")
            putExtra(MerchantClipboardActionReceiver.EXTRA_COPY_VALUE, "27500.00")
            putExtra(MerchantClipboardActionReceiver.EXTRA_TOAST_MESSAGE, "Copied Payable Amount: ₦27,500.00")
        }
        receiver.onReceive(app, copyAmtIntent)
        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        assertEquals("27500.00", cm.primaryClip?.getItemAt(0)?.text?.toString())
    }

    @Test
    fun uninstalledMerchantApp_doesNotAutoLaunchGooglePlayOnClick() {
        assertNull(MerchantAppLauncher.findInstalledMerchantPackage(app, PaymentMethod.OPAY))
        val res = MerchantAppLauncher.launchInstalledMerchantApp(
            context = app,
            method = PaymentMethod.OPAY,
            accountNumber = "8123456789",
            accountName = "Shoppapp",
            storeName = "Shoppapp",
            payableAmount = 19500.0
        )
        assertFalse(res.launchedInstalledApp)
        assertNull(res.installedPackageName)
        assertNull(Shadows.shadowOf(app).nextStartedActivity)

        // Only explicit Google Play button triggers Play URL
        val explicitOpened = MerchantAppLauncher.openGooglePlayForNewCustomer(app, PaymentMethod.OPAY)
        assertTrue(explicitOpened)
        val playIntent = Shadows.shadowOf(app).nextStartedActivity
        assertNotNull(playIntent)
        assertTrue(playIntent.data.toString().contains("team.opay.pay"))
    }

    @Test
    fun checkoutScreen_displaysCashlessModeAAndModeB_withZeroReceiptUploadsAndZeroGooglePlayRedirect() {
        runBlocking {
            dao.insertProduct(
                ProductEntity(
                    id = "merch-test-prod",
                    title = "Organic Honey Jar",
                    category = "Processed Foods/Pastries",
                    brand = "ODIYA Foods",
                    availableBrands = "ODIYA Foods",
                    availableSizes = "500ml",
                    availableColorsJson = "Amber|#D97706",
                    basePrice = 8500.0,
                    discountPercent = 0,
                    stockQuantity = 10,
                    imageUrl = "",
                    model3dType = "BOTTLE",
                    description = "Pure honey",
                    rating = 4.9,
                    reviewCount = 4,
                    sku = "SKU-HONEY-1",
                    costPrice = 5000.0,
                    expiryMonthsRemaining = 12,
                    createdAt = System.currentTimeMillis()
                )
            )
            pumpLooper(6)
            val prod = viewModel.allProducts.value.first { it.id == "merch-test-prod" }
            viewModel.addToCart(prod, "ODIYA Foods", "500ml", ProductColor("Amber", "#D97706"), 1) { _, _ -> }
            pumpLooper(4)
        }

        composeRule.setContent {
            MyApplicationTheme {
                CheckoutScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Proceed with Delivery", substring = true).performScrollTo().performClick()
        composeRule.waitForIdle()

        // Confirm NO Google Play intent was auto-fired and 100% cashless channels render with zero receipt upload boxes
        assertNull(Shadows.shadowOf(app).nextStartedActivity)
        composeRule.onNodeWithTag("checkout_mode_a_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_mode_a_virtual_account").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_mode_a_card_ussd").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_mode_b_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_cashless_summary_card").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("direct_portal_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("upload_receipt_picker_button").assertDoesNotExist()

        composeRule.onNodeWithTag("send_orders_and_receipt_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Get 1-Time Paystack Account", substring = true)
    }

    @Test
    fun sanitizeAccountNumberForClipboard_rejectsPlaceholdersAndSandboxZerosAndExtractsTenDigits() {
        val invalidInputs = listOf(
            "",
            "Paystack 1-Time Acct Generating...",
            "Generated via Paystack 1-Time Acct",
            "Contact Store for Account",
            "0000000000",
            "Test Bank: 0000000000",
            "N/A",
            "12345"
        )
        invalidInputs.forEach { bad ->
            assertEquals("Expected blank for '$bad'", "", MerchantAppLauncher.sanitizeAccountNumberForClipboard(bad))
            assertFalse("Expected invalid transfer check for '$bad'", MerchantAppLauncher.isValidTransferAccountNumber(bad))
        }

        assertTrue(MerchantAppLauncher.isSandboxPlaceholderAccount("0000000000"))
        assertEquals("9630123456", MerchantAppLauncher.sanitizeAccountNumberForClipboard("Paystack-Titan: 9630 123 456"))
        assertEquals("9630123456", MerchantAppLauncher.sanitizeAccountNumberForClipboard("9630123456"))

        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("seed", "clean_initial_clip"))

        // Refusing invalid placeholder must leave clipboard untouched and return false
        assertFalse(
            MerchantAppLauncher.copyAccountToClipboard(
                context = app,
                accountNumber = "Paystack 1-Time Acct Generating...",
                plainAmount = "15000.00"
            )
        )
        assertEquals("clean_initial_clip", cm.primaryClip?.getItemAt(0)?.text?.toString())

        val shadowPm = Shadows.shadowOf(app.packageManager)
        installFakeMerchantApp(shadowPm, "team.opay.pay", "team.opay.pay.MainActivity")
        val blockedLaunch = MerchantAppLauncher.launchInstalledMerchantApp(
            context = app,
            method = PaymentMethod.OPAY,
            accountNumber = "Generated via Paystack 1-Time Acct",
            accountName = "Shoppapp",
            storeName = "Shoppapp",
            payableAmount = 15000.0
        )
        assertFalse(blockedLaunch.clipboardSet)
        assertFalse(blockedLaunch.launchedInstalledApp)

        // Clipboard notification broadcast receiver also sanitizes Account Number clips
        val receiver = MerchantClipboardActionReceiver()
        receiver.onReceive(
            app,
            Intent(MerchantClipboardActionReceiver.ACTION_COPY_MERCHANT_DETAIL).apply {
                putExtra(MerchantClipboardActionReceiver.EXTRA_COPY_LABEL, "Account Number")
                putExtra(MerchantClipboardActionReceiver.EXTRA_COPY_VALUE, "Paystack 1-Time Acct Generating...")
            }
        )
        assertEquals("clean_initial_clip", cm.primaryClip?.getItemAt(0)?.text?.toString())

        receiver.onReceive(
            app,
            Intent(MerchantClipboardActionReceiver.ACTION_COPY_MERCHANT_DETAIL).apply {
                putExtra(MerchantClipboardActionReceiver.EXTRA_COPY_LABEL, "Account Number")
                putExtra(MerchantClipboardActionReceiver.EXTRA_COPY_VALUE, "Paystack-Titan: 9630 123 456")
            }
        )
        assertEquals("9630123456", cm.primaryClip?.getItemAt(0)?.text?.toString())
    }

    @Test
    fun customerOneTimeVirtualAccountCard_blocksPlaceholderCopyAndCopiesCleanTenDigitNuban() {
        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("seed", "initial_seed"))

        composeRule.setContent {
            MyApplicationTheme {
                androidx.compose.foundation.layout.Column {
                    com.example.ui.components.CustomerOneTimeVirtualAccountCard(
                        bankName = "Paystack-Titan",
                        accountNumber = "9630123456",
                        accountName = "Shoppapp / Chidi Okafor",
                        amountNaira = 25_000.0,
                        expiresAtMs = System.currentTimeMillis() + 30 * 60_000L,
                        reference = "PSK-1TIME-9988",
                        isPaymentConfirmed = false
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("one_time_virtual_account_card").assertIsDisplayed()
        composeRule.onNodeWithTag("virtual_account_number_text").assertTextContains("9630123456")
        composeRule.onNodeWithTag("virtual_account_live_status").assertTextContains("Waiting for transfer", substring = true)
        composeRule.onNodeWithTag("copy_virtual_account_button").performClick()
        composeRule.waitForIdle()

        val copied = cm.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
        assertEquals("9630123456", copied)
        assertFalse(copied.contains("Generating", ignoreCase = true))
    }

    @Test
    fun detectInstalledBankPortals_andLaunchBankPortalForOneTimeAccount_copiesDetailsAndEntersBankApp() {
        val shadowPm = Shadows.shadowOf(app.packageManager)
        installFakeMerchantApp(shadowPm, "com.kudabank.app", "com.kudabank.app.MainActivity")
        installFakeMerchantApp(shadowPm, "com.gtbank.gtworldv1", "com.gtbank.gtworldv1.MainActivity")

        val detected = MerchantAppLauncher.detectInstalledBankPortals(app)
        val detectedIds = detected.map { it.first.id }
        assertTrue(detectedIds.contains("kuda"))
        assertTrue(detectedIds.contains("gtbank"))

        val kudaPortal = detected.first { it.first.id == "kuda" }.first
        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val recordedClips = mutableListOf<String>()
        val listener = ClipboardManager.OnPrimaryClipChangedListener {
            cm.primaryClip?.getItemAt(0)?.text?.toString()?.let { recordedClips.add(it) }
        }
        cm.addPrimaryClipChangedListener(listener)

        val result = MerchantAppLauncher.launchBankPortalForOneTimeAccount(
            context = app,
            portal = kudaPortal,
            recipientBankName = "Paystack-Titan",
            accountNumber = "9630123456",
            accountName = "Shoppapp / Chidi",
            storeName = "Shoppapp",
            payableAmount = 32_500.0
        )
        cm.removePrimaryClipChangedListener(listener)

        assertTrue(result.launchedInstalledApp)
        assertEquals("com.kudabank.app", result.installedPackageName)
        assertTrue(result.clipboardSet)
        assertEquals("9630123456", result.embeddedAccountNumber)
        assertEquals("32500.00", result.embeddedPlainAmount)
        assertTrue(recordedClips.contains("32500.00"))
        assertEquals("9630123456", cm.primaryClip?.getItemAt(0)?.text?.toString())

        val launchedIntent = Shadows.shadowOf(app).nextStartedActivity
        assertNotNull(launchedIntent)
        assertEquals("com.kudabank.app", launchedIntent.component?.packageName ?: launchedIntent.`package`)
        assertEquals("9630123456", launchedIntent.getStringExtra("account_number"))
        assertEquals("Paystack-Titan", launchedIntent.getStringExtra("bank_name"))
    }

    @Test
    fun customerOneTimeVirtualAccountCard_rendersDirectBankPortalButtons_andLaunchesInstalledBankAppOnClick() {
        val shadowPm = Shadows.shadowOf(app.packageManager)
        installFakeMerchantApp(shadowPm, "com.kudabank.app", "com.kudabank.app.MainActivity")

        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("seed", "initial_seed"))

        composeRule.setContent {
            MyApplicationTheme {
                androidx.compose.foundation.layout.Column {
                    com.example.ui.components.CustomerOneTimeVirtualAccountCard(
                        bankName = "Paystack-Titan",
                        accountNumber = "9630123456",
                        accountName = "Shoppapp / Chidi",
                        amountNaira = 18_750.0,
                        expiresAtMs = System.currentTimeMillis() + 30 * 60_000L,
                        reference = "PSK-1TIME-5544",
                        isPaymentConfirmed = false,
                        storeName = "Shoppapp"
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("direct_bank_portal_launcher_section").assertIsDisplayed()
        composeRule.onNodeWithTag("open_bank_portal_kuda").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("open_bank_portal_opay").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("open_bank_portal_moniepoint").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("open_bank_portal_palmpay").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("open_bank_portal_all_banks").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("open_bank_portal_kuda").performClick()
        composeRule.waitForIdle()

        assertEquals("9630123456", cm.primaryClip?.getItemAt(0)?.text?.toString())
        val launchedIntent = Shadows.shadowOf(app).nextStartedActivity
        assertNotNull(launchedIntent)
        assertEquals("com.kudabank.app", launchedIntent.component?.packageName ?: launchedIntent.`package`)
    }

    @Test
    fun opayAndMoniepointPortals_routeToAdminConventionalAccount_whileLinkedBanksUsePaystackOneTimeAccount() {
        assertTrue(MerchantAppLauncher.isOpayOrMoniepointPortal("opay"))
        assertTrue(MerchantAppLauncher.isOpayOrMoniepointPortal("moniepoint"))
        assertFalse(MerchantAppLauncher.isOpayOrMoniepointPortal("kuda"))
        assertFalse(MerchantAppLauncher.isOpayOrMoniepointPortal("gtbank"))

        val opayDest = MerchantAppLauncher.resolvePortalTransferDestination(
            portalId = "opay",
            paystackOneTimeBankName = "Paystack-Titan",
            paystackOneTimeAccountNumber = "9630123456",
            paystackOneTimeAccountName = "Shoppapp / Chidi",
            adminConventionalBankName = "Access Bank",
            adminConventionalAccountNumber = "0099887766",
            adminConventionalAccountName = "Shoppapp",
            adminOpayNumber = "8123456789",
            adminOpayName = "Shoppapp OPay",
            adminMoniepointNumber = "5566778899",
            adminMoniepointName = "Shoppapp Moniepoint",
            storeName = "Shoppapp"
        )
        assertTrue(opayDest.isAdminConventionalAccount)
        assertEquals("Access Bank", opayDest.bankName)
        assertEquals("0099887766", opayDest.accountNumber)
        assertEquals("Shoppapp", opayDest.accountName)

        val monieDest = MerchantAppLauncher.resolvePortalTransferDestination(
            portalId = "moniepoint",
            paystackOneTimeBankName = "Paystack-Titan",
            paystackOneTimeAccountNumber = "9630123456",
            paystackOneTimeAccountName = "Shoppapp / Chidi",
            adminConventionalBankName = "Access Bank",
            adminConventionalAccountNumber = "0099887766",
            adminConventionalAccountName = "Shoppapp",
            storeName = "Shoppapp"
        )
        assertTrue(monieDest.isAdminConventionalAccount)
        assertEquals("0099887766", monieDest.accountNumber)

        val kudaDest = MerchantAppLauncher.resolvePortalTransferDestination(
            portalId = "kuda",
            paystackOneTimeBankName = "Paystack-Titan",
            paystackOneTimeAccountNumber = "9630123456",
            paystackOneTimeAccountName = "Shoppapp / Chidi",
            adminConventionalBankName = "Access Bank",
            adminConventionalAccountNumber = "0099887766",
            adminConventionalAccountName = "Shoppapp",
            storeName = "Shoppapp"
        )
        assertFalse(kudaDest.isAdminConventionalAccount)
        assertEquals("Paystack-Titan", kudaDest.bankName)
        assertEquals("9630123456", kudaDest.accountNumber)

        val shadowPm = Shadows.shadowOf(app.packageManager)
        installFakeMerchantApp(shadowPm, "team.opay.pay", "team.opay.pay.MainActivity")
        installFakeMerchantApp(shadowPm, "com.moniepoint.personal", "com.moniepoint.personal.MainActivity")
        installFakeMerchantApp(shadowPm, "com.kudabank.app", "com.kudabank.app.MainActivity")

        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("seed", "initial_seed"))

        composeRule.setContent {
            MyApplicationTheme {
                androidx.compose.foundation.layout.Column {
                    com.example.ui.components.CustomerOneTimeVirtualAccountCard(
                        bankName = "Paystack-Titan",
                        accountNumber = "9630123456",
                        accountName = "Shoppapp / Chidi",
                        amountNaira = 22_000.0,
                        expiresAtMs = System.currentTimeMillis() + 30 * 60_000L,
                        reference = "PSK-1TIME-7722",
                        isPaymentConfirmed = false,
                        storeName = "Shoppapp",
                        adminConventionalBankName = "Access Bank",
                        adminConventionalAccountNumber = "0099887766",
                        adminConventionalAccountName = "Shoppapp"
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("open_bank_portal_opay").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("0099887766", cm.primaryClip?.getItemAt(0)?.text?.toString())
        val opayIntent = Shadows.shadowOf(app).nextStartedActivity
        assertNotNull(opayIntent)
        assertEquals("team.opay.pay", opayIntent.component?.packageName ?: opayIntent.`package`)
        assertEquals("0099887766", opayIntent.getStringExtra("account_number"))

        composeRule.onNodeWithTag("open_bank_portal_moniepoint").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("0099887766", cm.primaryClip?.getItemAt(0)?.text?.toString())
        val monieIntent = Shadows.shadowOf(app).nextStartedActivity
        assertNotNull(monieIntent)
        assertEquals("com.moniepoint.personal", monieIntent.component?.packageName ?: monieIntent.`package`)
        assertEquals("0099887766", monieIntent.getStringExtra("account_number"))

        composeRule.onNodeWithTag("open_bank_portal_kuda").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("9630123456", cm.primaryClip?.getItemAt(0)?.text?.toString())
        val kudaIntent = Shadows.shadowOf(app).nextStartedActivity
        assertNotNull(kudaIntent)
        assertEquals("com.kudabank.app", kudaIntent.component?.packageName ?: kudaIntent.`package`)
        assertEquals("9630123456", kudaIntent.getStringExtra("account_number"))
    }

    @Test
    fun checkoutScreen_displaysAndSelectsOpayMoniepointAdminConventionalRail() {
        runBlocking {
            dao.insertProduct(
                ProductEntity(
                    id = "merch-conv-prod",
                    title = "Designer Wristwatch",
                    category = "Electronics",
                    brand = "Shoppapp",
                    availableBrands = "Shoppapp",
                    availableSizes = "Standard",
                    availableColorsJson = "Black|#111827",
                    basePrice = 15000.0,
                    discountPercent = 0,
                    stockQuantity = 8,
                    imageUrl = "",
                    model3dType = "BOX",
                    description = "Watch",
                    rating = 4.8,
                    reviewCount = 3,
                    sku = "SKU-WATCH-9",
                    costPrice = 9000.0,
                    expiryMonthsRemaining = 24,
                    createdAt = System.currentTimeMillis()
                )
            )
            pumpLooper(6)
            val prod = viewModel.allProducts.value.first { it.id == "merch-conv-prod" }
            viewModel.addToCart(prod, "Shoppapp", "Standard", ProductColor("Black", "#111827"), 1) { _, _ -> }
            viewModel.updateStoreProfile(
                viewModel.storeProfile.value.copy(
                    extraBankName = "Access Bank",
                    extraBankAccountNumber = "0099887766",
                    extraBankAccountName = "Shoppapp"
                ),
                syncToCloud = false
            )
            pumpLooper(4)
        }

        composeRule.setContent {
            MyApplicationTheme {
                CheckoutScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Proceed with Delivery", substring = true).performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("checkout_mode_a_admin_conventional").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_mode_a_admin_conventional").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_conventional_transfer_card", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("open_conv_opay_portal_button", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("open_conv_moniepoint_portal_button", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("send_orders_and_receipt_button")
            .performScrollTo()
            .assertTextContains("Pay OPay / Moniepoint to Admin", substring = true)
    }
}
