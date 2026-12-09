package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.MainViewModel
import com.example.data.model.EscrowStatus
import com.example.data.model.WalletTransactionType
import com.example.data.remote.PaystackGatewayService
import com.example.ui.theme.AccentGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.MoniepointBlue
import com.example.ui.theme.PaystackNavy
import com.example.ui.theme.PaystackTeal
import com.example.ui.theme.SuccessGreen
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CustomerWalletPage(
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    val userWallet by viewModel.userWallet.collectAsState()
    val escrowLedger by viewModel.escrowLedger.collectAsState()
    val walletTransactions by viewModel.walletTransactions.collectAsState()
    val savedCards by viewModel.savedPaymentCards.collectAsState()
    val currentCustomer by viewModel.currentCustomer.collectAsState()
    val savedDeliveryInfo by viewModel.savedDeliveryInfo.collectAsState()

    val nairaFormat = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply {
            maximumFractionDigits = 0
        }
    }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

    var showWithdrawDialog by remember { mutableStateOf(false) }

    val heldEscrows = remember(escrowLedger) {
        escrowLedger.filter { it.status == EscrowStatus.HELD }
    }
    val pastEscrows = remember(escrowLedger) {
        escrowLedger.filter { it.status != EscrowStatus.HELD }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("customer_wallet_page"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. HERO WALLET & ESCROW SUMMARY CARD
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color.Transparent,
            border = BorderStroke(1.5.dp, CyberCyan.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("wallet_hero_balance_card")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF042F2E), Color(0xFF0F172A))
                        )
                    )
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(CyberCyan.copy(alpha = 0.2f))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountBalanceWallet,
                                    contentDescription = "Shoppapp Wallet",
                                    tint = CyberCyan,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "SHOPPAPP BUYER WALLET & ESCROW",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    color = CyberCyan,
                                    letterSpacing = 0.6.sp
                                )
                                Text(
                                    text = currentCustomer?.fullName?.ifBlank { savedDeliveryInfo.fullName }
                                        ?: savedDeliveryInfo.fullName.ifBlank { "Linked Customer Session" },
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = SuccessGreen.copy(alpha = 0.2f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.Security, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Escrow Protected", fontSize = 10.sp, fontWeight = FontWeight.Black, color = SuccessGreen)
                            }
                        }
                    }

                    Text(
                        text = "Available Refund / Wallet Balance",
                        fontSize = 11.5.sp,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                    Text(
                        text = nairaFormat.format(userWallet.balanceNaira),
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        modifier = Modifier.testTag("wallet_available_balance_text")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WalletStatChip(
                            label = "Locked in Escrow",
                            value = nairaFormat.format(userWallet.lockedEscrowNaira),
                            accent = AccentGold,
                            modifier = Modifier.weight(1f)
                        )
                        WalletStatChip(
                            label = "Total Refunded",
                            value = nairaFormat.format(userWallet.totalRefundedNaira),
                            accent = SuccessGreen,
                            modifier = Modifier.weight(1f)
                        )
                        WalletStatChip(
                            label = "Withdrawn",
                            value = nairaFormat.format(userWallet.totalWithdrawnNaira),
                            accent = CyberCyan,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel.navigateTo(AppScreen.HOME) },
                            colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color(0xFF052E16)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("wallet_reuse_at_checkout_button")
                        ) {
                            Icon(Icons.Default.ShoppingBag, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Shop & Reuse Balance", fontSize = 11.5.sp, fontWeight = FontWeight.Black)
                        }

                        OutlinedButton(
                            onClick = { showWithdrawDialog = true },
                            enabled = userWallet.balanceNaira >= 100.0,
                            border = BorderStroke(1.2.dp, if (userWallet.balanceNaira >= 100.0) AccentGold else Color.Gray),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("wallet_request_withdrawal_button")
                        ) {
                            Icon(
                                Icons.Default.AccountBalance,
                                contentDescription = null,
                                tint = if (userWallet.balanceNaira >= 100.0) AccentGold else Color.Gray,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Withdraw to Bank",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black,
                                color = if (userWallet.balanceNaira >= 100.0) AccentGold else Color.Gray
                            )
                        }
                    }
                }
            }
        }

        // 2. ACTIVE BUYER-PROTECTION ESCROW HOLDS
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
            border = BorderStroke(1.2.dp, AccentGold.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("wallet_active_escrow_card")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = AccentGold, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "ACTIVE ESCROW HOLDS (${heldEscrows.size})",
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        color = AccentGold
                    )
                }
                Text(
                    text = "All confirmed 100% cashless payments (Online Virtual Account, Card/USSD, Saved Card, and Doorstep Pay on Arrival) stay locked in Shoppapp Escrow for 1 hour after 4-digit OTP delivery handover before auto-release and split payout.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (heldEscrows.isEmpty()) {
                    Text(
                        text = "No funds currently locked in escrow.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    heldEscrows.forEach { entry ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("escrow_held_entry_${entry.orderId}")
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = entry.orderId,
                                        fontWeight = FontWeight.Black,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = nairaFormat.format(entry.grossAmount),
                                        fontWeight = FontWeight.Black,
                                        fontSize = 14.sp,
                                        color = AccentGold
                                    )
                                }
                                Text(
                                    text = "Release window ends: ${dateFormat.format(Date(entry.releaseAfterAt))}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = {
                                        viewModel.confirmOrderDeliveryAndReleaseEscrow(entry.orderId) { _, msg ->
                                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color(0xFF052E16)),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("wallet_confirm_delivery_release_${entry.orderId}")
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Confirm Delivery & Release Escrow", fontWeight = FontWeight.Black, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                if (pastEscrows.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Text(
                        text = "Completed / Settled Escrow (${pastEscrows.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    pastEscrows.take(5).forEach { past ->
                        val chipColor = if (past.status == EscrowStatus.RELEASED) SuccessGreen else CyberCyan
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${past.orderId} • ${past.status.label}", fontSize = 11.sp, color = chipColor, modifier = Modifier.weight(1f))
                            Text(nairaFormat.format(past.grossAmount), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 3. SAVED TOKENIZED CARDS (PAYSTACK AUTHORIZATION TOKENS ONLY)
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = PaystackTeal.copy(alpha = 0.08f)),
            border = BorderStroke(1.2.dp, PaystackTeal.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("wallet_saved_cards_card")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CreditCard, contentDescription = null, tint = PaystackTeal, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "SAVED PAYSTACK TOKENIZED CARDS (${savedCards.size})",
                        fontWeight = FontWeight.Black,
                        fontSize = 12.5.sp,
                        color = PaystackTeal
                    )
                }
                Text(
                    text = "Only tokenized Paystack authorization references + last 4 digits are stored — zero card PANs or CVVs.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (savedCards.isEmpty()) {
                    Text(
                        text = "No saved cards yet. Enable 'Save card token via Paystack' during your next Card Checkout for 1-click payments.",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    savedCards.forEach { card ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, PaystackTeal.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${card.cardBrand.uppercase()} •••• ${card.last4}",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 13.sp,
                                        color = PaystackNavy
                                    )
                                    Text(
                                        text = "Exp ${card.expMonth}/${card.expYear} • ${card.bankName.ifBlank { "Paystack Token" }}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        viewModel.deleteSavedPaymentCard(card.id) { _, msg ->
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.testTag("wallet_delete_card_${card.id}")
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove Card Token", tint = Color(0xFFDC2626))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. WALLET TRANSACTION LEDGER
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("wallet_transactions_card")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "WALLET TRANSACTIONS & REFUNDS (${walletTransactions.size})",
                    fontWeight = FontWeight.Black,
                    fontSize = 12.5.sp,
                    color = CyberCyan
                )
                if (walletTransactions.isEmpty()) {
                    Text(
                        text = "Cancelled prepaid orders or approved return refunds automatically credit your wallet here.",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    walletTransactions.forEachIndexed { idx, tx ->
                        val isCredit = tx.type == WalletTransactionType.REFUND_CREDIT || tx.type == WalletTransactionType.WALLET_TOPUP
                        val txColor = when (tx.type) {
                            WalletTransactionType.REFUND_CREDIT, WalletTransactionType.WALLET_TOPUP -> SuccessGreen
                            WalletTransactionType.ORDER_DEBIT -> MoniepointBlue
                            WalletTransactionType.WITHDRAWAL_REQUEST, WalletTransactionType.WITHDRAWAL_PAID -> AccentGold
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = if (isCredit) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                                    contentDescription = null,
                                    tint = txColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(tx.type.label, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text(
                                        text = tx.note.ifBlank { tx.reference },
                                        fontSize = 10.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${dateFormat.format(Date(tx.createdAt))} • ${tx.status}",
                                        fontSize = 10.sp,
                                        color = txColor
                                    )
                                }
                            }
                            Text(
                                text = "${if (isCredit) "+" else "-"}${nairaFormat.format(tx.amountNaira)}",
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp,
                                color = txColor
                            )
                        }
                        if (idx < walletTransactions.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                        }
                    }
                }
            }
        }
    }

    if (showWithdrawDialog) {
        WalletWithdrawalDialog(
            availableBalance = userWallet.balanceNaira,
            defaultAccountName = currentCustomer?.fullName?.ifBlank { savedDeliveryInfo.fullName } ?: savedDeliveryInfo.fullName,
            nairaFormat = nairaFormat,
            onDismiss = { showWithdrawDialog = false },
            onSubmit = { bank, acctNum, acctName, amt ->
                viewModel.requestWalletBankWithdrawal(
                    bankName = bank,
                    accountNumber = acctNum,
                    accountName = acctName,
                    amountNaira = amt
                ) { ok, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    if (ok) showWithdrawDialog = false
                }
            }
        )
    }
}

@Composable
private fun WalletStatChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)) {
            Text(label, fontSize = 9.5.sp, color = Color.White.copy(alpha = 0.72f))
            Text(value, fontSize = 12.5.sp, fontWeight = FontWeight.Black, color = accent)
        }
    }
}

@Composable
private fun WalletWithdrawalDialog(
    availableBalance: Double,
    defaultAccountName: String,
    nairaFormat: NumberFormat,
    onDismiss: () -> Unit,
    onSubmit: (bankName: String, accountNumber: String, accountName: String, amount: Double) -> Unit
) {
    var selectedBank by remember { mutableStateOf(PaystackGatewayService.SUPPORTED_NIGERIAN_SETTLEMENT_BANKS.first().name) }
    var accountNumber by remember { mutableStateOf("") }
    var accountName by remember { mutableStateOf(defaultAccountName) }
    var amountText by remember { mutableStateOf(availableBalance.toLong().coerceAtLeast(0L).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Withdraw Wallet Balance to Bank", fontWeight = FontWeight.Black, fontSize = 16.sp) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Available: ${nairaFormat.format(availableBalance)} (Min ₦100)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = SuccessGreen
                )
                Text("Select Bank:", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PaystackGatewayService.SUPPORTED_NIGERIAN_SETTLEMENT_BANKS.forEach { bank ->
                        FilterChip(
                            selected = selectedBank == bank.name,
                            onClick = { selectedBank = bank.name },
                            label = { Text(bank.name, fontSize = 10.5.sp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = accountNumber,
                    onValueChange = { accountNumber = it.filter { ch -> ch.isDigit() }.take(10) },
                    label = { Text("10-Digit NUBAN Account Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("withdraw_account_number_input")
                )
                OutlinedTextField(
                    value = accountName,
                    onValueChange = { accountName = it },
                    label = { Text("Beneficiary Account Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("withdraw_account_name_input")
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Amount (₦)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("withdraw_amount_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    onSubmit(selectedBank, accountNumber, accountName, amt)
                },
                modifier = Modifier.testTag("confirm_wallet_withdrawal_button")
            ) {
                Text("Submit Withdrawal", fontWeight = FontWeight.Black)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
