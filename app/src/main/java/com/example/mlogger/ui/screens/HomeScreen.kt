package com.example.mlogger.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.window.Dialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mlogger.data.AppDataRepository
import com.example.mlogger.data.ExpenseCategory
import com.example.mlogger.data.ExpenseItem
import com.example.mlogger.data.Plan
import com.example.mlogger.data.PlanType
import com.example.mlogger.data.CurrencyFormatter
import com.example.mlogger.data.SupportedCurrencies
import com.example.mlogger.ui.components.BottomNavBar
import com.example.mlogger.ui.components.CardContainer
import com.example.mlogger.ui.components.CategoryDot
import com.example.mlogger.ui.components.CategoryFilterChipsRow
import com.example.mlogger.ui.components.NavigationTab
import com.example.mlogger.ui.components.SecondaryActionButton
import com.example.mlogger.ui.components.StatusBadge
import com.example.mlogger.ui.components.UserHomeHeader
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
import com.example.mlogger.ui.theme.ChipSelectedBackground
import com.example.mlogger.ui.theme.DarkBackground
import com.example.mlogger.ui.theme.DeleteRed
import com.example.mlogger.ui.theme.DividerColor
import com.example.mlogger.ui.theme.MLoggerTheme
import com.example.mlogger.ui.theme.PopupCardSelectedBackground
import com.example.mlogger.ui.theme.PopupCardSelectedBorder
import com.example.mlogger.ui.theme.TextMuted
import com.example.mlogger.ui.theme.TextSecondary
import com.example.mlogger.ui.theme.TextWhite
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

@Preview(showBackground = true, backgroundColor = 0xFF15151B)
@Composable
fun HomeScreenPreview() {
    MLoggerTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkBackground)
        ) {
            HomeScreen(
                onManagePlansClick = {},
                onEditBudgetClick = {},
                onAllTransactionsClick = {},
                onAvatarClick = {},
                onCreatePlanClick = {}
            )
            BottomNavBar(
                selectedTab = NavigationTab.HOME,
                onTabSelected = {},
                onAddExpenseClick = {},
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .background(Color.Transparent)
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF15151B)
@Composable
fun HomeScreenWithPlanPreview() {
    val samplePlan = remember {
        Plan(
            id = "sample_preview",
            name = "Everyday Plan",
            initialPurse = 1000.0,
            remainingPurse = 720.0,
            essentialsBudget = 500.0,
            desiresBudget = 300.0,
            miscellaneousBudget = 100.0,
            investmentsAllocation = 100.0,
            isActive = true,
            currencyCode = "USD"
        )
    }
    if (AppDataRepository.plans.none { it.id == samplePlan.id }) {
        AppDataRepository.plans.add(samplePlan)
        AppDataRepository.selectPlan(samplePlan.id)
    }
    MLoggerTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkBackground)
        ) {
            HomeScreen(
                onManagePlansClick = {},
                onEditBudgetClick = {},
                onAllTransactionsClick = {},
                onAvatarClick = {},
                onCreatePlanClick = {}
            )
        }
    }
}

@Preview(name = "Tablet", device = "spec:width=1280dp,height=800dp,dpi=240", showBackground = true, backgroundColor = 0xFF15151B)
@Composable
fun HomeScreenTabletPreview() {
    val samplePlan = remember {
        Plan(
            id = "sample_tablet_preview",
            name = "Everyday Plan",
            initialPurse = 1000.0,
            remainingPurse = 720.0,
            essentialsBudget = 500.0,
            desiresBudget = 300.0,
            miscellaneousBudget = 100.0,
            investmentsAllocation = 100.0,
            isActive = true,
            currencyCode = "USD"
        )
    }
    if (AppDataRepository.plans.none { it.id == samplePlan.id }) {
        AppDataRepository.plans.add(samplePlan)
        AppDataRepository.selectPlan(samplePlan.id)
    }
    MLoggerTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkBackground)
        ) {
            HomeScreen(
                onManagePlansClick = {},
                onEditBudgetClick = {},
                onAllTransactionsClick = {},
                onAvatarClick = {},
                onCreatePlanClick = {}
            )
            BottomNavBar(
                selectedTab = NavigationTab.HOME,
                onTabSelected = {},
                onAddExpenseClick = {},
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .background(Color.Transparent)
            )
        }
    }
}

@Composable
fun HomeScreen(
    onManagePlansClick: () -> Unit = {},
    onEditBudgetClick: (Plan?) -> Unit,
    onAllTransactionsClick: () -> Unit,
    modifier: Modifier = Modifier,
    onAvatarClick: () -> Unit = {},
    onCreatePlanClick: () -> Unit = { onEditBudgetClick(null) },
    onSmartImportClick: () -> Unit = {}
) {
    val scrollState = rememberScrollState()

    var expenseToEdit by remember { mutableStateOf<ExpenseItem?>(null) }
    var isSelectionMode by remember { mutableStateOf(false) }
    val selectedExpenseIds = remember { mutableStateListOf<String>() }
    var showDataBackupDialog by remember { mutableStateOf(false) }
    var selectedBreakdownCategory by remember { mutableStateOf<ExpenseCategory?>(null) }
    var selectedCategoryFilter by remember { mutableStateOf<ExpenseCategory?>(null) }

    // Observe date refresh tick so daily budget, remaining purse, and rollover recalculate when day changes
    val dateTick = AppDataRepository.dateRefreshTick
    val currentMonthLabel = remember(dateTick) { AppDataRepository.currentMonthName }

    val context = androidx.compose.ui.platform.LocalContext.current
    val activePlan = AppDataRepository.activePlan

    // Refresh rollover and date-dependent balances on entry, resume, and midnight boundary
    LaunchedEffect(Unit) {
        AppDataRepository.refreshForCurrentDate()
    }

    LaunchedEffect(dateTick) {
        val now = java.util.Calendar.getInstance()
        val nextMidnight = (now.clone() as java.util.Calendar).apply {
            add(java.util.Calendar.DAY_OF_YEAR, 1)
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 1)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val delayMs = (nextMidnight.timeInMillis - now.timeInMillis).coerceAtLeast(1_000L)
        kotlinx.coroutines.delay(delayMs.milliseconds)
        AppDataRepository.refreshForCurrentDate()
    }

    DisposableEffect(context) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                AppDataRepository.refreshForCurrentDate()
            }
        }
        val lifecycle = (context as? androidx.lifecycle.LifecycleOwner)?.lifecycle
        lifecycle?.addObserver(observer)
        onDispose {
            lifecycle?.removeObserver(observer)
        }
    }

    val configuration = LocalConfiguration.current
    val isWideScreen = configuration.screenWidthDp >= 600

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxWidth()
                .statusBarsPadding()
                .verticalScroll(scrollState)
                .padding(bottom = 96.dp)
        ) {
        // Top User Header with Smart Import & Data Backup icons beside user name
        UserHomeHeader(
            userName = AppDataRepository.userName,
            onAvatarClick = onAvatarClick,
            onSmartImportClick = onSmartImportClick,
            onBackupClick = { showDataBackupDialog = true },
            pendingImportCount = AppDataRepository.pendingExtractedTransactions.size
        )

        // Month indicator and Edit Plan row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = currentMonthLabel,
                    color = TextWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }

//            if (activePlan != null) {
//                Text(
//                    text = "Edit plan",
//                    color = AccentCyan,
//                    fontSize = 12.sp,
//                    fontWeight = FontWeight.SemiBold,
//                    modifier = Modifier
//                        .clip(RoundedCornerShape(6.dp))
//                        .clickable { onEditBudgetClick(activePlan) }
//                        .padding(horizontal = 6.dp, vertical = 4.dp)
//                )
//            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Budget Plan Card with Long-Press 3D Flip Delete or Empty Card
        if (activePlan == null) {
            EmptyPlanCard(
                onCreatePlanClick = onCreatePlanClick
            )
        } else {
            PlanCarouselCard(
                plan = activePlan,
                onDeletePlan = {
                    AppDataRepository.deletePlan(activePlan.id)
                },
                onCategoryClick = { category ->
                    selectedBreakdownCategory = category
                }
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Selected plan reflects the single active budget plan
        val currentPlan = activePlan

        val activeCurrency = currentPlan?.let { p ->
            SupportedCurrencies.all.firstOrNull { it.code == p.currencyCode }
        } ?: AppDataRepository.selectedCurrency
        val activeCurrencySymbol = activeCurrency.symbol

        val remainingPurse = if (currentPlan != null) AppDataRepository.getPlanRemainingPurse(currentPlan.id) else 0.0
        val isPurseNegative = remainingPurse < 0
        val totalSpending = currentPlan?.let { AppDataRepository.getPlanTotalSpending(it.id) }
            ?.takeIf { it > 0 } ?: AppDataRepository.currentPeriodTotalSpending
        val planInvested = currentPlan?.let { AppDataRepository.getPlanInvestmentsAllocated(it.id) } ?: 0.0
        val effectiveBudget = currentPlan?.initialPurse ?: 0.0
        val totalDaysInPeriod = if (currentPlan != null) AppDataRepository.getTotalDaysInPlanPeriod(currentPlan) else 30
        val remainingDays = if (currentPlan != null) AppDataRepository.getRemainingDaysInPlanPeriod(currentPlan) else 30

        CardContainer(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            cornerRadius = 16.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (currentPlan?.planType == PlanType.YEARLY) "Yearly Plan Purse" else "Monthly Plan Purse",
                        color = TextWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusBadge(text = activeCurrency.code)
                }

                Text(
                    text = if (effectiveBudget > 0) "Edit Budget" else "Set Budget",
                    color = TextWhite,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onEditBudgetClick(currentPlan) }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left Column: Remaining Purse (highlighted red if negative)
                Column {
                    Text(
                        text = "Remaining purse",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (effectiveBudget <= 0) "Not set"
                        else CurrencyFormatter.formatAmount(
                            amount = remainingPurse,
                            currencySymbol = activeCurrencySymbol,
                            spaceAfterSymbol = true,
                            currencyCode = activeCurrency.code
                        ),
                        color = if (effectiveBudget <= 0) TextMuted else if (isPurseNegative) AccentPink else TextWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (effectiveBudget > 0) {
                        Spacer(modifier = Modifier.height(2.dp))
                        val periodLabel = if (activePlan?.planType == PlanType.YEARLY) {
                            "${activePlan.targetYear} • $remainingDays days left"
                        } else {
                            "${activePlan?.targetMonth ?: ""} • $remainingDays of $totalDaysInPeriod days left"
                        }
                        Text(
                            text = periodLabel,
                            color = TextMuted,
                            fontSize = 10.sp
                        )
                    }
                }

                // Right Column: Total Spending
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Total spending",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = CurrencyFormatter.formatAmount(
                            amount = totalSpending,
                            currencySymbol = activeCurrencySymbol,
                            spaceAfterSymbol = true,
                            currencyCode = activeCurrency.code
                        ),
                        color = TextWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (effectiveBudget > 0) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "of ${CurrencyFormatter.formatAmount(effectiveBudget, activeCurrencySymbol, decimals = 0, currencyCode = activeCurrency.code)}",
                            color = TextMuted,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            if (effectiveBudget > 0 || planInvested > 0.0) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(CardBackgroundHighlight)
                        .clickable { selectedBreakdownCategory = ExpenseCategory.INVESTMENTS }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CategoryDot(color = AccentCyan, size = 6.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Investments: ${CurrencyFormatter.formatAmount(planInvested, activeCurrencySymbol, spaceAfterSymbol = true, currencyCode = activeCurrency.code)}",
                            color = TextWhite,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Text(
                        text = "Excluded from purse • Tap for details",
                        color = TextMuted,
                        fontSize = 10.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Dynamic Budget Distribution Ratio (Essentials, Desires, Misc, Investments)
            if (effectiveBudget > 0) {
                val planEssentialsBudget = currentPlan?.essentialsBudget ?: (effectiveBudget * 0.50)
                val planDesiresBudget = currentPlan?.desiresBudget ?: (effectiveBudget * 0.25)
                val planMiscBudget = currentPlan?.miscellaneousBudget ?: (effectiveBudget * 0.10)
                val planInvBudget = currentPlan?.investmentsAllocation ?: (effectiveBudget * 0.15)

                val essPercent = ((planEssentialsBudget / effectiveBudget) * 100).roundToInt().coerceIn(0, 100)
                val desPercent = ((planDesiresBudget / effectiveBudget) * 100).roundToInt().coerceIn(0, 100)
                val miscPercent = ((planMiscBudget / effectiveBudget) * 100).roundToInt().coerceIn(0, 100)
                val invPercent = ((planInvBudget / effectiveBudget) * 100).roundToInt().coerceIn(0, 100)

                val allocatedPercent = (essPercent + desPercent + miscPercent + invPercent).coerceAtMost(100)
                val unallocatedPercent = (100 - allocatedPercent).coerceAtLeast(0)

                val essRatio = (planEssentialsBudget / effectiveBudget).toFloat().coerceAtLeast(0f)
                val desRatio = (planDesiresBudget / effectiveBudget).toFloat().coerceAtLeast(0f)
                val miscRatio = (planMiscBudget / effectiveBudget).toFloat().coerceAtLeast(0f)
                val invRatio = (planInvBudget / effectiveBudget).toFloat().coerceAtLeast(0f)
                val remainingRatio = (1f - (essRatio + desRatio + miscRatio + invRatio)).coerceAtLeast(0f)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Budget distribution ratio",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    Text(
                        text = if (unallocatedPercent > 0) "$allocatedPercent% allocated • $unallocatedPercent% unallocated" else "100% allocated",
                        color = TextMuted,
                        fontSize = 10.sp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Multi-segment horizontal distribution bar with unallocated representation
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(CardBackgroundHighlight)
                ) {
                    if (essRatio > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(essRatio)
                                .fillMaxHeight()
                                .background(AccentOrange)
                        )
                    }
                    if (desRatio > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(desRatio)
                                .fillMaxHeight()
                                .background(AccentPink)
                        )
                    }
                    if (miscRatio > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(miscRatio)
                                .fillMaxHeight()
                                .background(AccentPurple)
                        )
                    }
                    if (invRatio > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(invRatio)
                                .fillMaxHeight()
                                .background(AccentCyan)
                        )
                    }
                    if (remainingRatio > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(remainingRatio)
                                .fillMaxHeight()
                                .background(CardBackgroundHighlight)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Distribution Ratios: Essentials, Desires, Miscellaneous, Investments
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    BudgetRatioColumn(
                        label = "Essentials",
                        percent = essPercent,
                        amount = planEssentialsBudget,
                        dotColor = AccentOrange,
                        currencySymbol = activeCurrencySymbol,
                        onClick = { selectedBreakdownCategory = ExpenseCategory.ESSENTIALS }
                    )
                    BudgetRatioColumn(
                        label = "Desires",
                        percent = desPercent,
                        amount = planDesiresBudget,
                        dotColor = AccentPink,
                        currencySymbol = activeCurrencySymbol,
                        onClick = { selectedBreakdownCategory = ExpenseCategory.DESIRES }
                    )
                    BudgetRatioColumn(
                        label = "Misc",
                        percent = miscPercent,
                        amount = planMiscBudget,
                        dotColor = AccentPurple,
                        currencySymbol = activeCurrencySymbol,
                        onClick = { selectedBreakdownCategory = ExpenseCategory.MISCELLANEOUS }
                    )
                    BudgetRatioColumn(
                        label = "Invest",
                        percent = invPercent,
                        amount = planInvBudget,
                        dotColor = AccentCyan,
                        currencySymbol = activeCurrencySymbol,
                        onClick = { selectedBreakdownCategory = ExpenseCategory.INVESTMENTS }
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(CardBackgroundHighlight)
                ) {}
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Budget distribution ratio will appear once a budget plan is set",
                    color = TextMuted,
                    fontSize = 11.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Spending Breakdown Header (With 'All Transactions' replacing 'Manage Budget')
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Spending Breakdown",
                    color = TextWhite,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Last 7 days",
                    color = TextMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onAllTransactionsClick() }
                    .padding(vertical = 4.dp, horizontal = 2.dp)
            ) {
                Text(
                    text = "All Transactions",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Category-Based Filters for Spending Breakdown
        CategoryFilterChipsRow(
            selectedCategory = selectedCategoryFilter,
            onCategorySelected = { selectedCategoryFilter = it }
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Pending Extracted Transactions Alert Banner (SMS / PDF / Receipt imports)
        val pendingCount = AppDataRepository.pendingExtractedTransactions.size
        if (pendingCount > 0) {
            val infiniteTransition = rememberInfiniteTransition(label = "homeAlertPulse")
            val pulseScale by infiniteTransition.animateFloat(
                initialValue = 0.94f,
                targetValue = 1.06f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1200, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "homeAlertScale"
            )

            CardContainer(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                backgroundColor = CardBackgroundHighlight,
                borderColor = PopupCardSelectedBorder,
                cornerRadius = 14.dp,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSmartImportClick() },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(PopupCardSelectedBackground),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = TextWhite,
                                modifier = Modifier
                                    .size(16.dp)
                                    .graphicsLayer {
                                        scaleX = pulseScale
                                        scaleY = pulseScale
                                    }
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "$pendingCount transaction${if (pendingCount > 1) "s" else ""} detected",
                                color = TextWhite,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Ready for your review and confirmation",
                                color = TextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Text(
                        text = "Review →",
                        color = TextWhite,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        // Rolling 7-day Spending Transactions List (today + previous 6 days), filtered by selected category
        val expensesSnapshot = AppDataRepository.expenses.toList()
        val rollingWeekRefDay = remember(dateTick) { AppDataRepository.currentEpochDay() }
        val rollingWeekExpenses = remember(expensesSnapshot, rollingWeekRefDay) {
            AppDataRepository.getRollingWeekExpenses(rollingWeekRefDay)
        }
        val activeExpenses = remember(rollingWeekExpenses, selectedCategoryFilter) {
            val filtered = if (selectedCategoryFilter == null) {
                rollingWeekExpenses
            } else {
                rollingWeekExpenses.filter { it.category == selectedCategoryFilter }
            }
            filtered.take(50)
        }

        if (activeExpenses.isEmpty()) {
                CardContainer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    cornerRadius = 14.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(CardBackgroundHighlight),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        val selectedCat = selectedCategoryFilter
                        Text(
                            text = if (selectedCat != null && rollingWeekExpenses.isNotEmpty()) {
                                "No ${selectedCat.displayName} expenses in the last 7 days"
                            } else {
                                "No expenses in the last 7 days"
                            },
                            color = TextWhite,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = if (AppDataRepository.expenses.isNotEmpty()) {
                                "Only the last 7 days appear here. View All Transactions for full history."
                            } else {
                                "Tap + below to log daily expenses or declare a budget to start tracking."
                            },
                            color = TextMuted,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            textAlign = TextAlign.Center
                        )

                        if (AppDataRepository.expenses.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "View all ${AppDataRepository.expenses.size} records in All Transactions",
                                color = AccentCyan,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onAllTransactionsClick() }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    // Multi-Select Action Banner
                    AnimatedVisibility(
                        visible = isSelectionMode,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        CardContainer(
                            modifier = Modifier.fillMaxWidth(),
                            backgroundColor = CardBackgroundHighlight,
                            borderColor = PopupCardSelectedBorder,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            isSelectionMode = false
                                            selectedExpenseIds.clear()
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Exit Selection",
                                            tint = TextWhite,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${selectedExpenseIds.size} selected",
                                        color = TextWhite,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val allSelected = activeExpenses.isNotEmpty() &&
                                            activeExpenses.all { selectedExpenseIds.contains(it.id) }

                                    Text(
                                        text = if (allSelected) "Deselect all" else "Select all",
                                        color = TextWhite,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable {
                                                if (allSelected) {
                                                    selectedExpenseIds.clear()
                                                    isSelectionMode = false
                                                } else {
                                                    selectedExpenseIds.clear()
                                                    selectedExpenseIds.addAll(activeExpenses.map { it.id })
                                                }
                                            }
                                            .padding(horizontal = 8.dp, vertical = 6.dp)
                                    )

                                    // Bulk Delete Button
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(enabled = selectedExpenseIds.isNotEmpty()) {
                                                AppDataRepository.deleteExpenses(selectedExpenseIds.toSet())
                                                selectedExpenseIds.clear()
                                                isSelectionMode = false
                                            }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Delete Selected",
                                                tint = if (selectedExpenseIds.isNotEmpty()) TextSecondary else TextMuted,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Delete (${selectedExpenseIds.size})",
                                                color = if (selectedExpenseIds.isNotEmpty()) DeleteRed else TextMuted,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (isWideScreen) {
                        // Responsive 2-column layout on wide screens / tablets
                        val chunked = activeExpenses.chunked(2)
                        chunked.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { exp ->
                                    Box(modifier = Modifier.weight(1f)) {
                                        TransactionItemCard(
                                            item = exp,
                                            currencySymbol = activeCurrencySymbol,
                                            isSelectionMode = isSelectionMode,
                                            isSelected = selectedExpenseIds.contains(exp.id),
                                            onClick = {
                                                if (isSelectionMode) {
                                                    if (selectedExpenseIds.contains(exp.id)) {
                                                        selectedExpenseIds.remove(exp.id)
                                                        if (selectedExpenseIds.isEmpty()) isSelectionMode = false
                                                    } else {
                                                        selectedExpenseIds.add(exp.id)
                                                    }
                                                } else {
                                                    expenseToEdit = exp
                                                }
                                            },
                                            onLongClick = {
                                                if (!isSelectionMode) {
                                                    isSelectionMode = true
                                                    selectedExpenseIds.clear()
                                                    selectedExpenseIds.add(exp.id)
                                                } else {
                                                    if (selectedExpenseIds.contains(exp.id)) {
                                                        selectedExpenseIds.remove(exp.id)
                                                        if (selectedExpenseIds.isEmpty()) isSelectionMode = false
                                                    } else {
                                                        selectedExpenseIds.add(exp.id)
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        // Show transactions individually with single tap to edit, long press to multi-select
                        activeExpenses.forEach { exp ->
                            TransactionItemCard(
                                item = exp,
                                currencySymbol = activeCurrencySymbol,
                                isSelectionMode = isSelectionMode,
                                isSelected = selectedExpenseIds.contains(exp.id),
                                onClick = {
                                    if (isSelectionMode) {
                                        if (selectedExpenseIds.contains(exp.id)) {
                                            selectedExpenseIds.remove(exp.id)
                                            if (selectedExpenseIds.isEmpty()) isSelectionMode = false
                                        } else {
                                            selectedExpenseIds.add(exp.id)
                                        }
                                    } else {
                                        expenseToEdit = exp
                                    }
                                },
                                onLongClick = {
                                    if (!isSelectionMode) {
                                        isSelectionMode = true
                                        selectedExpenseIds.clear()
                                        selectedExpenseIds.add(exp.id)
                                    } else {
                                        if (selectedExpenseIds.contains(exp.id)) {
                                            selectedExpenseIds.remove(exp.id)
                                            if (selectedExpenseIds.isEmpty()) isSelectionMode = false
                                        } else {
                                            selectedExpenseIds.add(exp.id)
                                        }
                                    }
                                }
                            )
                        }
                    }

                    if (AppDataRepository.expenses.size > activeExpenses.size || activeExpenses.size > 5) {
                        Text(
                            text = "View all ${AppDataRepository.expenses.size} records in All Transactions",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onAllTransactionsClick() }
                                .padding(vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }

    // Modal to Edit an individual transaction
    if (expenseToEdit != null) {
        AddExpenseModal(
            expenseToEdit = expenseToEdit,
            onDismissRequest = { expenseToEdit = null }
        )
    }

    // Dialog for Data Backup & Restore
    if (showDataBackupDialog) {
        DataBackupDialog(
            onDismissRequest = { showDataBackupDialog = false }
        )
    }

    // Popup for Category-wise Detailed Breakdown (matching Analytics breakdown)
    val breakdownCategory = selectedBreakdownCategory
    if (breakdownCategory != null) {
        val currentPlan = activePlan
        val activeCurrency = currentPlan?.let { p ->
            SupportedCurrencies.all.firstOrNull { it.code == p.currencyCode }
        } ?: AppDataRepository.selectedCurrency
        val periodText = when {
            currentPlan != null && currentPlan.planType == PlanType.YEARLY -> "${currentPlan.targetYear}"
            currentPlan != null -> "${currentPlan.targetMonth} ${currentPlan.targetYear}"
            else -> currentMonthLabel
        }
        val items = AppDataRepository.getPlanCategoryBreakdown(currentPlan?.id, breakdownCategory)
        val totalCategoryAmount = when (breakdownCategory) {
            ExpenseCategory.ESSENTIALS -> currentPlan?.let { AppDataRepository.getPlanEssentialsSpent(it.id) }
                ?: AppDataRepository.currentPeriodEssentialsSpent
            ExpenseCategory.DESIRES -> currentPlan?.let { AppDataRepository.getPlanDesiresSpent(it.id) }
                ?: AppDataRepository.currentPeriodDesiresSpent
            ExpenseCategory.MISCELLANEOUS -> currentPlan?.let { AppDataRepository.getPlanMiscellaneousSpent(it.id) }
                ?: AppDataRepository.currentPeriodMiscellaneousSpent
            ExpenseCategory.INVESTMENTS -> currentPlan?.let { AppDataRepository.getPlanInvestmentsAllocated(it.id) }
                ?: AppDataRepository.totalInvested
        }
        val allocatedBudget = currentPlan?.let { p ->
            when (breakdownCategory) {
                ExpenseCategory.ESSENTIALS -> p.essentialsBudget
                ExpenseCategory.DESIRES -> p.desiresBudget
                ExpenseCategory.MISCELLANEOUS -> p.miscellaneousBudget
                ExpenseCategory.INVESTMENTS -> p.investmentsAllocation
            }
        } ?: 0.0

        HomeCategoryBreakdownDialog(
            category = breakdownCategory,
            periodLabel = periodText,
            totalAmount = totalCategoryAmount,
            allocatedBudget = allocatedBudget,
            items = items,
            currencySymbol = activeCurrency.symbol,
            onDismissRequest = { selectedBreakdownCategory = null }
        )
    }
}

@Composable
fun EmptyPlanCard(
    onCreatePlanClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    CardContainer(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { onCreatePlanClick() },
        cornerRadius = 20.dp
    ) {
        // Plan Title Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(CardBackgroundHighlight),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "No Budget Plan",
                        color = TextWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tap to create your first plan",
                        color = TextMuted,
                        fontSize = 10.sp
                    )
                }
            }

            Box(
                modifier = Modifier
                    .shadow(1.dp, RoundedCornerShape(6.dp))
                    .clip(RoundedCornerShape(6.dp))
                    .background(PopupCardSelectedBackground)
                    .clickable { onCreatePlanClick() }
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "+ CREATE PLAN",
                    color = TextWhite,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Daily budget in Main Active Plan Card position
        Text(
            text = "Daily budget",
            color = TextSecondary,
            fontSize = 12.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = "${AppDataRepository.currencySymbol} ",
                color = TextSecondary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Light,
                modifier = Modifier.padding(bottom = 3.dp)
            )
            Text(
                text = "0.00",
                color = TextWhite,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // 4 Category Sub-pills (Essentials, Desires, Misc, Investments)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CategorySummaryPill(
                    title = "Essentials",
                    amount = 0.0,
                    dotColor = AccentOrange,
                    modifier = Modifier.weight(1f)
                )

                CategorySummaryPill(
                    title = "Desires",
                    amount = 0.0,
                    dotColor = AccentPink,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CategorySummaryPill(
                    title = "Misc",
                    amount = 0.0,
                    dotColor = AccentPurple,
                    modifier = Modifier.weight(1f)
                )

                CategorySummaryPill(
                    title = "Investments",
                    amount = 0.0,
                    dotColor = AccentCyan,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Footer of empty card
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "No active plan",
                color = TextMuted,
                fontSize = 11.sp
            )
            Text(
                text = "Tap to start tracking",
                color = TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlanCarouselCard(
    plan: Plan,
    onDeletePlan: () -> Unit,
    modifier: Modifier = Modifier,
    onCategoryClick: (ExpenseCategory) -> Unit = {}
) {
    val planCurrency = SupportedCurrencies.all.firstOrNull { it.code == plan.currencyCode }
        ?: AppDataRepository.selectedCurrency
    val planCurrencySymbol = planCurrency.symbol

    // Daily budget balance calculation (tracks dateRefreshTick so midnight / date changes update immediately)
    val dateTick = AppDataRepository.dateRefreshTick
    val referenceDay = remember(dateTick) { AppDataRepository.currentEpochDay() }
    val dailyBalance = AppDataRepository.getPlanDailyBalance(plan.id, referenceDay)
    val dailyAllocated = AppDataRepository.getPlanDailyBudget(plan.id, referenceDay)
    val todaySpent = AppDataRepository.getPlanTodaySpending(plan.id, referenceDay)
    val isNegative = dailyBalance < 0

    val planEssentials = AppDataRepository.getPlanEssentialsSpent(plan.id).takeIf { it > 0 }
        ?: AppDataRepository.currentPeriodEssentialsSpent
    val planDesires = AppDataRepository.getPlanDesiresSpent(plan.id).takeIf { it > 0 }
        ?: AppDataRepository.currentPeriodDesiresSpent
    val planMiscellaneous = AppDataRepository.getPlanMiscellaneousSpent(plan.id).takeIf { it > 0 }
        ?: AppDataRepository.currentPeriodMiscellaneousSpent
    val planInvestments = AppDataRepository.getPlanInvestmentsAllocated(plan.id)

    // Smooth 3D Flip state triggered on long-press (consistent FastOutSlowInEasing, fixed dimensions)
    var isFlipped by remember(plan.id) { mutableStateOf(false) }
    val rotationY by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "planCardFlip"
    )
    val isBackVisible = rotationY > 90f
    val frontAlpha = ((90f - rotationY) / 18f).coerceIn(0f, 1f)
    val backAlpha = ((rotationY - 90f) / 18f).coerceIn(0f, 1f)

    CardContainer(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .graphicsLayer {
                this.rotationY = rotationY
                cameraDistance = 20f * density
            }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
                onLongClick = {
                    if (!isFlipped) {
                        isFlipped = true
                    }
                }
            ),
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // IntrinsicSize.Max keeps exact card dimensions & shape identical across the entire flip
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max)
        ) {
            // Front Side (Normal Plan View)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = frontAlpha }
            ) {
                // Plan Title Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(CardBackgroundElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = AccentCyan,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = plan.name,
                                color = TextWhite,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (plan.planType == PlanType.YEARLY) "${plan.targetYear} • Yearly Plan" else "${plan.targetMonth} • Monthly Plan",
                                color = TextMuted,
                                fontSize = 10.sp
                            )
                        }
                    }

                    StatusBadge(
                        text = "ACTIVE",
                        color = TextWhite,
                        borderColor = PopupCardSelectedBorder,
                        backgroundColor = PopupCardSelectedBackground
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Daily budget in Main Active Plan Card
                Text(
                    text = "Daily budget",
                    color = TextSecondary,
                    fontSize = 11.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    if (isNegative) {
                        Text(
                            text = "-",
                            color = AccentPink,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                    Text(
                        text = "$planCurrencySymbol ",
                        color = if (isNegative) AccentPink else TextSecondary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Light,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                    Text(
                        text = CurrencyFormatter.formatNumber(
                            amount = kotlin.math.abs(dailyBalance),
                            decimals = 2,
                            currencyCode = plan.currencyCode,
                            currencySymbol = planCurrencySymbol
                        ),
                        color = if (isNegative) AccentPink else TextWhite,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Subtitle status for daily spending
                Spacer(modifier = Modifier.height(2.dp))
                if (isNegative) {
                    Text(
                        text = "Exceeded daily budget by ${CurrencyFormatter.formatAmount(kotlin.math.abs(dailyBalance), planCurrencySymbol, currencyCode = plan.currencyCode)} (Allocated: ${CurrencyFormatter.formatAmount(dailyAllocated, planCurrencySymbol, currencyCode = plan.currencyCode)}/day)",
                        color = AccentPink,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                } else {
                    Text(
                        text = "Allocated: ${CurrencyFormatter.formatAmount(dailyAllocated, planCurrencySymbol, currencyCode = plan.currencyCode)} / day • Spent today: ${CurrencyFormatter.formatAmount(todaySpent, planCurrencySymbol, currencyCode = plan.currencyCode)}",
                        color = TextMuted,
                        fontSize = 10.sp
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 4 Category Sub-pills (Essentials, Desires, Misc, Investments)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CategorySummaryPill(
                            title = "Essentials",
                            amount = planEssentials,
                            dotColor = AccentOrange,
                            currencySymbol = planCurrencySymbol,
                            onClick = if (!isFlipped && !isBackVisible) {
                                { onCategoryClick(ExpenseCategory.ESSENTIALS) }
                            } else null,
                            modifier = Modifier.weight(1f)
                        )

                        CategorySummaryPill(
                            title = "Desires",
                            amount = planDesires,
                            dotColor = AccentPink,
                            currencySymbol = planCurrencySymbol,
                            onClick = if (!isFlipped && !isBackVisible) {
                                { onCategoryClick(ExpenseCategory.DESIRES) }
                            } else null,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CategorySummaryPill(
                            title = "Misc",
                            amount = planMiscellaneous,
                            dotColor = AccentPurple,
                            currencySymbol = planCurrencySymbol,
                            onClick = if (!isFlipped && !isBackVisible) {
                                { onCategoryClick(ExpenseCategory.MISCELLANEOUS) }
                            } else null,
                            modifier = Modifier.weight(1f)
                        )

                        CategorySummaryPill(
                            title = "Investments",
                            amount = planInvestments,
                            dotColor = AccentCyan,
                            currencySymbol = planCurrencySymbol,
                            onClick = if (!isFlipped && !isBackVisible) {
                                { onCategoryClick(ExpenseCategory.INVESTMENTS) }
                            } else null,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Footer of card with active plan label
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Active budget plan",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Reverse Side (Delete Confirmation) - Counter-rotated so content isn't mirrored
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        this.rotationY = 180f
                        this.alpha = backAlpha
                    }
                    .then(
                        if (isBackVisible) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                        } else {
                            Modifier
                        }
                    )
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(AccentPink.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = "Warning",
                        tint = AccentPink,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Delete Budget Plan?",
                    color = TextWhite,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Are you sure you want to delete this budget plan? This action cannot be undone.",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { if (isBackVisible) isFlipped = false },
                        enabled = isBackVisible,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CardBackgroundHighlight,
                            contentColor = TextWhite
                        )
                    ) {
                        Text("Cancel", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = {
                            if (isBackVisible) {
                                isFlipped = false
                                onDeletePlan()
                            }
                        },
                        enabled = isBackVisible,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentPink,
                            contentColor = TextWhite
                        )
                    ) {
                        Text("Delete Plan", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun CategorySummaryPill(
    title: String,
    amount: Double,
    dotColor: Color,
    modifier: Modifier = Modifier,
    currencySymbol: String = AppDataRepository.currencySymbol,
    onClick: (() -> Unit)? = null
) {
    val displayTitle = if (title.equals("Miscellaneous", ignoreCase = true)) "Misc" else title

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(CardBackgroundHighlight)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                CategoryDot(color = dotColor, size = 5.dp)
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = displayTitle,
                    color = TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = CurrencyFormatter.formatAmount(amount, currencySymbol, spaceAfterSymbol = true),
                color = TextWhite,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun BudgetRatioColumn(
    label: String,
    percent: Int,
    amount: Double,
    dotColor: Color,
    currencySymbol: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryDot(color = dotColor, size = 5.dp)
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                color = TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = "$percent%",
            color = TextWhite,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 9.dp)
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = CurrencyFormatter.formatAmount(amount, currencySymbol, decimals = 0),
            color = TextMuted,
            fontSize = 10.sp,
            modifier = Modifier.padding(start = 9.dp)
        )
    }
}

@Composable
fun HomeCategoryBreakdownDialog(
    category: ExpenseCategory,
    periodLabel: String,
    totalAmount: Double,
    allocatedBudget: Double,
    items: List<Pair<String, Double>>,
    currencySymbol: String,
    onDismissRequest: () -> Unit
) {
    val title = if (category == ExpenseCategory.INVESTMENTS) {
        "Investments • Portfolio"
    } else {
        category.displayName
    }
    val effectiveTotal = if (totalAmount > 0.0) totalAmount else items.sumOf { it.second }

    Dialog(onDismissRequest = onDismissRequest) {
        CardContainer(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp),
            cornerRadius = 20.dp,
            backgroundColor = CardBackground,
            borderColor = CardBorder
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    CategoryDot(color = category.color, size = 10.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = title,
                            color = TextWhite,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = periodLabel,
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                IconButton(
                    onClick = onDismissRequest,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CardBackgroundHighlight)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (category == ExpenseCategory.INVESTMENTS) "Total Invested" else "Total Spending",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = CurrencyFormatter.formatAmount(effectiveTotal, currencySymbol),
                        color = TextWhite,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    if (allocatedBudget > 0.0) {
                        val usedPct = ((effectiveTotal / allocatedBudget) * 100).roundToInt()
                        Text(
                            text = "Allocated: ${CurrencyFormatter.formatAmount(allocatedBudget, currencySymbol, decimals = 0)}",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "$usedPct% utilized",
                            color = if (usedPct > 100) AccentPink else category.color,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else if (category == ExpenseCategory.INVESTMENTS) {
                        Text(
                            text = "Excluded from purse",
                            color = AccentCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(DividerColor)
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (items.isEmpty()) {
                Text(
                    text = if (category == ExpenseCategory.INVESTMENTS) {
                        "No investments recorded for $periodLabel"
                    } else {
                        "No ${category.displayName.lowercase()} spending recorded for $periodLabel"
                    },
                    color = TextSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp)
                )
            } else {
                val denom = effectiveTotal.coerceAtLeast(1.0)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items.forEach { (subName, subAmount) ->
                        val ratio = (subAmount / denom).coerceIn(0.0, 1.0).toFloat()
                        val pct = (ratio * 100f).roundToInt()
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = subName,
                                    color = TextWhite,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "$pct%",
                                    color = TextMuted,
                                    fontSize = 11.sp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = CurrencyFormatter.formatAmount(subAmount, currencySymbol),
                                    color = TextWhite,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Spacer(modifier = Modifier.height(5.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(CardBackgroundHighlight)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(ratio.coerceAtLeast(0.02f))
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(category.color)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            SecondaryActionButton(
                text = "Close",
                onClick = onDismissRequest
            )
        }
    }
}
