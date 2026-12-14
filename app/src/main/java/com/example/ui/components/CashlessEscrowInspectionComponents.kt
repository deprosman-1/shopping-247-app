package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.MainViewModel
import com.example.data.model.CashlessEscrowState
import com.example.data.model.CashlessPaymentMode
import com.example.data.model.EscrowStatus
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.ui.theme.AccentGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.PaystackNavy
import com.example.ui.theme.PaystackTeal
import com.example.ui.theme.SuccessGreen
import com.example.util.MerchantAppLauncher
import com.example.util.NigerianBankPortal
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale

@Composable
fun IsolatedCountdownBadge(
    expiresAtMs: Long,
    isActive: Boolean,
    prefix: String = "EXP ",
    expiredText: String = "00:00",
    containerColor: Color = AccentGold.copy(alpha = 0.18f),
    textColor: Color = Color(0xFFB45309),
    textSize: androidx.compose.ui.unit.TextUnit = 10.5.sp,
    modifier: Modifier = Modifier,
    onExpired: (() -> Unit)? = null
) {
    var remainingMs by remember(expiresAtMs, isActive) {
        mutableLongStateOf((expiresAtMs - System.currentTimeMillis()).coerceAtLeast(0L))
    }
    LaunchedEffect(expiresAtMs, isActive) {
        if (!isActive) return@LaunchedEffect
        var cur = (expiresAtMs - System.currentTimeMillis()).coerceAtLeast(0L)
        remainingMs = cur
        while (cur > 0L && isActive) {
            delay(1_000L)
            cur = (expiresAtMs - System.currentTimeMillis()).coerceAtLeast(0L)
            remainingMs = cur
        }
        if (cur <= 0L) {
            onExpired?.invoke()
        }
    }
    val secs = (remainingMs / 1000L).coerceAtLeast(0L)
    val timerText = String.format(Locale.US, "%02d:%02d", secs / 60L, secs % 60L)
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        modifier = modifier
    ) {
        Text(
            text = if (remainingMs > 0L) "$prefix$timerText" else expiredText,
            fontSize = textSize,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            color = textColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun CustomerOneTimeVirtualAccountCard(
    bankName: String,
    accountNumber: String,
    accountName: String,
    amountNaira: Double,
    expiresAtMs: Long,
    reference: String,
    isPaymentConfirmed: Boolean,
    isCheckingStatus: Boolean = false,
    onCheckStatus: () -> Unit = {},
    storeName: String = "Shoppapp",
    adminConventionalBankName: String = "",
    adminConventionalAccountNumber: String = "",
    adminConventionalAccountName: String = "Shoppapp",
    adminOpayNumber: String = "",
    adminOpayName: String = "Shoppapp",
    adminMoniepointNumber: String = "",
    adminMoniepointName: String = "Shoppapp",
    onNotifyConventionalTransferSent: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val nairaFmt = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply { maximumFractionDigits = 0 }
    }
    LaunchedEffect(isPaymentConfirmed) {
        if (isPaymentConfirmed) {
            MerchantAppLauncher.clearSensitivePaymentClipboard(context)
        }
    }
    val statusColor = if (isPaymentConfirmed) SuccessGreen else PaystackTeal

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = statusColor.copy(alpha = 0.09f),
        border = BorderStroke(1.5.dp, statusColor.copy(alpha = 0.6f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("one_time_virtual_account_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (isPaymentConfirmed) Icons.Default.CheckCircle else Icons.Default.AccountBalance,
                        contentDescription = "Paystack One-Time Virtual Account",
                        tint = statusColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isPaymentConfirmed) "Payment Confirmed — Locked in Escrow" else "Waiting for transfer...",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black,
                        color = statusColor,
                        modifier = Modifier.testTag("virtual_account_live_status")
                    )
                }
                if (!isPaymentConfirmed) {
                    IsolatedCountdownBadge(
                        expiresAtMs = expiresAtMs,
                        isActive = true,
                        prefix = "EXP ",
                        expiredText = "EXPIRED",
                        modifier = Modifier.testTag("virtual_account_expiry_badge"),
                        onExpired = {
                            MerchantAppLauncher.clearSensitivePaymentClipboard(context)
                        }
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(bankName.ifBlank { "Paystack-Titan Bank" }, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = statusColor)
                        Text(
                            text = accountNumber.ifBlank { "Generating NUBAN..." },
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.testTag("virtual_account_number_text")
                        )
                        Text(
                            text = accountName.ifBlank { "Shoppapp One-Time Checkout" },
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Exact Amount: ${nairaFmt.format(amountNaira)} • Ref: $reference",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Button(
                        enabled = accountNumber.isNotBlank(),
                        onClick = {
                            val cleanAcct = MerchantAppLauncher.sanitizeAccountNumberForClipboard(accountNumber)
                                .ifBlank { accountNumber.trim() }
                            val plainAmt = String.format(Locale.US, "%.2f", amountNaira)
                            val copiedBoth = MerchantAppLauncher.copyAccountToClipboard(context, cleanAcct, plainAmt)
                            if (!copiedBoth) {
                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cb.setPrimaryClip(ClipData.newPlainText("Paystack Account", cleanAcct))
                            }
                            Toast.makeText(
                                context,
                                "Copied $cleanAcct ($bankName) & exact amount ${nairaFmt.format(amountNaira)} — paste inside your bank app",
                                Toast.LENGTH_LONG
                            ).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PaystackTeal, contentColor = PaystackNavy),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("copy_virtual_account_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy Account Number", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy", fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                }
            }

            if (!isPaymentConfirmed && accountNumber.isNotBlank()) {
                DirectBankPortalLauncherSection(
                    recipientBankName = bankName.ifBlank { "Paystack-Titan" },
                    accountNumber = accountNumber,
                    accountName = accountName.ifBlank { storeName },
                    storeName = storeName,
                    amountNaira = amountNaira,
                    adminConventionalBankName = adminConventionalBankName,
                    adminConventionalAccountNumber = adminConventionalAccountNumber,
                    adminConventionalAccountName = adminConventionalAccountName,
                    adminOpayNumber = adminOpayNumber,
                    adminOpayName = adminOpayName,
                    adminMoniepointNumber = adminMoniepointNumber,
                    adminMoniepointName = adminMoniepointName
                )
            }

            if (!isPaymentConfirmed) {
                if (onNotifyConventionalTransferSent != null && (
                        MerchantAppLauncher.isValidTransferAccountNumber(adminConventionalAccountNumber) ||
                            MerchantAppLauncher.isValidTransferAccountNumber(adminOpayNumber) ||
                            MerchantAppLauncher.isValidTransferAccountNumber(adminMoniepointNumber)
                        )
                ) {
                    OutlinedButton(
                        onClick = { onNotifyConventionalTransferSent("OPay / Moniepoint / Bank") },
                        border = BorderStroke(1.2.dp, AccentGold),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("one_time_card_notify_conventional_paid_button")
                    ) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = "Lock Conventional Transfer in Escrow",
                            tint = Color(0xFFB45309),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Paid Admin Account via OPay / Moniepoint / Bank? Lock 1-Hr Escrow",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFFB45309)
                        )
                    }
                }

                OutlinedButton(
                    enabled = !isCheckingStatus,
                    onClick = onCheckStatus,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("check_virtual_account_webhook_button")
                ) {
                    Icon(Icons.Default.Sync, contentDescription = "Check Paystack Webhook Status", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isCheckingStatus) "Checking Paystack Webhook..." else "Refresh Payment Confirmation",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun DirectBankPortalLauncherSection(
    recipientBankName: String,
    accountNumber: String,
    accountName: String,
    storeName: String,
    amountNaira: Double,
    adminConventionalBankName: String = "",
    adminConventionalAccountNumber: String = "",
    adminConventionalAccountName: String = "Shoppapp",
    adminOpayNumber: String = "",
    adminOpayName: String = "Shoppapp",
    adminMoniepointNumber: String = "",
    adminMoniepointName: String = "Shoppapp",
    onNotifyConventionalTransferSent: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val nairaFmt = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply { maximumFractionDigits = 0 }
    }
    val installedPortals = remember(context) {
        MerchantAppLauncher.detectInstalledBankPortals(context)
    }
    val installedIds = remember(installedPortals) {
        installedPortals.map { it.first.id }.toSet()
    }
    var showAllBanksDialog by remember { mutableStateOf(false) }
    var missingPortalPrompt by remember { mutableStateOf<NigerianBankPortal?>(null) }

    val quickPortals = remember(installedIds) {
        val defaultTopIds = listOf("opay", "moniepoint", "palmpay")
        val installedFirst = installedPortals.map { it.first }
        val defaults = MerchantAppLauncher.supportedBankPortals.filter { it.id in defaultTopIds }
        (installedFirst + defaults).distinctBy { it.id }
    }

    val hasAdminConvRouting = remember(
        adminConventionalAccountNumber,
        adminOpayNumber,
        adminMoniepointNumber
    ) {
        MerchantAppLauncher.isValidTransferAccountNumber(adminConventionalAccountNumber) ||
            MerchantAppLauncher.isValidTransferAccountNumber(adminOpayNumber) ||
            MerchantAppLauncher.isValidTransferAccountNumber(adminMoniepointNumber)
    }

    fun resolveForPortal(portal: NigerianBankPortal) = MerchantAppLauncher.resolvePortalTransferDestination(
        portalId = portal.id,
        paystackOneTimeBankName = recipientBankName,
        paystackOneTimeAccountNumber = accountNumber,
        paystackOneTimeAccountName = accountName,
        adminConventionalBankName = adminConventionalBankName,
        adminConventionalAccountNumber = adminConventionalAccountNumber,
        adminConventionalAccountName = adminConventionalAccountName,
        adminOpayNumber = adminOpayNumber,
        adminOpayName = adminOpayName,
        adminMoniepointNumber = adminMoniepointNumber,
        adminMoniepointName = adminMoniepointName,
        storeName = storeName
    )

    fun openPortal(portal: NigerianBankPortal) {
        val dest = resolveForPortal(portal)
        val result = MerchantAppLauncher.launchBankPortalForOneTimeAccount(
            context = context,
            portal = portal,
            recipientBankName = dest.bankName,
            accountNumber = dest.accountNumber,
            accountName = dest.accountName,
            storeName = storeName,
            payableAmount = amountNaira
        )
        if (result.launchedInstalledApp) {
            Toast.makeText(
                context,
                "Opening ${portal.displayName} • Copied ${result.embeddedAccountNumber} (${dest.bankName}) & ${result.embeddedFormattedAmount}",
                Toast.LENGTH_LONG
            ).show()
        } else {
            missingPortalPrompt = portal
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CyberCyan.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("direct_bank_portal_launcher_section")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.PhoneAndroid,
                        contentDescription = "Open Customer Bank Portal",
                        tint = CyberCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "OPEN BANK PORTAL & PASTE ACCOUNT",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        color = CyberCyan
                    )
                }
                if (installedPortals.isNotEmpty()) {
                    Text(
                        text = "${installedPortals.size} installed",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = SuccessGreen
                    )
                }
            }

            Text(
                text = if (hasAdminConvRouting) {
                    "• OPay & Moniepoint auto-copy Admin Conventional Account (${adminConventionalBankName.ifBlank { storeName }}: ${adminConventionalAccountNumber.ifBlank { adminOpayNumber.ifBlank { adminMoniepointNumber } }}) so merchants never reject Paystack-Titan.\n" +
                        "• Paystack-Titan, Wema & Linked Banks (Kuda, GTBank, Access, Zenith, PalmPay) copy $accountNumber (${recipientBankName.ifBlank { "Paystack-Titan" }})."
                } else {
                    "Tap your bank app below — we auto-copy ${accountNumber} & ${nairaFmt.format(amountNaira)}, float it on screen, and open your app directly. Select '${recipientBankName.ifBlank { "Paystack-Titan" }}' then Paste."
                },
                fontSize = 10.5.sp,
                lineHeight = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickPortals.forEach { portal ->
                    val isInstalled = portal.id in installedIds
                    val brandColor = Color(portal.brandAccentHex)
                    Button(
                        onClick = { openPortal(portal) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isInstalled) brandColor else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (isInstalled) Color.White else MaterialTheme.colorScheme.onSurface
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("open_bank_portal_${portal.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInNew,
                            contentDescription = "Open ${portal.displayName}",
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (isInstalled) "Open ${portal.shortLabel}" else portal.shortLabel,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        val otherInstalled = installedPortals.filter {
                            it.first.id !in setOf("opay", "moniepoint", "palmpay")
                        }
                        if (otherInstalled.size == 1 && installedPortals.size == 1) {
                            openPortal(otherInstalled.first().first)
                        } else {
                            showAllBanksDialog = true
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.2.dp, CyberCyan),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("open_bank_portal_all_banks")
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountBalance,
                        contentDescription = "Choose Bank App",
                        tint = CyberCyan,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Other Bank App",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = CyberCyan
                    )
                }
            }
        }
    }

    if (showAllBanksDialog) {
        val sortedPortals = remember(installedIds) {
            MerchantAppLauncher.supportedBankPortals.sortedByDescending { it.id in installedIds }
        }
        AlertDialog(
            onDismissRequest = { showAllBanksDialog = false },
            title = {
                Text(
                    text = "Open Your Merchant / Bank App",
                    fontWeight = FontWeight.Black,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Account ${accountNumber} (${recipientBankName}) & ${nairaFmt.format(amountNaira)} will auto-copy so you can paste straight into Transfer.",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    sortedPortals.forEach { portal ->
                        val installed = portal.id in installedIds
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (installed) Color(portal.brandAccentHex).copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = BorderStroke(
                                1.dp,
                                if (installed) Color(portal.brandAccentHex) else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = portal.displayName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = if (installed) "Installed on phone • 1-tap open & paste" else "Not detected • Tap to install or copy",
                                        fontSize = 10.5.sp,
                                        color = if (installed) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = {
                                        showAllBanksDialog = false
                                        openPortal(portal)
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (installed) Color(portal.brandAccentHex) else MaterialTheme.colorScheme.primary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("bank_picker_launch_${portal.id}")
                                ) {
                                    Text(
                                        text = if (installed) "Open" else "Install",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAllBanksDialog = false }) {
                    Text("Close", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    missingPortalPrompt?.let { missingPortal ->
        val otherInstalled = installedPortals.firstOrNull()?.first
        val missingDest = resolveForPortal(missingPortal)
        AlertDialog(
            onDismissRequest = { missingPortalPrompt = null },
            title = {
                Text(
                    text = "${missingPortal.displayName} Not Detected",
                    fontWeight = FontWeight.Black,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Account ${missingDest.accountNumber} (${missingDest.bankName}) & exact amount (${nairaFmt.format(amountNaira)}) are already copied to your clipboard and notification bar.",
                        fontSize = 12.sp
                    )
                    if (otherInstalled != null) {
                        Text(
                            text = "We detected ${otherInstalled.displayName} installed on your phone — you can open it directly or choose another bank app.",
                            fontSize = 12.sp,
                            color = SuccessGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            confirmButton = {
                if (otherInstalled != null) {
                    Button(
                        onClick = {
                            missingPortalPrompt = null
                            openPortal(otherInstalled)
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Open ${otherInstalled.shortLabel}", fontWeight = FontWeight.Black)
                    }
                } else {
                    Button(
                        onClick = {
                            missingPortalPrompt = null
                            MerchantAppLauncher.openGooglePlayForBankPortal(context, missingPortal)
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Install ${missingPortal.shortLabel}", fontWeight = FontWeight.Black)
                    }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = {
                            missingPortalPrompt = null
                            showAllBanksDialog = true
                        }
                    ) {
                        Text("All Banks")
                    }
                    TextButton(onClick = { missingPortalPrompt = null }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }
}

@Composable
fun AdminConventionalAccountTransferCard(
    bankName: String,
    accountNumber: String,
    accountName: String,
    amountNaira: Double,
    storeName: String = "Shoppapp",
    adminOpayNumber: String = "",
    adminOpayName: String = "Shoppapp",
    adminMoniepointNumber: String = "",
    adminMoniepointName: String = "Shoppapp",
    reference: String = "",
    isEscrowLocked: Boolean = false,
    onNotifyAdminPaid: (() -> Unit)? = null,
    onCheckEscrowStatus: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val nairaFmt = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply { maximumFractionDigits = 0 }
    }
    val cleanConvAcct = MerchantAppLauncher.sanitizeAccountNumberForClipboard(accountNumber)
    val cleanOpay = MerchantAppLauncher.sanitizeAccountNumberForClipboard(adminOpayNumber)
    val cleanMonie = MerchantAppLauncher.sanitizeAccountNumberForClipboard(adminMoniepointNumber)
    val primaryAcct = cleanConvAcct.ifBlank { cleanOpay }.ifBlank { cleanMonie }
    val primaryBank = when {
        cleanConvAcct.isNotBlank() -> bankName.ifBlank { "$storeName Conventional Bank" }
        cleanOpay.isNotBlank() -> "OPay"
        cleanMonie.isNotBlank() -> "Moniepoint MFB"
        else -> bankName.ifBlank { "$storeName Conventional Bank" }
    }
    val primaryHolder = when {
        cleanConvAcct.isNotBlank() -> accountName.ifBlank { storeName }
        cleanOpay.isNotBlank() -> adminOpayName.ifBlank { storeName }
        else -> adminMoniepointName.ifBlank { storeName }
    }
    var missingAppPrompt by remember { mutableStateOf<NigerianBankPortal?>(null) }
    var showOtherBanksDialog by remember { mutableStateOf(false) }

    fun launchOpayOrMoniepoint(portalId: String) {
        val portal = MerchantAppLauncher.supportedBankPortals.firstOrNull { it.id == portalId } ?: return
        val dest = MerchantAppLauncher.resolvePortalTransferDestination(
            portalId = portal.id,
            paystackOneTimeBankName = primaryBank,
            paystackOneTimeAccountNumber = primaryAcct,
            paystackOneTimeAccountName = primaryHolder,
            adminConventionalBankName = bankName,
            adminConventionalAccountNumber = accountNumber,
            adminConventionalAccountName = accountName,
            adminOpayNumber = adminOpayNumber,
            adminOpayName = adminOpayName,
            adminMoniepointNumber = adminMoniepointNumber,
            adminMoniepointName = adminMoniepointName,
            storeName = storeName
        )
        if (dest.accountNumber.isBlank()) {
            Toast.makeText(
                context,
                "Admin has not entered a Shoppapp Conventional Bank / OPay / Moniepoint number yet.",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        val res = MerchantAppLauncher.launchBankPortalForOneTimeAccount(
            context = context,
            portal = portal,
            recipientBankName = dest.bankName,
            accountNumber = dest.accountNumber,
            accountName = dest.accountName,
            storeName = storeName,
            payableAmount = amountNaira
        )
        if (res.launchedInstalledApp) {
            Toast.makeText(
                context,
                "Opening ${portal.displayName} • Copied ${res.embeddedAccountNumber} (${dest.bankName}) & ${res.embeddedFormattedAmount}",
                Toast.LENGTH_LONG
            ).show()
        } else {
            missingAppPrompt = portal
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isEscrowLocked) SuccessGreen.copy(alpha = 0.10f) else AccentGold.copy(alpha = 0.09f),
        border = BorderStroke(1.3.dp, if (isEscrowLocked) SuccessGreen else AccentGold.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_conventional_transfer_card")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (isEscrowLocked) Icons.Default.Verified else Icons.Default.AccountBalance,
                        contentDescription = "Admin Conventional Bank Account",
                        tint = if (isEscrowLocked) SuccessGreen else Color(0xFFB45309),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "OPAY, MONIEPOINT & BANK • ADMIN ($storeName) ESCROW ACCOUNT",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isEscrowLocked) SuccessGreen else Color(0xFFB45309)
                    )
                }
            }

            if (primaryAcct.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = primaryBank,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = PaystackTeal
                            )
                            Text(
                                text = primaryAcct,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.testTag("admin_conventional_account_number_text")
                            )
                            Text(
                                text = "Account Name: $primaryHolder",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Exact Amount: ${nairaFmt.format(amountNaira)}" +
                                    if (reference.isNotBlank()) " • Ref: $reference" else "",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = CyberCyan
                            )
                        }
                        Button(
                            onClick = {
                                val plainAmt = String.format(Locale.US, "%.2f", amountNaira)
                                MerchantAppLauncher.copyAccountToClipboard(context, primaryAcct, plainAmt)
                                Toast.makeText(
                                    context,
                                    "Copied $primaryAcct ($primaryBank • $primaryHolder) & ${nairaFmt.format(amountNaira)}",
                                    Toast.LENGTH_LONG
                                ).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PaystackTeal, contentColor = PaystackNavy),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("copy_admin_conventional_account_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy Conventional Account", modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy", fontWeight = FontWeight.Black, fontSize = 11.5.sp)
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Admin Conventional Bank Account not yet set in Store Settings. Admin can configure it under Store Phones, Address & Accounts.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (cleanOpay.isNotBlank() && cleanOpay != primaryAcct) {
                Text(
                    text = "Admin OPay Option: $cleanOpay (${adminOpayName.ifBlank { storeName }})",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (cleanMonie.isNotBlank() && cleanMonie != primaryAcct) {
                Text(
                    text = "Admin Moniepoint Option: $cleanMonie (${adminMoniepointName.ifBlank { storeName }})",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = "OPay, Moniepoint & any conventional bank users: transfer to the Admin ($storeName) Conventional Account above. Once confirmed, funds lock in Escrow with your 4-digit Delivery OTP and auto-release to Shoppapp 1 hour after delivery.",
                fontSize = 10.5.sp,
                lineHeight = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!isEscrowLocked && primaryAcct.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { launchOpayOrMoniepoint("opay") },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C48C), contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("open_conv_opay_portal_button")
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = "Open OPay", modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Open OPay", fontSize = 11.5.sp, fontWeight = FontWeight.Black)
                    }
                    Button(
                        onClick = { launchOpayOrMoniepoint("moniepoint") },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8), contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("open_conv_moniepoint_portal_button")
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = "Open Moniepoint", modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Open Moniepoint", fontSize = 11.5.sp, fontWeight = FontWeight.Black)
                    }
                    Button(
                        onClick = { launchOpayOrMoniepoint("palmpay") },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED), contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("open_conv_palmpay_portal_button")
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = "Open PalmPay", modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PalmPay", fontSize = 11.5.sp, fontWeight = FontWeight.Black)
                    }
                    OutlinedButton(
                        onClick = { showOtherBanksDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.2.dp, CyberCyan),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("open_conv_other_bank_portal_button")
                    ) {
                        Icon(Icons.Default.AccountBalance, contentDescription = "Other Bank App", tint = CyberCyan, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Other Bank App", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = CyberCyan)
                    }
                }
            }

            if (!isEscrowLocked && onNotifyAdminPaid != null) {
                OutlinedButton(
                    onClick = onNotifyAdminPaid,
                    border = BorderStroke(1.2.dp, SuccessGreen),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("notify_admin_conventional_paid_button")
                ) {
                    Icon(Icons.Default.Lock, contentDescription = "Alert Admin Paid", tint = SuccessGreen, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("I Sent Transfer — Alert Admin to Lock 1-Hr Escrow", fontSize = 11.5.sp, fontWeight = FontWeight.Black, color = SuccessGreen)
                }
            }

            if (!isEscrowLocked && onCheckEscrowStatus != null) {
                TextButton(
                    onClick = onCheckEscrowStatus,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("check_conventional_escrow_status_button")
                ) {
                    Icon(Icons.Default.Sync, contentDescription = "Check Escrow Status", modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Refresh Escrow & Delivery OTP Status", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showOtherBanksDialog) {
        AlertDialog(
            onDismissRequest = { showOtherBanksDialog = false },
            title = {
                Text(
                    text = "Pay Admin Account From Any Bank",
                    fontWeight = FontWeight.Black,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Account $primaryAcct ($primaryBank • $primaryHolder) & ${nairaFmt.format(amountNaira)} will auto-copy so you can pay from any Nigerian bank and lock in 1-Hour Escrow.",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    MerchantAppLauncher.supportedBankPortals.forEach { portal ->
                        Button(
                            onClick = {
                                showOtherBanksDialog = false
                                launchOpayOrMoniepoint(portal.id)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(portal.brandAccentHex)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Open ${portal.displayName}", fontWeight = FontWeight.Black, color = Color.White)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showOtherBanksDialog = false }) {
                    Text("Close", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    missingAppPrompt?.let { portal ->
        AlertDialog(
            onDismissRequest = { missingAppPrompt = null },
            title = { Text("${portal.displayName} Not Detected", fontWeight = FontWeight.Black, fontSize = 16.sp) },
            text = {
                Text(
                    text = "Copied $primaryAcct ($primaryBank • $primaryHolder) and ${nairaFmt.format(amountNaira)}. Paste it into ${portal.displayName} or give it to any ${portal.displayName} POS merchant.",
                    fontSize = 12.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        missingAppPrompt = null
                        MerchantAppLauncher.openGooglePlayForBankPortal(context, portal)
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Install ${portal.shortLabel}", fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { missingAppPrompt = null }) { Text("Close") }
            }
        )
    }
}

@Composable
fun DoorstepCashlessPaymentSheet(
    order: Order,
    onGenerateDoorstepChannel: (CashlessPaymentMode) -> Unit,
    onCheckPaymentStatus: () -> Unit,
    onOpenPaystackUrl: (String, String) -> Unit = { _, _ -> },
    storeProfile: com.example.data.model.StoreProfileConfig = com.example.data.model.StoreProfileConfig(),
    modifier: Modifier = Modifier
) {
    if (order.paymentMethod != PaymentMethod.CASH_ON_DELIVERY || order.status == OrderStatus.CANCELLED) return
    val isPaid = order.isCreditAlertConfirmed || order.cashlessState != CashlessEscrowState.UNPAID
    val context = LocalContext.current
    var selectedTab by remember(order.orderId, order.cashlessPaymentMode) {
        mutableStateOf(
            if (order.cashlessPaymentMode == CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK) {
                CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK
            } else {
                CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT
            }
        )
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isPaid) SuccessGreen.copy(alpha = 0.08f) else CyberCyan.copy(alpha = 0.08f),
        border = BorderStroke(1.3.dp, if (isPaid) SuccessGreen else CyberCyan.copy(alpha = 0.6f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("doorstep_cashless_sheet_${order.orderId}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PAY ON ARRIVAL — 100% CASHLESS DOORSTEP",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isPaid) SuccessGreen else CyberCyan
                    )
                    Text(
                        text = if (isPaid) {
                            "Payment Confirmed — Rider cleared to hand over item & verify 4-Digit OTP"
                        } else {
                            "Inspect sealed package, then pay digitally via 1-Time Account or Doorstep QR/SMS"
                        },
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!isPaid) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedTab == CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT,
                        onClick = { selectedTab = CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT },
                        label = { Text("1-Time Bank Transfer", fontSize = 11.5.sp, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("doorstep_mode_transfer_${order.orderId}")
                    )
                    FilterChip(
                        selected = selectedTab == CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK,
                        onClick = { selectedTab = CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK },
                        label = { Text("Doorstep QR / SMS Link", fontSize = 11.5.sp, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("doorstep_mode_qr_${order.orderId}")
                    )
                }

                if (selectedTab == CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT) {
                    if (order.virtualAccountNumber.isNotBlank()) {
                        CustomerOneTimeVirtualAccountCard(
                            bankName = order.virtualBankName,
                            accountNumber = order.virtualAccountNumber,
                            accountName = order.virtualAccountName,
                            amountNaira = order.totalAmount,
                            expiresAtMs = order.virtualAccountExpiresAtMs.takeIf { it > 0L }
                                ?: (System.currentTimeMillis() + MainViewModel.ONE_TIME_VIRTUAL_ACCOUNT_MS),
                            reference = order.paymentReference,
                            isPaymentConfirmed = false,
                            onCheckStatus = onCheckPaymentStatus,
                            storeName = storeProfile.storeName,
                            adminConventionalBankName = storeProfile.extraBankName,
                            adminConventionalAccountNumber = storeProfile.extraBankAccountNumber,
                            adminConventionalAccountName = storeProfile.extraBankAccountName.ifBlank { storeProfile.storeName },
                            adminOpayNumber = storeProfile.opayAccountNumber,
                            adminOpayName = storeProfile.opayAccountName.ifBlank { storeProfile.storeName },
                            adminMoniepointNumber = storeProfile.moniepointAccountNumber,
                            adminMoniepointName = storeProfile.moniepointAccountName.ifBlank { storeProfile.storeName }
                        )
                    } else {
                        Button(
                            onClick = { onGenerateDoorstepChannel(CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT) },
                            colors = ButtonDefaults.buttonColors(containerColor = PaystackTeal, contentColor = PaystackNavy),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("generate_doorstep_account_${order.orderId}")
                        ) {
                            Icon(Icons.Default.AccountBalance, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Generate Doorstep 1-Time Account", fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                } else {
                    val qrData = order.doorstepQrPayload.ifBlank { order.doorstepPaymentUrl }
                    if (qrData.isNotBlank()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QrCodeView(
                                content = qrData,
                                modifier = Modifier
                                    .size(168.dp)
                                    .testTag("doorstep_qr_code_${order.orderId}")
                            )
                            Text(
                                text = "Scan Doorstep QR or use SMS Paystack Link (Card / Bank / USSD)",
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                if (order.doorstepPaymentUrl.isNotBlank()) {
                                    Button(
                                        onClick = { onOpenPaystackUrl(order.doorstepPaymentUrl, order.paymentReference) },
                                        colors = ButtonDefaults.buttonColors(containerColor = PaystackTeal, contentColor = PaystackNavy),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("open_doorstep_sms_link_${order.orderId}")
                                    ) {
                                        Text("Open Link", fontWeight = FontWeight.Black, fontSize = 11.5.sp)
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cb.setPrimaryClip(ClipData.newPlainText("Paystack Link", qrData))
                                        Toast.makeText(context, "Copied Doorstep Payment Link!", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Text("Copy SMS Link", fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                                }
                            }
                        }
                    } else {
                        Button(
                            onClick = { onGenerateDoorstepChannel(CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK) },
                            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = PaystackNavy),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("generate_doorstep_qr_${order.orderId}")
                        ) {
                            Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Generate Doorstep QR & SMS Link", fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerDeliveryOtpBanner(
    order: Order,
    modifier: Modifier = Modifier
) {
    if (order.cashlessState != CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY || order.customerDeliveryOtpPlain.isBlank()) {
        return
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SuccessGreen.copy(alpha = 0.12f),
        border = BorderStroke(1.5.dp, SuccessGreen),
        modifier = modifier
            .fillMaxWidth()
            .testTag("customer_delivery_otp_banner_${order.orderId}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "4-DIGIT DELIVERY HANDOVER OTP",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Black,
                    color = SuccessGreen
                )
                Text(
                    text = "Share ONLY with rider upon receiving sealed item to start your 1-Hour Inspection Escrow.",
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(10.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.2.dp, SuccessGreen)
            ) {
                Text(
                    text = order.customerDeliveryOtpPlain,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 3.sp,
                    color = SuccessGreen,
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("customer_delivery_otp_code_${order.orderId}")
                )
            }
        }
    }
}

@Composable
fun RiderOtpHandoverModal(
    orderId: String,
    onDismiss: () -> Unit,
    onVerifyOtp: (otp: String, gpsCoords: String) -> Unit
) {
    var otpInput by remember { mutableStateOf("") }
    var gpsInput by remember { mutableStateOf("6.5244, 3.3792") }
    BackHandler { onDismiss() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Two-Factor Delivery Handover ($orderId)", fontWeight = FontWeight.Black, fontSize = 16.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Ask the customer for their 4-digit Delivery OTP. Verifying locks timestamp & GPS and starts the 1-Hour Product Inspection Escrow clock.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = otpInput,
                    onValueChange = { otpInput = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("4-Digit Customer OTP") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rider_otp_input")
                )
                OutlinedTextField(
                    value = gpsInput,
                    onValueChange = { gpsInput = it },
                    label = { Text("Handover GPS / Landmark (Optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rider_gps_input")
                )
            }
        },
        confirmButton = {
            Button(
                enabled = otpInput.length == 4,
                onClick = { onVerifyOtp(otpInput, gpsInput) },
                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = PaystackNavy),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("verify_delivery_otp_button")
            ) {
                Text("Verify OTP & Hand Over", fontWeight = FontWeight.Black)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun OneHourInspectionCountdownCard(
    order: Order,
    onVerifyReleaseEarly: () -> Unit,
    onFreezeDisputeWithPhoto: (faultCategory: String, reason: String, photoUri: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val showCard = order.cashlessState == CashlessEscrowState.IN_ESCROW_1HR_INSPECTION ||
        order.cashlessState == CashlessEscrowState.DISPUTED_HOLD ||
        order.cashlessState == CashlessEscrowState.RELEASED ||
        order.cashlessState == CashlessEscrowState.REFUNDED
    if (!showCard) return

    val inspectionDeadlineMs = remember(order.orderId, order.escrowExpiresAtMs, order.escrowReleaseAt, order.otpVerifiedAtMs, order.deliveredAtMs) {
        val explicit = order.escrowExpiresAtMs.takeIf { it > 0L } ?: order.escrowReleaseAt
        if (explicit > 0L) explicit
        else {
            val started = order.otpVerifiedAtMs.takeIf { it > 0L } ?: order.deliveredAtMs
            if (started > 0L) started + 3_600_000L else System.currentTimeMillis() + 3_600_000L
        }
    }
    val initialRemainingMs = (inspectionDeadlineMs - System.currentTimeMillis()).coerceAtLeast(0L)
    val isInspectionActive = order.cashlessState == CashlessEscrowState.IN_ESCROW_1HR_INSPECTION && initialRemainingMs > 0L

    var showDisputeDialog by remember { mutableStateOf(false) }

    val cardColor = when (order.cashlessState) {
        CashlessEscrowState.IN_ESCROW_1HR_INSPECTION -> AccentGold
        CashlessEscrowState.DISPUTED_HOLD -> Color(0xFFDC2626)
        CashlessEscrowState.RELEASED -> SuccessGreen
        CashlessEscrowState.REFUNDED -> CyberCyan
        else -> PaystackTeal
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cardColor.copy(alpha = 0.09f),
        border = BorderStroke(1.5.dp, cardColor.copy(alpha = 0.65f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("inspection_countdown_card_${order.orderId}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = cardColor, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when (order.cashlessState) {
                            CashlessEscrowState.IN_ESCROW_1HR_INSPECTION -> "1-HOUR PRODUCT INSPECTION ESCROW"
                            CashlessEscrowState.DISPUTED_HOLD -> "ESCROW FROZEN — DISPUTE & RETURN REVIEW"
                            CashlessEscrowState.RELEASED -> "ESCROW RELEASED — PAYSTACK SPLIT SETTLED"
                            CashlessEscrowState.REFUNDED -> "ESCROW REFUNDED VIA PAYSTACK"
                            else -> order.cashlessState.label
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = cardColor
                    )
                }
                if (order.cashlessState == CashlessEscrowState.IN_ESCROW_1HR_INSPECTION) {
                    IsolatedCountdownBadge(
                        expiresAtMs = inspectionDeadlineMs,
                        isActive = order.cashlessState == CashlessEscrowState.IN_ESCROW_1HR_INSPECTION,
                        prefix = "",
                        expiredText = "00:00",
                        containerColor = cardColor.copy(alpha = 0.2f),
                        textColor = Color(0xFFB45309),
                        textSize = 14.sp,
                        modifier = Modifier.testTag("inspection_timer_text_${order.orderId}")
                    )
                }
            }

            Text(
                text = when (order.cashlessState) {
                    CashlessEscrowState.IN_ESCROW_1HR_INSPECTION ->
                        "Unbox and test your product. Verify satisfaction to release split funds early, or freeze escrow before 00:00 if defective. Zero action auto-releases at 00:00."
                    CashlessEscrowState.DISPUTED_HOLD ->
                        "Auto-release halted (${order.disputeCategory.ifBlank { "Return Requested" }}). Paystack refund executes once return pickup is verified."
                    CashlessEscrowState.RELEASED ->
                        "Funds released cleanly to Store Admin & Partner Paystack settlement accounts."
                    CashlessEscrowState.REFUNDED ->
                        "Full payment refunded via Paystack and credited cleanly."
                    else -> ""
                },
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (order.cashlessState == CashlessEscrowState.IN_ESCROW_1HR_INSPECTION) {
                HorizontalDivider(color = cardColor.copy(alpha = 0.3f))
                Button(
                    enabled = !order.disputeFlag,
                    onClick = onVerifyReleaseEarly,
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = PaystackNavy),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("verify_release_early_button_${order.orderId}")
                ) {
                    Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Product Verified — Release Funds Early", fontWeight = FontWeight.Black, fontSize = 12.sp)
                }

                OutlinedButton(
                    enabled = isInspectionActive && !order.disputeFlag,
                    onClick = { showDisputeDialog = true },
                    border = BorderStroke(1.2.dp, if (isInspectionActive) Color(0xFFDC2626) else MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("request_return_dispute_button_${order.orderId}")
                ) {
                    Icon(Icons.Default.ReportProblem, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isInspectionActive) "Issue Found — Request Return & Refund" else "1-Hr Dispute Window Expired",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = if (isInspectionActive) Color(0xFFDC2626) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showDisputeDialog) {
        val categories = listOf("Defective / Dead on Arrival", "Wrong Item / Variant", "Damaged In Transit", "Missing Parts")
        var selectedCat by remember { mutableStateOf(categories.first()) }
        var reasonText by remember { mutableStateOf("") }
        var photoUri by remember { mutableStateOf("") }
        val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
            if (uri != null) photoUri = uri.toString()
        }
        BackHandler { showDisputeDialog = false }

        AlertDialog(
            onDismissRequest = { showDisputeDialog = false },
            title = { Text("Freeze Escrow & Request Refund", fontWeight = FontWeight.Black, color = Color(0xFFDC2626)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Select fault category & upload evidence photo while 1-Hr timer is active.",
                        fontSize = 11.5.sp
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = selectedCat == cat,
                                onClick = { selectedCat = cat },
                                label = { Text(cat, fontSize = 11.sp) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = { reasonText = it },
                        label = { Text("Describe fault found during testing") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dispute_reason_input")
                    )
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("dispute_fault_photo_picker")
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Pick Fault Photo", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (photoUri.isBlank()) "Upload Fault Photo (Required)" else "Fault Photo Attached ✓", fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = photoUri.isNotBlank() && MainViewModel.remainingOneHourInspectionMs(order) > 0L,
                    onClick = {
                        onFreezeDisputeWithPhoto(selectedCat, reasonText, photoUri)
                        showDisputeDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("submit_dispute_freeze_button")
                ) {
                    Text("Freeze Escrow", fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisputeDialog = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Close")
                }
            }
        )
    }
}
