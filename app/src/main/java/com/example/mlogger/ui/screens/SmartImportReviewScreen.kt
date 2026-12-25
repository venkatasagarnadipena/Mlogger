package com.example.mlogger.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.mlogger.data.AppDataRepository
import com.example.mlogger.data.CurrencyFormatter
import com.example.mlogger.data.ExpenseCategory
import com.example.mlogger.data.ExtractedTransaction
import com.example.mlogger.data.ExtractionSource
import com.example.mlogger.data.TransactionType
import com.example.mlogger.services.DocumentExtractionService
import com.example.mlogger.services.FinancialTextParser
import com.example.mlogger.ui.components.CardContainer
import com.example.mlogger.ui.components.CategoryDot
import com.example.mlogger.ui.components.DatePickerInputField
import com.example.mlogger.ui.components.PrimaryActionButton
import com.example.mlogger.ui.components.SecondaryActionButton
import com.example.mlogger.ui.components.StyledInputField
import androidx.compose.ui.draw.shadow
import com.example.mlogger.ui.theme.AccentCyan
import com.example.mlogger.ui.theme.AccentGreen
import com.example.mlogger.ui.theme.AccentOrange
import com.example.mlogger.ui.theme.AccentPink
import com.example.mlogger.ui.theme.AccentPurple
import com.example.mlogger.ui.theme.CardBackground
import com.example.mlogger.ui.theme.CardBackgroundElevated
import com.example.mlogger.ui.theme.CardBackgroundHighlight
import com.example.mlogger.ui.theme.CardBorder
import com.example.mlogger.ui.theme.ChipBackground
import com.example.mlogger.ui.theme.ChipSelectedBackground
import com.example.mlogger.ui.theme.DarkBackground
import com.example.mlogger.ui.theme.DeepBlack
import com.example.mlogger.ui.theme.DeleteRed
import com.example.mlogger.ui.theme.MLoggerTheme
import com.example.mlogger.ui.theme.PopupCardSelectedBackground
import com.example.mlogger.ui.theme.PopupCardSelectedBorder
import com.example.mlogger.ui.theme.TextDisabled
import com.example.mlogger.ui.theme.TextMuted
import com.example.mlogger.ui.theme.TextSecondary
import com.example.mlogger.ui.theme.TextWhite
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun SmartImportReviewScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var isProcessing by remember { mutableStateOf(false) }
    var processingMessage by remember { mutableStateOf("") }
    var selectedFilterSource by remember { mutableStateOf<ExtractionSource?>(null) }
    var showSmsDateFilterDialog by remember { mutableStateOf(false) }
    var showSmsRestrictionDialog by remember { mutableStateOf(false) }
    var showPasteTextDialog by remember { mutableStateOf(false) }
    var showScannedTextReviewDialog by remember { mutableStateOf(false) }
    var showXiaomiSetupDialog by remember { mutableStateOf(false) }
    var scannedTextToReview by remember { mutableStateOf("") }
    var editingTransaction by remember { mutableStateOf<ExtractedTransaction?>(null) }
    val isXiaomiDevice = remember { isXiaomiFamilyDevice() }

    var isNotificationAccessGranted by remember {
        mutableStateOf(
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
        )
    }

    DisposableEffect(Unit) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                isNotificationAccessGranted = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
            }
        }
        val lifecycle = (context as? androidx.lifecycle.LifecycleOwner)?.lifecycle
        lifecycle?.addObserver(observer)
        onDispose {
            lifecycle?.removeObserver(observer)
        }
    }

    // Reactive selection state to ensure immediate UI updates without needing navigation reload
    val selectedItemIds = remember { mutableStateListOf<String>() }

    // Launcher for PDF Statement Import (OpenDocument contract for reliable SAF file reading)
    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                isProcessing = true
                processingMessage = "Decoding & extracting transactions from PDF statement..."
                val result = DocumentExtractionService.extractFromPdfDetailed(context, uri)
                isProcessing = false
                if (result.transactions.isNotEmpty()) {
                    AppDataRepository.addPendingExtractedTransactions(result.transactions)
                    Toast.makeText(context, "Extracted ${result.transactions.size} transactions from PDF! (Total pending: ${AppDataRepository.pendingExtractedTransactions.size})", Toast.LENGTH_SHORT).show()
                } else if (result.errorMessage != null) {
                    Toast.makeText(context, result.errorMessage, Toast.LENGTH_LONG).show()
                } else if (result.rawText.isNotBlank()) {
                    scannedTextToReview = result.rawText
                    showScannedTextReviewDialog = true
                } else {
                    Toast.makeText(context, "No financial transactions found in this document.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // Launcher for Screenshot / Receipt Image OCR
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                isProcessing = true
                processingMessage = "Performing on-device OCR on screenshot/receipt..."
                val result = DocumentExtractionService.extractFromImageDetailed(context, uri)
                isProcessing = false
                if (result.transactions.isNotEmpty()) {
                    AppDataRepository.addPendingExtractedTransactions(result.transactions)
                    Toast.makeText(context, "Captured ${result.transactions.size} transaction(s) from receipt! (Total pending: ${AppDataRepository.pendingExtractedTransactions.size})", Toast.LENGTH_SHORT).show()
                } else if (result.errorMessage != null) {
                    Toast.makeText(context, result.errorMessage, Toast.LENGTH_LONG).show()
                } else if (result.rawText.isNotBlank()) {
                    scannedTextToReview = result.rawText
                    showScannedTextReviewDialog = true
                } else {
                    Toast.makeText(context, "No text detected in this image. Please ensure the screenshot is clear.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // Permission launcher for SMS Inbox Scan
    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            showSmsDateFilterDialog = true
        } else {
            showSmsRestrictionDialog = true
        }
    }

    // Notification Permission for Android 13+
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {}

    val pendingList = AppDataRepository.pendingExtractedTransactions

    // Synchronize reactive selection state whenever pendingList changes
    LaunchedEffect(pendingList.size) {
        val validIds = pendingList.map { it.id }.toSet()
        selectedItemIds.removeAll { !validIds.contains(it) }
        for (item in pendingList) {
            if (!item.isDuplicate && !selectedItemIds.contains(item.id)) {
                selectedItemIds.add(item.id)
            }
        }
    }

    // Filter transactions by Source (SMS, PDF, Receipt, or All)
    val filteredList = remember(pendingList.toList(), selectedFilterSource) {
        pendingList.filter { item ->
            selectedFilterSource == null || item.source == selectedFilterSource
        }
    }

    val selectedCount = filteredList.count { selectedItemIds.contains(it.id) }
    val totalAmount = filteredList.filter { selectedItemIds.contains(it.id) }.sumOf { it.amount }
    val allFilteredSelected = filteredList.isNotEmpty() && filteredList.all { selectedItemIds.contains(it.id) }
    val currency = AppDataRepository.currencySymbol

    val toggleSelectAll = {
        if (allFilteredSelected) {
            val idsToRemove = filteredList.map { it.id }.toSet()
            selectedItemIds.removeAll(idsToRemove)
        } else {
            filteredList.forEach {
                if (!selectedItemIds.contains(it.id)) {
                    selectedItemIds.add(it.id)
                }
            }
        }
    }

    val toggleItemSelection = { id: String ->
        if (selectedItemIds.contains(id)) {
            selectedItemIds.remove(id)
        } else {
            selectedItemIds.add(id)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { /* Consume pointer events to prevent touch pass-through */ }
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxWidth()
        ) {
            // Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(CardBackground)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = TextWhite,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = "Smart Financial Import",
                        color = TextWhite,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "SMS • PDF Statements • Receipts • UPI Shares",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
            }

            // Automatic Transaction Tracking Status Card
            CardContainer(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                cornerRadius = 16.dp,
                backgroundColor = if (isNotificationAccessGranted) CardBackground else PopupCardSelectedBackground,
                borderColor = if (isNotificationAccessGranted) AccentGreen.copy(alpha = 0.5f) else AccentPurple.copy(alpha = 0.5f),
                contentPadding = PaddingValues(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (isNotificationAccessGranted) AccentGreen.copy(alpha = 0.2f) else AccentPurple.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isNotificationAccessGranted) Icons.Default.CheckCircle else Icons.Default.Bolt,
                            contentDescription = null,
                            tint = if (isNotificationAccessGranted) AccentGreen else AccentPurple,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isNotificationAccessGranted) "Auto-Detection Active" else "Auto-Detect Transactions",
                            color = TextWhite,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (isNotificationAccessGranted)
                                "Listening for Google Pay, PhonePe, Paytm & Bank alerts"
                            else
                                "Auto-detects UPI & Bank alerts without SMS permissions",
                            color = TextMuted,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    }

                    if (!isNotificationAccessGranted) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                try {
                                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                } catch (_: Exception) {
                                    Toast.makeText(context, "Please open Settings > Notification Access", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentPurple),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Enable", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    } else if (isXiaomiDevice) {
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(
                            onClick = { showXiaomiSetupDialog = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("MIUI Setup", color = AccentCyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Quick Actions: 4 Import Methods
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ImportActionCard(
                    title = "PDF File",
                    subtitle = "Bank/Card",
                    icon = Icons.Default.Description,
                    accentColor = AccentOrange,
                    modifier = Modifier.weight(1f),
                    onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf", "application/x-pdf")) }
                )

                ImportActionCard(
                    title = "Scan Image",
                    subtitle = "Screenshot",
                    icon = Icons.Default.Image,
                    accentColor = AccentPink,
                    modifier = Modifier.weight(1f),
                    onClick = { imagePickerLauncher.launch("image/*") }
                )

                ImportActionCard(
                    title = "Paste Text",
                    subtitle = "UPI / SMS",
                    icon = Icons.Default.ContentPaste,
                    accentColor = AccentPurple,
                    modifier = Modifier.weight(1f),
                    onClick = { showPasteTextDialog = true }
                )

                ImportActionCard(
                    title = "Sync SMS",
                    subtitle = "Inbox scan",
                    icon = Icons.Default.Sms,
                    accentColor = AccentCyan,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }

                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED) {
                            showSmsDateFilterDialog = true
                        } else {
                            smsPermissionLauncher.launch(Manifest.permission.READ_SMS)
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Informational Disclaimer Notice
            CardContainer(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                cornerRadius = 16.dp,
                backgroundColor = CardBackground,
                borderColor = CardBorder,
                contentPadding = PaddingValues(12.dp)
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(PopupCardSelectedBackground),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Notice",
                            tint = TextWhite,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Automated Import Notice",
                            color = TextWhite,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Importing transactions from messages, statements, or receipts relies on automated pattern recognition and varies with carrier formats or bank templates. It does not guarantee 100% detection. Please review the extracted records below and manually add any missing transactions.",
                            color = TextMuted,
                            fontSize = 10.sp,
                            lineHeight = 14.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Source Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterTabChip(
                    label = "All (${pendingList.size})",
                    isSelected = selectedFilterSource == null,
                    onClick = { selectedFilterSource = null }
                )
                FilterTabChip(
                    label = "SMS (${pendingList.count { it.source == ExtractionSource.SMS }})",
                    isSelected = selectedFilterSource == ExtractionSource.SMS,
                    onClick = { selectedFilterSource = ExtractionSource.SMS }
                )
                FilterTabChip(
                    label = "PDFs (${pendingList.count { it.source == ExtractionSource.PDF_STATEMENT }})",
                    isSelected = selectedFilterSource == ExtractionSource.PDF_STATEMENT,
                    onClick = { selectedFilterSource = ExtractionSource.PDF_STATEMENT }
                )
                FilterTabChip(
                    label = "Receipts (${pendingList.count { it.source == ExtractionSource.IMAGE_RECEIPT }})",
                    isSelected = selectedFilterSource == ExtractionSource.IMAGE_RECEIPT,
                    onClick = { selectedFilterSource = ExtractionSource.IMAGE_RECEIPT }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Selection Controls & Summary Header (Reactive Select All / Deselect All)
            if (filteredList.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { toggleSelectAll() }
                    ) {
                        Checkbox(
                            checked = allFilteredSelected,
                            onCheckedChange = { toggleSelectAll() },
                            colors = CheckboxDefaults.colors(
                                checkedColor = PopupCardSelectedBorder,
                                uncheckedColor = TextMuted,
                                checkmarkColor = TextWhite
                            ),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (allFilteredSelected) "Deselect All (${filteredList.size})" else "Select All (${filteredList.size})",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }

                    Text(
                        text = "$selectedCount selected • ${CurrencyFormatter.formatAmount(totalAmount, currency)}",
                        color = TextWhite,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
            }

            // Extracted Items List or Empty State
            if (filteredList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(CardBackground),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(30.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = if (pendingList.isEmpty()) "No Pending Transactions" else "No Transactions Match Filters",
                            color = TextWhite,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = if (pendingList.isEmpty()) {
                                "Upload a bank PDF statement, scan a payment receipt, or sync SMS alerts. Extracted records will appear here for your review and confirmation."
                            } else {
                                "Try selecting 'All Dates' or 'All Sources' to view pending imported transactions."
                            },
                            color = TextMuted,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredList, key = { it.id }) { item ->
                        val isItemSelected = selectedItemIds.contains(item.id)
                        ExtractedTransactionItemCard(
                            transaction = item,
                            isSelected = isItemSelected,
                            currencySymbol = currency,
                            onToggleSelect = { toggleItemSelection(item.id) },
                            onEditClick = { editingTransaction = item },
                            onDeleteClick = {
                                AppDataRepository.removePendingExtractedTransaction(item.id)
                                com.example.mlogger.services.TransactionNotificationHelper.cancelNotification(context, item.id)
                                selectedItemIds.remove(item.id)
                            }
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(90.dp))
                    }
                }
            }
        }

        // Floating Bottom Action Bar: Approve & Discard Selected
        if (filteredList.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Transparent)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                CardContainer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 840.dp)
                        .shadow(8.dp, RoundedCornerShape(20.dp)),
                    cornerRadius = 20.dp,
                    backgroundColor = CardBackgroundElevated,
                    borderColor = CardBorder,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                val idsToDiscard = filteredList.filter { selectedItemIds.contains(it.id) }.map { it.id }
                                idsToDiscard.forEach {
                                    AppDataRepository.removePendingExtractedTransaction(it)
                                    com.example.mlogger.services.TransactionNotificationHelper.cancelNotification(context, it)
                                }
                                selectedItemIds.removeAll(idsToDiscard.toSet())
                                Toast.makeText(context, "Discarded ${idsToDiscard.size} transaction(s)", Toast.LENGTH_SHORT).show()
                            },
                            enabled = selectedCount > 0,
                            modifier = Modifier
                                .weight(0.35f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            elevation = null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DeleteRed.copy(alpha = 0.14f),
                                contentColor = DeleteRed,
                                disabledContainerColor = CardBackgroundHighlight.copy(alpha = 0.5f),
                                disabledContentColor = TextDisabled
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = null,
                                tint = if (selectedCount > 0) DeleteRed else TextDisabled,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Discard",
                                color = if (selectedCount > 0) DeleteRed else TextDisabled,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        PrimaryActionButton(
                            text = if (selectedCount > 0) "Approve & Save ($selectedCount)" else "Approve & Save",
                            icon = Icons.Default.Check,
                            enabled = selectedCount > 0,
                            onClick = {
                                val toApprove = filteredList.filter { selectedItemIds.contains(it.id) }
                                if (toApprove.isNotEmpty()) {
                                    AppDataRepository.approveAndSaveExtractedTransactions(toApprove)
                                    toApprove.forEach {
                                        com.example.mlogger.services.TransactionNotificationHelper.cancelNotification(context, it.id)
                                    }
                                    selectedItemIds.removeAll(toApprove.map { it.id }.toSet())
                                    Toast.makeText(context, "Saved ${toApprove.size} transactions to your records!", Toast.LENGTH_SHORT).show()
                                    if (AppDataRepository.pendingExtractedTransactions.isEmpty()) {
                                        onNavigateBack()
                                    }
                                }
                            },
                            modifier = Modifier.weight(0.65f)
                        )
                    }
                }
            }
        }

        // Loading Overlay
        if (isProcessing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.75f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    CircularProgressIndicator(color = AccentCyan, strokeWidth = 3.dp)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = processingMessage,
                        color = TextWhite,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Modal to Edit an extracted transaction (exact same modal as Home Screen)
        if (editingTransaction != null) {
            AddExpenseModal(
                extractedTransactionToEdit = editingTransaction,
                onDismissRequest = { editingTransaction = null },
                onSaveExtracted = { updated ->
                    AppDataRepository.approveAndSaveExtractedTransactions(listOf(updated))
                    com.example.mlogger.services.TransactionNotificationHelper.cancelNotification(context, updated.id)
                    selectedItemIds.remove(updated.id)
                    editingTransaction = null
                    Toast.makeText(context, "Transaction saved to your records!", Toast.LENGTH_SHORT).show()
                    if (AppDataRepository.pendingExtractedTransactions.isEmpty()) {
                        onNavigateBack()
                    }
                },
                onDeleteExtracted = { id ->
                    AppDataRepository.removePendingExtractedTransaction(id)
                    com.example.mlogger.services.TransactionNotificationHelper.cancelNotification(context, id)
                    selectedItemIds.remove(id)
                    editingTransaction = null
                    Toast.makeText(context, "Transaction discarded", Toast.LENGTH_SHORT).show()
                }
            )
        }

        // SMS Date Range Selection Dialog - exclusively for SMS import option
        if (showSmsDateFilterDialog) {
            SmsDateFilterDialog(
                onDismiss = { showSmsDateFilterDialog = false },
                onScan = { startDateMillis, endDateMillis, label ->
                    showSmsDateFilterDialog = false
                    coroutineScope.launch {
                        isProcessing = true
                        processingMessage = "Scanning SMS alerts for $label..."
                        val scanResult = DocumentExtractionService.scanDeviceSmsInboxDetailed(
                            context = context,
                            limit = 200,
                            startDateMillis = startDateMillis,
                            endDateMillis = endDateMillis
                        )
                        isProcessing = false
                        val extracted = scanResult.transactions
                        if (extracted.isNotEmpty()) {
                            AppDataRepository.addPendingExtractedTransactions(extracted)
                            selectedFilterSource = ExtractionSource.SMS
                            Toast.makeText(
                                context,
                                "Found ${extracted.size} transactions for $label! (Total pending: ${AppDataRepository.pendingExtractedTransactions.size})",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else if (!scanResult.querySucceeded) {
                            if (isXiaomiDevice) {
                                showXiaomiSetupDialog = true
                            } else {
                                Toast.makeText(
                                    context,
                                    scanResult.errorMessage ?: "Unable to read SMS inbox.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        } else if (scanResult.totalMessagesScanned == 0 && isXiaomiDevice) {
                            showXiaomiSetupDialog = true
                        } else {
                            Toast.makeText(
                                context,
                                "No financial SMS detected for $label (scanned ${scanResult.totalMessagesScanned} messages).",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            )
        }

        if (showPasteTextDialog) {
            PasteTextImportDialog(
                onDismiss = { showPasteTextDialog = false },
                onImportText = { text ->
                    showPasteTextDialog = false
                    coroutineScope.launch {
                        val extracted = FinancialTextParser.extractTransactionsFromText(text, ExtractionSource.SMS)
                            .ifEmpty {
                                FinancialTextParser.extractTransactionsFromText(text, ExtractionSource.IMAGE_RECEIPT)
                            }
                        if (extracted.isNotEmpty()) {
                            AppDataRepository.addPendingExtractedTransactions(extracted)
                            Toast.makeText(context, "Extracted ${extracted.size} transaction(s) from text!", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Could not identify financial transactions in text.", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            )
        }

        if (showScannedTextReviewDialog) {
            ScannedTextReviewDialog(
                scannedText = scannedTextToReview,
                onDismiss = { showScannedTextReviewDialog = false },
                onConfirm = { editedText ->
                    showScannedTextReviewDialog = false
                    coroutineScope.launch {
                        val extracted = FinancialTextParser.extractTransactionsFromText(editedText, ExtractionSource.IMAGE_RECEIPT)
                        if (extracted.isNotEmpty()) {
                            AppDataRepository.addPendingExtractedTransactions(extracted)
                            Toast.makeText(context, "Captured ${extracted.size} transaction(s)!", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Could not extract amounts. You can edit the text and retry.", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            )
        }

        if (showSmsRestrictionDialog) {
            SmsRestrictionExplanationDialog(
                isXiaomiDevice = isXiaomiDevice,
                onDismiss = { showSmsRestrictionDialog = false },
                onEnableNotificationTracking = {
                    showSmsRestrictionDialog = false
                    try {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    } catch (_: Exception) {
                        Toast.makeText(context, "Please open Settings > Notification Access", Toast.LENGTH_SHORT).show()
                    }
                },
                onOpenAppSettings = {
                    showSmsRestrictionDialog = false
                    if (isXiaomiDevice) {
                        showXiaomiSetupDialog = true
                    } else {
                        openAppDetailsSettings(context)
                    }
                }
            )
        }

        if (showXiaomiSetupDialog) {
            XiaomiSetupDialog(
                onDismiss = { showXiaomiSetupDialog = false },
                onOpenPermissions = { openXiaomiPermissionsSettings(context) },
                onOpenAutostart = { openXiaomiAutostartSettings(context) },
                onOpenBattery = { openBatteryOptimizationSettings(context) },
                onOpenNotificationAccess = {
                    try {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    } catch (_: Exception) {
                        Toast.makeText(context, "Please open Settings > Notification Access", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }
    }
}

@Composable
fun ImportActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    CardContainer(
        modifier = modifier.clickable { onClick() },
        cornerRadius = 16.dp,
        backgroundColor = CardBackground,
        borderColor = CardBorder,
        contentPadding = PaddingValues(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            color = TextWhite,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            color = TextMuted,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun FilterTabChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .then(if (isSelected) Modifier.shadow(2.dp, RoundedCornerShape(10.dp)) else Modifier)
            .clip(RoundedCornerShape(10.dp))
            .background(if (isSelected) PopupCardSelectedBackground else ChipBackground)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            color = if (isSelected) TextWhite else TextSecondary,
            fontSize = 12.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
fun ExtractedTransactionItemCard(
    transaction: ExtractedTransaction,
    isSelected: Boolean,
    currencySymbol: String,
    onToggleSelect: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val borderColor = when {
        transaction.isDuplicate -> AccentPink.copy(alpha = 0.5f)
        isSelected -> PopupCardSelectedBorder
        else -> CardBorder
    }

    CardContainer(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isSelected) Modifier.shadow(3.dp, RoundedCornerShape(16.dp)) else Modifier)
            .clickable { onToggleSelect() },
        cornerRadius = 16.dp,
        backgroundColor = if (isSelected) PopupCardSelectedBackground else CardBackground,
        borderColor = borderColor,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column {
            // Top Row: Checkbox, Merchant, Amount
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelect() },
                    colors = CheckboxDefaults.colors(
                        checkedColor = PopupCardSelectedBorder,
                        uncheckedColor = TextMuted,
                        checkmarkColor = TextWhite
                    ),
                    modifier = Modifier.size(20.dp)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = transaction.subcategory.ifBlank { "General" },
                        color = TextWhite,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val dateTimeDisplay = listOf(transaction.date.trim(), transaction.timestamp.trim())
                        .filter { it.isNotEmpty() }
                        .joinToString(", ")
                    Text(
                        text = "$dateTimeDisplay • ${transaction.paymentMethod}${if (!transaction.accountOrCard.isNullOrBlank()) " (${transaction.accountOrCard})" else ""}",
                        color = TextMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Text(
                    text = "${if (transaction.type == TransactionType.CREDIT) "+" else ""}${CurrencyFormatter.formatAmount(transaction.amount, currencySymbol)}",
                    color = if (transaction.type == TransactionType.CREDIT) AccentGreen else TextWhite,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Note/Reference if available
            if (transaction.note.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = transaction.note,
                    color = TextSecondary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 28.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Duplicate Warning Banner if flagged
            if (transaction.isDuplicate) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(AccentPink.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = AccentPink,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = transaction.duplicateReason ?: "Potential duplicate entry",
                        color = AccentPink,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Bottom Info & Controls Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Source & Category Tags
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Category Badge
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(transaction.category.color.copy(alpha = 0.15f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "${transaction.category.displayName} • ${transaction.subcategory}",
                            color = transaction.category.color,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // Source Badge
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(ChipBackground)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = transaction.source.displayName,
                            color = TextSecondary,
                            fontSize = 10.sp
                        )
                    }
                }

                // Edit & Delete actions
                Row {
                    IconButton(
                        onClick = onEditClick,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Transaction",
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Dismiss",
                            tint = DeleteRed,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SmsDateFilterDialog(
    onDismiss: () -> Unit,
    onScan: (startDateMillis: Long?, endDateMillis: Long?, label: String) -> Unit
) {
    var selectedPreset by remember { mutableStateOf("ALL") }
    var customStartDate by remember { mutableStateOf("") }
    var customEndDate by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardBackground),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(PopupCardSelectedBackground),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sms,
                            contentDescription = null,
                            tint = TextWhite,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Sync SMS by Date",
                            color = TextWhite,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Filter messages before scanning inbox",
                            color = TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Select time period:",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(8.dp))

                // Presets: All, Today, Last 7 Days, This Month, Custom
                val presets = listOf(
                    "ALL" to "All Recent",
                    "TODAY" to "Today",
                    "7_DAYS" to "Last 7 Days",
                    "THIS_MONTH" to "This Month",
                    "CUSTOM" to "Custom Date Range"
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { (key, label) ->
                                val isSelected = selectedPreset == key
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .then(if (isSelected) Modifier.shadow(2.dp, RoundedCornerShape(10.dp)) else Modifier)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) PopupCardSelectedBackground else ChipBackground)
                                        .clickable { selectedPreset = key }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = if (isSelected) TextWhite else TextSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                // If CUSTOM selected, show date pickers
                if (selectedPreset == "CUSTOM") {
                    Spacer(modifier = Modifier.height(14.dp))
                    DatePickerInputField(
                        selectedDate = customStartDate,
                        onDateSelected = { customStartDate = it },
                        label = "From Date",
                        placeholder = "Select start date"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    DatePickerInputField(
                        selectedDate = customEndDate,
                        onDateSelected = { customEndDate = it },
                        label = "To Date (Optional)",
                        placeholder = "Select end date (or same day)"
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SecondaryActionButton(
                        text = "Cancel",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )

                    PrimaryActionButton(
                        text = "Sync SMS",
                        onClick = {
                            val now = System.currentTimeMillis()
                            val cal = Calendar.getInstance()

                            when (selectedPreset) {
                                "TODAY" -> {
                                    cal.set(Calendar.HOUR_OF_DAY, 0)
                                    cal.set(Calendar.MINUTE, 0)
                                    cal.set(Calendar.SECOND, 0)
                                    cal.set(Calendar.MILLISECOND, 0)
                                    val start = cal.timeInMillis
                                    onScan(start, now, "Today")
                                }
                                "7_DAYS" -> {
                                    val start = now - (7L * 24 * 60 * 60 * 1000)
                                    onScan(start, now, "Last 7 Days")
                                }
                                "THIS_MONTH" -> {
                                    cal.set(Calendar.DAY_OF_MONTH, 1)
                                    cal.set(Calendar.HOUR_OF_DAY, 0)
                                    cal.set(Calendar.MINUTE, 0)
                                    cal.set(Calendar.SECOND, 0)
                                    cal.set(Calendar.MILLISECOND, 0)
                                    val start = cal.timeInMillis
                                    onScan(start, now, "This Month")
                                }
                                "CUSTOM" -> {
                                    val startParsed = FinancialTextParser.parseDate(customStartDate)
                                    val endParsed = if (customEndDate.isNotBlank()) {
                                        FinancialTextParser.parseDate(customEndDate)
                                    } else startParsed

                                    val startMillis = startParsed?.time
                                    val endMillis = endParsed?.let {
                                        val c = Calendar.getInstance().apply { time = it }
                                        c.set(Calendar.HOUR_OF_DAY, 23)
                                        c.set(Calendar.MINUTE, 59)
                                        c.set(Calendar.SECOND, 59)
                                        c.timeInMillis
                                    }

                                    val label = if (customStartDate.isNotBlank() && customEndDate.isNotBlank()) {
                                        "$customStartDate - $customEndDate"
                                    } else if (customStartDate.isNotBlank()) {
                                        customStartDate
                                    } else {
                                        "Selected Dates"
                                    }
                                    onScan(startMillis, endMillis, label)
                                }
                                else -> {
                                    onScan(null, null, "All Recent")
                                }
                            }
                        },
                        modifier = Modifier.weight(1.3f)
                    )
                }
            }
        }
    }
}

@Composable
fun PasteTextImportDialog(
    onDismiss: () -> Unit,
    onImportText: (String) -> Unit
) {
    var textInput by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        CardContainer(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            cornerRadius = 24.dp,
            backgroundColor = CardBackground,
            borderColor = CardBorder,
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "Paste Transaction Text",
                    color = TextWhite,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Paste any copied bank SMS, UPI receipt text, or payment notification details.",
                    color = TextMuted,
                    fontSize = 12.sp
                )

                OutlinedTextField(
                    value = textInput,
                    onValueChange = { textInput = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp),
                    placeholder = {
                        Text(
                            "e.g. Paid ₹500 to Ramesh Store or A/c debited...",
                            color = TextMuted,
                            fontSize = 13.sp
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextWhite,
                        unfocusedTextColor = TextWhite,
                        focusedBorderColor = AccentPurple,
                        unfocusedBorderColor = CardBorder,
                        focusedContainerColor = CardBackgroundElevated,
                        unfocusedContainerColor = CardBackgroundElevated
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = TextMuted)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (textInput.isNotBlank()) {
                                onImportText(textInput.trim())
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentPurple),
                        enabled = textInput.isNotBlank()
                    ) {
                        Text("Extract Transaction", color = TextWhite)
                    }
                }
            }
        }
    }
}

@Composable
fun ScannedTextReviewDialog(
    scannedText: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var editableText by remember { mutableStateOf(scannedText) }
    Dialog(onDismissRequest = onDismiss) {
        CardContainer(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            cornerRadius = 24.dp,
            backgroundColor = CardBackground,
            borderColor = CardBorder,
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "Scanned Receipt Text",
                    color = TextWhite,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "OCR read the text below from your receipt. You can review or adjust it before extracting:",
                    color = TextMuted,
                    fontSize = 12.sp
                )

                OutlinedTextField(
                    value = editableText,
                    onValueChange = { editableText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextWhite,
                        unfocusedTextColor = TextWhite,
                        focusedBorderColor = AccentPurple,
                        unfocusedBorderColor = CardBorder,
                        focusedContainerColor = CardBackgroundElevated,
                        unfocusedContainerColor = CardBackgroundElevated
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = TextMuted)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (editableText.isNotBlank()) {
                                onConfirm(editableText.trim())
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentPurple),
                        enabled = editableText.isNotBlank()
                    ) {
                        Text("Extract Transaction", color = TextWhite)
                    }
                }
            }
        }
    }
}

@Composable
fun SmsRestrictionExplanationDialog(
    isXiaomiDevice: Boolean = false,
    onDismiss: () -> Unit,
    onEnableNotificationTracking: () -> Unit,
    onOpenAppSettings: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        CardContainer(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            cornerRadius = 24.dp,
            backgroundColor = CardBackground,
            borderColor = CardBorder,
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(AccentOrange.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = AccentOrange
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "SMS Access Restricted",
                            color = TextWhite,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isXiaomiDevice) "Xiaomi MIUI / HyperOS & Play Protection" else "Android & Google Play Protection",
                            color = TextMuted,
                            fontSize = 12.sp
                        )
                    }
                }

                Text(
                    text = if (isXiaomiDevice) {
                        "Xiaomi MIUI/HyperOS blocks SMS and background auto-detection unless extra permissions are enabled:\n\n" +
                                "1. App Info -> ⋮ -> 'Allow restricted settings' (Android 13+)\n" +
                                "2. Other permissions -> Allow 'Service SMS' (bank/OTP messages)\n" +
                                "3. Enable 'Autostart' & set Battery Saver to 'No restrictions'\n\n" +
                                "Tap 'MIUI Setup' below for direct shortcuts, or use Auto Track."
                    } else {
                        "Google strictly restricts direct SMS permissions on modern Android for security unless an app is chosen as your default SMS app.\n\n" +
                                "💡 Recommended Alternative:\n" +
                                "Use Automatic Alert Tracking. It detects transactions from Google Pay, PhonePe, Paytm, and Bank SMS alerts automatically with zero SMS permissions!\n\n" +
                                "To enable direct SMS reading anyway:\n" +
                                "1. Open App Info -> Tap ⋮ (3 dots in top-right)\n" +
                                "2. Tap 'Allow restricted settings'\n" +
                                "3. Return to Permissions and grant SMS."
                    },
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenAppSettings,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextWhite),
                        border = BorderStroke(1.dp, CardBorder)
                    ) {
                        Text(if (isXiaomiDevice) "MIUI Setup" else "App Info", fontSize = 12.sp)
                    }

                    Button(
                        onClick = onEnableNotificationTracking,
                        modifier = Modifier.weight(1.3f),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentPurple)
                    ) {
                        Text("Auto Track", fontSize = 12.sp, color = TextWhite)
                    }
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Dismiss", color = TextMuted, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun XiaomiSetupDialog(
    onDismiss: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenAutostart: () -> Unit,
    onOpenBattery: () -> Unit,
    onOpenNotificationAccess: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        CardContainer(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            cornerRadius = 24.dp,
            backgroundColor = CardBackground,
            borderColor = CardBorder,
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Xiaomi MIUI / HyperOS Setup",
                    color = TextWhite,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Xiaomi hides bank/service SMS and kills background notification listeners by default. Enable these settings so SMS Sync & Auto-Detect work reliably:",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )

                OutlinedButton(
                    onClick = onOpenPermissions,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextWhite),
                    border = BorderStroke(1.dp, CardBorder)
                ) {
                    Text("1. Allow 'Service SMS' (Other permissions)", fontSize = 12.sp)
                }

                OutlinedButton(
                    onClick = onOpenAutostart,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextWhite),
                    border = BorderStroke(1.dp, CardBorder)
                ) {
                    Text("2. Enable Autostart in Background", fontSize = 12.sp)
                }

                OutlinedButton(
                    onClick = onOpenBattery,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextWhite),
                    border = BorderStroke(1.dp, CardBorder)
                ) {
                    Text("3. Battery Saver -> No restrictions", fontSize = 12.sp)
                }

                Button(
                    onClick = onOpenNotificationAccess,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentPurple)
                ) {
                    Text("4. Verify Notification Access", fontSize = 12.sp, color = TextWhite)
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Done", color = TextMuted, fontSize = 12.sp)
                }
            }
        }
    }
}

private fun isXiaomiFamilyDevice(): Boolean {
    val manufacturer = Build.MANUFACTURER?.lowercase(Locale.ROOT) ?: ""
    val brand = Build.BRAND?.lowercase(Locale.ROOT) ?: ""
    return manufacturer.contains("xiaomi") || manufacturer.contains("redmi") || manufacturer.contains("poco") ||
        brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco")
}

private fun openAppDetailsSettings(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "Please open Settings > Apps > MLogger", Toast.LENGTH_SHORT).show()
    }
}

private fun openXiaomiPermissionsSettings(context: Context) {
    val attempts = listOf(
        Intent("miui.intent.action.APP_PERM_EDITOR").apply {
            setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
            putExtra("extra_pkgname", context.packageName)
        },
        Intent("miui.intent.action.APP_PERM_EDITOR").apply {
            putExtra("extra_pkgname", context.packageName)
        }
    )
    for (intent in attempts) {
        try {
            context.startActivity(intent)
            return
        } catch (_: Exception) {}
    }
    openAppDetailsSettings(context)
}

private fun openXiaomiAutostartSettings(context: Context) {
    val attempts = listOf(
        Intent().apply {
            setClassName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")
        },
        Intent("miui.intent.action.OP_AUTO_START").apply {
            addCategory(Intent.CATEGORY_DEFAULT)
        }
    )
    for (intent in attempts) {
        try {
            context.startActivity(intent)
            return
        } catch (_: Exception) {}
    }
    openAppDetailsSettings(context)
}

private fun openBatteryOptimizationSettings(context: Context) {
    val attempts = listOf(
        Intent().apply {
            setClassName("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity")
            putExtra("package_name", context.packageName)
            putExtra("package_label", "MLogger")
        },
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    )
    for (intent in attempts) {
        try {
            context.startActivity(intent)
            return
        } catch (_: Exception) {}
    }
    openAppDetailsSettings(context)
}

@Preview(showBackground = true, backgroundColor = 0xFF15151B)
@Composable
fun SmartImportReviewScreenPreview() {
    MLoggerTheme {
        SmartImportReviewScreen(onNavigateBack = {})
    }
}
