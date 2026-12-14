package com.example.util

import android.app.Activity
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import android.util.Rational
import androidx.annotation.RequiresApi
import com.example.R
import com.example.data.model.PaymentMethod
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.NumberFormat
import java.util.Locale

data class ActiveMerchantPaymentOverlay(
    val merchantTitle: String,
    val packageName: String?,
    val accountNumber: String,
    val accountName: String,
    val storeName: String,
    val payableAmount: Double,
    val formattedAmount: String,
    val plainAmount: String,
    val activatedAtMillis: Long = System.currentTimeMillis()
)

object MerchantPaymentOverlayManager {
    private val _activeOverlay = MutableStateFlow<ActiveMerchantPaymentOverlay?>(null)
    val activeOverlay: StateFlow<ActiveMerchantPaymentOverlay?> = _activeOverlay.asStateFlow()

    @Volatile
    private var autoPipPending: Boolean = false

    fun startOverlaySession(
        overlay: ActiveMerchantPaymentOverlay,
        requestAutoPip: Boolean
    ) {
        _activeOverlay.value = overlay
        autoPipPending = requestAutoPip
    }

    fun consumeAutoPip(): Boolean {
        val current = autoPipPending
        autoPipPending = false
        return current
    }

    fun markPipEntered() {
        autoPipPending = false
    }

    fun clearOverlay(context: Context? = null) {
        autoPipPending = false
        _activeOverlay.value = null
        if (context != null) {
            ShopNotificationHelper.cancelActiveMerchantPaymentDetails(context)
        }
    }
}

data class NigerianBankPortal(
    val id: String,
    val displayName: String,
    val shortLabel: String,
    val packageNames: List<String>,
    val playStoreUrl: String,
    val brandAccentHex: Long
)

data class MerchantLaunchResult(
    val launchedInstalledApp: Boolean,
    val installedPackageName: String?,
    val playStoreUrl: String,
    val clipboardSet: Boolean,
    val embeddedAccountNumber: String = "",
    val embeddedFormattedAmount: String = "",
    val embeddedPlainAmount: String = "",
    val pipEntered: Boolean = false
)

data class ResolvedPortalTransferDestination(
    val bankName: String,
    val accountNumber: String,
    val accountName: String,
    val isAdminConventionalAccount: Boolean,
    val railBadge: String
)

object MerchantAppLauncher {

    val supportedBankPortals: List<NigerianBankPortal> = listOf(
        NigerianBankPortal(
            id = "opay",
            displayName = "OPay",
            shortLabel = "OPay",
            packageNames = listOf("team.opay.pay", "team.opay.pay.merchant", "com.opay.pay"),
            playStoreUrl = "https://play.google.com/store/apps/details?id=team.opay.pay",
            brandAccentHex = 0xFF00C48C
        ),
        NigerianBankPortal(
            id = "moniepoint",
            displayName = "Moniepoint",
            shortLabel = "Moniepoint",
            packageNames = listOf("com.moniepoint.personal", "com.moniepoint.business"),
            playStoreUrl = "https://play.google.com/store/apps/details?id=com.moniepoint.personal",
            brandAccentHex = 0xFF1D4ED8
        ),
        NigerianBankPortal(
            id = "palmpay",
            displayName = "PalmPay",
            shortLabel = "PalmPay",
            packageNames = listOf("com.transsnet.palmpay", "com.palmpay.business"),
            playStoreUrl = "https://play.google.com/store/apps/details?id=com.transsnet.palmpay",
            brandAccentHex = 0xFF7C3AED
        ),
        NigerianBankPortal(
            id = "kuda",
            displayName = "Kuda Bank",
            shortLabel = "Kuda",
            packageNames = listOf("com.kudabank.app"),
            playStoreUrl = "https://play.google.com/store/apps/details?id=com.kudabank.app",
            brandAccentHex = 0xFF40196D
        ),
        NigerianBankPortal(
            id = "gtbank",
            displayName = "GTWorld (GTBank)",
            shortLabel = "GTWorld",
            packageNames = listOf("com.gtbank.gtworldv1", "com.gtbank.gtmobile"),
            playStoreUrl = "https://play.google.com/store/apps/details?id=com.gtbank.gtworldv1",
            brandAccentHex = 0xFFDD4F05
        ),
        NigerianBankPortal(
            id = "access",
            displayName = "Access More",
            shortLabel = "Access",
            packageNames = listOf("com.accessbank.accessmore", "com.accessbank.nextgen"),
            playStoreUrl = "https://play.google.com/store/apps/details?id=com.accessbank.accessmore",
            brandAccentHex = 0xFFEA580C
        ),
        NigerianBankPortal(
            id = "zenith",
            displayName = "Zenith Bank",
            shortLabel = "Zenith",
            packageNames = listOf("com.zenithBank.eazymoney"),
            playStoreUrl = "https://play.google.com/store/apps/details?id=com.zenithBank.eazymoney",
            brandAccentHex = 0xFFDC2626
        ),
        NigerianBankPortal(
            id = "firstbank",
            displayName = "FirstMobile",
            shortLabel = "FirstBank",
            packageNames = listOf("com.firstbank.firstmobile"),
            playStoreUrl = "https://play.google.com/store/apps/details?id=com.firstbank.firstmobile",
            brandAccentHex = 0xFF003B6F
        ),
        NigerianBankPortal(
            id = "uba",
            displayName = "UBA Mobile",
            shortLabel = "UBA",
            packageNames = listOf("com.uba.vericash", "com.ubagroup.mobilebanking"),
            playStoreUrl = "https://play.google.com/store/apps/details?id=com.uba.vericash",
            brandAccentHex = 0xFFD92D20
        ),
        NigerianBankPortal(
            id = "alat",
            displayName = "ALAT by Wema",
            shortLabel = "ALAT",
            packageNames = listOf("com.wemabank.alat.prod"),
            playStoreUrl = "https://play.google.com/store/apps/details?id=com.wemabank.alat.prod",
            brandAccentHex = 0xFF9E1B32
        ),
        NigerianBankPortal(
            id = "fidelity",
            displayName = "Fidelity Mobile",
            shortLabel = "Fidelity",
            packageNames = listOf("com.fidelitybank.mobile"),
            playStoreUrl = "https://play.google.com/store/apps/details?id=com.fidelitybank.mobile",
            brandAccentHex = 0xFF0B6E4F
        ),
        NigerianBankPortal(
            id = "stanbic",
            displayName = "Stanbic IBTC",
            shortLabel = "Stanbic",
            packageNames = listOf("com.stanbicibtc.mobile"),
            playStoreUrl = "https://play.google.com/store/apps/details?id=com.stanbicibtc.mobile",
            brandAccentHex = 0xFF0033A1
        ),
        NigerianBankPortal(
            id = "fcmb",
            displayName = "FCMB Mobile",
            shortLabel = "FCMB",
            packageNames = listOf("com.fcmb.mobile"),
            playStoreUrl = "https://play.google.com/store/apps/details?id=com.fcmb.mobile",
            brandAccentHex = 0xFF5C1D68
        ),
        NigerianBankPortal(
            id = "polaris",
            displayName = "Polaris VULTe",
            shortLabel = "VULTe",
            packageNames = listOf("com.polarisbanklimited.vulte"),
            playStoreUrl = "https://play.google.com/store/apps/details?id=com.polarisbanklimited.vulte",
            brandAccentHex = 0xFF4F46E5
        ),
        NigerianBankPortal(
            id = "sterling",
            displayName = "Sterling OneBank",
            shortLabel = "OneBank",
            packageNames = listOf("com.sterling.onebank", "ng.com.sterling.onebank"),
            playStoreUrl = "https://play.google.com/store/apps/details?id=ng.com.sterling.onebank",
            brandAccentHex = 0xFFB91C1C
        ),
        NigerianBankPortal(
            id = "union",
            displayName = "UnionMobile",
            shortLabel = "Union",
            packageNames = listOf("com.unionbank.ecommerce"),
            playStoreUrl = "https://play.google.com/store/apps/details?id=com.unionbank.ecommerce",
            brandAccentHex = 0xFF0284C7
        ),
        NigerianBankPortal(
            id = "ecobank",
            displayName = "Ecobank Mobile",
            shortLabel = "Ecobank",
            packageNames = listOf("com.ecobank.mobileapp"),
            playStoreUrl = "https://play.google.com/store/apps/details?id=com.ecobank.mobileapp",
            brandAccentHex = 0xFF0369A1
        ),
        NigerianBankPortal(
            id = "fairmoney",
            displayName = "FairMoney",
            shortLabel = "FairMoney",
            packageNames = listOf("ng.com.fairmoney.fairmoney"),
            playStoreUrl = "https://play.google.com/store/apps/details?id=ng.com.fairmoney.fairmoney",
            brandAccentHex = 0xFF16A34A
        ),
        NigerianBankPortal(
            id = "carbon",
            displayName = "Carbon",
            shortLabel = "Carbon",
            packageNames = listOf("com.paylater.ng"),
            playStoreUrl = "https://play.google.com/store/apps/details?id=com.paylater.ng",
            brandAccentHex = 0xFF7C3AED
        )
    )

    fun candidatePackages(method: PaymentMethod): List<String> = when (method) {
        PaymentMethod.OPAY -> listOf("team.opay.pay", "team.opay.pay.merchant", "com.opay.pay")
        PaymentMethod.MONIEPOINT -> listOf("com.moniepoint.personal", "com.moniepoint.business")
        PaymentMethod.PALMPAY -> listOf("com.transsnet.palmpay", "com.palmpay.business")
        else -> emptyList()
    }

    fun getGooglePlayStoreUrl(method: PaymentMethod): String = when (method) {
        PaymentMethod.OPAY -> "https://play.google.com/store/apps/details?id=team.opay.pay"
        PaymentMethod.MONIEPOINT -> "https://play.google.com/store/apps/details?id=com.moniepoint.personal"
        PaymentMethod.PALMPAY -> "https://play.google.com/store/apps/details?id=com.transsnet.palmpay"
        PaymentMethod.PAYSTACK -> "https://paystack.com/"
        else -> "https://play.google.com/store"
    }

    fun getGooglePlayMarketUri(method: PaymentMethod): String = when (method) {
        PaymentMethod.OPAY -> "market://details?id=team.opay.pay"
        PaymentMethod.MONIEPOINT -> "market://details?id=com.moniepoint.personal"
        PaymentMethod.PALMPAY -> "market://details?id=com.transsnet.palmpay"
        else -> getGooglePlayStoreUrl(method)
    }

    fun findInstalledMerchantPackage(context: Context, method: PaymentMethod): String? {
        val pm = context.packageManager ?: return null
        for (pkg in candidatePackages(method)) {
            val launchIntent = runCatching { pm.getLaunchIntentForPackage(pkg) }.getOrNull()
            if (launchIntent != null) return pkg
            val hasPkg = runCatching { pm.getPackageInfo(pkg, 0) }.getOrNull() != null
            if (hasPkg) return pkg
        }
        return null
    }

    fun sanitizeAccountNumberForClipboard(rawAccountNumber: String): String {
        val trimmed = rawAccountNumber.trim()
        if (trimmed.isBlank()) return ""
        val compact = trimmed.replace(Regex("""[\s\-]"""), "")
        val standaloneTenDigit = Regex("""(?<!\d)(\d{10})(?!\d)""").find(compact)?.groupValues?.getOrNull(1)
        val candidate = when {
            standaloneTenDigit != null -> standaloneTenDigit
            trimmed.all { it.isDigit() || it.isWhitespace() || it == '-' } -> {
                val digitsOnly = trimmed.filter { it.isDigit() }
                if (digitsOnly.length in 10..11) digitsOnly else ""
            }
            else -> ""
        }
        if (candidate.isBlank() || candidate.all { it == '0' }) return ""
        return candidate
    }

    fun isValidTransferAccountNumber(rawAccountNumber: String): Boolean =
        sanitizeAccountNumberForClipboard(rawAccountNumber).isNotBlank()

    fun isSandboxPlaceholderAccount(rawAccountNumber: String): Boolean {
        val digitsOnly = rawAccountNumber.filter { it.isDigit() }
        return digitsOnly.length >= 10 && digitsOnly.all { it == '0' }
    }

    private fun buildSensitivePlainClip(label: String, value: String): ClipData {
        return ClipData.newPlainText(label, value).apply {
            val extras = PersistableBundle().apply {
                val sensitiveKey = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ClipDescription.EXTRA_IS_SENSITIVE
                } else {
                    "android.content.extra.IS_SENSITIVE"
                }
                putBoolean(sensitiveKey, true)
                putBoolean("android.content.extra.IS_REMOTE_DEVICE", false)
            }
            description.extras = extras
        }
    }

    fun copyAmountToClipboard(
        context: Context,
        plainAmount: String
    ): Boolean {
        if (plainAmount.isBlank()) return false
        return runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return false
            val cleanAmt = plainAmount.trim()
            cm.setPrimaryClip(buildSensitivePlainClip("Shoppapp Payable Amount", cleanAmt))
            true
        }.getOrDefault(false)
    }

    fun copyAccountToClipboard(
        context: Context,
        accountNumber: String,
        plainAmount: String = ""
    ): Boolean {
        val cleanAccount = sanitizeAccountNumberForClipboard(accountNumber)
        if (cleanAccount.isBlank()) return false
        return runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return false
            // Issue two distinct setPrimaryClip calls with EXTRA_IS_SENSITIVE so keyboard bars
            // mask/protect the temporary payment details and avoid keeping persistent plaintext.
            if (plainAmount.isNotBlank()) {
                cm.setPrimaryClip(buildSensitivePlainClip("Shoppapp Payable Amount", plainAmount.trim()))
            }
            cm.setPrimaryClip(buildSensitivePlainClip("Shoppapp Account Number", cleanAccount))
            true
        }.getOrDefault(false)
    }

    fun clearSensitivePaymentClipboard(context: Context): Boolean {
        return runCatching {
            MerchantPaymentOverlayManager.clearOverlay(context)
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                cm.clearPrimaryClip()
            } else {
                cm.setPrimaryClip(buildSensitivePlainClip("Cleared", ""))
            }
            true
        }.getOrDefault(false)
    }

    private fun findActivity(context: Context): Activity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }

    @RequiresApi(Build.VERSION_CODES.O)
    fun buildPaymentPipParams(
        context: Context,
        overlay: ActiveMerchantPaymentOverlay
    ): PictureInPictureParams {
        val icon = Icon.createWithResource(context, R.drawable.shopping_logo_icon_1794752250458)

        val copyAcctPi = PendingIntent.getBroadcast(
            context,
            24911,
            Intent(context, MerchantClipboardActionReceiver::class.java).apply {
                action = MerchantClipboardActionReceiver.ACTION_COPY_MERCHANT_DETAIL
                putExtra(MerchantClipboardActionReceiver.EXTRA_COPY_LABEL, "Shoppapp Account")
                putExtra(MerchantClipboardActionReceiver.EXTRA_COPY_VALUE, overlay.accountNumber)
                putExtra(
                    MerchantClipboardActionReceiver.EXTRA_TOAST_MESSAGE,
                    "Copied Shoppapp Account: ${overlay.accountNumber}"
                )
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val copyAmtPi = PendingIntent.getBroadcast(
            context,
            24912,
            Intent(context, MerchantClipboardActionReceiver::class.java).apply {
                action = MerchantClipboardActionReceiver.ACTION_COPY_MERCHANT_DETAIL
                putExtra(MerchantClipboardActionReceiver.EXTRA_COPY_LABEL, "Payable Amount")
                putExtra(MerchantClipboardActionReceiver.EXTRA_COPY_VALUE, overlay.plainAmount)
                putExtra(
                    MerchantClipboardActionReceiver.EXTRA_TOAST_MESSAGE,
                    "Copied Payable Amount: ${overlay.formattedAmount}"
                )
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val actions = listOf(
            RemoteAction(
                icon,
                "Copy Acct",
                "Copy Shoppapp Account ${overlay.accountNumber}",
                copyAcctPi
            ),
            RemoteAction(
                icon,
                "Copy Amount",
                "Copy Amount ${overlay.formattedAmount}",
                copyAmtPi
            )
        )

        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
            .setActions(actions)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    fun tryEnterPaymentPipMode(
        context: Context,
        overlay: ActiveMerchantPaymentOverlay
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val activity = findActivity(context) ?: return false
        val hasPipFeature = runCatching {
            activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        }.getOrDefault(false)
        if (!hasPipFeature || activity.isFinishing || activity.isDestroyed) return false

        return runCatching {
            val params = buildPaymentPipParams(activity, overlay)
            val entered = activity.enterPictureInPictureMode(params)
            if (entered) {
                MerchantPaymentOverlayManager.markPipEntered()
            }
            entered
        }.getOrDefault(false)
    }

    fun launchInstalledMerchantApp(
        context: Context,
        method: PaymentMethod,
        accountNumber: String,
        accountName: String,
        storeName: String,
        payableAmount: Double
    ): MerchantLaunchResult {
        val cleanAccount = sanitizeAccountNumberForClipboard(accountNumber)
        val installedPkg = findInstalledMerchantPackage(context, method)
        if (cleanAccount.isBlank()) {
            return MerchantLaunchResult(
                launchedInstalledApp = false,
                installedPackageName = installedPkg,
                playStoreUrl = getGooglePlayStoreUrl(method),
                clipboardSet = false,
                embeddedAccountNumber = "",
                embeddedFormattedAmount = "",
                embeddedPlainAmount = "",
                pipEntered = false
            )
        }
        val naira = NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply {
            maximumFractionDigits = 2
        }
        val formattedAmt = naira.format(payableAmount)
        val plainAmt = String.format(Locale.US, "%.2f", payableAmount)
        val clipboardOk = copyAccountToClipboard(context, cleanAccount, plainAmt)

        val overlay = ActiveMerchantPaymentOverlay(
            merchantTitle = method.title,
            packageName = installedPkg,
            accountNumber = cleanAccount,
            accountName = accountName,
            storeName = storeName,
            payableAmount = payableAmount,
            formattedAmount = formattedAmt,
            plainAmount = plainAmt
        )
        MerchantPaymentOverlayManager.startOverlaySession(
            overlay = overlay,
            requestAutoPip = installedPkg != null
        )

        ShopNotificationHelper.notifyActiveMerchantPaymentDetails(
            context = context,
            merchantTitle = method.title,
            accountNumber = cleanAccount,
            accountName = accountName,
            formattedAmount = formattedAmt,
            plainAmount = plainAmt
        )

        if (installedPkg != null) {
            val intent = runCatching {
                context.packageManager?.getLaunchIntentForPackage(installedPkg)
            }.getOrNull()?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra("shoppapp_account_number", cleanAccount)
                putExtra("shoppapp_account_name", accountName)
                putExtra("shoppapp_store_name", storeName)
                putExtra("shoppapp_payable_amount", plainAmt)
                putExtra("shoppapp_formatted_amount", formattedAmt)
                putExtra("account_number", cleanAccount)
                putExtra("accountNumber", cleanAccount)
                putExtra("account_name", accountName)
                putExtra("amount", plainAmt)
                putExtra("AMOUNT", plainAmt)
                putExtra("formatted_amount", formattedAmt)
                putExtra(Intent.EXTRA_TEXT, "$cleanAccount | $formattedAmt | $accountName")
            }

            // Activate floating PiP embedded payment card before bringing up the merchant app
            // so Shoppapp Account Number & Payable Amount remain visible right inside/over the opened app.
            val pipEntered = if (intent != null) tryEnterPaymentPipMode(context, overlay) else false

            val started = if (intent != null) {
                runCatching {
                    context.startActivity(intent)
                    true
                }.getOrDefault(false)
            } else {
                false
            }
            return MerchantLaunchResult(
                launchedInstalledApp = started,
                installedPackageName = installedPkg,
                playStoreUrl = getGooglePlayStoreUrl(method),
                clipboardSet = clipboardOk,
                embeddedAccountNumber = cleanAccount,
                embeddedFormattedAmount = formattedAmt,
                embeddedPlainAmount = plainAmt,
                pipEntered = pipEntered
            )
        }

        // Merchant app not installed — do NOT force-open Google Play; let customer pay in embedded portal or tap install if they have no account.
        return MerchantLaunchResult(
            launchedInstalledApp = false,
            installedPackageName = null,
            playStoreUrl = getGooglePlayStoreUrl(method),
            clipboardSet = clipboardOk,
            embeddedAccountNumber = cleanAccount,
            embeddedFormattedAmount = formattedAmt,
            embeddedPlainAmount = plainAmt,
            pipEntered = false
        )
    }

    fun findInstalledPortalPackage(context: Context, portal: NigerianBankPortal): String? {
        val pm = context.packageManager ?: return null
        for (pkg in portal.packageNames) {
            val launchIntent = runCatching { pm.getLaunchIntentForPackage(pkg) }.getOrNull()
            if (launchIntent != null) return pkg
            val hasPkg = runCatching { pm.getPackageInfo(pkg, 0) }.getOrNull() != null
            if (hasPkg) return pkg
        }
        return null
    }

    fun detectInstalledBankPortals(context: Context): List<Pair<NigerianBankPortal, String>> {
        return supportedBankPortals.mapNotNull { portal ->
            val pkg = findInstalledPortalPackage(context, portal)
            if (pkg != null) portal to pkg else null
        }
    }

    fun isOpayOrMoniepointPortal(portalId: String): Boolean =
        portalId.equals("opay", ignoreCase = true) ||
            portalId.equals("moniepoint", ignoreCase = true)

    fun resolvePortalTransferDestination(
        portalId: String,
        paystackOneTimeBankName: String,
        paystackOneTimeAccountNumber: String,
        paystackOneTimeAccountName: String,
        adminConventionalBankName: String = "",
        adminConventionalAccountNumber: String = "",
        adminConventionalAccountName: String = "Shoppapp",
        adminOpayNumber: String = "",
        adminOpayName: String = "Shoppapp",
        adminMoniepointNumber: String = "",
        adminMoniepointName: String = "Shoppapp",
        storeName: String = "Shoppapp"
    ): ResolvedPortalTransferDestination {
        val cleanPaystackAcct = sanitizeAccountNumberForClipboard(paystackOneTimeAccountNumber)
            .ifBlank { paystackOneTimeAccountNumber.trim() }
        val cleanConvAcct = sanitizeAccountNumberForClipboard(adminConventionalAccountNumber)
        val cleanOpayAcct = sanitizeAccountNumberForClipboard(adminOpayNumber)
        val cleanMonieAcct = sanitizeAccountNumberForClipboard(adminMoniepointNumber)
        val safeStore = storeName.ifBlank { "Shoppapp" }

        if (isOpayOrMoniepointPortal(portalId)) {
            if (cleanConvAcct.isNotBlank()) {
                return ResolvedPortalTransferDestination(
                    bankName = adminConventionalBankName.ifBlank { "$safeStore Conventional Bank" },
                    accountNumber = cleanConvAcct,
                    accountName = adminConventionalAccountName.ifBlank { safeStore },
                    isAdminConventionalAccount = true,
                    railBadge = "Admin Conventional Account ($safeStore) • Accepted by OPay & Moniepoint"
                )
            }
            if (portalId.equals("opay", ignoreCase = true) && cleanOpayAcct.isNotBlank()) {
                return ResolvedPortalTransferDestination(
                    bankName = "OPay",
                    accountNumber = cleanOpayAcct,
                    accountName = adminOpayName.ifBlank { safeStore },
                    isAdminConventionalAccount = true,
                    railBadge = "Admin OPay Merchant Account ($safeStore)"
                )
            }
            if (portalId.equals("moniepoint", ignoreCase = true) && cleanMonieAcct.isNotBlank()) {
                return ResolvedPortalTransferDestination(
                    bankName = "Moniepoint MFB",
                    accountNumber = cleanMonieAcct,
                    accountName = adminMoniepointName.ifBlank { safeStore },
                    isAdminConventionalAccount = true,
                    railBadge = "Admin Moniepoint Merchant Account ($safeStore)"
                )
            }
        }

        return ResolvedPortalTransferDestination(
            bankName = paystackOneTimeBankName.ifBlank { "Paystack-Titan" },
            accountNumber = cleanPaystackAcct,
            accountName = paystackOneTimeAccountName.ifBlank { safeStore },
            isAdminConventionalAccount = false,
            railBadge = "Paystack One-Time Account (${paystackOneTimeBankName.ifBlank { "Paystack-Titan / Wema" }})"
        )
    }

    fun launchBankPortalForOneTimeAccount(
        context: Context,
        portal: NigerianBankPortal,
        recipientBankName: String,
        accountNumber: String,
        accountName: String,
        storeName: String,
        payableAmount: Double
    ): MerchantLaunchResult {
        val cleanAccount = sanitizeAccountNumberForClipboard(accountNumber)
        val installedPkg = findInstalledPortalPackage(context, portal)
        if (cleanAccount.isBlank()) {
            return MerchantLaunchResult(
                launchedInstalledApp = false,
                installedPackageName = installedPkg,
                playStoreUrl = portal.playStoreUrl,
                clipboardSet = false
            )
        }
        val naira = NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply {
            maximumFractionDigits = 2
        }
        val formattedAmt = naira.format(payableAmount)
        val plainAmt = String.format(Locale.US, "%.2f", payableAmount)
        val clipboardOk = copyAccountToClipboard(context, cleanAccount, plainAmt)
        val bankDisplay = recipientBankName.ifBlank { "Paystack-Titan" }

        val overlay = ActiveMerchantPaymentOverlay(
            merchantTitle = "$bankDisplay via ${portal.displayName}",
            packageName = installedPkg,
            accountNumber = cleanAccount,
            accountName = "$bankDisplay • ${accountName.ifBlank { storeName }}",
            storeName = storeName.ifBlank { "Shoppapp" },
            payableAmount = payableAmount,
            formattedAmount = formattedAmt,
            plainAmount = plainAmt
        )
        MerchantPaymentOverlayManager.startOverlaySession(
            overlay = overlay,
            requestAutoPip = installedPkg != null
        )

        ShopNotificationHelper.notifyActiveMerchantPaymentDetails(
            context = context,
            merchantTitle = "$bankDisplay (${portal.displayName})",
            accountNumber = cleanAccount,
            accountName = accountName.ifBlank { storeName },
            formattedAmount = formattedAmt,
            plainAmount = plainAmt
        )

        if (installedPkg != null) {
            val intent = runCatching {
                context.packageManager?.getLaunchIntentForPackage(installedPkg)
            }.getOrNull()?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra("shoppapp_account_number", cleanAccount)
                putExtra("shoppapp_account_name", accountName)
                putExtra("shoppapp_store_name", storeName)
                putExtra("shoppapp_payable_amount", plainAmt)
                putExtra("shoppapp_formatted_amount", formattedAmt)
                putExtra("account_number", cleanAccount)
                putExtra("accountNumber", cleanAccount)
                putExtra("bank_name", bankDisplay)
                putExtra("amount", plainAmt)
                putExtra("AMOUNT", plainAmt)
                putExtra("formatted_amount", formattedAmt)
                putExtra(Intent.EXTRA_TEXT, "$cleanAccount | $bankDisplay | $formattedAmt | $accountName")
            }

            val pipEntered = if (intent != null) tryEnterPaymentPipMode(context, overlay) else false
            val started = if (intent != null) {
                runCatching {
                    context.startActivity(intent)
                    true
                }.getOrDefault(false)
            } else {
                false
            }
            return MerchantLaunchResult(
                launchedInstalledApp = started,
                installedPackageName = installedPkg,
                playStoreUrl = portal.playStoreUrl,
                clipboardSet = clipboardOk,
                embeddedAccountNumber = cleanAccount,
                embeddedFormattedAmount = formattedAmt,
                embeddedPlainAmount = plainAmt,
                pipEntered = pipEntered
            )
        }

        return MerchantLaunchResult(
            launchedInstalledApp = false,
            installedPackageName = null,
            playStoreUrl = portal.playStoreUrl,
            clipboardSet = clipboardOk,
            embeddedAccountNumber = cleanAccount,
            embeddedFormattedAmount = formattedAmt,
            embeddedPlainAmount = plainAmt,
            pipEntered = false
        )
    }

    fun openGooglePlayForBankPortal(context: Context, portal: NigerianBankPortal): Boolean {
        val pkg = portal.packageNames.firstOrNull().orEmpty()
        if (pkg.isNotBlank()) {
            val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val marketOk = runCatching {
                context.startActivity(marketIntent)
                true
            }.getOrDefault(false)
            if (marketOk) return true
        }
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(portal.playStoreUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(webIntent)
            true
        }.getOrDefault(false)
    }

    fun openGooglePlayForNewCustomer(context: Context, method: PaymentMethod): Boolean {
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse(getGooglePlayMarketUri(method))).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val marketOk = runCatching {
            context.startActivity(marketIntent)
            true
        }.getOrDefault(false)
        if (marketOk) return true

        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(getGooglePlayStoreUrl(method))).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(webIntent)
            true
        }.getOrDefault(false)
    }
}
