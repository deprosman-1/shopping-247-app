package com.example.util

import com.example.data.model.Order
import com.example.data.model.Product
import java.text.NumberFormat
import java.util.Locale

data class SlipLineItem(
    val titleAndSpecs: String,
    val unitPriceText: String,
    val lineTotalText: String
)

data class ParsedOrderSlipDetails(
    val items: List<SlipLineItem>,
    val cleanDeliveryAddress: String,
    val deliveryConditionAndFee: String
)

data class OrderPackagingItem(
    val index: Int,
    val quantity: Int,
    val productTitle: String,
    val brand: String,
    val size: String,
    val colorName: String,
    val colorHex: Long?,
    val rawTitleAndSpecs: String,
    val unitPriceText: String,
    val lineTotalText: String,
    val matchedProductId: String,
    val sku: String,
    val category: String,
    val imageUrl: String,
    val partnerName: String,
    val partnerIdentifierLabel: String,
    val partnerIdentifierIcon: String,
    val isMatchedInCatalog: Boolean
)

object OrderSlipFormatter {

    private val soldRegex = Regex("""\s*\[(?:Sold|Sourcing|Substituted within 1h):?[^\]]*\]""", RegexOption.IGNORE_CASE)
    private val trailingOrderTagRegex = Regex("""\s*\[(?:Sold|Sourcing|Coupon|Loyalty|Bargain|Promo|Substituted within 1h|Shoppapp Wallet Applied|Regular Customer[^\]]*):?[^\]]*\]""", RegexOption.IGNORE_CASE)
    private val deliveryBracketRegex = Regex("""\s*\[Delivery:\s*([^\]]+)\]\s*""")
    private val richLineRegex = Regex("""^(.*?)\s*@\s*(₦[\d,]+(?:\.\d+)?)\s*each\s*=\s*(₦[\d,]+(?:\.\d+)?)$""")
    private val legacyLineRegex = Regex("""^(.*?)\s*[-–]\s*₦\s*([\d,]+(?:\.\d+)?)$""")
    private val leadingQtyRegex = Regex("""^(\d+)\s*x\s+(.+)$""", RegexOption.IGNORE_CASE)

    fun parseOrderSlipDetails(order: Order): ParsedOrderSlipDetails {
        val naira = NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply {
            maximumFractionDigits = 0
        }

        val cleanSummary = order.itemsSummary.replace(soldRegex, "").trim()
        val rawLines = cleanSummary
            .split(";", "\n")
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val items = rawLines.map { line ->
            val richMatch = richLineRegex.matchEntire(line)
            if (richMatch != null) {
                SlipLineItem(
                    titleAndSpecs = richMatch.groupValues[1].trim(),
                    unitPriceText = richMatch.groupValues[2].trim(),
                    lineTotalText = richMatch.groupValues[3].trim()
                )
            } else {
                val legacyMatch = legacyLineRegex.matchEntire(line)
                if (legacyMatch != null) {
                    val rawNum = legacyMatch.groupValues[2].replace(",", "").toDoubleOrNull()
                    val formattedPrice = if (rawNum != null) naira.format(rawNum) else "₦${legacyMatch.groupValues[2]}"
                    SlipLineItem(
                        titleAndSpecs = legacyMatch.groupValues[1].trim(),
                        unitPriceText = "",
                        lineTotalText = formattedPrice
                    )
                } else {
                    SlipLineItem(
                        titleAndSpecs = line,
                        unitPriceText = "",
                        lineTotalText = ""
                    )
                }
            }
        }

        val delivMatch = deliveryBracketRegex.find(order.deliveryAddress)
        val deliveryCondition = delivMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val cleanAddress = order.deliveryAddress.replace(deliveryBracketRegex, "").trim()
            .ifBlank { order.deliveryAddress }

        return ParsedOrderSlipDetails(
            items = items,
            cleanDeliveryAddress = cleanAddress,
            deliveryConditionAndFee = deliveryCondition
        )
    }

    fun resolveOrderPackagingItems(order: Order, products: List<Product>): List<OrderPackagingItem> {
        val parsed = parseOrderSlipDetails(order)
        return parsed.items.mapIndexed { idx, lineItem ->
            val sanitizedTitleAndSpecs = lineItem.titleAndSpecs
                .replace(trailingOrderTagRegex, "")
                .trim()
                .ifBlank { lineItem.titleAndSpecs.trim() }

            val qtyMatch = leadingQtyRegex.matchEntire(sanitizedTitleAndSpecs)
            val quantity = qtyMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(1) ?: 1
            val withoutQty = (qtyMatch?.groupValues?.getOrNull(2) ?: sanitizedTitleAndSpecs).trim()

            val trailingParens = extractTrailingBalancedParentheses(withoutQty)
            val candidateTitle = trailingParens?.first?.trim().orEmpty()
            val specsInside = trailingParens?.second?.trim().orEmpty()
            val specParts = if (specsInside.isNotBlank()) splitTopLevelCommas(specsInside) else emptyList()

            val exactProductOnFullName = if (specParts.size == 1) {
                findExactProductByTitle(withoutQty, "", "", products)
            } else null

            val effectiveTitle: String
            val parsedBrand: String
            val parsedSize: String
            val parsedColor: String

            if (trailingParens != null && candidateTitle.isNotBlank() && specParts.size >= 2 && exactProductOnFullName == null) {
                effectiveTitle = candidateTitle
                when (specParts.size) {
                    2 -> {
                        parsedBrand = specParts[0]
                        parsedSize = specParts[1]
                        parsedColor = ""
                    }
                    3 -> {
                        parsedBrand = specParts[0]
                        parsedSize = specParts[1]
                        parsedColor = specParts[2]
                    }
                    else -> {
                        parsedBrand = specParts.first()
                        parsedSize = specParts.subList(1, specParts.lastIndex).joinToString(", ")
                        parsedColor = specParts.last()
                    }
                }
            } else {
                effectiveTitle = withoutQty.ifBlank { sanitizedTitleAndSpecs }
                parsedBrand = ""
                parsedSize = ""
                parsedColor = ""
            }

            val matchedProduct = exactProductOnFullName
                ?: findBestMatchingProduct(
                    cleanTitle = effectiveTitle,
                    fullTitle = withoutQty,
                    parsedBrand = parsedBrand,
                    parsedColor = parsedColor,
                    products = products
                )

            val resolvedBrand = parsedBrand.ifBlank { matchedProduct?.brand.orEmpty() }
            val resolvedColor = parsedColor
            val matchedColorHex = if (matchedProduct != null && resolvedColor.isNotBlank()) {
                val hexString = matchedProduct.availableColors.firstOrNull {
                    it.name.equals(resolvedColor, ignoreCase = true)
                }?.hex ?: matchedProduct.variantPrices.firstOrNull {
                    it.colorName.equals(resolvedColor, ignoreCase = true)
                }?.colorHex
                parseHexToArgbLong(hexString)
            } else {
                null
            }

            val resolvedImageUrl = matchedProduct?.resolveColorImageUrl(
                colorName = resolvedColor,
                selectedBrand = resolvedBrand.ifBlank { matchedProduct.brand },
                selectedSize = parsedSize
            ).orEmpty()

            OrderPackagingItem(
                index = idx,
                quantity = quantity,
                productTitle = effectiveTitle.ifBlank { matchedProduct?.title ?: lineItem.titleAndSpecs },
                brand = resolvedBrand,
                size = parsedSize,
                colorName = resolvedColor,
                colorHex = matchedColorHex,
                rawTitleAndSpecs = lineItem.titleAndSpecs,
                unitPriceText = lineItem.unitPriceText,
                lineTotalText = lineItem.lineTotalText,
                matchedProductId = matchedProduct?.id.orEmpty(),
                sku = matchedProduct?.sku.orEmpty(),
                category = matchedProduct?.category.orEmpty(),
                imageUrl = resolvedImageUrl,
                partnerName = matchedProduct?.partnerName?.takeIf { it.isNotBlank() } ?: order.partnerName.takeIf { matchedProduct?.partnerId?.isNotBlank() == true }.orEmpty(),
                partnerIdentifierLabel = matchedProduct?.partnerIdentifierLabel.orEmpty(),
                partnerIdentifierIcon = matchedProduct?.partnerIdentifierIcon.orEmpty(),
                isMatchedInCatalog = matchedProduct != null
            )
        }
    }

    private fun extractTrailingBalancedParentheses(input: String): Pair<String, String>? {
        val trimmed = input.trim()
        if (!trimmed.endsWith(")")) return null
        var depth = 0
        for (i in trimmed.lastIndex downTo 0) {
            when (trimmed[i]) {
                ')' -> depth++
                '(' -> {
                    depth--
                    if (depth == 0) {
                        val before = trimmed.substring(0, i).trim()
                        val inside = trimmed.substring(i + 1, trimmed.lastIndex).trim()
                        return before to inside
                    }
                }
            }
        }
        return null
    }

    private fun splitTopLevelCommas(input: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var depth = 0
        for (ch in input) {
            when (ch) {
                '(' -> {
                    depth++
                    current.append(ch)
                }
                ')' -> {
                    if (depth > 0) depth--
                    current.append(ch)
                }
                ',' -> {
                    if (depth == 0) {
                        val token = current.toString().trim()
                        if (token.isNotBlank()) result.add(token)
                        current.clear()
                    } else {
                        current.append(ch)
                    }
                }
                else -> current.append(ch)
            }
        }
        val tail = current.toString().trim()
        if (tail.isNotBlank()) result.add(tail)
        return result
    }

    private fun normalizeTitle(raw: String): String =
        raw.lowercase(Locale.ROOT)
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

    private fun scoreProductCandidate(
        product: Product,
        parsedBrand: String,
        parsedColor: String
    ): Int {
        var score = 0
        if (parsedBrand.isNotBlank() && (
                product.brand.equals(parsedBrand, ignoreCase = true) ||
                    product.availableBrands.any { it.equals(parsedBrand, ignoreCase = true) }
                )
        ) {
            score += 4
        }
        if (parsedColor.isNotBlank() && (
                product.availableColors.any { it.name.equals(parsedColor, ignoreCase = true) } ||
                    product.variantPrices.any { it.colorName.equals(parsedColor, ignoreCase = true) }
                )
        ) {
            score += 4
        }
        if (product.imageUrl.isNotBlank()) score += 2
        return score
    }

    private fun findExactProductByTitle(
        cleanTitle: String,
        parsedBrand: String,
        parsedColor: String,
        products: List<Product>
    ): Product? {
        if (cleanTitle.isBlank() || products.isEmpty()) return null
        val exact = products.filter { it.title.trim().equals(cleanTitle.trim(), ignoreCase = true) }
        if (exact.isNotEmpty()) {
            return exact.maxByOrNull { scoreProductCandidate(it, parsedBrand, parsedColor) }
        }
        return null
    }

    private fun findBestMatchingProduct(
        cleanTitle: String,
        fullTitle: String,
        parsedBrand: String,
        parsedColor: String,
        products: List<Product>
    ): Product? {
        if (products.isEmpty()) return null
        findExactProductByTitle(cleanTitle, parsedBrand, parsedColor, products)?.let { return it }
        if (fullTitle != cleanTitle) {
            findExactProductByTitle(fullTitle, parsedBrand, parsedColor, products)?.let { return it }
        }

        val normClean = normalizeTitle(cleanTitle)
        if (normClean.isNotBlank()) {
            val normalizedMatches = products.filter { normalizeTitle(it.title) == normClean }
            if (normalizedMatches.isNotEmpty()) {
                return normalizedMatches.maxByOrNull { scoreProductCandidate(it, parsedBrand, parsedColor) }
            }
        }

        if (cleanTitle.length >= 4) {
            val partialMatches = products.filter { prod ->
                val pt = prod.title.trim()
                pt.length >= 4 && (
                    pt.contains(cleanTitle, ignoreCase = true) ||
                        cleanTitle.contains(pt, ignoreCase = true)
                    )
            }
            if (partialMatches.isNotEmpty()) {
                return partialMatches.maxByOrNull { prod ->
                    val lenDiffPenalty = kotlin.math.abs(prod.title.length - cleanTitle.length)
                    scoreProductCandidate(prod, parsedBrand, parsedColor) * 10 - lenDiffPenalty
                }
            }
        }

        return null
    }

    private fun parseHexToArgbLong(rawHex: String?): Long? {
        val cleaned = rawHex?.trim()?.removePrefix("#").orEmpty()
        if (cleaned.isBlank()) return null
        return try {
            when (cleaned.length) {
                6 -> 0xFF000000L or cleaned.toLong(16)
                8 -> cleaned.toLong(16)
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun formatCleanItemsBulletList(order: Order): String {
        val parsed = parseOrderSlipDetails(order)
        if (parsed.items.isEmpty()) return order.itemsSummary.ifBlank { "Registered in order archive." }
        return parsed.items.joinToString("\n") { item ->
            buildString {
                append("• ").append(item.titleAndSpecs)
                if (item.unitPriceText.isNotBlank() && item.lineTotalText.isNotBlank()) {
                    append(" — Unit: ").append(item.unitPriceText).append(" | Total: ").append(item.lineTotalText)
                } else if (item.lineTotalText.isNotBlank()) {
                    append(" — Price: ").append(item.lineTotalText)
                }
            }
        }
    }
}
