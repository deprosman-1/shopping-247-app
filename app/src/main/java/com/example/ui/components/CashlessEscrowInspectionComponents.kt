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
import androidx.compose.material.icons.filled.CreditCard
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
import com.example.data.model.SavedPaymentCard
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
                    amountNaira = amountNaira
                )
            }

            if (!isPaymentConfirmed) {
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
        val defaultTopIds = listOf("gtbank", "access", "kuda")
        val installedFirst = installedPortals.map { it.first }
        val defaults = MerchantAppLauncher.supportedBankPortals.filter { it.id in defaultTopIds }
        (installedFirst + defaults).distinctBy { it.id }.take(4)
    }

    fun resolveForPortal(portal: NigerianBankPortal) = MerchantAppLauncher.resolvePortalTransferDestination(
        portalId = portal.id,
        paystackOneTimeBankName = recipientBankName,
        paystackOneTimeAccountNumber = accountNumber,
        paystackOneTimeAccountName = accountName,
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
                        text = "OPEN BANK APP & PASTE PAYSTACK ACCOUNT",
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
                text = "Tap your bank app below — we auto-copy $accountNumber & ${nairaFmt.format(amountNaira)}, float it on screen, and open your app. Select '${recipientBankName.ifBlank { "Paystack-Titan" }}' then Paste.",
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
                    onClick = { showAllBanksDialog = true },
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
fun DoorstepCashlessPaymentSheet(
    order: Order,
    onGenerateDoorstepChannel: (CashlessPaymentMode) -> Unit,
    onCheckPaymentStatus: () -> Unit,
    onOpenPaystackUrl: (String, String) -> Unit = { _, _ -> },
    storeProfile: com.example.data.model.StoreProfileConfig = com.example.data.model.StoreProfileConfig(),
    savedPaymentCards: List<SavedPaymentCard> = emptyList(),
    onPayWithSavedCard: (SavedPaymentCard) -> Unit = {},
    onLaunchCardUssdPortal: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isPoaOrder = order.paymentMethod == PaymentMethod.CASH_ON_DELIVERY ||
        order.chosenPaymentGroup.equals(com.example.data.model.CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL.name, ignoreCase = true) ||
        order.cashlessPaymentMode.isDoorstep
    if (!isPoaOrder || order.status == OrderStatus.CANCELLED) return
    val isPaid = order.isCreditAlertConfirmed || order.cashlessState != CashlessEscrowState.UNPAID
    val context = LocalContext.current
    val nairaFmt = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply { maximumFractionDigits = 0 }
    }
    val isPickupChannel = order.chosenDeliveryChannel.contains("PICKUP", ignoreCase = true) ||
        order.deliveryAddress.contains("Pickup Station", ignoreCase = true)
    val channelTitle = if (isPickupChannel) "PICKUP STATION ARRIVAL" else "DOORSTEP DELIVERY ARRIVAL"
    val isSavedCardUnlocked = order.arrivalPaymentActivated && order.arrivalSavedCardUnlocked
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
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "PAY ON ARRIVAL — $channelTitle (100% CASHLESS)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isPaid) SuccessGreen else CyberCyan
                    )
                    Text(
                        text = if (isPaid) {
                            "Payment Confirmed — Ready for item handover & 4-Digit OTP verification"
                        } else if (order.arrivalPaymentActivated) {
                            "Batch #${order.arrivalActivationBatchCount.coerceAtLeast(1)} activated (${order.arrivalActivatedByRole.ifBlank { "STAFF" }}) — Merchant Bank Direct Payment Portal auto-pasted below for immediate in-app payment."
                        } else {
                            "Order submitted only (zero money charged). Paystack 1-Time Account, QR/SMS & Saved Card auto-paste here on Order ID arrival."
                        },
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!isPaid) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (order.arrivalPaymentActivated) SuccessGreen.copy(alpha = 0.14f) else AccentGold.copy(alpha = 0.14f),
                            border = BorderStroke(
                                1.dp,
                                if (order.arrivalPaymentActivated) SuccessGreen.copy(alpha = 0.5f) else AccentGold.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier.testTag("arrival_activation_status_badge_${order.orderId}")
                        ) {
                            Text(
                                text = if (order.arrivalPaymentActivated) {
                                    "ACTIVATED • BATCH #${order.arrivalActivationBatchCount.coerceAtLeast(1)} • SAVED CARD UNLOCKED"
                                } else {
                                    "AWAITING ORDER ID ACTIVATION AT ${if (isPickupChannel) "PICKUP STATION" else "DOORSTEP"}"
                                },
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black,
                                color = if (order.arrivalPaymentActivated) SuccessGreen else Color(0xFFB45309),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (!isPaid) {
                val isArrivalUnlocked = order.arrivalPaymentActivated
                val arrivalLockReason = if (isPickupChannel) {
                    "Locked until activated by Admin Staff at Pickup Station with Order ID ${order.orderId}."
                } else {
                    "Locked until activated by Dispatch Rider at Doorstep with Order ID ${order.orderId}."
                }
                if (isArrivalUnlocked) {
                    // Activated exact payment methods mirrored from Checkout Review & Pay
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedTab == CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT,
                            enabled = true,
                            onClick = {
                                selectedTab = CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT
                                if (order.virtualAccountNumber.isBlank()) {
                                    onGenerateDoorstepChannel(CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT)
                                }
                            },
                            label = {
                                Text("1-Time Paystack Transfer", fontSize = 11.sp, fontWeight = FontWeight.Black)
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("doorstep_mode_transfer_${order.orderId}")
                        )
                        FilterChip(
                            selected = selectedTab == CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK,
                            enabled = true,
                            onClick = {
                                selectedTab = CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK
                                if (order.doorstepPaymentUrl.isBlank() && order.doorstepQrPayload.isBlank()) {
                                    onGenerateDoorstepChannel(CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK)
                                }
                            },
                            label = {
                                Text("QR / SMS Link", fontSize = 11.sp, fontWeight = FontWeight.Black)
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("doorstep_mode_qr_${order.orderId}")
                        )
                        FilterChip(
                            selected = selectedTab == CashlessPaymentMode.ONLINE_CARD_USSD,
                            enabled = true,
                            onClick = {
                                selectedTab = CashlessPaymentMode.ONLINE_CARD_USSD
                                onLaunchCardUssdPortal()
                            },
                            leadingIcon = {
                                Icon(Icons.Default.CreditCard, contentDescription = null, modifier = Modifier.size(14.dp))
                            },
                            label = {
                                Text("Card / USSD / Bank Portal", fontSize = 11.sp, fontWeight = FontWeight.Black)
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("doorstep_mode_card_ussd_${order.orderId}")
                        )
                    }

                    // Direct Merchant Payment Portal launcher (Card / USSD / Bank Transfer)
                    Button(
                        onClick = onLaunchCardUssdPortal,
                        colors = ButtonDefaults.buttonColors(containerColor = PaystackTeal, contentColor = PaystackNavy),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("open_activated_card_ussd_portal_${order.orderId}")
                    ) {
                        Icon(Icons.Default.CreditCard, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Open Paystack Portal (Card / USSD / Bank) • ${nairaFmt.format(order.totalAmount)}",
                            fontWeight = FontWeight.Black,
                            fontSize = 11.5.sp
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = PaystackTeal.copy(alpha = 0.10f),
                        border = BorderStroke(1.2.dp, PaystackTeal.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auto_pasted_payment_portal_${order.orderId}")
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "ACTIVATED MERCHANT BANK DIRECT PAYMENT PORTAL",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = PaystackTeal
                            )
                            Text(
                                text = "All Checkout Payment Methods Enabled • Channel: ${if (isPickupChannel) "Pickup Station" else "Doorstep Delivery"}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Bank: ${order.virtualBankName.ifBlank { "Paystack-Titan" }} • Acct: ${order.virtualAccountNumber.ifBlank { "Ref ${order.paymentReference}" }} • Batch #${order.arrivalActivationBatchCount.coerceAtLeast(1)}",
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // 1) Paystack One-Time Bank Account & Bank Name (activated)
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
                            storeName = storeProfile.storeName
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = PaystackTeal.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, PaystackTeal.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("activated_bank_transfer_summary_${order.orderId}")
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Paystack One-Time Transfer (${order.virtualBankName.ifBlank { "Paystack-Titan" }})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    color = PaystackTeal
                                )
                                Text(
                                    text = "Account Ref: ${order.paymentReference} • Account Name: ${order.virtualAccountName.ifBlank { storeProfile.storeName }}",
                                    fontSize = 10.5.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = { onGenerateDoorstepChannel(CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT) },
                                        colors = ButtonDefaults.buttonColors(containerColor = PaystackTeal, contentColor = PaystackNavy),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("generate_doorstep_account_${order.orderId}")
                                    ) {
                                        Text("Refresh 1-Time Acct", fontWeight = FontWeight.Black, fontSize = 11.sp)
                                    }
                                    OutlinedButton(
                                        onClick = onCheckPaymentStatus,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("verify_doorstep_transfer_inapp_${order.orderId}")
                                    ) {
                                        Text("Verify In-App", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }

                    // 2) QR Code & Direct SMS / Web Portal Link (activated)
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
                                text = "Scan Arrival QR or click below to pay In-App via Paystack Portal / SMS Link",
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = {
                                        if (order.doorstepPaymentUrl.isNotBlank()) {
                                            onOpenPaystackUrl(order.doorstepPaymentUrl, order.paymentReference)
                                        } else {
                                            onCheckPaymentStatus()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = PaystackTeal, contentColor = PaystackNavy),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("open_doorstep_sms_link_${order.orderId}")
                                ) {
                                    Text(
                                        text = if (order.doorstepPaymentUrl.isNotBlank()) "Pay In-App (Link)" else "Pay / Verify In-App",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.5.sp
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cb.setPrimaryClip(ClipData.newPlainText("Paystack Link", qrData))
                                        Toast.makeText(context, "Copied Arrival Payment Link!", Toast.LENGTH_SHORT).show()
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
                            Text("Generate Arrival QR & SMS Link", fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                } else {
                    // ALL Payment on Arrival methods strictly inactive & locked until Order ID activation
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = false,
                            enabled = false,
                            onClick = {
                                Toast.makeText(context, arrivalLockReason, Toast.LENGTH_LONG).show()
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "1-Time Paystack Transfer Locked",
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            label = {
                                Text("1-Time Paystack Transfer", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            },
                            modifier = Modifier.testTag("doorstep_mode_transfer_${order.orderId}")
                        )
                        FilterChip(
                            selected = false,
                            enabled = false,
                            onClick = {
                                Toast.makeText(context, arrivalLockReason, Toast.LENGTH_LONG).show()
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Doorstep QR and SMS Locked",
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            label = {
                                Text("Doorstep QR / SMS Link", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            },
                            modifier = Modifier.testTag("doorstep_mode_qr_${order.orderId}")
                        )
                    }

                    // 1) Locked 1-Time Paystack Transfer Card & Button
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("doorstep_transfer_gate_${order.orderId}")
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "1-Time Paystack Transfer Locked",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "1-TIME PAYSTACK TRANSFER — LOCKED UNTIL ARRIVAL",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = arrivalLockReason,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    Toast.makeText(context, arrivalLockReason, Toast.LENGTH_LONG).show()
                                },
                                enabled = false,
                                colors = ButtonDefaults.buttonColors(
                                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("generate_doorstep_account_${order.orderId}")
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "1-Time Paystack Transfer (LOCKED)",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }

                    // 2) Locked Generate Arrival QR & SMS Link Card & Button
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("doorstep_qr_gate_${order.orderId}")
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Doorstep QR and SMS Link Locked",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "DOORSTEP QR & SMS LINK — LOCKED UNTIL ARRIVAL",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = arrivalLockReason,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    Toast.makeText(context, arrivalLockReason, Toast.LENGTH_LONG).show()
                                },
                                enabled = false,
                                colors = ButtonDefaults.buttonColors(
                                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("generate_doorstep_qr_${order.orderId}")
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Generate Arrival QR & SMS Link (LOCKED)",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }
                }

                // Saved Card (1-Click Paystack) Section on Arrival Order — Strictly Locked Until Activated
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSavedCardUnlocked) AccentGold.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(
                        1.dp,
                        if (isSavedCardUnlocked) AccentGold.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("doorstep_saved_card_gate_${order.orderId}")
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isSavedCardUnlocked) Icons.Default.CreditCard else Icons.Default.Lock,
                                contentDescription = if (isSavedCardUnlocked) "Saved Card Unlocked" else "Saved Card Locked",
                                tint = if (isSavedCardUnlocked) AccentGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isSavedCardUnlocked) {
                                    "SAVED CARD (1-CLICK PAYSTACK) — UNLOCKED"
                                } else {
                                    "SAVED CARD (1-CLICK PAYSTACK) — LOCKED UNTIL ARRIVAL"
                                },
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isSavedCardUnlocked) AccentGold else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!isSavedCardUnlocked) {
                            Text(
                                text = "Staff at Pickup Station, Rider at Doorstep, or Admin must enter Order ID ${order.orderId} to unlock Saved Card 1-Click payment.",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (savedPaymentCards.isEmpty()) {
                            Text(
                                text = "Saved Card payment unlocked for Order ${order.orderId}. No saved card token on file yet — use 1-Time Account or QR / SMS Link above.",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            savedPaymentCards.forEach { card ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${card.cardBrand.uppercase()} •••• ${card.last4}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = { onPayWithSavedCard(card) },
                                        colors = ButtonDefaults.buttonColors(containerColor = PaystackTeal, contentColor = PaystackNavy),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("doorstep_saved_card_pay_${order.orderId}_${card.id}")
                                    ) {
                                        Text("1-Click Pay ${nairaFmt.format(order.totalAmount)}", fontWeight = FontWeight.Black, fontSize = 11.sp)
                                    }
                                }
                            }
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
                    text = "4-DIGIT PAYMENT CONFIRMATION PIN",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Black,
                    color = SuccessGreen
                )
                Text(
                    text = "Order ID: ${order.orderId}",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Paystack confirmed your payment! Give your Order ID (${order.orderId}) and this 4-digit PIN to the Pickup Station Staff or Doorstep Rider so they send the PIN back to Paystack to initiate your 1-Hour Escrow countdown.",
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
    onVerifyOtp: (otp: String, gpsCoords: String) -> Unit,
    errorMessage: String = "",
    onInputChanged: () -> Unit = {}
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
                    text = "Ask the customer for their Paystack-verified 4-digit PIN. Only the verified PIN is accepted to start the 1-Hour Product Inspection Escrow clock.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = otpInput,
                    onValueChange = {
                        otpInput = it.filter { c -> c.isDigit() }.take(4)
                        onInputChanged()
                    },
                    isError = errorMessage.isNotBlank(),
                    label = { Text("4-Digit Customer OTP") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rider_otp_input")
                )
                if (errorMessage.isNotBlank()) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.testTag("rider_otp_error")
                    )
                }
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
