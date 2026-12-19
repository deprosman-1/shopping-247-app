package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.PartnerAgreementStatus
import com.example.data.model.PartnerFolderTransaction
import com.example.data.model.PartnerOrganization
import com.example.data.model.PartnerProductSubmission
import com.example.data.model.PartnerSubmissionStatus
import com.example.data.model.PartnerTransactionType
import com.example.data.model.PartnershipChatMessage
import com.example.data.model.PartnershipInterestRequest
import com.example.data.model.PartnershipInterestStatus
import com.example.data.model.ProductColor
import com.example.util.PartnershipActivityCategory
import com.example.util.PartnershipHistoryBuilder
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
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PartnershipHistoryBuilderTest {

    private lateinit var app: Application
    private lateinit var viewModel: MainViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("depros_admin_settings", Context.MODE_PRIVATE)
            .edit().clear().commit()
        viewModel = MainViewModel(app)
        runBlocking {
            repeat(6) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                delay(25)
            }
        }
    }

    @After
    fun tearDown() {
        try { viewModel.endLiveCall() } catch (_: Exception) {}
        try { viewModel.viewModelScope.cancel() } catch (_: Exception) {}
        com.example.data.local.DeprosDatabase.resetInstanceForTests(app)
    }

    @Test
    fun formatTimestamp_includesYearDateTimeAndMinutes() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 19, 14, 7, 45)
            set(Calendar.MILLISECOND, 0)
        }
        val parts = PartnershipHistoryBuilder.formatTimestamp(cal.timeInMillis)
        assertEquals("2026", parts.year)
        assertTrue(parts.date.contains("19") && parts.date.contains("2026"))
        assertTrue(parts.timeWithMinutesAndSeconds.contains("07"))
        assertEquals("07", parts.minuteOfHour)
        assertTrue(parts.formattedLine.contains("Year: 2026"))
        assertTrue(parts.formattedLine.contains("Date:"))
        assertTrue(parts.formattedLine.contains("Time:"))
        assertTrue(parts.formattedLine.contains("07 min"))
    }

    @Test
    fun buildEntries_aggregatesAllActions_andScopesByPartnerOrGlobal() {
        val t0 = 1_797_650_000_000L
        val interest = PartnershipInterestRequest(
            id = "PINT-1",
            customerId = "cust-p1",
            customerName = "Amaka Obi",
            customerPhone = "08031234567",
            businessName = "Amaka Luxe",
            officeAddress = "12 Allen Ave, Ikeja",
            productCategories = listOf("Bags", "Shoes"),
            status = PartnershipInterestStatus.ACCEPTED,
            adminReply = "Welcome aboard! Fill the MOU.",
            createdAt = t0,
            updatedAt = t0 + 60_000L
        )
        val partner = PartnerOrganization(
            id = "PRT-100",
            businessName = "Amaka Luxe",
            ownerName = "Amaka Obi",
            ownerPhone = "08031234567",
            businessAddress = "12 Allen Ave, Ikeja",
            primaryCategory = "Bags",
            agreementDate = "19 Dec 2026",
            status = PartnerAgreementStatus.FINALIZED,
            createdAt = t0 + 120_000L,
            adminSignedAt = t0 + 180_000L,
            adminCounterSignatureName = "Shoppapp Director",
            customerId = "cust-p1"
        )
        val otherPartner = PartnerOrganization(
            id = "PRT-999",
            businessName = "Other Vendor",
            ownerName = "Tunde",
            ownerPhone = "08099998888",
            businessAddress = "Abuja",
            primaryCategory = "Electronics",
            agreementDate = "18 Dec 2026",
            createdAt = t0,
            customerId = "cust-other"
        )
        val submission = PartnerProductSubmission(
            id = "PSUB-1",
            partnerId = "PRT-100",
            partnerName = "Amaka Luxe",
            category = "Bags",
            productName = "Leather Tote",
            brand = "AMAKA",
            quantity = 10,
            sizesCsv = "One Size",
            colors = listOf(ProductColor("Tan", "#D97706")),
            sellingPrice = 35_000.0,
            imageUrl = "",
            status = PartnerSubmissionStatus.UPLOADED_TO_SUPABASE,
            submittedAt = t0 + 240_000L,
            verifiedAt = t0 + 300_000L,
            uploadedToCloudAt = t0 + 360_000L
        )
        val txn = PartnerFolderTransaction(
            id = "PTXN-1",
            partnerId = "PRT-100",
            partnerName = "Amaka Luxe",
            type = PartnerTransactionType.ORDER_CONFIRMED_SALE,
            productName = "Leather Tote",
            quantity = 1,
            grossAmount = 35_000.0,
            commissionProfitAmount = 3_500.0,
            partnerNetAmount = 31_500.0,
            orderId = "ORD-55",
            timestamp = t0 + 420_000L
        )
        val chat = PartnershipChatMessage(
            id = "PMSG-1",
            threadKey = "partner:PRT-100",
            partnerId = "PRT-100",
            customerId = "cust-p1",
            customerPhone = "08031234567",
            senderName = "Amaka Obi",
            senderRole = "PARTNER",
            text = "Please confirm batch arrival time.",
            timestamp = t0 + 480_000L
        )

        val scopedEntries = PartnershipHistoryBuilder.buildEntries(
            interestRequests = listOf(interest),
            partners = listOf(partner, otherPartner),
            submissions = listOf(submission),
            transactions = listOf(txn),
            chatMessages = listOf(chat),
            scopedPartnerIds = setOf("PRT-100"),
            scopedCustomerId = "cust-p1",
            scopedCustomerPhone = "08031234567",
            scopedCustomerName = "Amaka Obi",
            filterGlobal = false
        )

        // 2 interest + 2 MOU + 3 product lifecycle + 1 txn + 1 chat = 9 entries
        assertEquals(9, scopedEntries.size)
        assertTrue(scopedEntries.none { it.partnerLabel.contains("PRT-999") })
        assertEquals(PartnershipActivityCategory.CHAT, scopedEntries.first().category)
        assertTrue(scopedEntries.any { it.category == PartnershipActivityCategory.INTEREST && it.title.contains("Sent") })
        assertTrue(scopedEntries.any { it.category == PartnershipActivityCategory.INTEREST && it.title.contains("Admin Response") })
        assertTrue(scopedEntries.any { it.category == PartnershipActivityCategory.MOU && it.title.contains("Filled") })
        assertTrue(scopedEntries.any { it.category == PartnershipActivityCategory.MOU && it.title.contains("Counter-Signed") })
        assertTrue(scopedEntries.any { it.category == PartnershipActivityCategory.PRODUCTS && it.title.contains("Uploaded to Admin") })
        assertTrue(scopedEntries.any { it.category == PartnershipActivityCategory.ACTIVITIES })

        val globalEntries = PartnershipHistoryBuilder.buildEntries(
            interestRequests = listOf(interest),
            partners = listOf(partner, otherPartner),
            submissions = listOf(submission),
            transactions = listOf(txn),
            chatMessages = listOf(chat),
            filterGlobal = true
        )
        assertEquals(10, globalEntries.size)
        assertFalse(globalEntries.none { it.partnerLabel.contains("PRT-999") })
    }

    @Test
    fun sendPartnershipChatMessage_persistsAndAppearsInHistory() {
        var sentOk = false
        viewModel.sendPartnershipChatMessage(
            threadKey = "partner:PRT-TEST",
            partnerId = "PRT-TEST",
            customerId = "cust-t1",
            customerPhone = "08011223344",
            senderName = "Test Partner",
            senderRole = "PARTNER",
            text = "Uploaded 5 new sneakers for verification."
        ) { ok, _ -> sentOk = ok }

        assertTrue(sentOk)
        val saved = viewModel.partnershipChatMessages.value
        assertEquals(1, saved.size)
        assertEquals("Uploaded 5 new sneakers for verification.", saved.first().text)
        assertEquals("PARTNER", saved.first().senderRole)

        val rawPref = app.getSharedPreferences("depros_admin_settings", Context.MODE_PRIVATE)
            .getString("partnership_chat_messages_json", "")
        assertTrue(rawPref!!.contains("Uploaded 5 new sneakers for verification."))
    }
}
