package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AssignmentReturn
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.EscrowStatus
import com.example.data.model.Order
import com.example.data.model.PickupStationPolicy
import com.example.data.model.RefundReasonCategory
import com.example.data.model.RefundSettlementChoice
import com.example.data.model.ReturnRefundRequest
import com.example.data.model.ReturnRefundStatus
import com.example.data.model.formatTimestampSeconds
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CancelOrderConfirmDialog(
    order: Order,
    onDismiss: () -> Unit,
    onConfirmCancel: (reason: String) -> Unit
) {
    val quickReasons = listOf(
        "Ordered by mistake",
        "Changed size / color",
        "Delivery address needs update",
        "Found another item",
        "Payment issue"
    )
    var selectedReason by remember { mutableStateOf(quickReasons.first()) }
    var customNote by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Default.Cancel,
                contentDescription = null,
                tint = Color(0xFFDC2626),
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = "Cancel Order ${order.orderId}?",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Pre-dispatch orders can be cancelled immediately. Reserved stock is restored automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickReasons.forEach { reason ->
                        FilterChip(
                            selected = selectedReason == reason,
                            onClick = { selectedReason = reason },
                            label = { Text(reason, fontSize = 11.sp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = customNote,
                    onValueChange = { customNote = it },
                    label = { Text("Additional note (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 2
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalReason = listOf(selectedReason, customNote.trim())
                        .filter { it.isNotBlank() }
                        .joinToString(" — ")
                    onConfirmCancel(finalReason)
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                modifier = Modifier.testTag("confirm_cancel_order_button")
            ) {
                Text("Cancel Order", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Keep Order")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReturnRefundRequestDialog(
    order: Order,
    onDismiss: () -> Unit,
    onSubmit: (reason: String, details: String, proofUri: String) -> Unit
) {
    val naira = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply { maximumFractionDigits = 0 }
    }
    val reasons = listOf(
        "Wrong item / size delivered",
        "Damaged or defective item",
        "Missing item from parcel",
        "Item does not match description",
        "Quality / Freshness issue"
    )
    var selectedReason by remember { mutableStateOf(reasons.first()) }
    var details by remember { mutableStateOf("") }
    var proofUri by remember { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) proofUri = uri
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF062E22),
        titleContentColor = Color(0xFFFDE047),
        icon = {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFDC2626).copy(alpha = 0.22f),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    Icons.Default.AssignmentReturn,
                    contentDescription = "Request Return or Refund",
                    tint = Color(0xFFFDE047),
                    modifier = Modifier.padding(10.dp).size(28.dp)
                )
            }
        },
        title = {
            Text(
                text = "Request Return / Refund",
                fontWeight = FontWeight.Black,
                fontSize = 19.sp,
                color = Color(0xFFFDE047)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .testTag("return_refund_dialog"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF064E3B),
                    border = BorderStroke(1.2.dp, Color(0xFF34D399).copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Order ${order.orderId} • ${naira.format(order.totalAmount)}",
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp,
                            color = Color(0xFF34D399)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = order.itemsSummary.replace("\n", " "),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.White,
                            maxLines = 3
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF052E16),
                    border = BorderStroke(1.dp, Color(0xFFFDE047).copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("return_refund_shoppapp_policy_card")
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "SHOPPAPP RETURN POLICY (24H PICKUP RETURN • 7-DAY REFUND)",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFFFDE047)
                        )
                        PickupStationPolicy.RETURN_POLICY_RULES.forEach { rule ->
                            Text(
                                text = "• $rule",
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }
                }
                Text(
                    text = "Select Return / Refund Reason:",
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp,
                    color = Color(0xFF38BDF8)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    reasons.forEach { reason ->
                        val isSelected = selectedReason == reason
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedReason = reason },
                            label = {
                                Text(
                                    text = reason,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isSelected) Color(0xFF052E16) else Color.White
                                )
                            },
                            colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFFFDE047),
                                containerColor = Color(0xFF065F46),
                                selectedLabelColor = Color(0xFF052E16),
                                labelColor = Color.White
                            ),
                            border = androidx.compose.material3.FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = Color(0xFF34D399).copy(alpha = 0.6f),
                                selectedBorderColor = Color(0xFFFDE047)
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = {
                        Text(
                            "Describe Issue & Refund Preference",
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF38BDF8)
                        )
                    },
                    placeholder = {
                        Text(
                            "Explain defect, wrong size, or preferred bank refund",
                            color = Color.White.copy(alpha = 0.65f),
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    ),
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFFFDE047),
                        unfocusedBorderColor = Color(0xFF34D399)
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4
                )
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    border = BorderStroke(
                        1.5.dp,
                        if (proofUri != null) Color(0xFF34D399) else Color(0xFFFDE047)
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (proofUri != null) Color(0xFF065F46) else Color(0xFF064E3B),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(
                        if (proofUri != null) Icons.Default.CheckCircle else Icons.Default.AddPhotoAlternate,
                        contentDescription = "Attach proof photo",
                        modifier = Modifier.size(18.dp),
                        tint = if (proofUri != null) Color(0xFF34D399) else Color(0xFFFDE047)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (proofUri != null) "Photo Proof Attached (Tap to change)" else "Attach Exact Product Image / Screenshot",
                        fontWeight = FontWeight.Black,
                        fontSize = 12.5.sp,
                        color = Color.White
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        selectedReason,
                        details.trim().ifBlank { selectedReason },
                        proofUri?.toString().orEmpty()
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF10B981),
                    contentColor = Color(0xFF052E16)
                ),
                modifier = Modifier.height(48.dp).testTag("submit_return_refund_button")
            ) {
                Text("Submit Request", fontWeight = FontWeight.Black, fontSize = 14.sp)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Close", fontWeight = FontWeight.Black, color = Color(0xFFF87171))
            }
        }
    )
}

@Composable
fun RequestRefundClaimDialog(
    order: Order,
    defaultBankName: String = "",
    defaultAccountNumber: String = "",
    defaultAccountName: String = "",
    existingReturnRequest: ReturnRefundRequest? = null,
    onVerifyEvidenceUri: (proofUri: String, mediaType: String) -> Pair<Boolean, String> = { uri, _ ->
        if (uri.isNotBlank()) true to "Verified: Exact delivered product evidence."
        else false to "wrong image upload — attach the exact delivered product image"
    },
    onRequestUnfreezePin: ((onResult: (Boolean, String, String) -> Unit) -> Unit)? = null,
    onConfirmUnfreezePin: ((pinInput: String, onResult: (Boolean, String) -> Unit) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSubmitClaim: (
        reasons: List<RefundReasonCategory>,
        details: String,
        proofUri: String,
        mediaType: String,
        refundChoice: RefundSettlementChoice,
        bankName: String,
        accountNumber: String,
        accountName: String
    ) -> Unit
) {
    val context = LocalContext.current
    val naira = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply { maximumFractionDigits = 0 }
    }
    var currentPage by remember { mutableIntStateOf(1) }
    var selectedReasons by remember(existingReturnRequest?.id) {
        mutableStateOf(
            existingReturnRequest?.selectedReasons?.takeIf { it.isNotEmpty() }?.toSet()
                ?: setOf(RefundReasonCategory.PHYSICAL_DAMAGE_TRANSPORT)
        )
    }
    var details by remember(existingReturnRequest?.id) { mutableStateOf(existingReturnRequest?.details.orEmpty()) }
    var proofUri by remember(existingReturnRequest?.id) {
        mutableStateOf(existingReturnRequest?.proofImageUrl?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) })
    }
    var proofMediaType by remember(existingReturnRequest?.id) {
        mutableStateOf(existingReturnRequest?.proofMediaType?.ifBlank { "IMAGE" } ?: "IMAGE")
    }
    var refundChoice by remember(existingReturnRequest?.id) {
        mutableStateOf(existingReturnRequest?.refundChoice ?: RefundSettlementChoice.DIRECT_ACCOUNT_CREDIT)
    }
    var bankName by remember(defaultBankName, existingReturnRequest?.bankName) {
        mutableStateOf(existingReturnRequest?.bankName?.ifBlank { defaultBankName } ?: defaultBankName)
    }
    var accountNumber by remember(defaultAccountNumber, existingReturnRequest?.accountNumber) {
        mutableStateOf(existingReturnRequest?.accountNumber?.ifBlank { defaultAccountNumber } ?: defaultAccountNumber)
    }
    var accountName by remember(defaultAccountName, existingReturnRequest?.accountName) {
        mutableStateOf(existingReturnRequest?.accountName?.ifBlank { defaultAccountName } ?: defaultAccountName.ifBlank { order.customerName })
    }
    var validationMsg by remember { mutableStateOf("") }
    var issuedUnfreezePin by remember(existingReturnRequest?.unfreezePinIssued) {
        mutableStateOf(existingReturnRequest?.unfreezePinIssued.orEmpty())
    }
    var unfreezePinInput by remember { mutableStateOf("") }
    var unfreezeStatusMsg by remember { mutableStateOf("") }
    var unfreezeIsError by remember { mutableStateOf(false) }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            proofUri = uri
            validationMsg = ""
            val mime = runCatching { context.contentResolver.getType(uri).orEmpty() }.getOrDefault("")
            proofMediaType = if (mime.contains("video", ignoreCase = true) || uri.toString().contains("video", ignoreCase = true)) {
                "VIDEO"
            } else {
                "IMAGE"
            }
        }
    }

    val isDisputeFrozen = existingReturnRequest != null ||
        order.disputeFlag ||
        order.escrowStatus == EscrowStatus.DISPUTED

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF062E22),
            border = BorderStroke(1.5.dp, Color(0xFF34D399).copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 560.dp)
                .heightIn(max = 720.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.AssignmentReturn,
                        contentDescription = "Request Refund",
                        tint = Color(0xFFFDE047),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Customer Refund Request • Page $currentPage of 2",
                        fontWeight = FontWeight.Black,
                        fontSize = 15.5.sp,
                        color = Color(0xFFFDE047)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { currentPage = 1 },
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (currentPage == 1) Color(0xFFFDE047) else Color(0xFF052E16),
                            contentColor = if (currentPage == 1) Color(0xFF052E16) else Color.White
                        ),
                        border = BorderStroke(1.dp, Color(0xFFFDE047)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("refund_page_1_tab")
                    ) {
                        Text("1. Policy & Proof", fontSize = 10.5.sp, fontWeight = FontWeight.Black)
                    }
                    OutlinedButton(
                        onClick = { currentPage = 2 },
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (currentPage == 2) Color(0xFF34D399) else Color(0xFF052E16),
                            contentColor = if (currentPage == 2) Color(0xFF052E16) else Color.White
                        ),
                        border = BorderStroke(1.dp, Color(0xFF34D399)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("refund_page_2_tab")
                    ) {
                        Text("2. Bank Account", fontSize = 10.5.sp, fontWeight = FontWeight.Black)
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .testTag("customer_request_refund_dialog"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (currentPage == 1) {
                    // Page 1: Order Summary Table, Attached Updated Return Policy, Reasons, Evidence Image Check & Customer UNFREEZE/RELEASE
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF064E3B),
                        border = BorderStroke(1.2.dp, Color(0xFF34D399).copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("refund_summary_table_card")
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "ORDER SUMMARY TABLE",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFFFDE047)
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Order ID", fontSize = 10.5.sp, color = Color.White.copy(alpha = 0.75f))
                                Text(order.orderId, fontSize = 11.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, color = Color(0xFF34D399))
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Customer", fontSize = 10.5.sp, color = Color.White.copy(alpha = 0.75f))
                                Text("${order.customerName} (${order.customerPhone})", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Order Submitted", fontSize = 10.5.sp, color = Color.White.copy(alpha = 0.75f))
                                Text(formatTimestampSeconds(order.createdAt), fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, color = Color.White)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Locked Escrow Amount", fontSize = 10.5.sp, color = Color.White.copy(alpha = 0.75f))
                                Text(naira.format(order.totalAmount), fontSize = 12.sp, fontWeight = FontWeight.Black, color = Color(0xFFFDE047))
                            }
                            HorizontalDivider(color = Color.White.copy(alpha = 0.2f))
                            Text(
                                text = order.itemsSummary.replace("\n", " • ").ifBlank { "Ordered Product(s)" },
                                fontSize = 10.5.sp,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                            if (order.partnerSplits.isNotEmpty()) {
                                order.partnerSplits.forEach { split ->
                                    Text(
                                        text = "• ${split.partnerName} (${split.unitsCount} unit(s)) = ${naira.format(split.grossAmount)}",
                                        fontSize = 10.sp,
                                        color = Color(0xFF93C5FD)
                                    )
                                }
                            }
                        }
                    }

                    // Attached Updated Shoppapp Return Policy (Rules a-e + Mandate)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF052E16),
                        border = BorderStroke(1.2.dp, Color(0xFFFDE047).copy(alpha = 0.75f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("refund_attached_policy_card")
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Gavel, contentDescription = null, tint = Color(0xFFFDE047), modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "SHOPPAPP RETURN & REFUND POLICY (7-DAY REFUND • 24H RETURN)",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFFDE047)
                                )
                            }
                            PickupStationPolicy.RETURN_POLICY_RULES.forEach { rule ->
                                val isMandate = rule == PickupStationPolicy.RETURN_POLICY_ENFORCEMENT_MANDATE
                                Text(
                                    text = if (isMandate) rule else "• $rule",
                                    fontSize = 9.5.sp,
                                    lineHeight = 13.sp,
                                    fontWeight = if (isMandate) FontWeight.Black else FontWeight.Normal,
                                    color = if (isMandate) Color(0xFFFDE047) else Color.White.copy(alpha = 0.92f)
                                )
                            }
                        }
                    }

                    Text(
                        text = "Select Refund Reason(s) from Shoppapp Return Policy *",
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp,
                        color = Color(0xFF38BDF8)
                    )
                    RefundReasonCategory.entries.forEach { category ->
                        val checked = category in selectedReasons
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (checked) Color(0xFF065F46) else Color(0xFF052E16),
                            border = BorderStroke(1.dp, if (checked) Color(0xFFFDE047) else Color(0xFF34D399).copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    selectedReasons = if (checked) selectedReasons - category else selectedReasons + category
                                }
                                .testTag("refund_reason_checkbox_${category.name}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        selectedReasons = if (checked) selectedReasons - category else selectedReasons + category
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = Color(0xFFFDE047),
                                        checkmarkColor = Color(0xFF052E16),
                                        uncheckedColor = Color.White
                                    )
                                )
                                Text(
                                    text = category.label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it },
                        label = { Text("Additional Evidence Details (Optional)", color = Color(0xFF38BDF8), fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth().testTag("refund_details_input"),
                        minLines = 2,
                        maxLines = 3
                    )

                    // Customer guidance to attach downloaded exact product image or screenshot image
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF0EA5E9).copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("refund_evidence_guidance_banner")
                    ) {
                        Text(
                            text = "IMPORTANT: Please attach a downloaded image of the delivered product or attach a screenshot image of the product. Any look-alike or unrelated product image will be rejected on SEND ('wrong image upload — attach the exact delivered product image').",
                            fontSize = 10.sp,
                            lineHeight = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFBAE6FD),
                            modifier = Modifier.padding(9.dp)
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            mediaPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        border = BorderStroke(1.4.dp, if (proofUri != null) Color(0xFF34D399) else Color(0xFFFDE047)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (proofUri != null) Color(0xFF065F46) else Color(0xFF052E16),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("refund_upload_media_button")
                    ) {
                        Icon(
                            if (proofUri != null) Icons.Default.CheckCircle else Icons.Default.AddPhotoAlternate,
                            contentDescription = "Upload photo or video proof",
                            tint = if (proofUri != null) Color(0xFF34D399) else Color(0xFFFDE047),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (proofUri != null) "$proofMediaType Proof Attached (Tap to change)" else "Attach Exact Product Image / Screenshot / Video *",
                            fontWeight = FontWeight.Black,
                            fontSize = 11.5.sp,
                            color = Color.White
                        )
                    }
                    if (proofUri != null) {
                        Text(
                            text = "Attached: ${proofUri?.lastPathSegment ?: proofUri.toString()}",
                            fontSize = 10.sp,
                            color = Color(0xFF34D399),
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    // Customer Section (b): Minor Issue Acceptance & Automatic UNFREEZE/RELEASE + 4-Digit Confirmation PIN
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF0F172A).copy(alpha = 0.72f),
                        border = BorderStroke(1.2.dp, Color(0xFF38BDF8).copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customer_unfreeze_release_section")
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.LockOpen, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "SECTION (b): MINOR ISSUE ACCEPTANCE • UNFREEZE/RELEASE",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF38BDF8)
                                )
                            }
                            Text(
                                text = "If you see the issue raised in the delivered product and consider it a minor issue, and wish to accept the product after contacting Shoppapp Admin for explanations and getting satisfied with the reasons expressed by Shoppapp Admin, click UNFREEZE/RELEASE below to willingly permit automatic unfreezing of fund and release to complete Shoppapp/Partner split.",
                                fontSize = 9.8.sp,
                                lineHeight = 13.5.sp,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                            Button(
                                onClick = {
                                    if (onRequestUnfreezePin != null) {
                                        onRequestUnfreezePin { ok, pin, msg ->
                                            unfreezeIsError = !ok
                                            unfreezeStatusMsg = msg
                                            if (ok && pin.length == 4) {
                                                issuedUnfreezePin = pin
                                            }
                                        }
                                    } else {
                                        unfreezeIsError = true
                                        unfreezeStatusMsg = "Submit this Refund Request first before unfreezing a frozen dispute."
                                    }
                                },
                                enabled = existingReturnRequest?.status != ReturnRefundStatus.REFUNDED,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isDisputeFrozen) Color(0xFF0EA5E9) else Color(0xFF334155),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("customer_refund_unfreeze_release_button")
                            ) {
                                Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("UNFREEZE/RELEASE", fontWeight = FontWeight.Black, fontSize = 12.sp)
                            }

                            if (issuedUnfreezePin.length == 4) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFF065F46),
                                    border = BorderStroke(1.2.dp, Color(0xFFFDE047)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Pin, contentDescription = null, tint = Color(0xFFFDE047), modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = "Paystack 4-Digit Unfreeze Confirmation PIN: $issuedUnfreezePin",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Black,
                                                fontFamily = FontFamily.Monospace,
                                                color = Color(0xFFFDE047),
                                                modifier = Modifier.testTag("customer_unfreeze_pin_display")
                                            )
                                        }
                                        Text(
                                            text = "Enter and send this 4-digit PIN back to Paystack below to automatically unfreeze & complete Shoppapp/Partner split.",
                                            fontSize = 9.5.sp,
                                            color = Color.White.copy(alpha = 0.88f)
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            OutlinedTextField(
                                                value = unfreezePinInput,
                                                onValueChange = {
                                                    unfreezePinInput = it.filter { ch -> ch.isDigit() }.take(4)
                                                    if (unfreezeIsError) unfreezeIsError = false
                                                },
                                                label = { Text("4-Digit PIN") },
                                                placeholder = { Text(issuedUnfreezePin) },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                singleLine = true,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("customer_unfreeze_pin_input")
                                            )
                                            Button(
                                                enabled = unfreezePinInput.length == 4,
                                                onClick = {
                                                    onConfirmUnfreezePin?.invoke(unfreezePinInput) { ok, msg ->
                                                        unfreezeIsError = !ok
                                                        unfreezeStatusMsg = msg
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = Color(0xFF10B981),
                                                    contentColor = Color(0xFF052E16)
                                                ),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("customer_unfreeze_pin_send_btn")
                                            ) {
                                                Text("Send PIN", fontWeight = FontWeight.Black, fontSize = 11.5.sp)
                                            }
                                        }
                                    }
                                }
                            }
                            if (unfreezeStatusMsg.isNotBlank()) {
                                Text(
                                    text = unfreezeStatusMsg,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (unfreezeIsError) Color(0xFFF87171) else Color(0xFF34D399),
                                    modifier = Modifier.testTag(if (unfreezeIsError) "customer_unfreeze_pin_error" else "customer_unfreeze_pin_success")
                                )
                            }
                        }
                    }
                } else {
                    // Page 2: Conventional Bank Account Details & Settlement Preference
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF064E3B),
                        border = BorderStroke(1.2.dp, Color(0xFF34D399).copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("refund_page_2_header")
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "PAGE 2: CONVENTIONAL BANK ACCOUNT FOR PAYSTACK REFUND",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF34D399)
                            )
                            Text(
                                text = "Add your conventional bank account details where Paystack will transfer your refund money within 7 days (Section a) upon verification and 24-hour pickup station return compliance.",
                                fontSize = 10.sp,
                                lineHeight = 13.5.sp,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }

                    Text(
                        text = "Refund Settlement Preference *",
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp,
                        color = Color(0xFF38BDF8)
                    )
                    RefundSettlementChoice.entries.forEach { choice ->
                        val isSelected = refundChoice == choice
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) Color(0xFF065F46) else Color(0xFF052E16),
                            border = BorderStroke(1.dp, if (isSelected) Color(0xFF34D399) else Color(0xFF34D399).copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { refundChoice = choice }
                                .testTag("refund_choice_${choice.name}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { refundChoice = choice },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = Color(0xFF34D399),
                                        checkmarkColor = Color(0xFF052E16),
                                        uncheckedColor = Color.White
                                    )
                                )
                                Text(
                                    text = choice.label,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFFDE047).copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color(0xFFFDE047).copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Customer-First 7-Day Rule: Even if you select 'Reuse money to purchase another item', Paystack ALWAYS releases the frozen refund into your conventional bank account FIRST within 7 days before optional reordering.",
                            fontSize = 10.sp,
                            lineHeight = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFDE047),
                            modifier = Modifier.padding(8.dp)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AccountBalance, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Conventional Bank Account Details *",
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            color = Color(0xFF34D399)
                        )
                    }
                    OutlinedTextField(
                        value = bankName,
                        onValueChange = { bankName = it },
                        label = { Text("Conventional Bank Name *") },
                        placeholder = { Text("e.g., Zenith Bank, GTBank, Access Bank") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("refund_bank_name_input")
                    )
                    OutlinedTextField(
                        value = accountNumber,
                        onValueChange = { accountNumber = it.filter { c -> c.isDigit() }.take(10) },
                        label = { Text("Account Number (10 digits) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("refund_account_number_input")
                    )
                    OutlinedTextField(
                        value = accountName,
                        onValueChange = { accountName = it },
                        label = { Text("Account Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("refund_account_name_input")
                    )
                }

                if (validationMsg.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFDC2626).copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, Color(0xFFF87171)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = Color(0xFFF87171), modifier = Modifier.size(16.dp))
                            Text(
                                text = validationMsg,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFFF87171),
                                modifier = Modifier.testTag("refund_wrong_image_error")
                            )
                        }
                    }
                }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (currentPage == 2) {
                            TextButton(
                                onClick = { currentPage = 1 },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("refund_back_page_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color(0xFF38BDF8))
                                Spacer(Modifier.width(4.dp))
                                Text("Back", fontWeight = FontWeight.Black, color = Color(0xFF38BDF8))
                            }
                        }
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Close", fontWeight = FontWeight.Black, color = Color(0xFFF87171))
                        }
                    }
                    if (currentPage == 1) {
                        Button(
                            onClick = {
                                validationMsg = ""
                                currentPage = 2
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF10B981),
                                contentColor = Color(0xFF052E16)
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("refund_next_page_button")
                        ) {
                            Text("Next: Bank Account", fontWeight = FontWeight.Black, fontSize = 12.sp)
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    } else {
                        Button(
                            onClick = {
                                val rawUri = proofUri?.toString().orEmpty()
                                val (imgOk, imgMsg) = onVerifyEvidenceUri(rawUri, proofMediaType)
                                when {
                                    selectedReasons.isEmpty() -> {
                                        validationMsg = "Select at least one reason checkbox on Page 1."
                                    }
                                    !imgOk -> {
                                        validationMsg = imgMsg
                                    }
                                    bankName.isBlank() || accountNumber.length < 10 || accountName.isBlank() -> {
                                        validationMsg = "Enter Conventional Bank Name, 10-digit Account Number, and Account Name."
                                    }
                                    else -> {
                                        validationMsg = ""
                                        onSubmitClaim(
                                            selectedReasons.toList(),
                                            details.trim(),
                                            rawUri,
                                            proofMediaType,
                                            refundChoice,
                                            bankName.trim(),
                                            accountNumber.trim(),
                                            accountName.trim()
                                        )
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF10B981),
                                contentColor = Color(0xFF052E16)
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("customer_refund_send_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("SEND", fontWeight = FontWeight.Black, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

