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
    val createdAt: Long = System.currentTimeMillis(),
    val holdingFeeCaptured: Boolean = false,
    val holdingFeeCapturedAtMillis: Long = 0L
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
                        put("holdingFeeCaptured", b.holdingFeeCaptured)
                        put("holdingFeeCapturedAtMillis", b.holdingFeeCapturedAtMillis)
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
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        holdingFeeCaptured = o.optBoolean("holdingFeeCaptured", false),
                        holdingFeeCapturedAtMillis = o.optLong("holdingFeeCapturedAtMillis", 0L)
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
    val summaryText: String,
    val isPaymentOnArrival: Boolean = true,
    val shouldCaptureHoldingFee: Boolean = false
)

object PickupStationPolicy {
    const val FREE_PICKUP_WORKING_DAYS = 5
    const val ADDITIONAL_GRACE_WORKING_DAYS = 3
    const val TOTAL_PICKUP_WORKING_DAYS = FREE_PICKUP_WORKING_DAYS + ADDITIONAL_GRACE_WORKING_DAYS
    const val DEFAULT_LATE_PICKUP_FEE_NAIRA = 1500.0
    const val RETURN_ELIGIBLE_HOURS = 24
    const val RETURN_RESOLUTION_DAYS = 7
    const val RETURN_RESOLUTION_WORKING_DAYS = 7
    const val SEVEN_DAYS_REFUND_WINDOW_MS = 7L * 86_400_000L
    const val TWENTY_FOUR_HOURS_RETURN_MS = 24L * 3_600_000L
    const val LOCAL_ARRIVAL_WORKING_DAYS = 14

    val CONDITIONS_RULES: List<String> = listOf(
        "Present a Valid & verifiable Shoppapp Order Package ID at the pickup station before payment and collection.",
        "Payment at Shoppapp pickup stations is exclusively via a Paystack one-time dedicated account generated uniquely for each packaged Order ID. Multi-batch arrivals generate separate Order IDs & separate one-time accounts.",
        "Pay before inspection: Customer pays via Paystack-enabled merchant / bank transfer first; once confirmed by the Shoppapp in-house pickup agent, the parcel is handed over for physical inspection & testing.",
        "Pickup window is 5 working days with daily countdown alerts. For Payment on Arrival customers, after 5 working days an extra 3-day window triggers with automatic capture of the Admin-configured holding fee before cancellation. For Instant Payment Online customers, unpicked orders are automatically cancelled right after 5 working days ('Order Cancelled, reorder products')."
    )

    const val RETURN_POLICY_ENFORCEMENT_MANDATE: String =
        "ONLY ON THE BASIS OF BREACH OF AGREEMENT TO COMPLY TO THIS SHOPPAPP RETURN POLICY RULES AND SECTION (B) OF THIS POLICY SHALL SHOPPAPP ADMIN INITIATE UNFREEZE/RELEASE OF FROZEN FUNDS. OUTSIDE OF THIS, SECTION (A) RULE SHALL BE APPLIED AT DEFAULT."

    val RETURN_POLICY_RULES: List<String> = listOf(
        "(a) 7-Day Verified Refund Default Rule: Refund for all verified refund requests that comply with the Shoppapp Return Policy will be made within 7 days from the time of refund request.",
        "(b) Customer Minor-Issue Acceptance & Unfreeze/Release: If a customer sees the issue raised in the delivered product and considers it a minor issue and wishes to accept the product after contacting the Shoppapp Admin for explanations and gets satisfied with the reasons expressed by Shoppapp Admin, the customer willingly declares to permit automatic unfreezing of fund and release via the UNFREEZE/RELEASE button and Paystack 4-digit confirmation PIN.",
        "(c) Exact Delivered Product Image / Screenshot Requirement: Customer must attach a downloaded image of the delivered product or a screenshot image of the product. When the customer attaches and uploads another image other than the exact image or screenshot image of the delivered product, upload is rejected ('wrong image upload') and Shoppapp Admin will be compelled to reject the refund request and immediately demand Paystack to unfreeze/release the fund and complete Shoppapp/Partner split process.",
        "(d) Invalid / Customer-Caused Reasons Decline: When Admin declines customer refund request after verifying customer reasons for refund request and finds it unrelated to the outlined reasons listed in the Return Policy (physical damage by transportation, order discrepancy, or product malfunction) — such as physical damage caused by customer, wrong handling, or wrong usage — Admin initiates Paystack UNFREEZE/RELEASE with 4-digit PIN verification to complete Shoppapp/Partner split.",
        "(e) 24-Hour Request & Pickup Station Return Rule: Every product refund request must be made within 24 hours, within which the affected product shall be returned back to the Shoppapp Pickup Station where the product was delivered from. Failure to comply to this policy rule will attract immediate demand by Shoppapp Admin to unfreeze/release the fund and complete Shoppapp/Partner split process.",
        RETURN_POLICY_ENFORCEMENT_MANDATE
    )

    val GENERAL_POLICY_CLAUSES: List<String> = listOf(
        "1. Account, Privacy & Paystack PCI-DSS Security: Shoppapp collects only information required for order fulfillment and payment verification via Paystack. Card numbers, CVVs, and PINs are processed strictly inside Paystack's PCI-DSS Level 1 encrypted portal.",
        "2. 1-Hour Modification & Inspection Window: Order substitutions and cancellations close 1 hour after submission. Upon delivery/collection, a 1-hour Paystack escrow lock/inspection timer applies unless frozen by a Refund Request.",
        "3. Pickup Station & Payment on Arrival Rules: Valid Order Package IDs and verified 4-digit Paystack PINs confirm collection. Uncollected Pickup Station items follow the 5-working-day free hold (+3 working days POA holding fee) policy.",
        "4. Updated Shoppapp Return & Refund Policy (7-Day Refund • 24-Hour Pickup Return): All verified, compliant refund claims settle within 7 days (Section a). Refunds require exact delivered product image/screenshot proof (Section c) and return to the originating Pickup Station within 24 hours (Section e). Mutual minor-issue unfreezing (Section b) or Admin breach decline (Sections c, d, e) triggers Paystack 4-digit PIN UNFREEZE/RELEASE."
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

    fun addWorkingDays(startMillis: Long, workingDays: Int): Long {
        val baseMillis = if (startMillis > 0L) startMillis else System.currentTimeMillis()
        val tz = TimeZone.getTimeZone("Africa/Lagos")
        val cal = Calendar.getInstance(tz).apply {
            timeInMillis = baseMillis
        }
        var remaining = workingDays.coerceAtLeast(0)
        while (remaining > 0) {
            cal.add(Calendar.DAY_OF_MONTH, 1)
            val dow = cal.get(Calendar.DAY_OF_WEEK)
            if (dow != Calendar.SATURDAY && dow != Calendar.SUNDAY) {
                remaining--
            }
        }
        return cal.timeInMillis
    }

    fun addOneMonth(startMillis: Long): Long {
        val baseMillis = if (startMillis > 0L) startMillis else System.currentTimeMillis()
        val tz = TimeZone.getTimeZone("Africa/Lagos")
        return Calendar.getInstance(tz).apply {
            timeInMillis = baseMillis
            add(Calendar.MONTH, 1)
        }.timeInMillis
    }

    fun evaluateDeadline(
        batch: OrderPickupBatch,
        nowMillis: Long,
        adminLateFeeNaira: Double,
        isPaymentOnArrival: Boolean = true
    ): PickupDeadlineStatus {
        if (batch.milestoneStage == PickupMilestoneStage.PAID_AND_COLLECTED) {
            return PickupDeadlineStatus(
                workingDaysElapsed = 0,
                freeWorkingDaysRemaining = 0,
                inAdditionalGracePeriod = false,
                graceDaysRemaining = 0,
                shouldAutoCancel = false,
                applicableLateFeeNaira = batch.lateFeeAppliedNaira,
                summaryText = "Paid & Collected",
                isPaymentOnArrival = isPaymentOnArrival,
                shouldCaptureHoldingFee = false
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
                summaryText = "Order Cancelled, reorder products",
                isPaymentOnArrival = isPaymentOnArrival,
                shouldCaptureHoldingFee = false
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
                graceDaysRemaining = if (isPaymentOnArrival) ADDITIONAL_GRACE_WORKING_DAYS else 0,
                shouldAutoCancel = false,
                applicableLateFeeNaira = 0.0,
                summaryText = batch.milestoneStage.label,
                isPaymentOnArrival = isPaymentOnArrival,
                shouldCaptureHoldingFee = false
            )
        }

        val elapsed = countWorkingDaysElapsed(batch.arrivedStationAtMillis, nowMillis)
        val freeRemaining = (FREE_PICKUP_WORKING_DAYS - elapsed).coerceAtLeast(0)

        if (!isPaymentOnArrival) {
            // Instant payment online orders do NOT get the 3-day holding fee grace window;
            // they are automatically cancelled right after 5 working days if unpicked.
            val expiredOnline = elapsed >= FREE_PICKUP_WORKING_DAYS && !batch.isPaystackConfirmedByAgent
            val onlineSummary = if (expiredOnline) {
                "5 working days pickup window elapsed • Order Cancelled, reorder products"
            } else {
                "$freeRemaining of $FREE_PICKUP_WORKING_DAYS working day(s) remaining (Instant Online Payment)"
            }
            return PickupDeadlineStatus(
                workingDaysElapsed = elapsed,
                freeWorkingDaysRemaining = freeRemaining,
                inAdditionalGracePeriod = false,
                graceDaysRemaining = 0,
                shouldAutoCancel = expiredOnline,
                applicableLateFeeNaira = 0.0,
                summaryText = onlineSummary,
                isPaymentOnArrival = false,
                shouldCaptureHoldingFee = false
            )
        }

        val inGrace = elapsed in FREE_PICKUP_WORKING_DAYS until TOTAL_PICKUP_WORKING_DAYS
        val graceRemaining = if (inGrace) (TOTAL_PICKUP_WORKING_DAYS - elapsed).coerceAtLeast(1) else 0
        val expired = elapsed >= TOTAL_PICKUP_WORKING_DAYS && !batch.isPaystackConfirmedByAgent
        val fee = if ((elapsed >= FREE_PICKUP_WORKING_DAYS) && !batch.isPaystackConfirmedByAgent) {
            adminLateFeeNaira.coerceAtLeast(0.0)
        } else {
            batch.lateFeeAppliedNaira
        }
        val shouldCapture = inGrace && !batch.isPaystackConfirmedByAgent && !batch.holdingFeeCaptured && fee > 0.0
        val summary = when {
            expired -> "Pickup deadline elapsed (5+3 working days) • Order Cancelled, reorder products"
            inGrace -> "Extra 3-Day Window: $graceRemaining of $ADDITIONAL_GRACE_WORKING_DAYS day(s) left (Holding Fee Captured)"
            else -> "$freeRemaining of $FREE_PICKUP_WORKING_DAYS free working day(s) remaining for pickup"
        }
        return PickupDeadlineStatus(
            workingDaysElapsed = elapsed,
            freeWorkingDaysRemaining = freeRemaining,
            inAdditionalGracePeriod = inGrace,
            graceDaysRemaining = graceRemaining,
            shouldAutoCancel = expired,
            applicableLateFeeNaira = fee,
            summaryText = summary,
            isPaymentOnArrival = true,
            shouldCaptureHoldingFee = shouldCapture
        )
    }
}

data class OrderArrivalEstimate(
    val sourcingOrigin: ProductSourcingOrigin,
    val sourcingLabel: String,
    val arrivalWindowSummary: String,
    val estimatedLatestDateMillis: Long,
    val formattedDeadlineDate: String
)

object OrderArrivalEstimator {
    fun resolveArrivalEstimate(
        order: Order,
        catalogProducts: List<Product> = emptyList()
    ): OrderArrivalEstimate {
        val explicitOverseas = order.sourcingOrigin == ProductSourcingOrigin.OVERSEAS_SOURCED ||
            order.itemsSummary.contains("[Sourcing:OVERSEAS_SOURCED]", ignoreCase = true) ||
            order.verificationNote.contains("Overseas Sourced", ignoreCase = true)
        val explicitMixed = order.itemsSummary.contains("[Sourcing:MIXED", ignoreCase = true)

        val resolvedOrigin = when {
            explicitOverseas -> ProductSourcingOrigin.OVERSEAS_SOURCED
            catalogProducts.isNotEmpty() -> {
                val matchedOverseas = catalogProducts.any { p ->
                    p.sourcingOrigin == ProductSourcingOrigin.OVERSEAS_SOURCED &&
                        order.itemsSummary.contains(p.title, ignoreCase = true)
                }
                if (matchedOverseas) ProductSourcingOrigin.OVERSEAS_SOURCED else order.sourcingOrigin
            }
            else -> order.sourcingOrigin
        }

        val dateFmt = java.text.SimpleDateFormat("EEE, dd MMM yyyy", java.util.Locale.ENGLISH).apply {
            timeZone = TimeZone.getTimeZone("Africa/Lagos")
        }
        val baseCreatedAt = if (order.createdAt > 0L) order.createdAt else System.currentTimeMillis()
        val localDeadlineMs = PickupStationPolicy.addWorkingDays(baseCreatedAt, PickupStationPolicy.LOCAL_ARRIVAL_WORKING_DAYS)
        val overseasDeadlineMs = PickupStationPolicy.addOneMonth(baseCreatedAt)
        val localDateStr = dateFmt.format(java.util.Date(localDeadlineMs))
        val overseasDateStr = dateFmt.format(java.util.Date(overseasDeadlineMs))

        return if (resolvedOrigin == ProductSourcingOrigin.OVERSEAS_SOURCED) {
            val summary = if (explicitMixed) {
                "Local: Within 14 working days (By $localDateStr) • Overseas: Within 1 month (By $overseasDateStr)"
            } else {
                "Within 1 month from order submission (By $overseasDateStr)"
            }
            OrderArrivalEstimate(
                sourcingOrigin = ProductSourcingOrigin.OVERSEAS_SOURCED,
                sourcingLabel = if (explicitMixed) "Mixed (Local & Overseas)" else ProductSourcingOrigin.OVERSEAS_SOURCED.label,
                arrivalWindowSummary = summary,
                estimatedLatestDateMillis = overseasDeadlineMs,
                formattedDeadlineDate = overseasDateStr
            )
        } else {
            OrderArrivalEstimate(
                sourcingOrigin = ProductSourcingOrigin.LOCAL_SOURCED,
                sourcingLabel = ProductSourcingOrigin.LOCAL_SOURCED.label,
                arrivalWindowSummary = "Within 14 working days from order submission (By $localDateStr)",
                estimatedLatestDateMillis = localDeadlineMs,
                formattedDeadlineDate = localDateStr
            )
        }
    }
}
