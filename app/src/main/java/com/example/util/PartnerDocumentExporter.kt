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
            "Settlement Bank: ${partner.verifiedBusinessBankName.ifBlank { partner.paystackBankCode.ifBlank { "Conventional Nigerian Bank" } }} | Acct: ${partner.paystackAccountNumber} (${partner.paystackAccountName.ifBlank { partner.businessName }})",
            "Business Account Rule: Verifiable conventional Nigerian bank business account, N100,000 min residual balance deductible every 30 days.",
            "3. SIGNATORIES",
            "Partner Signature: ${partner.partnerSignatureName.ifBlank { partner.ownerName }} (Terms Accepted: ${if (partner.mouTermsAccepted) "YES" else "NO"})",
            "Admin Counter-Signature: ${partner.adminCounterSignatureName.ifBlank { "Pending Admin Counter-Signature" }}"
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
            "c) Business Bank & N100,000 Residual Rule: Partner must link a verifiable business account at any",
            "   conventional bank in Nigeria holding N100,000 min residual balance deductible every 30 days.",
            "d) End of Hosting Period: Admin activates Catalog Lock (display-only; customer Add-to-Cart disabled).",
            "e) Renewal unlocks Catalog Lock; Termination authorizes Admin to delete all product images & info.",
            "f) Offline Sales: Partner logs in & Adds-to-Cart sold items to remove qty; usual MOU % split applies."
        ) + bargainClauses
        clauses.forEach { clause ->
            canvas.drawText(clause.take(102), 36f, y, clausePaint)
            y += 11.8f
        }

        y += 8f
        val boxPaint = Paint().apply {
            color = Color.parseColor("#E2E8F0")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        // Left box: Partner Owner signature
        canvas.drawRect(36f, y, 280f, y + 100f, boxPaint)
        canvas.drawText("PARTNERING BUSINESS OWNER", 44f, y + 16f, labelPaint)
        drawSerializedSignature(canvas, partner.partnerSignatureStrokes, 44f, y + 22f, 224f, 52f)
        canvas.drawText("Signed: ${partner.partnerSignatureName.ifBlank { partner.ownerName }}", 44f, y + 90f, valuePaint)

        // Right box: Shoppapp Admin signature
        canvas.drawRect(310f, y, 559f, y + 100f, boxPaint)
        canvas.drawText("FOR: ${storeProfile.storeName.uppercase()}", 318f, y + 16f, labelPaint)
        drawSerializedSignature(canvas, partner.adminCounterSignatureStrokes, 318f, y + 22f, 228f, 52f)
        val adminLabel = if (partner.adminCounterSignatureName.isNotBlank()) {
            "Signed: ${partner.adminCounterSignatureName}"
        } else {
            "Pending Admin Counter-Signature"
        }
        canvas.drawText(adminLabel, 318f, y + 90f, valuePaint)

        val footerPaint = Paint().apply { color = Color.parseColor("#6B7280"); textSize = 9f; isAntiAlias = true }
        canvas.drawText("Official Partnership Agreement Document • ${storeProfile.storeName}", 36f, 812f, footerPaint)

        doc.finishPage(page)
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
}
