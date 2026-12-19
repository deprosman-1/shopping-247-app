package com.example.util

import com.example.data.model.PartnerFolderTransaction
import com.example.data.model.PartnerOrganization
import com.example.data.model.PartnerProductSubmission
import com.example.data.model.PartnershipChatMessage
import com.example.data.model.PartnershipInterestRequest
import com.example.data.model.PartnershipInterestStatus
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class PartnershipActivityCategory(val label: String) {
    ALL("All"),
    INTEREST("Interest & Replies"),
    MOU("MOU Form"),
    PRODUCTS("Products"),
    ACTIVITIES("Activities"),
    CHAT("Live Chat")
}

data class PartnershipTimestampParts(
    val year: String,
    val date: String,
    val timeWithMinutesAndSeconds: String,
    val minuteOfHour: String,
    val formattedLine: String
)

data class PartnershipHistoryEntry(
    val id: String,
    val category: PartnershipActivityCategory,
    val timestamp: Long,
    val timestampParts: PartnershipTimestampParts,
    val partnerLabel: String,
    val title: String,
    val detail: String,
    val statusTag: String
)

object PartnershipHistoryBuilder {

    fun formatTimestamp(timestampMillis: Long): PartnershipTimestampParts {
        val safeMillis = if (timestampMillis > 0L) timestampMillis else System.currentTimeMillis()
        val cal = Calendar.getInstance().apply { timeInMillis = safeMillis }
        val yearFmt = SimpleDateFormat("yyyy", Locale.getDefault())
        val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        val timeFmt = SimpleDateFormat("hh:mm:ss a", Locale.getDefault())
        val dt = Date(safeMillis)
        val year = yearFmt.format(dt)
        val date = dateFmt.format(dt)
        val time = timeFmt.format(dt)
        val minuteVal = cal.get(Calendar.MINUTE).toString().padStart(2, '0')
        return PartnershipTimestampParts(
            year = year,
            date = date,
            timeWithMinutesAndSeconds = time,
            minuteOfHour = minuteVal,
            formattedLine = "Year: $year • Date: $date • Time: $time ($minuteVal min)"
        )
    }

    fun normalizePhoneTail(raw: String): String = raw.filter { it.isDigit() }.takeLast(10)

    fun resolveThreadKey(
        partner: PartnerOrganization? = null,
        interest: PartnershipInterestRequest? = null,
        customerId: String = "",
        customerPhone: String = "",
        customerName: String = ""
    ): String {
        if (partner != null && partner.id.isNotBlank()) return "partner:${partner.id}"
        if (interest != null && interest.id.isNotBlank()) return "interest:${interest.id}"
        val cleanPhone = normalizePhoneTail(customerPhone)
        if (cleanPhone.length >= 7) return "phone:$cleanPhone"
        if (customerId.isNotBlank()) return "cust:$customerId"
        val cleanName = customerName.trim().lowercase()
        if (cleanName.isNotBlank()) return "name:$cleanName"
        return "global"
    }

    fun matchesCustomerIdentity(
        targetCustomerId: String,
        targetPhone: String,
        targetName: String,
        itemCustomerId: String,
        itemPhone: String,
        itemName: String
    ): Boolean {
        val cleanTargetPhone = normalizePhoneTail(targetPhone)
        val cleanItemPhone = normalizePhoneTail(itemPhone)
        val idMatch = targetCustomerId.isNotBlank() && itemCustomerId.isNotBlank() && targetCustomerId == itemCustomerId
        val phoneMatch = cleanTargetPhone.length >= 7 && cleanItemPhone.length >= 7 && cleanTargetPhone == cleanItemPhone
        val nameMatch = targetName.trim().length >= 3 && itemName.trim().equals(targetName.trim(), ignoreCase = true)
        return idMatch || phoneMatch || (cleanTargetPhone.isBlank() && nameMatch)
    }

    fun buildEntries(
        interestRequests: List<PartnershipInterestRequest>,
        partners: List<PartnerOrganization>,
        submissions: List<PartnerProductSubmission>,
        transactions: List<PartnerFolderTransaction>,
        chatMessages: List<PartnershipChatMessage>,
        scopedPartnerIds: Set<String>? = null,
        scopedCustomerId: String = "",
        scopedCustomerPhone: String = "",
        scopedCustomerName: String = "",
        filterGlobal: Boolean = false
    ): List<PartnershipHistoryEntry> {
        val naira = NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply {
            maximumFractionDigits = 0
        }
        val useScope = !filterGlobal
        val hasCustomerScope = scopedCustomerId.isNotBlank() || scopedCustomerPhone.isNotBlank() || scopedCustomerName.isNotBlank()

        val filteredInterests = if (!useScope) interestRequests else interestRequests.filter { req ->
            if (!hasCustomerScope) false
            else matchesCustomerIdentity(
                scopedCustomerId, scopedCustomerPhone, scopedCustomerName,
                req.customerId, req.customerPhone, req.customerName
            )
        }

        val filteredPartners = if (!useScope) partners else partners.filter { org ->
            val idHit = scopedPartnerIds != null && org.id in scopedPartnerIds
            val custHit = hasCustomerScope && matchesCustomerIdentity(
                scopedCustomerId, scopedCustomerPhone, scopedCustomerName,
                org.customerId, org.ownerPhone, org.ownerName
            )
            idHit || custHit
        }
        val activePartnerIdSet = filteredPartners.map { it.id }.toSet()

        val filteredSubs = if (!useScope) submissions else submissions.filter { sub ->
            sub.partnerId in activePartnerIdSet || (scopedPartnerIds != null && sub.partnerId in scopedPartnerIds)
        }

        val filteredTxns = if (!useScope) transactions else transactions.filter { txn ->
            txn.partnerId in activePartnerIdSet || (scopedPartnerIds != null && txn.partnerId in scopedPartnerIds)
        }

        val filteredInterestIdSet = filteredInterests.map { it.id }.toSet()
        val filteredChats = if (!useScope) chatMessages else chatMessages.filter { msg ->
            (msg.partnerId.isNotBlank() && msg.partnerId in activePartnerIdSet) ||
                (msg.threadKey.startsWith("partner:") && msg.threadKey.removePrefix("partner:") in activePartnerIdSet) ||
                (msg.threadKey.startsWith("interest:") && msg.threadKey.removePrefix("interest:") in filteredInterestIdSet) ||
                (hasCustomerScope && matchesCustomerIdentity(
                    scopedCustomerId, scopedCustomerPhone, scopedCustomerName,
                    msg.customerId, msg.customerPhone, msg.senderName
                ))
        }

        val entries = mutableListOf<PartnershipHistoryEntry>()

        // 1. Interest forms sent & Admin responses
        filteredInterests.forEach { req ->
            val label = req.businessName.ifBlank { req.customerName.ifBlank { "Partner Applicant" } }
            entries.add(
                PartnershipHistoryEntry(
                    id = "int_sent_${req.id}",
                    category = PartnershipActivityCategory.INTEREST,
                    timestamp = req.createdAt,
                    timestampParts = formatTimestamp(req.createdAt),
                    partnerLabel = label,
                    title = "Partnership Interest Form Sent",
                    detail = "Ref: ${req.id} • Applicant: ${req.customerName} (${req.customerPhone})\n" +
                        "Office: ${req.officeAddress}\n" +
                        "Categories: ${req.productCategories.joinToString().ifBlank { "N/A" }}" +
                        (if (req.note.isNotBlank()) "\nNote: ${req.note}" else ""),
                    statusTag = "SENT"
                )
            )
            if (req.status != PartnershipInterestStatus.PENDING || req.adminReply.isNotBlank()) {
                val replyTs = if (req.updatedAt > 0L) req.updatedAt else req.createdAt
                entries.add(
                    PartnershipHistoryEntry(
                        id = "int_reply_${req.id}",
                        category = PartnershipActivityCategory.INTEREST,
                        timestamp = replyTs,
                        timestampParts = formatTimestamp(replyTs),
                        partnerLabel = label,
                        title = "Admin Response to Interest Form",
                        detail = "Ref: ${req.id} • Decision: ${req.status.label}\n" +
                            "Admin Reply: ${req.adminReply.ifBlank { "Status updated by Admin." }}",
                        statusTag = req.status.name
                    )
                )
            }
        }

        // 2. Filled Partnership MOU Forms & Admin counter-signatures
        filteredPartners.forEach { org ->
            entries.add(
                PartnershipHistoryEntry(
                    id = "mou_filled_${org.id}",
                    category = PartnershipActivityCategory.MOU,
                    timestamp = org.createdAt,
                    timestampParts = formatTimestamp(org.createdAt),
                    partnerLabel = "${org.businessName} (${org.id})",
                    title = "Partnership MOU Form Filled & Submitted",
                    detail = "Owner: ${org.ownerName} (${org.ownerPhone}) • Category: ${org.primaryCategory}\n" +
                        "Duration: ${org.hostingDuration} • Qty: ${org.agreedQuantityPerPeriod} ${org.periodUnit.label}\n" +
                        "Monthly Hosting: ${naira.format(org.monthlyHostingPayment)} • Commission: ${org.stipulatedCommissionPercent}%" +
                        (if (org.partnerSignatureName.isNotBlank()) "\nSigned by: ${org.partnerSignatureName}" else "") +
                        (if (org.nextOfKinName.isNotBlank()) "\nNext of Kin: ${org.nextOfKinName} (${org.nextOfKinPhone})" else ""),
                    statusTag = org.status.name
                )
            )
            if (org.adminSignedAt > 0L) {
                entries.add(
                    PartnershipHistoryEntry(
                        id = "mou_signed_${org.id}",
                        category = PartnershipActivityCategory.MOU,
                        timestamp = org.adminSignedAt,
                        timestampParts = formatTimestamp(org.adminSignedAt),
                        partnerLabel = "${org.businessName} (${org.id})",
                        title = "Admin Counter-Signed & Finalized MOU",
                        detail = "Counter-Signatory: ${org.adminCounterSignatureName.ifBlank { "Shoppapp Admin" }}\n" +
                            "Status: ${org.status.label} • Agreement Date: ${org.agreementDate}",
                        statusTag = "FINALIZED"
                    )
                )
            }
        }

        // 3. Products uploaded to Admin, verified & published to Supabase cloud
        filteredSubs.forEach { sub ->
            entries.add(
                PartnershipHistoryEntry(
                    id = "sub_upload_${sub.id}",
                    category = PartnershipActivityCategory.PRODUCTS,
                    timestamp = sub.submittedAt,
                    timestampParts = formatTimestamp(sub.submittedAt),
                    partnerLabel = "${sub.partnerName} (${sub.partnerId})",
                    title = "Product Uploaded to Admin: ${sub.productName}",
                    detail = "SKU: ${sub.partnerProductId} • Batch: ${sub.batchNumber.ifBlank { "N/A" }} • Category: ${sub.category}\n" +
                        "Qty: ${sub.quantity} • Price: ${naira.format(sub.sellingPrice)} • Commission: ${sub.commissionPercent}%\n" +
                        "Current Status: ${sub.status.label}" +
                        (if (sub.adminNote.isNotBlank()) "\nAdmin Note: ${sub.adminNote}" else ""),
                    statusTag = "UPLOADED"
                )
            )
            if (sub.verifiedAt > 0L) {
                entries.add(
                    PartnershipHistoryEntry(
                        id = "sub_verified_${sub.id}",
                        category = PartnershipActivityCategory.PRODUCTS,
                        timestamp = sub.verifiedAt,
                        timestampParts = formatTimestamp(sub.verifiedAt),
                        partnerLabel = "${sub.partnerName} (${sub.partnerId})",
                        title = "Product Verified by Admin: ${sub.productName}",
                        detail = "Submission ${sub.id} • SKU: ${sub.partnerProductId} • Qty: ${sub.quantity}",
                        statusTag = "VERIFIED"
                    )
                )
            }
            if (sub.uploadedToCloudAt > 0L) {
                entries.add(
                    PartnershipHistoryEntry(
                        id = "sub_cloud_${sub.id}",
                        category = PartnershipActivityCategory.PRODUCTS,
                        timestamp = sub.uploadedToCloudAt,
                        timestampParts = formatTimestamp(sub.uploadedToCloudAt),
                        partnerLabel = "${sub.partnerName} (${sub.partnerId})",
                        title = "Product Published Live on Cloud: ${sub.productName}",
                        detail = "Published ID: ${sub.publishedProductId.ifBlank { sub.id }} • Live in Shoppapp Catalog",
                        statusTag = "LIVE"
                    )
                )
            }
        }

        // 4. All partnership ledger transactions & activities
        filteredTxns.forEach { txn ->
            val moneyParts = buildList {
                if (txn.grossAmount > 0.0) add("Gross: ${naira.format(txn.grossAmount)}")
                if (txn.commissionProfitAmount > 0.0) add("Admin Share: ${naira.format(txn.commissionProfitAmount)}")
                if (txn.partnerNetAmount > 0.0) add("Partner Net: ${naira.format(txn.partnerNetAmount)}")
            }.joinToString(" • ")
            entries.add(
                PartnershipHistoryEntry(
                    id = "txn_${txn.id}",
                    category = PartnershipActivityCategory.ACTIVITIES,
                    timestamp = txn.timestamp,
                    timestampParts = formatTimestamp(txn.timestamp),
                    partnerLabel = "${txn.partnerName} (${txn.partnerId})",
                    title = txn.type.label,
                    detail = buildString {
                        if (txn.productName.isNotBlank()) append("Product: ${txn.productName} (Qty: ${txn.quantity})\n")
                        if (txn.orderId.isNotBlank()) append("Order: ${txn.orderId} • ")
                        if (moneyParts.isNotBlank()) append("$moneyParts\n")
                        if (txn.paymentReference.isNotBlank()) append("Ref: ${txn.paymentReference}\n")
                        if (txn.note.isNotBlank()) append(txn.note)
                    }.trim().ifBlank { "Recorded partnership activity (${txn.id})" },
                    statusTag = txn.type.name.take(12)
                )
            )
        }

        // 5. Live chat messages inside the partnership history
        filteredChats.forEach { msg ->
            entries.add(
                PartnershipHistoryEntry(
                    id = "chat_${msg.id}",
                    category = PartnershipActivityCategory.CHAT,
                    timestamp = msg.timestamp,
                    timestampParts = formatTimestamp(msg.timestamp),
                    partnerLabel = "${msg.senderName.ifBlank { msg.senderRole }} (${msg.senderRole})",
                    title = if (msg.senderRole.equals("ADMIN", ignoreCase = true)) {
                        "Admin Live Chat Message"
                    } else {
                        "Partner Live Chat Message"
                    },
                    detail = msg.text,
                    statusTag = msg.senderRole.uppercase()
                )
            )
        }

        return entries.sortedByDescending { it.timestamp }
    }
}
