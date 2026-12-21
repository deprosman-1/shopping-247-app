package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DeprosDatabase
import com.example.data.model.CashlessEscrowState
import com.example.data.model.EscrowStatus
import com.example.data.model.HostingPeriodUnit
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PartnerAgreementStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.ProductColor
import com.example.data.model.RefundReasonCategory
import com.example.data.model.RefundSettlementChoice
import com.example.data.model.ReturnRefundStatus
import com.example.data.model.SalesReportPeriod
import com.example.util.PartnerDocumentExporter
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MultiPartnerEscrowGovernanceUpgradeTest {

    private lateinit var app: Application
    private lateinit var viewModel: MainViewModel

    @Before
    fun setUp() {
        runBlocking {
            app = ApplicationProvider.getApplicationContext()
            app.getSharedPreferences("smartshop_prefs", Context.MODE_PRIVATE).edit().clear().commit()
            app.getSharedPreferences("depros_admin_settings", Context.MODE_PRIVATE).edit().clear().commit()
            viewModel = MainViewModel(app)
            pumpLooper()
        }
    }

    @After
    fun tearDown() {
        try {
            viewModel.viewModelScope.cancel()
        } catch (_: Exception) {}
        DeprosDatabase.resetInstanceForTests(app)
    }

    private suspend fun pumpLooper(cycles: Int = 10) {
        repeat(cycles) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(35)
        }
    }

    private suspend fun setupPartnerWithMouAndProduct(
        prodId: String,
        title: String,
        price: Double,
        partnerName: String,
        ownerPhone: String,
        commissionPct: Double,
        hostingFee: Double,
        residualBalance: Double,
        subaccountCode: String,
        accountNumber: String = "0123456789"
    ): Pair<String, Product> {
        var partnerId = ""
        viewModel.submitPartnerAgreementApplication(
            businessName = partnerName,
            ownerName = "$partnerName Owner",
            ownerPhone = ownerPhone,
            businessAddress = "Port Harcourt, Rivers State",
            primaryCategory = "Electronics",
            opayAccountNumber = "",
            opayAccountName = partnerName,
            moniepointAccountNumber = "",
            moniepointAccountName = partnerName,
            agreementDate = "20 Dec 2026",
            hostingDuration = "12 Months",
            agreedQuantityPerPeriod = 20,
            periodUnit = HostingPeriodUnit.PER_MONTH,
            monthlyHostingPayment = hostingFee,
            stipulatedCommissionPercent = commissionPct,
            partnerSignatureName = "$partnerName Director",
            partnerSignatureStrokes = "0.1:0.2,0.8:0.8",
            paystackBankCode = "058",
            paystackAccountNumber = accountNumber,
            paystackAccountName = partnerName,
            paystackSubaccountCode = subaccountCode,
            isBusinessAccountVerified = true,
            verifiedBusinessBankName = "GTBank",
            residualBalanceNaira = residualBalance,
            partnerLegalPractitionerName = "Barr. Chinedu Okeke, Esq.",
            partnerLegalPractitionerRank = "Senior Legal Practitioner",
            partnerLegalPractitionerSignatureStrokes = "0.1:0.4,0.9:0.6",
            partnerLegalPractitionerSignedTime = "10:15:00",
            partnerLegalPractitionerSignedDate = "2026-12-20"
        ) { org ->
            partnerId = org.id
        }
        pumpLooper(4)
        viewModel.finalizePartnerAgreement(
            partnerId = partnerId,
            adminSignatoryName = "Shoppapp Chief Admin",
            adminStrokes = "0.2:0.2,0.9:0.7",
            commissionPercent = commissionPct,
            agreedQtyPerPeriod = 20,
            periodUnit = HostingPeriodUnit.PER_MONTH,
            monthlyHostingPayment = hostingFee,
            hostingDuration = "12 Months",
            opayNumber = "",
            opayName = partnerName,
            moniepointNumber = "",
            moniepointName = partnerName,
            paystackBankCode = "058",
            paystackAccountNumber = accountNumber,
            paystackAccountName = partnerName,
            paystackSubaccountCode = subaccountCode,
            adminLegalPractitionerName = "Chief A. B. Danjuma, SAN",
            adminLegalPractitionerRank = "Principal Counsel (Admin)",
            adminLegalPractitionerSignatureStrokes = "0.1:0.5,0.8:0.3",
            adminLegalPractitionerSignedTime = "11:00:00",
            adminLegalPractitionerSignedDate = "2026-12-20"
        ) { _, _ -> }
        pumpLooper(4)

        val prod = Product(
            id = prodId,
            title = title,
            category = "Electronics",
            brand = "Shoppapp",
            availableBrands = listOf("Shoppapp"),
            availableSizes = listOf("Standard"),
            availableColors = listOf(ProductColor("Black", "#111827")),
            basePrice = price,
            stockQuantity = 12,
            imageUrl = "",
            description = "$title description",
            partnerId = partnerId,
            partnerName = partnerName,
            partnerCommissionPercent = commissionPct
        )
        viewModel.repository.saveProduct(prod)
        pumpLooper(4)
        return partnerId to prod
    }

    @Test
    fun partnerIsolation_andAdminMasterMetrics_strictlyScopeTenantDataAndExportCsv() {
        runBlocking {
            val (partnerAId, prodA) = setupPartnerWithMouAndProduct(
                prodId = "gov-prod-a",
                title = "Delta Solar Inverter",
                price = 50_000.0,
                partnerName = "Solaris Hub Ltd",
                ownerPhone = "08030001111",
                commissionPct = 10.0,
                hostingFee = 15_000.0,
                residualBalance = 140_000.0,
                subaccountCode = "ACCT_SOLARIS"
            )
            val (partnerBId, prodB) = setupPartnerWithMouAndProduct(
                prodId = "gov-prod-b",
                title = "Lagos Artisan Coffee Pack",
                price = 30_000.0,
                partnerName = "RoastCraft Nigeria",
                ownerPhone = "08030002222",
                commissionPct = 20.0,
                hostingFee = 10_000.0,
                residualBalance = 125_000.0,
                subaccountCode = "ACCT_ROAST"
            )

            // Order 1 belongs exclusively to Partner A
            viewModel.addToCart(prodA, "Shoppapp", "Standard", ProductColor("Black", "#111827"))
            pumpLooper(3)
            var ordA: Order? = null
            viewModel.placeOrder(
                customerName = "Ngozi Buyer",
                customerEmail = "ngozi@shoppapp.store",
                customerPhone = "08021110000",
                deliveryAddress = "GRA Phase 2, Port Harcourt",
                paymentMethod = PaymentMethod.PAYSTACK,
                paymentAccountOrTerminal = "Paystack 1-Time",
                paymentReference = "REF-GOV-A",
                senderName = "Ngozi Buyer",
                deliveryConditionTitle = "Standard",
                deliveryFeeAmount = 0.0,
                onSuccess = { ordA = it },
                onFailure = {}
            )
            pumpLooper(6)
            assertNotNull(ordA)
            viewModel.recordOrderCreditAlertReceived(ordA!!.orderId, "REF-GOV-A")
            pumpLooper(4)

            // Order 2 belongs exclusively to Partner B
            viewModel.addToCart(prodB, "Shoppapp", "Standard", ProductColor("Black", "#111827"))
            pumpLooper(3)
            var ordB: Order? = null
            viewModel.placeOrder(
                customerName = "Tunde Buyer",
                customerEmail = "tunde@shoppapp.store",
                customerPhone = "08022220000",
                deliveryAddress = "Ikeja, Lagos",
                paymentMethod = PaymentMethod.PAYSTACK,
                paymentAccountOrTerminal = "Paystack 1-Time",
                paymentReference = "REF-GOV-B",
                senderName = "Tunde Buyer",
                deliveryConditionTitle = "Standard",
                deliveryFeeAmount = 0.0,
                onSuccess = { ordB = it },
                onFailure = {}
            )
            pumpLooper(6)
            assertNotNull(ordB)
            viewModel.recordOrderCreditAlertReceived(ordB!!.orderId, "REF-GOV-B")
            pumpLooper(4)

            // Partner A snapshot must NEVER include Partner B's order, revenue, or global Admin GMV
            val snapA = viewModel.computePartnerIsolatedSnapshot(partnerAId, SalesReportPeriod.MONTHLY)
            assertEquals(partnerAId, snapA.partnerId)
            assertEquals("Solaris Hub Ltd", snapA.partnerName)
            assertEquals(50_000.0, snapA.grossSalesNaira, 0.5)
            assertEquals(45_000.0, snapA.lockedInEscrowNaira, 0.5)
            assertEquals(5_000.0, snapA.adminCommissionNaira, 0.5)
            assertTrue(snapA.transactions.none { it.orderId == ordB!!.orderId })
            assertEquals(6, snapA.intervalBreakdowns.size)

            // Partner B snapshot strictly scoped to Partner B
            val snapB = viewModel.computePartnerIsolatedSnapshot(partnerBId, SalesReportPeriod.MONTHLY)
            assertEquals(30_000.0, snapB.grossSalesNaira, 0.5)
            assertEquals(24_000.0, snapB.lockedInEscrowNaira, 0.5)
            assertTrue(snapB.transactions.none { it.orderId == ordA!!.orderId })

            // Admin Master Dashboard aggregates BOTH partners & supports partner drill-down
            val masterAll = viewModel.computeAdminMasterEscrowMetrics(SalesReportPeriod.MONTHLY, partnerFilterId = null)
            assertEquals(80_000.0, masterAll.totalSalesGrossNaira, 0.5)
            assertEquals(80_000.0, masterAll.totalLockedInEscrowNaira, 0.5)
            assertEquals(11_000.0, masterAll.adminTotalSplitShareNaira, 0.5)
            assertEquals(69_000.0, masterAll.partnerTotalSplitShareNaira, 0.5)
            assertEquals(6, masterAll.intervalBreakdowns.size)

            val masterDrillA = viewModel.computeAdminMasterEscrowMetrics(SalesReportPeriod.MONTHLY, partnerFilterId = partnerAId)
            assertEquals(50_000.0, masterDrillA.totalSalesGrossNaira, 0.5)

            // Partner CSV export only contains Partner A rows
            val partnerACsv = viewModel.buildEscrowCsvReport("PARTNER", partnerAId, SalesReportPeriod.MONTHLY)
            assertTrue(partnerACsv.contains(ordA!!.orderId))
            assertFalse(partnerACsv.contains(ordB!!.orderId))
        }
    }

    @Test
    fun refundFreeze_customerFirstSettlementEvenWithReuseChoice_forfeitsCommissionsAndCreditsCustomer() {
        runBlocking {
            val (partnerId, prod) = setupPartnerWithMouAndProduct(
                prodId = "gov-prod-ref",
                title = "Abuja Studio Headphones",
                price = 40_000.0,
                partnerName = "SoundCraft Ventures",
                ownerPhone = "08035550000",
                commissionPct = 15.0,
                hostingFee = 10_000.0,
                residualBalance = 130_000.0,
                subaccountCode = "ACCT_SOUND"
            )

            viewModel.addToCart(prod, "Shoppapp", "Standard", ProductColor("Black", "#111827"))
            pumpLooper(3)

            var placed: Order? = null
            viewModel.placeOrder(
                customerName = "Chiamaka Ojo",
                customerEmail = "chiamaka@shoppapp.store",
                customerPhone = "08090001234",
                deliveryAddress = "Wuse II, Abuja",
                paymentMethod = PaymentMethod.PAYSTACK,
                paymentAccountOrTerminal = "Paystack 1-Time",
                paymentReference = "REF-DISPUTE-01",
                senderName = "Chiamaka Ojo",
                deliveryConditionTitle = "Standard",
                deliveryFeeAmount = 0.0,
                onSuccess = { placed = it },
                onFailure = {}
            )
            pumpLooper(6)
            val ord = placed!!
            viewModel.recordOrderCreditAlertReceived(ord.orderId, "REF-DISPUTE-01")
            pumpLooper(4)

            // Customer clicks "Request Refund" and ticks REUSE_AFTER_CUSTOMER_CREDIT
            var freezeOk = false
            viewModel.submitCustomerRefundDisputeFreeze(
                orderId = ord.orderId,
                selectedReasons = listOf(
                    RefundReasonCategory.PHYSICAL_DAMAGE_TRANSPORT,
                    RefundReasonCategory.PRODUCT_MALFUNCTION
                ),
                additionalDetails = "Cracked earcup on unboxing.",
                proofUri = "",
                proofMediaType = "IMAGE",
                refundChoice = RefundSettlementChoice.REUSE_AFTER_CUSTOMER_CREDIT,
                bankName = "Zenith Bank",
                accountNumber = "2001234567",
                accountName = "Chiamaka Ojo"
            ) { ok, _ -> freezeOk = ok }
            pumpLooper(6)
            assertTrue(freezeOk)

            val disputeReq = viewModel.returnRequests.value.firstOrNull { it.orderId == ord.orderId }
            assertNotNull(disputeReq)
            assertEquals(ReturnRefundStatus.PENDING_REVIEW, disputeReq!!.status)
            assertEquals(RefundSettlementChoice.REUSE_AFTER_CUSTOMER_CREDIT, disputeReq.refundChoice)
            assertEquals("Zenith Bank", disputeReq.bankName)
            assertEquals("2001234567", disputeReq.accountNumber)
            assertTrue(disputeReq.slaExpiresAt >= disputeReq.frozenAt + (6L * 86_400_000L))
            assertTrue(disputeReq.slaExpiresAt <= disputeReq.frozenAt + (8L * 86_400_000L))

            val frozenLedgerEntry = viewModel.escrowLedger.value.firstOrNull { it.orderId == ord.orderId }
            assertNotNull(frozenLedgerEntry)
            assertEquals(CashlessEscrowState.DISPUTED_HOLD, frozenLedgerEntry?.cashlessState)
            assertTrue(frozenLedgerEntry?.disputeFlag == true)
            assertEquals(EscrowStatus.DISPUTED, frozenLedgerEntry?.status)

            // Master Admin metrics separate Frozen Disputed Funds cleanly from active escrow
            val masterFrozen = viewModel.computeAdminMasterEscrowMetrics(SalesReportPeriod.MONTHLY)
            assertEquals(40_000.0, masterFrozen.frozenDisputedFundsNaira, 0.5)
            assertEquals(0.0, masterFrozen.totalLockedInEscrowNaira, 0.5)

            // Admin resolves in Customer's favor -> Paystack settles Customer FIRST & forfeits commissions
            var settleOk = false
            viewModel.resolveDisputeCustomerFirstRefund(
                requestId = disputeReq.id,
                adminNote = "Approved Customer-first Paystack bank release."
            ) { ok, _ -> settleOk = ok }
            pumpLooper(6)
            assertTrue(settleOk)

            val settledReq = viewModel.returnRequests.value.first { it.id == disputeReq.id }
            assertEquals(ReturnRefundStatus.REFUNDED, settledReq.status)
            assertTrue(settledReq.customerFirstPayoutRef.startsWith("PSK-CUST-FIRST-"))
            assertTrue(settledReq.customerFirstSettledAt > 0L)
            assertTrue(settledReq.adminCommissionForfeited)
            assertTrue(settledReq.partnerCommissionForfeited)

            val settledOrder = viewModel.allOrders.value.first { it.orderId == ord.orderId }
            assertEquals(OrderStatus.CANCELLED, settledOrder.status)
            assertEquals(EscrowStatus.REFUNDED, settledOrder.escrowStatus)

            val ledgerEntry = viewModel.escrowLedger.value.first { it.orderId == ord.orderId }
            assertEquals(0.0, ledgerEntry.platformFeeAmount, 0.01)
            assertEquals(0.0, ledgerEntry.vendorPayoutAmount, 0.01)

            // Ensure Admin audit log captured before -> after transition
            assertTrue(
                viewModel.escrowAuditLogs.value.any {
                    it.orderId == ord.orderId &&
                        it.action == "CUSTOMER_FIRST_REFUND_SETTLED" &&
                        it.partnerId == partnerId &&
                        it.afterState.contains("COMMISSIONS_FORFEITED")
                }
            )
        }
    }

    @Test
    fun offlineSale_notRemovedFlag_hostingDay1LockUnlock_andMouLegalPdfExport() {
        runBlocking {
            // Partner C has ₦105,000 residual balance but ₦12,000 monthly hosting fee
            // Minimum residual threshold is ₦100,000 + ₦12,000 = ₦112,000 -> shortfall on Day 1!
            val (partnerId, prod) = setupPartnerWithMouAndProduct(
                prodId = "gov-prod-lock",
                title = "Benin Bronze Sculpted Lamp",
                price = 25_000.0,
                partnerName = "Heritage Crafts Limited",
                ownerPhone = "08070009999",
                commissionPct = 10.0,
                hostingFee = 12_000.0,
                residualBalance = 105_000.0,
                subaccountCode = "ACCT_HERITAGE"
            )

            // 1. Export MOU PDF with updated Sec 5.1-5.3 + Legal Practitioner Attestation columns
            val mouOrg = viewModel.partnerOrganizations.value.first { it.id == partnerId }
            assertEquals("Chief A. B. Danjuma, SAN", mouOrg.adminLegalPractitionerName)
            assertEquals("Barr. Chinedu Okeke, Esq.", mouOrg.partnerLegalPractitionerName)
            val pdfOut = ByteArrayOutputStream()
            PartnerDocumentExporter.writePartnerMouPdf(
                outputStream = pdfOut,
                partner = mouOrg,
                storeProfile = viewModel.storeProfile.value,
                adminBargainConfig = viewModel.adminBargainConfig.value
            )
            assertTrue("Expected non-empty PDF output", pdfOut.toByteArray().size > 200)

            // 2. Partner marks 2 units Sold Offline -> stock drops 12 -> 10 + audit log captured
            var offlineOk = false
            viewModel.markOfflineSaleAsSold(partnerId, prod.id, quantitySold = 2) { ok, _ -> offlineOk = ok }
            pumpLooper(5)
            assertTrue(offlineOk)
            val updatedProd = viewModel.allProducts.value.first { it.id == prod.id }
            assertEquals(10, updatedProd.stockQuantity)
            assertTrue(
                viewModel.escrowAuditLogs.value.any {
                    it.action == "OFFLINE_SALE_MARKED_SOLD" &&
                        it.beforeState == "STOCK=12" &&
                        it.afterState.contains("STOCK=10")
                }
            )

            // 3. Admin flags unremoved offline sale -> sets Not Removed from Catalog warning & Not Disbursed
            var flagOk = false
            viewModel.flagUnremovedOfflineSale(partnerId, prod.id, unreportedQty = 1) { ok, _ -> flagOk = ok }
            pumpLooper(5)
            assertTrue(flagOk)
            val complianceAfterFlag = viewModel.computeAdminPartnerComplianceRows().first { it.partnerId == partnerId }
            assertEquals(1, complianceAfterFlag.notRemovedOfflineSaleQty)
            assertEquals("Not Disbursed", complianceAfterFlag.defaultPaymentLabel)
            assertEquals("WARNING_NOT_REMOVED", complianceAfterFlag.mouComplianceStatus)

            // 4. Trigger 1st-of-month Hosting Fee Auto-Debit Sweep -> residual ₦105k < ₦112k locks catalog!
            var lockedCount = 0
            viewModel.runFirstOfMonthHostingFeeAutoDebitJob { _, locked, _ -> lockedCount = locked }
            pumpLooper(6)
            assertEquals(1, lockedCount)

            val lockedOrg = viewModel.partnerOrganizations.value.first { it.id == partnerId }
            assertTrue(lockedOrg.isCatalogLocked)
            assertEquals("UNPAID", lockedOrg.hostingFeeStatus)
            assertEquals("CATALOG LOCKED — HOSTING FEE UNPAID", lockedOrg.catalogLockReason)
            assertTrue(viewModel.allProducts.value.first { it.id == prod.id }.isCatalogLocked)

            // 5. Partner credits account by ₦20,000 -> residual ₦125k >= ₦112k -> Paystack deducts ₦12k & UNLOCKS!
            var unlockOk = false
            viewModel.creditPartnerHostingAndUnlockCatalog(partnerId, depositAmountNaira = 20_000.0) { ok, _ ->
                unlockOk = ok
            }
            pumpLooper(6)
            assertTrue(unlockOk)

            val unlockedOrg = viewModel.partnerOrganizations.value.first { it.id == partnerId }
            assertEquals(PartnerAgreementStatus.FINALIZED, unlockedOrg.status)
            assertFalse(unlockedOrg.isCatalogLocked)
            assertEquals("PAID", unlockedOrg.hostingFeeStatus)
            assertEquals(113_000.0, unlockedOrg.residualBalanceNaira, 0.5)
            assertFalse(viewModel.allProducts.value.first { it.id == prod.id }.isCatalogLocked)
        }
    }
}
