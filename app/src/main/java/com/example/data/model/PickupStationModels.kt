package com.example.data.model

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.TimeZone

enum class PickupMilestoneStage(
    val stepIndex: Int,
    val label: String,
    val customerNoticeTitle: String
) {
    ORDERED_RECEIVED(
        stepIndex = 1,
        label = "Ordered Products Received",
        customerNoticeTitle = "Ordered Products Received"
    ),
    ARRIVED_AIRPORT(
        stepIndex = 2,
        label = "Arrived Airport",
        customerNoticeTitle = "Arrived at Airport"
    ),
    PICKED_UP_BY_COURIER(
        stepIndex = 3,
        label = "Picked Up by Courier Agent",
        customerNoticeTitle = "Picked Up by Courier Agent"
    ),
    ARRIVED_WAREHOUSE_SORTING(
        stepIndex = 4,
        label = "Arrived Shoppapp Warehouse (Sorting & Packaging)",
        customerNoticeTitle = "Arrived Shoppapp Warehouse for Sorting & Packaging"
    ),
    ARRIVED_PICKUP_STATION(
        stepIndex = 5,
        label = "Arrived Shoppapp Pickup Station",
        customerNoticeTitle = "Arrived Shoppapp Pickup Station"
    ),
    READY_FOR_PICKUP(
        stepIndex = 6,
        label = "Ready for Pickup at Selected Station",
        customerNoticeTitle = "Ready for Pickup at Your Selected Shoppapp Station"
    ),
    PAID_AND_COLLECTED(
        stepIndex = 7,
        label = "Paid & Handed Over for Inspection",
        customerNoticeTitle = "Payment Confirmed & Handed Over at Station"
    ),
    CANCELLED_UNCOLLECTED(
        stepIndex = 8,
        label = "Order Cancelled, reorder products",
        customerNoticeTitle = "Order Cancelled, reorder products"
    );

    companion object {
        fun fromNameOrStep(raw: String?): PickupMilestoneStage {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull { it.name.equals(clean, ignoreCase = true) }
                ?: ORDERED_RECEIVED
        }
    }
}

@Immutable
data class PickupStation(
    val id: String,
    val regionName: String,
    val state: String,
    val stationName: String,
    val address: String,
    val contactPhone: String = "",
    val isActive: Boolean = true,
    val zoneTier: String = "Zone A: Core/Same Area",
    val workingDaysHours: String = "Mon–Sat: 8:00 AM – 6:00 PM",
    val publicHolidayStatus: String = "Open 10:00 AM – 3:00 PM on Public Holidays"
) {
    companion object {
        fun encodeListToJson(list: List<PickupStation>): String {
            val arr = JSONArray()
            list.forEach { st ->
                arr.put(
                    JSONObject().apply {
                        put("id", st.id)
                        put("regionName", st.regionName)
                        put("state", st.state)
                        put("stationName", st.stationName)
                        put("address", st.address)
                        put("contactPhone", st.contactPhone)
                        put("isActive", st.isActive)
                        put("zoneTier", st.zoneTier)
                        put("workingDaysHours", st.workingDaysHours)
                        put("publicHolidayStatus", st.publicHolidayStatus)
                    }
                )
            }
            return arr.toString()
        }

        fun decodeListFromJson(raw: String?): List<PickupStation> {
            val clean = raw?.trim().orEmpty()
            if (clean.isBlank() || clean == "null" || clean == "[]") return emptyList()
            return try {
                val arr = JSONArray(clean)
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val id = o.optString("id", "").trim()
                    val stationName = o.optString("stationName", "").trim()
                    if (id.isBlank() || stationName.isBlank()) return@mapNotNull null
                    PickupStation(
                        id = id,
                        regionName = o.optString("regionName", "Lagos Mainland").trim(),
                        state = o.optString("state", "Lagos").trim(),
                        stationName = stationName,
                        address = o.optString("address", "").trim(),
                        contactPhone = o.optString("contactPhone", "").trim(),
                        isActive = o.optBoolean("isActive", true),
                        zoneTier = o.optString("zoneTier", "Zone A: Core/Same Area").trim()
                            .ifBlank { "Zone A: Core/Same Area" },
                        workingDaysHours = o.optString("workingDaysHours", "Mon–Sat: 8:00 AM – 6:00 PM").trim()
                            .ifBlank { "Mon–Sat: 8:00 AM – 6:00 PM" },
                        publicHolidayStatus = o.optString("publicHolidayStatus", "Open 10:00 AM – 3:00 PM on Public Holidays").trim()
                            .ifBlank { "Open 10:00 AM – 3:00 PM on Public Holidays" }
                    )
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

@Immutable
data class OrderPickupBatch(
    val batchOrderId: String,
    val parentOrderId: String,
    val batchNumber: Int = 1,
    val itemSummary: String,
    val amountNaira: Double,
    val stationId: String,
    val stationName: String,
    val stationState: String,
    val stationAddress: String = "",
    val milestoneStage: PickupMilestoneStage = PickupMilestoneStage.ORDERED_RECEIVED,
    val paystackOneTimeAccountNumber: String = "",
    val paystackOneTimeBankName: String = "",
    val paystackOneTimeAccountName: String = "",
    val paystackOneTimeReference: String = "",
    val paystackAccountExpiresAt: String = "",
    val isPaystackConfirmedByAgent: Boolean = false,
    val arrivedStationAtMillis: Long = 0L,
    val lastReminderWorkingDaysElapsed: Int = -1,
    val lateFeeAppliedNaira: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis()
) {
    val totalDueWithLateFeeNaira: Double
        get() = (amountNaira + lateFeeAppliedNaira).coerceAtLeast(0.0)

    companion object {
        fun encodeListToJson(list: List<OrderPickupBatch>): String {
            val arr = JSONArray()
            list.forEach { b ->
                arr.put(
                    JSONObject().apply {
                        put("batchOrderId", b.batchOrderId)
                        put("parentOrderId", b.parentOrderId)
                        put("batchNumber", b.batchNumber)
                        put("itemSummary", b.itemSummary)
                        put("amountNaira", b.amountNaira)
                        put("stationId", b.stationId)
                        put("stationName", b.stationName)
                        put("stationState", b.stationState)
                        put("stationAddress", b.stationAddress)
                        put("milestoneStage", b.milestoneStage.name)
                        put("paystackOneTimeAccountNumber", b.paystackOneTimeAccountNumber)
                        put("paystackOneTimeBankName", b.paystackOneTimeBankName)
                        put("paystackOneTimeAccountName", b.paystackOneTimeAccountName)
                        put("paystackOneTimeReference", b.paystackOneTimeReference)
                        put("paystackAccountExpiresAt", b.paystackAccountExpiresAt)
                        put("isPaystackConfirmedByAgent", b.isPaystackConfirmedByAgent)
                        put("arrivedStationAtMillis", b.arrivedStationAtMillis)
                        put("lastReminderWorkingDaysElapsed", b.lastReminderWorkingDaysElapsed)
                        put("lateFeeAppliedNaira", b.lateFeeAppliedNaira)
                        put("createdAt", b.createdAt)
                    }
                )
            }
            return arr.toString()
        }

        fun decodeListFromJson(raw: String?): List<OrderPickupBatch> {
            val clean = raw?.trim().orEmpty()
            if (clean.isBlank() || clean == "null" || clean == "[]") return emptyList()
            return try {
                val arr = JSONArray(clean)
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val batchId = o.optString("batchOrderId", "").trim()
                    val parentId = o.optString("parentOrderId", "").trim()
                    if (batchId.isBlank() || parentId.isBlank()) return@mapNotNull null
                    OrderPickupBatch(
                        batchOrderId = batchId,
                        parentOrderId = parentId,
                        batchNumber = o.optInt("batchNumber", 1),
                        itemSummary = o.optString("itemSummary", ""),
                        amountNaira = o.optDouble("amountNaira", 0.0),
                        stationId = o.optString("stationId", ""),
                        stationName = o.optString("stationName", ""),
                        stationState = o.optString("stationState", ""),
                        stationAddress = o.optString("stationAddress", ""),
                        milestoneStage = PickupMilestoneStage.fromNameOrStep(o.optString("milestoneStage")),
                        paystackOneTimeAccountNumber = o.optString("paystackOneTimeAccountNumber", ""),
                        paystackOneTimeBankName = o.optString("paystackOneTimeBankName", ""),
                        paystackOneTimeAccountName = o.optString("paystackOneTimeAccountName", ""),
                        paystackOneTimeReference = o.optString("paystackOneTimeReference", ""),
                        paystackAccountExpiresAt = o.optString("paystackAccountExpiresAt", ""),
                        isPaystackConfirmedByAgent = o.optBoolean("isPaystackConfirmedByAgent", false),
                        arrivedStationAtMillis = o.optLong("arrivedStationAtMillis", 0L),
                        lastReminderWorkingDaysElapsed = o.optInt("lastReminderWorkingDaysElapsed", -1),
                        lateFeeAppliedNaira = o.optDouble("lateFeeAppliedNaira", 0.0),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

data class PickupDeadlineStatus(
    val workingDaysElapsed: Int,
    val freeWorkingDaysRemaining: Int,
    val inAdditionalGracePeriod: Boolean,
    val graceDaysRemaining: Int,
    val shouldAutoCancel: Boolean,
    val applicableLateFeeNaira: Double,
    val summaryText: String
)

object PickupStationPolicy {
    const val FREE_PICKUP_WORKING_DAYS = 5
    const val ADDITIONAL_GRACE_WORKING_DAYS = 3
    const val TOTAL_PICKUP_WORKING_DAYS = FREE_PICKUP_WORKING_DAYS + ADDITIONAL_GRACE_WORKING_DAYS
    const val DEFAULT_LATE_PICKUP_FEE_NAIRA = 1500.0
    const val RETURN_ELIGIBLE_HOURS = 24
    const val RETURN_RESOLUTION_WORKING_DAYS = 30

    val CONDITIONS_RULES: List<String> = listOf(
        "Present a Valid & verifiable Shoppapp Order Package ID at the pickup station before payment and collection.",
        "Payment at Shoppapp pickup stations is exclusively via a Paystack one-time dedicated account generated uniquely for each packaged Order ID. Multi-batch arrivals generate separate Order IDs & separate one-time accounts.",
        "Pay before inspection: Customer pays via Paystack-enabled merchant / bank transfer first; once confirmed by the Shoppapp in-house pickup agent, the parcel is handed over for physical inspection & testing.",
        "Pickup window is 5 working days with daily countdown alerts. After 5 working days, a 3-day extended window applies with an Admin-configured holding fee. After those additional 3 days without pickup, the order is automatically Cancelled ('Order Cancelled, reorder products')."
    )

    val RETURN_POLICY_RULES: List<String> = listOf(
        "Eligible only for: (1) physical damage during transportation or malfunctioning, or (2) inaccurate ordered product specifications against delivered product (brand, size, colour).",
        "Returns must be initiated within 24 hours of delivery/collection, with ZERO signs of additional or self-inflicted damage/malfunction in customer custody.",
        "Shoppapp always tests and verifies products before dispatch in good condition; claims without valid proof are not accepted.",
        "Verified returned products take a minimum of 30 working days for a refund or replacement, with live status notifications sent to the customer."
    )

    fun countWorkingDaysElapsed(startMillis: Long, endMillis: Long): Int {
        if (startMillis <= 0L || endMillis <= startMillis) return 0
        val tz = TimeZone.getTimeZone("Africa/Lagos")
        val startCal = Calendar.getInstance(tz).apply {
            timeInMillis = startMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = Calendar.getInstance(tz).apply {
            timeInMillis = endMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        var workingDays = 0
        val cursor = startCal.clone() as Calendar
        while (cursor.before(endCal)) {
            cursor.add(Calendar.DAY_OF_MONTH, 1)
            val dow = cursor.get(Calendar.DAY_OF_WEEK)
            if (dow != Calendar.SATURDAY && dow != Calendar.SUNDAY) {
                workingDays++
            }
        }
        return workingDays
    }

    fun evaluateDeadline(
        batch: OrderPickupBatch,
        nowMillis: Long,
        adminLateFeeNaira: Double
    ): PickupDeadlineStatus {
        if (batch.milestoneStage == PickupMilestoneStage.PAID_AND_COLLECTED) {
            return PickupDeadlineStatus(
                workingDaysElapsed = 0,
                freeWorkingDaysRemaining = 0,
                inAdditionalGracePeriod = false,
                graceDaysRemaining = 0,
                shouldAutoCancel = false,
                applicableLateFeeNaira = batch.lateFeeAppliedNaira,
                summaryText = "Paid & Collected"
            )
        }
        if (batch.milestoneStage == PickupMilestoneStage.CANCELLED_UNCOLLECTED) {
            return PickupDeadlineStatus(
                workingDaysElapsed = TOTAL_PICKUP_WORKING_DAYS + 1,
                freeWorkingDaysRemaining = 0,
                inAdditionalGracePeriod = false,
                graceDaysRemaining = 0,
                shouldAutoCancel = true,
                applicableLateFeeNaira = batch.lateFeeAppliedNaira,
                summaryText = "Order Cancelled, reorder products"
            )
        }
        if (batch.arrivedStationAtMillis <= 0L ||
            (batch.milestoneStage != PickupMilestoneStage.READY_FOR_PICKUP &&
                batch.milestoneStage != PickupMilestoneStage.ARRIVED_PICKUP_STATION)
        ) {
            return PickupDeadlineStatus(
                workingDaysElapsed = 0,
                freeWorkingDaysRemaining = FREE_PICKUP_WORKING_DAYS,
                inAdditionalGracePeriod = false,
                graceDaysRemaining = ADDITIONAL_GRACE_WORKING_DAYS,
                shouldAutoCancel = false,
                applicableLateFeeNaira = 0.0,
                summaryText = batch.milestoneStage.label
            )
        }

        val elapsed = countWorkingDaysElapsed(batch.arrivedStationAtMillis, nowMillis)
        val freeRemaining = (FREE_PICKUP_WORKING_DAYS - elapsed).coerceAtLeast(0)
        val inGrace = elapsed in FREE_PICKUP_WORKING_DAYS until TOTAL_PICKUP_WORKING_DAYS
        val graceRemaining = if (inGrace) (TOTAL_PICKUP_WORKING_DAYS - elapsed).coerceAtLeast(1) else 0
        val expired = elapsed >= TOTAL_PICKUP_WORKING_DAYS && !batch.isPaystackConfirmedByAgent
        val fee = if ((elapsed >= FREE_PICKUP_WORKING_DAYS) && !batch.isPaystackConfirmedByAgent) {
            adminLateFeeNaira.coerceAtLeast(0.0)
        } else {
            batch.lateFeeAppliedNaira
        }
        val summary = when {
            expired -> "Pickup deadline elapsed • Order Cancelled, reorder products"
            inGrace -> "Grace Period: $graceRemaining of $ADDITIONAL_GRACE_WORKING_DAYS extended day(s) remaining (Holding Fee Applied)"
            else -> "$freeRemaining of $FREE_PICKUP_WORKING_DAYS free working day(s) remaining for pickup"
        }
        return PickupDeadlineStatus(
            workingDaysElapsed = elapsed,
            freeWorkingDaysRemaining = freeRemaining,
            inAdditionalGracePeriod = inGrace,
            graceDaysRemaining = graceRemaining,
            shouldAutoCancel = expired,
            applicableLateFeeNaira = fee,
            summaryText = summary
        )
    }
}
