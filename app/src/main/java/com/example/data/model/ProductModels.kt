package com.example.data.model

import androidx.compose.runtime.Immutable
import java.util.UUID

enum class ProductCategory(val displayName: String) {
    CLOTHES("Clothes"),
    SHOES("Shoes"),
    BAGS("Bags"),
    BEAUTY_PRODUCT("Beauty Product"),
    ELECTRONICS("Electronics"),
    FOOD("Food"),
    BEVERAGES("Beverages"),
    MEN("Men"),
    WOMEN("Women"),
    BABIES("Babies"),
    FRUITS_VEGETABLES("Fruits/Vegetables"),
    HOUSEHOLD("Household"),
    MUSICALS("Musicals"),
    EDUCATIONAL("Educational"),
    JEWELRY("Jewelry"),
    STATIONARIES("Stationaries"),
    PHONE_ACCESSORIES("Phone Accessories"),
    UPHOLSTERY("Upholstery"),
    RUBBER_PLASTIC("Rubber/Plastic"),
    AUTOMOBILE_SPARE_PARTS("Automobile Spare-Parts"),
    CLOTHING_SEWING_MATERIALS("Clothing & Sewing Materials"),
    HEALTH_MEDICAL_EQUIPMENT("Health/Medical Equipment"),
    PROCESSED_FOODS_PASTRIES("Processed Foods/Pastries"),
    FROZEN_FOODS_MEAT("Frozen Foods/Meat")
}

@Immutable
data class ProductColor(
    val name: String,
    val hex: String
)

@Immutable
data class ProductVariantPrice(
    val brand: String,
    val size: String,
    val colorName: String,
    val amount: Double,
    val colorHex: String = "#111827",
    val imageUrl: String = ""
) {
    companion object {
        fun encodeListToJson(list: List<ProductVariantPrice>): String {
            if (list.isEmpty()) return ""
            val arr = org.json.JSONArray()
            list.forEach { item ->
                arr.put(
                    org.json.JSONObject().apply {
                        put("b", item.brand.trim())
                        put("s", item.size.trim())
                        put("c", item.colorName.trim())
                        put("a", item.amount)
                        put("h", item.colorHex.trim().ifBlank { "#111827" })
                        if (item.imageUrl.isNotBlank()) {
                            put("i", item.imageUrl.trim())
                        }
                    }
                )
            }
            return arr.toString()
        }

        fun decodeListFromJson(raw: String?): List<ProductVariantPrice> {
            val clean = raw?.trim().orEmpty()
            if (clean.isBlank() || clean == "null" || clean == "[]") return emptyList()
            return try {
                val arr = org.json.JSONArray(clean)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val brand = obj.optString("b", obj.optString("brand", "")).trim()
                        val size = obj.optString("s", obj.optString("size", "")).trim()
                        val color = obj.optString("c", obj.optString("colorName", "")).trim()
                        val amt = if (obj.has("a")) obj.optDouble("a", 0.0) else obj.optDouble("amount", 0.0)
                        val hex = obj.optString("h", obj.optString("colorHex", "#111827")).trim().ifBlank { "#111827" }
                        val img = obj.optString("i", obj.optString("img", obj.optString("imageUrl", ""))).trim()
                        if (!amt.isNaN() && amt > 0.0 && (brand.isNotBlank() || size.isNotBlank() || color.isNotBlank())) {
                            add(
                                ProductVariantPrice(
                                    brand = brand.ifBlank { "Standard" },
                                    size = size.ifBlank { "Standard" },
                                    colorName = color.ifBlank { "Default" },
                                    amount = amt,
                                    colorHex = hex,
                                    imageUrl = img
                                )
                            )
                        }
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

private fun variantTokenMatches(candidate: String, selected: String, isSizeField: Boolean = false): Boolean {
    val a = candidate.trim()
    val b = selected.trim()
    if (a.equals(b, ignoreCase = true)) return true
    if (a.equals("Any", ignoreCase = true) || a == "*" || b.equals("Any", ignoreCase = true)) return true
    if (isSizeField) {
        // Normalize shoe/size strings like "42", "EU 42", "Size 42 (EU) (Size 42 (US 12.75)...)"
        fun extractShoeOrPlainNumber(raw: String): String? {
            val lower = raw.lowercase().trim()
            if (lower.all { it.isDigit() }) return lower
            val m = Regex("""^(?:size|eu|us|uk|no\.?|#)\s*(\d+(?:\.\d+)?)\b""").find(lower)
            return m?.groupValues?.getOrNull(1)
        }
        val nA = extractShoeOrPlainNumber(a)
        val nB = extractShoeOrPlainNumber(b)
        if (nA != null && nB != null && nA == nB) return true
    }
    return false
}

enum class ProductSourcingOrigin(
    val label: String,
    val arrivalWindowLabel: String,
    val shortBadge: String
) {
    LOCAL_SOURCED(
        label = "Locally Sourced",
        arrivalWindowLabel = "Within 14 working days",
        shortBadge = "Local (≤ 14 working days)"
    ),
    OVERSEAS_SOURCED(
        label = "Overseas Sourced",
        arrivalWindowLabel = "Within 1 month",
        shortBadge = "Overseas (≤ 1 month)"
    );

    companion object {
        fun fromRaw(raw: String?): ProductSourcingOrigin {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.name.equals(clean, ignoreCase = true) ||
                    it.label.equals(clean, ignoreCase = true)
            } ?: LOCAL_SOURCED
        }
    }
}

@Immutable
data class Product(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val category: String, // One of ProductCategory displayName
    val brand: String,
    val availableBrands: List<String> = listOf(brand),
    val availableSizes: List<String>,
    val availableColors: List<ProductColor>,
    val basePrice: Double,
    val costPrice: Double = (basePrice * 0.70), // Purchase/Wholesale Cost Price
    val discountPercent: Int = 0,
    val stockQuantity: Int,
    val imageUrl: String,
    val galleryUrls: List<String> = emptyList(),
    val model3dType: String = "CUBE", // SNEAKER, PHONE, BAG, BOTTLE, BOX, COSMETIC
    val description: String,
    val rating: Double = 4.8,
    val reviewCount: Int = 120,
    val sku: String = "SKU-${UUID.randomUUID().toString().take(6).uppercase()}",
    val expiryMonthsRemaining: Int = 6, // < 5 months triggers short-dated red alert, <= 0 triggers expired alert
    val createdAt: Long = 0L,
    val partnerId: String = "",
    val partnerName: String = "",
    val partnerCommissionPercent: Double = 0.0,
    val partnerBatchId: String = "",
    val isCatalogLocked: Boolean = false,
    val variantPrices: List<ProductVariantPrice> = emptyList(),
    val partnerIdentifierLabel: String = "",
    val partnerIdentifierIcon: String = "",
    val partnerProductId: String = sku,
    val isBargainActive: Boolean = false,
    val isPromoActive: Boolean = false,
    val isLoyaltyActive: Boolean = false,
    val sourcingOrigin: ProductSourcingOrigin = ProductSourcingOrigin.LOCAL_SOURCED
) {
    val allImageUrls: List<String>
        get() = buildList {
            if (imageUrl.isNotBlank()) add(imageUrl.trim())
            galleryUrls.forEach { url ->
                val clean = url.trim()
                if (clean.isNotBlank() && !contains(clean)) add(clean)
            }
            variantPrices.forEach { vp ->
                val clean = vp.imageUrl.trim()
                if (clean.isNotBlank() && !contains(clean)) add(clean)
            }
        }

    fun resolveColorImageUrl(
        colorName: String,
        selectedBrand: String = brand,
        selectedSize: String = "",
        displayColors: List<ProductColor> = availableColors
    ): String {
        val cleanColor = colorName.trim()
        val cleanBrand = selectedBrand.trim().ifBlank { brand }
        val cleanSize = selectedSize.trim()
        if (cleanColor.isNotBlank()) {
            // 1. Exact Brand + Size + Color variant image
            if (cleanSize.isNotBlank()) {
                variantPrices.firstOrNull {
                    it.imageUrl.isNotBlank() &&
                        variantTokenMatches(it.brand, cleanBrand) &&
                        variantTokenMatches(it.size, cleanSize, isSizeField = true) &&
                        variantTokenMatches(it.colorName, cleanColor)
                }?.let { return it.imageUrl.trim() }
            }
            // 2. Brand + Color variant image
            variantPrices.firstOrNull {
                it.imageUrl.isNotBlank() &&
                    variantTokenMatches(it.brand, cleanBrand) &&
                    variantTokenMatches(it.colorName, cleanColor)
            }?.let { return it.imageUrl.trim() }
            // 3. Any Brand + Color variant image
            variantPrices.firstOrNull {
                it.imageUrl.isNotBlank() &&
                    variantTokenMatches(it.colorName, cleanColor)
            }?.let { return it.imageUrl.trim() }

            // 4. Match against gallery images by color keyword or color index
            val baseGallery = buildList {
                if (imageUrl.isNotBlank()) add(imageUrl.trim())
                galleryUrls.forEach { url ->
                    val u = url.trim()
                    if (u.isNotBlank() && !contains(u)) add(u)
                }
            }
            if (baseGallery.size > 1) {
                baseGallery.firstOrNull { it.contains(cleanColor, ignoreCase = true) }?.let { return it }
                val effectiveColors = displayColors.ifEmpty { availableColors }
                val colorIdx = effectiveColors.indexOfFirst { it.name.equals(cleanColor, ignoreCase = true) }
                if (colorIdx >= 0) {
                    return baseGallery[colorIdx % baseGallery.size]
                }
            }
        }
        return imageUrl.trim().ifBlank { allImageUrls.firstOrNull().orEmpty() }
    }

    fun variantsForBrand(selectedBrand: String): List<ProductVariantPrice> {
        val cleanBrand = selectedBrand.trim()
        if (cleanBrand.isBlank()) return variantPrices
        return variantPrices.filter { variantTokenMatches(it.brand, cleanBrand) }
    }

    fun formatVariantSummary(
        selectedBrand: String,
        selectedColorName: String,
        selectedSize: String,
        formattedAmount: String
    ): String {
        val b = selectedBrand.trim().ifBlank { brand.ifBlank { "Standard" } }
        val c = selectedColorName.trim().ifBlank { "Default" }
        val s = selectedSize.trim().ifBlank { "Standard" }
        return "($b/$c, $s, $formattedAmount)"
    }

    fun resolveVariantPriceEntry(
        selectedBrand: String = brand,
        selectedSize: String = availableSizes.firstOrNull() ?: "",
        selectedColor: String = availableColors.firstOrNull()?.name ?: ""
    ): ProductVariantPrice? {
        if (variantPrices.isEmpty()) return null
        val cleanBrand = selectedBrand.trim().ifBlank { brand }
        val cleanSize = selectedSize.trim().ifBlank { availableSizes.firstOrNull() ?: "Standard" }
        val cleanColor = selectedColor.trim().ifBlank { availableColors.firstOrNull()?.name ?: "Default" }

        // 1. Exact Brand + Size + Color
        variantPrices.firstOrNull {
            variantTokenMatches(it.brand, cleanBrand) &&
                variantTokenMatches(it.size, cleanSize, isSizeField = true) &&
                variantTokenMatches(it.colorName, cleanColor)
        }?.let { return it }

        // 2. Brand + Size (any color fallback if exact color isn't listed for that size)
        variantPrices.firstOrNull {
            variantTokenMatches(it.brand, cleanBrand) &&
                variantTokenMatches(it.size, cleanSize, isSizeField = true)
        }?.let { return it }

        // 3. Brand + Color (for products differing primarily by Brand & Color)
        variantPrices.firstOrNull {
            variantTokenMatches(it.brand, cleanBrand) &&
                variantTokenMatches(it.colorName, cleanColor)
        }?.let { return it }

        // 4. Size + Color
        variantPrices.firstOrNull {
            variantTokenMatches(it.size, cleanSize, isSizeField = true) &&
                variantTokenMatches(it.colorName, cleanColor)
        }?.let { return it }

        // 5. Same Brand
        return variantPrices.firstOrNull { variantTokenMatches(it.brand, cleanBrand) }
    }

    fun minVariantAmount(): Double? = variantPrices.minOfOrNull { it.amount }
    fun maxVariantAmount(): Double? = variantPrices.maxOfOrNull { it.amount }

    fun calculatePrice(
        selectedBrand: String = brand,
        selectedSize: String = availableSizes.firstOrNull() ?: "",
        promoDiscountPercent: Int = 0,
        selectedColor: String = availableColors.firstOrNull()?.name ?: ""
    ): Double {
        val effectiveDiscount = if (promoDiscountPercent > 0) promoDiscountPercent else discountPercent
        val matchedVariant = resolveVariantPriceEntry(selectedBrand, selectedSize, selectedColor)
        if (matchedVariant != null && matchedVariant.amount > 0.0) {
            return if (effectiveDiscount > 0) {
                matchedVariant.amount * (1.0 - (effectiveDiscount / 100.0))
            } else {
                matchedVariant.amount
            }
        }

        var multiplier = 1.0
        // Brand multiplier
        if (selectedBrand.contains("Pro", ignoreCase = true) || selectedBrand.contains("Luxury", ignoreCase = true) || selectedBrand.contains("Apple", ignoreCase = true) || selectedBrand.contains("Gucci", ignoreCase = true)) {
            multiplier += 0.25
        } else if (selectedBrand.contains("Plus", ignoreCase = true) || selectedBrand.contains("Nike", ignoreCase = true)) {
            multiplier += 0.15
        }

        // Size multiplier (e.g. larger storage, bigger shoe, larger quantity, or shoe size number scaling)
        val cleanSizeDigits = selectedSize.filter { it.isDigit() }
        val sizeNum = cleanSizeDigits.toIntOrNull()
        val firstSizeNum = availableSizes.firstOrNull()?.filter { it.isDigit() }?.toIntOrNull()
        if (sizeNum != null && firstSizeNum != null) {
            if (sizeNum > firstSizeNum) {
                val diff = sizeNum - firstSizeNum
                multiplier += (diff * 0.015).coerceIn(0.0, 0.35)
            }
        } else if (sizeNum != null) {
            val baseSizeRef = 35.0
            val diff = sizeNum - baseSizeRef
            multiplier += (diff * 0.015).coerceIn(-0.15, 0.35)
        } else if (selectedSize.contains("XL") || selectedSize.contains("256") || selectedSize.contains("1kg")) {
            multiplier += 0.15
        } else if (selectedSize.contains("XXL") || selectedSize.contains("512") || selectedSize.contains("2kg")) {
            multiplier += 0.30
        }

        val calculated = basePrice * multiplier
        return if (effectiveDiscount > 0) {
            calculated * (1.0 - (effectiveDiscount / 100.0))
        } else {
            calculated
        }
    }

    fun calculateUndiscountedPrice(
        selectedBrand: String = brand,
        selectedSize: String = availableSizes.firstOrNull() ?: "",
        selectedColor: String = availableColors.firstOrNull()?.name ?: ""
    ): Double {
        val matchedVariant = resolveVariantPriceEntry(selectedBrand, selectedSize, selectedColor)
        if (matchedVariant != null && matchedVariant.amount > 0.0) {
            return matchedVariant.amount
        }

        var multiplier = 1.0
        if (selectedBrand.contains("Pro", ignoreCase = true) || selectedBrand.contains("Luxury", ignoreCase = true) || selectedBrand.contains("Apple", ignoreCase = true) || selectedBrand.contains("Gucci", ignoreCase = true)) {
            multiplier += 0.25
        } else if (selectedBrand.contains("Plus", ignoreCase = true) || selectedBrand.contains("Nike", ignoreCase = true)) {
            multiplier += 0.15
        }

        val cleanSizeDigits = selectedSize.filter { it.isDigit() }
        val sizeNum = cleanSizeDigits.toIntOrNull()
        val firstSizeNum = availableSizes.firstOrNull()?.filter { it.isDigit() }?.toIntOrNull()
        if (sizeNum != null && firstSizeNum != null) {
            if (sizeNum > firstSizeNum) {
                val diff = sizeNum - firstSizeNum
                multiplier += (diff * 0.015).coerceIn(0.0, 0.35)
            }
        } else if (sizeNum != null) {
            val baseSizeRef = 35.0
            val diff = sizeNum - baseSizeRef
            multiplier += (diff * 0.015).coerceIn(-0.15, 0.35)
        } else if (selectedSize.contains("XL") || selectedSize.contains("256") || selectedSize.contains("1kg")) {
            multiplier += 0.15
        } else if (selectedSize.contains("XXL") || selectedSize.contains("512") || selectedSize.contains("2kg")) {
            multiplier += 0.30
        }

        return (basePrice * multiplier).coerceAtLeast(0.0)
    }
}

data class Customer(
    val id: String = UUID.randomUUID().toString(),
    val fullName: String,
    val email: String,
    val phoneNumber: String,
    val deliveryAddress: String,
    val createdAt: Long = System.currentTimeMillis(),
    val isAdmin: Boolean = false,
    val wishlistProductIds: List<String> = emptyList(),
    val signUpPassword: String = "",
    val state: String = "",
    val pickupStationId: String = "",
    val deliveryZoneTier: String = "",
    val deliveryConditionId: String = "cond_pickup",
    val streetAddress: String = ""
)

@Immutable
data class CartReservationLock(
    val lockId: String,
    val productId: String,
    val variantKey: String,
    val quantity: Int,
    val reservedBySessionOrUser: String,
    val reservationExpiresAtMs: Long,
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean = reservationExpiresAtMs <= nowMs
}

data class AdminBargainConfig(
    val isActive: Boolean = true,
    val maxBargainDiscountPercent: Double = 10.0, // Legacy percentage field retained for backward compatibility
    val defaultBargainAmount: Double = 10.0, // Synced with lowest bracket deduction for backward compatibility
    val designatedCategory: String = "All", // Designated offer category ("All" or specific: "Clothes", "Shoes", "Bags", "Beauty Product", "Electronics", "Food", "Beverages")
    val categoryBargainAmounts: Map<String, Double> = emptyMap(), // Specific custom default amounts designated per category
    val minCheckoutThreshold: Double = 0.0, // Minimum checkout total required to activate bargaining (Default ₦0 for instant bargaining)
    val minBargainDeductibleAmount: Double = 10.0, // Minimum deductible amount (₦) in admin bracket & kind-offer fallback (e.g. ₦10)
    val maxBargainDeductibleAmount: Double = 100.0, // Maximum deductible amount (₦) in admin bracket for instant approval (e.g. ₦100)
    val bargainStepAmount: Double = 5.0 // Bracket step increment (₦) e.g. 5 -> ₦10, ₦15, ₦20, ₦25 ... ₦100
)

@Immutable
data class CartItem(
    val cartItemId: String = UUID.randomUUID().toString(),
    val product: Product,
    val selectedBrand: String,
    val selectedSize: String,
    val selectedColor: ProductColor,
    val unitPrice: Double,
    val originalPrice: Double = unitPrice,
    val isBargained: Boolean = false,
    val bargainNote: String = "",
    val quantity: Int
) {
    val totalCost: Double get() = product.costPrice * quantity
    val totalSelling: Double get() = unitPrice * quantity
    val itemProfit: Double get() = (totalSelling - totalCost).coerceAtLeast(totalSelling * 0.10)
    val tenPercentOfProfit: Double get() = itemProfit * 0.10
}

enum class PaymentMethod(
    val title: String,
    val subtitle: String,
    val isPaystackCompatibleOption: Boolean = true
) {
    PAYSTACK("Paystack One-Time Virtual Account", "30-min dynamic bank transfer • Auto-confirmed via Paystack Webhook", isPaystackCompatibleOption = true),
    SAVED_CARD("Paystack Instant Card / USSD / Saved Card", "Tokenized Paystack inline checkout with 2FA/OTP authentication", isPaystackCompatibleOption = true),
    WALLET("Shoppapp Wallet Balance", "Pay seamlessly using refunded / internal wallet credit", isPaystackCompatibleOption = true),
    @Deprecated("Consolidated into Paystack One-Time Virtual Account / Card-USSD")
    OPAY("Paystack One-Time Virtual Account", "Instant bank transfer settled digitally via Paystack", isPaystackCompatibleOption = true),
    @Deprecated("Removed in 100% cashless system; retained only for historical order decoding")
    MONIEPOINT("Legacy Transfer Record", "Historical order record", isPaystackCompatibleOption = false),
    @Deprecated("Removed in 100% cashless system; retained only for historical order decoding")
    PALMPAY("Legacy Transfer Record", "Historical order record", isPaystackCompatibleOption = false),
    @Deprecated("Removed in 100% cashless system; retained only for historical order decoding")
    POS_TRANSFER("Legacy POS Record", "Historical order record", isPaystackCompatibleOption = false),
    CASH_ON_DELIVERY("Pay on Arrival (Cashless Doorstep)", "Zero cash — inspect sealed parcel & settle digitally at doorstep via Paystack 1-Time Account or QR/SMS Link (1-Hr Inspection Escrow)", isPaystackCompatibleOption = true)
}

enum class CreditVerificationStatus(val label: String) {
    PENDING_CREDIT("Awaiting Paystack Webhook Confirmation"),
    PAYMENT_FAILED_UNCREDITED("PAYMENT FAILED / DECLINED — Not Credited"),
    CONFIRMED_CREDITED("PAYMENT CONFIRMED — Locked in Escrow"),
    NETWORK_DELAYED_PENDING("Awaiting Paystack Webhook Settlement")
}

enum class OrderStatus(val label: String) {
    PENDING_VERIFICATION("Awaiting Digital Payment"),
    CONFIRMED("LOCKED IN ESCROW • PROCESSING"),
    VERIFIED("LOCKED IN ESCROW • READY FOR DISPATCH"),
    OUT_FOR_DELIVERY("Out for Delivery (4-Digit OTP Required)"),
    DELIVERED("Delivered • 1-Hr Inspection Window"),
    CANCELLED("Cancelled / Refunded")
}

@Immutable
data class StatusUpdate(
    val status: OrderStatus,
    val timestamp: Long = System.currentTimeMillis(),
    val note: String = ""
)

@Immutable
data class Order(
    val orderId: String = "ORD-${System.currentTimeMillis().toString().takeLast(7)}",
    val customerId: String,
    val customerName: String,
    val customerEmail: String,
    val customerPhone: String,
    val deliveryAddress: String,
    val itemsSummary: String,
    val totalAmount: Double,
    val profit: Double = totalAmount * 0.15,
    val paymentMethod: PaymentMethod,
    val paymentAccount: String,
    val paymentReference: String,
    val senderName: String,
    val status: OrderStatus = OrderStatus.PENDING_VERIFICATION,
    val createdAt: Long = System.currentTimeMillis(),
    val verificationNote: String = "Awaiting digital Paystack payment confirmation",
    val receiptImageUrl: String = "",
    val statusUpdates: List<StatusUpdate> = emptyList(),
    val dispatchRiderWhatsapp: String = "",
    val partnerId: String = "",
    val partnerName: String = "",
    val partnerCommissionAmount: Double = 0.0,
    val partnerNetPayout: Double = 0.0,
    val isCreditAlertConfirmed: Boolean = false,
    val creditVerificationStatus: CreditVerificationStatus = CreditVerificationStatus.PENDING_CREDIT,
    val escrowStatus: EscrowStatus = EscrowStatus.NONE,
    val escrowAmount: Double = 0.0,
    val escrowReleaseAt: Long = 0L,
    val buyerConfirmedDeliveryAt: Long = 0L,
    val walletAmountUsed: Double = 0.0,
    val savedCardLast4: String = "",
    val cashlessState: CashlessEscrowState = CashlessEscrowState.UNPAID,
    val cashlessPaymentMode: CashlessPaymentMode = CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT,
    val virtualAccountNumber: String = "",
    val virtualBankName: String = "",
    val virtualAccountName: String = "",
    val virtualAccountExpiresAtMs: Long = 0L,
    val doorstepQrPayload: String = "",
    val doorstepPaymentUrl: String = "",
    val deliveryOtpHash: String = "",
    val customerDeliveryOtpPlain: String = "",
    val deliveredAtMs: Long = 0L,
    val escrowExpiresAtMs: Long = 0L,
    val otpVerifiedAtMs: Long = 0L,
    val otpGpsCoords: String = "",
    val disputeFlag: Boolean = false,
    val disputeCategory: String = "",
    val disputeReason: String = "",
    val disputePhotoUri: String = "",
    val partnerSplits: List<PartnerOrderSplit> = emptyList(),
    val chosenPaymentGroup: String = "",
    val chosenDeliveryChannel: String = "",
    val arrivalPaymentActivated: Boolean = false,
    val arrivalSavedCardUnlocked: Boolean = false,
    val arrivalActivationBatchCount: Int = 0,
    val arrivalActivatedByRole: String = "",
    val arrivalActivatedAtMs: Long = 0L,
    val sourcingOrigin: ProductSourcingOrigin = ProductSourcingOrigin.LOCAL_SOURCED,
    val savingsBreakdown: OrderSavingsBreakdown = OrderSavingsBreakdown(),
    val orderLineSnapshots: List<SubstitutedItemSnapshot> = emptyList(),
    val isSubstituted: Boolean = false,
    val substitutedAtMs: Long = 0L
)

@Immutable
data class SubstitutionPricingPreview(
    val newProductsSubtotal: Double,
    val newProductsPromoSavings: Double,
    val carriedProductPromoDiscount: Double,
    val appliedCouponDiscount: Double,
    val appliedLoyaltyDiscount: Double,
    val appliedBargainDiscount: Double,
    val deliveryFee: Double,
    val vatAmount: Double,
    val finalPayable: Double
) {
    val totalPreservedDiscounts: Double
        get() = (carriedProductPromoDiscount + appliedCouponDiscount + appliedLoyaltyDiscount + appliedBargainDiscount).coerceAtLeast(0.0)
    val totalAllSavings: Double
        get() = (newProductsPromoSavings + totalPreservedDiscounts).coerceAtLeast(0.0)
    val hasAnyDiscountOrEarning: Boolean
        get() = totalAllSavings > 0.01
}

@Immutable
data class OrderSavingsBreakdown(
    val productPromoDiscountAmount: Double = 0.0,
    val appliedCouponCode: String = "",
    val couponDiscountAmount: Double = 0.0,
    val loyaltyDiscountAmount: Double = 0.0,
    val loyaltyOfferLabel: String = "",
    val bargainDiscountAmount: Double = 0.0,
    val initialSubtotalBeforeDiscounts: Double = 0.0,
    val initialMerchandiseSubtotal: Double = 0.0,
    val deliveryFeeAmount: Double = 0.0,
    val vatAmount: Double = 0.0
) {
    val totalOrderLevelSavings: Double
        get() = (couponDiscountAmount + loyaltyDiscountAmount + bargainDiscountAmount).coerceAtLeast(0.0)
    val totalAllSavings: Double
        get() = (productPromoDiscountAmount + couponDiscountAmount + loyaltyDiscountAmount + bargainDiscountAmount).coerceAtLeast(0.0)
    val hasAnySavings: Boolean
        get() = totalAllSavings > 0.01

    fun computeAdjustedPayable(
        newProductsSubtotal: Double,
        newProductsPromoSavings: Double = 0.0,
        preservedDeliveryFee: Double = deliveryFeeAmount,
        preservedVat: Double = vatAmount
    ): SubstitutionPricingPreview {
        val safeSubtotal = newProductsSubtotal.coerceAtLeast(0.0)
        val safeNewPromo = newProductsPromoSavings.coerceAtLeast(0.0)
        val carriedProductPromo = (productPromoDiscountAmount - safeNewPromo)
            .coerceIn(0.0, safeSubtotal)
        val afterPromo = (safeSubtotal - carriedProductPromo).coerceAtLeast(0.0)
        val appliedCoupon = couponDiscountAmount.coerceIn(0.0, afterPromo)
        val afterCoupon = (afterPromo - appliedCoupon).coerceAtLeast(0.0)
        val appliedLoyalty = loyaltyDiscountAmount.coerceIn(0.0, afterCoupon)
        val afterLoyalty = (afterCoupon - appliedLoyalty).coerceAtLeast(0.0)
        val appliedBargain = bargainDiscountAmount.coerceIn(0.0, afterLoyalty)
        val netMerchandise = (afterLoyalty - appliedBargain).coerceAtLeast(0.0)
        val safeDelivery = preservedDeliveryFee.coerceAtLeast(0.0)
        val safeVat = preservedVat.coerceAtLeast(0.0)
        val finalPayable = (netMerchandise + safeDelivery + safeVat).coerceAtLeast(0.0)

        return SubstitutionPricingPreview(
            newProductsSubtotal = safeSubtotal,
            newProductsPromoSavings = safeNewPromo,
            carriedProductPromoDiscount = carriedProductPromo,
            appliedCouponDiscount = appliedCoupon,
            appliedLoyaltyDiscount = appliedLoyalty,
            appliedBargainDiscount = appliedBargain,
            deliveryFee = safeDelivery,
            vatAmount = safeVat,
            finalPayable = finalPayable
        )
    }

    fun toJsonString(): String = org.json.JSONObject().apply {
        put("productPromoDiscountAmount", productPromoDiscountAmount)
        put("appliedCouponCode", appliedCouponCode)
        put("couponDiscountAmount", couponDiscountAmount)
        put("loyaltyDiscountAmount", loyaltyDiscountAmount)
        put("loyaltyOfferLabel", loyaltyOfferLabel)
        put("bargainDiscountAmount", bargainDiscountAmount)
        put("initialSubtotalBeforeDiscounts", initialSubtotalBeforeDiscounts)
        put("initialMerchandiseSubtotal", initialMerchandiseSubtotal)
        put("deliveryFeeAmount", deliveryFeeAmount)
        put("vatAmount", vatAmount)
    }.toString()

    companion object {
        fun fromJsonString(raw: String?): OrderSavingsBreakdown {
            val clean = raw?.trim().orEmpty()
            if (clean.isBlank() || clean == "null" || clean == "{}") return OrderSavingsBreakdown()
            return try {
                val o = org.json.JSONObject(clean)
                OrderSavingsBreakdown(
                    productPromoDiscountAmount = o.optDouble("productPromoDiscountAmount", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                    appliedCouponCode = o.optString("appliedCouponCode", ""),
                    couponDiscountAmount = o.optDouble("couponDiscountAmount", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                    loyaltyDiscountAmount = o.optDouble("loyaltyDiscountAmount", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                    loyaltyOfferLabel = o.optString("loyaltyOfferLabel", ""),
                    bargainDiscountAmount = o.optDouble("bargainDiscountAmount", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                    initialSubtotalBeforeDiscounts = o.optDouble("initialSubtotalBeforeDiscounts", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                    initialMerchandiseSubtotal = o.optDouble("initialMerchandiseSubtotal", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                    deliveryFeeAmount = o.optDouble("deliveryFeeAmount", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                    vatAmount = o.optDouble("vatAmount", 0.0).takeIf { !it.isNaN() } ?: 0.0
                )
            } catch (_: Exception) {
                OrderSavingsBreakdown()
            }
        }

        fun parseLegacyFromText(vararg sources: String): OrderSavingsBreakdown {
            val combined = sources.filter { it.isNotBlank() }.joinToString(" ")
            if (combined.isBlank()) return OrderSavingsBreakdown()
            val couponMatch = Regex("""\[Coupon:\s*([^\s(-]+)\s*\(-₦([\d,]+(?:\.\d+)?)\)\]""", RegexOption.IGNORE_CASE).find(combined)
            val loyaltyMatch = Regex("""\[(?:Regular Customer[^\]]*Loyalty[^\]]*|Loyalty:[^\]]*)\(-₦([\d,]+(?:\.\d+)?)\)\]""", RegexOption.IGNORE_CASE).find(combined)
            val bargainMatch = Regex("""\[Bargain:\s*-₦([\d,]+(?:\.\d+)?)\]""", RegexOption.IGNORE_CASE).find(combined)
            val promoMatch = Regex("""\[Promo:\s*-₦([\d,]+(?:\.\d+)?)\]""", RegexOption.IGNORE_CASE).find(combined)
            fun parseAmt(raw: String?): Double = raw?.replace(",", "")?.toDoubleOrNull() ?: 0.0
            return OrderSavingsBreakdown(
                productPromoDiscountAmount = parseAmt(promoMatch?.groupValues?.getOrNull(1)),
                appliedCouponCode = couponMatch?.groupValues?.getOrNull(1).orEmpty(),
                couponDiscountAmount = parseAmt(couponMatch?.groupValues?.getOrNull(2)),
                loyaltyDiscountAmount = parseAmt(loyaltyMatch?.groupValues?.getOrNull(1)),
                loyaltyOfferLabel = if (loyaltyMatch != null) "Loyalty Offer" else "",
                bargainDiscountAmount = parseAmt(bargainMatch?.groupValues?.getOrNull(1))
            )
        }
    }
}

@Immutable
data class SubstitutedItemSnapshot(
    val productId: String = "",
    val title: String = "",
    val brand: String = "",
    val size: String = "",
    val colorName: String = "",
    val colorHex: String = "",
    val imageUrl: String = "",
    val quantity: Int = 1,
    val originalUnitPrice: Double = 0.0,
    val unitPrice: Double = 0.0,
    val discountPercent: Int = 0,
    val sku: String = "",
    val category: String = "",
    val isSubstituted: Boolean = false
) {
    val lineTotal: Double get() = unitPrice.coerceAtLeast(0.0) * quantity.coerceAtLeast(1)
    val effectiveOriginalUnitPrice: Double get() = maxOf(originalUnitPrice, unitPrice)
    val unitPromoSavings: Double get() = (effectiveOriginalUnitPrice - unitPrice).coerceAtLeast(0.0)

    companion object {
        fun listToJsonString(list: List<SubstitutedItemSnapshot>): String {
            if (list.isEmpty()) return ""
            val arr = org.json.JSONArray()
            list.forEach { s ->
                arr.put(org.json.JSONObject().apply {
                    put("productId", s.productId)
                    put("title", s.title)
                    put("brand", s.brand)
                    put("size", s.size)
                    put("colorName", s.colorName)
                    put("colorHex", s.colorHex)
                    put("imageUrl", s.imageUrl)
                    put("quantity", s.quantity)
                    put("originalUnitPrice", s.originalUnitPrice)
                    put("unitPrice", s.unitPrice)
                    put("discountPercent", s.discountPercent)
                    put("sku", s.sku)
                    put("category", s.category)
                    put("isSubstituted", s.isSubstituted)
                })
            }
            return arr.toString()
        }

        fun listFromJsonString(raw: String?): List<SubstitutedItemSnapshot> {
            val clean = raw?.trim().orEmpty()
            if (clean.isBlank() || clean == "null" || clean == "[]") return emptyList()
            return try {
                val arr = org.json.JSONArray(clean)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val title = o.optString("title", "")
                        if (title.isBlank()) continue
                        add(
                            SubstitutedItemSnapshot(
                                productId = o.optString("productId", ""),
                                title = title,
                                brand = o.optString("brand", ""),
                                size = o.optString("size", ""),
                                colorName = o.optString("colorName", ""),
                                colorHex = o.optString("colorHex", ""),
                                imageUrl = o.optString("imageUrl", ""),
                                quantity = o.optInt("quantity", 1).coerceAtLeast(1),
                                originalUnitPrice = o.optDouble("originalUnitPrice", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                                unitPrice = o.optDouble("unitPrice", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                                discountPercent = o.optInt("discountPercent", 0).coerceAtLeast(0),
                                sku = o.optString("sku", ""),
                                category = o.optString("category", ""),
                                isSubstituted = o.optBoolean("isSubstituted", false)
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

@Immutable
data class SubstitutedOrderItem(
    val product: Product,
    val quantity: Int = 1,
    val selectedBrand: String = product.brand,
    val selectedSize: String = product.availableSizes.firstOrNull() ?: "Standard",
    val selectedColor: String = product.availableColors.firstOrNull()?.name ?: "Default",
    val unitPrice: Double = product.calculatePrice(
        selectedBrand = selectedBrand,
        selectedSize = selectedSize,
        selectedColor = selectedColor
    ),
    val originalUnitPrice: Double = product.calculateUndiscountedPrice(
        selectedBrand = selectedBrand,
        selectedSize = selectedSize,
        selectedColor = selectedColor
    ).coerceAtLeast(unitPrice),
    val discountPercent: Int = product.discountPercent,
    val imageUrl: String = product.resolveColorImageUrl(
        colorName = selectedColor,
        selectedBrand = selectedBrand,
        selectedSize = selectedSize
    )
) {
    val lineTotal: Double get() = (unitPrice.coerceAtLeast(0.0) * quantity.coerceAtLeast(1))
    val lineOriginalTotal: Double get() = (originalUnitPrice.coerceAtLeast(unitPrice) * quantity.coerceAtLeast(1))
    val linePromoSavings: Double get() = (lineOriginalTotal - lineTotal).coerceAtLeast(0.0)
    val resolvedColorHex: String
        get() = product.availableColors.firstOrNull { it.name.equals(selectedColor, ignoreCase = true) }?.hex
            ?: product.variantPrices.firstOrNull { it.colorName.equals(selectedColor, ignoreCase = true) }?.colorHex
            ?: "#6B7280"

    fun toSnapshot(): SubstitutedItemSnapshot = SubstitutedItemSnapshot(
        productId = product.id,
        title = product.title,
        brand = selectedBrand.ifBlank { product.brand },
        size = selectedSize.ifBlank { "Standard" },
        colorName = selectedColor.ifBlank { "Default" },
        colorHex = resolvedColorHex,
        imageUrl = imageUrl.ifBlank {
            product.resolveColorImageUrl(selectedColor, selectedBrand, selectedSize)
        },
        quantity = quantity.coerceAtLeast(1),
        originalUnitPrice = originalUnitPrice.coerceAtLeast(unitPrice),
        unitPrice = unitPrice.coerceAtLeast(0.0),
        discountPercent = discountPercent.coerceAtLeast(0),
        sku = product.sku,
        category = product.category,
        isSubstituted = true
    )
}

data class SupabaseConfig(
    val url: String = "",
    val anonKey: String = "",
    val isConnected: Boolean = false
)

enum class PaystackPaymentChannelMode(
    val label: String,
    val shortTitle: String,
    val channels: List<String>,
    val summary: String
) {
    ALL_CHANNELS(
        label = "All Paystack Channels (1-Time Account • Card • USSD • QR)",
        shortTitle = "All Paystack Modes",
        channels = listOf("card", "bank", "bank_transfer", "ussd", "qr"),
        summary = "30-min One-Time Virtual Account, Card (Visa/MC/Verve), USSD & Doorstep QR"
    ),
    CARD_ONLY(
        label = "Debit / Credit Card via Paystack",
        shortTitle = "Card Only (Visa/MC/Verve)",
        channels = listOf("card"),
        summary = "Direct Mastercard, Verve & Visa payment secured by Paystack 3D-Secure"
    ),
    CARD_AND_TRANSFER(
        label = "Card + One-Time Virtual Account + USSD",
        shortTitle = "Card + 1-Time Account",
        channels = listOf("card", "bank_transfer", "bank", "ussd"),
        summary = "Debit/Credit Cards, 30-min Virtual Account Transfer and USSD"
    )
}

data class StoreProfileConfig(
    val storeName: String = "Shoppapp",
    val tagline: String = "100% Cashless Escrow-Protected Shopping",
    val phoneNumber: String = "",
    val secondaryPhoneNumber: String = "",
    val whatsappNumber: String = "",
    val supportEmail: String = "",
    val storeAddress: String = "",
    val opayAccountNumber: String = "",
    val opayAccountName: String = "Shoppapp",
    val moniepointAccountNumber: String = "",
    val moniepointAccountName: String = "Shoppapp",
    val palmpayAccountNumber: String = "",
    val palmpayAccountName: String = "Shoppapp",
    val posTerminalId: String = "",
    val posTerminalName: String = "",
    val extraBankName: String = "",
    val extraBankAccountNumber: String = "",
    val extraBankAccountName: String = "",
    val apkDownloadUrl: String = "",
    val latestAppVersionCode: Int = 1,
    val latestAppVersionName: String = "1.0",
    val updateReleaseNotes: String = "",
    val isMaintenanceMode: Boolean = false,
    val maintenanceMessage: String = "",
    val maintenanceStartedAt: Long = 0L,
    val paystackPublicKey: String = "",
    val paystackCallbackUrl: String = "depros://paystack-callback",
    val paystackEdgeFunctionBaseUrl: String = "",
    val paystackCardPaymentEnabled: Boolean = true,
    val paystackAcceptedCardBrands: String = "Mastercard, Verve, Visa",
    val paystackPreferredChannels: String = "card,bank,bank_transfer,ussd,qr",
    val payOnArrivalMinNaira: Double = 2000.0,
    val payOnArrivalMaxNaira: Double = 200000.0,
    val payOnArrivalEligibleZones: String = PayOnArrivalEligibilityConfig.DEFAULT_ELIGIBLE_ZONES_CSV,
    val vipPackagePriceNaira: Double = 10000.0,
    val vipPackageRules: String = "Curated luxury gift wrapping, fragile-care handling & priority concierge delivery for estates, hotels, and corporate venues.",
    val updatedAt: Long = 0L
)

data class ForwardedReceiptLog(
    val id: String = java.util.UUID.randomUUID().toString().take(8).uppercase(),
    val orderId: String,
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val portalTitle: String = "",
    val format: String = "PDF",
    val amount: Double = 0.0,
    val accountLabel: String = "",
    val paymentReference: String = "",
    val cloudDocumentUrl: String = "",
    val forwardedAt: Long = System.currentTimeMillis()
)

data class AppUpdateManifest(
    val versionCode: Int,
    val versionName: String,
    val releaseNotes: String,
    val downloadUrl: String
)

data class CustomerDeliveryInfo(
    val fullName: String = "",
    val phoneNumber: String = "",
    val deliveryAddress: String = ""
)

data class DeliveryOption(
    val id: String,
    val title: String,
    val price: Double,
    val description: String = "",
    val rules: String = ""
)

enum class PreOrderStatus(val label: String) {
    PENDING("Awaiting Admin Review"),
    PROCESSING("Admin Processing & Sourcing"),
    CONFIRMED_AVAILABLE("Item Available & Confirmed"),
    COMPLETED("Order Completed / Fulfilled"),
    DECLINED("Unable to Source / Declined")
}

enum class PreOrderFulfillmentSource(val label: String) {
    ADMIN_DIRECT("Admin Direct Supply (Central Stock)"),
    PARTNER_SOURCED("Privately Sourced via Partner (Admin-Handled)")
}

enum class OfflinePreOrderPaymentStatus(val label: String) {
    PENDING_OFFLINE("Pending Offline Settlement (Outside Paystack)"),
    PAID_OFFLINE_CONFIRMED("Paid Offline Confirmed by Admin")
}

@Immutable
data class PreOrderRequest(
    val id: String = "REQ-${UUID.randomUUID().toString().take(6).uppercase()}",
    val customerId: String,
    val customerName: String,
    val customerPhone: String,
    val productName: String,
    val brandName: String,
    val category: String = "Shoppapp Item",
    val preferredSize: String = "Standard",
    val preferredColor: String = "Any",
    val quantity: Int = 1,
    val deliveryAddress: String = "",
    val targetBudget: Double = 0.0,
    val description: String = "",
    val photoUrl: String = "",
    val status: PreOrderStatus = PreOrderStatus.PENDING,
    val createdAt: Long = System.currentTimeMillis(),
    val adminResponse: String = "",
    val adminQuotedPrice: Double = 0.0,
    val customerReply: String = "",
    val fulfillmentSource: PreOrderFulfillmentSource = PreOrderFulfillmentSource.ADMIN_DIRECT,
    val internalSourcedPartnerId: String = "",
    val internalSourcedPartnerName: String = "",
    val offlinePaymentStatus: OfflinePreOrderPaymentStatus = OfflinePreOrderPaymentStatus.PENDING_OFFLINE,
    val paymentChannel: String = "OFFLINE_ONLY",
    val adminNotes: String = ""
)

@Immutable
data class UgcSafetyReport(
    val id: String = "UGC-${UUID.randomUUID().toString().take(8).uppercase()}",
    val targetSenderName: String,
    val messageId: String,
    val messageExcerpt: String,
    val reason: String,
    val roomId: String = "",
    val reportedAt: Long = System.currentTimeMillis()
)

enum class CatalogSortOption(val label: String) {
    FEATURED("Featured"),
    NEWEST("Newest"),
    PRICE_LOW_HIGH("Price: Low → High"),
    PRICE_HIGH_LOW("Price: High → Low"),
    TOP_RATED("Top Rated"),
    ON_PROMO("On Promo")
}

enum class PriceRangeFilter(val label: String, val minPrice: Double?, val maxPrice: Double?) {
    ALL("All Prices", null, null),
    UNDER_25K("Under ₦25k", null, 25000.0),
    RANGE_25K_100K("₦25k – ₦100k", 25000.0, 100000.0),
    OVER_100K("Over ₦100k", 100000.0, null)
}

data class PromoCoupon(
    val code: String,
    val discountPercent: Int,
    val minOrderAmount: Double = 0.0,
    val isActive: Boolean = true,
    val description: String = ""
)

data class ProductReview(
    val id: String = UUID.randomUUID().toString(),
    val productId: String,
    val customerId: String,
    val customerName: String,
    val rating: Int,
    val comment: String,
    val createdAt: Long = System.currentTimeMillis(),
    val isVerifiedPurchase: Boolean = true,
    val productTitle: String = "",
    val adminReply: String = "",
    val adminRepliedAt: Long = 0L
)

enum class CatalogBrowseMode(val label: String) {
    CAROUSEL_AND_GRID("Row + Grid"),
    CATEGORY_SHELVES("Shelves ↕↔"),
    WIDE_MATRIX_2D("2D Matrix ↕↔")
}


