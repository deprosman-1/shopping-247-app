package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.ProductColor
import com.example.data.model.ProductVariantPrice
import com.example.ui.components.OrderPackagingItemsPanel
import com.example.ui.components.OrderPackagingThumbnailStrip
import com.example.ui.theme.MyApplicationTheme
import com.example.util.OrderSlipFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w480dp-h2400dp")
class AdminOrderPackagingDisplayTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleProducts(): List<Product> = listOf(
        Product(
            id = "prod-silk-1",
            title = "Silk Gown",
            category = "Women Fashion",
            brand = "Shoppapp",
            availableBrands = listOf("Shoppapp", "Zaria Couture"),
            availableSizes = listOf("M", "L", "XL"),
            availableColors = listOf(
                ProductColor("Red", "#DC2626"),
                ProductColor("Emerald", "#059669")
            ),
            basePrice = 15_000.0,
            stockQuantity = 10,
            imageUrl = "https://cdn.example.com/silk-gown-default.jpg",
            description = "Flowing silk evening gown",
            sku = "SKU-SILK-001",
            partnerId = "PRT-01",
            partnerName = "Zaria Fashion Hub",
            variantPrices = listOf(
                ProductVariantPrice(
                    brand = "Shoppapp",
                    size = "L",
                    colorName = "Red",
                    amount = 15_000.0,
                    colorHex = "#DC2626",
                    imageUrl = "https://cdn.example.com/silk-gown-red-L.jpg"
                )
            )
        ),
        Product(
            id = "prod-runner-2",
            title = "Air Max (2025)",
            category = "Shoes",
            brand = "Nike",
            availableBrands = listOf("Nike"),
            availableSizes = listOf("Size 42 (US 9)"),
            availableColors = listOf(
                ProductColor("Black", "#111827")
            ),
            basePrice = 110_000.0,
            stockQuantity = 5,
            imageUrl = "https://cdn.example.com/airmax-black.jpg",
            description = "Breathable running shoe",
            sku = "SKU-NIKE-42"
        )
    )

    private fun sampleOrder(): Order = Order(
        orderId = "ORD-PACK-901",
        customerId = "cust-901",
        customerName = "Chidinma Okafor",
        customerEmail = "chidinma@example.com",
        customerPhone = "08099887766",
        deliveryAddress = "18 Admiralty Way, Lekki [Delivery: Flat Shipping (₦2,000)]",
        itemsSummary = "2x Silk Gown (Shoppapp, L, Red) @ ₦15,000 each = ₦30,000;\n1x Air Max (2025) (Nike, Size 42 (US 9), Black) - ₦110000",
        totalAmount = 142_000.0,
        profit = 28_000.0,
        paymentMethod = PaymentMethod.PAYSTACK,
        paymentAccount = "Shoppapp Paystack Escrow",
        paymentReference = "PSK-PACK-901",
        senderName = "Chidinma Okafor",
        status = OrderStatus.VERIFIED
    )

    @Test
    fun resolveOrderPackagingItems_parsesQuantitiesVariantSpecsColorsAndResolvedImages() {
        val products = sampleProducts()
        val order = sampleOrder()

        val resolved = OrderSlipFormatter.resolveOrderPackagingItems(order, products)
        assertEquals(2, resolved.size)

        val gown = resolved[0]
        assertEquals(2, gown.quantity)
        assertEquals("Silk Gown", gown.productTitle)
        assertEquals("Shoppapp", gown.brand)
        assertEquals("L", gown.size)
        assertEquals("Red", gown.colorName)
        assertEquals(0xFFDC2626L, gown.colorHex)
        assertEquals("₦15,000", gown.unitPriceText)
        assertEquals("₦30,000", gown.lineTotalText)
        assertEquals("SKU-SILK-001", gown.sku)
        assertEquals("Zaria Fashion Hub", gown.partnerName)
        assertEquals("https://cdn.example.com/silk-gown-red-L.jpg", gown.imageUrl)
        assertTrue(gown.isMatchedInCatalog)

        val shoe = resolved[1]
        assertEquals(1, shoe.quantity)
        assertEquals("Air Max (2025)", shoe.productTitle)
        assertEquals("Nike", shoe.brand)
        assertEquals("Size 42 (US 9)", shoe.size)
        assertEquals("Black", shoe.colorName)
        assertNotNull(shoe.colorHex)
        assertEquals("₦110,000", shoe.lineTotalText)
        assertEquals("SKU-NIKE-42", shoe.sku)
        assertEquals("https://cdn.example.com/airmax-black.jpg", shoe.imageUrl)
        assertTrue(shoe.isMatchedInCatalog)

        // Legacy / archived product still parses cleanly without crashing
        val legacyOrder = order.copy(
            orderId = "ORD-LEGACY-1",
            itemsSummary = "3x Vintage Ankara Scarf (Unlisted, Standard, Royal Blue) @ ₦4,000 each = ₦12,000"
        )
        val legacyItems = OrderSlipFormatter.resolveOrderPackagingItems(legacyOrder, products)
        assertEquals(1, legacyItems.size)
        assertEquals(3, legacyItems[0].quantity)
        assertEquals("Vintage Ankara Scarf", legacyItems[0].productTitle)
        assertEquals("Royal Blue", legacyItems[0].colorName)
        assertFalse(legacyItems[0].isMatchedInCatalog)
    }

    @Test
    fun packagingItemsPanel_rendersAllProductImagesDetailsPackChecklistAndZoomDialog() {
        val products = sampleProducts()
        val order = sampleOrder()

        composeRule.setContent {
            MyApplicationTheme {
                OrderPackagingItemsPanel(
                    order = order,
                    products = products,
                    profitText = "+₦28,000"
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_packaging_items_panel_ORD-PACK-901").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_packaging_item_card_ORD-PACK-901_0").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_packaging_item_card_ORD-PACK-901_1").assertIsDisplayed()
        composeRule.onNodeWithText("2 product line(s) • 3 total unit(s)", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("0/2 PACKED").assertIsDisplayed()
        composeRule.onNodeWithText("1. Silk Gown").assertIsDisplayed()
        composeRule.onNodeWithText("2. Air Max (2025)").assertIsDisplayed()
        composeRule.onNodeWithText("SKU: SKU-SILK-001", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Size: L").assertIsDisplayed()
        composeRule.onNodeWithText("Color: Red").assertIsDisplayed()
        composeRule.onNodeWithText("Size: Size 42 (US 9)").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Silk Gown product photo").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Air Max (2025) product photo").assertIsDisplayed()

        // Mark both items packed
        composeRule.onNodeWithTag("admin_packaging_item_pack_toggle_ORD-PACK-901_0").performClick()
        composeRule.onNodeWithTag("admin_packaging_item_pack_toggle_ORD-PACK-901_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ALL PACKED ✓").assertIsDisplayed()

        // Tap product photo to open full-screen zoom inspection dialog
        composeRule.onNodeWithTag("admin_packaging_item_image_ORD-PACK-901_0").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("zoomable_image_dialog").assertIsDisplayed()
    }

    @Test
    fun packagingThumbnailStrip_rendersProductThumbnailsAndSpecsForPreviewCards() {
        val products = sampleProducts()
        val order = sampleOrder()

        composeRule.setContent {
            MyApplicationTheme {
                OrderPackagingThumbnailStrip(
                    order = order,
                    products = products
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_order_thumbnail_strip_ORD-PACK-901").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_order_thumb_chip_ORD-PACK-901_0").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_order_thumb_chip_ORD-PACK-901_1").assertIsDisplayed()
        composeRule.onNodeWithText("Silk Gown").assertIsDisplayed()
        composeRule.onNodeWithText("Air Max (2025)").assertIsDisplayed()
    }
}
