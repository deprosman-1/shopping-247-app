package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.model.PartnerFolderTransaction
import com.example.data.model.PartnerOrganization
import com.example.data.model.PartnerProductSubmission
import com.example.data.model.PartnershipChatMessage
import com.example.data.model.PartnershipInterestRequest
import com.example.ui.theme.AccentGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.SuccessGreen
import com.example.util.PartnershipActivityCategory
import com.example.util.PartnershipHistoryBuilder

/**
 * Shared reusable Partnership History & Live Chat panel used inside both:
 * 1) Customer Page (Partnership) -> isAdminView = false
 * 2) Admin Control Room (Partner Hub & Customer Folder) -> isAdminView = true
 */
@Composable
fun PartnershipHistoryAndChatPanel(
    interestRequests: List<PartnershipInterestRequest>,
    partners: List<PartnerOrganization>,
    submissions: List<PartnerProductSubmission>,
    transactions: List<PartnerFolderTransaction>,
    chatMessages: List<PartnershipChatMessage>,
    isAdminView: Boolean,
    scopedCustomerId: String = "",
    scopedCustomerPhone: String = "",
    scopedCustomerName: String = "",
    scopedPartnerId: String = "",
    allowGlobalPartnerFilter: Boolean = false,
    senderName: String,
    onSendChatMessage: (
        threadKey: String,
        partnerId: String,
        customerId: String,
        customerPhone: String,
        text: String
    ) -> Unit,
    onOpenLiveCallRoom: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedCategory by remember { mutableStateOf(PartnershipActivityCategory.ALL) }
    var selectedPartnerFilterId by remember(scopedPartnerId) {
        mutableStateOf(if (scopedPartnerId.isNotBlank()) scopedPartnerId else if (allowGlobalPartnerFilter) "ALL" else "")
    }
    var chatDraft by remember { mutableStateOf("") }

    val effectiveIsGlobal = allowGlobalPartnerFilter && selectedPartnerFilterId == "ALL"
    val activePartner = remember(partners, selectedPartnerFilterId, scopedPartnerId) {
        val targetId = if (allowGlobalPartnerFilter) selectedPartnerFilterId else scopedPartnerId
        if (targetId.isBlank() || targetId == "ALL") null else partners.firstOrNull { it.id == targetId }
    }
    val effectiveScopedPartnerIds = remember(activePartner, scopedPartnerId, allowGlobalPartnerFilter, selectedPartnerFilterId) {
        when {
            allowGlobalPartnerFilter && selectedPartnerFilterId == "ALL" -> null
            activePartner != null -> setOf(activePartner.id)
            scopedPartnerId.isNotBlank() -> setOf(scopedPartnerId)
            else -> null
        }
    }

    val effectiveCustId = activePartner?.customerId?.takeIf { it.isNotBlank() } ?: scopedCustomerId
    val effectiveCustPhone = activePartner?.ownerPhone?.takeIf { it.isNotBlank() } ?: scopedCustomerPhone
    val effectiveCustName = activePartner?.ownerName?.takeIf { it.isNotBlank() } ?: scopedCustomerName

    val allEntries = remember(
        interestRequests,
        partners,
        submissions,
        transactions,
        chatMessages,
        effectiveScopedPartnerIds,
        effectiveCustId,
        effectiveCustPhone,
        effectiveCustName,
        effectiveIsGlobal
    ) {
        PartnershipHistoryBuilder.buildEntries(
            interestRequests = interestRequests,
            partners = partners,
            submissions = submissions,
            transactions = transactions,
            chatMessages = chatMessages,
            scopedPartnerIds = effectiveScopedPartnerIds,
            scopedCustomerId = effectiveCustId,
            scopedCustomerPhone = effectiveCustPhone,
            scopedCustomerName = effectiveCustName,
            filterGlobal = effectiveIsGlobal
        )
    }

    val visibleEntries = remember(allEntries, selectedCategory) {
        if (selectedCategory == PartnershipActivityCategory.ALL) allEntries
        else allEntries.filter { it.category == selectedCategory }
    }

    val matchedInterestForThread = remember(interestRequests, effectiveCustId, effectiveCustPhone, effectiveCustName, effectiveIsGlobal) {
        if (effectiveIsGlobal) null
        else interestRequests.firstOrNull { req ->
            PartnershipHistoryBuilder.matchesCustomerIdentity(
                effectiveCustId, effectiveCustPhone, effectiveCustName,
                req.customerId, req.customerPhone, req.customerName
            )
        }
    }

    val activeThreadKey = remember(activePartner, matchedInterestForThread, effectiveCustId, effectiveCustPhone, effectiveCustName, effectiveIsGlobal) {
        if (effectiveIsGlobal) "global"
        else PartnershipHistoryBuilder.resolveThreadKey(
            partner = activePartner,
            interest = matchedInterestForThread,
            customerId = effectiveCustId,
            customerPhone = effectiveCustPhone,
            customerName = effectiveCustName
        )
    }

    val threadChats = remember(chatMessages, activeThreadKey, effectiveIsGlobal, activePartner, effectiveCustId, effectiveCustPhone, effectiveCustName) {
        val list = if (effectiveIsGlobal) {
            chatMessages
        } else {
            chatMessages.filter { msg ->
                msg.threadKey == activeThreadKey ||
                    (activePartner != null && msg.partnerId == activePartner.id) ||
                    (effectiveCustId.isNotBlank() && msg.customerId == effectiveCustId) ||
                    PartnershipHistoryBuilder.matchesCustomerIdentity(
                        effectiveCustId, effectiveCustPhone, effectiveCustName,
                        msg.customerId, msg.customerPhone, msg.senderName
                    )
            }
        }
        list.sortedBy { it.timestamp }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ============================================================
        // 1. LIVE CHAT PANEL (PARTNER <-> ADMIN)
        // ============================================================
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.5.dp, CyberCyan.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("partnership_live_chat_panel")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Default.Chat,
                            contentDescription = "Partnership live chat",
                            tint = CyberCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = if (isAdminView) {
                                    "LIVE PARTNER CHAT PANEL"
                                } else {
                                    "CONTACT ADMIN • LIVE CHAT PANEL"
                                },
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp,
                                color = CyberCyan
                            )
                            Text(
                                text = if (effectiveIsGlobal) {
                                    "Viewing all partner chat threads (${threadChats.size} msgs)"
                                } else {
                                    "Direct saved thread with exact year, date, time & minutes (${threadChats.size} msgs)"
                                },
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = SuccessGreen.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "LIVE",
                            color = SuccessGreen,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                if (onOpenLiveCallRoom != null) {
                    OutlinedButton(
                        onClick = onOpenLiveCallRoom,
                        border = BorderStroke(1.dp, AccentGold),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("partnership_open_live_room_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SupportAgent,
                            contentDescription = "Open live audio video chat room",
                            tint = AccentGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isAdminView) "Open Live Voice / Video / Chat Room" else "Start Live Voice / Video / Screen Chat with Admin",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black,
                            color = AccentGold
                        )
                    }
                }

                HorizontalDivider()

                if (threadChats.isEmpty()) {
                    Text(
                        text = if (isAdminView) {
                            "No partner live chat messages yet. Send a message below to reply directly."
                        } else {
                            "Have a question about your interest form, MOU agreement, or uploaded products? Send a message to Admin below."
                        },
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        threadChats.takeLast(15).forEach { msg ->
                            val isMsgAdmin = msg.senderRole.equals("ADMIN", ignoreCase = true)
                            val alignEnd = if (isAdminView) isMsgAdmin else !isMsgAdmin
                            val bubbleColor = if (isMsgAdmin) {
                                AccentGold.copy(alpha = 0.14f)
                            } else {
                                CyberCyan.copy(alpha = 0.14f)
                            }
                            val borderColor = if (isMsgAdmin) AccentGold.copy(alpha = 0.5f) else CyberCyan.copy(alpha = 0.5f)
                            val ts = PartnershipHistoryBuilder.formatTimestamp(msg.timestamp)

                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = if (alignEnd) Alignment.CenterEnd else Alignment.CenterStart
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = bubbleColor,
                                    border = BorderStroke(1.dp, borderColor),
                                    modifier = Modifier
                                        .fillMaxWidth(0.92f)
                                        .testTag("partnership_chat_msg_${msg.id}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${msg.senderName.ifBlank { msg.senderRole }} • ${if (isMsgAdmin) "ADMIN" else "PARTNER"}",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Black,
                                                color = if (isMsgAdmin) AccentGold else CyberCyan
                                            )
                                            Text(
                                                text = ts.timeWithMinutesAndSeconds,
                                                fontSize = 9.5.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = msg.text,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = ts.formattedLine,
                                            fontSize = 9.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = chatDraft,
                        onValueChange = { chatDraft = it },
                        placeholder = {
                            Text(
                                text = if (isAdminView) "Reply to partner..." else "Message Admin live...",
                                fontSize = 12.sp
                            )
                        },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("partnership_live_chat_input")
                    )
                    Button(
                        onClick = {
                            val clean = chatDraft.trim()
                            if (clean.isBlank()) {
                                Toast.makeText(context, "Type a message first.", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            onSendChatMessage(
                                activeThreadKey,
                                activePartner?.id ?: scopedPartnerId,
                                effectiveCustId,
                                effectiveCustPhone,
                                clean
                            )
                            chatDraft = ""
                            Toast.makeText(context, "Message sent & saved to partnership history!", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("partnership_live_chat_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send live chat message",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // ============================================================
        // 2. SAVED PARTNERSHIP HISTORY & TIMESTAMPED ACTIVITY TIMELINE
        // ============================================================
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.5.dp, AccentGold.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("partnership_history_panel")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "Partnership history",
                            tint = AccentGold,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "SAVED PARTNERSHIP HISTORY (${visibleEntries.size})",
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp,
                                color = AccentGold
                            )
                            Text(
                                text = "Interest forms, admin responses, MOU forms, uploaded products & all activities with exact year, date, time & minutes",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Admin optional partner selector
                if (allowGlobalPartnerFilter && partners.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedPartnerFilterId == "ALL",
                            onClick = { selectedPartnerFilterId = "ALL" },
                            label = { Text("All Partners (${partners.size})", fontSize = 10.5.sp, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentGold,
                                selectedLabelColor = Color.Black
                            )
                        )
                        partners.forEach { p ->
                            FilterChip(
                                selected = selectedPartnerFilterId == p.id,
                                onClick = { selectedPartnerFilterId = p.id },
                                label = { Text("${p.businessName} (${p.id})", fontSize = 10.5.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyberCyan,
                                    selectedLabelColor = Color.Black
                                )
                            )
                        }
                    }
                }

                // Summary Counts Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val interestCount = allEntries.count { it.category == PartnershipActivityCategory.INTEREST }
                    val mouCount = allEntries.count { it.category == PartnershipActivityCategory.MOU }
                    val prodCount = allEntries.count { it.category == PartnershipActivityCategory.PRODUCTS }
                    val actCount = allEntries.count { it.category == PartnershipActivityCategory.ACTIVITIES }
                    val chatCount = allEntries.count { it.category == PartnershipActivityCategory.CHAT }
                    HistoryCountBadge("Interest/Replies", interestCount, AccentGold)
                    HistoryCountBadge("MOU Forms", mouCount, SuccessGreen)
                    HistoryCountBadge("Products", prodCount, CyberCyan)
                    HistoryCountBadge("Activities", actCount, MaterialTheme.colorScheme.primary)
                    HistoryCountBadge("Chat", chatCount, Color(0xFF9333EA))
                }

                // Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PartnershipActivityCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = {
                                Text(
                                    text = cat.label,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (selectedCategory == cat) FontWeight.Black else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentGold,
                                selectedLabelColor = Color.Black
                            ),
                            modifier = Modifier.testTag("partnership_history_filter_${cat.name}")
                        )
                    }
                }

                HorizontalDivider()

                if (visibleEntries.isEmpty()) {
                    Text(
                        text = "No saved partnership actions recorded in this category yet.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        visibleEntries.forEach { entry ->
                            val accent = when (entry.category) {
                                PartnershipActivityCategory.INTEREST -> AccentGold
                                PartnershipActivityCategory.MOU -> SuccessGreen
                                PartnershipActivityCategory.PRODUCTS -> CyberCyan
                                PartnershipActivityCategory.ACTIVITIES -> MaterialTheme.colorScheme.primary
                                PartnershipActivityCategory.CHAT -> Color(0xFF9333EA)
                                PartnershipActivityCategory.ALL -> AccentGold
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = accent.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("partnership_history_item_${entry.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = entry.title,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = accent.copy(alpha = 0.2f)
                                        ) {
                                            Text(
                                                text = entry.statusTag,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Black,
                                                color = accent,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = entry.partnerLabel,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = accent
                                    )
                                    Text(
                                        text = entry.detail,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        lineHeight = 15.sp
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(
                                                MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                                                RoundedCornerShape(6.dp)
                                            )
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Schedule,
                                            contentDescription = "Exact timestamp",
                                            tint = accent,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = entry.timestampParts.formattedLine,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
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
private fun HistoryCountBadge(label: String, count: Int, accent: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Text(
            text = "$label: $count",
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            color = accent,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
