package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.MainViewModel
import com.example.data.model.HostingPeriodUnit
import com.example.data.model.PartnerAgreementStatus
import com.example.data.model.PartnerOrganization
import com.example.data.model.PartnerProductSubmission
import com.example.data.model.PartnerSubmissionStatus
import com.example.data.model.PartnerTransactionType
import com.example.data.model.ProductCategory
import com.example.data.model.ProductColor
import com.example.data.remote.PaystackGatewayService
import com.example.ui.components.DualAxisScrollContainer
import com.example.ui.components.SignaturePadBox
import com.example.ui.components.SignaturePreviewBox
import com.example.ui.components.SizeSelectionBox
import com.example.ui.components.TickableColourPicker
import com.example.ui.theme.AccentGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.MoniepointBlue
import com.example.ui.theme.OPayGreen
import com.example.ui.theme.PaystackNavy
import com.example.ui.theme.PaystackTeal
import com.example.ui.theme.SuccessGreen
import com.example.util.BargainProfitAnalytics
import com.example.util.PartnerDocumentExporter
import com.example.util.ProductImageHelper
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PartnerPortalScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val partners by viewModel.partnerOrganizations.collectAsState()
    val submissions by viewModel.partnerSubmissions.collectAsState()
    val allProducts by viewModel.allProducts.collectAsState()
    val transactions by viewModel.partnerTransactions.collectAsState()
    val storeProfile by viewModel.storeProfile.collectAsState()
    val adminPromo by viewModel.adminPromo.collectAsState()
    val adminBargainConfig by viewModel.adminBargainConfig.collectAsState()
    val adminLoyaltyOfferConfig by viewModel.adminLoyaltyOfferConfig.collectAsState()
    val isWideDualAxisMode by viewModel.isWideDualAxisMode.collectAsState()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = MOU Form, 1 = Upload Products, 2 = Partner Offline Sale Login
    var selectedPartnerId by rememberSaveable { mutableStateOf("") }
    var loggedInPartnerId by rememberSaveable { mutableStateOf("") }
    var activePartnerPaystackPortal by remember { mutableStateOf<Pair<String, String>?>(null) }

    val activePartner = remember(partners, selectedPartnerId) {
        partners.find { it.id == selectedPartnerId } ?: partners.firstOrNull()
    }

    val nairaFormat = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply {
            maximumFractionDigits = 0
        }
    }
    val bargainMin = minOf(adminBargainConfig.minBargainDeductibleAmount, adminBargainConfig.maxBargainDeductibleAmount).coerceAtLeast(0.0)
    val bargainMax = maxOf(adminBargainConfig.minBargainDeductibleAmount, adminBargainConfig.maxBargainDeductibleAmount).coerceAtLeast(bargainMin)
    val bargainStep = adminBargainConfig.bargainStepAmount.coerceAtLeast(1.0)
    val bargainRangeLabel = "${nairaFormat.format(bargainMin)}–${nairaFormat.format(bargainMax)}"
    val bargainBracketSummary = "$bargainRangeLabel (step ${nairaFormat.format(bargainStep)})"
    val bargainPreviewAmounts = remember(bargainMin, bargainMax, bargainStep) {
        BargainProfitAnalytics.generateBracketAmounts(bargainMin, bargainMax, bargainStep, maxChips = 8)
    }
    val todayDateStr = remember {
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())
    }

    // Shared sample/pre-fill fields from MOU Form / Restock New Brand -> Staging Product Upload Tab
    var uploadCategory by rememberSaveable { mutableStateOf(ProductCategory.CLOTHES.displayName) }
    var uploadProductName by rememberSaveable { mutableStateOf("") }
    var uploadBrand by rememberSaveable { mutableStateOf("") }
    var uploadQuantity by rememberSaveable { mutableStateOf("20") }
    var uploadSizesCsv by rememberSaveable { mutableStateOf("M, L, XL") }
    var uploadColors by remember { mutableStateOf(listOf(ProductColor("Black", "#000000"), ProductColor("Navy Blue", "#1E3A8A"))) }
    var uploadSellingPrice by rememberSaveable { mutableStateOf("") }
    var uploadPromoPercent by rememberSaveable { mutableStateOf("0") }
    var uploadCommissionPercent by rememberSaveable { mutableStateOf("10.0") }
    var uploadImageUri by rememberSaveable { mutableStateOf("") }
    var uploadPartnerProductId by rememberSaveable { mutableStateOf("") }
    var uploadExpiryMonths by rememberSaveable { mutableStateOf("12") }
    var uploadSourcingOrigin by rememberSaveable { mutableStateOf(com.example.data.model.ProductSourcingOrigin.LOCAL_SOURCED) }

    // PDF Save Launcher for MOU
    var pendingPdfPartner by remember { mutableStateOf<PartnerOrganization?>(null) }
    val saveMouPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val p = pendingPdfPartner
        if (uri != null && p != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    PartnerDocumentExporter.writePartnerMouPdf(out, p, storeProfile, adminBargainConfig)
                }
                Toast.makeText(context, "Signed MOU PDF saved!", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                Toast.makeText(context, "Could not save MOU PDF.", Toast.LENGTH_SHORT).show()
            }
        }
        pendingPdfPartner = null
    }

    BackHandler {
        viewModel.navigateBack()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Handshake, contentDescription = null, tint = AccentGold, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Business Partner Portal", fontWeight = FontWeight.Black, fontSize = 16.sp)
                            Text("Categorized Hosting & MOU", fontSize = 10.sp, color = CyberCyan)
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = { viewModel.navigateBack() },
                        modifier = Modifier.testTag("partner_portal_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.navigateToHome() },
                        modifier = Modifier.testTag("partner_portal_home_button")
                    ) {
                        Icon(Icons.Default.Home, contentDescription = "Home", tint = CyberCyan)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        modifier = modifier
    ) { innerPadding ->
        DualAxisScrollContainer(
            wideMode = isWideDualAxisMode,
            minWideWidth = 700.dp,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { _, _ ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (isWideDualAxisMode) Modifier else Modifier.widthIn(max = 560.dp))
            ) {
                WorkspaceSwitcherBar(viewModel = viewModel)

                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("1. MOU Form", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1) },
                        icon = { Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(17.dp)) },
                        modifier = Modifier.testTag("partner_tab_mou")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("2. Upload", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1) },
                        icon = { Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(17.dp)) },
                        modifier = Modifier.testTag("partner_tab_upload")
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("3. Offline Sale", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1) },
                        icon = { Icon(Icons.Default.ShoppingCart, contentDescription = null, modifier = Modifier.size(17.dp)) },
                        modifier = Modifier.testTag("partner_tab_offline_sale")
                    )
                }

                if (selectedTab == 0) {
                    // =============================================================
                    // TAB 0: CATEGORIZED PARTNERSHIP & MOU APPLICATION FORM
                    // =============================================================
                    val pendingDraft by viewModel.pendingPartnershipDraft.collectAsState()
                    var businessName by rememberSaveable { mutableStateOf(pendingDraft?.businessName?.ifBlank { pendingDraft?.customerName }.orEmpty()) }
                    var ownerName by rememberSaveable { mutableStateOf(pendingDraft?.customerName.orEmpty()) }
                    var ownerPhone by rememberSaveable { mutableStateOf(pendingDraft?.customerPhone.orEmpty()) }
                    var businessAddress by rememberSaveable { mutableStateOf(pendingDraft?.officeAddress.orEmpty()) }
                    var selectedCategories by remember {
                        mutableStateOf(
                            pendingDraft?.productCategories?.takeIf { it.isNotEmpty() }
                                ?: listOf(ProductCategory.CLOTHES.displayName)
                        )
                    }
                    val primaryCategory = selectedCategories.firstOrNull() ?: ProductCategory.CLOTHES.displayName
                    var nextOfKinName by rememberSaveable { mutableStateOf("") }
                    var nextOfKinGender by rememberSaveable { mutableStateOf("Male") }
                    var nextOfKinPhone by rememberSaveable { mutableStateOf("") }
                    var partnerIdentifierLabel by rememberSaveable { mutableStateOf("") }
                    var partnerIdentifierIcon by rememberSaveable { mutableStateOf("🏷️") }

                    LaunchedEffect(pendingDraft?.id) {
                        val draft = pendingDraft ?: return@LaunchedEffect
                        if (businessName.isBlank()) businessName = draft.businessName.ifBlank { draft.customerName }
                        if (ownerName.isBlank()) ownerName = draft.customerName
                        if (ownerPhone.isBlank()) ownerPhone = draft.customerPhone
                        if (businessAddress.isBlank()) businessAddress = draft.officeAddress
                        if (draft.productCategories.isNotEmpty()) {
                            selectedCategories = draft.productCategories
                        }
                    }

                    // Schedule / Initial Product Spec inside MOU
                    var sampleProductName by rememberSaveable { mutableStateOf("") }
                    var sampleBrand by rememberSaveable { mutableStateOf("") }
                    var sampleQuantity by rememberSaveable { mutableStateOf("20") }
                    var sampleSizesCsv by rememberSaveable { mutableStateOf("M, L, XL") }
                    var sampleSellingPrice by rememberSaveable { mutableStateOf("") }
                    var samplePromoPercent by rememberSaveable { mutableStateOf("0") }
                    var sampleColors by remember { mutableStateOf(listOf(ProductColor("Black", "#000000"), ProductColor("Accent Gold", "#F59E0B"))) }
                    var sampleProductImageUri by rememberSaveable { mutableStateOf("") }
                    val sampleMouImagePicker = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.PickVisualMedia()
                    ) { uri ->
                        if (uri != null) {
                            sampleProductImageUri = uri.toString()
                            Toast.makeText(context, "Product photo attached from phone!", Toast.LENGTH_SHORT).show()
                        }
                    }

                    // Agreement & Editable Commercial Terms
                    var agreementDate by rememberSaveable { mutableStateOf(todayDateStr) }
                    var hostingDuration by rememberSaveable { mutableStateOf("6 Months") }
                    var agreedQtyPerPeriod by rememberSaveable { mutableStateOf("20") }
                    var periodUnit by remember { mutableStateOf(HostingPeriodUnit.PER_MONTH) }
                    var monthlyHostingPayment by rememberSaveable { mutableStateOf("15000") }
                    var commissionPercent by rememberSaveable { mutableStateOf("10.0") }

                    // Dedicated Paystack Split Settlement Business Account (Conventional Nigerian Banks)
                    var paystackBankCode by rememberSaveable { mutableStateOf("044") }
                    var paystackAccountNum by rememberSaveable { mutableStateOf("") }
                    var paystackAccountName by rememberSaveable { mutableStateOf("") }
                    var isBusinessAccountVerified by rememberSaveable { mutableStateOf(false) }
                    var isVerifyingBusinessAccount by remember { mutableStateOf(false) }
                    var businessVerifyMessage by rememberSaveable { mutableStateOf("") }
                    var verifiedBusinessBankName by rememberSaveable { mutableStateOf("") }
                    var autoDeductHostingSplit by rememberSaveable { mutableStateOf(true) }
                    var mouBargainAgreed by rememberSaveable { mutableStateOf(true) }
                    var mouPromoAgreed by rememberSaveable { mutableStateOf(true) }
                    var mouLoyaltyAgreed by rememberSaveable { mutableStateOf(false) }

                    // Dual Signatures & Post-Signature Terms Acceptance
                    var partnerSignatoryName by rememberSaveable { mutableStateOf("") }
                    var partnerSignatureStrokes by rememberSaveable { mutableStateOf("") }
                    var mouTermsReadChecked by rememberSaveable { mutableStateOf(false) }
                    var mouTermsDecision by rememberSaveable { mutableStateOf("") } // "", "ACCEPTED", "DECLINED"

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Hero Gradient Banner
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.5.dp, AccentGold.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color(0xFF052E16), Color(0xFF065F46), Color(0xFF047857))
                                        )
                                    )
                                    .padding(16.dp)
                            ) {
                                Column {
                                    Text(
                                        text = "PARTNER WITH ${storeProfile.storeName.uppercase()}",
                                        color = AccentGold,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 13.sp,
                                        letterSpacing = 0.6.sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Host your categorized products inside a dedicated Partner Folder with automated OPay / Moniepoint alerts, live stock tracking, and signed MOU terms.",
                                        color = Color.White,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        // Existing Partner Applications Quick Status Selector
                        if (partners.isNotEmpty()) {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                                border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Registered Partner Organisations (${partners.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Black,
                                        color = CyberCyan
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    partners.forEach { p ->
                                        val isFinal = p.status == PartnerAgreementStatus.FINALIZED
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(
                                                1.dp,
                                                if (activePartner?.id == p.id) AccentGold else MaterialTheme.colorScheme.outlineVariant
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp)
                                                .clickable {
                                                    selectedPartnerId = p.id
                                                    uploadCategory = p.primaryCategory
                                                    uploadCommissionPercent = p.stipulatedCommissionPercent.toString()
                                                }
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(p.businessName, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                        Text(
                                                            "${p.id} • ${p.selectedCategories.ifEmpty { listOf(p.primaryCategory) }.joinToString(", ")} • ${p.stipulatedCommissionPercent}% fee",
                                                            fontSize = 11.sp,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        Text(
                                                            text = if (p.bargainAgreed) {
                                                                "Bargain MOU: Agreed ($bargainRangeLabel off • kind offer ${nairaFormat.format(bargainMin)})"
                                                            } else {
                                                                "Bargain MOU: Declined (Active bracket $bargainRangeLabel off)"
                                                            },
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (p.bargainAgreed) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = if (isFinal) SuccessGreen.copy(alpha = 0.16f) else AccentGold.copy(alpha = 0.18f)
                                                    ) {
                                                        Text(
                                                            text = if (isFinal) "MOU FINALIZED" else "PENDING ADMIN",
                                                            color = if (isFinal) SuccessGreen else AccentGold,
                                                            fontSize = 9.5.sp,
                                                            fontWeight = FontWeight.Black,
                                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    OutlinedButton(
                                                        onClick = { PartnerDocumentExporter.sharePartnerMouPdf(context, p, storeProfile, adminBargainConfig) },
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                        modifier = Modifier.height(34.dp)
                                                    ) {
                                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("Share MOU PDF", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                    OutlinedButton(
                                                        onClick = {
                                                            pendingPdfPartner = p
                                                            saveMouPdfLauncher.launch("${p.id}_Signed_MOU.pdf")
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                        modifier = Modifier.height(34.dp)
                                                    ) {
                                                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(14.dp))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("Save PDF", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                    if (isFinal) {
                                                        Button(
                                                            onClick = {
                                                                selectedPartnerId = p.id
                                                                uploadCategory = p.primaryCategory
                                                                uploadCommissionPercent = p.stipulatedCommissionPercent.toString()
                                                                selectedTab = 1
                                                            },
                                                            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
                                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                            modifier = Modifier.height(34.dp)
                                                        ) {
                                                            Text("Upload Stock", fontSize = 10.5.sp, fontWeight = FontWeight.Black)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 1. Business Organisation Identity
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Business, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("1. Business Organisation & Product Category", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black)
                                }

                                OutlinedTextField(
                                    value = businessName,
                                    onValueChange = { businessName = it },
                                    label = { Text("Partner Business / Organisation Name *") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("partner_business_name_input")
                                )
                                OutlinedTextField(
                                    value = ownerName,
                                    onValueChange = {
                                        ownerName = it
                                        if (partnerSignatoryName.isBlank()) partnerSignatoryName = it
                                    },
                                    label = { Text("Business Owner / Authorised Director *") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("partner_owner_name_input")
                                )
                                OutlinedTextField(
                                    value = ownerPhone,
                                    onValueChange = { ownerPhone = it },
                                    label = { Text("Owner WhatsApp / Phone Number (For Payment Alerts & Reports) *") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("partner_owner_phone_input")
                                )
                                OutlinedTextField(
                                    value = businessAddress,
                                    onValueChange = { businessAddress = it },
                                    label = { Text("Business Warehouse / Office Address") },
                                    minLines = 2,
                                    modifier = Modifier.fillMaxWidth().testTag("partner_address_input")
                                )

                                Text("Next of Kin Details *", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = AccentGold)
                                OutlinedTextField(
                                    value = nextOfKinName,
                                    onValueChange = { nextOfKinName = it },
                                    label = { Text("Next of Kin Full Name *") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("partner_nok_name_input")
                                )
                                Text("Next of Kin Gender *", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Male", "Female", "Other").forEach { genderOpt ->
                                        FilterChip(
                                            selected = nextOfKinGender == genderOpt,
                                            onClick = { nextOfKinGender = genderOpt },
                                            label = { Text(genderOpt, fontSize = 11.5.sp) },
                                            modifier = Modifier.testTag("partner_nok_gender_chip_$genderOpt")
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = nextOfKinPhone,
                                    onValueChange = { nextOfKinPhone = it },
                                    label = { Text("Next of Kin Phone Number(s) *") },
                                    placeholder = { Text("e.g. +234801..., +234802...") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("partner_nok_phone_input")
                                )

                                Text(
                                    text = "Select Product Categories (Tap 1 or more) *",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Selected (${selectedCategories.size}): ${selectedCategories.joinToString(", ")}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("partner_mou_selected_categories_summary")
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    ProductCategory.entries.forEach { cat ->
                                        val isSel = selectedCategories.any { it.equals(cat.displayName, ignoreCase = true) }
                                        FilterChip(
                                            selected = isSel,
                                            onClick = {
                                                selectedCategories = if (isSel) {
                                                    if (selectedCategories.size > 1) {
                                                        selectedCategories.filterNot { it.equals(cat.displayName, ignoreCase = true) }
                                                    } else {
                                                        selectedCategories
                                                    }
                                                } else {
                                                    selectedCategories + cat.displayName
                                                }
                                            },
                                            label = { Text(cat.displayName, fontSize = 11.5.sp, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = Color(0xFF064E3B),
                                                    selectedLabelColor = AccentGold
                                                ),
                                                modifier = Modifier.testTag("partner_mou_category_${cat.name.lowercase()}")
                                            )
                                        }
                                    }

                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Partner Distinctive Catalog Identifier (For Paystack Split & Badge)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Black,
                                    color = AccentGold
                                )
                                Text(
                                    text = "Appears on every hosted product in the store catalog and tells Paystack which partner earns the split on mixed-cart orders.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = partnerIdentifierLabel,
                                    onValueChange = { partnerIdentifierLabel = it },
                                    label = { Text("Partner Identifier Label / Number (e.g. PTR-01)") },
                                    placeholder = { Text("Leave blank to auto-generate e.g. ID-ABCD-42") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("partner_mou_identifier_label_input")
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf("🏷️", "⭐", "💎", "🛍️", "👑", "🔥", "✅", "🚀").forEach { iconOpt ->
                                        FilterChip(
                                            selected = partnerIdentifierIcon == iconOpt,
                                            onClick = { partnerIdentifierIcon = iconOpt },
                                            label = { Text(iconOpt, fontSize = 14.sp) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("partner_mou_identifier_icon_$iconOpt")
                                        )
                                    }
                                }
                            }
                        }

                        // 2. Categorized Product Details Schedule
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Category, contentDescription = null, tint = AccentGold, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("2. Categorized Product Schedule (Sample / Opening Line)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black)
                                }
                                Text(
                                    text = "Declare product details covered by this partnership MOU (automatically carried over once Admin finalizes your agreement).",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                var sampleCategoryDropdownExpanded by remember { mutableStateOf(false) }
                                ExposedDropdownMenuBox(
                                    expanded = sampleCategoryDropdownExpanded,
                                    onExpandedChange = { sampleCategoryDropdownExpanded = !sampleCategoryDropdownExpanded },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("partner_mou_product_category_dropdown")
                                ) {
                                    OutlinedTextField(
                                        value = primaryCategory,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Intended Hosting Product Category (All App Categories) *") },
                                        trailingIcon = {
                                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = sampleCategoryDropdownExpanded)
                                        },
                                        singleLine = true,
                                        modifier = Modifier
                                            .menuAnchor()
                                            .fillMaxWidth()
                                    )
                                    ExposedDropdownMenu(
                                        expanded = sampleCategoryDropdownExpanded,
                                        onDismissRequest = { sampleCategoryDropdownExpanded = false }
                                    ) {
                                        ProductCategory.entries.forEach { cat ->
                                            DropdownMenuItem(
                                                text = { Text(cat.displayName, fontWeight = FontWeight.SemiBold) },
                                                onClick = {
                                                    selectedCategories = listOf(cat.displayName) +
                                                        selectedCategories.filterNot { it.equals(cat.displayName, ignoreCase = true) }
                                                    if (sampleProductName.isBlank()) {
                                                        sampleProductName = "${cat.displayName} Hosting Line"
                                                    }
                                                    sampleCategoryDropdownExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                var productNameCatMenuExpanded by remember { mutableStateOf(false) }
                                ExposedDropdownMenuBox(
                                    expanded = productNameCatMenuExpanded,
                                    onExpandedChange = { productNameCatMenuExpanded = !productNameCatMenuExpanded },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("partner_mou_product_name_dropdown")
                                ) {
                                    OutlinedTextField(
                                        value = sampleProductName,
                                        onValueChange = { sampleProductName = it },
                                        label = { Text("Product Name / Select Category *") },
                                        placeholder = { Text("Type product name or tap dropdown for app categories") },
                                        trailingIcon = {
                                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = productNameCatMenuExpanded)
                                        },
                                        singleLine = true,
                                        modifier = Modifier
                                            .menuAnchor()
                                            .fillMaxWidth()
                                            .testTag("partner_mou_sample_product_name_input")
                                    )
                                    ExposedDropdownMenu(
                                        expanded = productNameCatMenuExpanded,
                                        onDismissRequest = { productNameCatMenuExpanded = false }
                                    ) {
                                        ProductCategory.entries.forEach { cat ->
                                            DropdownMenuItem(
                                                text = { Text("${cat.displayName} (Category)", fontSize = 13.sp) },
                                                onClick = {
                                                    sampleProductName = cat.displayName
                                                    selectedCategories = listOf(cat.displayName) +
                                                        selectedCategories.filterNot { it.equals(cat.displayName, ignoreCase = true) }
                                                    productNameCatMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = sampleBrand,
                                        onValueChange = { sampleBrand = it },
                                        label = { Text("Brand") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = sampleQuantity,
                                        onValueChange = { sampleQuantity = it.filter { c -> c.isDigit() } },
                                        label = { Text("Quantity") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(0.7f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = sampleSellingPrice,
                                        onValueChange = { sampleSellingPrice = it.filter { c -> c.isDigit() || c == '.' } },
                                        label = { Text("Selling Price (₦)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SelectablePercentDropdownField(
                                        value = samplePromoPercent,
                                        onValueChange = { samplePromoPercent = it.filter { c -> c.isDigit() } },
                                        label = "Promo % (Opt)",
                                        presets = listOf("0", "5", "10", "15", "20", "25", "30", "40", "50"),
                                        modifier = Modifier.weight(0.85f),
                                        fieldTestTag = "partner_mou_sample_promo_percent_input"
                                    )
                                }

                                SizeSelectionBox(
                                    category = primaryCategory,
                                    availableSizesCsv = sampleSizesCsv,
                                    onSizesChanged = { sampleSizesCsv = it }
                                )

                                TickableColourPicker(
                                    selectedColors = sampleColors,
                                    onColorsChanged = { sampleColors = it }
                                )

                                // Phone Photo Picker Upload Link for Product of Interest in MOU Form
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (sampleProductImageUri.isNotBlank()) SuccessGreen else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (sampleProductImageUri.isNotBlank()) {
                                            AsyncImage(
                                                model = sampleProductImageUri,
                                                contentDescription = "Selected Product of Interest Photo",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(150.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clipToBounds()
                                                    .testTag("partner_mou_picked_image_preview")
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                sampleMouImagePicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("partner_mou_pick_image_button")
                                        ) {
                                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (sampleProductImageUri.isNotBlank()) {
                                                    "Change Product Photo from Phone"
                                                } else {
                                                    "Upload Product Image from Phone (Product of Interest)"
                                                },
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 3. Editable Agreement Duration, Quota, Hosting Payment & Stipulated % Offer
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Schedule, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("3. Hosting Duration, Editable Quota & % Fee", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black)
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = agreementDate,
                                        onValueChange = { agreementDate = it },
                                        label = { Text("Date of Partnership Agreement *") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = hostingDuration,
                                        onValueChange = { hostingDuration = it },
                                        label = { Text("Duration of Hosting Time *") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf("3 Months", "6 Months", "12 Months", "24 Months").forEach { dur ->
                                        AssistChip(
                                            onClick = { hostingDuration = dur },
                                            label = { Text(dur, fontSize = 11.sp) }
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = agreedQtyPerPeriod,
                                        onValueChange = { agreedQtyPerPeriod = it.filter { c -> c.isDigit() } },
                                        label = { Text("Agreed Product Qty (Editable)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = monthlyHostingPayment,
                                        onValueChange = { monthlyHostingPayment = it.filter { c -> c.isDigit() || c == '.' } },
                                        label = { Text("Monthly Hosting Fee ₦ (Editable)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Text("Supply Quota Period:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    HostingPeriodUnit.entries.forEach { unit ->
                                        FilterChip(
                                            selected = periodUnit == unit,
                                            onClick = { periodUnit = unit },
                                            label = { Text(unit.label, fontSize = 11.sp) }
                                        )
                                    }
                                }

                                SelectablePercentDropdownField(
                                    value = commissionPercent,
                                    onValueChange = { commissionPercent = it.filter { c -> c.isDigit() || c == '.' } },
                                    label = "Stipulated % Offer Paid to ${storeProfile.storeName} per Product (Dropdown or Custom)",
                                    presets = listOf("5.0", "7.5", "10.0", "12.5", "15.0", "20.0", "25.0", "30.0"),
                                    supportingText = {
                                        Text("Select a percentage tier from the dropdown or type custom % (paid to ${storeProfile.storeName} per unit sold).")
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    fieldTestTag = "partner_commission_percent_input"
                                )

                                HorizontalDivider()
                                Text(
                                    text = "App Promotional Offers Box (Read Summaries Before Choosing)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Black,
                                    color = CyberCyan
                                )
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.4f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("partner_mou_promo_summaries_card")
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Column {
                                            Text(
                                                text = "1. Price Bargain Offer (${if (adminBargainConfig.isActive) "Active Storewide" else "Admin Standby"})",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Black,
                                                color = CyberCyan
                                            )
                                            Text(
                                                text = "Customers propose a deductible amount at checkout between ${nairaFormat.format(bargainMin)} and ${nairaFormat.format(bargainMax)} (step ${nairaFormat.format(bargainStep)}) for instant approval; outside offers receive ${nairaFormat.format(bargainMin)} as a kind offer (Scope: ${adminBargainConfig.designatedCategory}, Min Cart: ${nairaFormat.format(adminBargainConfig.minCheckoutThreshold)}).",
                                                fontSize = 10.5.sp,
                                                lineHeight = 14.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                bargainPreviewAmounts.forEach { amt ->
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = CyberCyan.copy(alpha = 0.12f),
                                                        border = BorderStroke(0.8.dp, CyberCyan.copy(alpha = 0.45f))
                                                    ) {
                                                        Text(
                                                            text = "-${nairaFormat.format(amt)}",
                                                            fontSize = 9.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = CyberCyan,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = AccentGold.copy(alpha = 0.14f)
                                                ) {
                                                    Text(
                                                        text = "Kind offer: ${nairaFormat.format(bargainMin)}",
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = AccentGold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                        Column {
                                            Text(
                                                text = "2. ${adminPromo.title} (${adminPromo.discountPercent}% Promo Markdown)",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Black,
                                                color = AccentGold
                                            )
                                            Text(
                                                text = "Applies promotional percentage discounts (current storefront promo: ${adminPromo.discountPercent}% on ${adminPromo.targetCategory ?: "All Categories"}, or your SKU Promo %) to boost conversion during campaigns.",
                                                fontSize = 10.5.sp,
                                                lineHeight = 14.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                        Column {
                                            Text(
                                                text = "3. ${adminLoyaltyOfferConfig.title} (Repeat-Buyer Reward)",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Black,
                                                color = SuccessGreen
                                            )
                                            Text(
                                                text = "Customers spending ≥ ${nairaFormat.format(adminLoyaltyOfferConfig.minRecurrentCheckoutAmount)} across ${adminLoyaltyOfferConfig.minPatronages} orders within ${adminLoyaltyOfferConfig.windowDays} days unlock a ${nairaFormat.format(adminLoyaltyOfferConfig.claimableTotalReward)} loyalty reward + points redemption (Scope: ${adminLoyaltyOfferConfig.designatedCategory}).",
                                                fontSize = 10.5.sp,
                                                lineHeight = 14.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = mouBargainAgreed,
                                        onClick = { mouBargainAgreed = !mouBargainAgreed },
                                        label = {
                                            Text(
                                                text = if (mouBargainAgreed) "Bargain Agreed ($bargainRangeLabel)" else "Bargain Agreed",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("partner_mou_bargain_agreed_chip")
                                    )
                                    FilterChip(
                                        selected = mouPromoAgreed,
                                        onClick = { mouPromoAgreed = !mouPromoAgreed },
                                        label = { Text("Promo Agreed", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("partner_mou_promo_agreed_chip")
                                    )
                                    FilterChip(
                                        selected = mouLoyaltyAgreed,
                                        onClick = { mouLoyaltyAgreed = !mouLoyaltyAgreed },
                                        label = { Text("Loyalty Agreed", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("partner_mou_loyalty_agreed_chip")
                                    )
                                }
                                Text(
                                    text = if (mouBargainAgreed) {
                                        "MOU records your consent to the active price bargain bracket: $bargainBracketSummary, kind offer ${nairaFormat.format(bargainMin)}."
                                    } else {
                                        "Price bargain is currently declined for your MOU; you can opt in above to allow the $bargainRangeLabel deductible bracket."
                                    },
                                    fontSize = 10.sp,
                                    color = if (mouBargainAgreed) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // 4. Dedicated Paystack Automated Split Settlement Corporate Business Account
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AccountBalance, contentDescription = null, tint = PaystackTeal, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("4. Paystack Split Settlement Business Bank", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black)
                                }
                                Text(
                                    text = "Partner MUST provide a verifiable corporate/business account at any conventional commercial bank in Nigeria maintaining a residual minimum balance of ₦100,000 deductible every 30 days for automated hosting fee settlement & Paystack transaction split.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Select Conventional Nigerian Commercial Bank *",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = PaystackTeal
                                )
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PaystackGatewayService.CONVENTIONAL_NIGERIAN_COMMERCIAL_BANKS.forEach { bank ->
                                        FilterChip(
                                            selected = paystackBankCode == bank.code,
                                            onClick = {
                                                paystackBankCode = bank.code
                                                isBusinessAccountVerified = false
                                                verifiedBusinessBankName = ""
                                                businessVerifyMessage = ""
                                            },
                                            label = { Text(bank.name.substringBefore(" ("), fontSize = 10.5.sp) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = PaystackTeal,
                                                selectedLabelColor = PaystackNavy
                                            ),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = paystackAccountNum,
                                        onValueChange = {
                                            paystackAccountNum = it.filter { c -> c.isDigit() }.take(10)
                                            isBusinessAccountVerified = false
                                            verifiedBusinessBankName = ""
                                            businessVerifyMessage = ""
                                        },
                                        label = { Text("10-Digit Business NUBAN *") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("partner_paystack_account_input")
                                    )
                                    OutlinedTextField(
                                        value = paystackAccountName,
                                        onValueChange = { paystackAccountName = it },
                                        label = { Text("Registered Business Acct Name") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("partner_paystack_account_name_input")
                                    )
                                }
                                Button(
                                    enabled = !isVerifyingBusinessAccount && paystackAccountNum.length == 10,
                                    onClick = {
                                        isVerifyingBusinessAccount = true
                                        businessVerifyMessage = ""
                                        viewModel.verifyPartnerBusinessBankAccount(
                                            businessName = businessName,
                                            bankCode = paystackBankCode,
                                            accountNumber = paystackAccountNum,
                                            enteredAccountName = paystackAccountName
                                        ) { res ->
                                            isVerifyingBusinessAccount = false
                                            isBusinessAccountVerified = res.success && res.isVerifiedBusinessAccount
                                            verifiedBusinessBankName = res.bankName
                                            if (res.resolvedAccountName.isNotBlank()) {
                                                paystackAccountName = res.resolvedAccountName
                                            }
                                            businessVerifyMessage = res.message
                                            Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isBusinessAccountVerified) SuccessGreen else PaystackTeal,
                                        contentColor = if (isBusinessAccountVerified) Color.White else PaystackNavy
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("partner_verify_business_account_button")
                                ) {
                                    if (isVerifyingBusinessAccount) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = PaystackNavy)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Verifying Business Account via Paystack...", fontWeight = FontWeight.Black, fontSize = 11.5.sp)
                                    } else {
                                        Icon(
                                            imageVector = if (isBusinessAccountVerified) Icons.Default.Verified else Icons.Default.AccountBalance,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isBusinessAccountVerified) {
                                                "Verified Corporate Account ($verifiedBusinessBankName)"
                                            } else {
                                                "Verify Business Bank Account (Paystack Auth)"
                                            },
                                            fontWeight = FontWeight.Black,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                                if (businessVerifyMessage.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isBusinessAccountVerified) SuccessGreen.copy(alpha = 0.14f) else Color(0xFFDC2626).copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, if (isBusinessAccountVerified) SuccessGreen else Color(0xFFDC2626)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("partner_business_account_verify_status")
                                    ) {
                                        Text(
                                            text = businessVerifyMessage,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isBusinessAccountVerified) SuccessGreen else Color(0xFFDC2626),
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Auto-deduct due Monthly Hosting Fee (₦100,000 residual min every 30 days) in Paystack split",
                                        fontSize = 11.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Switch(
                                        checked = autoDeductHostingSplit,
                                        onCheckedChange = { autoDeductHostingSplit = it }
                                    )
                                }
                            }
                        }

                        var partnerLegalName by rememberSaveable { mutableStateOf(activePartner?.partnerLegalPractitionerName.orEmpty()) }
                        var partnerLegalRank by rememberSaveable { mutableStateOf(activePartner?.partnerLegalPractitionerRank.orEmpty()) }
                        var partnerLegalSigStrokes by rememberSaveable { mutableStateOf(activePartner?.partnerLegalPractitionerSignatureStrokes.orEmpty()) }
                        var partnerLegalTime by rememberSaveable {
                            mutableStateOf(
                                activePartner?.partnerLegalPractitionerSignedTime?.ifBlank {
                                    java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date())
                                } ?: java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date())
                            )
                        }
                        var partnerLegalDate by rememberSaveable { mutableStateOf(activePartner?.partnerLegalPractitionerSignedDate?.ifBlank { agreementDate } ?: agreementDate) }

                        // 5. Memorandum of Understanding (MOU) & Dual Signatures
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.5.dp, AccentGold.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "5. MEMORANDUM OF UNDERSTANDING (MOU)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Black,
                                    color = AccentGold
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    val feeAmt = monthlyHostingPayment.toDoubleOrNull() ?: 0.0
                                    val commVal = commissionPercent.toDoubleOrNull() ?: 10.0
                                    val badgePreview = "$partnerIdentifierIcon ${partnerIdentifierLabel.trim().ifBlank { "[Auto Identifier Code]" }}"
                                    Text(
                                        text = """
                                            THIS MEMORANDUM OF UNDERSTANDING is entered on $agreementDate between ${storeProfile.storeName} ("Host Platform") and ${businessName.ifBlank { "[Partner Business]" }} ("Partner").
                                            
                                            1. Category, Identifier & Supply: Partner ($badgePreview) supplies authentic '${selectedCategories.joinToString(", ")}' items at ${agreedQtyPerPeriod.ifBlank { "20" }} units ${periodUnit.label} for a hosting duration of $hostingDuration.
                                            2. Automated Per-Product MOU % Split: When a customer pays for a Partner product, $commVal% is automatically deducted to ${storeProfile.storeName}'s account and the remaining balance is deposited to the Partner's account via Paystack transaction split matched to $badgePreview.
                                            3. Section 5.1 — Official Business Account & ₦100,000.00 Residual Balance: Partner must link a verifiable official business bank account in the partnership disbursement structure and maintain a minimum residual balance of ₦100,000.00 (One Hundred Thousand Naira) to support automated Monthly Hosting Fee deductions.
                                            4. Section 5.2 — Automated Paystack Hosting Fee Debit & Transfer: Paystack automatically deducts the Monthly Hosting Fee of ${nairaFormat.format(feeAmt)} from the Partner's official business account and transfers it into Admin's official account on the 1st day of every new hosting month.
                                            5. Section 5.3 — Catalog Pause & Lock on Insufficient Funds: If funds are insufficient on the 1st day of the hosting month (or Paystack deduction fails), Admin immediately pauses and locks Partner's product catalog ("CATALOG LOCKED — HOSTING FEE UNPAID") until Partner credits their account and Paystack completes deduction and transfer.
                                            6. Paystack Escrow Freeze, 7-Day Refund & 24-Hour Return Rule: Standard escrow releases after the 1-hour inspection window unless interrupted. When a Customer submits "Request Refund" with exact delivered product image/screenshot proof (Section c) and returns the item to the originating Pickup Station within 24 hours (Section e), Paystack freezes the locked amount and resolves verified compliant claims within 7 days (Section a, Customer-first bank payout; Admin & Partner forfeit split commissions). Only on breach of Return Policy Rules (Sections c, d, e) or Customer Section (b) minor-issue acceptance shall Admin/Customer initiate UNFREEZE/RELEASE with Paystack 4-digit confirmation PIN to complete the Shoppapp/Partner split.
                                            7. Offline Sale Rule ("Mark Offline Sale as Sold"): Whenever Partner sells any hosted product offline, Partner must click "Mark Offline Sale as Sold" to deduct stock accurately; unremoved offline sales trigger "Not Removed from Catalog" MOU warnings/holds and accrued hosting % deductions ($commVal%).
                                        """.trimIndent(),
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }

                                OutlinedTextField(
                                    value = partnerSignatoryName,
                                    onValueChange = { partnerSignatoryName = it },
                                    label = { Text("Partner Business Owner Signatory Name *") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                SignaturePadBox(
                                    strokesData = partnerSignatureStrokes,
                                    onStrokesChanged = { partnerSignatureStrokes = it },
                                    title = "Partnering Business Owner Signature *",
                                    testTagPrefix = "partner_mou_signature_pad"
                                )

                                SignaturePreviewBox(
                                    strokesData = activePartner?.adminCounterSignatureStrokes ?: "",
                                    signerName = activePartner?.adminCounterSignatureName?.ifBlank { "Shoppapp Management (Signs in Admin Control Room)" }
                                        ?: "Shoppapp Management (Counter-signs upon review)",
                                    roleLabel = "SHOPPAPP COUNTER-SIGNATURE STATUS"
                                )

                                HorizontalDivider()

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "LEGAL PRACTITIONER ATTESTATION COLUMNS",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Black,
                                            color = CyberCyan
                                        )
                                        OutlinedTextField(
                                            value = partnerLegalName,
                                            onValueChange = { partnerLegalName = it },
                                            label = { Text("Partner's Legal Practitioner Name") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("partner_legal_practitioner_name_input")
                                        )
                                        OutlinedTextField(
                                            value = partnerLegalRank,
                                            onValueChange = { partnerLegalRank = it },
                                            label = { Text("Rank / Title (e.g. Esq., SAN, Principal Counsel)") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("partner_legal_practitioner_rank_input")
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = partnerLegalTime,
                                                onValueChange = { partnerLegalTime = it },
                                                label = { Text("Time") },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedTextField(
                                                value = partnerLegalDate,
                                                onValueChange = { partnerLegalDate = it },
                                                label = { Text("Date") },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        SignaturePadBox(
                                            strokesData = partnerLegalSigStrokes,
                                            onStrokesChanged = { partnerLegalSigStrokes = it },
                                            title = "Partner's Legal Practitioner Signature",
                                            testTagPrefix = "partner_legal_practitioner_sig"
                                        )
                                        if (activePartner?.adminLegalPractitionerName?.isNotBlank() == true) {
                                            Text(
                                                text = "Admin's Legal Practitioner: ${activePartner.adminLegalPractitionerName} (${activePartner.adminLegalPractitionerRank}) • ${activePartner.adminLegalPractitionerSignedDate} ${activePartner.adminLegalPractitionerSignedTime}",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = SuccessGreen
                                            )
                                        } else {
                                            Text(
                                                text = "Admin's Legal Practitioner column completes when Shoppapp Admin counter-signs.",
                                                fontSize = 10.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                HorizontalDivider()

                                // Post-Signature Terms & Conditions Read Checkbox & Accept/Decline Buttons
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable {
                                            mouTermsReadChecked = !mouTermsReadChecked
                                            if (!mouTermsReadChecked && mouTermsDecision == "ACCEPTED") {
                                                mouTermsDecision = ""
                                            }
                                        }
                                        .testTag("partner_mou_read_terms_row")
                                ) {
                                    Checkbox(
                                        checked = mouTermsReadChecked,
                                        onCheckedChange = { checked ->
                                            mouTermsReadChecked = checked
                                            if (!checked && mouTermsDecision == "ACCEPTED") {
                                                mouTermsDecision = ""
                                            }
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("partner_mou_read_terms_checkbox")
                                    )
                                    Text(
                                        text = "I have read and understand the Partnership Terms and Conditions",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (mouTermsReadChecked) SuccessGreen else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            if (!mouTermsReadChecked) {
                                                mouTermsReadChecked = true
                                            }
                                            mouTermsDecision = "ACCEPTED"
                                            Toast.makeText(context, "Partnership MOU Terms & Conditions Accepted.", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (mouTermsDecision == "ACCEPTED") SuccessGreen else SuccessGreen.copy(alpha = 0.22f),
                                            contentColor = if (mouTermsDecision == "ACCEPTED") Color.White else SuccessGreen
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("partner_mou_accept_terms_button")
                                    ) {
                                        Text(
                                            text = if (mouTermsDecision == "ACCEPTED") "✓ Accepted MOU Terms" else "Accept MOU Terms & Conditions",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Black,
                                            maxLines = 2
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            mouTermsDecision = "DECLINED"
                                            Toast.makeText(context, "Partnership MOU Terms Declined. Application cannot be submitted unless accepted.", Toast.LENGTH_LONG).show()
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = if (mouTermsDecision == "DECLINED") Color(0xFFDC2626).copy(alpha = 0.14f) else Color.Transparent,
                                            contentColor = Color(0xFFDC2626)
                                        ),
                                        border = BorderStroke(1.2.dp, Color(0xFFDC2626)),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("partner_mou_decline_terms_button")
                                    ) {
                                        Text(
                                            text = if (mouTermsDecision == "DECLINED") "✕ Declined MOU Terms" else "Decline MOU Terms & Conditions",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Black,
                                            maxLines = 2
                                        )
                                    }
                                }

                                if (mouTermsDecision.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (mouTermsDecision == "ACCEPTED") SuccessGreen.copy(alpha = 0.12f) else Color(0xFFDC2626).copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, if (mouTermsDecision == "ACCEPTED") SuccessGreen else Color(0xFFDC2626)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (mouTermsDecision == "ACCEPTED") {
                                                "✓ MOU Terms & Conditions Confirmed Accepted — Ready to Submit."
                                            } else {
                                                "✕ MOU Terms & Conditions Declined — Accept terms above to proceed with submission."
                                            },
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (mouTermsDecision == "ACCEPTED") SuccessGreen else Color(0xFFDC2626),
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                if (businessName.isBlank() || ownerName.isBlank() || ownerPhone.isBlank()) {
                                    Toast.makeText(context, "Enter Business Name, Owner Name, and Phone Number.", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                if (!PaystackGatewayService.isConventionalNigerianBank(paystackBankCode) || paystackAccountNum.length != 10) {
                                    Toast.makeText(context, "Select a conventional Nigerian bank and enter a 10-digit business account number.", Toast.LENGTH_LONG).show()
                                    return@Button
                                }
                                if (!isBusinessAccountVerified) {
                                    Toast.makeText(context, "Verify your conventional business bank account via Paystack first.", Toast.LENGTH_LONG).show()
                                    return@Button
                                }
                                if (partnerSignatureStrokes.isBlank()) {
                                    Toast.makeText(context, "Please draw your Partner Business Owner signature on the MOU pad.", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                if (!mouTermsReadChecked || mouTermsDecision != "ACCEPTED") {
                                    Toast.makeText(context, "Tick 'I have read and understand...' and click Accept MOU Terms & Conditions first.", Toast.LENGTH_LONG).show()
                                    return@Button
                                }
                                val comm = commissionPercent.toDoubleOrNull() ?: 10.0
                                val qty = agreedQtyPerPeriod.toIntOrNull() ?: 20
                                val hostingFee = monthlyHostingPayment.toDoubleOrNull() ?: 0.0

                                viewModel.submitPartnerAgreementApplication(
                                    businessName = businessName,
                                    ownerName = ownerName,
                                    ownerPhone = ownerPhone,
                                    businessAddress = businessAddress,
                                    primaryCategory = selectedCategories.joinToString(", "),
                                    opayAccountNumber = "",
                                    opayAccountName = "",
                                    moniepointAccountNumber = "",
                                    moniepointAccountName = "",
                                    agreementDate = agreementDate,
                                    hostingDuration = hostingDuration,
                                    agreedQuantityPerPeriod = qty,
                                    periodUnit = periodUnit,
                                    monthlyHostingPayment = hostingFee,
                                    stipulatedCommissionPercent = comm,
                                    partnerSignatureName = partnerSignatoryName.ifBlank { ownerName },
                                    partnerSignatureStrokes = partnerSignatureStrokes,
                                    paystackBankCode = paystackBankCode,
                                    paystackAccountNumber = paystackAccountNum,
                                    paystackAccountName = paystackAccountName.ifBlank { businessName },
                                    autoDeductHostingFromPaystackSplit = autoDeductHostingSplit,
                                    nextOfKinName = nextOfKinName,
                                    nextOfKinGender = nextOfKinGender,
                                    nextOfKinPhone = nextOfKinPhone,
                                    customerId = pendingDraft?.customerId ?: viewModel.currentCustomer.value?.id.orEmpty(),
                                    selectedCategories = selectedCategories,
                                    sampleProductName = sampleProductName.trim(),
                                    sampleProductImageUrl = sampleProductImageUri,
                                    partnerIdentifierLabel = partnerIdentifierLabel.trim(),
                                    partnerIdentifierIcon = partnerIdentifierIcon.trim().ifBlank { "🏷️" },
                                    bargainAgreed = mouBargainAgreed,
                                    promoAgreed = mouPromoAgreed,
                                    loyaltyAgreed = mouLoyaltyAgreed,
                                    isBusinessAccountVerified = isBusinessAccountVerified,
                                    verifiedBusinessBankName = verifiedBusinessBankName,
                                    mouTermsAccepted = (mouTermsDecision == "ACCEPTED"),
                                    partnerLegalPractitionerName = partnerLegalName,
                                    partnerLegalPractitionerRank = partnerLegalRank,
                                    partnerLegalPractitionerSignatureStrokes = partnerLegalSigStrokes,
                                    partnerLegalPractitionerSignedTime = partnerLegalTime,
                                    partnerLegalPractitionerSignedDate = partnerLegalDate
                                ) { created ->
                                    viewModel.clearPendingPartnershipDraft()
                                    selectedPartnerId = created.id
                                    uploadCategory = selectedCategories.firstOrNull() ?: primaryCategory
                                    uploadProductName = sampleProductName
                                    uploadBrand = sampleBrand
                                    uploadQuantity = sampleQuantity
                                    uploadSizesCsv = sampleSizesCsv
                                    uploadColors = sampleColors
                                    uploadSellingPrice = sampleSellingPrice
                                    uploadPromoPercent = samplePromoPercent
                                    uploadCommissionPercent = commissionPercent
                                    uploadImageUri = sampleProductImageUri
                                    uploadPartnerProductId = ""
                                    uploadExpiryMonths = "12"
                                    Toast.makeText(
                                        context,
                                        "MOU Signed & Submitted (${created.id})! Awaiting Shoppapp counter-signature in Admin Control Room.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                    selectedTab = 1
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = Color.Black),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("submit_partner_mou_button")
                        ) {
                            Icon(Icons.Default.Handshake, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sign MOU & Submit Partnership Application", fontWeight = FontWeight.Black, fontSize = 14.sp)
                        }

                        Spacer(modifier = Modifier.height(24.dp))
                    }
                } else if (selectedTab == 1) {
                    // =============================================================
                    // TAB 1: UPLOAD PRODUCTS & IMAGE TO ADMIN CONTROL ROOM STAGING
                    // (Gated strictly until Agreement is FINALIZED; NEVER pushes directly to Supabase Cloud)
                    // =============================================================
                    var uploadDescription by rememberSaveable { mutableStateOf("") }
                    var uploadBatchNumber by rememberSaveable { mutableStateOf("") }
                    var uploadBargainActive by rememberSaveable(activePartner?.id) { mutableStateOf(activePartner?.bargainAgreed == true) }
                    var uploadPromoActive by rememberSaveable(activePartner?.id) { mutableStateOf(activePartner?.promoAgreed == true) }
                    var uploadLoyaltyActive by rememberSaveable(activePartner?.id) { mutableStateOf(activePartner?.loyaltyAgreed == true) }
                    var uploadIdentifierLabelOverride by rememberSaveable(activePartner?.id) {
                        mutableStateOf(activePartner?.partnerIdentifierLabel.orEmpty())
                    }
                    var stagedPartnerBatch by remember { mutableStateOf<List<PartnerProductSubmission>>(emptyList()) }
                    var pickedImageUri by remember(uploadImageUri) {
                        mutableStateOf<Uri?>(uploadImageUri.takeIf { it.isNotBlank() }?.let { Uri.parse(it) })
                    }

                    val imagePickerLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.PickVisualMedia()
                    ) { uri ->
                        if (uri != null) {
                            pickedImageUri = uri
                            uploadImageUri = uri.toString()
                            Toast.makeText(context, "Product image selected for Admin Staging!", Toast.LENGTH_SHORT).show()
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Select Active Partner Profile
                        Text("Select Partner Organisation Folder", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black)
                        if (partners.isEmpty()) {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.FolderShared, contentDescription = null, tint = AccentGold, modifier = Modifier.size(36.dp))
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("No Partner Application Found", fontWeight = FontWeight.Bold)
                                    Text(
                                        "Complete & sign the Categorized Partnership MOU form first. Once Shoppapp counter-signs & finalizes it, product upload unlocks here.",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Button(onClick = { selectedTab = 0 }) {
                                        Text("Open Partnership & MOU Form", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                partners.forEach { p ->
                                    val isSelected = activePartner?.id == p.id
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            selectedPartnerId = p.id
                                            uploadCategory = p.primaryCategory
                                            uploadCommissionPercent = p.stipulatedCommissionPercent.toString()
                                        },
                                        label = {
                                            Text(
                                                text = "${p.businessName} (${if (p.status == PartnerAgreementStatus.FINALIZED) "FINALIZED" else "PENDING"})",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.5.sp
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = if (p.status == PartnerAgreementStatus.FINALIZED) SuccessGreen else AccentGold,
                                            selectedLabelColor = Color.Black
                                        )
                                    )
                                }
                            }

                            val partner = activePartner!!
                            val isTerminated = partner.status == PartnerAgreementStatus.TERMINATED
                            val isFinalized = partner.status == PartnerAgreementStatus.FINALIZED

                            // Agreement Status Gate Card
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = when {
                                        isTerminated -> Color(0xFFEF4444).copy(alpha = 0.14f)
                                        partner.isCatalogLocked -> Color(0xFF334155).copy(alpha = 0.25f)
                                        isFinalized -> SuccessGreen.copy(alpha = 0.12f)
                                        else -> AccentGold.copy(alpha = 0.14f)
                                    }
                                ),
                                border = BorderStroke(
                                    1.5.dp,
                                    when {
                                        isTerminated -> Color(0xFFEF4444)
                                        partner.isCatalogLocked -> AccentGold
                                        isFinalized -> SuccessGreen
                                        else -> AccentGold
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = when {
                                                isTerminated -> Icons.Default.DeleteForever
                                                isFinalized -> Icons.Default.Verified
                                                else -> Icons.Default.Lock
                                            },
                                            contentDescription = null,
                                            tint = when {
                                                isTerminated -> Color(0xFFEF4444)
                                                isFinalized -> SuccessGreen
                                                else -> AccentGold
                                            }
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = when {
                                                isTerminated -> "CONTRACT TERMINATED — PRODUCT IMAGES & RECORDS DELETED"
                                                partner.isCatalogLocked -> "CATALOG LOCKED BY ADMIN — DISPLAY ONLY UNTIL RENEWAL"
                                                isFinalized -> "MOU FINALIZED — ADMIN CONTROL ROOM UPLOAD ACTIVE"
                                                else -> "LOCKED: AWAITING SHOPPAPP COUNTER-SIGNATURE"
                                            },
                                            fontWeight = FontWeight.Black,
                                            fontSize = 12.sp,
                                            color = when {
                                                isTerminated -> Color(0xFFEF4444)
                                                partner.isCatalogLocked -> AccentGold
                                                isFinalized -> SuccessGreen
                                                else -> AccentGold
                                            }
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.CloudOff, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Important: Uploaded products & images go ONLY to Admin Control Room Staging (NOT Supabase Cloud) until Admin verifies and clicks Batch Upload.",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { PartnerDocumentExporter.sharePartnerMouPdf(context, partner, storeProfile, adminBargainConfig) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.height(34.dp)
                                        ) {
                                            Text("Share MOU PDF", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Text(
                                            text = "Stipulated Fee: ${partner.stipulatedCommissionPercent}% • 30d Fee: ${nairaFormat.format(partner.monthlyHostingPayment)}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.align(Alignment.CenterVertically)
                                        )
                                    }
                                }
                            }

                            if (isFinalized && !partner.isCatalogLocked && !isTerminated) {
                                // Product Upload Form -> Admin Staging Only
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        val resolvedBadgeIcon = partner.partnerIdentifierIcon.ifBlank { "🏷️" }
                                        val resolvedBadgeLabel = uploadIdentifierLabelOverride.trim().ifBlank {
                                            partner.partnerIdentifierLabel.ifBlank { "ID-${partner.id.takeLast(4)}" }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Upload Categorized Product to Admin Control Room",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Black,
                                                color = CyberCyan,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = AccentGold.copy(alpha = 0.16f),
                                                border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.55f))
                                            ) {
                                                Text(
                                                    text = "$resolvedBadgeIcon $resolvedBadgeLabel",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = AccentGold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }

                                        OutlinedTextField(
                                            value = uploadIdentifierLabelOverride,
                                            onValueChange = { uploadIdentifierLabelOverride = it },
                                            label = { Text("Category / Partner Batch Identifier Label") },
                                            placeholder = { Text(resolvedBadgeLabel) },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("partner_upload_identifier_input")
                                        )

                                        val mouCategories = partner.selectedCategories
                                            .ifEmpty { partner.primaryCategory.split(",").map { it.trim() }.filter { it.isNotBlank() } }
                                        Text(
                                            text = "MOU Approved Categories: ${mouCategories.joinToString(", ")}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            ProductCategory.entries.forEach { cat ->
                                                val sel = uploadCategory == cat.displayName
                                                val inMou = mouCategories.any { it.equals(cat.displayName, ignoreCase = true) }
                                                FilterChip(
                                                    selected = sel,
                                                    onClick = { uploadCategory = cat.displayName },
                                                    label = {
                                                        Text(
                                                            text = if (inMou) "${cat.displayName} ★" else cat.displayName,
                                                            fontSize = 11.sp,
                                                            fontWeight = if (sel || inMou) FontWeight.Bold else FontWeight.Normal
                                                        )
                                                    }
                                                )
                                            }
                                        }

                                        var uploadCatExpanded by remember { mutableStateOf(false) }
                                        ExposedDropdownMenuBox(
                                            expanded = uploadCatExpanded,
                                            onExpandedChange = { uploadCatExpanded = !uploadCatExpanded },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("partner_upload_category_dropdown")
                                        ) {
                                            OutlinedTextField(
                                                value = uploadCategory,
                                                onValueChange = {},
                                                readOnly = true,
                                                label = { Text("Select Hosting Product Category *") },
                                                trailingIcon = {
                                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = uploadCatExpanded)
                                                },
                                                singleLine = true,
                                                modifier = Modifier
                                                    .menuAnchor()
                                                    .fillMaxWidth()
                                            )
                                            ExposedDropdownMenu(
                                                expanded = uploadCatExpanded,
                                                onDismissRequest = { uploadCatExpanded = false }
                                            ) {
                                                ProductCategory.entries.forEach { cat ->
                                                    val inMou = mouCategories.any { it.equals(cat.displayName, ignoreCase = true) }
                                                    DropdownMenuItem(
                                                        text = {
                                                            Text(
                                                                text = if (inMou) "${cat.displayName} (MOU Approved ★)" else cat.displayName,
                                                                fontWeight = if (inMou) FontWeight.Bold else FontWeight.Normal
                                                            )
                                                        },
                                                        onClick = {
                                                            uploadCategory = cat.displayName
                                                            uploadCatExpanded = false
                                                        }
                                                    )
                                                }
                                            }
                                        }

                                        OutlinedTextField(
                                            value = uploadProductName,
                                            onValueChange = { uploadProductName = it },
                                            label = { Text("Product Name *") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth().testTag("partner_upload_name_input")
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = uploadBrand,
                                                onValueChange = { uploadBrand = it },
                                                label = { Text("Brand *") },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f).testTag("partner_upload_brand_input")
                                            )
                                            OutlinedTextField(
                                                value = uploadQuantity,
                                                onValueChange = { uploadQuantity = it.filter { c -> c.isDigit() } },
                                                label = { Text("Quantity *") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                singleLine = true,
                                                modifier = Modifier.weight(0.75f).testTag("partner_upload_qty_input")
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = uploadSellingPrice,
                                                onValueChange = { uploadSellingPrice = it.filter { c -> c.isDigit() || c == '.' } },
                                                label = { Text("Selling Price (₦) *") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                singleLine = true,
                                                modifier = Modifier.weight(1f).testTag("partner_upload_price_input")
                                            )
                                            SelectablePercentDropdownField(
                                                value = uploadPromoPercent,
                                                onValueChange = { uploadPromoPercent = it.filter { c -> c.isDigit() } },
                                                label = "Promo % (Opt)",
                                                presets = listOf("0", "5", "10", "15", "20", "25", "30", "40", "50"),
                                                modifier = Modifier.weight(0.85f),
                                                fieldTestTag = "partner_upload_promo_percent_input"
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            SelectablePercentDropdownField(
                                                value = uploadCommissionPercent,
                                                onValueChange = { uploadCommissionPercent = it.filter { c -> c.isDigit() || c == '.' } },
                                                label = "% Offer to ${storeProfile.storeName}",
                                                presets = listOf("5.0", "7.5", "10.0", "12.5", "15.0", "20.0", "25.0", "30.0"),
                                                modifier = Modifier.weight(1f),
                                                fieldTestTag = "partner_upload_commission_percent_input"
                                            )
                                            OutlinedTextField(
                                                value = uploadBatchNumber,
                                                onValueChange = { uploadBatchNumber = it },
                                                label = { Text("Batch Tag (Opt)") },
                                                placeholder = { Text("e.g. BATCH-01") },
                                                singleLine = true,
                                                modifier = Modifier.weight(0.9f)
                                            )
                                        }
                                        OutlinedTextField(
                                            value = uploadExpiryMonths,
                                            onValueChange = { uploadExpiryMonths = it.filter { c -> c.isDigit() }.take(2) },
                                            label = { Text("Expiry Months Remaining (1-60)") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth().testTag("partner_upload_expiry_months_input")
                                        )

                                        SizeSelectionBox(
                                            category = uploadCategory,
                                            availableSizesCsv = uploadSizesCsv,
                                            onSizesChanged = { uploadSizesCsv = it }
                                        )

                                        TickableColourPicker(
                                            selectedColors = uploadColors,
                                            onColorsChanged = { uploadColors = it }
                                        )

                                        OutlinedTextField(
                                            value = uploadPartnerProductId,
                                            onValueChange = { uploadPartnerProductId = it },
                                            label = { Text("Partner Product ID / SKU (Preserved Across Catalog)") },
                                            placeholder = { Text("e.g. SKU-NIKE-001 (Auto-generated if blank)") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("partner_upload_sku_input")
                                        )

                                        Text(
                                            text = "Product Offer Permissions (Gated by Signed MOU)",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Black,
                                            color = CyberCyan
                                        )
                                        Text(
                                            text = if (partner.bargainAgreed) {
                                                "Active Bargain Rule: $bargainBracketSummary • In-bracket proposals get instant approval; outside offers get ${nairaFormat.format(bargainMin)} kind offer."
                                            } else {
                                                "Bargain Rule is turned off in your signed MOU (Admin bracket: $bargainRangeLabel off)."
                                            },
                                            fontSize = 10.sp,
                                            lineHeight = 13.5.sp,
                                            color = if (partner.bargainAgreed) MaterialTheme.colorScheme.onSurfaceVariant else AccentGold
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            FilterChip(
                                                enabled = partner.bargainAgreed,
                                                selected = uploadBargainActive && partner.bargainAgreed,
                                                onClick = { uploadBargainActive = !uploadBargainActive },
                                                label = {
                                                    Text(
                                                        if (partner.bargainAgreed) "Bargain Active ($bargainRangeLabel)" else "Bargain (MOU Off)",
                                                        fontSize = 10.5.sp
                                                    )
                                                },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("partner_upload_bargain_toggle")
                                            )
                                            FilterChip(
                                                enabled = partner.promoAgreed,
                                                selected = uploadPromoActive && partner.promoAgreed,
                                                onClick = { uploadPromoActive = !uploadPromoActive },
                                                label = { Text(if (partner.promoAgreed) "Promo Active" else "Promo (MOU Off)", fontSize = 10.5.sp) },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("partner_upload_promo_toggle")
                                            )
                                            FilterChip(
                                                enabled = partner.loyaltyAgreed,
                                                selected = uploadLoyaltyActive && partner.loyaltyAgreed,
                                                onClick = { uploadLoyaltyActive = !uploadLoyaltyActive },
                                                label = { Text(if (partner.loyaltyAgreed) "Loyalty Active" else "Loyalty (MOU Off)", fontSize = 10.5.sp) },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("partner_upload_loyalty_toggle")
                                            )
                                        }

                                        Text(
                                            text = "Product Sourcing & Expected Arrival Date",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Black,
                                            color = CyberCyan
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            com.example.data.model.ProductSourcingOrigin.entries.forEach { origin ->
                                                FilterChip(
                                                    selected = uploadSourcingOrigin == origin,
                                                    onClick = { uploadSourcingOrigin = origin },
                                                    label = {
                                                        Text(origin.shortBadge, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("partner_upload_sourcing_${origin.name}")
                                                )
                                            }
                                        }

                                        OutlinedTextField(
                                            value = uploadDescription,
                                            onValueChange = { uploadDescription = it },
                                            label = { Text("Product Description & Highlights") },
                                            minLines = 2,
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        // Local Image Picker -> Held in Admin Staging ONLY
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, if (pickedImageUri != null) SuccessGreen else MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                if (pickedImageUri != null) {
                                                    AsyncImage(
                                                        model = pickedImageUri,
                                                        contentDescription = "Staged Partner Product Image",
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(170.dp)
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .clipToBounds()
                                                    )
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        imagePickerLauncher.launch(
                                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                        )
                                                    },
                                                    modifier = Modifier.fillMaxWidth().testTag("partner_pick_image_button")
                                                ) {
                                                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(if (pickedImageUri != null) "Change Product Image" else "Pick Product Image (Admin Staging Only)")
                                                }
                                            }
                                        }

                                        Button(
                                            onClick = {
                                                val price = uploadSellingPrice.toDoubleOrNull() ?: 0.0
                                                val qty = uploadQuantity.toIntOrNull() ?: 0
                                                val promo = uploadPromoPercent.toIntOrNull() ?: 0
                                                val comm = uploadCommissionPercent.toDoubleOrNull() ?: partner.stipulatedCommissionPercent
                                                val expiryMos = (uploadExpiryMonths.toIntOrNull() ?: 12).coerceIn(1, 60)
                                                viewModel.submitPartnerProductToAdminStaging(
                                                    partnerId = partner.id,
                                                    category = uploadCategory,
                                                    productName = uploadProductName,
                                                    brand = uploadBrand,
                                                    quantity = qty,
                                                    sizesCsv = uploadSizesCsv,
                                                    colors = uploadColors,
                                                    sellingPrice = price,
                                                    promoDiscountPercent = promo,
                                                    commissionPercent = comm,
                                                    pickedImageUriString = pickedImageUri?.toString() ?: "",
                                                    description = uploadDescription,
                                                    batchNumber = uploadBatchNumber,
                                                    partnerProductId = uploadPartnerProductId,
                                                    isBargainActive = uploadBargainActive && partner.bargainAgreed,
                                                    isPromoActive = uploadPromoActive && partner.promoAgreed,
                                                    isLoyaltyActive = uploadLoyaltyActive && partner.loyaltyAgreed,
                                                    expiryMonthsRemaining = expiryMos,
                                                    sourcingOrigin = uploadSourcingOrigin
                                                ) { ok, msg ->
                                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                                    if (ok) {
                                                        uploadProductName = ""
                                                        uploadSellingPrice = ""
                                                        uploadDescription = ""
                                                        uploadPartnerProductId = ""
                                                        uploadExpiryMonths = "12"
                                                        pickedImageUri = null
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp)
                                                .testTag("partner_stage_product_submit_button")
                                        ) {
                                            Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(20.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Send to Admin Control Room Staging", fontWeight = FontWeight.Black)
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                val price = uploadSellingPrice.toDoubleOrNull() ?: 0.0
                                                val qty = uploadQuantity.toIntOrNull() ?: 0
                                                val promo = uploadPromoPercent.toIntOrNull() ?: 0
                                                val comm = uploadCommissionPercent.toDoubleOrNull() ?: partner.stipulatedCommissionPercent
                                                val expiryMos = (uploadExpiryMonths.toIntOrNull() ?: 12).coerceIn(1, 60)
                                                if (uploadProductName.isBlank() || uploadBrand.isBlank() || price <= 0.0 || qty <= 0) {
                                                    Toast.makeText(context, "Enter Product Name, Brand, Qty > 0, and Price > 0 first.", Toast.LENGTH_SHORT).show()
                                                    return@OutlinedButton
                                                }
                                                val resolvedSku = uploadPartnerProductId.trim().ifBlank {
                                                    "PRT-${partner.id.takeLast(4)}-${java.util.UUID.randomUUID().toString().take(4).uppercase()}"
                                                }
                                                val draft = PartnerProductSubmission(
                                                    partnerId = partner.id,
                                                    partnerName = partner.businessName,
                                                    category = uploadCategory,
                                                    productName = uploadProductName.trim(),
                                                    brand = uploadBrand.trim(),
                                                    quantity = qty,
                                                    sizesCsv = uploadSizesCsv.trim().ifBlank { "Standard" },
                                                    colors = uploadColors.ifEmpty { listOf(ProductColor("Default", "#1E40AF")) },
                                                    sellingPrice = price,
                                                    promoDiscountPercent = if (uploadPromoActive && partner.promoAgreed) promo.coerceIn(0, 90) else 0,
                                                    commissionPercent = comm.coerceIn(0.5, 90.0),
                                                    imageUrl = pickedImageUri?.toString().orEmpty(),
                                                    description = uploadDescription.trim(),
                                                    batchNumber = uploadBatchNumber.trim().ifBlank { "BATCH-${uploadCategory.take(4).uppercase()}" },
                                                    partnerIdentifierLabel = resolvedBadgeLabel,
                                                    partnerIdentifierIcon = resolvedBadgeIcon,
                                                    partnerProductId = resolvedSku,
                                                    isBargainActive = uploadBargainActive && partner.bargainAgreed,
                                                    isPromoActive = uploadPromoActive && partner.promoAgreed,
                                                    isLoyaltyActive = uploadLoyaltyActive && partner.loyaltyAgreed,
                                                    expiryMonthsRemaining = expiryMos,
                                                    sourcingOrigin = uploadSourcingOrigin
                                                )
                                                stagedPartnerBatch = stagedPartnerBatch + draft
                                                uploadProductName = ""
                                                uploadSellingPrice = ""
                                                uploadDescription = ""
                                                pickedImageUri = null
                                                uploadImageUri = ""
                                                Toast.makeText(context, "Added '${draft.productName}' (${draft.category}) to batch queue (${stagedPartnerBatch.size}).", Toast.LENGTH_SHORT).show()
                                            },
                                            border = BorderStroke(1.2.dp, AccentGold),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("partner_add_more_batch_button")
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, tint = AccentGold, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Add More to Batch Queue (${stagedPartnerBatch.size})", fontWeight = FontWeight.Bold, color = AccentGold)
                                        }

                                        if (stagedPartnerBatch.isNotEmpty()) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = AccentGold.copy(alpha = 0.08f),
                                                border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.45f)),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("partner_staged_batch_queue_card")
                                            ) {
                                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Text(
                                                        text = "Queued Category Batch (${stagedPartnerBatch.size} Items Ready)",
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.Black,
                                                        color = AccentGold
                                                    )
                                                    stagedPartnerBatch.forEachIndexed { idx, item ->
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text(
                                                                    text = "#${idx + 1} ${item.productName} (${item.category})",
                                                                    fontSize = 11.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                                Text(
                                                                    text = "${nairaFormat.format(item.sellingPrice)} • Qty ${item.quantity} • ${item.partnerIdentifierIcon} ${item.partnerIdentifierLabel}",
                                                                    fontSize = 10.sp,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                )
                                                            }
                                                            IconButton(
                                                                onClick = { stagedPartnerBatch = stagedPartnerBatch.filterNot { it.id == item.id } }
                                                            ) {
                                                                Icon(Icons.Default.Delete, contentDescription = "Remove item", tint = Color(0xFFEF4444))
                                                            }
                                                        }
                                                    }
                                                    Button(
                                                        onClick = {
                                                            val toSubmit = stagedPartnerBatch
                                                            viewModel.submitPartnerProductsBatchToAdminStaging(partner.id, toSubmit) { ok, msg ->
                                                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                                                if (ok) stagedPartnerBatch = emptyList()
                                                            }
                                                        },
                                                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color(0xFF052E16)),
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(min = 48.dp)
                                                            .testTag("partner_submit_batch_button")
                                                    ) {
                                                        Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text("Send All Batch Items (${stagedPartnerBatch.size}) to Admin Staging", fontWeight = FontWeight.Black)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Partner's Submitted Batches & Status List
                            val mySubs = submissions.filter { it.partnerId == partner.id }
                            Text(
                                text = "Uploaded Batches in ${partner.businessName} (${mySubs.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black
                            )
                            if (mySubs.isEmpty()) {
                                Text(
                                    text = "No products staged yet for this partner.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                mySubs.forEach { sub ->
                                    val statusColor = when (sub.status) {
                                        PartnerSubmissionStatus.PENDING_ADMIN_VERIFICATION -> AccentGold
                                        PartnerSubmissionStatus.VERIFIED_READY_FOR_CLOUD -> CyberCyan
                                        PartnerSubmissionStatus.UPLOADED_TO_SUPABASE -> SuccessGreen
                                        PartnerSubmissionStatus.REJECTED -> Color(0xFFEF4444)
                                    }
                                    Card(
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AsyncImage(
                                                model = ProductImageHelper.buildImageRequest(context, sub.imageUrl, sub.category, sub.productName),
                                                contentDescription = sub.productName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(56.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clipToBounds()
                                                    .background(Color.Black.copy(alpha = 0.1f))
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(sub.productName, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    "${sub.category} • ${sub.brand} • Qty: ${sub.quantity} • ${nairaFormat.format(sub.sellingPrice)}",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    "Shoppapp Fee: ${sub.commissionPercent}% • Batch: ${sub.batchNumber} • ${sub.partnerIdentifierIcon.ifBlank { "🏷️" }} ${sub.partnerIdentifierLabel.ifBlank { partner.partnerIdentifierLabel }}",
                                                    fontSize = 10.5.sp,
                                                    color = CyberCyan,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = statusColor.copy(alpha = 0.16f)
                                                ) {
                                                    Text(
                                                        text = sub.status.label,
                                                        color = statusColor,
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.Black,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))
                    }
                } else {
                    // =============================================================
                    // TAB 2: PARTNER PORTAL LOGIN & OFFLINE-SALE ADD-TO-CART STOCK REMOVAL
                    // =============================================================
                    var loginIdentifier by rememberSaveable { mutableStateOf("") }
                    var offlineSaleNote by rememberSaveable { mutableStateOf("") }
                    val offlineCart = remember { mutableStateMapOf<String, Int>() }
                    val loggedPartner = remember(partners, loggedInPartnerId) {
                        partners.find { it.id == loggedInPartnerId }
                    }
                    val dateTimeFmt = remember { SimpleDateFormat("dd MMM yyyy • hh:mm a", Locale.getDefault()) }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                            border = BorderStroke(1.2.dp, CyberCyan.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.LockOpen, contentDescription = null, tint = AccentGold, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Partner Login — Offline Sale Stock Removal",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Black,
                                        color = AccentGold
                                    )
                                }
                                Text(
                                    text = "MOU Rule: Whenever a hosted product is sold offline, Partner must log in and Add-to-Cart the sold item(s) to remove the exact sold quantity from online stock. Unreported offline sales accrue the MOU hosting unit cost %.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (loggedPartner == null) {
                                    OutlinedTextField(
                                        value = loginIdentifier,
                                        onValueChange = { loginIdentifier = it },
                                        label = { Text("Enter Partner ID, Business Name, or Owner Phone") },
                                        placeholder = { Text("e.g. PTR-... or 080...") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("partner_offline_login_input")
                                    )
                                    if (partners.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            partners.forEach { p ->
                                                AssistChip(
                                                    onClick = { loginIdentifier = p.id },
                                                    label = { Text("${p.businessName} (${p.id})", fontSize = 10.5.sp) }
                                                )
                                            }
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            val found = viewModel.authenticatePartnerPortal(loginIdentifier)
                                            if (found == null) {
                                                Toast.makeText(context, "Partner not found. Check Partner ID, Business Name, or Phone.", Toast.LENGTH_SHORT).show()
                                            } else {
                                                loggedInPartnerId = found.id
                                                selectedPartnerId = found.id
                                                offlineCart.clear()
                                                Toast.makeText(context, "Logged in as ${found.businessName}", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("partner_offline_login_button")
                                    ) {
                                        Text("Log In to Partner Inventory", fontWeight = FontWeight.Black)
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = SuccessGreen.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, SuccessGreen),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Signed In: ${loggedPartner.businessName}", fontWeight = FontWeight.Black, fontSize = 13.sp, color = SuccessGreen)
                                                Text(
                                                    "${loggedPartner.id} • Fee: ${loggedPartner.stipulatedCommissionPercent}% • Penalty Accrued: ${nairaFormat.format(loggedPartner.totalAccruedOfflinePenalty)}",
                                                    fontSize = 10.5.sp,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    loggedInPartnerId = ""
                                                    offlineCart.clear()
                                                },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.height(34.dp)
                                            ) {
                                                Text("Log Out", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (loggedPartner != null) {
                            val partnerProducts = remember(allProducts, loggedPartner.id) {
                                allProducts.filter { it.partnerId == loggedPartner.id }
                            }
                            val partnerPaystackState by viewModel.paystackCheckoutState.collectAsState()

                            // Paystack Split & Monthly Hosting Fee Direct Payment Card
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.5.dp, PaystackTeal.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("partner_paystack_hosting_card")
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
                                            Text("PAYSTACK SPLIT & HOSTING FEE", fontWeight = FontWeight.Black, fontSize = 12.sp, color = PaystackTeal)
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (loggedPartner.paystackSubaccountCode.startsWith("ACCT_")) SuccessGreen.copy(alpha = 0.16f) else AccentGold.copy(alpha = 0.18f)
                                        ) {
                                            Text(
                                                text = if (loggedPartner.paystackSubaccountCode.startsWith("ACCT_")) loggedPartner.paystackSubaccountCode else "PENDING ACCT_",
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Black,
                                                color = if (loggedPartner.paystackSubaccountCode.startsWith("ACCT_")) SuccessGreen else AccentGold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    val netPct = (100.0 - loggedPartner.stipulatedCommissionPercent).coerceIn(0.0, 100.0)
                                    Text(
                                        text = "Product Split: ${String.format(Locale.US, "%.1f", loggedPartner.stipulatedCommissionPercent)}% Shoppapp / ${String.format(Locale.US, "%.1f", netPct)}% ${loggedPartner.businessName} • Monthly Hosting: ${nairaFormat.format(loggedPartner.monthlyHostingPayment)}" +
                                            (if (loggedPartner.pendingHostingFeeBalance > 0.0) " (Due: ${nairaFormat.format(loggedPartner.pendingHostingFeeBalance)})" else ""),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    val dueHostingToPay = loggedPartner.pendingHostingFeeBalance.takeIf { it > 0.0 } ?: loggedPartner.monthlyHostingPayment
                                    Button(
                                        enabled = !partnerPaystackState.isLoading && dueHostingToPay >= 100.0,
                                        onClick = {
                                            viewModel.startPaystackHostingFeeCheckout(
                                                partnerId = loggedPartner.id,
                                                amountOverrideNaira = dueHostingToPay,
                                                onReadyToOpenUrl = { url, ref ->
                                                    Toast.makeText(context, "Opening Paystack Hosting Checkout ($ref)...", Toast.LENGTH_LONG).show()
                                                    activePartnerPaystackPortal = url to ref
                                                },
                                                onFailure = { err ->
                                                    Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                                                }
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = PaystackTeal, contentColor = PaystackNavy),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("partner_pay_hosting_paystack_button")
                                    ) {
                                        Text(
                                            text = "Pay Hosting Fee via Paystack (${nairaFormat.format(dueHostingToPay)} → 100% Shoppapp)",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                    if (partnerPaystackState.purpose == "PARTNER_HOSTING_FEE" && partnerPaystackState.partnerId == loggedPartner.id && partnerPaystackState.reference.isNotBlank()) {
                                        OutlinedButton(
                                            enabled = !partnerPaystackState.isLoading,
                                            onClick = {
                                                viewModel.verifyPaystackPayment(partnerPaystackState.reference) { _, msg ->
                                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                                }
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("partner_verify_hosting_paystack_button")
                                        ) {
                                            Text("Verify Hosting Payment (${partnerPaystackState.reference})", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }

                            if (loggedPartner.status == PartnerAgreementStatus.TERMINATED) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFEF4444).copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, Color(0xFFEF4444)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFEF4444))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            "Contract Terminated: All hosted product listings and images have been removed.",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFEF4444)
                                        )
                                    }
                                }
                            } else if (loggedPartner.isCatalogLocked) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFEF4444).copy(alpha = 0.14f),
                                    border = BorderStroke(1.2.dp, Color(0xFFEF4444)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("partner_portal_catalog_locked_banner")
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = loggedPartner.catalogLockReason.ifBlank { "CATALOG LOCKED — HOSTING FEE UNPAID" },
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color(0xFFEF4444)
                                        )
                                        Text(
                                            text = "Sec 5.1–5.3: Maintain ₦100,000 residual balance + monthly hosting fee to unlock catalog.",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }

                            var restockTargetProduct by remember { mutableStateOf<com.example.data.model.Product?>(null) }
                            var restockQtyInput by remember { mutableStateOf("20") }
                            var restockExpiryInput by remember { mutableStateOf("12") }
                            var restockNoteInput by remember { mutableStateOf("") }

                            // Offline Sale Cart Checkout Card
                            if (offlineCart.isNotEmpty()) {
                                val cartTotalUnits = offlineCart.values.sum()
                                val cartTotalRetail = offlineCart.entries.sumOf { (pid, qty) ->
                                    val p = partnerProducts.find { it.id == pid }
                                    (p?.basePrice ?: 0.0) * qty
                                }
                                val cartCommissionSplit = offlineCart.entries.sumOf { (pid, qty) ->
                                    val p = partnerProducts.find { it.id == pid }
                                    val unitPrice = p?.basePrice ?: 0.0
                                    val pct = (p?.partnerCommissionPercent?.takeIf { it > 0.0 }
                                        ?: loggedPartner.stipulatedCommissionPercent).coerceIn(0.5, 90.0)
                                    (unitPrice * qty) * (pct / 100.0)
                                }
                                val cartPartnerNetSplit = (cartTotalRetail - cartCommissionSplit).coerceAtLeast(0.0)
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = AccentGold.copy(alpha = 0.12f)),
                                    border = BorderStroke(1.5.dp, AccentGold),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("partner_offline_cart_card")
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "OFFLINE SALE REMOVAL CART ($cartTotalUnits units • ${nairaFormat.format(cartTotalRetail)})",
                                            fontWeight = FontWeight.Black,
                                            fontSize = 12.sp,
                                            color = AccentGold
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = CyberCyan.copy(alpha = 0.10f),
                                            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.45f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "Automated Per-Product MOU % Split Applies: ${storeProfile.storeName} Share ${nairaFormat.format(cartCommissionSplit)} • Partner Net ${nairaFormat.format(cartPartnerNetSplit)}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = CyberCyan,
                                                modifier = Modifier.padding(8.dp)
                                            )
                                        }
                                        offlineCart.entries.toList().forEach { (pid, qty) ->
                                            val prod = partnerProducts.find { it.id == pid }
                                            if (prod != null) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(prod.title, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        Text("Online Stock: ${prod.stockQuantity} → After: ${(prod.stockQuantity - qty).coerceAtLeast(0)}", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        IconButton(
                                                            onClick = {
                                                                if (qty <= 1) offlineCart.remove(pid) else offlineCart[pid] = qty - 1
                                                            },
                                                            modifier = Modifier.minimumInteractiveComponentSize()
                                                        ) {
                                                            Icon(Icons.Default.Remove, contentDescription = "Decrease offline qty", modifier = Modifier.size(16.dp))
                                                        }
                                                        Text("$qty", fontWeight = FontWeight.Black, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 4.dp))
                                                        IconButton(
                                                            onClick = {
                                                                if (qty < prod.stockQuantity) offlineCart[pid] = qty + 1
                                                            },
                                                            modifier = Modifier.minimumInteractiveComponentSize()
                                                        ) {
                                                            Icon(Icons.Default.Add, contentDescription = "Increase offline qty", modifier = Modifier.size(16.dp))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        OutlinedTextField(
                                            value = offlineSaleNote,
                                            onValueChange = { offlineSaleNote = it },
                                            label = { Text("Offline Sale Reference / Receipt Note (Optional)") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("partner_offline_note_input")
                                        )
                                        Button(
                                            onClick = {
                                                viewModel.processPartnerOfflineSaleCart(
                                                    partnerId = loggedPartner.id,
                                                    quantitiesByProductId = offlineCart.toMap(),
                                                    note = offlineSaleNote
                                                ) { ok, msg ->
                                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                                    if (ok) {
                                                        offlineCart.clear()
                                                        offlineSaleNote = ""
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color.Black),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("partner_offline_confirm_button")
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Confirm Offline Sale & Remove Qty (MOU Split)", fontWeight = FontWeight.Black, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }

                            // Hosted Product Restocking Rules Card
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                                border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("partner_restocking_rules_card")
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "HOSTED PRODUCT RESTOCKING RULES",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = CyberCyan
                                    )
                                    Text(
                                        text = "• LOW STOCK (1–5 units) / OUT OF STOCK (0 units) / EXPIRED or SHORT-DATED (< 5 mos): Partner can click 'Update My Product Quantity' for the same brand (staged for Admin review) or 'Upload a New Brand of Same Product' to submit an alternative brand.",
                                        fontSize = 10.5.sp,
                                        lineHeight = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (loggedPartner.bargainAgreed) {
                                            "• PRICE BARGAIN RULE (MOU AGREED): Deductible bracket $bargainBracketSummary — instant approval inside bracket, ${nairaFormat.format(bargainMin)} kind offer outside bracket."
                                        } else {
                                            "• PRICE BARGAIN RULE (MOU OFF): Admin bracket $bargainRangeLabel is currently disabled for your hosted SKUs."
                                        },
                                        fontSize = 10.5.sp,
                                        lineHeight = 14.sp,
                                        color = if (loggedPartner.bargainAgreed) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            Text(
                                text = "Hosted Online SKUs for ${loggedPartner.businessName} (${partnerProducts.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black
                            )
                            if (partnerProducts.isEmpty()) {
                                Text(
                                    text = "No live products hosted online for this partner yet.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                partnerProducts.forEach { prod ->
                                    val inOfflineCart = offlineCart[prod.id] ?: 0
                                    val isOutOfStock = prod.stockQuantity <= 0
                                    val isLowStock = prod.stockQuantity in 1..5
                                    val isExpired = prod.expiryMonthsRemaining <= 0
                                    val isShortDated = prod.expiryMonthsRemaining in 1..4
                                    val needsRestock = isOutOfStock || isLowStock || isExpired || isShortDated
                                    Card(
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(
                                            1.dp,
                                            when {
                                                inOfflineCart > 0 -> AccentGold
                                                isOutOfStock || isExpired -> Color(0xFFDC2626)
                                                isLowStock || isShortDated -> AccentGold
                                                else -> MaterialTheme.colorScheme.outlineVariant
                                            }
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                AsyncImage(
                                                    model = ProductImageHelper.buildImageRequest(context, prod.imageUrl, prod.category, prod.title),
                                                    contentDescription = prod.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(56.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .clipToBounds()
                                                        .background(Color.Black.copy(alpha = 0.08f))
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(prod.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(
                                                        "Brand: ${prod.brand.ifBlank { loggedPartner.businessName }} • SKU: ${prod.partnerProductId.ifBlank { prod.sku }}",
                                                        fontSize = 10.5.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        "Stock: ${prod.stockQuantity} • Expiry: ${prod.expiryMonthsRemaining} mo • ${nairaFormat.format(prod.basePrice)}",
                                                        fontSize = 11.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        "MOU Fee: ${prod.partnerCommissionPercent}%" + if (prod.isCatalogLocked || loggedPartner.isCatalogLocked) " • Display Only" else "",
                                                        fontSize = 10.5.sp,
                                                        color = if (prod.isCatalogLocked || loggedPartner.isCatalogLocked) AccentGold else CyberCyan,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                                Button(
                                                    enabled = prod.stockQuantity > inOfflineCart,
                                                    onClick = {
                                                        offlineCart[prod.id] = (inOfflineCart + 1).coerceAtMost(prod.stockQuantity)
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.Black),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("partner_offline_add_${prod.id}")
                                                ) {
                                                    Icon(Icons.Default.ShoppingCart, contentDescription = "Add offline sold item", modifier = Modifier.size(14.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = if (inOfflineCart > 0) "+1 ($inOfflineCart)" else "Offline +1",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Black
                                                    )
                                                }
                                            }
                                            Button(
                                                enabled = prod.stockQuantity > 0,
                                                onClick = {
                                                    viewModel.markOfflineSaleAsSold(
                                                        partnerId = loggedPartner.id,
                                                        productId = prod.id,
                                                        quantitySold = 1
                                                    ) { _, msg ->
                                                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = Color.Black),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .testTag("partner_mark_offline_sold_${prod.id}")
                                            ) {
                                                Text(
                                                    text = "Mark Offline Sale as Sold (-1 Stock • MOU Compliance)",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Black
                                                )
                                            }
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.horizontalScroll(rememberScrollState())
                                            ) {
                                                if (isOutOfStock) {
                                                    Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFDC2626).copy(alpha = 0.16f)) {
                                                        Text("OUT OF STOCK", color = Color(0xFFDC2626), fontSize = 9.5.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp))
                                                    }
                                                } else if (isLowStock) {
                                                    Surface(shape = RoundedCornerShape(6.dp), color = AccentGold.copy(alpha = 0.2f)) {
                                                        Text("LOW STOCK (${prod.stockQuantity} left)", color = AccentGold, fontSize = 9.5.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp))
                                                    }
                                                }
                                                if (isExpired) {
                                                    Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFDC2626).copy(alpha = 0.16f)) {
                                                        Text("EXPIRED", color = Color(0xFFDC2626), fontSize = 9.5.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp))
                                                    }
                                                } else if (isShortDated) {
                                                    Surface(shape = RoundedCornerShape(6.dp), color = AccentGold.copy(alpha = 0.2f)) {
                                                        Text("SHORT-DATED (${prod.expiryMonthsRemaining} mo)", color = AccentGold, fontSize = 9.5.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp))
                                                    }
                                                }
                                            }
                                            if (needsRestock) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Button(
                                                        onClick = {
                                                            restockTargetProduct = prod
                                                            restockQtyInput = "20"
                                                            restockExpiryInput = "12"
                                                            restockNoteInput = ""
                                                        },
                                                        colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = Color.Black),
                                                        shape = RoundedCornerShape(10.dp),
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .heightIn(min = 48.dp)
                                                            .testTag("partner_restock_same_brand_${prod.id}")
                                                    ) {
                                                        Text("Update My Product Quantity", fontSize = 10.5.sp, fontWeight = FontWeight.Black, maxLines = 2)
                                                    }
                                                    OutlinedButton(
                                                        onClick = {
                                                            selectedPartnerId = loggedPartner.id
                                                            uploadCategory = prod.category
                                                            uploadProductName = prod.title
                                                            uploadBrand = ""
                                                            uploadQuantity = "20"
                                                            uploadSizesCsv = prod.availableSizes.joinToString(", ")
                                                            uploadColors = prod.availableColors
                                                            uploadSellingPrice = prod.basePrice.toInt().toString()
                                                            uploadCommissionPercent = (prod.partnerCommissionPercent.takeIf { it > 0.0 } ?: loggedPartner.stipulatedCommissionPercent).toString()
                                                            uploadPartnerProductId = ""
                                                            uploadExpiryMonths = "12"
                                                            uploadImageUri = ""
                                                            selectedTab = 1
                                                            Toast.makeText(context, "Enter your new brand for '${prod.title}' and upload to Admin Staging.", Toast.LENGTH_LONG).show()
                                                        },
                                                        border = BorderStroke(1.2.dp, CyberCyan),
                                                        shape = RoundedCornerShape(10.dp),
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .heightIn(min = 48.dp)
                                                            .testTag("partner_upload_new_brand_${prod.id}")
                                                    ) {
                                                        Text("Upload a New Brand of Same Product", fontSize = 10.5.sp, fontWeight = FontWeight.Black, color = CyberCyan, maxLines = 2)
                                                    }
                                                }
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                listOf(
                                                    Triple("BARGAIN", "Bargain", loggedPartner.bargainAgreed to prod.isBargainActive),
                                                    Triple("PROMO", "Promo", loggedPartner.promoAgreed to prod.isPromoActive),
                                                    Triple("LOYALTY", "Loyalty", loggedPartner.loyaltyAgreed to prod.isLoyaltyActive)
                                                ).forEach { (key, label, flags) ->
                                                    val (agreedInMou, currentlyActive) = flags
                                                    FilterChip(
                                                        enabled = agreedInMou,
                                                        selected = currentlyActive && agreedInMou,
                                                        onClick = {
                                                            viewModel.togglePartnerProductOfferFlag(
                                                                partnerId = loggedPartner.id,
                                                                productId = prod.id,
                                                                offerType = key,
                                                                enabled = !currentlyActive
                                                            ) { _, msg ->
                                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                            }
                                                        },
                                                        label = {
                                                            Text(
                                                                text = if (agreedInMou) {
                                                                    if (key == "BARGAIN" && currentlyActive) {
                                                                        "$label: Active ($bargainRangeLabel)"
                                                                    } else {
                                                                        "$label: ${if (currentlyActive) "Active" else "Off"}"
                                                                    }
                                                                } else {
                                                                    "$label (MOU Off)"
                                                                },
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        },
                                                        modifier = Modifier
                                                            .heightIn(min = 48.dp)
                                                            .testTag("partner_sku_offer_${key.lowercase()}_${prod.id}")
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            restockTargetProduct?.let { rProd ->
                                AlertDialog(
                                    onDismissRequest = { restockTargetProduct = null },
                                    title = {
                                        Text(
                                            text = "Restock ${rProd.title} (${rProd.brand.ifBlank { loggedPartner.businessName }})",
                                            fontWeight = FontWeight.Black,
                                            fontSize = 15.sp
                                        )
                                    },
                                    text = {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Text(
                                                text = "Submit updated quantity & fresh expiry for this same brand directly to Admin Staging.",
                                                fontSize = 11.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            OutlinedTextField(
                                                value = restockQtyInput,
                                                onValueChange = { restockQtyInput = it.filter { c -> c.isDigit() } },
                                                label = { Text("Updated Stock Quantity *") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth().testTag("partner_restock_qty_input")
                                            )
                                            OutlinedTextField(
                                                value = restockExpiryInput,
                                                onValueChange = { restockExpiryInput = it.filter { c -> c.isDigit() }.take(2) },
                                                label = { Text("Expiry Months Remaining (1-60)") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth().testTag("partner_restock_expiry_input")
                                            )
                                            OutlinedTextField(
                                                value = restockNoteInput,
                                                onValueChange = { restockNoteInput = it },
                                                label = { Text("Batch / Restock Note (Optional)") },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    },
                                    confirmButton = {
                                        Button(
                                            onClick = {
                                                val qty = restockQtyInput.toIntOrNull() ?: 0
                                                val exp = (restockExpiryInput.toIntOrNull() ?: 12).coerceIn(1, 60)
                                                viewModel.submitPartnerProductQuantityRestock(
                                                    partnerId = loggedPartner.id,
                                                    productId = rProd.id,
                                                    updatedQuantity = qty,
                                                    updatedExpiryMonths = exp,
                                                    restockNote = restockNoteInput
                                                ) { ok, msg ->
                                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                                    if (ok) {
                                                        restockTargetProduct = null
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = Color.Black),
                                            modifier = Modifier.heightIn(min = 48.dp).testTag("partner_restock_confirm_button")
                                        ) {
                                            Text("Send Quantity Update", fontWeight = FontWeight.Black)
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(
                                            onClick = { restockTargetProduct = null },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Cancel")
                                        }
                                    }
                                )
                            }

                            val offlineLogs = remember(transactions, loggedPartner.id) {
                                transactions.filter {
                                    it.partnerId == loggedPartner.id &&
                                        (it.type == PartnerTransactionType.PARTNER_OFFLINE_SALE_REMOVAL ||
                                            it.type == PartnerTransactionType.UNREPORTED_OFFLINE_SALE_PENALTY)
                                }
                            }
                            if (offlineLogs.isNotEmpty()) {
                                Text(
                                    text = "Offline Sale & Compliance Log (${offlineLogs.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Black
                                )
                                offlineLogs.take(15).forEach { log ->
                                    val isPenalty = log.type == PartnerTransactionType.UNREPORTED_OFFLINE_SALE_PENALTY
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isPenalty) Color(0xFFEF4444).copy(alpha = 0.1f) else SuccessGreen.copy(alpha = 0.1f),
                                        border = BorderStroke(1.dp, if (isPenalty) Color(0xFFEF4444).copy(alpha = 0.4f) else SuccessGreen.copy(alpha = 0.4f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(log.type.label, fontSize = 11.sp, fontWeight = FontWeight.Black, color = if (isPenalty) Color(0xFFEF4444) else SuccessGreen)
                                                Text(dateTimeFmt.format(Date(log.timestamp)), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Text("${log.productName} • Qty: ${log.quantity}", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                            if (isPenalty) {
                                                Text(
                                                    "Accrued Hosting Unit % Fee Collected: ${nairaFormat.format(log.commissionProfitAmount)}",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFEF4444)
                                                )
                                            }
                                            if (log.note.isNotBlank()) {
                                                Text(log.note, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }
    }

    activePartnerPaystackPortal?.let { (authUrl, ref) ->
        PaystackPortalWebViewDialog(
            authUrl = authUrl,
            reference = ref,
            onDismissReturnToCheckout = { activePartnerPaystackPortal = null },
            onCallbackDetectedAndVerify = { detectedRef ->
                activePartnerPaystackPortal = null
                viewModel.verifyPaystackPayment(detectedRef.ifBlank { ref }) { _, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
            },
            onOpenInBrowserFallback = { fallbackUrl ->
                activePartnerPaystackPortal = null
                com.example.util.WebPortalExporter.openExternalUrl(context, fallbackUrl)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectablePercentDropdownField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    presets: List<String>,
    modifier: Modifier = Modifier,
    supportingText: (@Composable () -> Unit)? = null,
    fieldTestTag: String = ""
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            supportingText = supportingText,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth()
                .then(if (fieldTestTag.isNotBlank()) Modifier.testTag(fieldTestTag) else Modifier)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            presets.forEach { pct ->
                DropdownMenuItem(
                    text = { Text("$pct%", fontWeight = FontWeight.SemiBold) },
                    onClick = {
                        onValueChange(pct)
                        expanded = false
                    }
                )
            }
        }
    }
}
