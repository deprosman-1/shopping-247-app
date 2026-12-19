package com.example

import android.app.Application
import android.os.Looper
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BargainBracketRuleTest {

    private lateinit var app: Application
    private lateinit var viewModel: MainViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("depros_admin_settings", android.content.Context.MODE_PRIVATE)
            .edit().clear().commit()
        viewModel = MainViewModel(app)
        pumpLooper()
    }

    @After
    fun tearDown() {
        try { viewModel.endLiveCall() } catch (_: Exception) {}
        try { viewModel.viewModelScope.cancel() } catch (_: Exception) {}
        com.example.data.local.DeprosDatabase.resetInstanceForTests(app)
    }

    private fun pumpLooper() = runBlocking {
        repeat(6) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(25)
        }
    }

    @Test
    fun evaluateBargainDeduction_approvesInsideBracketAndFallsBackToLowestOnBelowOrBeyond() {
        // Default bracket: ₦10 – ₦100, step ₦5
        val cfg = viewModel.adminBargainConfig.value
        assertEquals(10.0, cfg.minBargainDeductibleAmount, 0.01)
        assertEquals(100.0, cfg.maxBargainDeductibleAmount, 0.01)
        assertEquals(5.0, cfg.bargainStepAmount, 0.01)

        // Inside bracket (₦25) -> instant approval
        val midRes = viewModel.evaluateBargainDeduction(checkoutTotal = 5_000.0, proposedDeductionAmount = 25.0)
        assertFalse(midRes.isKindOfferFallback)
        assertFalse(midRes.isCappedAtMax)
        assertEquals(25.0, midRes.approvedDeductionAmount, 0.01)
        assertEquals(4_975.0, midRes.approvedPrice, 0.01)
        assertTrue(midRes.message.contains("Instant Approval"))
        assertFalse(midRes.message.contains("admin bracket"))
        assertFalse(midRes.message.contains("100"))

        // Exact lower boundary (₦10) -> instant approval
        val minRes = viewModel.evaluateBargainDeduction(checkoutTotal = 5_000.0, proposedDeductionAmount = 10.0)
        assertFalse(minRes.isKindOfferFallback)
        assertEquals(10.0, minRes.approvedDeductionAmount, 0.01)
        assertEquals(4_990.0, minRes.approvedPrice, 0.01)

        // Exact upper boundary (₦100) -> instant approval
        val maxRes = viewModel.evaluateBargainDeduction(checkoutTotal = 5_000.0, proposedDeductionAmount = 100.0)
        assertFalse(maxRes.isKindOfferFallback)
        assertEquals(100.0, maxRes.approvedDeductionAmount, 0.01)
        assertEquals(4_900.0, maxRes.approvedPrice, 0.01)

        // Below minimum (₦5) -> kind offer of lowest bracket amount (₦10)
        val belowRes = viewModel.evaluateBargainDeduction(checkoutTotal = 5_000.0, proposedDeductionAmount = 5.0)
        assertTrue(belowRes.isKindOfferFallback)
        assertTrue(belowRes.isCappedAtMax)
        assertEquals(10.0, belowRes.approvedDeductionAmount, 0.01)
        assertEquals(4_990.0, belowRes.approvedPrice, 0.01)
        assertTrue(belowRes.message.contains("below"))
        assertTrue(belowRes.message.contains("kind offer"))
        assertFalse(belowRes.message.contains("admin bracket"))
        assertFalse(belowRes.message.contains("100"))

        // Beyond maximum (₦500) -> kind offer of lowest bracket amount (₦10)
        val beyondRes = viewModel.evaluateBargainDeduction(checkoutTotal = 5_000.0, proposedDeductionAmount = 500.0)
        assertTrue(beyondRes.isKindOfferFallback)
        assertTrue(beyondRes.isCappedAtMax)
        assertEquals(10.0, beyondRes.approvedDeductionAmount, 0.01)
        assertEquals(4_990.0, beyondRes.approvedPrice, 0.01)
        assertTrue(beyondRes.message.contains("beyond"))
        assertTrue(beyondRes.message.contains("kind offer"))
        assertFalse(beyondRes.message.contains("admin bracket"))
    }

    @Test
    fun updateBargainConfig_persistsCustomBracketAndRespectsCategoryAndActiveState() {
        viewModel.updateBargainConfig(
            isActive = true,
            designatedCategory = "Shoes",
            minThreshold = 1_000.0,
            minDeductibleAmount = 50.0,
            maxDeductibleAmount = 500.0,
            stepAmount = 50.0
        )

        val updated = viewModel.adminBargainConfig.value
        assertEquals(50.0, updated.minBargainDeductibleAmount, 0.01)
        assertEquals(500.0, updated.maxBargainDeductibleAmount, 0.01)
        assertEquals(50.0, updated.bargainStepAmount, 0.01)

        // Matching category, inside new bracket (₦250) -> approved
        val shoeOk = viewModel.evaluateBargainDeduction(10_000.0, 250.0, category = "Shoes")
        assertFalse(shoeOk.isKindOfferFallback)
        assertEquals(9_750.0, shoeOk.approvedPrice, 0.01)

        // Matching category, beyond new bracket (₦800) -> kind offer of ₦50
        val shoeBeyond = viewModel.evaluateBargainDeduction(10_000.0, 800.0, category = "Shoes")
        assertTrue(shoeBeyond.isKindOfferFallback)
        assertEquals(50.0, shoeBeyond.approvedDeductionAmount, 0.01)
        assertEquals(9_950.0, shoeBeyond.approvedPrice, 0.01)

        // Non-matching category -> no discount
        val wrongCat = viewModel.evaluateBargainDeduction(10_000.0, 250.0, category = "Clothes")
        assertEquals(0.0, wrongCat.approvedDeductionAmount, 0.01)
        assertEquals(10_000.0, wrongCat.approvedPrice, 0.01)

        // Legacy evaluateBargain delegates to same bracket rule
        val viaLegacy = viewModel.evaluateBargain(catalogPrice = 10_000.0, proposedPrice = 9_800.0, category = "Shoes")
        assertFalse(viaLegacy.isKindOfferFallback)
        assertEquals(200.0, viaLegacy.approvedDeductionAmount, 0.01)
        assertEquals(9_800.0, viaLegacy.approvedPrice, 0.01)

        // Deactivated bargain -> no discount
        viewModel.toggleBargainActive(false)
        val inactiveRes = viewModel.evaluateBargainDeduction(10_000.0, 200.0, category = "Shoes")
        assertEquals(0.0, inactiveRes.approvedDeductionAmount, 0.01)
        assertEquals(10_000.0, inactiveRes.approvedPrice, 0.01)
    }

    @Test
    fun partnerMouPdf_includesActiveBargainBracketRuleForAgreedAndDeclinedPartners() {
        val cfg = com.example.data.model.AdminBargainConfig(
            isActive = true,
            minBargainDeductibleAmount = 25.0,
            maxBargainDeductibleAmount = 250.0,
            bargainStepAmount = 25.0
        )
        val store = viewModel.storeProfile.value

        val agreedPartner = com.example.data.model.PartnerOrganization(
            id = "PTR-BARGAIN-YES",
            businessName = "Test Agreed Partner",
            ownerName = "Ada",
            ownerPhone = "08011112222",
            businessAddress = "12 Allen Avenue, Ikeja",
            primaryCategory = "Clothes",
            agreementDate = "19 Dec 2026",
            bargainAgreed = true
        )
        val agreedStream = java.io.ByteArrayOutputStream()
        com.example.util.PartnerDocumentExporter.writePartnerMouPdf(agreedStream, agreedPartner, store, cfg)
        val agreedPdfText = String(agreedStream.toByteArray())
        assertTrue(agreedPdfText.startsWith("%PDF"))
        assertTrue(agreedPdfText.contains("AGREED"))
        assertTrue(agreedPdfText.contains("N25 to N250"))
        assertTrue(agreedPdfText.contains("step N25"))
        assertTrue(agreedPdfText.contains("N25 kind offer"))

        val declinedPartner = agreedPartner.copy(id = "PTR-BARGAIN-NO", bargainAgreed = false)
        val declinedStream = java.io.ByteArrayOutputStream()
        com.example.util.PartnerDocumentExporter.writePartnerMouPdf(declinedStream, declinedPartner, store, cfg)
        val declinedPdfText = String(declinedStream.toByteArray())
        assertTrue(declinedPdfText.startsWith("%PDF"))
        assertTrue(declinedPdfText.contains("DECLINED"))
        assertTrue(declinedPdfText.contains("N25 to N250"))
    }
}
