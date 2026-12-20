package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.MainViewModel
import com.example.data.model.Order
import com.example.data.model.OrderSavingsBreakdown
import com.example.data.model.Product
import com.example.data.model.SubstitutedOrderItem
import com.example.ui.theme.AccentGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.SuccessGreen
import com.example.util.ProductImageHelper
import java.text.NumberFormat
import java.util.Locale

private val DELIVERY_FEE_REGEX = Regex("""\[Delivery:[^\]]*₦([\d,]+(?:\.\d+)?)\s*\)?\]""")

@Composable
fun StorefrontSubstitutionDialog(
    order: Order,
    catalogProducts: List<Product>,
    countdownFormatted: String,
    onDismiss: () -> Unit,
    onConfirmSubstitution: (items: List<SubstitutedOrderItem>, note: String) -> Unit
) {
    val nairaFmt = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply { maximumFractionDigits = 0 }
    }
    val preservedDeliveryFee = remember(order.deliveryAddress, order.savingsBreakdown) {
        val fromAddr = DELIVERY_FEE_REGEX.find(order.deliveryAddress)
            ?.groupValues
            ?.getOrNull(1)
            ?.replace(",", "")
            ?.toDoubleOrNull()
        if (fromAddr != null && fromAddr > 0.0) fromAddr else order.savingsBreakdown.deliveryFeeAmount
    }
    val initialSavings = remember(order) {
        order.savingsBreakdown.takeIf { it.hasAnySavings || it.vatAmount > 0.0 || it.deliveryFeeAmount > 0.0 }
            ?: OrderSavingsBreakdown.parseLegacyFromText(order.verificationNote, order.itemsSummary)
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var selectedBrand by remember { mutableStateOf("All") }
    var note by remember { mutableStateOf("") }

    // Map productId -> selected SubstitutedOrderItem
    val selectedMap = remember { mutableStateMapOf<String, SubstitutedOrderItem>() }

    val activeCatalog = remember(catalogProducts) {
        catalogProducts.filter { it.stockQuantity > 0 && !it.isCatalogLocked }
    }
    val categories = remember(activeCatalog) {
        listOf("All") + activeCatalog.map { it.category.trim() }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val brands = remember(activeCatalog, selectedCategory) {
        val scoped = if (selectedCategory == "All") activeCatalog else activeCatalog.filter {
            it.category.equals(selectedCategory, ignoreCase = true)
        }
        listOf("All") + scoped.flatMap { listOf(it.brand) + it.availableBrands }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }
    val filteredCatalog = remember(activeCatalog, searchQuery, selectedCategory, selectedBrand) {
        val q = searchQuery.trim()
        activeCatalog.filter { prod ->
            val catOk = selectedCategory == "All" || prod.category.equals(selectedCategory, ignoreCase = true)
            val brandOk = selectedBrand == "All" ||
                prod.brand.equals(selectedBrand, ignoreCase = true) ||
                prod.availableBrands.any { it.equals(selectedBrand, ignoreCase = true) }
            val queryOk = q.isBlank() ||
                prod.title.contains(q, ignoreCase = true) ||
                prod.brand.contains(q, ignoreCase = true) ||
                prod.availableBrands.any { it.contains(q, ignoreCase = true) } ||
                prod.category.contains(q, ignoreCase = true) ||
                prod.sku.contains(q, ignoreCase = true) ||
                prod.description.contains(q, ignoreCase = true)
            catOk && brandOk && queryOk
        }
    }

    val selectedItems = selectedMap.values.toList()
    val newProductsSubtotal = selectedItems.sumOf { it.lineTotal }
    val newProductsPromoSavings = selectedItems.sumOf { it.linePromoSavings }
    val pricingPreview = initialSavings.computeAdjustedPayable(
        newProductsSubtotal = newProductsSubtotal,
        newProductsPromoSavings = newProductsPromoSavings,
        preservedDeliveryFee = preservedDeliveryFee,
        preservedVat = initialSavings.vatAmount
    )
    val newPayableAmount = pricingPreview.finalPayable
    val totalSelectedUnits = selectedItems.sumOf { it.quantity }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(top = 8.dp)
                .testTag("storefront_substitution_dialog_${order.orderId}")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Storefront,
                                    contentDescription = "Storefront Substitution",
                                    tint = CyberCyan,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Storefront • Substitute Order",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 15.sp,
                                    lineHeight = 18.sp,
                                    modifier = Modifier.testTag("storefront_sub_header_title")
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = AccentGold.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "$countdownFormatted LEFT",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFFB45309),
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                )
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("storefront_sub_close_button")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close Storefront Substitution")
                            }
                        }

                        Text(
                            text = "Order ${order.orderId} • Browse & pick replacement item(s) without leaving this page",
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("storefront_sub_header_subtitle")
                        )

                        // Search bar
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search all storefront products, brands, categories, SKU...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotBlank()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("storefront_sub_search_input")
                        )

                        // Category Filter Chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            categories.forEach { cat ->
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = {
                                        selectedCategory = cat
                                        selectedBrand = "All"
                                    },
                                    label = { Text(cat, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }

                        // Brand Filter Chips (when multiple brands exist)
                        if (brands.size > 2) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                brands.forEach { br ->
                                    FilterChip(
                                        selected = selectedBrand == br,
                                        onClick = { selectedBrand = br },
                                        label = { Text(br, fontSize = 10.5.sp) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Storefront Catalog List
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (filteredCatalog.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "No matching in-stock products found.",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Try another keyword, category, or brand.",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredCatalog, key = { it.id }) { prod ->
                            val currentSelection = selectedMap[prod.id]
                            StorefrontSubstitutionProductCard(
                                product = prod,
                                selection = currentSelection,
                                nairaFmt = nairaFmt,
                                onAddOrUpdate = { updatedItem ->
                                    selectedMap[prod.id] = updatedItem
                                },
                                onRemove = {
                                    selectedMap.remove(prod.id)
                                }
                            )
                        }
                    }
                }

                // Sticky Live Payable Override Footer
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 8.dp,
                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (selectedItems.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                selectedItems.forEach { item ->
                                    val thumbReq = ProductImageHelper.rememberImageRequest(
                                        imageUrl = item.imageUrl.ifBlank {
                                            item.product.resolveColorImageUrl(item.selectedColor, item.selectedBrand, item.selectedSize)
                                        },
                                        category = item.product.category,
                                        title = item.product.title
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = CyberCyan.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.45f))
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(start = 6.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
                                        ) {
                                            AsyncImage(
                                                model = thumbReq,
                                                contentDescription = item.product.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Column(modifier = Modifier.padding(end = 2.dp)) {
                                                Text(
                                                    text = "${item.quantity}x ${item.product.title}",
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${item.selectedBrand.ifBlank { item.product.brand }} • ${item.selectedSize} • ${item.selectedColor} • ${nairaFmt.format(item.lineTotal)}",
                                                    fontSize = 9.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            IconButton(
                                                onClick = { selectedMap.remove(item.product.id) },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = "Remove ${item.product.title}",
                                                    tint = Color(0xFFDC2626),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 180.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Initial Order Total",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = nairaFmt.format(order.totalAmount),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textDecoration = if (selectedItems.isNotEmpty()) TextDecoration.LineThrough else TextDecoration.None
                            )
                        }
                        if (selectedItems.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "New Product(s) Subtotal ($totalSelectedUnits unit${if (totalSelectedUnits == 1) "" else "s"})",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = nairaFmt.format(newProductsSubtotal),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (pricingPreview.carriedProductPromoDiscount > 0.0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Preserved Product Promo / Discount",
                                        fontSize = 10.5.sp,
                                        color = SuccessGreen,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "-${nairaFmt.format(pricingPreview.carriedProductPromoDiscount)}",
                                        fontSize = 10.5.sp,
                                        color = SuccessGreen,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            } else if (pricingPreview.newProductsPromoSavings > 0.0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Item Promo Discount (already applied)",
                                        fontSize = 10.5.sp,
                                        color = SuccessGreen,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "-${nairaFmt.format(pricingPreview.newProductsPromoSavings)}",
                                        fontSize = 10.5.sp,
                                        color = SuccessGreen,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                            if (pricingPreview.appliedCouponDiscount > 0.0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Preserved Coupon (${initialSavings.appliedCouponCode.ifBlank { "PROMO" }})",
                                        fontSize = 10.5.sp,
                                        color = SuccessGreen,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "-${nairaFmt.format(pricingPreview.appliedCouponDiscount)}",
                                        fontSize = 10.5.sp,
                                        color = SuccessGreen,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                            if (pricingPreview.appliedLoyaltyDiscount > 0.0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Preserved ${initialSavings.loyaltyOfferLabel.ifBlank { "Loyalty Offer" }}",
                                        fontSize = 10.5.sp,
                                        color = SuccessGreen,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "-${nairaFmt.format(pricingPreview.appliedLoyaltyDiscount)}",
                                        fontSize = 10.5.sp,
                                        color = SuccessGreen,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                            if (pricingPreview.appliedBargainDiscount > 0.0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Preserved Bargain Earnings",
                                        fontSize = 10.5.sp,
                                        color = SuccessGreen,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "-${nairaFmt.format(pricingPreview.appliedBargainDiscount)}",
                                        fontSize = 10.5.sp,
                                        color = SuccessGreen,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                            if (preservedDeliveryFee > 0.0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Delivery Fee (preserved)",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = nairaFmt.format(preservedDeliveryFee),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            if (pricingPreview.vatAmount > 0.0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "VAT (preserved)",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = nairaFmt.format(pricingPreview.vatAmount),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        }
                        }

                        if (selectedItems.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 12.dp)
                                ) {
                                    Text(
                                        text = "UPDATED PAYABLE AMOUNT",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = SuccessGreen
                                    )
                                    Text(
                                        text = if (pricingPreview.hasAnyDiscountOrEarning) {
                                            "Reflects promo, discount, loyalty & bargain earnings • Synced to Paystack"
                                        } else {
                                            "Overrides initial price in Paystack & all order notifications"
                                        },
                                        fontSize = 9.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = nairaFmt.format(newPayableAmount),
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Black,
                                    color = SuccessGreen,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.testTag("storefront_sub_new_payable_amount")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it },
                            label = { Text("Size / Color / Delivery Note (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            enabled = selectedItems.isNotEmpty() && MainViewModel.canSubstituteOrderWithinOneHour(order),
                            onClick = {
                                onConfirmSubstitution(selectedItems, note)
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("storefront_sub_confirm_button")
                        ) {
                            Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (selectedItems.isEmpty()) {
                                    "Select Replacement Product(s)"
                                } else {
                                    "Confirm Order Substitution • Pay ${nairaFmt.format(newPayableAmount)}"
                                },
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp,
                                lineHeight = 16.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StorefrontSubstitutionProductCard(
    product: Product,
    selection: SubstitutedOrderItem?,
    nairaFmt: NumberFormat,
    onAddOrUpdate: (SubstitutedOrderItem) -> Unit,
    onRemove: () -> Unit
) {
    val brandChoices = remember(product) {
        (listOf(product.brand) + product.availableBrands + product.variantPrices.map { it.brand })
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }
    val activeBrand = selection?.selectedBrand ?: (brandChoices.firstOrNull() ?: product.brand)
    val activeSize = selection?.selectedSize ?: (product.availableSizes.firstOrNull() ?: "Standard")
    val activeColor = selection?.selectedColor ?: (product.availableColors.firstOrNull()?.name ?: "Default")
    val effectiveUnitPrice = remember(product, activeBrand, activeSize, activeColor) {
        product.calculatePrice(
            selectedBrand = activeBrand,
            selectedSize = activeSize,
            selectedColor = activeColor
        )
    }
    val originalUnitPrice = remember(product, activeBrand, activeSize, activeColor) {
        product.calculateUndiscountedPrice(
            selectedBrand = activeBrand,
            selectedSize = activeSize,
            selectedColor = activeColor
        ).coerceAtLeast(effectiveUnitPrice)
    }
    val resolvedImgUrl = remember(product, activeColor, activeBrand, activeSize) {
        product.resolveColorImageUrl(activeColor, activeBrand, activeSize)
    }
    val imgModel = ProductImageHelper.rememberImageRequest(
        imageUrl = resolvedImgUrl,
        category = product.category,
        title = product.title
    )
    val isSelected = selection != null

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) CyberCyan.copy(alpha = 0.09f) else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (isSelected) 1.6.dp else 1.dp,
            color = if (isSelected) CyberCyan else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                if (selection == null) {
                    onAddOrUpdate(
                        SubstitutedOrderItem(
                            product = product,
                            quantity = 1,
                            selectedBrand = activeBrand,
                            selectedSize = activeSize,
                            selectedColor = activeColor,
                            unitPrice = effectiveUnitPrice,
                            originalUnitPrice = originalUnitPrice,
                            discountPercent = product.discountPercent,
                            imageUrl = resolvedImgUrl
                        )
                    )
                }
            }
            .testTag("storefront_sub_product_${product.id}")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = imgModel,
                        contentDescription = product.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = product.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$activeBrand • ${product.category}",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = AccentGold, modifier = Modifier.size(12.dp))
                        Text(String.format(Locale.US, "%.1f", product.rating), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = "• In stock: ${product.stockQuantity}",
                            fontSize = 10.sp,
                            color = SuccessGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = nairaFmt.format(effectiveUnitPrice),
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp,
                            color = SuccessGreen
                        )
                        if (product.discountPercent > 0 && originalUnitPrice > effectiveUnitPrice) {
                            Text(
                                text = nairaFmt.format(originalUnitPrice),
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textDecoration = TextDecoration.LineThrough
                            )
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = Color(0xFFDC2626).copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "-${product.discountPercent}%",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFDC2626),
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Full brand, size, and color swatch pickers when selected
            if (isSelected) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Selected: $activeBrand • Size $activeSize • $activeColor • Qty ${selection!!.quantity}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = CyberCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                if (brandChoices.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        brandChoices.forEach { br ->
                            FilterChip(
                                selected = activeBrand == br,
                                onClick = {
                                    val nextPrice = product.calculatePrice(br, activeSize, selectedColor = activeColor)
                                    val nextOriginal = product.calculateUndiscountedPrice(br, activeSize, activeColor).coerceAtLeast(nextPrice)
                                    val nextImg = product.resolveColorImageUrl(activeColor, br, activeSize)
                                    onAddOrUpdate(
                                        selection!!.copy(
                                            selectedBrand = br,
                                            unitPrice = nextPrice,
                                            originalUnitPrice = nextOriginal,
                                            imageUrl = nextImg
                                        )
                                    )
                                },
                                label = { Text("Brand: $br", fontSize = 10.sp) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("storefront_sub_brand_${product.id}_$br")
                            )
                        }
                    }
                }

                if (product.availableSizes.size > 1 || product.availableColors.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (product.availableSizes.size > 1) {
                            product.availableSizes.forEach { sz ->
                                FilterChip(
                                    selected = activeSize == sz,
                                    onClick = {
                                        val nextPrice = product.calculatePrice(activeBrand, sz, selectedColor = activeColor)
                                        val nextOriginal = product.calculateUndiscountedPrice(activeBrand, sz, activeColor).coerceAtLeast(nextPrice)
                                        val nextImg = product.resolveColorImageUrl(activeColor, activeBrand, sz)
                                        onAddOrUpdate(
                                            selection!!.copy(
                                                selectedSize = sz,
                                                unitPrice = nextPrice,
                                                originalUnitPrice = nextOriginal,
                                                imageUrl = nextImg
                                            )
                                        )
                                    },
                                    label = { Text("Size: $sz", fontSize = 10.sp) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("storefront_sub_size_${product.id}_$sz")
                                )
                            }
                        }
                        if (product.availableColors.size > 1) {
                            product.availableColors.forEach { clr ->
                                val swatchColor = remember(clr.hex) {
                                    try {
                                        Color(android.graphics.Color.parseColor(clr.hex))
                                    } catch (_: Exception) {
                                        Color(0xFF6B7280)
                                    }
                                }
                                FilterChip(
                                    selected = activeColor == clr.name,
                                    onClick = {
                                        val nextPrice = product.calculatePrice(activeBrand, activeSize, selectedColor = clr.name)
                                        val nextOriginal = product.calculateUndiscountedPrice(activeBrand, activeSize, clr.name).coerceAtLeast(nextPrice)
                                        val nextImg = product.resolveColorImageUrl(clr.name, activeBrand, activeSize)
                                        onAddOrUpdate(
                                            selection!!.copy(
                                                selectedColor = clr.name,
                                                unitPrice = nextPrice,
                                                originalUnitPrice = nextOriginal,
                                                imageUrl = nextImg
                                            )
                                        )
                                    },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(swatchColor)
                                        )
                                    },
                                    label = { Text(clr.name, fontSize = 10.sp) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("storefront_sub_color_${product.id}_${clr.name}")
                                )
                            }
                        }
                    }
                }
            }

            // Quantity / Select Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selection == null) {
                    OutlinedButton(
                        onClick = {
                            onAddOrUpdate(
                                SubstitutedOrderItem(
                                    product = product,
                                    quantity = 1,
                                    selectedBrand = activeBrand,
                                    selectedSize = activeSize,
                                    selectedColor = activeColor,
                                    unitPrice = effectiveUnitPrice,
                                    originalUnitPrice = originalUnitPrice,
                                    discountPercent = product.discountPercent,
                                    imageUrl = resolvedImgUrl
                                )
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("storefront_sub_add_${product.id}")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Select to Substitute", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text(
                        text = "Line Total: ${nairaFmt.format(selection.lineTotal)}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = CyberCyan,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (selection.quantity <= 1) onRemove()
                            else onAddOrUpdate(selection.copy(quantity = selection.quantity - 1))
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("storefront_sub_dec_${product.id}")
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Decrease quantity")
                    }
                    Text(
                        text = "${selection.quantity}",
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    IconButton(
                        onClick = {
                            if (selection.quantity < product.stockQuantity) {
                                onAddOrUpdate(selection.copy(quantity = selection.quantity + 1))
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("storefront_sub_inc_${product.id}")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Increase quantity")
                    }
                }
            }
        }
    }
}
