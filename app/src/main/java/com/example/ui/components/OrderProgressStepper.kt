package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CreditVerificationStatus
import com.example.data.model.OrderStatus
import com.example.ui.theme.AccentGold
import com.example.ui.theme.SuccessGreen

@Composable
fun OrderProgressStepper(
    status: OrderStatus,
    creditVerificationStatus: CreditVerificationStatus = CreditVerificationStatus.PENDING_CREDIT,
    modifier: Modifier = Modifier
) {
    if (status == OrderStatus.CANCELLED) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFFDC2626).copy(alpha = 0.12f),
            modifier = modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Cancel,
                    contentDescription = "Order Cancelled",
                    tint = Color(0xFFDC2626),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Order Cancelled / Reversed",
                    color = Color(0xFFDC2626),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        return
    }

    val currentStepIndex = when (status) {
        OrderStatus.PENDING_VERIFICATION -> 0
        OrderStatus.CONFIRMED, OrderStatus.VERIFIED -> 1
        OrderStatus.OUT_FOR_DELIVERY -> 2
        OrderStatus.DELIVERED -> 3
        OrderStatus.CANCELLED -> 0
    }

    val isPaymentFailed = currentStepIndex == 0 &&
        creditVerificationStatus == CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED
    val isPaymentDelayed = currentStepIndex == 0 &&
        creditVerificationStatus == CreditVerificationStatus.NETWORK_DELAYED_PENDING

    val unconfirmedStepIcon = when {
        isPaymentFailed -> Icons.Default.ErrorOutline
        isPaymentDelayed -> Icons.Default.Schedule
        else -> Icons.Default.HourglassEmpty
    }

    val steps: List<Pair<String, ImageVector>> = listOf(
        "Receipt Sent" to Icons.Default.ReceiptLong,
        "Confirmed" to if (currentStepIndex >= 1) Icons.Default.Verified else unconfirmedStepIcon,
        "Dispatched" to Icons.Default.LocalShipping,
        "Delivered" to Icons.Default.Home
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            steps.forEachIndexed { index, (label, icon) ->
                val isCompleted = index <= currentStepIndex
                val isCurrent = index == currentStepIndex
                val stepColor = when {
                    index == 0 && currentStepIndex == 0 -> AccentGold
                    index == 1 && isPaymentFailed -> Color(0xFFDC2626)
                    isCompleted -> SuccessGreen
                    else -> MaterialTheme.colorScheme.outlineVariant
                }
                val stateTag = when {
                    isCompleted -> "completed"
                    index == 1 && isPaymentFailed -> "failed"
                    else -> "pending"
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("order_stepper_step_${index}_$stateTag")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .background(
                                    if (index == 0) Color.Transparent
                                    else if (index <= currentStepIndex) SuccessGreen
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                )
                        )

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(if (isCurrent) 28.dp else 24.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isCompleted -> stepColor
                                        index == 1 && isPaymentFailed -> Color(0xFFDC2626).copy(alpha = 0.14f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    }
                                )
                        ) {
                            Icon(
                                imageVector = if (index < currentStepIndex) Icons.Default.Check else icon,
                                contentDescription = if (index == 1 && currentStepIndex == 0) "Confirmed Pending" else label,
                                tint = when {
                                    isCompleted -> Color.White
                                    index == 1 && isPaymentFailed -> Color(0xFFDC2626)
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(14.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .background(
                                    if (index == steps.lastIndex) Color.Transparent
                                    else if (index < currentStepIndex) SuccessGreen
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                )
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = label,
                        fontSize = 9.5.sp,
                        lineHeight = 11.sp,
                        fontWeight = if (isCurrent) FontWeight.Black else if (isCompleted) FontWeight.Bold else FontWeight.Normal,
                        color = when {
                            isCompleted -> stepColor
                            index == 1 && isPaymentFailed -> Color(0xFFDC2626)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
