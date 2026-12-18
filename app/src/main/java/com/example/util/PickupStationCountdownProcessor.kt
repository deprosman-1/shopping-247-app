package com.example.util

import android.content.Context
import com.example.data.local.DeprosDatabase
import com.example.data.model.OrderPickupBatch
import com.example.data.model.OrderStatus
import com.example.data.model.PickupMilestoneStage
import com.example.data.model.PickupStationPolicy
import java.text.NumberFormat
import java.util.Locale

data class PickupCountdownEvalResult(
    val updatedBatches: List<OrderPickupBatch>,
    val autoCancelledOrderIds: List<String>,
    val notifiedCount: Int
)

object PickupStationCountdownProcessor {
    suspend fun evaluateAndNotifyAll(
        context: Context,
        nowMillis: Long = System.currentTimeMillis()
    ): PickupCountdownEvalResult {
        val currentBatches = DeliveryZoneHelper.loadOrderPickupBatches(context)
        if (currentBatches.isEmpty()) {
            return PickupCountdownEvalResult(emptyList(), emptyList(), 0)
        }
        val lateFeeNaira = DeliveryZoneHelper.loadLatePickupFeeNaira(context)
        val nairaFmt = NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply {
            maximumFractionDigits = 0
        }

        val updated = mutableListOf<OrderPickupBatch>()
        val autoCancelledParents = mutableSetOf<String>()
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

            val totalSiblings = currentBatches.count { it.parentOrderId == batch.parentOrderId }.coerceAtLeast(1)
            val batchLabel = ShopNotificationHelper.formatBatchLabel(batch.batchNumber, totalSiblings)
            val parentDeliveryCondition = runCatching {
                dao.getOrderById(batch.parentOrderId)?.deliveryAddress
            }.getOrNull()?.let { ShopNotificationHelper.extractDeliveryConditionFromAddress(it) }.orEmpty()

            val eval = PickupStationPolicy.evaluateDeadline(batch, nowMillis, lateFeeNaira)
            when {
                eval.shouldAutoCancel -> {
                    changed = true
                    notified++
                    ShopNotificationHelper.notifyPickupAutoCancelled(
                        context = context,
                        batchOrderId = batch.batchOrderId,
                        stationName = batch.stationName
                    )
                    updated.add(
                        batch.copy(
                            milestoneStage = PickupMilestoneStage.CANCELLED_UNCOLLECTED,
                            lateFeeAppliedNaira = eval.applicableLateFeeNaira,
                            lastReminderWorkingDaysElapsed = eval.workingDaysElapsed
                        )
                    )
                    autoCancelledParents.add(batch.parentOrderId)
                }

                eval.inAdditionalGracePeriod -> {
                    var nextBatch = batch
                    if (batch.lateFeeAppliedNaira != eval.applicableLateFeeNaira) {
                        nextBatch = nextBatch.copy(lateFeeAppliedNaira = eval.applicableLateFeeNaira)
                        changed = true
                    }
                    if (batch.lastReminderWorkingDaysElapsed != eval.workingDaysElapsed) {
                        nextBatch = nextBatch.copy(lastReminderWorkingDaysElapsed = eval.workingDaysElapsed)
                        changed = true
                        notified++
                        ShopNotificationHelper.notifyPickupWorkingDaysRemaining(
                            context = context,
                            batchOrderId = batch.batchOrderId,
                            stationName = batch.stationName,
                            daysRemaining = eval.graceDaysRemaining,
                            inGracePeriod = true,
                            lateFeeText = nairaFmt.format(eval.applicableLateFeeNaira),
                            batchLabel = batchLabel,
                            deliveryCondition = parentDeliveryCondition,
                            arrivedAtMillis = batch.arrivedStationAtMillis,
                            stationAddress = batch.stationAddress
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
        autoCancelledParents.forEach { parentOrderId ->
            val siblingBatches = updated.filter { it.parentOrderId == parentOrderId }
            val allCancelled = siblingBatches.isNotEmpty() && siblingBatches.all {
                it.milestoneStage == PickupMilestoneStage.CANCELLED_UNCOLLECTED
            }
            if (allCancelled) {
                runCatching {
                    val entity = dao.getOrderById(parentOrderId)
                    if (entity != null && entity.status != OrderStatus.CANCELLED.name && entity.status != OrderStatus.DELIVERED.name) {
                        dao.updateOrderStatus(
                            parentOrderId,
                            OrderStatus.CANCELLED.name,
                            "Order Cancelled, reorder products (5+3 working days pickup window elapsed)"
                        )
                        ShopNotificationHelper.notifyOrderStatusChange(
                            context = context,
                            orderId = parentOrderId,
                            newStatus = OrderStatus.CANCELLED,
                            note = "Order Cancelled, reorder products"
                        )
                        cancelledOrders.add(parentOrderId)
                    }
                }
            }
        }

        return PickupCountdownEvalResult(
            updatedBatches = updated,
            autoCancelledOrderIds = cancelledOrders,
            notifiedCount = notified
        )
    }
}
