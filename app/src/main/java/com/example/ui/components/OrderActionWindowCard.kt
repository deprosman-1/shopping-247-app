package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.MainViewModel
import com.example.data.model.EscrowStatus
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.StoreProfileConfig
import com.example.data.remote.PaystackOneTimeAccountResult
import com.example.ui.theme.AccentGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.PaystackTeal
import com.example.ui.theme.SuccessGreen
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale

@Composable
fun OrderOneHourActionWindowCard(
    order: Order,
    catalogProducts: List<Product>,
    onSubstituteOrder: (substituteProduct: Product, note: String) -> Unit,
    onEditOrderDetails: (newDeliveryAddress: String, note: String) -> Unit,
    onCancelOrder: (reason: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var remainingMs by remember(order.orderId, order.createdAt, order.status) {
        mutableLongStateOf(MainViewModel.remainingOrderModificationWindowMs(order))
    }

    LaunchedEffect(order.orderId, order.createdAt, order.status) {
        while (true) {
            val left = MainViewModel.remainingOrderModificationWindowMs(order)
            remainingMs = left
            if (left <= 0L) break
            delay(1_000L)
        }
    }

    val isWindowActive = remainingMs > 0L
    val totalSeconds = (remainingMs / 1000L).coerceAtLeast(0L)
    val mins = totalSeconds / 60L
    val secs = totalSeconds % 60L
    val countdownFormatted = String.format(Locale.US, "%02d:%02d", mins, secs)

    var showSubstituteDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showCancelDialog by remember { mutableStateOf(false) }

    val borderColor = if (isWindowActive) CyberCyan.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
    val headerAccent = if (isWindowActive) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isWindowActive) CyberCyan.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(1.2.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .testTag("order_one_hour_window_card_${order.orderId}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = "1-Hour Modification Timer",
                        tint = headerAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "1-HR CHANGE & CANCEL WINDOW",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = headerAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isWindowActive) AccentGold.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = when {
                            order.status == OrderStatus.CANCELLED -> "CANCELLED"
                            order.status == OrderStatus.DELIVERED -> "DELIVERED"
                            order.status == OrderStatus.OUT_FOR_DELIVERY -> "DISPATCHED"
                            isWindowActive -> "$countdownFormatted LEFT"
                            else -> "00:00 EXPIRED"
                        },
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        color = if (isWindowActive) Color(0xFFB45309) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("order_one_hour_countdown_${order.orderId}")
                    )
                }
            }

            Text(
                text = if (isWindowActive) {
                    "You can substitute products, change delivery details, or cancel within 1 hour of placing this order. These buttons automatically become inactive once 1 hour elapses."
                } else {
                    "The 1-hour substitution, edit, and cancellation window has ended (or dispatch started). These actions are now automatically inactivated."
                },
                fontSize = 10.5.sp,
                lineHeight = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = { showSubstituteDialog = true },
                    enabled = isWindowActive,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("order_substitute_button_${order.orderId}")
                ) {
                    Icon(Icons.Default.SwapHoriz, contentDescription = "Substitute Product", modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Substitute", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }

                OutlinedButton(
                    onClick = { showEditDialog = true },
                    enabled = isWindowActive,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("order_change_details_button_${order.orderId}")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Change Order", modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Change", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }

                OutlinedButton(
                    onClick = { showCancelDialog = true },
                    enabled = isWindowActive,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isWindowActive) Color(0xFFDC2626).copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("order_one_hour_cancel_button_${order.orderId}")
                ) {
                    Icon(
                        Icons.Default.Cancel,
                        contentDescription = "Cancel Order",
                        tint = if (isWindowActive) Color(0xFFDC2626) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "Cancel",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isWindowActive) Color(0xFFDC2626) else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }

    if (showSubstituteDialog) {
        var searchQuery by remember { mutableStateOf("") }
        var selectedProduct by remember { mutableStateOf<Product?>(null) }
        var note by remember { mutableStateOf("") }
        val nairaFmt = remember {
            NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply { maximumFractionDigits = 0 }
        }
        val filteredCatalog = remember(catalogProducts, searchQuery) {
            val q = searchQuery.trim()
            val active = catalogProducts.filter { it.stockQuantity > 0 && !it.isCatalogLocked }
            if (q.isBlank()) active.take(40)
            else active.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.category.contains(q, ignoreCase = true) ||
                    it.brand.contains(q, ignoreCase = true)
            }.take(40)
        }

        AlertDialog(
            onDismissRequest = { showSubstituteDialog = false },
            title = {
                Text("Substitute Order Product (1-Hr Window)", fontWeight = FontWeight.Black, fontSize = 16.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Pick a replacement item for ${order.orderId} (${countdownFormatted} remaining):",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Search replacement product") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredCatalog, key = { it.id }) { prod ->
                            val isChosen = selectedProduct?.id == prod.id
                            Card(
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isChosen) CyberCyan.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                ),
                                border = BorderStroke(
                                    width = if (isChosen) 1.5.dp else 1.dp,
                                    color = if (isChosen) CyberCyan else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedProduct = prod }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(prod.title, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${prod.category} • ${prod.brand}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(nairaFmt.format(prod.basePrice), fontWeight = FontWeight.Black, fontSize = 12.sp, color = SuccessGreen)
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Size / Color / Note (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = selectedProduct != null && MainViewModel.canModifyOrCancelOrderWithinOneHour(order),
                    onClick = {
                        selectedProduct?.let { prod ->
                            onSubstituteOrder(prod, note)
                            showSubstituteDialog = false
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Confirm Substitution", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSubstituteDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Close")
                }
            }
        )
    }

    if (showEditDialog) {
        val initialAddr = remember(order.deliveryAddress) {
            order.deliveryAddress.replace(Regex("""\s*\[Delivery:[^\]]*\]"""), "").trim()
        }
        var addressInput by remember(initialAddr) { mutableStateOf(initialAddr) }
        var changeNote by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = {
                Text("Change / Update Order Details", fontWeight = FontWeight.Black, fontSize = 16.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Modify your delivery address or instructions for ${order.orderId} (${countdownFormatted} remaining):",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = addressInput,
                        onValueChange = { addressInput = it },
                        label = { Text("Updated Delivery Address") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = changeNote,
                        onValueChange = { changeNote = it },
                        label = { Text("Color / Size / Packaging Change Note") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = (addressInput.isNotBlank() || changeNote.isNotBlank()) &&
                        MainViewModel.canModifyOrCancelOrderWithinOneHour(order),
                    onClick = {
                        onEditOrderDetails(addressInput, changeNote)
                        showEditDialog = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Save Changes", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showEditDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showCancelDialog) {
        var cancelReason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            title = {
                Text("Cancel Order ${order.orderId}?", fontWeight = FontWeight.Black, color = Color(0xFFDC2626))
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Within the 1-hour window (${countdownFormatted} left), cancelling immediately restores reserved stock and credits any confirmed wallet/escrow payment back to your Shoppapp Wallet.",
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = cancelReason,
                        onValueChange = { cancelReason = it },
                        label = { Text("Reason for cancelling (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = MainViewModel.canModifyOrCancelOrderWithinOneHour(order),
                    onClick = {
                        onCancelOrder(cancelReason.ifBlank { "Cancelled by customer within 1-hour window" })
                        showCancelDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Yes, Cancel Order", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCancelDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Keep Order")
                }
            }
        )
    }
}

@Composable
fun OrderPodPaystackAccountCard(
    order: Order,
    generatedAccount: PaystackOneTimeAccountResult?,
    onGenerateOneTimeAccount: () -> Unit,
    storeProfile: StoreProfileConfig = StoreProfileConfig(),
    modifier: Modifier = Modifier
) {
    if (order.paymentMethod != PaymentMethod.CASH_ON_DELIVERY) return
    val context = LocalContext.current
    val nairaFmt = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply { maximumFractionDigits = 0 }
    }
    val resolvedAcctNum = generatedAccount?.accountNumber?.takeIf { it.isNotBlank() }
        ?: Regex("""(\d{10})""").find(order.paymentAccount)?.groupValues?.getOrNull(1).orEmpty()
    val resolvedBank = generatedAccount?.bankName?.takeIf { it.isNotBlank() }
        ?: order.paymentAccount.substringBefore(":").takeIf { it.isNotBlank() && !it.contains("Doorstep", true) }
        ?: "Paystack Titan / Virtual Bank"
    val resolvedAcctName = generatedAccount?.accountName?.takeIf { it.isNotBlank() } ?: "Shoppapp POD (${order.orderId})"
    val resolvedRef = generatedAccount?.reference?.takeIf { it.isNotBlank() } ?: order.paymentReference

    var inspectionRemainingMs by remember(order.orderId, order.escrowStatus, order.escrowReleaseAt) {
        mutableLongStateOf(MainViewModel.remainingPodEscrowInspectionMs(order))
    }
    LaunchedEffect(order.orderId, order.escrowStatus, order.escrowReleaseAt) {
        while (true) {
            val left = MainViewModel.remainingPodEscrowInspectionMs(order)
            inspectionRemainingMs = left
            if (left <= 0L) break
            delay(1_000L)
        }
    }
    val inspectionSecs = (inspectionRemainingMs / 1000L).coerceAtLeast(0L)
    val inspHours = inspectionSecs / 3600L
    val inspMins = (inspectionSecs % 3600L) / 60L
    val inspRemSecs = inspectionSecs % 60L
    val inspectionFormatted = String.format(Locale.US, "%02d:%02d:%02d", inspHours, inspMins, inspRemSecs)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (order.isCreditAlertConfirmed) SuccessGreen.copy(alpha = 0.10f) else PaystackTeal.copy(alpha = 0.10f),
        border = BorderStroke(
            1.2.dp,
            if (order.isCreditAlertConfirmed) SuccessGreen.copy(alpha = 0.55f) else PaystackTeal.copy(alpha = 0.55f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("pod_paystack_one_time_card_${order.orderId}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (order.isCreditAlertConfirmed) Icons.Default.CheckCircle else Icons.Default.AccountBalance,
                        contentDescription = "POD Paystack Account",
                        tint = if (order.isCreditAlertConfirmed) SuccessGreen else PaystackTeal,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "POD • PAYSTACK ONE-TIME ACCOUNT",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = if (order.isCreditAlertConfirmed) SuccessGreen else PaystackTeal
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = (if (order.isCreditAlertConfirmed) SuccessGreen else AccentGold).copy(alpha = 0.18f)
                ) {
                    Text(
                        text = if (order.isCreditAlertConfirmed) "WEBHOOK PAID ✓" else "AWAITING DOORSTEP PAYSTACK PAYMENT",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        color = if (order.isCreditAlertConfirmed) SuccessGreen else Color(0xFFB45309),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }

            if (resolvedAcctNum.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, PaystackTeal.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(resolvedBank, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaystackTeal)
                            Text(
                                text = resolvedAcctNum,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "$resolvedAcctName • Amount: ${nairaFmt.format(order.totalAmount)}",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (resolvedRef.isNotBlank()) {
                                Text("Ref: $resolvedRef", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = CyberCyan)
                            }
                        }
                        IconButton(
                            onClick = {
                                val cleanAcct = com.example.util.MerchantAppLauncher.sanitizeAccountNumberForClipboard(resolvedAcctNum)
                                if (cleanAcct.isNotBlank()) {
                                    com.example.util.MerchantAppLauncher.copyAccountToClipboard(
                                        context = context,
                                        accountNumber = cleanAcct,
                                        plainAmount = String.format(Locale.US, "%.2f", order.totalAmount)
                                    )
                                    Toast.makeText(context, "Copied $cleanAcct ($resolvedBank — select 'To Bank' in your bank app)", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Tap Generate Paystack 1-Time Acct first for a valid 10-digit account.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy Account Number", tint = PaystackTeal)
                        }
                    }
                }
                if (!order.isCreditAlertConfirmed) {
                    DirectBankPortalLauncherSection(
                        recipientBankName = resolvedBank,
                        accountNumber = resolvedAcctNum,
                        accountName = resolvedAcctName,
                        storeName = storeProfile.storeName.ifBlank { "Shoppapp" },
                        amountNaira = order.totalAmount,
                        adminConventionalBankName = storeProfile.extraBankName,
                        adminConventionalAccountNumber = storeProfile.extraBankAccountNumber,
                        adminConventionalAccountName = storeProfile.extraBankAccountName.ifBlank { storeProfile.storeName },
                        adminOpayNumber = storeProfile.opayAccountNumber,
                        adminOpayName = storeProfile.opayAccountName,
                        adminMoniepointNumber = storeProfile.moniepointAccountNumber,
                        adminMoniepointName = storeProfile.moniepointAccountName
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocalShipping, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (order.isCreditAlertConfirmed) {
                        if (order.escrowStatus == EscrowStatus.HELD && inspectionRemainingMs > 0L) {
                            "1-Hour Inspection Escrow Active ($inspectionFormatted left) — inspect & test at home and confirm or dispute before automatic split release."
                        } else {
                            "Paystack webhook settled doorstep payment. Enter your 4-digit Delivery OTP with the rider to start the 1-hour product inspection hold."
                        }
                    } else {
                        "100% Cashless Doorstep Payment: Transfer exact total to this 1-Time Paystack Account or scan the Doorstep QR / SMS link. Paystack webhook unlocks rider handover."
                    },
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (order.isCreditAlertConfirmed && order.escrowStatus == EscrowStatus.HELD) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AccentGold.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pod_inspection_escrow_timer_${order.orderId}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Schedule, contentDescription = null, tint = Color(0xFFB45309), modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "1-Hour Inspection Escrow",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFFB45309)
                            )
                        }
                        Text(
                            text = if (inspectionRemainingMs > 0L) "$inspectionFormatted LEFT" else "WINDOW ENDED",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFFB45309)
                        )
                    }
                }
            }

            if (resolvedAcctNum.isBlank() && !order.isCreditAlertConfirmed && order.status != OrderStatus.CANCELLED) {
                Button(
                    onClick = onGenerateOneTimeAccount,
                    colors = ButtonDefaults.buttonColors(containerColor = PaystackTeal, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("generate_pod_paystack_account_${order.orderId}")
                ) {
                    Icon(Icons.Default.AccountBalance, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Generate Paystack 1-Time Delivery Account", fontSize = 11.5.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}
