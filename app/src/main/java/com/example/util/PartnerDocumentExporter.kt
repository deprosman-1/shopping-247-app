package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.model.AdminBargainConfig
import com.example.data.model.PartnerFolderTransaction
import com.example.data.model.PartnerOrganization
import com.example.data.model.PartnerTransactionType
import com.example.data.model.Product
import com.example.data.model.SalesReportPeriod
import com.example.data.model.StoreProfileConfig
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PartnerDocumentExporter {

    private fun nairaFormatter(): NumberFormat =
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply {
            maximumFractionDigits = 0
        }

    private fun drawSerializedSignature(
        canvas: android.graphics.Canvas,
        strokesData: String,
        left: Float,
        top: Float,
        width: Float,
        height: Float
    ) {
        if (strokesData.isBlank()) return
        val sigPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            strokeWidth = 2f
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            isAntiAlias = true
        }
        strokesData.split(";").forEach { stroke ->
            val pts = stroke.split(",").mapNotNull { token ->
                val xy = token.split(":")
                if (xy.size == 2) {
                    val nx = xy[0].toFloatOrNull()
                    val ny = xy[1].toFloatOrNull()
                    if (nx != null && ny != null) nx to ny else null
                } else null
            }
            if (pts.size >= 2) {
                val path = Path()
                path.moveTo(left + pts[0].first * width, top + pts[0].second * height)
                for (i in 1 until pts.size) {
                    path.lineTo(left + pts[i].first * width, top + pts[i].second * height)
                }
                canvas.drawPath(path, sigPaint)
            }
        }
    }

    fun writePartnerMouPdf(
        outputStream: OutputStream,
        partner: PartnerOrganization,
        storeProfile: StoreProfileConfig,
        adminBargainConfig: AdminBargainConfig? = null
    ) {
        val buffer = java.io.ByteArrayOutputStream()
        val richOk = try {
            writeRichPartnerMouPdfWithAndroidFramework(buffer, partner, storeProfile, adminBargainConfig)
            buffer.size() > 20
        } catch (_: Throwable) {
            false
        }
        if (richOk) {
            outputStream.write(buffer.toByteArray())
        } else {
            writeFallbackPlainMouPdf14(outputStream, partner, storeProfile, adminBargainConfig)
        }
    }

    private fun writeFallbackPlainMouPdf14(
        outputStream: OutputStream,
        partner: PartnerOrganization,
        storeProfile: StoreProfileConfig,
        adminBargainConfig: AdminBargainConfig? = null
    ) {
        val naira = nairaFormatter()
        val cfg = adminBargainConfig ?: AdminBargainConfig()
        val minB = minOf(cfg.minBargainDeductibleAmount, cfg.maxBargainDeductibleAmount).coerceAtLeast(0.0).toInt()
        val maxB = maxOf(cfg.minBargainDeductibleAmount, cfg.maxBargainDeductibleAmount).coerceAtLeast(minB.toDouble()).toInt()
        val stepB = cfg.bargainStepAmount.coerceAtLeast(1.0).toInt()
        val bargainClauseText = if (partner.bargainAgreed) {
            "Bargain Rule: AGREED - Bracket N$minB to N$maxB (step N$stepB); instant approval inside, N$minB kind offer outside."
        } else {
            "Bargain Rule: DECLINED (Admin bracket N$minB to N$maxB, step N$stepB, N$minB kind offer does not apply)."
        }
        val storeTitle = storeProfile.storeName.ifBlank { "Shoppapp" }.uppercase()
        val lines = listOf(
            "$storeTitle - MEMORANDUM OF UNDERSTANDING (PARTNERSHIP)",
            "Partner ID: ${partner.id} | Status: ${partner.status.label}",
            "1. PARTIES & NEXT OF KIN DETAILS",
            "Platform Host: ${storeProfile.storeName} (${storeProfile.phoneNumber.ifBlank { "Official Store" }})",
            "Partner Organisation: ${partner.businessName}",
            "Partner Owner: ${partner.ownerName} (${partner.ownerPhone})",
            "Business Address: ${partner.businessAddress}",
            "Next of Kin Name: ${partner.nextOfKinName.ifBlank { "-" }}",
            "Next of Kin Gender: ${partner.nextOfKinGender.ifBlank { "-" }}",
            "Next of Kin Phone(s): ${partner.nextOfKinPhone.ifBlank { "-" }}",
            "2. COMMERCIAL & HOSTING TERMS",
            "Category: ${partner.primaryCategory} | Date: ${partner.agreementDate}",
            "Hosting Duration: ${partner.hostingDuration} | Monthly Fee: ${naira.format(partner.monthlyHostingPayment)}",
            "Commission: ${String.format(Locale.US, "%.1f", partner.stipulatedCommissionPercent)}% per product sold",
            bargainClauseText,
            "Settlement Bank: ${partner.verifiedBusinessBankName.ifBlank { partner.paystackBankCode.ifBlank { "Official Business Bank" } }} | Acct: ${partner.paystackAccountNumber} (${partner.paystackAccountName.ifBlank { partner.businessName }})",
            "Sec 5.1 Official Business Account & N100,000 Residual Balance: Verifiable official business bank account holding >= N100,000.00 min residual balance.",
            "Sec 5.2 Automated Paystack Hosting Debit: Paystack auto-debits Monthly Hosting Fee from Partner business account into Admin official account on the 1st of every new hosting month.",
            "Sec 5.3 Catalog Pause & Lock on Insufficient Funds: Insufficient funds on Day 1 triggers immediate CATALOG LOCKED - HOSTING FEE UNPAID until credited and deducted.",
            "Sec 5.4 Escrow Freeze & Customer-First Refund: 1-hr inspection window freezes immediately on Customer Request Refund (7-day SLA; 24h pickup station return rules a-e); winning claims pay Customer FIRST & forfeit split commissions. Admin may only initiate UNFREEZE/RELEASE on policy breach (c/d/e) or customer Section (b) consent.",
            "Sec 5.5 Offline Sales: Use 'Mark Offline Sale as Sold' cleanly; unremoved items trigger 'Not Removed from Catalog' MOU warning/hold.",
            "3. PARTY SIGNATORIES & LEGAL PRACTITIONER ATTESTATION",
            "Partner Signature: ${partner.partnerSignatureName.ifBlank { partner.ownerName }} (Terms Accepted: ${if (partner.mouTermsAccepted) "YES" else "NO"})",
            "Admin Counter-Signature: ${partner.adminCounterSignatureName.ifBlank { "Pending Admin Counter-Signature" }}",
            "Admin Legal Practitioner: ${partner.adminLegalPractitionerName.ifBlank { "Pending" }} (${partner.adminLegalPractitionerRank.ifBlank { "-" }}) | ${partner.adminLegalPractitionerSignedDate} ${partner.adminLegalPractitionerSignedTime}",
            "Partner Legal Practitioner: ${partner.partnerLegalPractitionerName.ifBlank { "Pending" }} (${partner.partnerLegalPractitionerRank.ifBlank { "-" }}) | ${partner.partnerLegalPractitionerSignedDate} ${partner.partnerLegalPractitionerSignedTime}"
        )
        fun escPdf(s: String): String = s
            .replace("\\", "\\\\")
            .replace("(", "\\(")
            .replace(")", "\\)")
            .replace(Regex("[^\\x20-\\x7E]"), " ")

        val contentBuilder = StringBuilder("BT\n/F1 11 Tf\n40 790 Td\n16 TL\n")
        lines.forEachIndexed { idx, line ->
            if (idx == 0) {
                contentBuilder.append("(${escPdf(line)}) Tj\n")
            } else {
                contentBuilder.append("T* (${escPdf(line)}) Tj\n")
            }
        }
        contentBuilder.append("ET\n")
        val streamBytes = contentBuilder.toString().toByteArray(Charsets.US_ASCII)

        val objs = listOf(
            "1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n",
            "2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj\n",
            "3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >> endobj\n",
            "4 0 obj << /Length ${streamBytes.size} >>\nstream\n${String(streamBytes, Charsets.US_ASCII)}endstream\nendobj\n",
            "5 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica >> endobj\n"
        )
        val sb = StringBuilder("%PDF-1.4\n")
        val offsets = mutableListOf<Int>()
        for (o in objs) {
            offsets.add(sb.length)
            sb.append(o)
        }
        val xrefPos = sb.length
        sb.append("xref\n0 ${objs.size + 1}\n0000000000 65535 f \n")
        for (off in offsets) {
            sb.append(String.format(Locale.US, "%010d 00000 n \n", off))
        }
        sb.append("trailer << /Size ${objs.size + 1} /Root 1 0 R >>\nstartxref\n$xrefPos\n%%EOF\n")
        outputStream.write(sb.toString().toByteArray(Charsets.US_ASCII))
    }

    private fun writeRichPartnerMouPdfWithAndroidFramework(
        outputStream: OutputStream,
        partner: PartnerOrganization,
        storeProfile: StoreProfileConfig,
        adminBargainConfig: AdminBargainConfig? = null
    ) {
        val doc = PdfDocument()
        try {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val canvas = page.canvas
        val naira = nairaFormatter()

        val headerPaint = Paint().apply { color = Color.parseColor("#052E16") }
        canvas.drawRect(0f, 0f, 595f, 110f, headerPaint)

        val goldPaint = Paint().apply {
            color = Color.parseColor("#F59E0B")
            textSize = 19f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val whitePaint = Paint().apply {
            color = Color.WHITE
            textSize = 11f
            isAntiAlias = true
        }
        canvas.drawText(storeProfile.storeName.uppercase(), 36f, 42f, goldPaint)
        canvas.drawText("MEMORANDUM OF UNDERSTANDING (PRODUCT HOSTING & SALES PARTNERSHIP)", 36f, 64f, whitePaint)
        canvas.drawText("Partner ID: ${partner.id}  |  Status: ${partner.status.label}", 36f, 84f, whitePaint)

        val sectionPaint = Paint().apply {
            color = Color.parseColor("#065F46")
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val labelPaint = Paint().apply {
            color = Color.parseColor("#4B5563")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val valuePaint = Paint().apply {
            color = Color.parseColor("#111827")
            textSize = 11f
            isAntiAlias = true
        }
        val linePaint = Paint().apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 1f }

        var y = 134f
        fun drawRow(label: String, value: String) {
            canvas.drawText(label, 36f, y, labelPaint)
            canvas.drawText(value.ifBlank { "-" }.take(58), 230f, y, valuePaint)
            y += 17.5f
        }

        canvas.drawText("1. PARTIES & NEXT OF KIN DETAILS", 36f, y, sectionPaint); y += 16f
        drawRow("Platform Host:", "${storeProfile.storeName} (${storeProfile.phoneNumber.ifBlank { "Official Store" }})")
        drawRow("Partner Organisation:", partner.businessName)
        drawRow("Partner Owner:", partner.ownerName)
        drawRow("Partner Phone:", partner.ownerPhone)
        drawRow("Business Address:", partner.businessAddress)
        drawRow("Next of Kin Name:", partner.nextOfKinName)
        drawRow("Next of Kin Gender:", partner.nextOfKinGender)
        drawRow("Next of Kin Phone(s):", partner.nextOfKinPhone)

        y += 6f; canvas.drawLine(36f, y, 559f, y, linePaint); y += 22f
        canvas.drawText("2. COMMERCIAL & HOSTING TERMS", 36f, y, sectionPaint); y += 18f
        drawRow("Designated Category:", partner.primaryCategory)
        drawRow("Agreement Date:", partner.agreementDate)
        drawRow("Duration of Hosting:", partner.hostingDuration)
        drawRow("Agreed Qty / Period:", "${partner.agreedQuantityPerPeriod} units (${partner.periodUnit.label})")
        drawRow("Monthly Hosting Fee:", naira.format(partner.monthlyHostingPayment))
        drawRow("Stipulated Commission:", "${String.format(Locale.US, "%.1f", partner.stipulatedCommissionPercent)}% per product sold (Editable per item)")

        y += 6f; canvas.drawLine(36f, y, 559f, y, linePaint); y += 22f
        canvas.drawText("3. VERIFIED CONVENTIONAL BUSINESS BANK SETTLEMENT ACCOUNT", 36f, y, sectionPaint); y += 18f
        val bankLabel = partner.verifiedBusinessBankName.ifBlank {
            com.example.data.remote.PaystackGatewayService.SUPPORTED_NIGERIAN_SETTLEMENT_BANKS
                .find { it.code == partner.paystackBankCode }?.name ?: partner.paystackBankCode.ifBlank { "Conventional Nigerian Bank" }
        }
        val acctNumDisplay = partner.paystackAccountNumber.ifBlank { partner.opayAccountNumber.ifBlank { "Pending Verification" } }
        val acctNameDisplay = partner.paystackAccountName.ifBlank { partner.businessName }
        drawRow("Settlement Bank:", "$bankLabel (${if (partner.isBusinessAccountVerified) "Verified Corporate" else "Pending Auth"})")
        drawRow("Business Account:", "$acctNumDisplay ($acctNameDisplay)")

        y += 8f; canvas.drawLine(36f, y, 559f, y, linePaint); y += 22f
        canvas.drawText("4. WORKFLOW, AUTOMATED SPLIT & CONTRACT LIFECYCLE CLAUSES", 36f, y, sectionPaint); y += 16f
        val clausePaint = Paint().apply { color = Color.parseColor("#111827"); textSize = 9.0f; isAntiAlias = true }
        val cfg = adminBargainConfig ?: AdminBargainConfig()
        val minB = minOf(cfg.minBargainDeductibleAmount, cfg.maxBargainDeductibleAmount).coerceAtLeast(0.0)
        val maxB = maxOf(cfg.minBargainDeductibleAmount, cfg.maxBargainDeductibleAmount).coerceAtLeast(minB)
        val stepB = cfg.bargainStepAmount.coerceAtLeast(1.0)
        val bargainClauses = if (partner.bargainAgreed) {
            listOf(
                "g) Price Bargain Rule (AGREED): Bracket ${naira.format(minB)}-${naira.format(maxB)} (step ${naira.format(stepB)}).",
                "   Instant approval for proposals in bracket; ${naira.format(minB)} kind offer for offers outside bracket."
            )
        } else {
            listOf(
                "g) Price Bargain Rule (DECLINED): Active bracket ${naira.format(minB)}-${naira.format(maxB)} (step ${naira.format(stepB)})",
                "   does not apply to this partner's hosted products unless enabled later in MOU."
            )
        }
        val clauses = listOf(
            "a) Partner uploads products & images strictly to Admin Control Room; verified items sync to Cloud.",
            "b) Automated Split: On customer payment, Shoppapp % deducts automatically; balance credits Partner.",
            "5.1 Official Business Account & N100,000.00 Residual Balance: Partner must maintain a verifiable official",
            "    business bank account with a minimum residual balance of N100,000.00 for Monthly Hosting debits.",
            "5.2 Automated Paystack Hosting Debit: Paystack auto-debits Monthly Hosting Fee & transfers to Admin",
            "    official account on the 1st day of every new hosting month.",
            "5.3 Catalog Lock on Unpaid Fee: On insufficient funds/failed Day-1 debit, Admin immediately enforces",
            "    'CATALOG LOCKED - HOSTING FEE UNPAID' until Partner funds account and Paystack completes transfer.",
            "5.4 Paystack Escrow Freeze, 7-Day Refund & 24-Hour Pickup Return: Compliant refund claims with exact",
            "    product image settle within 7 days (Section a, Customer-first; 24h pickup station return Section e).",
            "    Only policy breach (Sections c/d/e) or Section (b) customer consent triggers 4-digit PIN UNFREEZE.",
            "5.5 Offline Sales & 'Not Removed from Catalog': Partner uses 'Mark Offline Sale as Sold' to deduct stock;",
            "    unremoved offline sales trigger 'Not Removed from Catalog' MOU warning/payout hold."
        ) + bargainClauses
        clauses.forEach { clause ->
            canvas.drawText(clause.take(102), 36f, y, clausePaint)
            y += 11.2f
        }

        val footerPaint = Paint().apply { color = Color.parseColor("#6B7280"); textSize = 9f; isAntiAlias = true }
        val boxPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawText("Official Partnership Agreement Document (Page 1) • ${storeProfile.storeName}", 36f, 820f, footerPaint)
        doc.finishPage(page)

        // Page 2: Execution Blocks + Two-Column Legal Practitioner Attestation
        val page2 = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 2).create())
        val c2 = page2.canvas
        var y2 = 48f
        c2.drawText("5. EXECUTION & PARTY SIGNATURES", 36f, y2, sectionPaint); y2 += 16f

        c2.drawRect(36f, y2, 282f, y2 + 115f, boxPaint)
        c2.drawText("PARTNERING BUSINESS OWNER", 44f, y2 + 18f, labelPaint)
        drawSerializedSignature(c2, partner.partnerSignatureStrokes, 44f, y2 + 26f, 224f, 54f)
        c2.drawText("Name: ${partner.partnerSignatureName.ifBlank { partner.ownerName }}", 44f, y2 + 95f, valuePaint)
        c2.drawText("Date: ${partner.agreementDate}", 44f, y2 + 108f, labelPaint)

        c2.drawRect(310f, y2, 559f, y2 + 115f, boxPaint)
        c2.drawText("FOR: ${storeProfile.storeName.uppercase()} (ADMIN)", 318f, y2 + 18f, labelPaint)
        drawSerializedSignature(c2, partner.adminCounterSignatureStrokes, 318f, y2 + 26f, 228f, 54f)
        val adminLabel = if (partner.adminCounterSignatureName.isNotBlank()) {
            "Name: ${partner.adminCounterSignatureName}"
        } else {
            "Pending Admin Counter-Signature"
        }
        c2.drawText(adminLabel, 318f, y2 + 95f, valuePaint)
        val adminDt = if (partner.adminSignedAt > 0L) SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(partner.adminSignedAt)) else "Pending"
        c2.drawText("Signed: $adminDt", 318f, y2 + 108f, labelPaint)

        y2 += 142f
        c2.drawText("6. LEGAL PRACTITIONER ATTESTATION BLOCK", 36f, y2, sectionPaint); y2 += 18f

        // Column 1: Admin's Legal Practitioner
        c2.drawRect(36f, y2, 282f, y2 + 185f, boxPaint)
        c2.drawText("ADMIN'S LEGAL PRACTITIONER", 44f, y2 + 18f, labelPaint)
        c2.drawText("Name: ${partner.adminLegalPractitionerName.ifBlank { "________________________" }.take(28)}", 44f, y2 + 40f, valuePaint)
        c2.drawText("Rank/Title: ${partner.adminLegalPractitionerRank.ifBlank { "____________________" }.take(26)}", 44f, y2 + 60f, valuePaint)
        c2.drawText("Signature:", 44f, y2 + 80f, labelPaint)
        drawSerializedSignature(c2, partner.adminLegalPractitionerSignatureStrokes, 44f, y2 + 86f, 220f, 48f)
        c2.drawLine(44f, y2 + 136f, 270f, y2 + 136f, linePaint)
        c2.drawText("Time: ${partner.adminLegalPractitionerSignedTime.ifBlank { "__________" }}", 44f, y2 + 154f, valuePaint)
        c2.drawText("Date: ${partner.adminLegalPractitionerSignedDate.ifBlank { "____________" }}", 44f, y2 + 172f, valuePaint)

        // Column 2: Partner's Legal Practitioner
        c2.drawRect(310f, y2, 559f, y2 + 185f, boxPaint)
        c2.drawText("PARTNER'S LEGAL PRACTITIONER", 318f, y2 + 18f, labelPaint)
        c2.drawText("Name: ${partner.partnerLegalPractitionerName.ifBlank { "________________________" }.take(28)}", 318f, y2 + 40f, valuePaint)
        c2.drawText("Rank/Title: ${partner.partnerLegalPractitionerRank.ifBlank { "____________________" }.take(26)}", 318f, y2 + 60f, valuePaint)
        c2.drawText("Signature:", 318f, y2 + 80f, labelPaint)
        drawSerializedSignature(c2, partner.partnerLegalPractitionerSignatureStrokes, 318f, y2 + 86f, 220f, 48f)
        c2.drawLine(318f, y2 + 136f, 545f, y2 + 136f, linePaint)
        c2.drawText("Time: ${partner.partnerLegalPractitionerSignedTime.ifBlank { "__________" }}", 318f, y2 + 154f, valuePaint)
        c2.drawText("Date: ${partner.partnerLegalPractitionerSignedDate.ifBlank { "____________" }}", 318f, y2 + 172f, valuePaint)

        c2.drawText("Official Partnership Agreement Document (Page 2 • Legal Attestation) • ${storeProfile.storeName}", 36f, 812f, footerPaint)
        doc.finishPage(page2)
        doc.writeTo(outputStream)
        } finally {
            try { doc.close() } catch (_: Throwable) {}
        }
    }

    fun sharePartnerMouPdf(
        context: Context,
        partner: PartnerOrganization,
        storeProfile: StoreProfileConfig,
        adminBargainConfig: AdminBargainConfig? = null
    ) {
        try {
            val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
            val safeName = partner.id.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val file = File(dir, "${safeName}_MOU.pdf")
            FileOutputStream(file).use { out -> writePartnerMouPdf(out, partner, storeProfile, adminBargainConfig) }
            val uri = FileProvider.getUriForFile(context, "com.aistudio.deprosboutique.kqwmxp.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "${storeProfile.storeName} & ${partner.businessName} MOU (${partner.id})")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Signed MOU PDF"))
        } catch (_: Exception) {
            Toast.makeText(context, "Could not share MOU PDF.", Toast.LENGTH_SHORT).show()
        }
    }

    fun buildSalesAndStockReportText(
        partner: PartnerOrganization,
        period: SalesReportPeriod,
        partnerProducts: List<Product>,
        transactions: List<PartnerFolderTransaction>,
        storeProfile: StoreProfileConfig
    ): String {
        val naira = nairaFormatter()
        val nowMs = System.currentTimeMillis()
        val cutoffMs = nowMs - (period.lookbackDays * 24L * 60L * 60L * 1000L)
        val periodSales = transactions
            .filter {
                (it.type == PartnerTransactionType.ORDER_CONFIRMED_SALE ||
                    it.type == PartnerTransactionType.CUSTOMER_ORDER_PAYMENT_ALERT) &&
                    it.timestamp >= cutoffMs
            }
            .groupBy { it.orderId.ifBlank { it.id } }
            .values
            .map { group ->
                group.firstOrNull { it.type == PartnerTransactionType.ORDER_CONFIRMED_SALE } ?: group.first()
            }
        val offlineSales = transactions.filter {
            it.type == PartnerTransactionType.PARTNER_OFFLINE_SALE_REMOVAL && it.timestamp >= cutoffMs
        }
        val grossRevenue = periodSales.sumOf { it.grossAmount } + offlineSales.sumOf { it.grossAmount }
        val totalCommissionProfit = periodSales.sumOf { it.commissionProfitAmount } + offlineSales.sumOf { it.commissionProfitAmount }
        val totalPartnerNet = periodSales.sumOf { it.partnerNetAmount } + offlineSales.sumOf { it.partnerNetAmount }
        val totalUnitsSold = periodSales.sumOf { it.quantity }
        val totalOfflineUnits = offlineSales.sumOf { it.quantity }
        val totalStockRemaining = partnerProducts.sumOf { it.stockQuantity }
        val generatedDate = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(nowMs))

        val sb = StringBuilder()
        sb.appendLine("*${storeProfile.storeName.uppercase()} — ${period.label.uppercase()}*")
        sb.appendLine("*Partner Folder:* ${partner.businessName} (${partner.id})")
        sb.appendLine("*Generated:* $generatedDate")
        sb.appendLine("*Category:* ${partner.primaryCategory} | *Catalog Lock:* ${if (partner.isCatalogLocked) "LOCKED (Display Only)" else "ACTIVE"}")
        sb.appendLine("")
        sb.appendLine("*FINANCIAL SUMMARY (${period.shortLabel})*")
        sb.appendLine("• Transactions / Alerts: ${periodSales.size}")
        sb.appendLine("• Online Units Sold: $totalUnitsSold | Offline Removals: $totalOfflineUnits")
        sb.appendLine("• Gross Sales Volume: ${naira.format(grossRevenue)}")
        sb.appendLine("• Shoppapp Auto-Deducted % Share: ${naira.format(totalCommissionProfit)}")
        sb.appendLine("• Partner Net Credited: ${naira.format(totalPartnerNet)}")
        sb.appendLine("• Hosting Plan (30-Day Auto-Debit): ${naira.format(partner.monthlyHostingPayment)} (${partner.hostingCyclesBilled} cycles billed | Total: ${naira.format(partner.totalHostingFeesAutoDeducted)})")
        if (partner.totalAccruedOfflinePenalty > 0.0) {
            sb.appendLine("• Accrued Unreported Offline Hosting Penalty: ${naira.format(partner.totalAccruedOfflinePenalty)}")
        }
        sb.appendLine("")
        sb.appendLine("*STOCK BALANCE (${partnerProducts.size} SKUs | $totalStockRemaining units total)*")
        if (partnerProducts.isEmpty()) {
            sb.appendLine("• No live partner SKUs published yet.")
        } else {
            partnerProducts.forEach { p ->
                val flag = when {
                    p.isCatalogLocked || partner.isCatalogLocked -> "LOCKED (${p.stockQuantity} left)"
                    p.stockQuantity <= 0 -> "OUT OF STOCK"
                    else -> "${p.stockQuantity} left"
                }
                sb.appendLine("• ${p.title} (${p.brand}) — $flag @ ${naira.format(p.basePrice)} (${String.format(Locale.US, "%.1f", p.partnerCommissionPercent)}% fee)")
            }
        }
        return sb.toString().trim()
    }

    fun writeSalesReportPdf(
        outputStream: OutputStream,
        partner: PartnerOrganization,
        period: SalesReportPeriod,
        partnerProducts: List<Product>,
        transactions: List<PartnerFolderTransaction>,
        storeProfile: StoreProfileConfig
    ) {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val canvas = page.canvas
        val naira = nairaFormatter()
        val dateFmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())

        val cutoffMs = System.currentTimeMillis() - (period.lookbackDays * 24L * 60L * 60L * 1000L)
        val periodSales = transactions
            .filter {
                (it.type == PartnerTransactionType.ORDER_CONFIRMED_SALE ||
                    it.type == PartnerTransactionType.CUSTOMER_ORDER_PAYMENT_ALERT) &&
                    it.timestamp >= cutoffMs
            }
            .groupBy { it.orderId.ifBlank { it.id } }
            .values
            .map { group ->
                group.firstOrNull { it.type == PartnerTransactionType.ORDER_CONFIRMED_SALE } ?: group.first()
            }

        val headerPaint = Paint().apply { color = Color.parseColor("#065F46") }
        canvas.drawRect(0f, 0f, 595f, 102f, headerPaint)
        val goldPaint = Paint().apply {
            color = Color.parseColor("#F59E0B")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val whitePaint = Paint().apply { color = Color.WHITE; textSize = 11f; isAntiAlias = true }
        canvas.drawText("${storeProfile.storeName.uppercase()} • PARTNER SALES & STOCK REPORT", 32f, 38f, goldPaint)
        canvas.drawText("${period.label}  |  Folder: ${partner.businessName} (${partner.id})", 32f, 60f, whitePaint)
        canvas.drawText("Generated: ${dateFmt.format(Date())}  |  Lock: ${if (partner.isCatalogLocked) "LOCKED" else "ACTIVE"}", 32f, 80f, whitePaint)

        val secPaint = Paint().apply {
            color = Color.parseColor("#065F46")
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply { color = Color.parseColor("#111827"); textSize = 10.5f; isAntiAlias = true }
        val subPaint = Paint().apply { color = Color.parseColor("#4B5563"); textSize = 9.5f; isAntiAlias = true }

        var y = 132f
        val gross = periodSales.sumOf { it.grossAmount }
        val profit = periodSales.sumOf { it.commissionProfitAmount }
        val net = periodSales.sumOf { it.partnerNetAmount }
        val remainingStock = partnerProducts.sumOf { it.stockQuantity }

        canvas.drawText("FINANCIAL & STOCK SUMMARY", 32f, y, secPaint); y += 20f
        canvas.drawText("Sales Orders (${period.shortLabel}): ${periodSales.size}  |  Units Sold: ${periodSales.sumOf { it.quantity }}", 32f, y, bodyPaint); y += 17f
        canvas.drawText("Gross Sales: ${naira.format(gross)}  |  Shoppapp Auto-Split: ${naira.format(profit)}  |  Partner Net: ${naira.format(net)}", 32f, y, bodyPaint); y += 17f
        canvas.drawText("30-Day Hosting: ${naira.format(partner.monthlyHostingPayment)} (${partner.hostingCyclesBilled} cycles billed: ${naira.format(partner.totalHostingFeesAutoDeducted)})  |  Stock: $remainingStock", 32f, y, bodyPaint); y += 24f

        canvas.drawText("RECENT SALES TRANSACTIONS (NO CUSTOMER EMAIL)", 32f, y, secPaint); y += 18f
        if (periodSales.isEmpty()) {
            canvas.drawText("No sales recorded in this ${period.shortLabel.lowercase()} window.", 32f, y, subPaint)
            y += 18f
        } else {
            periodSales.take(12).forEach { txn ->
                if (y < 520f) {
                    val dt = dateFmt.format(Date(txn.timestamp))
                    canvas.drawText("${txn.orderId.ifBlank { txn.id }} • $dt • ${txn.customerName} (${txn.customerPhone})", 32f, y, bodyPaint)
                    y += 14f
                    canvas.drawText("Gross: ${naira.format(txn.grossAmount)} | Shoppapp Profit: ${naira.format(txn.commissionProfitAmount)} | Acct: ${txn.paymentAccount.take(34)}", 42f, y, subPaint)
                    y += 17f
                }
            }
        }

        y += 10f
        canvas.drawText("PRODUCT STOCK BALANCE", 32f, y, secPaint); y += 18f
        if (partnerProducts.isEmpty()) {
            canvas.drawText("No products published in this partner folder yet.", 32f, y, subPaint)
        } else {
            partnerProducts.take(14).forEach { prod ->
                if (y < 790f) {
                    canvas.drawText("• ${prod.title.take(30)} (${prod.category}) | Stock: ${prod.stockQuantity} | Price: ${naira.format(prod.basePrice)} | Fee: ${String.format(Locale.US, "%.1f", prod.partnerCommissionPercent)}%", 32f, y, bodyPaint)
                    y += 16f
                }
            }
        }

        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    fun shareSalesReportPdf(
        context: Context,
        partner: PartnerOrganization,
        period: SalesReportPeriod,
        partnerProducts: List<Product>,
        transactions: List<PartnerFolderTransaction>,
        storeProfile: StoreProfileConfig
    ) {
        try {
            val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
            val safeId = partner.id.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val file = File(dir, "${safeId}_${period.shortLabel}_Report.pdf")
            FileOutputStream(file).use { out ->
                writeSalesReportPdf(out, partner, period, partnerProducts, transactions, storeProfile)
            }
            val uri = FileProvider.getUriForFile(context, "com.aistudio.deprosboutique.kqwmxp.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "${partner.businessName} - ${period.label} & Stock Balance")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Sales & Stock Report PDF"))
        } catch (_: Exception) {
            Toast.makeText(context, "Could not generate report PDF.", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareCsvReport(
        context: Context,
        fileName: String,
        subject: String,
        csvContent: String
    ) {
        try {
            val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
            val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val file = File(dir, if (safeName.endsWith(".csv")) safeName else "$safeName.csv")
            file.writeText(csvContent, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(context, "com.aistudio.deprosboutique.kqwmxp.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, subject))
        } catch (_: Exception) {
            Toast.makeText(context, "Could not export CSV report.", Toast.LENGTH_SHORT).show()
        }
    }
}

