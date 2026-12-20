package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.MainViewModel
import com.example.data.model.AdminBargainConfig
import com.example.data.model.HostingPeriodUnit
import com.example.data.model.PartnerAgreementStatus
import com.example.data.model.PartnerFolderTransaction
import com.example.data.model.PartnerMouFinancialAnalysis
import com.example.data.model.PartnerOrganization
import com.example.data.model.PartnerProductSubmission
import com.example.data.model.PartnerSubmissionStatus
import com.example.data.model.PartnerTransactionType
import com.example.data.model.PartnershipInterestStatus
import com.example.data.model.ProductCategory
import com.example.data.model.SalesReportPeriod
import com.example.data.model.computePartnerMouProfitAnalysis
import com.example.data.remote.PaystackGatewayService
import com.example.ui.components.SignaturePadBox
import com.example.ui.components.SignaturePreviewBox
import com.example.ui.components.ZoomableImageDialog
import com.example.ui.theme.AccentGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.MoniepointBlue
import com.example.ui.theme.OPayGreen
import com.example.ui.theme.PaystackNavy
import com.example.ui.theme.PaystackTeal
import com.example.ui.theme.SuccessGreen
import com.example.util.PartnerDocumentExporter
import com.example.util.ProductImageHelper
import com.example.util.WhatsAppHelper
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminPartnerHubTab(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val partners by viewModel.partnerOrganizations.collectAsState()
    val submissions by viewModel.partnerSubmissions.collectAsState()
    val transactions by viewModel.partnerTransactions.collectAsState()
    val allProducts by viewModel.allProducts.collectAsState()
    val storeProfile by viewModel.storeProfile.collectAsState()
    val adminBargainConfig by viewModel.adminBargainConfig.collectAsState()
    val isSupabaseBusy by viewModel.isSupabaseBusy.collectAsState()
    val interestOffers by viewModel.partnershipInterestRequests.collectAsState()
    val partnershipChatMessages by viewModel.partnershipChatMessages.collectAsState()
    val usdToNgnRate by viewModel.usdToNgnRate.collectAsState()
    val usdRateSource by viewModel.usdRateSource.collectAsState()
    val isFetchingUsdRate by viewModel.isFetchingUsdRate.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.refreshUsdToNgnRateIfStale()
    }

    var section by rememberSaveable { mutableIntStateOf(0) } // 0=MOU Agreements, 1=Staging & Batch Cloud, 2=Folders & Analytics
    var selectedFolderId by rememberSaveable { mutableStateOf<String?>(null) }

    val nairaFormat = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply {
            maximumFractionDigits = 0
        }
    }
    val dateTimeFmt = remember { SimpleDateFormat("dd MMM yyyy • hh:mm:ss a", Locale.getDefault()) }

    val pendingMouCount = remember(partners) { partners.count { it.status == PartnerAgreementStatus.PENDING_FINALIZATION } }
    val pendingStageCount = remember(submissions) { submissions.count { it.status == PartnerSubmissionStatus.PENDING_ADMIN_VERIFICATION } }
    val verifiedStageCount = remember(submissions) { submissions.count { it.status == PartnerSubmissionStatus.VERIFIED_READY_FOR_CLOUD } }

    // PDF Save Launchers
    var pendingMouForSave by remember { mutableStateOf<PartnerOrganization?>(null) }
    val saveMouPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val p = pendingMouForSave
        if (uri != null && p != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    PartnerDocumentExporter.writePartnerMouPdf(out, p, storeProfile, adminBargainConfig)
                }
                Toast.makeText(context, "MOU PDF saved to device!", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                Toast.makeText(context, "Could not save MOU PDF.", Toast.LENGTH_SHORT).show()
            }
        }
        pendingMouForSave = null
    }

    var pendingReportForSave by remember { mutableStateOf<Pair<PartnerOrganization, SalesReportPeriod>?>(null) }
    val saveReportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val target = pendingReportForSave
        if (uri != null && target != null) {
            val (partner, period) = target
            val pProds = allProducts.filter { it.partnerId == partner.id }
            val pTxns = transactions.filter { it.partnerId == partner.id }
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    PartnerDocumentExporter.writeSalesReportPdf(out, partner, period, pProds, pTxns, storeProfile)
                }
                Toast.makeText(context, "${period.shortLabel} Sales Report PDF saved!", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                Toast.makeText(context, "Could not save report PDF.", Toast.LENGTH_SHORT).show()
            }
        }
        pendingReportForSave = null
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Sub-navigation Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = section == 0,
                onClick = { section = 0 },
                leadingIcon = { Icon(Icons.Default.Handshake, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = {
                    Text(
                        text = if (pendingMouCount > 0) "MOU Agreements ($pendingMouCount Pending)" else "MOU Agreements (${partners.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp
                    )
                },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentGold, selectedLabelColor = Color.Black),
                modifier = Modifier.testTag("admin_partner_section_mou")
            )
            FilterChip(
                selected = section == 1,
                onClick = { section = 1 },
                leadingIcon = { Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = {
                    Text(
                        text = "Staging (${pendingStageCount + verifiedStageCount})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp
                    )
                },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberCyan, selectedLabelColor = Color.Black),
                modifier = Modifier.testTag("admin_partner_section_staging")
            )
            FilterChip(
                selected = section == 2,
                onClick = { section = 2 },
                leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Folders & Analytics (${partners.size})", fontWeight = FontWeight.Bold, fontSize = 11.5.sp) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SuccessGreen, selectedLabelColor = Color.Black),
                modifier = Modifier.testTag("admin_partner_section_folders")
            )
            FilterChip(
                selected = section == 3,
                onClick = { section = 3 },
                leadingIcon = { Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = {
                    Text(
                        text = "History & Live Chat (${partnershipChatMessages.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp
                    )
                },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberCyan, selectedLabelColor = Color.Black),
                modifier = Modifier.testTag("admin_partner_section_history")
            )
        }

        when (section) {
            0 -> {
                if (interestOffers.isNotEmpty()) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        border = BorderStroke(1.2.dp, AccentGold.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth().testTag("admin_partnership_interest_offers_card")
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Customer Partnership Interest Offers (${interestOffers.size})",
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp,
                                color = AccentGold
                            )
                            interestOffers.forEach { offer ->
                                var replyInput by remember(offer.id) { mutableStateOf(offer.adminReply) }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        when (offer.status) {
                                            PartnershipInterestStatus.ACCEPTED -> SuccessGreen
                                            PartnershipInterestStatus.REJECTED -> Color(0xFFEF4444)
                                            PartnershipInterestStatus.PENDING -> AccentGold
                                        }
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("${offer.customerName} (${offer.customerPhone})", fontWeight = FontWeight.Black, fontSize = 13.sp)
                                            Text(
                                                text = offer.status.label,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Black,
                                                color = when (offer.status) {
                                                    PartnershipInterestStatus.ACCEPTED -> SuccessGreen
                                                    PartnershipInterestStatus.REJECTED -> Color(0xFFEF4444)
                                                    PartnershipInterestStatus.PENDING -> AccentGold
                                                }
                                            )
                                        }
                                        if (offer.businessName.isNotBlank() || offer.customerEmail.isNotBlank()) {
                                            Text("Business: ${offer.businessName.ifBlank { "Individual" }} • Email: ${offer.customerEmail.ifBlank { "N/A" }}", fontSize = 11.5.sp)
                                        }
                                        Text("Office: ${offer.officeAddress}", fontSize = 11.5.sp)
                                        Text("Categories of Interest: ${offer.productCategories.joinToString()}", fontSize = 11.5.sp, color = CyberCyan)
                                        if (offer.note.isNotBlank()) {
                                            Text("Notes: ${offer.note}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        OutlinedTextField(
                                            value = replyInput,
                                            onValueChange = { replyInput = it },
                                            label = { Text("Reply Message to Customer") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = {
                                                    viewModel.replyPartnershipInterest(offer.id, accept = true, adminReply = replyInput)
                                                    Toast.makeText(context, "Partnership Offer Accepted!", Toast.LENGTH_SHORT).show()
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                                                modifier = Modifier.weight(1f).height(44.dp).testTag("admin_accept_offer_${offer.id}")
                                            ) {
                                                Text("Accept", fontSize = 12.sp, fontWeight = FontWeight.Black)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    viewModel.replyPartnershipInterest(offer.id, accept = false, adminReply = replyInput)
                                                    Toast.makeText(context, "Partnership Offer Rejected.", Toast.LENGTH_SHORT).show()
                                                },
                                                modifier = Modifier.weight(1f).height(44.dp).testTag("admin_reject_offer_${offer.id}")
                                            ) {
                                                Text("Reject", fontSize = 12.sp, color = Color(0xFFEF4444), fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                AdminPartnerAgreementsSection(
                    partners = partners,
                    adminBargainConfig = adminBargainConfig,
                    nairaFormat = nairaFormat,
                    usdToNgnRate = usdToNgnRate,
                    usdRateSource = usdRateSource,
                    isFetchingFx = isFetchingUsdRate,
                    onRefreshFx = {
                        viewModel.refreshUsdToNgnRate { _, msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    },
                    onCounterSignAndFinalize = { partnerId, adminSigName, adminStrokes, comm, qty, unit, fee, dur, opayN, opayNm, monieN, monieNm, idLabel, idIcon, adminLegalName, adminLegalRank, adminLegalSig, adminLegalTime, adminLegalDate ->
                        viewModel.finalizePartnerAgreement(
                            partnerId = partnerId,
                            adminSignatoryName = adminSigName,
                            adminStrokes = adminStrokes,
                            commissionPercent = comm,
                            agreedQtyPerPeriod = qty,
                            periodUnit = unit,
                            monthlyHostingPayment = fee,
                            hostingDuration = dur,
                            opayNumber = opayN,
                            opayName = opayNm,
                            moniepointNumber = monieN,
                            moniepointName = monieNm,
                            partnerIdentifierLabel = idLabel,
                            partnerIdentifierIcon = idIcon,
                            adminLegalPractitionerName = adminLegalName,
                            adminLegalPractitionerRank = adminLegalRank,
                            adminLegalPractitionerSignatureStrokes = adminLegalSig,
                            adminLegalPractitionerSignedTime = adminLegalTime,
                            adminLegalPractitionerSignedDate = adminLegalDate
                        ) { _, msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    },
                    onUpdateTerms = { partnerId, comm, qty, unit, fee, dur, opayN, opayNm, monieN, monieNm, idLabel, idIcon ->
                        viewModel.updatePartnerEditableTerms(
                            partnerId = partnerId,
                            commissionPercent = comm,
                            agreedQtyPerPeriod = qty,
                            periodUnit = unit,
                            monthlyHostingPayment = fee,
                            hostingDuration = dur,
                            opayNumber = opayN,
                            opayName = opayNm,
                            moniepointNumber = monieN,
                            moniepointName = monieNm,
                            partnerIdentifierLabel = idLabel,
                            partnerIdentifierIcon = idIcon
                        )
                        Toast.makeText(context, "Partner MOU editable terms, identifier & accounts updated!", Toast.LENGTH_SHORT).show()
                    },
                    onShareMouPdf = { p -> PartnerDocumentExporter.sharePartnerMouPdf(context, p, storeProfile, adminBargainConfig) },
                    onSaveMouPdf = { p ->
                        pendingMouForSave = p
                        saveMouPdfLauncher.launch("${p.id}_Signed_MOU.pdf")
                    }
                )
            }

            1 -> AdminPartnerStagingBatchSection(
                partners = partners,
                submissions = submissions,
                adminBargainConfig = adminBargainConfig,
                isBusy = isSupabaseBusy,
                nairaFormat = nairaFormat,
                onVerifyAll = { partnerId ->
                    viewModel.verifyAllPendingForPartner(partnerId)
                    Toast.makeText(context, "Pending staged items marked Verified for batch cloud upload!", Toast.LENGTH_SHORT).show()
                },
                onVerifyOne = { subId, approve, note ->
                    viewModel.verifyStagedPartnerProduct(subId, approve, note)
                    Toast.makeText(context, if (approve) "Product Verified!" else "Product Declined.", Toast.LENGTH_SHORT).show()
                },
                onUpdateSubmission = { subId, cat, name, brand, qty, sizes, price, promo, comm, batch, note ->
                    viewModel.updateStagedSubmissionDetails(subId, cat, name, brand, qty, sizes, price, promo, comm, batch, note)
                    Toast.makeText(context, "Staged product updated!", Toast.LENGTH_SHORT).show()
                },
                onBatchUploadToCloud = { partnerId ->
                    viewModel.batchUploadPartnerProductsToSupabase(partnerId) { _, msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                }
            )

            2 -> {
                val activeFolder = partners.find { it.id == selectedFolderId }
                if (activeFolder == null) {
                    AdminPartnerFolderListSection(
                        partners = partners,
                        submissions = submissions,
                        transactions = transactions,
                        allProducts = allProducts,
                        adminBargainConfig = adminBargainConfig,
                        nairaFormat = nairaFormat,
                        onOpenFolder = { selectedFolderId = it.id }
                    )
                } else {
                    AdminSinglePartnerFolderAnalytics(
                        folder = activeFolder,
                        folderProducts = allProducts.filter { it.partnerId == activeFolder.id },
                        folderSubmissions = submissions.filter { it.partnerId == activeFolder.id },
                        folderTransactions = transactions.filter { it.partnerId == activeFolder.id },
                        storeProfile = storeProfile,
                        nairaFormat = nairaFormat,
                        dateTimeFmt = dateTimeFmt,
                        onBackToFolders = { selectedFolderId = null },
                        onUpdateAccounts = { _, _, _, _ ->
                            viewModel.updatePartnerEditableTerms(
                                partnerId = activeFolder.id,
                                commissionPercent = activeFolder.stipulatedCommissionPercent,
                                agreedQtyPerPeriod = activeFolder.agreedQuantityPerPeriod,
                                periodUnit = activeFolder.periodUnit,
                                monthlyHostingPayment = activeFolder.monthlyHostingPayment,
                                hostingDuration = activeFolder.hostingDuration,
                                opayNumber = "",
                                opayName = "",
                                moniepointNumber = "",
                                moniepointName = ""
                            )
                            Toast.makeText(context, "Paystack settlement configuration synchronized!", Toast.LENGTH_SHORT).show()
                        },
                        onSaveReportPdf = { period ->
                            pendingReportForSave = activeFolder to period
                            saveReportPdfLauncher.launch("${activeFolder.id}_${period.shortLabel}_Sales_Stock_Report.pdf")
                        },
                        onToggleCatalogLock = { lock, reason ->
                            viewModel.togglePartnerCatalogLock(activeFolder.id, lock, reason) { _, msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        },
                        onRenewContract = { newDur, feeOverride ->
                            viewModel.renewPartnerHostingContract(activeFolder.id, newDur, feeOverride) { _, msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        },
                        onTerminateAndDelete = { reason ->
                            viewModel.terminatePartnerContractAndDeleteAll(activeFolder.id, reason) { _, msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        },
                        onBillNextHostingCycleNow = {
                            val targetRefNow = maxOf(System.currentTimeMillis(), activeFolder.nextHostingBillingDueAt.takeIf { it > 0L } ?: System.currentTimeMillis())
                            val cycles = viewModel.runAutomatic30DayHostingBilling(targetRefNow)
                            Toast.makeText(
                                context,
                                if (cycles > 0) "✅ Processed $cycles 30-day hosting cycle deduction(s)!" else "No hosting fee configured or contract inactive.",
                                Toast.LENGTH_LONG
                            ).show()
                        },
                        onCollectOfflinePenalty = { prodId, qty, reason ->
                            viewModel.collectUnreportedOfflineSalePenalty(activeFolder.id, prodId, qty, reason) { _, msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        },
                        onSavePaystackSplitSettings = { bankCode, acctNum, acctNm, subCode, dueHostAmt, autoDeduct ->
                            viewModel.updatePartnerEditableTerms(
                                partnerId = activeFolder.id,
                                commissionPercent = activeFolder.stipulatedCommissionPercent,
                                agreedQtyPerPeriod = activeFolder.agreedQuantityPerPeriod,
                                periodUnit = activeFolder.periodUnit,
                                monthlyHostingPayment = activeFolder.monthlyHostingPayment,
                                hostingDuration = activeFolder.hostingDuration,
                                opayNumber = activeFolder.opayAccountNumber,
                                opayName = activeFolder.opayAccountName,
                                moniepointNumber = activeFolder.moniepointAccountNumber,
                                moniepointName = activeFolder.moniepointAccountName,
                                paystackBankCode = bankCode,
                                paystackAccountNumber = acctNum,
                                paystackAccountName = acctNm,
                                paystackSubaccountCode = subCode,
                                pendingHostingFeeBalance = dueHostAmt,
                                autoDeductHostingFromPaystackSplit = autoDeduct
                            )
                            Toast.makeText(context, "Paystack Split settings saved for ${activeFolder.businessName}!", Toast.LENGTH_SHORT).show()
                        },
                        onVerifyAndSaveSplitRule = { subCode, recCode, bankCode, acctNum, acctNm, splitType, splitValue, dueHostAmt, autoDeduct, pin, onDone ->
                            val bankLabel = com.example.data.remote.PaystackGatewayService.SUPPORTED_NIGERIAN_SETTLEMENT_BANKS
                                .find { it.code == bankCode }?.name ?: bankCode
                            viewModel.updatePartnerSubaccountSplitRuleWithPin(
                                partnerId = activeFolder.id,
                                businessName = activeFolder.businessName,
                                subaccountCode = subCode,
                                recipientCode = recCode,
                                bankName = bankLabel,
                                accountNumber = acctNum,
                                splitType = splitType,
                                splitValue = splitValue,
                                adminPin = pin
                            ) { ok, msg ->
                                if (ok) {
                                    viewModel.updatePartnerEditableTerms(
                                        partnerId = activeFolder.id,
                                        commissionPercent = if (splitType == "percentage") (100.0 - splitValue).coerceIn(0.0, 95.0) else activeFolder.stipulatedCommissionPercent,
                                        agreedQtyPerPeriod = activeFolder.agreedQuantityPerPeriod,
                                        periodUnit = activeFolder.periodUnit,
                                        monthlyHostingPayment = activeFolder.monthlyHostingPayment,
                                        hostingDuration = activeFolder.hostingDuration,
                                        opayNumber = activeFolder.opayAccountNumber,
                                        opayName = activeFolder.opayAccountName,
                                        moniepointNumber = activeFolder.moniepointAccountNumber,
                                        moniepointName = activeFolder.moniepointAccountName,
                                        paystackBankCode = bankCode,
                                        paystackAccountNumber = acctNum,
                                        paystackAccountName = acctNm,
                                        paystackSubaccountCode = subCode,
                                        pendingHostingFeeBalance = dueHostAmt,
                                        autoDeductHostingFromPaystackSplit = autoDeduct
                                    )
                                }
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                onDone(ok, msg)
                            }
                        },
                        onRegisterPaystackSubaccount = { bankCode, acctNum, subCode ->
                            viewModel.registerPartnerPaystackSubaccount(
                                partnerId = activeFolder.id,
                                businessName = activeFolder.businessName,
                                bankCode = bankCode,
                                accountNumber = acctNum,
                                commissionPercent = activeFolder.stipulatedCommissionPercent,
                                existingSubaccountCode = subCode
                            ) { _, msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        },
                        onPayHostingViaPaystack = { amtOverride ->
                            viewModel.startPaystackHostingFeeCheckout(
                                partnerId = activeFolder.id,
                                amountOverrideNaira = amtOverride,
                                onReadyToOpenUrl = { url, ref ->
                                    Toast.makeText(context, "Opening Paystack Hosting Checkout ($ref)...", Toast.LENGTH_LONG).show()
                                    com.example.util.WebPortalExporter.openExternalUrl(context, url)
                                },
                                onFailure = { err ->
                                    Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                                }
                            )
                        },
                        onVerifyPaystackHosting = { ref ->
                            viewModel.verifyPaystackPayment(reference = ref) { _, msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        },
                        paystackState = viewModel.paystackCheckoutState.collectAsState().value
                    )
                }
            }

            3 -> {
                com.example.ui.components.PartnershipHistoryAndChatPanel(
                    interestRequests = interestOffers,
                    partners = partners,
                    submissions = submissions,
                    transactions = transactions,
                    chatMessages = partnershipChatMessages,
                    isAdminView = true,
                    scopedPartnerId = selectedFolderId.orEmpty(),
                    allowGlobalPartnerFilter = true,
                    senderName = storeProfile.storeName.ifBlank { "Shoppapp Admin" },
                    onSendChatMessage = { threadKey, partnerId, custId, custPhone, text ->
                        viewModel.sendPartnershipChatMessage(
                            threadKey = threadKey,
                            partnerId = partnerId,
                            customerId = custId,
                            customerPhone = custPhone,
                            senderName = storeProfile.storeName.ifBlank { "Shoppapp Admin" },
                            senderRole = "ADMIN",
                            text = text
                        )
                    },
                    onOpenLiveCallRoom = { viewModel.openLiveCallScreen() }
                )
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun AdminPartnerMouFinancialAnalyzerCard(
    adminBargainConfig: AdminBargainConfig,
    nairaFormat: NumberFormat,
    usdToNgnRate: Double,
    usdRateSource: String,
    isFetchingFx: Boolean,
    onRefreshFx: () -> Unit,
    hostingFeeInput: String,
    onHostingFeeChange: (String) -> Unit,
    commissionPctInput: String,
    onCommissionPctChange: (String) -> Unit
) {
    var avgPriceInput by rememberSaveable { mutableStateOf("25000") }
    var projectedUnitsInput by rememberSaveable { mutableStateOf("40") }
    var staffCostInput by rememberSaveable { mutableStateOf("180000") }
    var equipmentCostInput by rememberSaveable { mutableStateOf("45000") }
    var otherCostInput by rememberSaveable { mutableStateOf("35000") }
    var taxRateInput by rememberSaveable { mutableStateOf("7.5") }
    var fxOverrideInput by remember(usdToNgnRate) { mutableStateOf(usdToNgnRate.toInt().toString()) }

    val effectiveFx = fxOverrideInput.toDoubleOrNull()?.takeIf { it > 0.0 } ?: usdToNgnRate
    val analysis: PartnerMouFinancialAnalysis = remember(
        effectiveFx, projectedUnitsInput, avgPriceInput, hostingFeeInput, commissionPctInput,
        staffCostInput, equipmentCostInput, otherCostInput, taxRateInput
    ) {
        computePartnerMouProfitAnalysis(
            usdToNgnRate = effectiveFx,
            projectedUnitsPerMonth = projectedUnitsInput.toIntOrNull() ?: 0,
            averageUnitPriceNaira = avgPriceInput.toDoubleOrNull() ?: 0.0,
            monthlyHostingFeeNaira = hostingFeeInput.toDoubleOrNull() ?: 0.0,
            commissionPercent = commissionPctInput.toDoubleOrNull() ?: 0.0,
            staffPaymentMonthlyNaira = staffCostInput.toDoubleOrNull() ?: 0.0,
            equipmentMaintenanceMonthlyNaira = equipmentCostInput.toDoubleOrNull() ?: 0.0,
            otherOperatingCostMonthlyNaira = otherCostInput.toDoubleOrNull() ?: 0.0,
            taxRatePercent = taxRateInput.toDoubleOrNull() ?: 0.0
        )
    }

    val usdFmt = remember {
        NumberFormat.getCurrencyInstance(Locale.US).apply {
            maximumFractionDigits = 2
        }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        border = BorderStroke(1.4.dp, CyberCyan.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_mou_financial_analyzer_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MOU Pricing, USD↔NGN FX & Tax Analyzer",
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        color = CyberCyan
                    )
                    Text(
                        text = "Rate: $1 = ₦${effectiveFx.toInt()} ($usdRateSource)",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    enabled = !isFetchingFx,
                    onClick = onRefreshFx,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("admin_mou_refresh_fx_button")
                ) {
                    if (isFetchingFx) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh FX", modifier = Modifier.size(15.dp), tint = CyberCyan)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Live FX", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CyberCyan)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = hostingFeeInput,
                    onValueChange = { onHostingFeeChange(it.filter { c -> c.isDigit() || c == '.' }) },
                    label = { Text("Hosting Fee (₦/mo)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("analyzer_hosting_fee_input")
                )
                OutlinedTextField(
                    value = commissionPctInput,
                    onValueChange = { onCommissionPctChange(it.filter { c -> c.isDigit() || c == '.' }) },
                    label = { Text("Commission % / Sale") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("analyzer_commission_pct_input")
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = avgPriceInput,
                    onValueChange = { avgPriceInput = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Avg Product Price (₦)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("analyzer_avg_price_input")
                )
                OutlinedTextField(
                    value = projectedUnitsInput,
                    onValueChange = { projectedUnitsInput = it.filter { c -> c.isDigit() } },
                    label = { Text("Est. Units / Mo") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("analyzer_units_input")
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = staffCostInput,
                    onValueChange = { staffCostInput = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Staff Pay (₦/mo)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("analyzer_staff_cost_input")
                )
                OutlinedTextField(
                    value = equipmentCostInput,
                    onValueChange = { equipmentCostInput = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Equipment Cost (₦/mo)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("analyzer_equipment_cost_input")
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = otherCostInput,
                    onValueChange = { otherCostInput = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Other Running (₦/mo)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("analyzer_other_cost_input")
                )
                OutlinedTextField(
                    value = taxRateInput,
                    onValueChange = { taxRateInput = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Tax Rate (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(0.75f).testTag("analyzer_tax_rate_input")
                )
                OutlinedTextField(
                    value = fxOverrideInput,
                    onValueChange = { fxOverrideInput = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("$1 = ₦") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(0.75f).testTag("analyzer_fx_rate_input")
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (analysis.isProfitable) SuccessGreen.copy(alpha = 0.6f) else Color(0xFFEF4444).copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_mou_profit_summary_box")
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Commission Cut (${analysis.commissionPercent}%)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(nairaFormat.format(analysis.commissionRevenueNaira), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Hosting Fee (${usdFmt.format(analysis.monthlyHostingFeeUsd)})", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(nairaFormat.format(analysis.monthlyHostingFeeNaira), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total Revenue (NGN / USD)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${nairaFormat.format(analysis.totalMonthlyRevenueNaira)} (${usdFmt.format(analysis.totalMonthlyRevenueUsd)})", fontSize = 11.5.sp, fontWeight = FontWeight.Black, color = CyberCyan)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total Running Costs (Staff+Equip+Other)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("-${nairaFormat.format(analysis.totalRunningCostNaira)} (${usdFmt.format(analysis.totalRunningCostUsd)})", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFEF4444))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Pre-Tax Profit", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(nairaFormat.format(analysis.preTaxNetProfitNaira), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Tax Payable (${analysis.taxRatePercent}%)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("-${nairaFormat.format(analysis.taxAmountNaira)} (${usdFmt.format(analysis.taxAmountUsd)})", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = AccentGold)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Post-Tax Net Profit", fontSize = 12.sp, fontWeight = FontWeight.Black)
                        Text(
                            text = "${nairaFormat.format(analysis.postTaxNetProfitNaira)} (${usdFmt.format(analysis.postTaxNetProfitUsd)})",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Black,
                            color = if (analysis.isProfitable) SuccessGreen else Color(0xFFEF4444)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        val breakEvenText = if (analysis.breakEvenUnitsNeeded == Int.MAX_VALUE) "N/A (Set >0%)" else "${analysis.breakEvenUnitsNeeded} units/mo"
                        Text("Net Margin: ${String.format(Locale.US, "%.1f", analysis.netProfitMarginPercent)}%", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = AccentGold)
                        Text("Break-even: $breakEvenText", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = CyberCyan)
                    }
                    val bargainMin = minOf(adminBargainConfig.minBargainDeductibleAmount, adminBargainConfig.maxBargainDeductibleAmount).coerceAtLeast(0.0)
                    val bargainMax = maxOf(adminBargainConfig.minBargainDeductibleAmount, adminBargainConfig.maxBargainDeductibleAmount).coerceAtLeast(bargainMin)
                    val bargainStep = adminBargainConfig.bargainStepAmount.coerceAtLeast(1.0)
                    val projectedUnitsCount = projectedUnitsInput.toIntOrNull()?.coerceAtLeast(0) ?: 0
                    val maxMonthlyBargainExposure = bargainMax * projectedUnitsCount
                    val postBargainNetProfit = analysis.postTaxNetProfitNaira - maxMonthlyBargainExposure
                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Bargain Bracket (Kind offer ${nairaFormat.format(bargainMin)})", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${nairaFormat.format(bargainMin)}–${nairaFormat.format(bargainMax)} (step ${nairaFormat.format(bargainStep)})", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = CyberCyan)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Max Bargain Exposure ($projectedUnitsCount units)", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("-${nairaFormat.format(maxMonthlyBargainExposure)}", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = AccentGold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Est. Profit After Max Bargain", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = nairaFormat.format(postBargainNetProfit),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = if (postBargainNetProfit >= 0.0) SuccessGreen else Color(0xFFEF4444)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminPartnerAgreementsSection(
    partners: List<PartnerOrganization>,
    adminBargainConfig: AdminBargainConfig,
    nairaFormat: NumberFormat,
    usdToNgnRate: Double,
    usdRateSource: String,
    isFetchingFx: Boolean,
    onRefreshFx: () -> Unit,
    onCounterSignAndFinalize: (String, String, String, Double, Int, HostingPeriodUnit, Double, String, String, String, String, String, String, String, String, String, String, String, String) -> Unit,
    onUpdateTerms: (String, Double, Int, HostingPeriodUnit, Double, String, String, String, String, String, String, String) -> Unit,
    onShareMouPdf: (PartnerOrganization) -> Unit,
    onSaveMouPdf: (PartnerOrganization) -> Unit
) {
    val context = LocalContext.current
    var modelHostingFee by rememberSaveable { mutableStateOf("25000") }
    var modelCommissionPct by rememberSaveable { mutableStateOf("12.0") }

    val bargainMin = minOf(adminBargainConfig.minBargainDeductibleAmount, adminBargainConfig.maxBargainDeductibleAmount).coerceAtLeast(0.0)
    val bargainMax = maxOf(adminBargainConfig.minBargainDeductibleAmount, adminBargainConfig.maxBargainDeductibleAmount).coerceAtLeast(bargainMin)
    val bargainStep = adminBargainConfig.bargainStepAmount.coerceAtLeast(1.0)
    val bargainRangeLabel = "${nairaFormat.format(bargainMin)}–${nairaFormat.format(bargainMax)}"

    AdminPartnerMouFinancialAnalyzerCard(
        adminBargainConfig = adminBargainConfig,
        nairaFormat = nairaFormat,
        usdToNgnRate = usdToNgnRate,
        usdRateSource = usdRateSource,
        isFetchingFx = isFetchingFx,
        onRefreshFx = onRefreshFx,
        hostingFeeInput = modelHostingFee,
        onHostingFeeChange = { modelHostingFee = it },
        commissionPctInput = modelCommissionPct,
        onCommissionPctChange = { modelCommissionPct = it }
    )

    if (partners.isEmpty()) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Handshake, contentDescription = null, tint = AccentGold, modifier = Modifier.size(40.dp))
                Spacer(modifier = Modifier.height(8.dp))
                Text("No Business Partnership MOUs Submitted Yet", fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Admin Counter-Signature Pad activates automatically once a Partner signs & submits their MOU form from Account -> Partnership.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    var expandedPartnerId by rememberSaveable {
        mutableStateOf(
            partners.firstOrNull { it.status == PartnerAgreementStatus.PENDING_FINALIZATION }?.id
                ?: partners.firstOrNull()?.id.orEmpty()
        )
    }

    LaunchedEffect(partners) {
        val currentStillValid = partners.any { it.id == expandedPartnerId }
        val firstPending = partners.firstOrNull { it.status == PartnerAgreementStatus.PENDING_FINALIZATION }
        if (!currentStillValid || (expandedPartnerId.isBlank() && partners.isNotEmpty())) {
            expandedPartnerId = firstPending?.id ?: partners.firstOrNull()?.id.orEmpty()
        } else if (firstPending != null && partners.none { it.id == expandedPartnerId && it.status == PartnerAgreementStatus.PENDING_FINALIZATION }) {
            expandedPartnerId = firstPending.id
        }
    }

    partners.forEach { partner ->
        val isPending = partner.status == PartnerAgreementStatus.PENDING_FINALIZATION
        val isTerminated = partner.status == PartnerAgreementStatus.TERMINATED
        val isExpanded = expandedPartnerId == partner.id

        var editCommission by remember(partner.id, partner.stipulatedCommissionPercent) { mutableStateOf(partner.stipulatedCommissionPercent.toString()) }
        var editQty by remember(partner.id, partner.agreedQuantityPerPeriod) { mutableStateOf(partner.agreedQuantityPerPeriod.toString()) }
        var editPeriodUnit by remember(partner.id, partner.periodUnit) { mutableStateOf(partner.periodUnit) }
        var editMonthlyPay by remember(partner.id, partner.monthlyHostingPayment) { mutableStateOf(partner.monthlyHostingPayment.toInt().toString()) }
        var editDuration by remember(partner.id, partner.hostingDuration) { mutableStateOf(partner.hostingDuration) }
        var editIdentifierLabel by remember(partner.id, partner.partnerIdentifierLabel) { mutableStateOf(partner.partnerIdentifierLabel) }
        var editIdentifierIcon by remember(partner.id, partner.partnerIdentifierIcon) { mutableStateOf(partner.partnerIdentifierIcon.ifBlank { "🏷️" }) }
        var adminSignatoryName by remember(partner.id) { mutableStateOf(partner.adminCounterSignatureName.ifBlank { "Shoppapp Management" }) }
        var adminSigStrokes by remember(partner.id) { mutableStateOf(partner.adminCounterSignatureStrokes) }
        var adminLegalName by remember(partner.id) { mutableStateOf(partner.adminLegalPractitionerName) }
        var adminLegalRank by remember(partner.id) { mutableStateOf(partner.adminLegalPractitionerRank.ifBlank { "Legal Practitioner / Counsel" }) }
        var adminLegalSigStrokes by remember(partner.id) { mutableStateOf(partner.adminLegalPractitionerSignatureStrokes) }
        var adminLegalTime by remember(partner.id) {
            mutableStateOf(
                partner.adminLegalPractitionerSignedTime.ifBlank {
                    java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date())
                }
            )
        }
        var adminLegalDate by remember(partner.id) {
            mutableStateOf(
                partner.adminLegalPractitionerSignedDate.ifBlank {
                    java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
                }
            )
        }

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(
                1.5.dp,
                when {
                    isTerminated -> Color(0xFFEF4444)
                    partner.isCatalogLocked -> Color(0xFF64748B)
                    isPending -> AccentGold
                    else -> SuccessGreen.copy(alpha = 0.65f)
                }
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandedPartnerId = if (isExpanded) "" else partner.id },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${partner.partnerIdentifierIcon.ifBlank { "🏷️" }} ${partner.businessName}",
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp
                        )
                        Text(
                            "${partner.partnerIdentifierLabel.ifBlank { partner.id }} • Owner: ${partner.ownerName} (${partner.ownerPhone})",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val catsSummary = partner.selectedCategories
                            .ifEmpty { listOf(partner.primaryCategory) }
                            .joinToString(", ")
                        Text(
                            "Cat: $catsSummary • Fee: ${partner.stipulatedCommissionPercent}% • Monthly: ${nairaFormat.format(partner.monthlyHostingPayment)}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = when {
                            isTerminated -> Color(0xFFEF4444).copy(alpha = 0.18f)
                            partner.isCatalogLocked -> AccentGold.copy(alpha = 0.2f)
                            isPending -> AccentGold.copy(alpha = 0.2f)
                            else -> SuccessGreen.copy(alpha = 0.16f)
                        }
                    ) {
                        Text(
                            text = when {
                                isTerminated -> "TERMINATED"
                                partner.isCatalogLocked -> "CATALOG LOCKED"
                                isPending -> "SIGN & FINALIZE"
                                else -> "FINALIZED"
                            },
                            color = when {
                                isTerminated -> Color(0xFFEF4444)
                                partner.isCatalogLocked -> AccentGold
                                isPending -> AccentGold
                                else -> SuccessGreen
                            },
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                if (isExpanded) {
                    HorizontalDivider()
                    Text("Date: ${partner.agreementDate} • Address: ${partner.businessAddress.ifBlank { "On file" }}", fontSize = 11.5.sp)
                    if (partner.nextOfKinName.isNotBlank() || partner.nextOfKinPhone.isNotBlank()) {
                        Text(
                            text = "Next of Kin: ${partner.nextOfKinName.ifBlank { "N/A" }} • Gender: ${partner.nextOfKinGender.ifBlank { "N/A" }} • Phone(s): ${partner.nextOfKinPhone.ifBlank { "N/A" }}",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (partner.bargainAgreed) CyberCyan.copy(alpha = 0.1f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, if (partner.bargainAgreed) CyberCyan.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (partner.bargainAgreed) "Price Bargain MOU Rule: AGREED" else "Price Bargain MOU Rule: DECLINED",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                color = if (partner.bargainAgreed) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Active Bracket: $bargainRangeLabel (step ${nairaFormat.format(bargainStep)}) • Instant approval inside range; ${nairaFormat.format(bargainMin)} kind offer outside range.",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (partner.sampleProductName.isNotBlank() || partner.sampleProductImageUrl.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (partner.sampleProductImageUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = partner.sampleProductImageUrl,
                                        contentDescription = partner.sampleProductName.ifBlank { "MOU Product Photo" },
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clipToBounds()
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Product of Interest (MOU Form)",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        color = AccentGold
                                    )
                                    Text(
                                        text = partner.sampleProductName.ifBlank { "Sample product image attached" },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Editable Commercial Terms
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editCommission,
                            onValueChange = { editCommission = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("Shoppapp % Per Product (Edit)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = editQty,
                            onValueChange = { editQty = it.filter { c -> c.isDigit() } },
                            label = { Text("Agreed Qty/Period") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editMonthlyPay,
                            onValueChange = { editMonthlyPay = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("Monthly Hosting ₦") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = editDuration,
                            onValueChange = { editDuration = it },
                            label = { Text("Hosting Duration") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HostingPeriodUnit.entries.forEach { u ->
                            FilterChip(
                                selected = editPeriodUnit == u,
                                onClick = { editPeriodUnit = u },
                                label = { Text(u.label, fontSize = 10.5.sp) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editIdentifierLabel,
                            onValueChange = { editIdentifierLabel = it },
                            label = { Text("Partner Catalog Identifier") },
                            placeholder = { Text("e.g. PTR-01") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = editIdentifierIcon,
                            onValueChange = { editIdentifierIcon = it.take(4) },
                            label = { Text("Badge Icon") },
                            singleLine = true,
                            modifier = Modifier.width(88.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("🏷️", "⭐", "💎", "🛍️", "👑", "🔥", "✅", "🚀").forEach { iconOpt ->
                            FilterChip(
                                selected = editIdentifierIcon == iconOpt,
                                onClick = { editIdentifierIcon = iconOpt },
                                label = { Text(iconOpt, fontSize = 13.sp) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editIdentifierLabel,
                            onValueChange = { editIdentifierLabel = it },
                            label = { Text("Partner Catalog Identifier") },
                            placeholder = { Text("e.g. PTR-01") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = editIdentifierIcon,
                            onValueChange = { editIdentifierIcon = it.take(4) },
                            label = { Text("Badge Icon") },
                            singleLine = true,
                            modifier = Modifier.width(88.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("🏷️", "⭐", "💎", "🛍️", "👑", "🔥", "✅", "🚀").forEach { iconOpt ->
                            FilterChip(
                                selected = editIdentifierIcon == iconOpt,
                                onClick = { editIdentifierIcon = iconOpt },
                                label = { Text(iconOpt, fontSize = 13.sp) }
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PaystackTeal.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, PaystackTeal.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Settlement routes uniformly via Paystack Automated Split (managed under Partner Folder -> Paystack Split Rule).",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            editMonthlyPay = modelHostingFee.ifBlank { editMonthlyPay }
                            editCommission = modelCommissionPct.ifBlank { editCommission }
                            Toast.makeText(context, "Applied Analyzer rates (₦$editMonthlyPay/mo • $editCommission%).", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Analytics, contentDescription = null, modifier = Modifier.size(16.dp), tint = CyberCyan)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Apply Financial Analyzer Rates (₦$modelHostingFee • $modelCommissionPct%)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CyberCyan)
                    }

                    OutlinedButton(
                        onClick = {
                            editMonthlyPay = modelHostingFee.ifBlank { editMonthlyPay }
                            editCommission = modelCommissionPct.ifBlank { editCommission }
                            Toast.makeText(context, "Applied Analyzer rates (₦$editMonthlyPay/mo • $editCommission%).", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Analytics, contentDescription = null, modifier = Modifier.size(16.dp), tint = CyberCyan)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Apply Financial Analyzer Rates (₦$modelHostingFee • $modelCommissionPct%)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CyberCyan)
                    }

                    SignaturePreviewBox(
                        strokesData = partner.partnerSignatureStrokes,
                        signerName = partner.partnerSignatureName.ifBlank { partner.ownerName },
                        roleLabel = "PARTNER BUSINESS OWNER SIGNATURE"
                    )

                    val partnerHasSigned = partner.partnerSignatureStrokes.isNotBlank()
                    if (!partnerHasSigned) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_mou_awaiting_partner_sig_${partner.id}")
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Awaiting Partner Signature & MOU Submission",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = AccentGold
                                )
                                Text(
                                    text = "Shoppapp Admin Counter-Signature Pad will activate automatically once the Partner signs and submits the MOU form.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else if (isPending) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SuccessGreen.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Partner Signed & Submitted — Admin Counter-Signature Pad Active Below",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = SuccessGreen,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        OutlinedTextField(
                            value = adminSignatoryName,
                            onValueChange = { adminSignatoryName = it },
                            label = { Text("Shoppapp Admin Signatory Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        SignaturePadBox(
                            strokesData = adminSigStrokes,
                            onStrokesChanged = { adminSigStrokes = it },
                            title = "Shoppapp Counter-Signature *",
                            testTagPrefix = "admin_mou_counter_sig_${partner.id}"
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "ADMIN LEGAL PRACTITIONER ATTESTATION COLUMN",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    color = CyberCyan
                                )
                                OutlinedTextField(
                                    value = adminLegalName,
                                    onValueChange = { adminLegalName = it },
                                    label = { Text("Admin's Legal Practitioner Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("admin_legal_practitioner_name_${partner.id}")
                                )
                                OutlinedTextField(
                                    value = adminLegalRank,
                                    onValueChange = { adminLegalRank = it },
                                    label = { Text("Rank / Title") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = adminLegalTime,
                                        onValueChange = { adminLegalTime = it },
                                        label = { Text("Time") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = adminLegalDate,
                                        onValueChange = { adminLegalDate = it },
                                        label = { Text("Date") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                SignaturePadBox(
                                    strokesData = adminLegalSigStrokes,
                                    onStrokesChanged = { adminLegalSigStrokes = it },
                                    title = "Admin's Legal Practitioner Signature",
                                    testTagPrefix = "admin_legal_practitioner_sig_${partner.id}"
                                )
                                if (partner.partnerLegalPractitionerName.isNotBlank()) {
                                    Text(
                                        text = "Partner's Legal Practitioner: ${partner.partnerLegalPractitionerName} (${partner.partnerLegalPractitionerRank}) • ${partner.partnerLegalPractitionerSignedDate} ${partner.partnerLegalPractitionerSignedTime}",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SuccessGreen
                                    )
                                }
                            }
                        }
                        Button(
                            onClick = {
                                if (adminSigStrokes.isBlank()) {
                                    Toast.makeText(context, "Please draw Shoppapp Admin counter-signature.", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                onCounterSignAndFinalize(
                                    partner.id,
                                    adminSignatoryName,
                                    adminSigStrokes,
                                    editCommission.toDoubleOrNull() ?: partner.stipulatedCommissionPercent,
                                    editQty.toIntOrNull() ?: partner.agreedQuantityPerPeriod,
                                    editPeriodUnit,
                                    editMonthlyPay.toDoubleOrNull() ?: partner.monthlyHostingPayment,
                                    editDuration,
                                    "",
                                    "",
                                    "",
                                    "",
                                    editIdentifierLabel,
                                    editIdentifierIcon,
                                    adminLegalName,
                                    adminLegalRank,
                                    adminLegalSigStrokes,
                                    adminLegalTime,
                                    adminLegalDate
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color.Black),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Counter-Sign & Finalize MOU", fontWeight = FontWeight.Black)
                        }
                    } else {
                        var showCounterSignPad by remember(partner.id) { mutableStateOf(partner.adminCounterSignatureStrokes.isBlank()) }
                        SignaturePreviewBox(
                            strokesData = partner.adminCounterSignatureStrokes,
                            signerName = partner.adminCounterSignatureName,
                            roleLabel = if (isTerminated) "SHOPPAPP ADMIN COUNTER-SIGNATURE (TERMINATED)" else "SHOPPAPP ADMIN COUNTER-SIGNATURE (FINALIZED)"
                        )
                        OutlinedButton(
                            onClick = { showCounterSignPad = !showCounterSignPad },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_mou_activate_pad_${partner.id}")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp), tint = AccentGold)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (showCounterSignPad) "Hide Counter-Signature Pad" else "Re-Sign / Update Admin Counter-Signature",
                                fontWeight = FontWeight.Bold,
                                color = AccentGold
                            )
                        }
                        if (showCounterSignPad) {
                            OutlinedTextField(
                                value = adminSignatoryName,
                                onValueChange = { adminSignatoryName = it },
                                label = { Text("Shoppapp Admin Signatory Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            SignaturePadBox(
                                strokesData = adminSigStrokes,
                                onStrokesChanged = { adminSigStrokes = it },
                                title = "Shoppapp Counter-Signature Pad *",
                                testTagPrefix = "admin_mou_counter_sig_${partner.id}"
                            )
                            Button(
                                onClick = {
                                    if (adminSigStrokes.isBlank()) {
                                        Toast.makeText(context, "Please draw Shoppapp Admin counter-signature.", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    onCounterSignAndFinalize(
                                        partner.id,
                                        adminSignatoryName,
                                        adminSigStrokes,
                                        editCommission.toDoubleOrNull() ?: partner.stipulatedCommissionPercent,
                                        editQty.toIntOrNull() ?: partner.agreedQuantityPerPeriod,
                                        editPeriodUnit,
                                        editMonthlyPay.toDoubleOrNull() ?: partner.monthlyHostingPayment,
                                        editDuration,
                                        "",
                                        "",
                                        "",
                                        "",
                                        editIdentifierLabel,
                                        editIdentifierIcon,
                                        adminLegalName,
                                        adminLegalRank,
                                        adminLegalSigStrokes,
                                        adminLegalTime,
                                        adminLegalDate
                                    )
                                    showCounterSignPad = false
                                    Toast.makeText(context, "✅ Admin MOU Counter-Signature saved!", Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color.Black),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save Admin Counter-Signature", fontWeight = FontWeight.Black)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                onUpdateTerms(
                                    partner.id,
                                    editCommission.toDoubleOrNull() ?: partner.stipulatedCommissionPercent,
                                    editQty.toIntOrNull() ?: partner.agreedQuantityPerPeriod,
                                    editPeriodUnit,
                                    editMonthlyPay.toDoubleOrNull() ?: partner.monthlyHostingPayment,
                                    editDuration,
                                    "",
                                    "",
                                    "",
                                    "",
                                    editIdentifierLabel,
                                    editIdentifierIcon
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Updated Terms & Folder Accounts", fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onShareMouPdf(partner) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Share MOU PDF", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { onSaveMouPdf(partner) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save MOU PDF", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminPartnerStagingBatchSection(
    partners: List<PartnerOrganization>,
    submissions: List<PartnerProductSubmission>,
    adminBargainConfig: AdminBargainConfig,
    isBusy: Boolean,
    nairaFormat: NumberFormat,
    onVerifyAll: (String?) -> Unit,
    onVerifyOne: (String, Boolean, String) -> Unit,
    onUpdateSubmission: (String, String, String, String, Int, String, Double, Int, Double, String, String) -> Unit,
    onBatchUploadToCloud: (String?) -> Unit
) {
    val context = LocalContext.current
    val bargainMin = minOf(adminBargainConfig.minBargainDeductibleAmount, adminBargainConfig.maxBargainDeductibleAmount).coerceAtLeast(0.0)
    val bargainMax = maxOf(adminBargainConfig.minBargainDeductibleAmount, adminBargainConfig.maxBargainDeductibleAmount).coerceAtLeast(bargainMin)
    val bargainStep = adminBargainConfig.bargainStepAmount.coerceAtLeast(1.0)
    val bargainRangeLabel = "${nairaFormat.format(bargainMin)}–${nairaFormat.format(bargainMax)}"
    var partnerFilterId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingSub by remember { mutableStateOf<PartnerProductSubmission?>(null) }
    var zoomingImageUrl by remember { mutableStateOf<String?>(null) }

    val filteredSubs = remember(submissions, partnerFilterId) {
        if (partnerFilterId == null) submissions else submissions.filter { it.partnerId == partnerFilterId }
    }
    val pendingCount = filteredSubs.count { it.status == PartnerSubmissionStatus.PENDING_ADMIN_VERIFICATION }
    val verifiedCount = filteredSubs.count { it.status == PartnerSubmissionStatus.VERIFIED_READY_FOR_CLOUD }

    // Partner Filter Chips
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FilterChip(
            selected = partnerFilterId == null,
            onClick = { partnerFilterId = null },
            label = { Text("All Partners (${submissions.size})", fontSize = 11.sp) }
        )
        partners.forEach { p ->
            val cnt = submissions.count { it.partnerId == p.id }
            FilterChip(
                selected = partnerFilterId == p.id,
                onClick = { partnerFilterId = p.id },
                label = { Text("${p.businessName} ($cnt)", fontSize = 11.sp) }
            )
        }
    }

    // Batch Control Actions Card
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CyberCyan.copy(alpha = 0.1f)),
        border = BorderStroke(1.5.dp, CyberCyan.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "ADMIN STAGING QUEUE → ONE-CLICK SUPABASE BATCH SYNC",
                fontWeight = FontWeight.Black,
                fontSize = 12.sp,
                color = CyberCyan
            )
            Text(
                text = "Pending Admin Review: $pendingCount  |  Verified Ready for Cloud: $verifiedCount",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    enabled = pendingCount > 0 && !isBusy,
                    onClick = { onVerifyAll(partnerFilterId) },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Verify All ($pendingCount)", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    enabled = verifiedCount > 0 && !isBusy,
                    onClick = { onBatchUploadToCloud(partnerFilterId) },
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color.Black),
                    modifier = Modifier.weight(1.25f).height(48.dp).testTag("admin_batch_upload_supabase_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.Black, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(17.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Batch Upload ($verifiedCount)", fontSize = 11.5.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }

    if (filteredSubs.isEmpty()) {
        Text("No staged partner products in this view yet.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else {
        filteredSubs.forEach { sub ->
            val badgeColor = when (sub.status) {
                PartnerSubmissionStatus.PENDING_ADMIN_VERIFICATION -> AccentGold
                PartnerSubmissionStatus.VERIFIED_READY_FOR_CLOUD -> CyberCyan
                PartnerSubmissionStatus.UPLOADED_TO_SUPABASE -> SuccessGreen
                PartnerSubmissionStatus.REJECTED -> Color(0xFFEF4444)
            }
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AsyncImage(
                            model = ProductImageHelper.buildImageRequest(context, sub.imageUrl, sub.category, sub.productName),
                            contentDescription = sub.productName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(66.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clipToBounds()
                                .background(Color.Black.copy(alpha = 0.1f))
                                .clickable { if (sub.imageUrl.isNotBlank()) zoomingImageUrl = sub.imageUrl }
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sub.productName, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${sub.partnerName} • ${sub.category} • ${sub.brand}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Qty: ${sub.quantity} • Sizes: ${sub.sizesCsv} • ${nairaFormat.format(sub.sellingPrice)}" +
                                    if (sub.promoDiscountPercent > 0) " (${sub.promoDiscountPercent}% Promo)" else "",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Shoppapp Fee: ${sub.commissionPercent}% • Batch: ${sub.batchNumber} • ${sub.partnerIdentifierIcon.ifBlank { "🏷️" }} ${sub.partnerIdentifierLabel.ifBlank { sub.partnerName.take(10) }}",
                                fontSize = 11.sp,
                                color = CyberCyan,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (sub.isBargainActive) {
                                    "Bargain: On ($bargainRangeLabel • kind offer ${nairaFormat.format(bargainMin)})"
                                } else {
                                    "Bargain: Off (Bracket $bargainRangeLabel)"
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (sub.isBargainActive) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = sub.status.label,
                            color = badgeColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { editingSub = sub },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(38.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Edit % / Details", fontSize = 11.sp)
                        }
                        if (sub.status == PartnerSubmissionStatus.PENDING_ADMIN_VERIFICATION) {
                            Button(
                                onClick = { onVerifyOne(sub.id, true, "") },
                                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(38.dp)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Verify", fontSize = 11.sp, fontWeight = FontWeight.Black)
                            }
                            OutlinedButton(
                                onClick = { onVerifyOne(sub.id, false, "Declined in staging") },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(38.dp)
                            ) {
                                Text("Decline", fontSize = 11.sp, color = Color(0xFFEF4444))
                            }
                        }
                    }
                }
            }
        }
    }

    editingSub?.let { target ->
        EditStagedProductDialog(
            submission = target,
            bargainRuleSummary = if (target.isBargainActive) {
                "Bargain Active: $bargainRangeLabel (step ${nairaFormat.format(bargainStep)} • kind offer ${nairaFormat.format(bargainMin)})"
            } else {
                "Bargain Disabled for this staged SKU (Admin bracket: $bargainRangeLabel)"
            },
            onDismiss = { editingSub = null },
            onSave = { cat, name, brand, qty, sizes, price, promo, comm, batch, note ->
                onUpdateSubmission(target.id, cat, name, brand, qty, sizes, price, promo, comm, batch, note)
                editingSub = null
            }
        )
    }

    zoomingImageUrl?.let { url ->
        ZoomableImageDialog(imageUrl = url, title = "Staged Partner Product", onDismiss = { zoomingImageUrl = null })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditStagedProductDialog(
    submission: PartnerProductSubmission,
    bargainRuleSummary: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Int, String, Double, Int, Double, String, String) -> Unit
) {
    var cat by remember { mutableStateOf(submission.category) }
    var name by remember { mutableStateOf(submission.productName) }
    var brand by remember { mutableStateOf(submission.brand) }
    var qty by remember { mutableStateOf(submission.quantity.toString()) }
    var sizes by remember { mutableStateOf(submission.sizesCsv) }
    var price by remember { mutableStateOf(submission.sellingPrice.toInt().toString()) }
    var promo by remember { mutableStateOf(submission.promoDiscountPercent.toString()) }
    var comm by remember { mutableStateOf(submission.commissionPercent.toString()) }
    var batch by remember { mutableStateOf(submission.batchNumber) }
    var note by remember { mutableStateOf(submission.adminNote) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Staged Item & % Fee", fontWeight = FontWeight.Black, fontSize = 16.sp) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = CyberCyan.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = bargainRuleSummary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CyberCyan,
                        modifier = Modifier.padding(8.dp)
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ProductCategory.entries.forEach { c ->
                        FilterChip(selected = cat == c.displayName, onClick = { cat = c.displayName }, label = { Text(c.displayName, fontSize = 10.sp) })
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Product Name") }, singleLine = true)
                OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text("Brand") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = qty, onValueChange = { qty = it.filter { ch -> ch.isDigit() } }, label = { Text("Qty") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = price, onValueChange = { price = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text("Price ₦") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = comm, onValueChange = { comm = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text("Shoppapp % Fee") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = promo, onValueChange = { promo = it.filter { ch -> ch.isDigit() } }, label = { Text("Promo %") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                OutlinedTextField(value = sizes, onValueChange = { sizes = it }, label = { Text("Sizes CSV") }, singleLine = true)
                OutlinedTextField(value = batch, onValueChange = { batch = it }, label = { Text("Batch Tag") }, singleLine = true)
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Admin Verification Note") })
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        cat, name, brand,
                        qty.toIntOrNull() ?: submission.quantity,
                        sizes,
                        price.toDoubleOrNull() ?: submission.sellingPrice,
                        promo.toIntOrNull() ?: submission.promoDiscountPercent,
                        comm.toDoubleOrNull() ?: submission.commissionPercent,
                        batch, note
                    )
                }
            ) {
                Text("Save Changes", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AdminPartnerFolderListSection(
    partners: List<PartnerOrganization>,
    submissions: List<PartnerProductSubmission>,
    transactions: List<PartnerFolderTransaction>,
    allProducts: List<com.example.data.model.Product>,
    adminBargainConfig: AdminBargainConfig,
    nairaFormat: NumberFormat,
    onOpenFolder: (PartnerOrganization) -> Unit
) {
    if (partners.isEmpty()) {
        Text("No Partner Folders exist yet. Finalize a Partner MOU first.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }

    val bargainMin = minOf(adminBargainConfig.minBargainDeductibleAmount, adminBargainConfig.maxBargainDeductibleAmount).coerceAtLeast(0.0)
    val bargainMax = maxOf(adminBargainConfig.minBargainDeductibleAmount, adminBargainConfig.maxBargainDeductibleAmount).coerceAtLeast(bargainMin)
    val bargainRangeLabel = "${nairaFormat.format(bargainMin)}–${nairaFormat.format(bargainMax)}"
    val nowMs = System.currentTimeMillis()
    partners.forEach { folder ->
        val fProds = allProducts.filter { it.partnerId == folder.id }
        val fTxns = transactions.filter { it.partnerId == folder.id }
        val fSales = fTxns
            .filter {
                it.type == PartnerTransactionType.CUSTOMER_ORDER_PAYMENT_ALERT ||
                    it.type == PartnerTransactionType.ORDER_CONFIRMED_SALE
            }
            .groupBy { it.orderId.ifBlank { it.id } }
            .values
            .map { group -> group.firstOrNull { it.type == PartnerTransactionType.ORDER_CONFIRMED_SALE } ?: group.first() }
        val gross = fSales.sumOf { it.grossAmount }
        val profit = fSales.sumOf { it.commissionProfitAmount }
        val stockTotal = fProds.sumOf { it.stockQuantity }
        val isPeriodEnded = folder.status == PartnerAgreementStatus.FINALIZED &&
            folder.hostingContractEndAt > 0L && nowMs >= folder.hostingContractEndAt

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(
                1.5.dp,
                when {
                    folder.status == PartnerAgreementStatus.TERMINATED -> Color(0xFFEF4444)
                    folder.isCatalogLocked -> AccentGold
                    else -> AccentGold.copy(alpha = 0.55f)
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenFolder(folder) }
                .testTag("partner_folder_card_${folder.id}")
        ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AccentGold.copy(alpha = 0.16f),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = AccentGold, modifier = Modifier.size(28.dp))
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${folder.partnerIdentifierIcon.ifBlank { "🏷️" }} ${folder.businessName}",
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (folder.partnerIdentifierLabel.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = AccentGold.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = folder.partnerIdentifierLabel,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = AccentGold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (folder.status == PartnerAgreementStatus.TERMINATED) {
                            Text("TERMINATED", fontSize = 9.sp, fontWeight = FontWeight.Black, color = Color(0xFFEF4444))
                        } else if (folder.isCatalogLocked) {
                            Text("🔒 LOCKED", fontSize = 9.sp, fontWeight = FontWeight.Black, color = AccentGold)
                        } else if (isPeriodEnded) {
                            Text("⏰ PERIOD ENDED", fontSize = 9.sp, fontWeight = FontWeight.Black, color = Color(0xFFEF4444))
                        }
                    }
                    Text(
                        "${folder.primaryCategory} • ${fProds.size} Live SKUs ($stockTotal units) • ${submissions.count { it.partnerId == folder.id }} Submissions",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Gross: ${nairaFormat.format(gross)} • Shoppapp Split: ${nairaFormat.format(profit)} • 30d Hosted: ${nairaFormat.format(folder.totalHostingFeesAutoDeducted)}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = SuccessGreen
                    )
                    Text(
                        text = if (folder.bargainAgreed) {
                            "Bargain MOU: Agreed ($bargainRangeLabel • kind offer ${nairaFormat.format(bargainMin)})"
                        } else {
                            "Bargain MOU: Off"
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (folder.bargainAgreed) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(Icons.Default.Analytics, contentDescription = "Open Folder Analytics", tint = CyberCyan)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminSinglePartnerFolderAnalytics(
    folder: PartnerOrganization,
    folderProducts: List<com.example.data.model.Product>,
    folderSubmissions: List<PartnerProductSubmission>,
    folderTransactions: List<PartnerFolderTransaction>,
    storeProfile: com.example.data.model.StoreProfileConfig,
    nairaFormat: NumberFormat,
    dateTimeFmt: SimpleDateFormat,
    onBackToFolders: () -> Unit,
    onUpdateAccounts: (String, String, String, String) -> Unit,
    onSaveReportPdf: (SalesReportPeriod) -> Unit,
    onToggleCatalogLock: (Boolean, String) -> Unit,
    onRenewContract: (String, Double?) -> Unit,
    onTerminateAndDelete: (String) -> Unit,
    onBillNextHostingCycleNow: () -> Unit,
    onCollectOfflinePenalty: (String, Int, String) -> Unit,
    onSavePaystackSplitSettings: (String, String, String, String, Double, Boolean) -> Unit,
    onVerifyAndSaveSplitRule: (String, String, String, String, String, String, Double, Double, Boolean, String, (Boolean, String) -> Unit) -> Unit = { _, _, _, _, _, _, _, _, _, _, cb -> cb(true, "Saved") },
    onRegisterPaystackSubaccount: (String, String, String) -> Unit,
    onPayHostingViaPaystack: (Double?) -> Unit,
    onVerifyPaystackHosting: (String) -> Unit,
    paystackState: com.example.data.remote.PaystackCheckoutUiState
) {
    val context = LocalContext.current
    var reportPeriod by remember { mutableStateOf(SalesReportPeriod.DAILY) }
    var psBankCode by remember(folder.id, folder.paystackBankCode) {
        mutableStateOf(folder.paystackBankCode.ifBlank { "999992" })
    }
    var psAccountNum by remember(folder.id, folder.paystackAccountNumber) {
        mutableStateOf(folder.paystackAccountNumber)
    }
    var psAccountNm by remember(folder.id, folder.paystackAccountName) {
        mutableStateOf(folder.paystackAccountName.ifBlank { folder.businessName })
    }
    var psSubaccountCode by remember(folder.id, folder.paystackSubaccountCode) {
        mutableStateOf(folder.paystackSubaccountCode)
    }
    var psRecipientCode by remember(folder.id, folder.paystackRecipientCode) {
        mutableStateOf(folder.paystackRecipientCode)
    }
    var psSplitType by remember(folder.id) { mutableStateOf("percentage") }
    var psSplitValueInput by remember(folder.id, folder.stipulatedCommissionPercent) {
        mutableStateOf((100.0 - folder.stipulatedCommissionPercent).coerceIn(5.0, 99.0).toInt().toString())
    }
    var showSplitPinDialog by remember { mutableStateOf(false) }
    var splitPinInput by remember { mutableStateOf("") }
    var psDueHostingAmt by remember(folder.id, folder.pendingHostingFeeBalance) {
        mutableStateOf(folder.pendingHostingFeeBalance.toInt().toString())
    }
    var psAutoDeductHosting by remember(folder.id, folder.autoDeductHostingFromPaystackSplit) {
        mutableStateOf(folder.autoDeductHostingFromPaystackSplit)
    }
    var zoomReceipt by remember { mutableStateOf<String?>(null) }

    var renewDuration by remember(folder.id, folder.hostingDuration) { mutableStateOf(folder.hostingDuration) }
    var renewMonthlyFee by remember(folder.id, folder.monthlyHostingPayment) { mutableStateOf(folder.monthlyHostingPayment.toInt().toString()) }
    var showTerminateDialog by remember { mutableStateOf(false) }

    var auditProductId by remember(folder.id, folderProducts.size) { mutableStateOf(folderProducts.firstOrNull()?.id ?: "") }
    var auditUnreportedQty by remember(folder.id) { mutableStateOf("1") }
    var auditReason by remember(folder.id) { mutableStateOf("") }

    val saleTxns = remember(folderTransactions) {
        folderTransactions
            .filter {
                it.type == PartnerTransactionType.CUSTOMER_ORDER_PAYMENT_ALERT ||
                    it.type == PartnerTransactionType.ORDER_CONFIRMED_SALE
            }
            .groupBy { it.orderId.ifBlank { it.id } }
            .values
            .map { group -> group.firstOrNull { it.type == PartnerTransactionType.ORDER_CONFIRMED_SALE } ?: group.first() }
    }
    val grossSales = saleTxns.sumOf { it.grossAmount }
    val profitEarned = saleTxns.sumOf { it.commissionProfitAmount }
    val partnerNet = saleTxns.sumOf { it.partnerNetAmount }
    val unitsSold = saleTxns.sumOf { it.quantity }
    val liveStockBalance = folderProducts.sumOf { it.stockQuantity }
    val nowMs = System.currentTimeMillis()
    val isTerminated = folder.status == PartnerAgreementStatus.TERMINATED
    val isHostingPeriodEnded = folder.status == PartnerAgreementStatus.FINALIZED &&
        folder.hostingContractEndAt > 0L && nowMs >= folder.hostingContractEndAt
    val shortDateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        IconButton(onClick = onBackToFolders) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Partner Folders")
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(folder.businessName, fontWeight = FontWeight.Black, fontSize = 16.sp)
            Text("Folder ${folder.id} • ${folder.primaryCategory} • ${folder.ownerPhone}", fontSize = 11.sp, color = CyberCyan)
        }
    }

    // Folder Financial & Stock Balance Analytics Card
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF052E16)),
        border = BorderStroke(1.5.dp, AccentGold.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("FOLDER ANALYTICS & AUTOMATED SPLIT LEDGER", fontWeight = FontWeight.Black, color = AccentGold, fontSize = 12.sp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Gross Sales", fontSize = 10.5.sp, color = Color.White.copy(alpha = 0.7f))
                    Text(nairaFormat.format(grossSales), fontWeight = FontWeight.Black, color = Color.White, fontSize = 15.sp)
                }
                Column {
                    Text("Shoppapp Auto-Deduct %", fontSize = 10.5.sp, color = Color.White.copy(alpha = 0.7f))
                    Text(
                        nairaFormat.format(maxOf(profitEarned, folder.totalAutoDeducted247Share)),
                        fontWeight = FontWeight.Black,
                        color = SuccessGreen,
                        fontSize = 15.sp
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Partner Net Deposit", fontSize = 10.5.sp, color = Color.White.copy(alpha = 0.7f))
                    Text(
                        nairaFormat.format(maxOf(partnerNet, folder.totalAutoPartnerNetDeposited)),
                        fontWeight = FontWeight.Black,
                        color = CyberCyan,
                        fontSize = 15.sp
                    )
                }
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.15f))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Live SKUs: ${folderProducts.size}", fontSize = 11.sp, color = Color.White)
                Text("Units Sold: $unitsSold", fontSize = 11.sp, color = AccentGold, fontWeight = FontWeight.Bold)
                Text("Stock Balance: $liveStockBalance", fontSize = 11.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
            }
            Text(
                text = "30-Day Hosting Cycles Billed: ${folder.hostingCyclesBilled} (${nairaFormat.format(folder.totalHostingFeesAutoDeducted)}) • Accrued Offline Penalties: ${nairaFormat.format(folder.totalAccruedOfflinePenalty)}",
                fontSize = 10.5.sp,
                color = Color.White.copy(alpha = 0.85f),
                fontWeight = FontWeight.SemiBold
            )
        }
    }

    // Contract Lifecycle, 30-Day Hosting Billing, Catalog Lock, Renewal & Termination Control Card
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.5.dp,
            when {
                isTerminated -> Color(0xFFEF4444)
                folder.isCatalogLocked -> AccentGold
                isHostingPeriodEnded -> Color(0xFFEF4444)
                else -> SuccessGreen.copy(alpha = 0.65f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_lifecycle_control_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CONTRACT LIFECYCLE & CATALOG CONTROL",
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp,
                    color = AccentGold
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = when {
                        isTerminated -> Color(0xFFEF4444).copy(alpha = 0.18f)
                        folder.isCatalogLocked -> AccentGold.copy(alpha = 0.2f)
                        isHostingPeriodEnded -> Color(0xFFEF4444).copy(alpha = 0.18f)
                        else -> SuccessGreen.copy(alpha = 0.18f)
                    }
                ) {
                    Text(
                        text = when {
                            isTerminated -> "TERMINATED"
                            folder.isCatalogLocked -> "CATALOG LOCKED"
                            isHostingPeriodEnded -> "HOSTING ENDED"
                            else -> "ACTIVE"
                        },
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black,
                        color = when {
                            isTerminated -> Color(0xFFEF4444)
                            folder.isCatalogLocked -> AccentGold
                            isHostingPeriodEnded -> Color(0xFFEF4444)
                            else -> SuccessGreen
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            if (folder.hostingContractStartAt > 0L) {
                Text(
                    text = "Contract: ${shortDateFmt.format(Date(folder.hostingContractStartAt))} → ${shortDateFmt.format(Date(folder.hostingContractEndAt))} • Next 30-Day Billing: ${if (folder.nextHostingBillingDueAt > 0L) shortDateFmt.format(Date(folder.nextHostingBillingDueAt)) else "Pending Finalization"}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isHostingPeriodEnded && !folder.isCatalogLocked && !isTerminated) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFEF4444).copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Color(0xFFEF4444)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Hosting Period Ended — Click Catalog Lock below to disable Add-to-Cart while keeping products displayed.",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFEF4444)
                        )
                    }
                }
            }

            if (!isTerminated) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            onToggleCatalogLock(
                                !folder.isCatalogLocked,
                                if (!folder.isCatalogLocked) "Hosting period ended — Catalog Lock activated by Admin" else "Catalog Lock lifted by Admin"
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (folder.isCatalogLocked) SuccessGreen else AccentGold,
                            contentColor = Color.Black
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_catalog_lock_button_${folder.id}")
                    ) {
                        Icon(
                            imageVector = if (folder.isCatalogLocked) Icons.Default.LockOpen else Icons.Default.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (folder.isCatalogLocked) "Unlock Catalog" else "Catalog Lock",
                            fontWeight = FontWeight.Black,
                            fontSize = 11.5.sp
                        )
                    }

                    OutlinedButton(
                        onClick = onBillNextHostingCycleNow,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_bill_hosting_cycle_button")
                    ) {
                        Text("Deduct 30d Fee Now", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }

                HorizontalDivider()
                Text("Renew Hosting Contract (Unlocks Catalog Lock)", fontSize = 11.5.sp, fontWeight = FontWeight.Black, color = CyberCyan)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = renewDuration,
                        onValueChange = { renewDuration = it },
                        label = { Text("Renewal Duration") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = renewMonthlyFee,
                        onValueChange = { renewMonthlyFee = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Monthly Fee ₦") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            onRenewContract(
                                renewDuration,
                                renewMonthlyFee.toDoubleOrNull()
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_renew_contract_button_${folder.id}")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Renew & Unlock Catalog", fontWeight = FontWeight.Black, fontSize = 11.5.sp)
                    }

                    Button(
                        onClick = { showTerminateDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_terminate_contract_button_${folder.id}")
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Terminate & Delete", fontWeight = FontWeight.Black, fontSize = 11.5.sp)
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    val noticeTitle = when {
                        isTerminated -> "HOSTING CONTRACT TERMINATED & PRODUCTS DELETED"
                        folder.isCatalogLocked -> "HOSTING PERIOD ENDED — CATALOG LOCKED (DISPLAY ONLY)"
                        else -> "HOSTING CONTRACT STATUS & AUTOMATED BILLING UPDATE"
                    }
                    val noticeBody = when {
                        isTerminated -> "Your hosting contract has been terminated and all product images/information removed from catalog & cloud."
                        folder.isCatalogLocked -> "Your hosting period ended. Admin clicked Catalog Lock: products remain displayed with Add-to-Cart paused until contract renewal."
                        else -> "Contract active (${folder.hostingDuration}). Monthly hosting fee (${nairaFormat.format(folder.monthlyHostingPayment)}) is auto-deducted every 30 days."
                    }
                    WhatsAppHelper.sendPartnerLifecycleNotice(
                        context = context,
                        recipientPhone = folder.ownerPhone,
                        partnerName = folder.businessName,
                        headline = noticeTitle,
                        details = noticeBody,
                        storeProfile = storeProfile
                    )
                },
                modifier = Modifier.fillMaxWidth().height(42.dp)
            ) {
                Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Send WhatsApp Contract Lifecycle Notice", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    // Offline Sale Compliance Audit & Accrued Hosting Unit Cost % Collection
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        border = BorderStroke(1.2.dp, Color(0xFFEF4444).copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_offline_audit_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "OFFLINE SALE AUDIT & ACCRUED HOSTING % COLLECTION",
                fontWeight = FontWeight.Black,
                fontSize = 12.sp,
                color = Color(0xFFEF4444)
            )
            Text(
                text = "If a Partner fails to log into the app and Add-to-Cart an offline-sold product, Shoppapp reserves the MOU right to collect the accrued hosting unit cost % from that product.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (folderProducts.isEmpty()) {
                Text("No active live partner SKUs available to audit.", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    folderProducts.forEach { prod ->
                        FilterChip(
                            selected = auditProductId == prod.id,
                            onClick = { auditProductId = prod.id },
                            label = { Text("${prod.title} (Stock:${prod.stockQuantity})", fontSize = 10.5.sp) }
                        )
                    }
                }
                val selectedAuditProd = folderProducts.find { it.id == auditProductId } ?: folderProducts.first()
                val safeAuditQty = (auditUnreportedQty.toIntOrNull() ?: 1).coerceAtLeast(1)
                val unitPct = selectedAuditProd.partnerCommissionPercent.takeIf { it > 0.0 } ?: folder.stipulatedCommissionPercent
                val previewPenalty = (selectedAuditProd.basePrice * safeAuditQty) * (unitPct.coerceIn(0.5, 95.0) / 100.0)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = auditUnreportedQty,
                        onValueChange = { auditUnreportedQty = it.filter { c -> c.isDigit() } },
                        label = { Text("Unreported Sold Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.75f).testTag("admin_audit_qty_input")
                    )
                    OutlinedTextField(
                        value = auditReason,
                        onValueChange = { auditReason = it },
                        label = { Text("Audit Note (Optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1.25f)
                    )
                }
                Text(
                    text = "Accrued Unit Cost (${unitPct}% of ${safeAuditQty}x ${nairaFormat.format(selectedAuditProd.basePrice)}): ${nairaFormat.format(previewPenalty)}",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Black,
                    color = AccentGold
                )
                Button(
                    onClick = {
                        onCollectOfflinePenalty(selectedAuditProd.id, safeAuditQty, auditReason)
                        auditReason = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_collect_offline_penalty_button")
                ) {
                    Text("Collect Accrued Hosting Unit % Fee (${nairaFormat.format(previewPenalty)})", fontWeight = FontWeight.Black, fontSize = 11.5.sp)
                }
            }
        }
    }

    if (showTerminateDialog) {
        AlertDialog(
            onDismissRequest = { showTerminateDialog = false },
            title = { Text("Terminate Contract & Delete Outright?", fontWeight = FontWeight.Black) },
            text = {
                Text(
                    "This permanently terminates ${folder.businessName}'s hosting contract and deletes ALL product images and records from the local catalog and Supabase Cloud. This action cannot be undone.",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showTerminateDialog = false
                        onTerminateAndDelete("Partner decided to terminate hosting contract at period end — deleted outright by Admin")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_terminate_partner_button")
                ) {
                    Text("Delete Images & Terminate", fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTerminateDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Paystack Split Settlement & Hosting Fee Auto-Deduction Card
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, PaystackTeal.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_paystack_split_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CreditCard, contentDescription = null, tint = PaystackTeal, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("PAYSTACK SPLIT SETTLEMENT", fontWeight = FontWeight.Black, fontSize = 12.5.sp, color = PaystackTeal)
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (psSubaccountCode.startsWith("ACCT_")) SuccessGreen.copy(alpha = 0.16f) else AccentGold.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = if (psSubaccountCode.startsWith("ACCT_")) "SUBACCOUNT ACTIVE" else "NEEDS ACCT_ CODE",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black,
                        color = if (psSubaccountCode.startsWith("ACCT_")) SuccessGreen else AccentGold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = "Splits customer Paystack payments automatically after the 1-hour inspection escrow: Shoppapp main account receives Admin split + due Hosting Fee; Partner Subaccount (${psSubaccountCode.ifBlank { "ACCT_..." }}) / Recipient (${psRecipientCode.ifBlank { "RCP_..." }}) receives Partner Net payout.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text("Settlement Bank:", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PaystackGatewayService.SUPPORTED_NIGERIAN_SETTLEMENT_BANKS.forEach { bank ->
                    FilterChip(
                        selected = psBankCode == bank.code,
                        onClick = { psBankCode = bank.code },
                        label = { Text(bank.name.substringBefore(" ("), fontSize = 10.5.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PaystackTeal,
                            selectedLabelColor = PaystackNavy
                        )
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = psAccountNum,
                    onValueChange = { psAccountNum = it.filter { c -> c.isDigit() }.take(10) },
                    label = { Text("10-Digit Account No.") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("admin_paystack_account_input")
                )
                OutlinedTextField(
                    value = psAccountNm,
                    onValueChange = { psAccountNm = it },
                    label = { Text("Account Name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = psSubaccountCode,
                onValueChange = { psSubaccountCode = it.trim() },
                label = { Text("Paystack Subaccount Code (ACCT_...)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_paystack_subaccount_input")
            )
            OutlinedTextField(
                value = psRecipientCode,
                onValueChange = { psRecipientCode = it.trim() },
                label = { Text("Paystack Transfer Recipient Code (RCP_...)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_paystack_recipient_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = psSplitType == "percentage",
                    onClick = { psSplitType = "percentage" },
                    label = { Text("% Split", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = psSplitType == "flat",
                    onClick = { psSplitType = "flat" },
                    label = { Text("Flat Split ₦", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                OutlinedTextField(
                    value = psSplitValueInput,
                    onValueChange = { psSplitValueInput = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text(if (psSplitType == "percentage") "Partner Share %" else "Partner Flat ₦") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("admin_paystack_split_value_input")
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onRegisterPaystackSubaccount(psBankCode, psAccountNum, psSubaccountCode) },
                    colors = ButtonDefaults.buttonColors(containerColor = PaystackTeal, contentColor = PaystackNavy),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_register_paystack_subaccount_button")
                ) {
                    Text("Register Subaccount", fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
                OutlinedButton(
                    onClick = {
                        splitPinInput = ""
                        showSplitPinDialog = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_save_paystack_split_button")
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PIN Save Split", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (showSplitPinDialog) {
                AlertDialog(
                    onDismissRequest = { showSplitPinDialog = false },
                    title = { Text("Confirm Subaccount Split Edit", fontWeight = FontWeight.Black) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Enter your Admin Confirmation PIN to save ${psSubaccountCode.ifBlank { "ACCT_" }} / ${psRecipientCode.ifBlank { "RCP_" }} split rule for ${folder.businessName}.",
                                fontSize = 12.sp
                            )
                            OutlinedTextField(
                                value = splitPinInput,
                                onValueChange = { splitPinInput = it.filter { c -> c.isDigit() }.take(8) },
                                label = { Text("Admin Confirmation PIN") },
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_partner_split_pin_input")
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            enabled = splitPinInput.length >= 4,
                            onClick = {
                                val parsedVal = psSplitValueInput.toDoubleOrNull() ?: (100.0 - folder.stipulatedCommissionPercent)
                                onVerifyAndSaveSplitRule(
                                    psSubaccountCode,
                                    psRecipientCode,
                                    psBankCode,
                                    psAccountNum,
                                    psAccountNm,
                                    psSplitType,
                                    parsedVal,
                                    psDueHostingAmt.toDoubleOrNull() ?: 0.0,
                                    psAutoDeductHosting,
                                    splitPinInput
                                ) { ok, _ ->
                                    if (ok) showSplitPinDialog = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PaystackTeal, contentColor = PaystackNavy),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_confirm_partner_split_pin_button")
                        ) {
                            Text("Verify PIN & Save", fontWeight = FontWeight.Black)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showSplitPinDialog = false }) { Text("Cancel") }
                    }
                )
            }
            HorizontalDivider()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = psDueHostingAmt,
                    onValueChange = { psDueHostingAmt = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Due Hosting Fee ₦") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("admin_pending_hosting_input")
                )
                OutlinedButton(
                    onClick = { psDueHostingAmt = folder.monthlyHostingPayment.toInt().toString() },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Load Monthly (${nairaFormat.format(folder.monthlyHostingPayment)})", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto-Deduct Due Hosting Fee in Paystack Split", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    Text("Routes due hosting fee into Shoppapp's share during product sales.", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = psAutoDeductHosting,
                    onCheckedChange = { psAutoDeductHosting = it },
                    modifier = Modifier.testTag("admin_auto_deduct_hosting_switch")
                )
            }
            Button(
                enabled = !paystackState.isLoading,
                onClick = { onPayHostingViaPaystack(psDueHostingAmt.toDoubleOrNull()) },
                colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = Color.Black),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("admin_pay_hosting_paystack_button")
            ) {
                Text(
                    text = "Pay Monthly Hosting Fee via Paystack (100% Shoppapp)",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Black
                )
            }
            if (paystackState.purpose == "PARTNER_HOSTING_FEE" && paystackState.partnerId == folder.id && paystackState.reference.isNotBlank()) {
                OutlinedButton(
                    enabled = !paystackState.isLoading,
                    onClick = { onVerifyPaystackHosting(paystackState.reference) },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_verify_hosting_paystack_button")
                ) {
                    Text("Verify Hosting Payment (${paystackState.reference})", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Daily / Weekly / Monthly Sales Report & Stock Balance Sender
    val reportPreviewText = remember(reportPeriod, folder, folderProducts, folderTransactions, storeProfile) {
        PartnerDocumentExporter.buildSalesAndStockReportText(folder, reportPeriod, folderProducts, folderTransactions, storeProfile)
    }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, CyberCyan.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Assessment, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Daily / Weekly / Monthly Sales & Stock Report", fontWeight = FontWeight.Black, fontSize = 13.sp, color = CyberCyan)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SalesReportPeriod.entries.forEach { period ->
                    FilterChip(
                        selected = reportPeriod == period,
                        onClick = { reportPeriod = period },
                        label = { Text(period.shortLabel, fontSize = 11.5.sp, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberCyan, selectedLabelColor = Color.Black)
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(reportPreviewText, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(10.dp))
            }
            Button(
                onClick = {
                    WhatsAppHelper.sendPartnerSalesAndStockReport(context, folder.ownerPhone, reportPreviewText)
                },
                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color.Black),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("send_partner_sales_report_button")
            ) {
                Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Send ${reportPeriod.shortLabel} Sales & Stock Report to Partner", fontWeight = FontWeight.Black, fontSize = 12.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        PartnerDocumentExporter.shareSalesReportPdf(context, folder, reportPeriod, folderProducts, folderTransactions, storeProfile)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Share Report PDF", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { onSaveReportPdf(reportPeriod) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Save Report PDF", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Complete Transaction Analytics Ledger (Upload -> Sale & Receipt)
    Text(
        text = "Transaction Lifecycle Ledger (${folderTransactions.size})",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Black
    )
    if (folderTransactions.isEmpty()) {
        Text("No folder lifecycle events recorded yet.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else {
        folderTransactions.forEach { txn ->
            val isSaleEvent = txn.type == PartnerTransactionType.CUSTOMER_ORDER_PAYMENT_ALERT ||
                txn.type == PartnerTransactionType.ORDER_CONFIRMED_SALE
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, if (isSaleEvent) SuccessGreen.copy(alpha = 0.6f) else CyberCyan.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(txn.type.label, fontWeight = FontWeight.Black, fontSize = 11.5.sp, color = if (isSaleEvent) SuccessGreen else CyberCyan)
                        Text(dateTimeFmt.format(Date(txn.timestamp)), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (txn.productName.isNotBlank()) {
                        Text("${txn.productName} (${txn.category}) • Qty: ${txn.quantity}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Amount: ${nairaFormat.format(txn.grossAmount)}", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Shoppapp Profit (${txn.commissionPercent}%): ${nairaFormat.format(txn.commissionProfitAmount)}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black,
                            color = AccentGold
                        )
                    }
                    if (txn.customerName.isNotBlank() || txn.orderId.isNotBlank()) {
                        Text(
                            "Order: ${txn.orderId} • Customer: ${txn.customerName} (${txn.customerPhone})",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (txn.paymentAccount.isNotBlank()) {
                        Text(
                            "Settlement: ${txn.paymentMethod} • ${txn.paymentAccount} • Ref: ${txn.paymentReference}",
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (txn.receiptImageUrl.isNotBlank() || isSaleEvent) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            if (txn.receiptImageUrl.isNotBlank()) {
                                AssistChip(
                                    onClick = { zoomReceipt = txn.receiptImageUrl },
                                    label = { Text("View Receipt", fontSize = 10.5.sp) }
                                )
                            }
                            if (isSaleEvent) {
                                Button(
                                    onClick = {
                                        WhatsAppHelper.sendPartnerPaymentAlert(
                                            context = context,
                                            recipientPhone = folder.ownerPhone,
                                            partnerName = folder.businessName,
                                            orderId = txn.orderId,
                                            customerName = txn.customerName,
                                            customerPhone = txn.customerPhone,
                                            productDetails = txn.productName,
                                            grossAmount = txn.grossAmount,
                                            commissionPercent = txn.commissionPercent,
                                            commissionProfit = txn.commissionProfitAmount,
                                            partnerNetPayout = txn.partnerNetAmount,
                                            paymentMethodLabel = txn.paymentMethod,
                                            paymentAccount = txn.paymentAccount,
                                            paymentRef = txn.paymentReference,
                                            storeProfile = storeProfile
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = Color.Black),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Send Payment Alert", fontSize = 10.5.sp, fontWeight = FontWeight.Black)
                                }
                            }
                        }
                    }
                    if (txn.note.isNotBlank()) {
                        Text(txn.note, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    zoomReceipt?.let { url ->
        ZoomableImageDialog(imageUrl = url, title = "Transaction Payment Receipt", onDismiss = { zoomReceipt = null })
    }
}
