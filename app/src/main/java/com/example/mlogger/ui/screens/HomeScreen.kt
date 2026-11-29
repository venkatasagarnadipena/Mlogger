package com.example.mlogger.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.graphics.graphicsLayer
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
import com.example.mlogger.data.SupportedCurrencies
import com.example.mlogger.ui.components.BottomNavBar
import com.example.mlogger.ui.components.CardContainer
import com.example.mlogger.ui.components.CategoryDot
import com.example.mlogger.ui.components.NavigationTab
import com.example.mlogger.ui.components.StatusBadge
import com.example.mlogger.ui.components.UserHomeHeader
import androidx.compose.ui.draw.shadow
import com.example.mlogger.ui.theme.AccentCyan
import com.example.mlogger.ui.theme.AccentCyanSurface
import com.example.mlogger.ui.theme.AccentGreen
import com.example.mlogger.ui.theme.AccentOrange
import com.example.mlogger.ui.theme.AccentPink
import com.example.mlogger.ui.theme.AccentPurple
import com.example.mlogger.ui.theme.CardBackgroundElevated
import com.example.mlogger.ui.theme.CardBackgroundHighlight
import com.example.mlogger.ui.theme.CardBorder
import com.example.mlogger.ui.theme.ChipSelectedBackground
import com.example.mlogger.ui.theme.DarkBackground
import com.example.mlogger.ui.theme.DividerColor
import com.example.mlogger.ui.theme.MLoggerTheme
import com.example.mlogger.ui.theme.PopupCardSelectedBackground
import com.example.mlogger.ui.theme.PopupCardSelectedBorder
import com.example.mlogger.ui.theme.TextMuted
import com.example.mlogger.ui.theme.TextSecondary
import com.example.mlogger.ui.theme.TextWhite
import java.util.Locale
import kotlin.math.roundToInt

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

    val activePlan = AppDataRepository.activePlan

    // Check and perform automatic budget plan rollover on screen entry
    LaunchedEffect(Unit) {
        AppDataRepository.checkAndPerformRollover()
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
                    text = AppDataRepository.currentMonthName,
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
                onCardClick = { onEditBudgetClick(activePlan) },
                onDeletePlan = {
                    AppDataRepository.deletePlan(activePlan.id)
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
                        else if (isPurseNegative)
                            "-$activeCurrencySymbol ${String.format(Locale.US, "%.2f", kotlin.math.abs(remainingPurse))}"
                        else
                            "$activeCurrencySymbol ${String.format(Locale.US, "%.2f", remainingPurse)}",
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
                        text = "$activeCurrencySymbol ${String.format(Locale.US, "%.2f", totalSpending)}",
                        color = TextWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (effectiveBudget > 0) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "of $activeCurrencySymbol${String.format(Locale.US, "%.0f", effectiveBudget)}",
                            color = TextMuted,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Dynamic Budget Distribution Ratio (Essentials, Desires, Misc, Investments)
            if (effectiveBudget > 0) {
                val rawTotal = (currentPlan?.essentialsBudget ?: 0.0) +
                        (currentPlan?.desiresBudget ?: 0.0) +
                        (currentPlan?.miscellaneousBudget ?: 0.0) +
                        (currentPlan?.investmentsAllocation ?: 0.0)
                val hasCategoryBudgets = rawTotal > 0.0

                val planEssentialsBudget = if (hasCategoryBudgets) (currentPlan?.essentialsBudget ?: 0.0) else effectiveBudget * 0.50
                val planDesiresBudget = if (hasCategoryBudgets) (currentPlan?.desiresBudget ?: 0.0) else effectiveBudget * 0.30
                val planMiscBudget = if (hasCategoryBudgets) (currentPlan?.miscellaneousBudget ?: 0.0) else effectiveBudget * 0.10
                val planInvBudget = if (hasCategoryBudgets) (currentPlan?.investmentsAllocation ?: 0.0) else effectiveBudget * 0.10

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
                        currencySymbol = activeCurrencySymbol
                    )
                    BudgetRatioColumn(
                        label = "Desires",
                        percent = desPercent,
                        amount = planDesiresBudget,
                        dotColor = AccentPink,
                        currencySymbol = activeCurrencySymbol
                    )
                    BudgetRatioColumn(
                        label = "Misc",
                        percent = miscPercent,
                        amount = planMiscBudget,
                        dotColor = AccentPurple,
                        currencySymbol = activeCurrencySymbol
                    )
                    BudgetRatioColumn(
                        label = "Invest",
                        percent = invPercent,
                        amount = planInvBudget,
                        dotColor = AccentCyan,
                        currencySymbol = activeCurrencySymbol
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

        Spacer(modifier = Modifier.height(20.dp))

        // Spending Breakdown Header (With 'All Transactions' replacing 'Manage Budget')
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Spending Breakdown",
                color = TextWhite,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )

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

        Spacer(modifier = Modifier.height(10.dp))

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
            Spacer(modifier = Modifier.height(10.dp))
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Spending Transactions List for Current Period
        val activeExpenses = currentPlan?.let { AppDataRepository.getPlanExpenses(it.id) }
            ?.takeIf { it.isNotEmpty() } ?: AppDataRepository.currentPeriodExpenses

        if (activeExpenses.isEmpty()) {
                CardContainer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    cornerRadius = 16.dp,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(24.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(CardBackgroundHighlight),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "No expenses recorded yet",
                            color = TextWhite,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "Tap the + button below to log your daily expenses or declare a budget to start tracking.",
                            color = TextMuted,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp)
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
                                            .background(if (selectedExpenseIds.isNotEmpty()) AccentPink else CardBackgroundHighlight)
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
                                                tint = if (selectedExpenseIds.isNotEmpty()) TextWhite else TextMuted,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Delete (${selectedExpenseIds.size})",
                                                color = if (selectedExpenseIds.isNotEmpty()) TextWhite else TextMuted,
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
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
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

                    if (activeExpenses.size > 5) {
                        Text(
                            text = "View all ${activeExpenses.size} records in All Transactions",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onAllTransactionsClick() }
                                .padding(vertical = 8.dp)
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

        // 3 Sub-pills (Essentials, Desires, Misc)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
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

            CategorySummaryPill(
                title = "Misc",
                amount = 0.0,
                dotColor = AccentPurple,
                modifier = Modifier.weight(1f)
            )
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
    onCardClick: () -> Unit,
    onDeletePlan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val planCurrency = SupportedCurrencies.all.firstOrNull { it.code == plan.currencyCode }
        ?: AppDataRepository.selectedCurrency
    val planCurrencySymbol = planCurrency.symbol

    // Daily budget balance calculation
    val dailyBalance = AppDataRepository.getPlanDailyBalance(plan.id)
    val dailyAllocated = AppDataRepository.getPlanDailyBudget(plan.id)
    val todaySpent = AppDataRepository.getPlanTodaySpending(plan.id)
    val isNegative = dailyBalance < 0

    val planEssentials = AppDataRepository.getPlanEssentialsSpent(plan.id).takeIf { it > 0 }
        ?: AppDataRepository.currentPeriodEssentialsSpent
    val planDesires = AppDataRepository.getPlanDesiresSpent(plan.id).takeIf { it > 0 }
        ?: AppDataRepository.currentPeriodDesiresSpent
    val planMiscellaneous = AppDataRepository.getPlanMiscellaneousSpent(plan.id).takeIf { it > 0 }
        ?: AppDataRepository.currentPeriodMiscellaneousSpent

    // 3D Flip state triggered on long-press
    var isFlipped by remember { mutableStateOf(false) }
    val rotationY by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 400),
        label = "planCardFlip"
    )

    CardContainer(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .graphicsLayer {
                this.rotationY = rotationY
                cameraDistance = 14f * density
            }
            .combinedClickable(
                onClick = {
                    if (!isFlipped) onCardClick()
                },
                onLongClick = {
                    isFlipped = true
                }
            ),
        cornerRadius = 20.dp
    ) {
        if (rotationY > 90f) {
            // Reverse Side (Delete Confirmation) - Counter-rotate so content isn't mirrored
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { this.rotationY = 180f }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(AccentPink.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = "Warning",
                        tint = AccentPink,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Delete Budget Plan?",
                    color = TextWhite,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Are you sure you want to delete this budget plan? This action cannot be undone.",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { isFlipped = false },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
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
                            isFlipped = false
                            onDeletePlan()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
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
        } else {
            // Front Side (Normal Plan View)
            Column(modifier = Modifier.fillMaxWidth()) {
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
                                .background(CardBackgroundElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = AccentCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = plan.name,
                                color = TextWhite,
                                fontSize = 16.sp,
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

                Spacer(modifier = Modifier.height(18.dp))

                // Daily budget in Main Active Plan Card
                Text(
                    text = "Daily budget",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    if (isNegative) {
                        Text(
                            text = "-",
                            color = AccentPink,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 3.dp)
                        )
                    }
                    Text(
                        text = "$planCurrencySymbol ",
                        color = if (isNegative) AccentPink else TextSecondary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Light,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                    Text(
                        text = String.format(Locale.US, "%.2f", kotlin.math.abs(dailyBalance)),
                        color = if (isNegative) AccentPink else TextWhite,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Subtitle status for daily spending
                Spacer(modifier = Modifier.height(3.dp))
                if (isNegative) {
                    Text(
                        text = "Exceeded daily budget by $planCurrencySymbol${String.format(Locale.US, "%.2f", kotlin.math.abs(dailyBalance))} (Allocated: $planCurrencySymbol${String.format(Locale.US, "%.2f", dailyAllocated)}/day)",
                        color = AccentPink,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                } else {
                    Text(
                        text = "Allocated: $planCurrencySymbol${String.format(Locale.US, "%.2f", dailyAllocated)} / day • Spent today: $planCurrencySymbol${String.format(Locale.US, "%.2f", todaySpent)}",
                        color = TextMuted,
                        fontSize = 10.sp
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 3 Sub-pills (Essentials, Desires, Misc)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CategorySummaryPill(
                        title = "Essentials",
                        amount = planEssentials,
                        dotColor = AccentOrange,
                        currencySymbol = planCurrencySymbol,
                        modifier = Modifier.weight(1f)
                    )

                    CategorySummaryPill(
                        title = "Desires",
                        amount = planDesires,
                        dotColor = AccentPink,
                        currencySymbol = planCurrencySymbol,
                        modifier = Modifier.weight(1f)
                    )

                    CategorySummaryPill(
                        title = "Misc",
                        amount = planMiscellaneous,
                        dotColor = AccentPurple,
                        currencySymbol = planCurrencySymbol,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Footer of card with active plan and long press tip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Active budget plan",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )

                    Text(
                        text = "Press & hold to delete",
                        color = TextMuted,
                        fontSize = 10.sp
                    )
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
    currencySymbol: String = AppDataRepository.currencySymbol
) {
    val displayTitle = if (title.equals("Miscellaneous", ignoreCase = true)) "Misc" else title

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(CardBackgroundHighlight)
            .padding(horizontal = 8.dp, vertical = 8.dp)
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
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "$currencySymbol ${String.format(Locale.US, "%.2f", amount)}",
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
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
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
            text = "$currencySymbol${String.format(Locale.US, "%,.0f", amount)}",
            color = TextMuted,
            fontSize = 10.sp,
            modifier = Modifier.padding(start = 9.dp)
        )
    }
}
