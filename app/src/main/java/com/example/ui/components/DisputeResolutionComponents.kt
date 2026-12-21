package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.Order
import com.example.data.model.RefundSettlementChoice
import com.example.data.model.ReturnRefundRequest
import com.example.data.model.ReturnRefundStatus
import com.example.data.model.formatTimestampSeconds
import com.example.ui.theme.AccentGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.PaystackNavy
import com.example.ui.theme.SuccessGreen
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale

@Composable
fun SynchronizedDisputeResolutionPanel(
    role: String, // "CUSTOMER", "PARTNER", or "ADMIN"
    partnerFilterId: String? = null,
    requests: List<ReturnRefundRequest>,
    ordersById: Map<String, Order>,
    onOpenProof: (String) -> Unit = {},
    onApproveReturn: ((requestId: String, note: String) -> Unit)? = null,
    onExecuteCustomerFirstRefund: ((requestId: String, note: String) -> Unit)? = null,
    onDecline: ((requestId: String, note: String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val nairaFormat = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply {
            maximumFractionDigits = 0
        }
    }
    var liveNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            liveNowMs = System.currentTimeMillis()
        }
    }

    val scopedRequests = remember(requests, role, partnerFilterId, ordersById) {
        when {
            role.equals("PARTNER", ignoreCase = true) || !partnerFilterId.isNullOrBlank() -> {
                val pid = partnerFilterId.orEmpty()
                if (pid.isBlank()) emptyList()
                else requests.filter { req ->
                    req.partnerId == pid ||
                        ordersById[req.orderId]?.partnerId == pid ||
                        ordersById[req.orderId]?.partnerSplits?.any { it.partnerId == pid } == true
                }
            }
            else -> requests
        }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, CyberCyan.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("synchronized_dispute_panel_${role.lowercase()}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Gavel, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when (role.uppercase()) {
                            "PARTNER" -> "PARTNER DISPUTE & 7-DAY REFUND / 24H RETURN TRACKER (${scopedRequests.size})"
                            "ADMIN" -> "DISPUTE RESOLUTION & CUSTOMER-FIRST PAYSTACK RULINGS (${scopedRequests.size})"
                            else -> "LIVE DISPUTE RESOLUTION & REFUND TRACKER (${scopedRequests.size})"
                        },
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp,
                        color = CyberCyan
                    )
                }
            }

            if (scopedRequests.isEmpty()) {
                Text(
                    text = if (role.equals("PARTNER", ignoreCase = true)) {
                        "No active or historical frozen refund disputes tied to your Partner ID."
                    } else {
                        "No refund disputes or Paystack escrow freezes recorded."
                    },
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                scopedRequests.forEach { req ->
                    val isSettledRefund = req.status == ReturnRefundStatus.REFUNDED
                    val isDeclined = req.status == ReturnRefundStatus.DECLINED
                    val isFrozen = !isSettledRefund && !isDeclined
                    val badgeColor = when {
                        isSettledRefund -> SuccessGreen
                        isDeclined -> Color(0xFFEF4444)
                        else -> AccentGold
                    }
                    val slaTarget = req.slaExpiresAt.takeIf { it > 0L } ?: (req.createdAt + 30L * 86_400_000L)
                    val remSlaMs = (slaTarget - liveNowMs).coerceAtLeast(0L)
                    val remDays = remSlaMs / 86_400_000L
                    val remHours = (remSlaMs % 86_400_000L) / 3_600_000L
                    var adminNoteInput by remember(req.id, req.adminNote) { mutableStateOf(req.adminNote) }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = badgeColor.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dispute_panel_card_${req.id}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${req.id} • Order ${req.orderId}",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Surface(shape = RoundedCornerShape(6.dp), color = badgeColor.copy(alpha = 0.18f)) {
                                    Text(
                                        text = if (isFrozen) "FROZEN > 1-HR • 30D SLA" else req.status.label.uppercase(),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = badgeColor,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Text(
                                text = "Customer: ${req.customerName} (${req.customerPhone.ifBlank { "No phone" }}) • Amount: ${nairaFormat.format(req.refundAmount)}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Order Time: ${formatTimestampSeconds(req.orderSubmittedAt.takeIf { it > 0L } ?: req.createdAt)} • Claim Frozen: ${formatTimestampSeconds(req.frozenAt.takeIf { it > 0L } ?: req.createdAt)}",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (req.selectedReasons.isNotEmpty()) {
                                req.selectedReasons.forEach { cat ->
                                    Text(
                                        text = "☑ ${cat.label}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            } else {
                                Text("Reason: ${req.reason}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }

                            if (req.itemsBreakdownLabel.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = req.itemsBreakdownLabel,
                                        fontSize = 10.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }

                            if (req.details.isNotBlank()) {
                                Text("Details: ${req.details}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }

                            if (isFrozen) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = AccentGold.copy(alpha = 0.14f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.LockClock, contentDescription = null, tint = AccentGold, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Paystack Escrow Frozen beyond 1-hr release • 7-Day Refund SLA Remaining: ${remDays}d ${remHours}h",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Black,
                                            color = AccentGold
                                        )
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AccountBalance, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                val bankSummary = if (role.equals("PARTNER", ignoreCase = true)) {
                                    "Preference: ${req.refundChoice.label} • Customer payout account verified"
                                } else {
                                    "Preference: ${req.refundChoice.label} • ${req.bankName.ifBlank { "Bank Pending" }} ${req.accountNumber} (${req.accountName})"
                                }
                                Text(
                                    text = bankSummary,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CyberCyan
                                )
                            }

                            if (isSettledRefund) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = SuccessGreen.copy(alpha = 0.15f),
                                    border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.55f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = "CUSTOMER-FIRST BANK SETTLEMENT EXECUTED (${req.customerFirstPayoutRef.ifBlank { "PSK-CUST-FIRST" }})",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Black,
                                                color = SuccessGreen
                                            )
                                        }
                                        Text(
                                            text = "Frozen amount released to Customer bank account FIRST (${formatTimestampSeconds(req.customerFirstSettledAt.takeIf { it > 0L } ?: req.resolvedAt)}). Both Admin & Partner commissions forfeited.",
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (role.equals("CUSTOMER", ignoreCase = true) && req.refundChoice == RefundSettlementChoice.REUSE_AFTER_CUSTOMER_CREDIT) {
                                            Text(
                                                text = "✓ Your refund is settled in your account first — you may now reuse it to purchase another item.",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = CyberCyan
                                            )
                                        }
                                    }
                                }
                            } else if (role.equals("PARTNER", ignoreCase = true) && isFrozen) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFEF4444).copy(alpha = 0.10f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Funds frozen in Paystack dispute. If resolved in Customer's favor, payout returns to Customer first & both commissions are forfeited.",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFFEF4444)
                                        )
                                    }
                                }
                            }

                            if (req.proofImageUrl.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onOpenProof(req.proofImageUrl) }
                                        .background(MaterialTheme.colorScheme.surface)
                                        .padding(6.dp)
                                ) {
                                    AsyncImage(
                                        model = req.proofImageUrl,
                                        contentDescription = "Dispute media proof",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Inspect ${req.proofMediaType} Proof",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CyberCyan
                                    )
                                }
                            }

                            if (req.adminNote.isNotBlank()) {
                                Text("Admin Ruling Note: ${req.adminNote}", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                            }

                            if (role.equals("ADMIN", ignoreCase = true) && !isSettledRefund && !isDeclined && onExecuteCustomerFirstRefund != null) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                OutlinedTextField(
                                    value = adminNoteInput,
                                    onValueChange = { adminNoteInput = it },
                                    label = { Text("Dispute Ruling Note") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            onExecuteCustomerFirstRefund(
                                                req.id,
                                                adminNoteInput.ifBlank { "Resolved in Customer's favor — Customer-first Paystack bank release completed." }
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = PaystackNavy),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("dispute_customer_first_refund_button_${req.id}")
                                    ) {
                                        Text("Release Refund to Customer FIRST", fontSize = 11.sp, fontWeight = FontWeight.Black)
                                    }
                                    if (onApproveReturn != null) {
                                        OutlinedButton(
                                            onClick = {
                                                onApproveReturn(req.id, adminNoteInput.ifBlank { "Return approved — inspect parcel before final payout." })
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Approve Return", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    if (onDecline != null) {
                                        OutlinedButton(
                                            onClick = {
                                                onDecline(req.id, adminNoteInput.ifBlank { "Dispute declined — evidence did not support claim." })
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Decline Claim", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFEF4444))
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
}
