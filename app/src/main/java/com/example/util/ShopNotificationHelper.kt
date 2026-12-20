package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.OrderStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class CustomerNotificationItem(
    val id: String = UUID.randomUUID().toString().take(12),
    val dedupKey: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "GENERAL",
    val referenceId: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val isRead: Boolean = false
)

object ShopNotificationHelper {
    private const val CHANNEL_ORDERS = "orders_channel"
    private const val CHANNEL_PROMOS = "promos_channel"
    private const val PREFS_NAME = "depros_admin_settings"
    private const val KEY_CUSTOMER_NOTIFICATIONS = "customer_inbox_notifications_json"
    private const val KEY_FAIL_NOTIF_PREFIX = "pay_fail_last_notif_ms_"
    private const val FAILED_PAYMENT_NOTIF_COOLDOWN_MS = 30L * 60L * 1000L
    private const val MAX_STORED_NOTIFICATIONS = 150
    private val lock = Any()

    internal fun shouldThrottleFailedPaymentNotification(
        context: Context,
        orderId: String,
        isNetworkDelay: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val cleanId = orderId.trim()
        if (cleanId.isBlank()) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastAny = prefs.getLong("${KEY_FAIL_NOTIF_PREFIX}$cleanId", 0L)
        val lastVariant = prefs.getLong("${KEY_FAIL_NOTIF_PREFIX}${cleanId}_${isNetworkDelay}", 0L)
        val lastSent = maxOf(lastAny, lastVariant)
        return lastSent > 0L && (nowMs - lastSent) < FAILED_PAYMENT_NOTIF_COOLDOWN_MS
    }

    internal fun markFailedPaymentNotificationSent(
        context: Context,
        orderId: String,
        isNetworkDelay: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val cleanId = orderId.trim()
        if (cleanId.isBlank()) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong("${KEY_FAIL_NOTIF_PREFIX}$cleanId", nowMs)
            .putLong("${KEY_FAIL_NOTIF_PREFIX}${cleanId}_${isNetworkDelay}", nowMs)
            .apply()
    }

    fun clearFailedPaymentCooldown(context: Context, orderId: String) {
        val cleanId = orderId.trim()
        if (cleanId.isBlank()) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove("${KEY_FAIL_NOTIF_PREFIX}$cleanId")
            .remove("${KEY_FAIL_NOTIF_PREFIX}${cleanId}_true")
            .remove("${KEY_FAIL_NOTIF_PREFIX}${cleanId}_false")
            .apply()
        runCatching {
            NotificationManagerCompat.from(context).cancel(("pay_fail_$cleanId").hashCode())
        }
    }

    private val _customerNotifications = MutableStateFlow<List<CustomerNotificationItem>>(emptyList())
    val customerNotifications: StateFlow<List<CustomerNotificationItem>> = _customerNotifications.asStateFlow()

    private val _unreadCustomerNotificationCount = MutableStateFlow(0)
    val unreadCustomerNotificationCount: StateFlow<Int> = _unreadCustomerNotificationCount.asStateFlow()

    private fun readNotificationsFromPrefs(context: Context): List<CustomerNotificationItem> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_CUSTOMER_NOTIFICATIONS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val title = obj.optString("title", "").trim()
                if (title.isBlank()) return@mapNotNull null
                CustomerNotificationItem(
                    id = obj.optString("id", UUID.randomUUID().toString().take(12)),
                    dedupKey = obj.optString("dedupKey", ""),
                    title = title,
                    body = obj.optString("body", ""),
                    category = obj.optString("category", "GENERAL"),
                    referenceId = obj.optString("referenceId", ""),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    isRead = obj.optBoolean("isRead", false)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeNotificationsToPrefs(context: Context, list: List<CustomerNotificationItem>) {
        val trimmed = list.take(MAX_STORED_NOTIFICATIONS)
        val arr = JSONArray()
        trimmed.forEach { n ->
            arr.put(
                JSONObject().apply {
                    put("id", n.id)
                    put("dedupKey", n.dedupKey)
                    put("title", n.title)
                    put("body", n.body)
                    put("category", n.category)
                    put("referenceId", n.referenceId)
                    put("createdAt", n.createdAt)
                    put("isRead", n.isRead)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CUSTOMER_NOTIFICATIONS, arr.toString())
            .apply()
        _customerNotifications.value = trimmed
        _unreadCustomerNotificationCount.value = trimmed.count { !it.isRead }
    }

    fun refreshCustomerNotifications(context: Context) {
        synchronized(lock) {
            val current = readNotificationsFromPrefs(context)
            _customerNotifications.value = current
            _unreadCustomerNotificationCount.value = current.count { !it.isRead }
        }
    }

    fun recordCustomerNotification(
        context: Context,
        dedupKey: String,
        title: String,
        body: String,
        category: String = "GENERAL",
        referenceId: String = ""
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return
        synchronized(lock) {
            val existing = readNotificationsFromPrefs(context)
            val cleanKey = dedupKey.trim()
            if (cleanKey.isNotBlank() && existing.any { it.dedupKey == cleanKey }) {
                _customerNotifications.value = existing
                _unreadCustomerNotificationCount.value = existing.count { !it.isRead }
                return
            }
            val item = CustomerNotificationItem(
                id = UUID.randomUUID().toString().take(12),
                dedupKey = cleanKey,
                title = cleanTitle,
                body = body.trim(),
                category = category,
                referenceId = referenceId.trim(),
                createdAt = System.currentTimeMillis(),
                isRead = false
            )
            writeNotificationsToPrefs(context, listOf(item) + existing)
        }
    }

    fun markAllCustomerNotificationsRead(context: Context) {
        synchronized(lock) {
            val existing = readNotificationsFromPrefs(context)
            if (existing.none { !it.isRead }) {
                _customerNotifications.value = existing
                _unreadCustomerNotificationCount.value = 0
                return
            }
            val updated = existing.map { it.copy(isRead = true) }
            writeNotificationsToPrefs(context, updated)
        }
    }

    fun markCustomerNotificationRead(context: Context, notificationId: String) {
        synchronized(lock) {
            val existing = readNotificationsFromPrefs(context)
            val updated = existing.map {
                if (it.id == notificationId) it.copy(isRead = true) else it
            }
            writeNotificationsToPrefs(context, updated)
        }
    }

    fun clearCustomerNotifications(context: Context) {
        synchronized(lock) {
            writeNotificationsToPrefs(context, emptyList())
        }
    }

    fun hasReceiptOverrideForOrder(context: Context, orderId: String): Boolean {
        val cleanOrderId = orderId.trim()
        if (cleanOrderId.isBlank()) return false
        return synchronized(lock) {
            readNotificationsFromPrefs(context).any {
                it.dedupKey == "order_receipt_override_$cleanOrderId"
            }
        }
    }

    fun overrideOrderReceiptInInbox(
        context: Context,
        orderId: String,
        title: String,
        body: String,
        category: String = "ORDER"
    ) {
        val cleanOrderId = orderId.trim()
        val cleanTitle = title.trim()
        if (cleanOrderId.isBlank() || cleanTitle.isBlank()) return
        synchronized(lock) {
            val existing = readNotificationsFromPrefs(context)
            val filtered = existing.filterNot { item ->
                item.dedupKey == "order_receipt_override_$cleanOrderId" ||
                    item.dedupKey.startsWith("order_receipt_override_${cleanOrderId}_") ||
                    item.dedupKey.startsWith("order_submit_full_${cleanOrderId}_") ||
                    item.dedupKey.startsWith("pod_order_confirmed_${cleanOrderId}_") ||
                    item.dedupKey == "pay_ok_$cleanOrderId" ||
                    item.dedupKey.startsWith("order_${cleanOrderId}_") ||
                    item.dedupKey.startsWith("ord_mod_${cleanOrderId}_") ||
                    (item.referenceId == cleanOrderId && (
                        item.title.startsWith("Order Submitted: $cleanOrderId") ||
                            item.title.startsWith("ORDER SUBMISSION RECEIVED AND CONFIRMED: $cleanOrderId") ||
                            item.title.startsWith("Order & Payment Confirmed: $cleanOrderId") ||
                            item.title.startsWith("ORDER AND PAYMENT CONFIRMED: $cleanOrderId") ||
                            item.title.startsWith("ORDER & PAYMENT CONFIRMED ($cleanOrderId)") ||
                            item.title.startsWith("Order Confirmed ($cleanOrderId)") ||
                            item.title.startsWith("Updated Order Receipt: $cleanOrderId") ||
                            item.title.startsWith("Cancelled Order Receipt: $cleanOrderId")
                        ))
            }
            val updatedItem = CustomerNotificationItem(
                id = UUID.randomUUID().toString().take(12),
                dedupKey = "order_receipt_override_$cleanOrderId",
                title = cleanTitle,
                body = body.trim(),
                category = category,
                referenceId = cleanOrderId,
                createdAt = System.currentTimeMillis(),
                isRead = false
            )
            writeNotificationsToPrefs(context, listOf(updatedItem) + filtered)
        }
    }

    fun deliverSupabasePushNotification(
        context: Context,
        id: String = "",
        dedupKey: String = "",
        title: String,
        body: String,
        category: String = "GENERAL",
        referenceId: String = ""
    ) {
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        if (cleanTitle.isBlank()) return
        val resolvedDedup = dedupKey.ifBlank {
            id.ifBlank { "sb_${category}_${cleanTitle.hashCode()}_${cleanBody.hashCode()}" }
        }
        val isReceiptOverride = resolvedDedup.startsWith("order_receipt_override_") && referenceId.isNotBlank()
        if (isReceiptOverride) {
            overrideOrderReceiptInInbox(
                context = context,
                orderId = referenceId,
                title = cleanTitle,
                body = cleanBody,
                category = category
            )
            if (hasNotificationPermission(context)) {
                ensureChannels(context)
                val nm = NotificationManagerCompat.from(context)
                nm.cancel(("pay_ok_$referenceId").hashCode())
                nm.cancel(("pod_conf_$referenceId").hashCode())
                nm.cancel(referenceId.hashCode())
                postNotification(
                    context = context,
                    channelId = CHANNEL_ORDERS,
                    notificationId = ("order_submit_$referenceId").hashCode(),
                    title = cleanTitle,
                    body = cleanBody,
                    priority = NotificationCompat.PRIORITY_HIGH,
                    onlyAlertOnce = false
                )
            }
            return
        }
        val alreadyExists = synchronized(lock) {
            readNotificationsFromPrefs(context).any { it.dedupKey == resolvedDedup }
        }
        recordCustomerNotification(
            context = context,
            dedupKey = resolvedDedup,
            title = cleanTitle,
            body = cleanBody,
            category = category,
            referenceId = referenceId
        )
        if (!alreadyExists && hasNotificationPermission(context)) {
            ensureChannels(context)
            val channel = if (category == "PROMO" || category == "NEW_PRODUCT" || category == "RESTOCK") {
                CHANNEL_PROMOS
            } else {
                CHANNEL_ORDERS
            }
            postNotification(
                context = context,
                channelId = channel,
                notificationId = resolvedDedup.hashCode(),
                title = cleanTitle,
                body = cleanBody
            )
        }
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ORDERS) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ORDERS,
                        "Order & Payment Updates",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "Alerts when payment is confirmed, dispatched, or delivered."
                    }
                )
            }
            if (nm.getNotificationChannel(CHANNEL_PROMOS) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_PROMOS,
                        "Deals & Promo Alerts",
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description = "Flash promo discounts and custom pre-order quotes."
                    }
                )
            }
        }
    }

    private fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun launchAppPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun notifyOrderStatusChange(
        context: Context,
        orderId: String,
        newStatus: OrderStatus,
        note: String = ""
    ) {
        if ((newStatus == OrderStatus.CANCELLED || newStatus == OrderStatus.PENDING_VERIFICATION ||
                newStatus == OrderStatus.CONFIRMED || newStatus == OrderStatus.VERIFIED) &&
            hasReceiptOverrideForOrder(context, orderId)
        ) {
            return
        }
        val looksLikePaystackFailOrDelay = newStatus == OrderStatus.PENDING_VERIFICATION && (
            note.contains("failed", ignoreCase = true) ||
                note.contains("declined", ignoreCase = true) ||
                note.contains("abandoned", ignoreCase = true) ||
                note.contains("network delay", ignoreCase = true) ||
                note.contains("paystack", ignoreCase = true)
            )
        if (looksLikePaystackFailOrDelay) {
            val nowMs = System.currentTimeMillis()
            if (shouldThrottleFailedPaymentNotification(context, orderId, isNetworkDelay = false, nowMs = nowMs)) {
                return
            }
            markFailedPaymentNotificationSent(context, orderId, isNetworkDelay = false, nowMs = nowMs)
        }
        val (title, body) = when (newStatus) {
            OrderStatus.CONFIRMED, OrderStatus.VERIFIED ->
                "Payment Confirmed ($orderId)" to (note.ifBlank { "Your payment was confirmed and your order is now processing." })
            OrderStatus.OUT_FOR_DELIVERY ->
                "Out for Delivery ($orderId)" to (note.ifBlank { "Your Shoppapp order has been dispatched and is on the way!" })
            OrderStatus.DELIVERED ->
                "Delivered ($orderId)" to (note.ifBlank { "Your order has arrived. Enjoy your items and leave a review!" })
            OrderStatus.CANCELLED ->
                "Order Update ($orderId)" to (note.ifBlank { "Your order status changed to Cancelled." })
            OrderStatus.PENDING_VERIFICATION ->
                "Receipt Submitted ($orderId)" to (note.ifBlank { "Payment receipt submitted and awaiting verification." })
        }
        recordCustomerNotification(
            context = context,
            dedupKey = "order_${orderId}_${newStatus.name}",
            title = title,
            body = body,
            category = "ORDER",
            referenceId = orderId
        )
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        postNotification(
            context = context,
            channelId = CHANNEL_ORDERS,
            notificationId = orderId.hashCode(),
            title = title,
            body = body,
            priority = if (newStatus == OrderStatus.PENDING_VERIFICATION) NotificationCompat.PRIORITY_DEFAULT else NotificationCompat.PRIORITY_HIGH,
            onlyAlertOnce = newStatus == OrderStatus.PENDING_VERIFICATION
        )
    }

    fun formatBatchLabel(batchNumber: Int, totalBatches: Int): String {
        val safeNum = batchNumber.coerceAtLeast(1)
        val safeTotal = totalBatches.coerceAtLeast(safeNum)
        val batchLetter = if (safeNum in 1..26) ('A' + (safeNum - 1)).toString() else safeNum.toString()
        return "Batch $batchLetter ($safeNum of $safeTotal)"
    }

    fun extractDeliveryConditionFromAddress(rawDeliveryAddress: String): String {
        val start = rawDeliveryAddress.indexOf("[Delivery:")
        if (start < 0) return ""
        val afterPrefix = rawDeliveryAddress.substring(start + "[Delivery:".length)
        val end = afterPrefix.indexOf(']')
        return (if (end >= 0) afterPrefix.substring(0, end) else afterPrefix).trim()
    }

    fun extractCleanStreetAddress(rawDeliveryAddress: String): String {
        val start = rawDeliveryAddress.indexOf("[Delivery:")
        return if (start >= 0) rawDeliveryAddress.substring(0, start).trim() else rawDeliveryAddress.trim()
    }

    fun formatLagosDateTime(epochMillis: Long): String {
        if (epochMillis <= 0L) return "Pending Arrival"
        return try {
            val fmt = java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.US).apply {
                timeZone = java.util.TimeZone.getTimeZone("Africa/Lagos")
            }
            "${fmt.format(java.util.Date(epochMillis))} WAT"
        } catch (_: Exception) {
            "Pending Arrival"
        }
    }

    fun formatPaymentProcessLabel(
        paymentProcessCode: String,
        virtualAccountNumber: String = "",
        virtualBankName: String = "",
        virtualAccountName: String = "",
        isPickupStation: Boolean = false
    ): String {
        val acctSuffix = if (virtualAccountNumber.isNotBlank()) {
            val bankPart = if (virtualBankName.isNotBlank()) " ($virtualBankName)" else ""
            val namePart = if (virtualAccountName.isNotBlank()) " • $virtualAccountName" else ""
            " — Acct: $virtualAccountNumber$bankPart$namePart"
        } else ""
        return when (paymentProcessCode.trim().uppercase(java.util.Locale.US)) {
            "ONLINE_ONE_TIME_ACCOUNT" ->
                "One-Time Bank Transfer (Paystack 1-Time Account)$acctSuffix"
            "PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT" ->
                if (isPickupStation) {
                    "Generate Pickup Station 1-Time Bank Transfer Account (Pay before Inspection, Zero Cash)$acctSuffix"
                } else {
                    "Generate Doorstep 1-Time Account (Pay digitally on arrival before inspection, Zero Cash)$acctSuffix"
                }
            "PAY_ON_ARRIVAL_QR_LINK" ->
                "Doorstep QR / SMS Link (Scan rider QR or tap SMS Paystack link on arrival, Zero Cash)"
            "ONLINE_CARD_USSD", "SAVED_CARD" ->
                "Paystack Card / Bank / USSD (Escrow Protected)"
            "WALLET" ->
                "Shoppapp In-App Wallet (Escrow Locked)"
            else ->
                if (isPickupStation) {
                    "One-Time Bank Transfer at Pickup Station (Pay before Inspection, Zero Cash)$acctSuffix"
                } else {
                    paymentProcessCode.ifBlank { "One-Time Bank Transfer / Paystack Escrow" } + acctSuffix
                }
        }
    }

    fun buildComprehensiveOrderSubmissionMessage(
        orderId: String,
        customerName: String,
        customerPhone: String,
        itemsSummary: String,
        amountText: String,
        deliveryAddress: String,
        deliveryCondition: String,
        isPickupStation: Boolean,
        batchOrderId: String = "",
        batchNumber: Int = 1,
        totalBatches: Int = 1,
        stationName: String = "",
        stationState: String = "",
        stationAddress: String = "",
        arrivedAtMillis: Long = 0L,
        countdownWindowText: String = "",
        paymentProcessLabel: String = "",
        isConfirmedPaid: Boolean = false,
        statusHeaderOverride: String = "",
        changeAuditSummary: String = "",
        refundNote: String = ""
    ): Pair<String, String> {
        val statusPrefix = statusHeaderOverride.ifBlank {
            if (isConfirmedPaid) "ORDER AND PAYMENT CONFIRMED" else "ORDER SUBMISSION RECEIVED AND CONFIRMED"
        }
        val title = "$statusPrefix: $orderId"
        val cleanStreet = extractCleanStreetAddress(deliveryAddress)
        val resolvedCondition = deliveryCondition.ifBlank { extractDeliveryConditionFromAddress(deliveryAddress) }
        val destinationLine = if (isPickupStation) {
            val stLabel = listOf(stationName, stationState.takeIf { it.isNotBlank() }?.let { "($it)" })
                .filterNotNull()
                .filter { it.isNotBlank() }
                .joinToString(" ")
            val stAddr = stationAddress.ifBlank { cleanStreet }
            "Pickup Station: $stLabel${if (stAddr.isNotBlank()) " — $stAddr" else ""}"
        } else {
            "Doorstep Delivery Address: ${cleanStreet.ifBlank { deliveryAddress }}"
        }
        val batchText = buildString {
            append(formatBatchLabel(batchNumber, totalBatches))
            if (batchOrderId.isNotBlank()) append(" • Package ID: $batchOrderId")
        }
        val arrivalText = if (arrivedAtMillis > 0L) {
            formatLagosDateTime(arrivedAtMillis)
        } else if (isPickupStation) {
            "Pending Arrival at Pickup Station (ETA per selected delivery condition)"
        } else {
            "Pending Dispatch (ETA per selected delivery condition)"
        }
        val resolvedCountdown = countdownWindowText.ifBlank {
            if (isPickupStation) {
                "5 working days free pickup window (+3-day extended grace with holding fee) starts upon arrival at station."
            } else {
                "1-Hour Inspection Escrow begins after digital settlement & 4-digit OTP handover."
            }
        }
        val parts = buildList {
            if (changeAuditSummary.isNotBlank()) add("Receipt Update: $changeAuditSummary")
            if (refundNote.isNotBlank()) add("Refund Status: $refundNote")
            add("Customer: ${customerName.ifBlank { "Customer" }}${if (customerPhone.isNotBlank()) " ($customerPhone)" else ""}")
            add("Order: $orderId • Total: $amountText")
            if (itemsSummary.isNotBlank()) add("Ordered Items: $itemsSummary")
            add(destinationLine)
            if (resolvedCondition.isNotBlank()) add("Delivery Condition: $resolvedCondition")
            add("Order Batch: $batchText")
            add("Date of Arrival: $arrivalText")
            add("Countdown Pickup Timeline: $resolvedCountdown")
            if (paymentProcessLabel.isNotBlank()) add("Payment Process: $paymentProcessLabel")
            add("Escrow Protection: Pay before inspection • 1-Hour Inspection Escrow active after verification.")
        }
        return title to parts.joinToString("\n")
    }

    fun notifyComprehensiveOrderSubmitted(
        context: Context,
        orderId: String,
        customerName: String,
        customerPhone: String,
        itemsSummary: String,
        amountText: String,
        deliveryAddress: String,
        deliveryCondition: String,
        isPickupStation: Boolean,
        batchOrderId: String = "",
        batchNumber: Int = 1,
        totalBatches: Int = 1,
        stationName: String = "",
        stationState: String = "",
        stationAddress: String = "",
        arrivedAtMillis: Long = 0L,
        countdownWindowText: String = "",
        paymentProcessLabel: String = "",
        isConfirmedPaid: Boolean = false
    ): Pair<String, String> {
        val (title, body) = buildComprehensiveOrderSubmissionMessage(
            orderId = orderId,
            customerName = customerName,
            customerPhone = customerPhone,
            itemsSummary = itemsSummary,
            amountText = amountText,
            deliveryAddress = deliveryAddress,
            deliveryCondition = deliveryCondition,
            isPickupStation = isPickupStation,
            batchOrderId = batchOrderId,
            batchNumber = batchNumber,
            totalBatches = totalBatches,
            stationName = stationName,
            stationState = stationState,
            stationAddress = stationAddress,
            arrivedAtMillis = arrivedAtMillis,
            countdownWindowText = countdownWindowText,
            paymentProcessLabel = paymentProcessLabel,
            isConfirmedPaid = isConfirmedPaid
        )
        recordCustomerNotification(
            context = context,
            dedupKey = "order_submit_full_${orderId}_${paymentProcessLabel.hashCode()}_${isConfirmedPaid}",
            title = title,
            body = body,
            category = "ORDER",
            referenceId = orderId
        )
        if (hasNotificationPermission(context)) {
            ensureChannels(context)
            postNotification(
                context = context,
                channelId = CHANNEL_ORDERS,
                notificationId = ("order_submit_$orderId").hashCode(),
                title = title,
                body = body,
                priority = NotificationCompat.PRIORITY_HIGH,
                onlyAlertOnce = false
            )
        }
        return title to body
    }

    fun notifyUpdatedOrderReceiptOverride(
        context: Context,
        orderId: String,
        customerName: String,
        customerPhone: String,
        itemsSummary: String,
        amountText: String,
        deliveryAddress: String,
        deliveryCondition: String,
        isPickupStation: Boolean,
        batchOrderId: String = "",
        batchNumber: Int = 1,
        totalBatches: Int = 1,
        stationName: String = "",
        stationState: String = "",
        stationAddress: String = "",
        arrivedAtMillis: Long = 0L,
        countdownWindowText: String = "",
        paymentProcessLabel: String = "",
        isConfirmedPaid: Boolean = false,
        isCancelled: Boolean = false,
        isSubstituted: Boolean = false,
        changeAuditSummary: String = "",
        refundNote: String = ""
    ): Pair<String, String> {
        val header = when {
            isCancelled -> "Cancelled Order Receipt"
            isSubstituted && !isConfirmedPaid && isPickupStation ->
                "UPDATED ORDER SUBSTITUTED SUBMISSION RECEIVED, AWAITING PICKUP PAYMENT"
            isSubstituted && !isConfirmedPaid ->
                "UPDATED ORDER SUBSTITUTED SUBMISSION RECEIVED, AWAITING DOORSTEP PAYMENT"
            else -> "Updated Order Receipt"
        }
        val (title, body) = buildComprehensiveOrderSubmissionMessage(
            orderId = orderId,
            customerName = customerName,
            customerPhone = customerPhone,
            itemsSummary = itemsSummary,
            amountText = amountText,
            deliveryAddress = deliveryAddress,
            deliveryCondition = deliveryCondition,
            isPickupStation = isPickupStation,
            batchOrderId = batchOrderId,
            batchNumber = batchNumber,
            totalBatches = totalBatches,
            stationName = stationName,
            stationState = stationState,
            stationAddress = stationAddress,
            arrivedAtMillis = arrivedAtMillis,
            countdownWindowText = countdownWindowText,
            paymentProcessLabel = paymentProcessLabel,
            isConfirmedPaid = isConfirmedPaid,
            statusHeaderOverride = header,
            changeAuditSummary = changeAuditSummary,
            refundNote = refundNote
        )
        overrideOrderReceiptInInbox(
            context = context,
            orderId = orderId,
            title = title,
            body = body,
            category = "ORDER"
        )
        if (hasNotificationPermission(context)) {
            ensureChannels(context)
            val nm = NotificationManagerCompat.from(context)
            nm.cancel(("pay_ok_$orderId").hashCode())
            nm.cancel(("pod_conf_$orderId").hashCode())
            nm.cancel(orderId.hashCode())
            postNotification(
                context = context,
                channelId = CHANNEL_ORDERS,
                notificationId = ("order_submit_$orderId").hashCode(),
                title = title,
                body = body,
                priority = NotificationCompat.PRIORITY_HIGH,
                onlyAlertOnce = false
            )
        }
        return title to body
    }

    fun buildPickupStationMilestoneMessage(
        batchOrderId: String,
        stageLabel: String,
        stationName: String,
        stationState: String,
        paystackOneTimeAccount: String = "",
        paystackBankName: String = "",
        amountText: String = "",
        isReadyForPickup: Boolean = false,
        customerName: String = "",
        customerPhone: String = "",
        itemsSummary: String = "",
        batchNumber: Int = 1,
        totalBatches: Int = 1,
        stationAddress: String = "",
        deliveryCondition: String = "",
        arrivedAtMillis: Long = 0L,
        countdownWindowText: String = "",
        paymentProcessLabel: String = "",
        paystackAccountName: String = "",
        doorstepQrOrLinkNote: String = ""
    ): Pair<String, String> {
        val cleanStation = if (stationState.isNotBlank()) "$stationName ($stationState)" else stationName
        val isArrivalStage = isReadyForPickup ||
            stageLabel.contains("Arrived Shoppapp Pickup Station", ignoreCase = true) ||
            stageLabel.contains("Ready for Pickup", ignoreCase = true)
        val batchLabel = formatBatchLabel(batchNumber, totalBatches)
        val title = when {
            isReadyForPickup -> "Ready for Pickup: $batchOrderId ($batchLabel)"
            isArrivalStage -> "Arrived at Pickup Station: $batchOrderId ($batchLabel)"
            else -> "$stageLabel • $batchOrderId ($batchLabel)"
        }
        val resolvedPaymentProcess = paymentProcessLabel.ifBlank {
            if (paystackOneTimeAccount.isNotBlank()) {
                val acctNamePart = if (paystackAccountName.isNotBlank()) " • $paystackAccountName" else ""
                "One-Time Bank Transfer — Paystack Acct: $paystackOneTimeAccount ($paystackBankName)$acctNamePart"
            } else {
                "One-Time Bank Transfer (Generate 1-Time Account at Pickup Station) • Pay before Inspection, Zero Cash"
            }
        }
        val resolvedArrival = if (arrivedAtMillis > 0L) {
            formatLagosDateTime(arrivedAtMillis)
        } else if (isArrivalStage) {
            formatLagosDateTime(System.currentTimeMillis())
        } else {
            "Pending Arrival at Pickup Station"
        }
        val resolvedCountdown = countdownWindowText.ifBlank {
            if (isArrivalStage) {
                "5 working days free pickup window starts today (+3-day extended grace with holding fee before auto-cancellation)."
            } else {
                "5 working days free pickup window (+3-day grace with holding fee) starts upon arrival at station."
            }
        }
        val lines = buildList {
            if (isArrivalStage) {
                add("Your package ID $batchOrderId ($batchLabel) has ARRIVED & is available at Shoppapp Pickup Station: $cleanStation.")
            } else {
                add("Package $batchOrderId ($batchLabel) status: $stageLabel.")
            }
            if (customerName.isNotBlank() || customerPhone.isNotBlank()) {
                add("Customer: ${customerName.ifBlank { "Customer" }}${if (customerPhone.isNotBlank()) " ($customerPhone)" else ""}")
            }
            if (itemsSummary.isNotBlank()) add("Ordered Items: $itemsSummary")
            if (amountText.isNotBlank()) add("Total Amount: $amountText")
            add("Pickup Station Address: $cleanStation${if (stationAddress.isNotBlank()) " — $stationAddress" else ""}")
            if (deliveryCondition.isNotBlank()) add("Delivery Condition Chosen: $deliveryCondition")
            add("Order Batch: $batchLabel • Package ID: $batchOrderId")
            add("Date of Arrival: $resolvedArrival")
            add("Countdown Pickup Timeline: $resolvedCountdown")
            add("Payment Process: $resolvedPaymentProcess")
            if (doorstepQrOrLinkNote.isNotBlank()) add("Doorstep QR / SMS Link: $doorstepQrOrLinkNote")
            if (paystackOneTimeAccount.isNotBlank()) {
                add("Present Package ID $batchOrderId at station & pay $amountText via Paystack One-Time Acct: $paystackOneTimeAccount ($paystackBankName). Agent confirms & locks 1-Hour Escrow before handover.")
            }
        }
        return title to lines.joinToString("\n")
    }

    fun notifyPickupStationMilestone(
        context: Context,
        batchOrderId: String,
        stageLabel: String,
        stationName: String,
        stationState: String,
        paystackOneTimeAccount: String = "",
        paystackBankName: String = "",
        amountText: String = "",
        isReadyForPickup: Boolean = false,
        customerName: String = "",
        customerPhone: String = "",
        itemsSummary: String = "",
        batchNumber: Int = 1,
        totalBatches: Int = 1,
        stationAddress: String = "",
        deliveryCondition: String = "",
        arrivedAtMillis: Long = 0L,
        countdownWindowText: String = "",
        paymentProcessLabel: String = "",
        paystackAccountName: String = "",
        doorstepQrOrLinkNote: String = ""
    ): Pair<String, String> {
        val (title, body) = buildPickupStationMilestoneMessage(
            batchOrderId = batchOrderId,
            stageLabel = stageLabel,
            stationName = stationName,
            stationState = stationState,
            paystackOneTimeAccount = paystackOneTimeAccount,
            paystackBankName = paystackBankName,
            amountText = amountText,
            isReadyForPickup = isReadyForPickup,
            customerName = customerName,
            customerPhone = customerPhone,
            itemsSummary = itemsSummary,
            batchNumber = batchNumber,
            totalBatches = totalBatches,
            stationAddress = stationAddress,
            deliveryCondition = deliveryCondition,
            arrivedAtMillis = arrivedAtMillis,
            countdownWindowText = countdownWindowText,
            paymentProcessLabel = paymentProcessLabel,
            paystackAccountName = paystackAccountName,
            doorstepQrOrLinkNote = doorstepQrOrLinkNote
        )
        recordCustomerNotification(
            context = context,
            dedupKey = "pickup_stage_${batchOrderId}_${stageLabel}_${paystackOneTimeAccount}",
            title = title,
            body = body,
            category = "ORDER",
            referenceId = batchOrderId
        )
        if (hasNotificationPermission(context)) {
            ensureChannels(context)
            postNotification(context, CHANNEL_ORDERS, ("pickup_$batchOrderId").hashCode(), title, body)
        }
        return title to body
    }

    fun notifyPodOrderConfirmedInbox(
        context: Context,
        orderId: String,
        amountText: String,
        isPickupStation: Boolean,
        paystackOneTimeAccount: String = "",
        paystackBankName: String = ""
    ) {
        if (hasReceiptOverrideForOrder(context, orderId)) return
        val deliveryMode = if (isPickupStation) "Shoppapp Pickup Station Delivery" else "Home Payment on Delivery"
        val acctPart = if (paystackOneTimeAccount.isNotBlank()) {
            " Use Paystack One-Time Acct: $paystackOneTimeAccount ($paystackBankName) for exact payment ($amountText)."
        } else {
            " Your Paystack One-Time Account for exact payment ($amountText) is being delivered to your inbox."
        }
        val destinationLabel = if (isPickupStation) "Pickup Station" else "Doorstep Delivery"
        val title = "ORDER SUBMISSION RECEIVED AND CONFIRMED: $orderId"
        val body = "ORDER SUBMISSION RECEIVED AND CONFIRMED (Awaiting digital payment at $destinationLabel). $deliveryMode order $orderId!$acctPart Rider / station agent confirms payment on arrival, and funds remain protected in 1-Hour Escrow."
        recordCustomerNotification(
            context = context,
            dedupKey = "pod_order_confirmed_${orderId}_${paystackOneTimeAccount}",
            title = title,
            body = body,
            category = "ORDER",
            referenceId = orderId
        )
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        postNotification(context, CHANNEL_ORDERS, ("pod_conf_$orderId").hashCode(), title, body)
    }

    fun notifyPickupWorkingDaysRemaining(
        context: Context,
        batchOrderId: String,
        stationName: String,
        daysRemaining: Int,
        inGracePeriod: Boolean = false,
        lateFeeText: String = "",
        batchLabel: String = "",
        deliveryCondition: String = "",
        arrivedAtMillis: Long = 0L,
        stationAddress: String = "",
        holdingFeeCaptured: Boolean = false
    ) {
        val batchSuffix = if (batchLabel.isNotBlank()) " ($batchLabel)" else ""
        val title = if (inGracePeriod) {
            "Extended 3-Day Window • Holding Fee Captured ($daysRemaining day(s) left) • $batchOrderId$batchSuffix"
        } else {
            "Pickup Reminder: $daysRemaining Working Day(s) Left • $batchOrderId$batchSuffix"
        }
        val extraLines = buildList {
            if (inGracePeriod) {
                val captureWord = if (holdingFeeCaptured) "automatically captured" else "applied"
                add("5 working days have elapsed for Payment-on-Arrival Package $batchOrderId$batchSuffix at $stationName. Additional 3-day pickup window active with $lateFeeText holding fee $captureWord. Remaining: $daysRemaining day(s) before automatic cancellation.")
            } else {
                add("Package $batchOrderId$batchSuffix is waiting at $stationName. $daysRemaining working day(s) remaining inside your 5-working-day pickup window. Present Package ID $batchOrderId & pay via Paystack one-time account before inspection.")
            }
            if (stationAddress.isNotBlank()) add("Station Address: $stationAddress")
            if (arrivedAtMillis > 0L) add("Date of Arrival: ${formatLagosDateTime(arrivedAtMillis)}")
            if (deliveryCondition.isNotBlank()) add("Delivery Condition Chosen: $deliveryCondition")
        }
        val body = extraLines.joinToString("\n")
        val keyDayBucket = "${inGracePeriod}_$daysRemaining"
        recordCustomerNotification(
            context = context,
            dedupKey = "pickup_cd_${batchOrderId}_$keyDayBucket",
            title = title,
            body = body,
            category = "ORDER",
            referenceId = batchOrderId
        )
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        postNotification(context, CHANNEL_ORDERS, ("pickup_cd_${batchOrderId}_$keyDayBucket").hashCode(), title, body)
    }

    fun notifyPickupAutoCancelled(
        context: Context,
        batchOrderId: String,
        stationName: String,
        isInstantOnlinePayment: Boolean = false
    ) {
        val title = "Order Cancelled, reorder products"
        val body = if (isInstantOnlinePayment) {
            "Order Cancelled, reorder products — Instant-paid Package $batchOrderId was not picked up at $stationName after 5 working days."
        } else {
            "Order Cancelled, reorder products — Package $batchOrderId was not picked up at $stationName after 5 working days and the additional 3-day holding window."
        }
        recordCustomerNotification(
            context = context,
            dedupKey = "pickup_cancel_$batchOrderId",
            title = title,
            body = body,
            category = "ORDER",
            referenceId = batchOrderId
        )
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        postNotification(context, CHANNEL_ORDERS, ("pickup_cancel_$batchOrderId").hashCode(), title, body)
    }

    fun notifyPromoActivated(
        context: Context,
        title: String,
        discountPercent: Int,
        category: String?
    ) {
        val scopeLabel = category?.let { "on $it" } ?: "Storewide"
        val fullTitle = "Flash Promo Live: $discountPercent% OFF $scopeLabel!"
        val fullBody = title.ifBlank { "Shoppapp Promo Discount is active now." }
        recordCustomerNotification(
            context = context,
            dedupKey = "promo_${fullTitle}_${fullBody.hashCode()}",
            title = fullTitle,
            body = fullBody,
            category = "PROMO",
            referenceId = category.orEmpty()
        )
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        postNotification(
            context = context,
            channelId = CHANNEL_PROMOS,
            notificationId = ("promo_$title").hashCode(),
            title = fullTitle,
            body = fullBody
        )
    }

    fun notifyPreOrderReply(
        context: Context,
        requestId: String,
        productName: String,
        statusLabel: String
    ) {
        val fullTitle = "Pre-Order Update: $productName"
        val fullBody = "Status updated to: $statusLabel"
        recordCustomerNotification(
            context = context,
            dedupKey = "preorder_${requestId}_${statusLabel}",
            title = fullTitle,
            body = fullBody,
            category = "PRE_ORDER",
            referenceId = requestId
        )
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        postNotification(
            context = context,
            channelId = CHANNEL_ORDERS,
            notificationId = requestId.hashCode(),
            title = fullTitle,
            body = fullBody
        )
    }

    fun notifyAdminNewPreOrder(
        context: Context,
        requestId: String,
        customerName: String,
        productName: String,
        brandName: String
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        postNotification(
            context = context,
            channelId = CHANNEL_ORDERS,
            notificationId = ("preorder_admin_$requestId").hashCode(),
            title = "New Customer Pre-Order ($requestId)",
            body = "${customerName.ifBlank { "Customer" }} requested \"$productName\" (${brandName.ifBlank { "Custom" }}). Open Admin File to quote & reply."
        )
    }

    fun notifyPartnerPaymentAlert(
        context: Context,
        partnerName: String,
        orderId: String,
        grossAmountText: String,
        commissionProfitText: String,
        partnerPayoutText: String,
        paymentAccount: String
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        postNotification(
            context = context,
            channelId = CHANNEL_ORDERS,
            notificationId = ("partner_${partnerName}_$orderId").hashCode(),
            title = "Partner Payment Alert • $partnerName ($orderId)",
            body = "Paid $grossAmountText via $paymentAccount. Shoppapp Profit: $commissionProfitText | Partner Payout: $partnerPayoutText."
        )
    }

    fun notifyBackInStock(
        context: Context,
        productId: String,
        productTitle: String
    ) {
        val fullTitle = "Back in Stock: $productTitle"
        val fullBody = "Good news! $productTitle is available again on Shoppapp. Tap to grab yours before it sells out."
        recordCustomerNotification(
            context = context,
            dedupKey = "restock_$productId",
            title = fullTitle,
            body = fullBody,
            category = "RESTOCK",
            referenceId = productId
        )
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        postNotification(
            context = context,
            channelId = CHANNEL_PROMOS,
            notificationId = ("restock_$productId").hashCode(),
            title = fullTitle,
            body = fullBody
        )
    }

    fun notifyReturnRefundUpdate(
        context: Context,
        requestId: String,
        orderId: String,
        statusLabel: String,
        adminNote: String = ""
    ) {
        val fullTitle = "Return/Refund Update ($orderId)"
        val fullBody = "$statusLabel${if (adminNote.isNotBlank()) " — $adminNote" else ""}"
        recordCustomerNotification(
            context = context,
            dedupKey = "ret_${requestId}_${statusLabel}_${adminNote.hashCode()}",
            title = fullTitle,
            body = fullBody,
            category = "RETURN",
            referenceId = orderId
        )
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        postNotification(
            context = context,
            channelId = CHANNEL_ORDERS,
            notificationId = ("ret_$requestId").hashCode(),
            title = fullTitle,
            body = fullBody
        )
    }

    fun notifySupportTicketReply(
        context: Context,
        ticketId: String,
        subject: String,
        reply: String
    ) {
        val fullTitle = "Support Reply • $subject"
        val fullBody = reply.ifBlank { "An admin has updated your support ticket ($ticketId)." }
        recordCustomerNotification(
            context = context,
            dedupKey = "tkt_${ticketId}_${fullBody.hashCode()}",
            title = fullTitle,
            body = fullBody,
            category = "SUPPORT",
            referenceId = ticketId
        )
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        postNotification(
            context = context,
            channelId = CHANNEL_ORDERS,
            notificationId = ("tkt_$ticketId").hashCode(),
            title = fullTitle,
            body = fullBody
        )
    }

    fun notifyOfflineQueueSynced(
        context: Context,
        syncedCount: Int
    ) {
        if (syncedCount <= 0) return
        val fullTitle = "Connection Restored • Synced"
        val fullBody = "$syncedCount queued offline update(s) synced safely to Shoppapp Cloud."
        recordCustomerNotification(
            context = context,
            dedupKey = "offline_sync_${System.currentTimeMillis() / 10000L}",
            title = fullTitle,
            body = fullBody,
            category = "SYNC"
        )
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        postNotification(
            context = context,
            channelId = CHANNEL_ORDERS,
            notificationId = 24799,
            title = fullTitle,
            body = fullBody
        )
    }

    fun notifyCustomerLiveMessage(
        context: Context,
        senderName: String,
        messageText: String,
        roomId: String = ""
    ) {
        val cleanText = messageText.trim()
        if (cleanText.isBlank()) return
        val fullTitle = "Message from ${senderName.ifBlank { "Shoppapp Admin" }}"
        recordCustomerNotification(
            context = context,
            dedupKey = "admin_msg_${roomId}_${cleanText.hashCode()}_${System.currentTimeMillis() / 2000L}",
            title = fullTitle,
            body = cleanText,
            category = "LIVE_CHAT",
            referenceId = roomId
        )
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        postNotification(
            context = context,
            channelId = CHANNEL_ORDERS,
            notificationId = ("msg_${roomId}_${cleanText.hashCode()}").hashCode(),
            title = fullTitle,
            body = cleanText
        )
    }

    fun notifyIncomingLiveCall(
        context: Context,
        callerName: String,
        isVideoCall: Boolean,
        isLiveChat: Boolean = false
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val kind = when {
            isLiveChat -> "Live Chat"
            isVideoCall -> "Live Video Call"
            else -> "Live Audio Call"
        }
        postNotification(
            context = context,
            channelId = CHANNEL_ORDERS,
            notificationId = 24805,
            title = "Incoming $kind • $callerName",
            body = "$callerName is reaching Admin live on Shoppapp. Tap to answer via Live Chat, Audio, or Video."
        )
    }

    fun notifyAdminPartnershipInterest(
        context: Context,
        customerName: String,
        businessName: String,
        categories: List<String>
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        postNotification(
            context = context,
            channelId = CHANNEL_ORDERS,
            notificationId = ("partner_interest_${customerName}_$businessName").hashCode(),
            title = "Partnership Interest • ${customerName.ifBlank { "Customer" }}",
            body = "${businessName.ifBlank { customerName }} expressed partnership interest (${categories.joinToString(", ").ifBlank { "General" }}). Open Admin Partners tab to Accept or Reject."
        )
    }

    fun notifyCustomerPartnershipDecision(
        context: Context,
        accepted: Boolean,
        adminReply: String
    ) {
        val fullTitle = if (accepted) "Partnership Offer Accepted! 🎉" else "Partnership Offer Update"
        val fullBody = adminReply.ifBlank {
            if (accepted) "Admin accepted your partnership offer! Complete your MOU form & append signature."
            else "Admin reviewed your partnership offer. Open Partnership in your account to view details."
        }
        recordCustomerNotification(
            context = context,
            dedupKey = "partner_decision_${accepted}_${fullBody.hashCode()}",
            title = fullTitle,
            body = fullBody,
            category = "PARTNERSHIP"
        )
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        postNotification(
            context = context,
            channelId = CHANNEL_ORDERS,
            notificationId = 24866,
            title = fullTitle,
            body = fullBody
        )
    }

    fun notifyAppUpdateAvailable(
        context: Context,
        versionName: String,
        versionCode: Int,
        notes: String = ""
    ) {
        val fullTitle = "New Shoppapp Update Ready (v$versionName)"
        val bodyText = notes.ifBlank { "Tap to install the latest features and live upgrades on your phone." }
        recordCustomerNotification(
            context = context,
            dedupKey = "update_${versionCode}_$versionName",
            title = fullTitle,
            body = bodyText,
            category = "APP_UPDATE",
            referenceId = "$versionCode"
        )
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_update_dialog", true)
        }
        val pi = PendingIntent.getActivity(
            context,
            1002,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_ORDERS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(fullTitle)
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
        try {
            NotificationManagerCompat.from(context).notify(24810 + versionCode, builder.build())
        } catch (_: SecurityException) {
        }
    }

    fun notifyNewProductAlert(
        context: Context,
        productTitle: String,
        category: String,
        priceText: String,
        targetPhone: String = ""
    ) {
        val phoneSuffix = if (targetPhone.isNotBlank()) " • Sent to $targetPhone" else ""
        val fullTitle = "New Arrival on Shoppapp: $productTitle"
        val fullBody = "Category: $category • Price: $priceText$phoneSuffix. Tap to view & shop now!"
        recordCustomerNotification(
            context = context,
            dedupKey = "new_prod_${productTitle}_$category",
            title = fullTitle,
            body = fullBody,
            category = "NEW_PRODUCT",
            referenceId = category
        )
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        postNotification(
            context = context,
            channelId = CHANNEL_PROMOS,
            notificationId = ("new_prod_${productTitle}_$category").hashCode(),
            title = fullTitle,
            body = fullBody
        )
    }

    fun notifyAppMaintenance(
        context: Context,
        title: String,
        message: String
    ) {
        val fullTitle = title.ifBlank { "Shoppapp App Maintenance & Upgrade" }
        val fullBody = message.ifBlank { "Scheduled system upgrade in progress for faster shopping. Thank you for your patience." }
        recordCustomerNotification(
            context = context,
            dedupKey = "maint_${fullTitle}_${fullBody.hashCode()}",
            title = fullTitle,
            body = fullBody,
            category = "MAINTENANCE"
        )
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        postNotification(
            context = context,
            channelId = CHANNEL_ORDERS,
            notificationId = 24899,
            title = fullTitle,
            body = fullBody
        )
    }

    fun notifyCustomerNewReviewToAdmin(
        context: Context,
        reviewerName: String,
        productTitle: String,
        rating: Int
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        postNotification(
            context = context,
            channelId = CHANNEL_ORDERS,
            notificationId = ("review_${reviewerName}_$productTitle").hashCode(),
            title = "New Customer Rating ($rating★) • $productTitle",
            body = "${reviewerName.ifBlank { "Customer" }} submitted a $rating-star rating & feedback. Open Admin Feedback tab to view or reply."
        )
    }

    fun notifyPaymentConfirmedReceipt(
        context: Context,
        orderId: String,
        portalTitle: String,
        amountText: String
    ) {
        if (hasReceiptOverrideForOrder(context, orderId)) return
        clearFailedPaymentCooldown(context, orderId)
        val fullTitle = "ORDER & PAYMENT CONFIRMED ($orderId)"
        val fullBody = "Shoppapp account credited $amountText via $portalTitle (1-Hour Escrow active). Your ORDER & PAYMENT CONFIRMATION RECEIPT is ready!"
        recordCustomerNotification(
            context = context,
            dedupKey = "pay_ok_$orderId",
            title = fullTitle,
            body = fullBody,
            category = "PAYMENT",
            referenceId = orderId
        )
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        postNotification(
            context = context,
            channelId = CHANNEL_ORDERS,
            notificationId = ("pay_ok_$orderId").hashCode(),
            title = fullTitle,
            body = fullBody
        )
    }

    fun notifyPaymentFailedUncredited(
        context: Context,
        orderId: String,
        portalTitle: String,
        amountText: String,
        isNetworkDelay: Boolean = false
    ) {
        val nowMs = System.currentTimeMillis()
        if (shouldThrottleFailedPaymentNotification(context, orderId, isNetworkDelay = isNetworkDelay, nowMs = nowMs)) {
            return
        }
        markFailedPaymentNotificationSent(context, orderId, isNetworkDelay = isNetworkDelay, nowMs = nowMs)
        val title = if (isNetworkDelay) {
            "PAYMENT PENDING NETWORK CURE ($orderId)"
        } else {
            "PAYMENT FAILED OR DECLINED ($orderId)"
        }
        val body = if (isNetworkDelay) {
            "Network delay detected for $amountText via $portalTitle. Excluded from Escrow unless network confirms transfer within 1 hour."
        } else {
            "Shoppapp account has NOT received credit alert for $amountText ($portalTitle). Status remains FAILED or DECLINED (not in Escrow unless cured within 1 hour)."
        }
        recordCustomerNotification(
            context = context,
            dedupKey = "pay_fail_${orderId}_${isNetworkDelay}",
            title = title,
            body = body,
            category = "PAYMENT",
            referenceId = orderId
        )
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        postNotification(
            context = context,
            channelId = CHANNEL_ORDERS,
            notificationId = ("pay_fail_$orderId").hashCode(),
            title = title,
            body = body,
            priority = NotificationCompat.PRIORITY_DEFAULT,
            onlyAlertOnce = true
        )
    }

    fun notifyReceiptSubmittedPendingCredit(
        context: Context,
        orderId: String,
        portalTitle: String,
        amountText: String
    ) {
        val title = "Order & Receipt Submitted ($orderId)"
        val body = "Submitted $portalTitle receipt ($amountText). Awaiting Shoppapp account credit confirmation via Paystack & Supabase before issuing ORDER & PAYMENT CONFIRMED."
        recordCustomerNotification(
            context = context,
            dedupKey = "pay_pending_sub_$orderId",
            title = title,
            body = body,
            category = "PAYMENT",
            referenceId = orderId
        )
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        postNotification(context, CHANNEL_ORDERS, ("pay_pending_$orderId").hashCode(), title, body)
    }

    fun notifyEscrowAndWalletEvent(
        context: Context,
        dedupKey: String,
        title: String,
        body: String,
        referenceId: String = ""
    ) {
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        if (cleanTitle.isBlank()) return
        val resolvedKey = dedupKey.ifBlank { "ew_${cleanTitle.hashCode()}_$referenceId" }
        recordCustomerNotification(
            context = context,
            dedupKey = resolvedKey,
            title = cleanTitle,
            body = cleanBody,
            category = "WALLET_ESCROW",
            referenceId = referenceId
        )
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        postNotification(context, CHANNEL_ORDERS, resolvedKey.hashCode(), cleanTitle, cleanBody)
    }

    private fun createMerchantCopyPendingIntent(
        context: Context,
        requestCode: Int,
        label: String,
        value: String,
        toastMessage: String
    ): PendingIntent {
        val intent = Intent(context, MerchantClipboardActionReceiver::class.java).apply {
            action = MerchantClipboardActionReceiver.ACTION_COPY_MERCHANT_DETAIL
            putExtra(MerchantClipboardActionReceiver.EXTRA_COPY_LABEL, label)
            putExtra(MerchantClipboardActionReceiver.EXTRA_COPY_VALUE, value)
            putExtra(MerchantClipboardActionReceiver.EXTRA_TOAST_MESSAGE, toastMessage)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun notifyActiveMerchantPaymentDetails(
        context: Context,
        merchantTitle: String,
        accountNumber: String,
        accountName: String,
        formattedAmount: String,
        plainAmount: String = ""
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val numericAmount = plainAmount.ifBlank {
            formattedAmount.filter { it.isDigit() || it == '.' }
        }
        val title = "Shoppapp Pay: $formattedAmount -> Acct $accountNumber"
        val body = "Merchant: $merchantTitle • Account: $accountNumber ($accountName) • Total Payable: $formattedAmount. Use Copy buttons below right inside $merchantTitle, then tap to return to Shoppapp Checkout."

        val copyAcctPendingIntent = createMerchantCopyPendingIntent(
            context = context,
            requestCode = 24901,
            label = "Shoppapp Account",
            value = accountNumber,
            toastMessage = "Copied Shoppapp Account: $accountNumber"
        )
        val copyAmtPendingIntent = createMerchantCopyPendingIntent(
            context = context,
            requestCode = 24902,
            label = "Payable Amount",
            value = numericAmount,
            toastMessage = "Copied Payable Amount: $formattedAmount"
        )

        try {
            val builder = NotificationCompat.Builder(context, CHANNEL_ORDERS)
                .setSmallIcon(R.drawable.shopping_logo_icon_1794752250458)
                .setContentTitle(title)
                .setContentText("Acct: $accountNumber • Amount: $formattedAmount ($accountName)")
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(launchAppPendingIntent(context))
                .addAction(
                    R.drawable.shopping_logo_icon_1794752250458,
                    "Copy Acct ($accountNumber)",
                    copyAcctPendingIntent
                )
                .addAction(
                    R.drawable.shopping_logo_icon_1794752250458,
                    "Copy Amt ($numericAmount)",
                    copyAmtPendingIntent
                )

            NotificationManagerCompat.from(context).notify(24899, builder.build())
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
    }

    fun cancelActiveMerchantPaymentDetails(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(24899)
        }
    }

    private fun postNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        priority: Int = NotificationCompat.PRIORITY_HIGH,
        onlyAlertOnce: Boolean = false
    ) {
        try {
            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.shopping_logo_icon_1794752250458)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(priority)
                .setOnlyAlertOnce(onlyAlertOnce)
                .setContentIntent(launchAppPendingIntent(context))
                .setAutoCancel(true)

            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
    }
}
