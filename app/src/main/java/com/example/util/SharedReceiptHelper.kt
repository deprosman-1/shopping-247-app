package com.example.util

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.model.PaymentMethod
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipInputStream

data class ParsedReceiptText(
    val detectedPaymentMethod: PaymentMethod? = null,
    val extractedReference: String = "",
    val extractedSender: String = "",
    val extractedAmount: String = "",
    val sourceAppLabel: String = ""
)

data class PendingSharedReceipt(
    val receiptUri: String,
    val detectedPaymentMethod: PaymentMethod? = null,
    val extractedReference: String = "",
    val extractedSender: String = "",
    val rawTextSummary: String = "",
    val sourceAppLabel: String = "",
    val receivedAtMillis: Long = System.currentTimeMillis()
)

data class CapturedReceiptAsset(
    val displayImageUri: Uri,
    val parsedText: ParsedReceiptText,
    val sourceFormat: String,
    val extractedSummary: String
)

data class ClipboardReceiptCapture(
    val fingerprint: String,
    val pendingReceipt: PendingSharedReceipt
)

data class ExtractedStoreSyncCredentials(
    val rawText: String,
    val supabaseUrl: String,
    val supabaseKey: String
)

object SharedReceiptHelper {

    fun parseReceiptShareText(rawText: String, subject: String = ""): ParsedReceiptText {
        val combined = listOf(subject, rawText)
            .filter { it.isNotBlank() }
            .joinToString("\n")
            .trim()
        if (combined.isBlank()) {
            return ParsedReceiptText()
        }

        val lower = combined.lowercase()
        val detectedMethod = when {
            lower.contains("paystack") -> PaymentMethod.PAYSTACK
            lower.contains("opay") || lower.contains("paycom") -> PaymentMethod.OPAY
            lower.contains("moniepoint") || lower.contains("monie") -> PaymentMethod.MONIEPOINT
            lower.contains("palmpay") || lower.contains("palm pay") -> PaymentMethod.PALMPAY
            lower.contains("pos terminal") || lower.contains("pos transfer") -> PaymentMethod.POS_TRANSFER
            else -> null
        }
        val sourceLabel = when (detectedMethod) {
            PaymentMethod.PAYSTACK -> "Paystack"
            PaymentMethod.OPAY -> "OPay"
            PaymentMethod.MONIEPOINT -> "Moniepoint"
            PaymentMethod.PALMPAY -> "PalmPay"
            PaymentMethod.POS_TRANSFER -> "POS Receipt"
            else -> "Payment App"
        }

        val refPatterns = listOf(
            Regex("""(?:session\s*id|transaction\s*(?:ref(?:erence)?|id|no|number)|trans\.?\s*id|reference\s*(?:id|no|number)?|payment\s*ref(?:erence)?|trxref|stan|rrn|trx\s*id)\s*[:#\-]?\s*([A-Za-z0-9\-_]{5,48})""", RegexOption.IGNORE_CASE),
            Regex("""\bref\s*[:#\-]\s*([A-Za-z0-9\-_]{5,48})""", RegexOption.IGNORE_CASE),
            Regex("""\b((?:PSK|ODIYA|SHOPPAPP)[_-][A-Za-z0-9\-_]{4,40})\b""", RegexOption.IGNORE_CASE)
        )
        val extractedRef = refPatterns
            .asSequence()
            .mapNotNull { it.find(combined)?.groupValues?.getOrNull(1)?.trim() }
            .firstOrNull { it.isNotBlank() }
            ?: ""

        val senderPatterns = listOf(
            Regex("""(?:sender(?:\s*name)?|payer(?:\s*name)?|paid\s*by|account\s*holder|source\s*account|from)\s*[:\-]\s*([A-Za-z][A-Za-z0-9 .,'\-]{2,60})""", RegexOption.IGNORE_CASE)
        )
        val extractedSender = senderPatterns
            .asSequence()
            .mapNotNull { it.find(combined)?.groupValues?.getOrNull(1)?.lineSequence()?.firstOrNull()?.trim() }
            .firstOrNull { candidate ->
                candidate.isNotBlank() &&
                    !candidate.equals("OPay", ignoreCase = true) &&
                    !candidate.equals("Moniepoint", ignoreCase = true) &&
                    !candidate.equals("PalmPay", ignoreCase = true) &&
                    !candidate.equals("Paystack", ignoreCase = true)
            }
            ?: ""

        val amountMatch = Regex("""(?:₦|NGN\s*|Amount\s*[:\-]?\s*₦?\s*)([0-9][0-9,]*(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE)
            .find(combined)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            .orEmpty()

        return ParsedReceiptText(
            detectedPaymentMethod = detectedMethod,
            extractedReference = extractedRef,
            extractedSender = extractedSender,
            extractedAmount = amountMatch,
            sourceAppLabel = sourceLabel
        )
    }

    fun isLikelyMerchantReceiptText(
        rawText: String,
        subject: String = "",
        hasActiveMerchantSession: Boolean = false
    ): Boolean {
        val combined = listOf(subject, rawText).filter { it.isNotBlank() }.joinToString("\n").trim()
        if (combined.length < 6) return false

        // Never treat store sync links or pure account/amount numbers copied by ODIYA as a receipt
        val lower = combined.lowercase()
        if (lower.contains("sb_url=") || lower.contains("sb_key=")) return false
        if (Regex("""^\d{8,12}$""").matches(combined) || Regex("""^\d+(\.\d{1,2})?$""").matches(combined)) {
            return false
        }

        val parsed = parseReceiptShareText(rawText, subject)
        if (parsed.extractedReference.isNotBlank() && parsed.detectedPaymentMethod != null) return true
        if (parsed.extractedReference.isNotBlank() && parsed.extractedSender.isNotBlank()) return true

        val receiptSignals = listOf(
            "receipt", "transaction", "session id", "transfer", "successful", "success",
            "beneficiary", "sender", "payer", "amount", "ngn", "₦", "credited", "debited",
            "reference", "stan", "rrn", "opay", "paystack", "shoppapp", "odiya"
        ).count { lower.contains(it) }

        if (receiptSignals >= 2) return true
        if (hasActiveMerchantSession && (parsed.extractedReference.isNotBlank() || receiptSignals >= 1)) {
            return true
        }
        return false
    }

    fun renderTextReceiptToImageFile(
        context: Context,
        parsed: ParsedReceiptText,
        rawText: String,
        fallbackMethodTitle: String = "Merchant Bank"
    ): Uri? {
        return try {
            val width = 1080
            val height = 1360
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.parseColor("#F8FAFC"))

            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#064E3B")
            }
            canvas.drawRect(0f, 0f, width.toFloat(), 230f, headerPaint)

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 46f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText("SHOPPAPP VERIFIED PAYMENT RECEIPT", 64f, 102f, titlePaint)

            val methodName = parsed.detectedPaymentMethod?.title
                ?: parsed.sourceAppLabel.takeIf { it.isNotBlank() && it != "Payment App" }
                ?: fallbackMethodTitle
            val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FDE047")
                textSize = 34f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText("Source: $methodName", 64f, 165f, subtitlePaint)

            val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
            val datePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                textSize = 26f
            }
            canvas.drawText("Captured: $dateStr", 64f, 206f, datePaint)

            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#10B981")
                style = Paint.Style.STROKE
                strokeWidth = 4f
            }
            val cardRect = RectF(48f, 268f, (width - 48).toFloat(), (height - 64).toFloat())
            canvas.drawRoundRect(cardRect, 28f, 28f, cardPaint)
            canvas.drawRoundRect(cardRect, 28f, 28f, borderPaint)

            var y = 338f
            val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 31f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#334155")
                textSize = 29f
            }

            if (parsed.extractedAmount.isNotBlank()) {
                canvas.drawText("Amount: ₦${parsed.extractedAmount}", 84f, y, labelPaint)
                y += 52f
            }
            if (parsed.extractedSender.isNotBlank()) {
                canvas.drawText("Sender: ${parsed.extractedSender}", 84f, y, labelPaint)
                y += 52f
            }
            if (parsed.extractedReference.isNotBlank()) {
                canvas.drawText("Reference / Session ID: ${parsed.extractedReference}", 84f, y, labelPaint)
                y += 56f
            }

            val dividerPaint = Paint().apply {
                color = Color.parseColor("#E2E8F0")
                strokeWidth = 3f
            }
            canvas.drawLine(84f, y, (width - 84).toFloat(), y, dividerPaint)
            y += 40f

            canvas.drawText("Merchant Receipt Details:", 84f, y, labelPaint)
            y += 32f

            val cleanBody = rawText.trim().ifBlank { "Payment Receipt Attached ($methodName)" }.take(1400)
            val textWidth = width - 168
            val staticLayout = StaticLayout.Builder
                .obtain(cleanBody, 0, cleanBody.length, bodyPaint, textWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(6f, 1.15f)
                .build()

            canvas.save()
            canvas.translate(84f, y)
            staticLayout.draw(canvas)
            canvas.restore()

            val dir = File(context.filesDir, "shared_receipts").apply { mkdirs() }
            val outFile = File(dir, "receipt_auto_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos)
            }
            bitmap.recycle()
            if (outFile.exists() && outFile.length() > 0L) Uri.fromFile(outFile) else null
        } catch (_: Exception) {
            null
        }
    }

    fun tryCaptureReceiptFromClipboard(
        context: Context,
        defaultMethod: PaymentMethod? = null,
        hasActiveMerchantSession: Boolean = false
    ): ClipboardReceiptCapture? {
        return try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return null
            val clip = cm.primaryClip ?: return null
            if (clip.itemCount <= 0) return null

            val label = clip.description?.label?.toString().orEmpty()
            // Skip Shoppapp's own copied account numbers & payable amounts
            if (label.startsWith("Shoppapp ", ignoreCase = true) || label.startsWith("ODIYA ", ignoreCase = true)) {
                return null
            }

            val mimeHint = if ((clip.description?.mimeTypeCount ?: 0) > 0) {
                clip.description?.getMimeType(0)
            } else {
                null
            }

            for (i in 0 until clip.itemCount) {
                val item = clip.getItemAt(i) ?: continue
                val uri = item.uri
                if (uri != null) {
                    val uriMime = (mimeHint ?: context.contentResolver.getType(uri)).orEmpty().lowercase()
                    val uriLower = uri.toString().lowercase()
                    val isReceiptAsset = uriMime.startsWith("image/") ||
                        uriMime.contains("pdf") ||
                        uriMime.contains("msword") ||
                        uriMime.contains("wordprocessingml") ||
                        uriMime.contains("officedocument") ||
                        uriMime.contains("word") ||
                        uriMime.contains("rtf") ||
                        uriLower.endsWith(".png") ||
                        uriLower.endsWith(".jpg") ||
                        uriLower.endsWith(".jpeg") ||
                        uriLower.endsWith(".webp") ||
                        uriLower.endsWith(".pdf") ||
                        uriLower.endsWith(".doc") ||
                        uriLower.endsWith(".docx") ||
                        uriLower.endsWith(".rtf") ||
                        uriLower.endsWith(".html") ||
                        uriLower.endsWith(".htm") ||
                        uriMime == "application/octet-stream"
                    if (isReceiptAsset) {
                        val ingested = ingestReceiptUri(
                            context = context,
                            sourceUri = uri,
                            mimeTypeHint = uriMime.ifBlank { mimeHint },
                            extraText = item.text?.toString().orEmpty(),
                            subject = label,
                            fallbackMethodTitle = defaultMethod?.title ?: "Merchant Receipt"
                        )
                        if (ingested != null) {
                            val itemText = item.text?.toString().orEmpty()
                            val combinedText = listOf(itemText, ingested.extractedSummary)
                                .filter { it.isNotBlank() }
                                .joinToString("\n")
                            val parsed = ingested.parsedText
                            val effectiveMethod = parsed.detectedPaymentMethod ?: defaultMethod
                            val pending = PendingSharedReceipt(
                                receiptUri = ingested.displayImageUri.toString(),
                                detectedPaymentMethod = effectiveMethod,
                                extractedReference = parsed.extractedReference,
                                extractedSender = parsed.extractedSender,
                                rawTextSummary = combinedText.trim(),
                                sourceAppLabel = effectiveMethod?.title ?: parsed.sourceAppLabel.ifBlank { "Merchant Receipt" },
                                receivedAtMillis = System.currentTimeMillis()
                            )
                            return ClipboardReceiptCapture(
                                fingerprint = "uri:${uri}:${clip.description?.timestamp ?: 0L}",
                                pendingReceipt = pending
                            )
                        }
                    }
                }

                val text = (item.text ?: item.coerceToText(context))?.toString()?.trim().orEmpty()
                if (text.isNotBlank() && isLikelyMerchantReceiptText(text, label, hasActiveMerchantSession)) {
                    val parsed = parseReceiptShareText(text, label)
                    val effectiveMethod = parsed.detectedPaymentMethod ?: defaultMethod
                    val fallbackLabel = effectiveMethod?.title ?: parsed.sourceAppLabel.ifBlank { "Merchant Bank" }
                    val generatedUri = renderTextReceiptToImageFile(
                        context = context,
                        parsed = parsed,
                        rawText = text,
                        fallbackMethodTitle = fallbackLabel
                    )
                    if (generatedUri != null) {
                        val pending = PendingSharedReceipt(
                            receiptUri = generatedUri.toString(),
                            detectedPaymentMethod = effectiveMethod,
                            extractedReference = parsed.extractedReference,
                            extractedSender = parsed.extractedSender,
                            rawTextSummary = text,
                            sourceAppLabel = fallbackLabel,
                            receivedAtMillis = System.currentTimeMillis()
                        )
                        return ClipboardReceiptCapture(
                            fingerprint = "txt:${text.hashCode()}:${text.length}",
                            pendingReceipt = pending
                        )
                    }
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    // Extracts Supabase Store Sync URL + Anon/Publishable Key from deep links, web links,
    // or full WhatsApp Store Invite messages (either query params or plain Supabase URL + key).
    fun extractStoreSyncCredentials(rawInput: String): ExtractedStoreSyncCredentials? {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return null

        var parsedUrl = ""
        var parsedKey = ""

        if (trimmed.contains("sb_url=") || trimmed.contains("sb_key=")) {
            try {
                val embeddedLink = Regex("""(https?://|depros://|deprosboutique://)[^\s<>"']+""", RegexOption.IGNORE_CASE)
                    .findAll(trimmed)
                    .map { it.value.trimEnd('.', ',', ';', ')', ']', '*', '_') }
                    .firstOrNull { it.contains("sb_url=") || it.contains("sb_key=") }
                val candidateUri = when {
                    embeddedLink != null -> Uri.parse(embeddedLink)
                    trimmed.startsWith("sb_url=", ignoreCase = true) || trimmed.startsWith("sb_key=", ignoreCase = true) ->
                        Uri.parse("depros://connect?$trimmed")
                    else -> Uri.parse(trimmed)
                }
                parsedUrl = candidateUri.getQueryParameter("sb_url")?.trim().orEmpty()
                parsedKey = candidateUri.getQueryParameter("sb_key")?.trim().orEmpty()
            } catch (_: Exception) {
            }
        }

        if (parsedUrl.isBlank()) {
            parsedUrl = Regex("""https?://[a-zA-Z0-9-]+\.supabase\.co\b""", RegexOption.IGNORE_CASE)
                .find(trimmed)?.value?.trim().orEmpty()
        }

        if (parsedKey.isBlank()) {
            val jwtMatch = Regex("""\beyJ[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,}\b""")
                .find(trimmed)?.value?.trim()
            val pubKeyMatch = Regex("""\bsb_publishable_[A-Za-z0-9_-]{12,}\b""")
                .find(trimmed)?.value?.trim()
            parsedKey = jwtMatch ?: pubKeyMatch.orEmpty()
        }

        if (parsedUrl.isBlank() || parsedKey.isBlank()) return null
        return ExtractedStoreSyncCredentials(
            rawText = trimmed,
            supabaseUrl = parsedUrl,
            supabaseKey = parsedKey
        )
    }

    private fun hasPdfHeader(bytes: ByteArray): Boolean {
        val searchLimit = minOf(bytes.size, 1024)
        if (searchLimit < 4) return false
        for (i in 0..(searchLimit - 4)) {
            if (bytes[i] == '%'.code.toByte() &&
                bytes[i + 1] == 'P'.code.toByte() &&
                bytes[i + 2] == 'D'.code.toByte() &&
                bytes[i + 3] == 'F'.code.toByte()
            ) {
                return true
            }
        }
        return false
    }

    private fun hasZipHeader(bytes: ByteArray): Boolean {
        return bytes.size >= 4 &&
            bytes[0] == 'P'.code.toByte() &&
            bytes[1] == 'K'.code.toByte() &&
            (bytes[2] == 3.toByte() || bytes[2] == 5.toByte() || bytes[2] == 7.toByte())
    }

    private fun hasOleWordHeader(bytes: ByteArray): Boolean {
        return bytes.size >= 8 &&
            bytes[0] == 0xD0.toByte() &&
            bytes[1] == 0xCF.toByte() &&
            bytes[2] == 0x11.toByte() &&
            bytes[3] == 0xE0.toByte()
    }

    private fun decodeHtmlOrXmlEntities(text: String): String {
        return text
            .replace("&#8358;", "₦")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&bull;", "•")
            .replace("&mdash;", "—")
            .replace("&ndash;", "-")
    }

    fun extractWordDocumentText(
        bytes: ByteArray,
        resolvedMime: String = "",
        uriString: String = ""
    ): String {
        if (bytes.isEmpty()) return ""
        val lowerMime = resolvedMime.lowercase()
        val lowerUri = uriString.lowercase()

        // 1. OOXML Word (.docx) stored inside ZIP container
        if (hasZipHeader(bytes) && (lowerUri.endsWith(".docx") || lowerMime.contains("wordprocessingml") || lowerMime.contains("officedocument") || !lowerMime.contains("pdf"))) {
            val docTexts = mutableListOf<String>()
            runCatching {
                ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val name = entry.name.lowercase()
                        if (name == "word/document.xml" || name.startsWith("word/header") || name.startsWith("word/footer")) {
                            val xml = zis.readBytes().toString(Charsets.UTF_8)
                            val cleaned = decodeHtmlOrXmlEntities(
                                xml.replace(Regex("""</w:p>|<w:br\s*/?>|</w:tr>""", RegexOption.IGNORE_CASE), "\n")
                                    .replace(Regex("""</w:tc>""", RegexOption.IGNORE_CASE), " | ")
                                    .replace(Regex("""<[^>]+>"""), " ")
                            )
                                .replace(Regex("""[ \t]{2,}"""), " ")
                                .replace(Regex(""" *\n *"""), "\n")
                                .replace(Regex("""\n{3,}"""), "\n\n")
                                .trim()
                            if (cleaned.isNotBlank()) docTexts.add(cleaned)
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }
            if (docTexts.isNotEmpty()) {
                return docTexts.joinToString("\n").take(2400)
            }
        }

        // 2. HTML-wrapped Word (.doc from WordInvoiceExporter or portals) / text HTML
        val utf8Preview = String(bytes, 0, minOf(bytes.size, 65536), Charsets.UTF_8)
        val trimmedStart = utf8Preview.trimStart().lowercase()
        if (trimmedStart.startsWith("<html") ||
            trimmedStart.startsWith("<!doctype") ||
            trimmedStart.contains("urn:schemas-microsoft-com:office:word") ||
            lowerMime.contains("html") ||
            (!hasOleWordHeader(bytes) && (utf8Preview.contains("<table", ignoreCase = true) || utf8Preview.contains("<body", ignoreCase = true)))
        ) {
            val cleaned = decodeHtmlOrXmlEntities(
                utf8Preview
                    .replace(Regex("""(?is)<style[^>]*>.*?</style>"""), "\n")
                    .replace(Regex("""(?is)<script[^>]*>.*?</script>"""), "\n")
                    .replace(Regex("""(?is)<head[^>]*>.*?</head>"""), "\n")
                    .replace(Regex("""(?i)<br\s*/?>|</tr>|</p>|</div>|</li>|</h[1-6]>"""), "\n")
                    .replace(Regex("""(?i)</td>|</th>"""), " | ")
                    .replace(Regex("""<[^>]+>"""), " ")
            )
                .replace(Regex("""[ \t]{2,}"""), " ")
                .replace(Regex(""" *\n *"""), "\n")
                .replace(Regex("""\n{3,}"""), "\n\n")
                .trim()
            if (cleaned.isNotBlank()) return cleaned.take(2400)
        }

        // 3. RTF or Binary OLE2 .doc fallback: extract readable text segments cleanly
        val readableRuns = Regex("""[A-Za-z0-9₦#@.,:/\-_+() ]{4,}""")
            .findAll(String(bytes, 0, minOf(bytes.size, 65536), Charsets.ISO_8859_1))
            .map { it.value.trim() }
            .filter { run ->
                run.any { it.isLetterOrDigit() } &&
                    !run.startsWith("Root Entry", ignoreCase = true) &&
                    !run.startsWith("WordDocument", ignoreCase = true) &&
                    !run.startsWith("Microsoft", ignoreCase = true)
            }
            .distinct()
            .take(45)
            .joinToString("\n")
        return readableRuns.take(2000)
    }

    private fun extractPdfFallbackText(bytes: ByteArray): String {
        val raw = String(bytes, 0, minOf(bytes.size, 131072), Charsets.ISO_8859_1)
        val collectedStrings = mutableListOf<String>()
        val parenRegex = Regex("""\(([^()\\]{2,140})\)""")
        val tjHexRegex = Regex("""<([0-9A-Fa-f]{4,240})>\s*Tj""")

        fun collectFromPdfChunk(text: String) {
            parenRegex.findAll(text).forEach { m ->
                val cleaned = m.groupValues[1].trim()
                if (cleaned.count { it.isLetterOrDigit() } >= 2) {
                    collectedStrings.add(cleaned)
                }
            }
            tjHexRegex.findAll(text).forEach { m ->
                val hex = m.groupValues[1]
                val decoded = buildString {
                    var i = 0
                    while (i + 1 < hex.length) {
                        val b = hex.substring(i, i + 2).toIntOrNull(16) ?: 0
                        if (b in 32..126) append(b.toChar())
                        i += 2
                    }
                }.trim()
                if (decoded.count { it.isLetterOrDigit() } >= 2) {
                    collectedStrings.add(decoded)
                }
            }
            Regex("""[A-Za-z0-9₦#@.,:/\-_+() ]{6,}""").findAll(text).forEach { m ->
                val token = m.value.trim()
                if (token.contains("opay", true) ||
                    token.contains("moniepoint", true) ||
                    token.contains("palmpay", true) ||
                    token.contains("paystack", true) ||
                    token.contains("sender", true) ||
                    token.contains("session", true) ||
                    token.contains("reference", true) ||
                    token.contains("shoppapp", true) ||
                    token.contains("odiya", true)
                ) {
                    collectedStrings.add(token)
                }
            }
        }

        collectFromPdfChunk(raw)

        // Also inflate compressed PDF FlateDecode streams (e.g., Android PdfDocument or OPay/Moniepoint/PalmPay PDFs)
        var searchFrom = 0
        var inflatedCount = 0
        while (inflatedCount < 6) {
            val streamIdx = raw.indexOf("stream", startIndex = searchFrom)
            if (streamIdx < 0) break
            var dataStart = streamIdx + 6
            if (dataStart < bytes.size && bytes[dataStart] == '\r'.code.toByte()) dataStart++
            if (dataStart < bytes.size && bytes[dataStart] == '\n'.code.toByte()) dataStart++
            val endIdx = raw.indexOf("endstream", startIndex = dataStart)
            if (endIdx <= dataStart) break
            val sliceLen = minOf(endIdx - dataStart, 131072)
            if (sliceLen > 8) {
                val compressed = bytes.copyOfRange(dataStart, dataStart + sliceLen)
                val inflater = java.util.zip.Inflater()
                try {
                    inflater.setInput(compressed)
                    val outBuf = ByteArray(4096)
                    val bos = java.io.ByteArrayOutputStream()
                    var totalOut = 0
                    while (!inflater.finished() && totalOut < 65536) {
                        val n = inflater.inflate(outBuf)
                        if (n <= 0) break
                        bos.write(outBuf, 0, n)
                        totalOut += n
                    }
                    if (bos.size() > 0) {
                        collectFromPdfChunk(bos.toString(Charsets.ISO_8859_1.name()))
                        inflatedCount++
                    }
                } catch (_: Throwable) {
                } finally {
                    inflater.end()
                }
            }
            searchFrom = endIdx + 9
        }

        val distinctTokens = collectedStrings.distinct().take(60)
        return if (distinctTokens.isNotEmpty()) {
            distinctTokens.joinToString("\n")
        } else {
            "PDF Payment Receipt Document Attached"
        }
    }

    private fun readPersistedReceiptSidecarText(context: Context, imageFile: File): String {
        return try {
            val metaDir = File(context.cacheDir, "shared_receipt_meta")
            val metaFile = File(metaDir, "${imageFile.name}.txt")
            if (metaFile.exists()) metaFile.readText(Charsets.UTF_8) else ""
        } catch (_: Exception) {
            ""
        }
    }

    private fun writePersistedReceiptSidecarText(context: Context, imageUri: Uri?, summary: String) {
        if (imageUri == null || summary.isBlank()) return
        try {
            val path = imageUri.path ?: return
            val imageFile = File(path)
            val metaDir = File(context.cacheDir, "shared_receipt_meta").apply { mkdirs() }
            File(metaDir, "${imageFile.name}.txt").writeText(summary.take(1800), Charsets.UTF_8)
        } catch (_: Exception) {
        }
    }

    // Ingests ANY incoming Image, PDF, or Word (.doc/.docx/HTML) receipt into a persistent
    // JPEG image URI inside filesDir/shared_receipts and extracts payment metadata automatically.
    fun ingestReceiptUri(
        context: Context,
        sourceUri: Uri,
        mimeTypeHint: String? = null,
        extraText: String = "",
        subject: String = "",
        fallbackMethodTitle: String = "Merchant Bank"
    ): CapturedReceiptAsset? {
        return try {
            val resolver = context.contentResolver
            val resolvedMime = (mimeTypeHint ?: resolver.getType(sourceUri) ?: "").lowercase()
            val uriLower = sourceUri.toString().lowercase()

            if (sourceUri.scheme.equals("file", ignoreCase = true)) {
                val existingPath = sourceUri.path
                val existingFile = existingPath?.let { File(it) }
                val expectedDir = File(context.filesDir, "shared_receipts")
                val isImageFile = !resolvedMime.contains("pdf") &&
                    !resolvedMime.contains("word") &&
                    !resolvedMime.contains("msword") &&
                    !resolvedMime.contains("html") &&
                    !uriLower.endsWith(".pdf") &&
                    !uriLower.endsWith(".doc") &&
                    !uriLower.endsWith(".docx") &&
                    !uriLower.endsWith(".rtf") &&
                    !uriLower.endsWith(".html") &&
                    !uriLower.endsWith(".htm")
                val alreadyPersisted = existingFile != null &&
                    existingFile.exists() &&
                    existingFile.length() > 0L &&
                    existingFile.parentFile?.canonicalPath == expectedDir.canonicalPath &&
                    isImageFile
                if (alreadyPersisted) {
                    val sidecarText = readPersistedReceiptSidecarText(context, existingFile!!)
                    val mergedExistingText = listOf(extraText.trim(), sidecarText.trim())
                        .filter { it.isNotBlank() }
                        .distinct()
                        .joinToString("\n")
                    val parsed = parseReceiptShareText(mergedExistingText, subject)
                    val restoredFormat = when {
                        existingFile.name.contains("_pdf_") -> "PDF"
                        mergedExistingText.contains("word", ignoreCase = true) -> "WORD"
                        else -> "IMAGE"
                    }
                    return CapturedReceiptAsset(
                        displayImageUri = sourceUri,
                        parsedText = parsed,
                        sourceFormat = restoredFormat,
                        extractedSummary = mergedExistingText
                    )
                }
            }

            val bytes = if (sourceUri.scheme.equals("file", ignoreCase = true)) {
                val f = sourceUri.path?.let { File(it) }
                if (f != null && f.exists()) f.readBytes() else resolver.openInputStream(sourceUri)?.use { it.readBytes() }
            } else {
                resolver.openInputStream(sourceUri)?.use { it.readBytes() }
            } ?: return null

            if (bytes.isEmpty()) return null

            val isPdf = resolvedMime.contains("pdf") ||
                uriLower.endsWith(".pdf") ||
                hasPdfHeader(bytes)

            val looksLikeWordContent = resolvedMime.contains("msword") ||
                resolvedMime.contains("wordprocessingml") ||
                resolvedMime.contains("officedocument") ||
                resolvedMime.contains("word") ||
                resolvedMime.contains("rtf") ||
                resolvedMime.contains("text/html") ||
                uriLower.endsWith(".doc") ||
                uriLower.endsWith(".docx") ||
                uriLower.endsWith(".rtf") ||
                uriLower.endsWith(".html") ||
                uriLower.endsWith(".htm") ||
                hasOleWordHeader(bytes) ||
                hasZipHeader(bytes) ||
                String(bytes, 0, minOf(bytes.size, 512), Charsets.UTF_8).trimStart().let {
                    it.startsWith("<html", ignoreCase = true) ||
                        it.startsWith("<!doctype", ignoreCase = true) ||
                        it.startsWith("{\\rtf", ignoreCase = true)
                }

            val dir = File(context.filesDir, "shared_receipts").apply { mkdirs() }

            if (isPdf) {
                val outFile = File(dir, "receipt_pdf_${System.currentTimeMillis()}.jpg")
                val tempPdf = File(context.cacheDir, "shared_invoice_${System.currentTimeMillis()}.pdf")
                tempPdf.writeBytes(bytes)
                var renderedWithPdfRenderer = false
                try {
                    val pfd = ParcelFileDescriptor.open(tempPdf, ParcelFileDescriptor.MODE_READ_ONLY)
                    pfd.use { fd ->
                        PdfRenderer(fd).use { renderer ->
                            if (renderer.pageCount > 0) {
                                renderer.openPage(0).use { page ->
                                    val targetWidth = 1080
                                    val scale = targetWidth.toFloat() / page.width.coerceAtLeast(1)
                                    val targetHeight = (page.height * scale).toInt().coerceIn(400, 2400)
                                    val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                                    Canvas(bitmap).drawColor(Color.WHITE)
                                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                    FileOutputStream(outFile).use { fos ->
                                        bitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos)
                                    }
                                    bitmap.recycle()
                                    renderedWithPdfRenderer = outFile.exists() && outFile.length() > 0L
                                }
                            }
                        }
                    }
                } catch (_: Throwable) {
                    renderedWithPdfRenderer = false
                } finally {
                    tempPdf.delete()
                }

                val pdfExtractedText = extractPdfFallbackText(bytes)
                val combinedText = listOf(subject, extraText, pdfExtractedText)
                    .filter { it.isNotBlank() }
                    .joinToString("\n")
                val parsed = parseReceiptShareText(combinedText, subject)

                val finalUri = if (renderedWithPdfRenderer) {
                    Uri.fromFile(outFile)
                } else {
                    renderTextReceiptToImageFile(
                        context = context,
                        parsed = parsed,
                        rawText = combinedText.ifBlank { "Merchant PDF Payment Receipt" },
                        fallbackMethodTitle = "${parsed.detectedPaymentMethod?.title ?: fallbackMethodTitle} (PDF Invoice)"
                    )
                } ?: return null

                writePersistedReceiptSidecarText(context, finalUri, combinedText)

                return CapturedReceiptAsset(
                    displayImageUri = finalUri,
                    parsedText = parsed,
                    sourceFormat = "PDF",
                    extractedSummary = combinedText.take(1400)
                )
            }

            if (looksLikeWordContent) {
                val wordText = extractWordDocumentText(bytes, resolvedMime, sourceUri.toString())
                val combinedText = listOf(subject, extraText, wordText)
                    .filter { it.isNotBlank() }
                    .joinToString("\n")
                    .ifBlank { "Official Word Payment Receipt (.doc/.docx)" }
                val parsed = parseReceiptShareText(combinedText, subject)
                val wordHeaderTitle = "${parsed.detectedPaymentMethod?.title ?: fallbackMethodTitle} (WORD Receipt)"
                val renderedUri = renderTextReceiptToImageFile(
                    context = context,
                    parsed = parsed,
                    rawText = combinedText,
                    fallbackMethodTitle = wordHeaderTitle
                ) ?: return null

                writePersistedReceiptSidecarText(context, renderedUri, combinedText)

                return CapturedReceiptAsset(
                    displayImageUri = renderedUri,
                    parsedText = parsed,
                    sourceFormat = "WORD",
                    extractedSummary = combinedText.take(1400)
                )
            }

            val outFile = File(dir, "receipt_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                fos.write(bytes)
            }
            if (!outFile.exists() || outFile.length() <= 0L) return null
            val imageUri = Uri.fromFile(outFile)
            val combinedImgText = listOf(subject, extraText).filter { it.isNotBlank() }.joinToString("\n")
            writePersistedReceiptSidecarText(context, imageUri, combinedImgText)
            val parsed = parseReceiptShareText(extraText, subject)
            CapturedReceiptAsset(
                displayImageUri = imageUri,
                parsedText = parsed,
                sourceFormat = "IMAGE",
                extractedSummary = extraText.trim()
            )
        } catch (_: Exception) {
            null
        }
    }

    // Immediately copies a transiently shared content URI (e.g. from OPay / Moniepoint / Word / PDF Share Sheet)
    // into app-internal filesDir/shared_receipts so it remains readable across recompositions and uploads.
    // PDFs and Word (.doc/.docx) documents are converted to crisp JPEG receipt slips automatically.
    fun persistSharedReceiptToAppStorage(
        context: Context,
        sourceUri: Uri,
        mimeTypeHint: String? = null
    ): Uri? {
        return ingestReceiptUri(
            context = context,
            sourceUri = sourceUri,
            mimeTypeHint = mimeTypeHint
        )?.displayImageUri
    }
}
