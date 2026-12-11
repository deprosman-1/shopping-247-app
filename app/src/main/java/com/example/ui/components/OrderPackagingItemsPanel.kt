package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.Order
import com.example.data.model.Product
import com.example.ui.theme.AccentGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.SuccessGreen
import com.example.util.OrderPackagingItem
import com.example.util.OrderSlipFormatter
import com.example.util.ProductImageHelper

/**
 * Rich visual packaging manifest for Admin order inspection & dispatch packing.
 * Displays each ordered product's variant-matched image (with tap-to-zoom),
 * prominent unit quantity, brand, size, color swatch, SKU, pricing, and an
 * interactive packing verification toggle.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OrderPackagingItemsPanel(
    order: Order,
    products: List<Product>,
    modifier: Modifier = Modifier,
    headerTitle: String = "PACKAGING MANIFEST & ITEMS",
    profitText: String? = null,
    showPackingChecklist: Boolean = true
) {
    val context = LocalContext.current
    val packagingItems = remember(order.orderId, order.itemsSummary, order.partnerName, products) {
        OrderSlipFormatter.resolveOrderPackagingItems(order, products)
    }
    var packedIndices by rememberSaveable(order.orderId) {
        mutableStateOf(emptySet<Int>())
    }
    var zoomItem by remember { mutableStateOf<OrderPackagingItem?>(null) }

    zoomItem?.let { target ->
        val variantLabel = listOf(target.brand, target.size, target.colorName)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
        ZoomableImageDialog(
            imageUrl = target.imageUrl,
            title = buildString {
                append("${target.quantity}x ${target.productTitle}")
                if (variantLabel.isNotBlank()) append(" ($variantLabel)")
            },
            category = target.category,
            onDismiss = { zoomItem = null }
        )
    }

    val totalUnits = remember(packagingItems) { packagingItems.sumOf { it.quantity } }
    val allPacked = showPackingChecklist &&
        packagingItems.isNotEmpty() &&
        packedIndices.size >= packagingItems.size

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.2.dp,
            color = if (allPacked) {
                SuccessGreen.copy(alpha = 0.65f)
            } else {
                CyberCyan.copy(alpha = 0.45f)
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_packaging_items_panel_${order.orderId}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header Summary Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Inventory,
                        contentDescription = "Packaging Manifest",
                        tint = if (allPacked) SuccessGreen else CyberCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = headerTitle,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = if (allPacked) SuccessGreen else CyberCyan
                        )
                        if (packagingItems.isNotEmpty()) {
                            Text(
                                text = "${packagingItems.size} product line(s) • $totalUnits total unit(s) • Tap photo to zoom",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!profitText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = SuccessGreen.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "Profit: $profitText",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black,
                                color = SuccessGreen,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (showPackingChecklist && packagingItems.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (allPacked) {
                                SuccessGreen.copy(alpha = 0.18f)
                            } else {
                                AccentGold.copy(alpha = 0.16f)
                            }
                        ) {
                            Text(
                                text = if (allPacked) {
                                    "ALL PACKED ✓"
                                } else {
                                    "${packedIndices.size}/${packagingItems.size} PACKED"
                                },
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black,
                                color = if (allPacked) SuccessGreen else AccentGold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            if (packagingItems.isEmpty()) {
                Text(
                    text = order.itemsSummary.ifBlank { "No items recorded in this order." },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                packagingItems.forEachIndexed { idx, item ->
                    val isPacked = packedIndices.contains(idx)
                    val cardBorderColor by animateColorAsState(
                        targetValue = if (isPacked) {
                            SuccessGreen.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        },
                        label = "packBorderColor"
                    )
                    val cardBgColor by animateColorAsState(
                        targetValue = if (isPacked) {
                            SuccessGreen.copy(alpha = 0.08f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f)
                        },
                        label = "packBgColor"
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = cardBgColor,
                        border = BorderStroke(1.dp, cardBorderColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_packaging_item_card_${order.orderId}_$idx")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            // Product Thumbnail with Quantity Badge & Zoom Trigger
                            Box(
                                modifier = Modifier
                                    .size(78.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { zoomItem = item }
                                    .testTag("admin_packaging_item_image_${order.orderId}_$idx")
                            ) {
                                AsyncImage(
                                    model = ProductImageHelper.buildImageRequest(
                                        context = context,
                                        imageUrl = item.imageUrl,
                                        category = item.category,
                                        title = item.productTitle,
                                        highRes = false
                                    ),
                                    contentDescription = "${item.productTitle} product photo",
                                    contentScale = ContentScale.Crop,
                                    filterQuality = FilterQuality.High,
                                    modifier = Modifier.fillMaxSize()
                                )

                                // High-contrast Quantity Pill
                                Surface(
                                    shape = RoundedCornerShape(bottomEnd = 8.dp),
                                    color = if (item.quantity > 1) AccentGold else Color(0xFF0F172A).copy(alpha = 0.88f),
                                    modifier = Modifier.align(Alignment.TopStart)
                                ) {
                                    Text(
                                        text = "${item.quantity}x",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (item.quantity > 1) Color.Black else Color.White,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }

                                // Zoom Hint Icon
                                Surface(
                                    shape = RoundedCornerShape(topStart = 7.dp),
                                    color = Color.Black.copy(alpha = 0.68f),
                                    modifier = Modifier.align(Alignment.BottomEnd)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ZoomIn,
                                        contentDescription = "Zoom product photo",
                                        tint = Color.White,
                                        modifier = Modifier
                                            .padding(3.dp)
                                            .size(13.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            // Detailed Packaging & Variant Information
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${idx + 1}. ${item.productTitle}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                // SKU / Category / Partner Origin Line
                                val metaTokens = buildList {
                                    if (item.sku.isNotBlank()) add("SKU: ${item.sku}")
                                    if (item.category.isNotBlank()) add(item.category)
                                    if (item.partnerName.isNotBlank()) {
                                        val icon = item.partnerIdentifierIcon.takeIf { it.isNotBlank() }?.let { "$it " } ?: ""
                                        add("${icon}Partner: ${item.partnerName}")
                                    }
                                }
                                if (metaTokens.isNotEmpty()) {
                                    Text(
                                        text = metaTokens.joinToString(" • "),
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                // Packaging Variant Specs Chips (Qty, Brand, Size, Color w/ Swatch)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    PackagingSpecBadge(
                                        label = "QTY: ${item.quantity}",
                                        highlight = item.quantity > 1
                                    )
                                    if (item.brand.isNotBlank()) {
                                        PackagingSpecBadge(label = "Brand: ${item.brand}")
                                    }
                                    if (item.size.isNotBlank()) {
                                        PackagingSpecBadge(
                                            label = "Size: ${item.size}",
                                            accentColor = CyberCyan
                                        )
                                    }
                                    if (item.colorName.isNotBlank()) {
                                        PackagingSpecBadge(
                                            label = "Color: ${item.colorName}",
                                            swatchColorHex = item.colorHex
                                        )
                                    }
                                }

                                // Price & Total Line
                                if (item.unitPriceText.isNotBlank() || item.lineTotalText.isNotBlank()) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(top = 2.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (item.unitPriceText.isNotBlank()) {
                                                "Unit: ${item.unitPriceText}"
                                            } else {
                                                "Item Total"
                                            },
                                            fontSize = 10.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (item.lineTotalText.isNotBlank()) {
                                            Text(
                                                text = item.lineTotalText,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Black,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }

                            if (showPackingChecklist) {
                                Spacer(modifier = Modifier.width(4.dp))
                                IconButton(
                                    onClick = {
                                        packedIndices = if (isPacked) {
                                            packedIndices - idx
                                        } else {
                                            packedIndices + idx
                                        }
                                    },
                                    modifier = Modifier
                                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("admin_packaging_item_pack_toggle_${order.orderId}_$idx")
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            imageVector = if (isPacked) {
                                                Icons.Default.CheckCircle
                                            } else {
                                                Icons.Default.RadioButtonUnchecked
                                            },
                                            contentDescription = if (isPacked) {
                                                "Packed ${item.productTitle}"
                                            } else {
                                                "Mark ${item.productTitle} as packed"
                                            },
                                            tint = if (isPacked) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Text(
                                            text = if (isPacked) "Packed" else "Pack",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isPacked) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PackagingSpecBadge(
    label: String,
    highlight: Boolean = false,
    accentColor: Color? = null,
    swatchColorHex: Long? = null
) {
    val bgColor = when {
        highlight -> AccentGold.copy(alpha = 0.22f)
        accentColor != null -> accentColor.copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    }
    val textColor = when {
        highlight -> AccentGold
        accentColor != null -> accentColor
        else -> MaterialTheme.colorScheme.onSurface
    }
    val borderColor = when {
        highlight -> AccentGold.copy(alpha = 0.6f)
        accentColor != null -> accentColor.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    }

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bgColor,
        border = BorderStroke(0.8.dp, borderColor)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        ) {
            if (swatchColorHex != null) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(Color(swatchColorHex))
                        .border(0.8.dp, MaterialTheme.colorScheme.outline, CircleShape)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Compact horizontal product thumbnail & spec strip for preview order cards
 * (Customer Folders list, Escrow Ledger entries, and Sales Analytics cards).
 * Tapping any thumbnail opens a high-resolution zoom preview.
 */
@Composable
fun OrderPackagingThumbnailStrip(
    order: Order,
    products: List<Product>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val packagingItems = remember(order.orderId, order.itemsSummary, order.partnerName, products) {
        OrderSlipFormatter.resolveOrderPackagingItems(order, products)
    }
    if (packagingItems.isEmpty()) return

    var zoomItem by remember { mutableStateOf<OrderPackagingItem?>(null) }

    zoomItem?.let { target ->
        val variantLabel = listOf(target.brand, target.size, target.colorName)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
        ZoomableImageDialog(
            imageUrl = target.imageUrl,
            title = buildString {
                append("${target.quantity}x ${target.productTitle}")
                if (variantLabel.isNotBlank()) append(" ($variantLabel)")
            },
            category = target.category,
            onDismiss = { zoomItem = null }
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("admin_order_thumbnail_strip_${order.orderId}"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        packagingItems.forEachIndexed { idx, item ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier
                    .widthIn(max = 210.dp)
                    .clickable { zoomItem = item }
                    .testTag("admin_order_thumb_chip_${order.orderId}_$idx")
            ) {
                Row(
                    modifier = Modifier.padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        AsyncImage(
                            model = ProductImageHelper.buildImageRequest(
                                context = context,
                                imageUrl = item.imageUrl,
                                category = item.category,
                                title = item.productTitle,
                                highRes = false
                            ),
                            contentDescription = "${item.productTitle} preview",
                            contentScale = ContentScale.Crop,
                            filterQuality = FilterQuality.Medium,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            shape = RoundedCornerShape(bottomEnd = 6.dp),
                            color = if (item.quantity > 1) AccentGold else Color(0xFF0F172A).copy(alpha = 0.85f),
                            modifier = Modifier.align(Alignment.TopStart)
                        ) {
                            Text(
                                text = "${item.quantity}x",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                color = if (item.quantity > 1) Color.Black else Color.White,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = item.productTitle,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val variantLine = listOf(item.brand, item.size, item.colorName)
                            .filter { it.isNotBlank() }
                            .joinToString(" • ")
                        if (variantLine.isNotBlank()) {
                            Text(
                                text = variantLine,
                                fontSize = 9.5.sp,
                                color = CyberCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (item.lineTotalText.isNotBlank() || item.sku.isNotBlank()) {
                            Text(
                                text = listOf(item.sku.takeIf { it.isNotBlank() }, item.lineTotalText.takeIf { it.isNotBlank() })
                                    .filterNotNull()
                                    .joinToString(" • "),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
