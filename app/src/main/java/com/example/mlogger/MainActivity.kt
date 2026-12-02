package com.example.mlogger

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.content.ContextCompat
import com.example.mlogger.data.AppDataRepository
import com.example.mlogger.data.ExtractionSource
import com.example.mlogger.data.InvestmentItem
import com.example.mlogger.data.Plan
import androidx.lifecycle.lifecycleScope
import com.example.mlogger.services.DocumentExtractionService
import com.example.mlogger.services.FinancialTextParser
import com.example.mlogger.ui.components.BottomNavBar
import com.example.mlogger.ui.components.NavigationTab
import com.example.mlogger.ui.screens.AddExpenseModal
import com.example.mlogger.ui.screens.AddInvestmentScreen
import com.example.mlogger.ui.screens.AllTransactionsScreen
import com.example.mlogger.ui.screens.AnalyticsScreen
import com.example.mlogger.ui.screens.CreatePlanScreen
import com.example.mlogger.ui.screens.EditProfileDialog
import com.example.mlogger.ui.screens.HomeScreen
import com.example.mlogger.ui.screens.ManagePlansDialog
import com.example.mlogger.ui.screens.PortfolioScreen
import com.example.mlogger.ui.screens.SmartImportReviewScreen
import com.example.mlogger.ui.theme.DarkBackground
import com.example.mlogger.ui.theme.MLoggerTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var openSmartImportOnStart by mutableStateOf(false)
    private var smartImportTrigger by mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppDataRepository.initialize(applicationContext)
        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }
        enableEdgeToEdge()
        setContent {
            MLoggerTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = DarkBackground
                ) {
                    MLoggerApp(
                        openSmartImportOnStart = openSmartImportOnStart,
                        smartImportTrigger = smartImportTrigger
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        AppDataRepository.isAppInForeground = true
        AppDataRepository.reloadPendingTransactions()
        AppDataRepository.refreshForCurrentDate()
    }

    override fun onPause() {
        super.onPause()
        AppDataRepository.isAppInForeground = false
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun consumeIntent(intent: Intent) {
        intent.action = null
        intent.data = null
        intent.replaceExtras(Bundle())
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        // Ignore stale share intents replayed when restoring the task from Android Recents
        if ((intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return
        val action = intent.action
        val type = intent.type

        if (action == "com.example.mlogger.ACTION_VIEW_EXTRACTED_TRANSACTIONS") {
            openSmartImportOnStart = true
            smartImportTrigger++
            consumeIntent(intent)
            return
        }

        // Handle single shared image / receipt, PDF statement, or shared plain text (PhonePe / GPay)
        if (action == Intent.ACTION_SEND) {
            val clipData = intent.clipData
            val clipText = if (clipData != null && clipData.itemCount > 0) {
                clipData.getItemAt(0)?.text?.toString()
            } else null
            val clipUri = if (clipData != null && clipData.itemCount > 0) {
                clipData.getItemAt(0)?.uri
            } else null

            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                ?: intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                ?: clipText
                ?: intent.getStringExtra(Intent.EXTRA_SUBJECT)

            val uri = (if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
            }) ?: clipUri ?: intent.data

            consumeIntent(intent)

            if (!sharedText.isNullOrBlank() && uri == null) {
                openSmartImportOnStart = true
                smartImportTrigger++
                lifecycleScope.launch {
                    processSharedText(sharedText)
                }
                return
            }

            if (uri != null) {
                openSmartImportOnStart = true
                smartImportTrigger++
                lifecycleScope.launch {
                    processSharedUri(uri, type, sharedText)
                }
            }
            return
        }

        // Handle multiple shared images (e.g. multiple receipts selected in gallery)
        if (action == Intent.ACTION_SEND_MULTIPLE) {
            var uris = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
            }

            if (uris.isNullOrEmpty() && intent.clipData != null) {
                val clipUris = mutableListOf<Uri>()
                for (i in 0 until intent.clipData!!.itemCount) {
                    val itemUri = intent.clipData!!.getItemAt(i).uri
                    if (itemUri != null) clipUris.add(itemUri)
                }
                if (clipUris.isNotEmpty()) uris = ArrayList(clipUris)
            }

            consumeIntent(intent)

            if (!uris.isNullOrEmpty()) {
                openSmartImportOnStart = true
                smartImportTrigger++
                lifecycleScope.launch {
                    for (uri in uris) {
                        processSharedUri(uri, type, null)
                    }
                }
            }
            return
        }

        // Handle opening a PDF or image directly with MLogger or UPI intent
        if (action == Intent.ACTION_VIEW) {
            val uri = intent.data
            consumeIntent(intent)
            if (uri != null) {
                openSmartImportOnStart = true
                smartImportTrigger++
                if (uri.scheme?.equals("upi", ignoreCase = true) == true) {
                    lifecycleScope.launch {
                        processSharedText(uri.toString())
                    }
                } else {
                    lifecycleScope.launch {
                        processSharedUri(uri, type, null)
                    }
                }
            }
        }
    }

    private suspend fun processSharedUri(uri: Uri, type: String?, fallbackText: String? = null) {
        val isPdf = type?.contains("pdf", ignoreCase = true) == true ||
                uri.toString().contains(".pdf", ignoreCase = true) ||
                (contentResolver.getType(uri)?.contains("pdf", ignoreCase = true) == true)

        if (isPdf) {
            Toast.makeText(applicationContext, "Processing shared PDF statement...", Toast.LENGTH_SHORT).show()
            val result = DocumentExtractionService.extractFromPdfDetailed(applicationContext, uri)
            if (result.transactions.isNotEmpty()) {
                AppDataRepository.addPendingExtractedTransactions(result.transactions)
                Toast.makeText(applicationContext, "Extracted ${result.transactions.size} transactions from PDF statement!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(
                    applicationContext,
                    result.errorMessage ?: "No financial transactions found in document.",
                    Toast.LENGTH_LONG
                ).show()
            }
        } else {
            Toast.makeText(applicationContext, "Processing shared image / receipt...", Toast.LENGTH_SHORT).show()
            // If fallback text accompanied the image (e.g. caption/text from PhonePe/GPay), try parsing that first
            var extracted = if (!fallbackText.isNullOrBlank()) {
                FinancialTextParser.extractTransactionsFromText(fallbackText, ExtractionSource.IMAGE_RECEIPT)
            } else emptyList()

            // If text extraction yielded nothing, extract from OCR
            if (extracted.isEmpty()) {
                extracted = DocumentExtractionService.extractFromImage(applicationContext, uri)
            }

            if (extracted.isNotEmpty()) {
                AppDataRepository.addPendingExtractedTransactions(extracted)
                Toast.makeText(applicationContext, "Extracted ${extracted.size} transaction(s) from receipt!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(applicationContext, "Could not find transactions in shared image.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private suspend fun processSharedText(text: String) {
        Toast.makeText(applicationContext, "Processing shared transaction details...", Toast.LENGTH_SHORT).show()
        val extracted = FinancialTextParser.extractTransactionsFromText(text, ExtractionSource.IMAGE_RECEIPT)
            .ifEmpty {
                FinancialTextParser.extractTransactionsFromText(text, ExtractionSource.SMS)
            }
        if (extracted.isNotEmpty()) {
            AppDataRepository.addPendingExtractedTransactions(extracted)
            Toast.makeText(applicationContext, "Extracted ${extracted.size} transaction(s) from shared details!", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(applicationContext, "No transaction details recognized in shared text.", Toast.LENGTH_LONG).show()
        }
    }
}

@Composable
fun MLoggerApp(
    openSmartImportOnStart: Boolean = false,
    smartImportTrigger: Int = 0
) {
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { NavigationTab.entries.size })
    val coroutineScope = rememberCoroutineScope()
    val tabHistory = remember { mutableStateListOf(NavigationTab.HOME) }
    val currentTab = NavigationTab.entries[pagerState.currentPage]

    var showAddInvestmentScreen by remember { mutableStateOf(false) }
    var investmentToEditInInvestmentScreen by remember { mutableStateOf<InvestmentItem?>(null) }
    var showCreatePlanScreen by remember { mutableStateOf(false) }
    var planToEditInPlanScreen by remember { mutableStateOf<Plan?>(null) }
    var showAllTransactionsScreen by remember { mutableStateOf(false) }
    var showSmartImportScreen by remember { mutableStateOf(openSmartImportOnStart) }
    var showAddExpenseModal by remember { mutableStateOf(false) }
    var showManagePlansDialog by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { /* Permissions evaluated */ }
    )

    LaunchedEffect(Unit) {
        // Only request standard notification permission on launch to prevent Google Play Protect SMS restriction prompts
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
            }
        }
    }

    LaunchedEffect(openSmartImportOnStart, smartImportTrigger) {
        if (openSmartImportOnStart || smartImportTrigger > 0) {
            showSmartImportScreen = true
        }
    }

    LaunchedEffect(currentTab) {
        if (tabHistory.isEmpty() || tabHistory.last() != currentTab) {
            tabHistory.add(currentTab)
        }
    }

    val isAnySubScreenOpen = showAddInvestmentScreen || showCreatePlanScreen || showAllTransactionsScreen || showSmartImportScreen
    val isAnyDialogOpen = showAddExpenseModal || showManagePlansDialog || showEditProfileDialog
    val isNotOnHomeScreen = pagerState.currentPage != 0

    // Intercept back navigation gestures properly: return to previous screen/tab unless on Home with no overlays
    BackHandler(enabled = isAnySubScreenOpen || isAnyDialogOpen || isNotOnHomeScreen) {
        when {
            showAddExpenseModal -> showAddExpenseModal = false
            showManagePlansDialog -> showManagePlansDialog = false
            showEditProfileDialog -> showEditProfileDialog = false
            showAddInvestmentScreen -> {
                showAddInvestmentScreen = false
                investmentToEditInInvestmentScreen = null
            }
            showCreatePlanScreen -> {
                showCreatePlanScreen = false
                planToEditInPlanScreen = null
            }
            showAllTransactionsScreen -> showAllTransactionsScreen = false
            showSmartImportScreen -> showSmartImportScreen = false
            else -> {
                if (tabHistory.size > 1) {
                    tabHistory.removeAt(tabHistory.lastIndex)
                    val targetTab = tabHistory.lastOrNull() ?: NavigationTab.HOME
                    coroutineScope.launch {
                        pagerState.animateScrollToPage(targetTab.ordinal)
                    }
                } else {
                    coroutineScope.launch {
                        pagerState.animateScrollToPage(NavigationTab.HOME.ordinal)
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        // Gesture-based horizontal pager for smooth standard swipe navigation between tabs
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
            userScrollEnabled = !isAnySubScreenOpen
        ) { page ->
            when (NavigationTab.entries[page]) {
                NavigationTab.HOME -> {
                    HomeScreen(
                        onManagePlansClick = { showManagePlansDialog = true },
                        onEditBudgetClick = { plan ->
                            planToEditInPlanScreen = plan
                            showCreatePlanScreen = true
                        },
                        onAllTransactionsClick = { showAllTransactionsScreen = true },
                        onAvatarClick = { showEditProfileDialog = true },
                        onCreatePlanClick = {
                            planToEditInPlanScreen = null
                            showCreatePlanScreen = true
                        },
                        onSmartImportClick = { showSmartImportScreen = true }
                    )
                }
                NavigationTab.ANALYTICS -> {
                    AnalyticsScreen()
                }
                NavigationTab.PORTFOLIO -> {
                    PortfolioScreen(
                        onAddInvestmentClick = {
                            investmentToEditInInvestmentScreen = null
                            showAddInvestmentScreen = true
                        },
                        onEditInvestmentClick = { investment ->
                            investmentToEditInInvestmentScreen = investment
                            showAddInvestmentScreen = true
                        }
                    )
                }
            }
        }

        // Add Investment Full Screen overlay with smooth vertical slide animation
        AnimatedVisibility(
            visible = showAddInvestmentScreen,
            enter = slideInVertically(
                animationSpec = tween(460, easing = FastOutSlowInEasing),
                initialOffsetY = { it }
            ) + fadeIn(animationSpec = tween(340)),
            exit = slideOutVertically(
                animationSpec = tween(380, easing = FastOutSlowInEasing),
                targetOffsetY = { it }
            ) + fadeOut(animationSpec = tween(260)),
            modifier = Modifier.fillMaxSize()
        ) {
            AddInvestmentScreen(
                investmentToEdit = investmentToEditInInvestmentScreen,
                onNavigateBack = {
                    showAddInvestmentScreen = false
                    investmentToEditInInvestmentScreen = null
                }
            )
        }

        // Dedicated Create / Edit Budget Plan Full Screen (Monthly / Yearly planning)
        AnimatedVisibility(
            visible = showCreatePlanScreen,
            enter = slideInVertically(
                animationSpec = tween(460, easing = FastOutSlowInEasing),
                initialOffsetY = { it }
            ) + fadeIn(animationSpec = tween(340)),
            exit = slideOutVertically(
                animationSpec = tween(380, easing = FastOutSlowInEasing),
                targetOffsetY = { it }
            ) + fadeOut(animationSpec = tween(260)),
            modifier = Modifier.fillMaxSize()
        ) {
            CreatePlanScreen(
                planToEdit = planToEditInPlanScreen,
                onNavigateBack = {
                    showCreatePlanScreen = false
                    planToEditInPlanScreen = null
                }
            )
        }

        // Dedicated All Transactions Full Screen
        AnimatedVisibility(
            visible = showAllTransactionsScreen,
            enter = slideInVertically(
                animationSpec = tween(460, easing = FastOutSlowInEasing),
                initialOffsetY = { it }
            ) + fadeIn(animationSpec = tween(340)),
            exit = slideOutVertically(
                animationSpec = tween(380, easing = FastOutSlowInEasing),
                targetOffsetY = { it }
            ) + fadeOut(animationSpec = tween(260)),
            modifier = Modifier.fillMaxSize()
        ) {
            AllTransactionsScreen(
                onNavigateBack = { showAllTransactionsScreen = false }
            )
        }

        // Dedicated Smart Financial Import Full Screen
        AnimatedVisibility(
            visible = showSmartImportScreen,
            enter = slideInVertically(
                animationSpec = tween(460, easing = FastOutSlowInEasing),
                initialOffsetY = { it }
            ) + fadeIn(animationSpec = tween(340)),
            exit = slideOutVertically(
                animationSpec = tween(380, easing = FastOutSlowInEasing),
                targetOffsetY = { it }
            ) + fadeOut(animationSpec = tween(260)),
            modifier = Modifier.fillMaxSize()
        ) {
            SmartImportReviewScreen(
                onNavigateBack = { showSmartImportScreen = false }
            )
        }

        // Floating Bottom Navigation Bar with 100% transparent container (visible only on Nav screens)
        val isNavScreen = !showAddInvestmentScreen && !showCreatePlanScreen && !showAllTransactionsScreen && !showSmartImportScreen
        AnimatedVisibility(
            visible = isNavScreen,
            enter = slideInVertically(
                animationSpec = tween(360, easing = FastOutSlowInEasing),
                initialOffsetY = { it }
            ) + fadeIn(animationSpec = tween(260)),
            exit = slideOutVertically(
                animationSpec = tween(300, easing = FastOutSlowInEasing),
                targetOffsetY = { it }
            ) + fadeOut(animationSpec = tween(200)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            BottomNavBar(
                selectedTab = currentTab,
                pagerProgress = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
                onTabSelected = { tab ->
                    coroutineScope.launch {
                        pagerState.animateScrollToPage(
                            page = tab.ordinal,
                            animationSpec = tween(
                                durationMillis = 400,
                                easing = FastOutSlowInEasing
                            )
                        )
                    }
                },
                onAddExpenseClick = { showAddExpenseModal = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentWidth(Alignment.CenterHorizontally)
                    .background(Color.Transparent)
            )
        }

        // Add Expense Modal Bottom Sheet
        if (showAddExpenseModal) {
            AddExpenseModal(
                onDismissRequest = { showAddExpenseModal = false }
            )
        }

        // Manage Plans Dialog
        if (showManagePlansDialog) {
            ManagePlansDialog(
                onDismissRequest = { showManagePlansDialog = false },
                onCreatePlanClick = {
                    planToEditInPlanScreen = null
                    showCreatePlanScreen = true
                },
                onEditPlanClick = { plan ->
                    planToEditInPlanScreen = plan
                    showCreatePlanScreen = true
                }
            )
        }

        // Edit Profile Name Dialog
        if (showEditProfileDialog) {
            EditProfileDialog(
                onDismissRequest = { showEditProfileDialog = false }
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF15151B)
@Composable
fun MLoggerAppPreview() {
    MLoggerTheme {
        MLoggerApp()
    }
}
