package com.example.util

import android.content.Context
import com.example.data.local.DeprosDatabase
import com.example.data.local.OrderEntity
import com.example.data.model.CashlessPaymentMode
import com.example.data.model.CheckoutPaymentGroup
import com.example.data.model.OrderPickupBatch
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PickupMilestoneStage
import com.example.data.model.PickupStationPolicy
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale

data class PickupCountdownEvalResult(
    val updatedBatches: List<OrderPickupBatch>,
    val autoCancelledOrderIds: List<String>,
    val notifiedCount: Int,
    val holdingFeeCapturedBatchIds: List<String> = emptyList()
)

object PickupStationCountdownProcessor {

    private fun resolveIsPaymentOnArrival(
        context: Context,
        parentOrderId: String,
        orderEntity: OrderEntity?
    ): Boolean {
        val escrowGroupAndMode = try {
            val prefs = context.getSharedPreferences("depros_admin_settings", Context.MODE_PRIVATE)
            val raw = prefs.getString("order_escrow_meta_json", null)
            val obj = if (!raw.isNullOrBlank()) JSONObject(raw).optJSONObject(parentOrderId) else null
            if (obj != null) {
                obj.optString("chosenPaymentGroup", "") to obj.optString("cashlessPaymentMode", "")
            } else null
        } catch (_: Exception) {
            null
        }
        val group = escrowGroupAndMode?.first.orEmpty()
        val mode = escrowGroupAndMode?.second.orEmpty()
        if (group.equals(CheckoutPaymentGroup.PAYMENT_ON_ARRIVAL.name, ignoreCase = true)) return true
        if (group.equals(CheckoutPaymentGroup.PAY_NOW_ONLINE.name, ignoreCase = true)) return false
        if (orderEntity?.paymentMethod.equals(PaymentMethod.CASH_ON_DELIVERY.name, ignoreCase = true)) return true
        if (mode == CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT.name ||
            mode == CashlessPaymentMode.PAY_ON_ARRIVAL_QR_LINK.name
        ) {
            return true
        }
        return false
    }

    suspend fun evaluateAndNotifyAll(
        context: Context,
        nowMillis: Long = System.currentTimeMillis()
    ): PickupCountdownEvalResult {
        val currentBatches = DeliveryZoneHelper.loadOrderPickupBatches(context)
        if (currentBatches.isEmpty()) {
            return PickupCountdownEvalResult(emptyList(), emptyList(), 0, emptyList())
        }
        val lateFeeNaira = DeliveryZoneHelper.loadLatePickupFeeNaira(context)
        val nairaFmt = NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply {
            maximumFractionDigits = 0
        }

        val updated = mutableListOf<OrderPickupBatch>()
        val autoCancelledParents = mutableMapOf<String, Boolean>() // parentOrderId -> isPaymentOnArrival
        val capturedHoldingBatches = mutableListOf<String>()
        var notified = 0
        var changed = false

        val dao = DeprosDatabase.getDatabase(context).dao()
        currentBatches.forEach { batch ->
            val activeAtStation = batch.milestoneStage == PickupMilestoneStage.READY_FOR_PICKUP ||
                batch.milestoneStage == PickupMilestoneStage.ARRIVED_PICKUP_STATION
            if (!activeAtStation || batch.arrivedStationAtMillis <= 0L) {
                updated.add(batch)
                return@forEach
            }

            val parentEntity = runCatching { dao.getOrderById(batch.parentOrderId) }.getOrNull()
            val isPaymentOnArrival = resolveIsPaymentOnArrival(context, batch.parentOrderId, parentEntity)
            val totalSiblings = currentBatches.count { it.parentOrderId == batch.parentOrderId }.coerceAtLeast(1)
            val batchLabel = ShopNotificationHelper.formatBatchLabel(batch.batchNumber, totalSiblings)
            val parentDeliveryCondition = parentEntity?.deliveryAddress
                ?.let { ShopNotificationHelper.extractDeliveryConditionFromAddress(it) }
                .orEmpty()

            val eval = PickupStationPolicy.evaluateDeadline(
                batch = batch,
                nowMillis = nowMillis,
                adminLateFeeNaira = lateFeeNaira,
                isPaymentOnArrival = isPaymentOnArrival
            )
            when {
                eval.shouldAutoCancel -> {
                    changed = true
                    notified++
                    ShopNotificationHelper.notifyPickupAutoCancelled(
                        context = context,
                        batchOrderId = batch.batchOrderId,
                        stationName = batch.stationName,
                        isInstantOnlinePayment = !isPaymentOnArrival
                    )
                    updated.add(
                        batch.copy(
                            milestoneStage = PickupMilestoneStage.CANCELLED_UNCOLLECTED,
                            lateFeeAppliedNaira = if (isPaymentOnArrival) eval.applicableLateFeeNaira else 0.0,
                            lastReminderWorkingDaysElapsed = eval.workingDaysElapsed
                        )
                    )
                    autoCancelledParents[batch.parentOrderId] = isPaymentOnArrival
                }

                eval.inAdditionalGracePeriod && isPaymentOnArrival -> {
                    var nextBatch = batch
                    val feeToCapture = eval.applicableLateFeeNaira.coerceAtLeast(0.0)
                    val newlyCaptured = !batch.holdingFeeCaptured && feeToCapture > 0.0
                    if (newlyCaptured || batch.lateFeeAppliedNaira != feeToCapture) {
                        nextBatch = nextBatch.copy(
                            lateFeeAppliedNaira = feeToCapture,
                            holdingFeeCaptured = true,
                            holdingFeeCapturedAtMillis = if (batch.holdingFeeCapturedAtMillis > 0L) batch.holdingFeeCapturedAtMillis else nowMillis
                        )
                        changed = true
                        if (newlyCaptured) {
                            capturedHoldingBatches.add(batch.batchOrderId)
                            runCatching {
                                if (parentEntity != null &&
                                    !parentEntity.verificationNote.contains("Holding Fee Captured [${batch.batchOrderId}]", ignoreCase = true)
                                ) {
                                    val updatedTotal = parentEntity.totalAmount + feeToCapture
                                    val feeTag = " • 3-Day Holding Fee (${nairaFmt.format(feeToCapture)}) Auto-Captured After 5 Working Days [Holding Fee Captured [${batch.batchOrderId}]]"
                                    val nextNote = (parentEntity.verificationNote + feeTag).trim()
                                    dao.updateOrderTotalAndNote(parentEntity.orderId, updatedTotal, nextNote)
                                }
                            }
                        }
                    }
                    if (batch.lastReminderWorkingDaysElapsed != eval.workingDaysElapsed || newlyCaptured) {
                        nextBatch = nextBatch.copy(lastReminderWorkingDaysElapsed = eval.workingDaysElapsed)
                        changed = true
                        notified++
                        ShopNotificationHelper.notifyPickupWorkingDaysRemaining(
                            context = context,
                            batchOrderId = batch.batchOrderId,
                            stationName = batch.stationName,
                            daysRemaining = eval.graceDaysRemaining,
                            inGracePeriod = true,
                            lateFeeText = nairaFmt.format(feeToCapture),
                            batchLabel = batchLabel,
                            deliveryCondition = parentDeliveryCondition,
                            arrivedAtMillis = batch.arrivedStationAtMillis,
                            stationAddress = batch.stationAddress,
                            holdingFeeCaptured = nextBatch.holdingFeeCaptured
                        )
                    }
                    updated.add(nextBatch)
                }

                else -> {
                    var nextBatch = batch
                    if (batch.lastReminderWorkingDaysElapsed != eval.workingDaysElapsed) {
                        nextBatch = nextBatch.copy(lastReminderWorkingDaysElapsed = eval.workingDaysElapsed)
                        changed = true
                        notified++
                        ShopNotificationHelper.notifyPickupWorkingDaysRemaining(
                            context = context,
                            batchOrderId = batch.batchOrderId,
                            stationName = batch.stationName,
                            daysRemaining = eval.freeWorkingDaysRemaining.coerceAtLeast(1),
                            inGracePeriod = false,
                            batchLabel = batchLabel,
                            deliveryCondition = parentDeliveryCondition,
                            arrivedAtMillis = batch.arrivedStationAtMillis,
                            stationAddress = batch.stationAddress
                        )
                    }
                    updated.add(nextBatch)
                }
            }
        }

        if (changed) {
            DeliveryZoneHelper.saveOrderPickupBatches(context, updated)
        }

        val cancelledOrders = mutableListOf<String>()
        autoCancelledParents.forEach { (parentOrderId, wasPoa) ->
            val siblingBatches = updated.filter { it.parentOrderId == parentOrderId }
            val allCancelled = siblingBatches.isNotEmpty() && siblingBatches.all {
                it.milestoneStage == PickupMilestoneStage.CANCELLED_UNCOLLECTED
            }
            if (allCancelled) {
                runCatching {
                    val entity = dao.getOrderById(parentOrderId)
                    if (entity != null && entity.status != OrderStatus.CANCELLED.name && entity.status != OrderStatus.DELIVERED.name) {
                        val cancelReason = if (wasPoa) {
                            "Order Cancelled, reorder products (5+3 working days POA pickup window elapsed)"
                        } else {
                            "Order Cancelled, reorder products (Instant payment online order unpicked after 5 working days)"
                        }
                        dao.updateOrderStatus(
                            parentOrderId,
                            OrderStatus.CANCELLED.name,
                            cancelReason
                        )
                        ShopNotificationHelper.notifyOrderStatusChange(
                            context = context,
                            orderId = parentOrderId,
                            newStatus = OrderStatus.CANCELLED,
                            note = cancelReason
                        )
                        cancelledOrders.add(parentOrderId)
                    }
                }
            }
        }

        return PickupCountdownEvalResult(
            updatedBatches = updated,
            autoCancelledOrderIds = cancelledOrders,
            notifiedCount = notified,
            holdingFeeCapturedBatchIds = capturedHoldingBatches
        )
    }
}
