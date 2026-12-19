package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.CustomerLoyaltyOfferStatus
import com.example.ui.theme.AccentGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.SuccessGreen
import java.text.NumberFormat
import kotlin.math.roundToInt

/**
 * Pure helper returning the loading percentage (0..100) for the rectangular regular-visit bar.
 * Returns 100 ONLY when required regular visits AND checkout amount & category are all met.
 */
fun computeLoyaltyBarPercent(status: CustomerLoyaltyOfferStatus): Int {
    val cfg = status.config
    val requiredVisits = cfg.minPatronages.coerceAtLeast(1)
    val visitsCountingCurrent = status.qualifyingPriorVisitsInWindow +
        if (status.currentCartEligibleForVisit) 1 else 0
    val cappedVisits = visitsCountingCurrent.coerceAtMost(requiredVisits)
    val rawVisitPct = ((cappedVisits.toFloat() / requiredVisits.toFloat()) * 100f)
        .roundToInt()
        .coerceIn(0, 100)
    return if (status.isClaimBoxActivated) {
        100
    } else if (rawVisitPct >= 100 && (!status.minAmountMet || !status.categoryMatched)) {
        // Hold below 100% visually until checkout amount & category qualification are satisfied
        95
    } else {
        rawVisitPct
    }
}

/**
 * Crisp rectangular segmented loading bar visualizing a customer's regular-visit progress
 * from 0% up to 100% (unlocked & ready to CLAIM once required visits & checkout amount are met).
 */
@Composable
fun LoyaltyVisitProgressBar(
    status: CustomerLoyaltyOfferStatus,
    currentCheckoutSubtotal: Double,
    nairaFormat: NumberFormat,
    modifier: Modifier = Modifier
) {
    val cfg = status.config
    val requiredVisits = cfg.minPatronages.coerceAtLeast(1)
    val visitsCountingCurrent = status.qualifyingPriorVisitsInWindow +
        if (status.currentCartEligibleForVisit) 1 else 0
    val cappedVisits = visitsCountingCurrent.coerceAtMost(requiredVisits)
    val displayPercent = computeLoyaltyBarPercent(status)
    val targetFraction = (displayPercent / 100f).coerceIn(0f, 1f)

    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "loyalty_bar_fill"
    )

    val isFullUnlocked = status.isClaimBoxActivated
    val borderColor = if (isFullUnlocked) SuccessGreen else AccentGold.copy(alpha = 0.75f)
    val fillBrush = if (isFullUnlocked) {
        Brush.horizontalGradient(listOf(SuccessGreen, Color(0xFF16A34A)))
    } else {
        Brush.horizontalGradient(listOf(CyberCyan, AccentGold))
    }
    val trackShape = RoundedCornerShape(6.dp)
    val shortfall = (cfg.minRecurrentCheckoutAmount - currentCheckoutSubtotal).coerceAtLeast(0.0)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Header: Label + Live Percentage Badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Visit Progress ($cappedVisits / $requiredVisits Regular Visits)",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = if (isFullUnlocked) SuccessGreen else AccentGold.copy(alpha = 0.22f),
                border = BorderStroke(1.dp, if (isFullUnlocked) SuccessGreen else AccentGold)
            ) {
                Text(
                    text = if (isFullUnlocked) "100% READY" else "$displayPercent%",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Black,
                    color = if (isFullUnlocked) Color.White else AccentGold,
                    modifier = Modifier
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                        .testTag("checkout_loyalty_progress_percent")
                )
            }
        }

        // Tall Segmented Rectangular Loading Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(trackShape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f))
                .border(BorderStroke(1.5.dp, borderColor), trackShape)
                .testTag("checkout_loyalty_loading_bar")
        ) {
            // Animated rectangular fill
            if (animatedFraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(animatedFraction)
                        .background(fillBrush)
                )
            }

            // Equal visit-step rectangular divider segments (e.g. 5 segments for 5 regular visits)
            if (requiredVisits in 2..12) {
                Row(modifier = Modifier.fillMaxSize()) {
                    for (idx in 1..requiredVisits) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            if (idx < requiredVisits) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .width(1.dp)
                                        .fillMaxHeight()
                                        .background(Color.Black.copy(alpha = 0.22f))
                                )
                            }
                        }
                    }
                }
            }

            // High-contrast centered label inside bar
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                val barText = when {
                    isFullUnlocked -> "100% LOADED • CLAIM ${nairaFormat.format(status.claimableAmount)} NOW!"
                    cappedVisits >= requiredVisits && !status.minAmountMet -> "$displayPercent% • Add ${nairaFormat.format(shortfall)} to Unlock"
                    cappedVisits == 0 -> "0% • Complete ${requiredVisits} Qualifying Visits"
                    else -> "$displayPercent% Loaded ($cappedVisits/$requiredVisits visits)"
                }
                Text(
                    text = barText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = if (animatedFraction >= 0.45f) Color.Black else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("checkout_loyalty_loading_bar_label")
                )
            }
        }

        // Dual Eligibility Check Row (Visits + Checkout Amount)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val visitsMet = cappedVisits >= requiredVisits
            LoyaltyRequirementPill(
                label = if (visitsMet) "Visits: $cappedVisits/$requiredVisits ✓" else "Visits: $cappedVisits/$requiredVisits",
                isMet = visitsMet,
                modifier = Modifier.weight(1f)
            )
            LoyaltyRequirementPill(
                label = if (status.minAmountMet) {
                    "Checkout ≥ ${nairaFormat.format(cfg.minRecurrentCheckoutAmount)} ✓"
                } else {
                    "Add ${nairaFormat.format(shortfall)} more"
                },
                isMet = status.minAmountMet,
                modifier = Modifier.weight(1.2f)
            )
        }
    }
}

@Composable
private fun LoyaltyRequirementPill(
    label: String,
    isMet: Boolean,
    modifier: Modifier = Modifier
) {
    val tint = if (isMet) SuccessGreen else AccentGold
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = tint.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (isMet) Icons.Default.CheckCircle else Icons.Default.Schedule,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
