package com.example.mlogger.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mlogger.data.AnalyticsTimeframe
import com.example.mlogger.data.AppDataRepository
import com.example.mlogger.data.ExpenseCategory
import com.example.mlogger.data.PlanType
import com.example.mlogger.ui.components.BottomNavBar
import com.example.mlogger.ui.components.BudgetPaceRow
import com.example.mlogger.ui.components.CardContainer
import com.example.mlogger.ui.components.CategoryDot
import com.example.mlogger.ui.components.InvestmentsDistributionChart
import com.example.mlogger.ui.components.MonthlyCategoryChart
import com.example.mlogger.ui.components.NavigationTab
import com.example.mlogger.ui.components.ScreenHeader
import com.example.mlogger.ui.components.SegmentedTabs
import com.example.mlogger.ui.components.SpentVsInvestedOverviewCard
import com.example.mlogger.ui.theme.AccentCyan
import com.example.mlogger.ui.theme.AccentOrange
import com.example.mlogger.ui.theme.AccentPink
import com.example.mlogger.ui.theme.AccentPurple
import com.example.mlogger.ui.theme.CardBackgroundHighlight
import com.example.mlogger.ui.theme.DarkBackground
import com.example.mlogger.ui.theme.DividerColor
import com.example.mlogger.ui.theme.MLoggerTheme
import com.example.mlogger.ui.theme.TextMuted
import com.example.mlogger.ui.theme.TextSecondary
import com.example.mlogger.ui.theme.TextWhite
import java.util.Locale

@Preview(showBackground = true, backgroundColor = 0xFF15151B)
@Composable
fun AnalyticsScreenPreview() {
    MLoggerTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkBackground)
        ) {
            AnalyticsScreen()
            BottomNavBar(
                selectedTab = NavigationTab.ANALYTICS,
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
fun AnalyticsScreen(
    modifier: Modifier = Modifier
) {
    var selectedTimeframe by remember { mutableStateOf(AnalyticsTimeframe.MONTHLY) }
    var dayOffset by remember { mutableIntStateOf(0) }
    var monthOffset by remember { mutableIntStateOf(0) }
    var yearOffset by remember { mutableIntStateOf(0) }

    val scrollState = rememberScrollState()

    // Period Navigation Label & Boundaries
    val periodLabel = remember(selectedTimeframe, dayOffset, monthOffset, yearOffset) {
        AppDataRepository.getPeriodLabel(selectedTimeframe, dayOffset, monthOffset, yearOffset)
    }
    val canGoNext = when (selectedTimeframe) {
        AnalyticsTimeframe.DAILY -> dayOffset < 0
        AnalyticsTimeframe.MONTHLY -> monthOffset < 0
        AnalyticsTimeframe.YEARLY -> yearOffset < 0
    }

    // Dynamic Period-Filtered Expenses & Investments
    val expensesSnapshot = AppDataRepository.expenses.toList()
    val investmentsSnapshot = AppDataRepository.investments.toList()

    val periodExpenses = remember(
        selectedTimeframe,
        dayOffset,
        monthOffset,
        yearOffset,
        expensesSnapshot
    ) {
        AppDataRepository.getPeriodExpenses(selectedTimeframe, dayOffset, monthOffset, yearOffset)
    }

    val periodInvestments = remember(
        selectedTimeframe,
        dayOffset,
        monthOffset,
        yearOffset,
        investmentsSnapshot
    ) {
        AppDataRepository.getPeriodInvestments(selectedTimeframe, dayOffset, monthOffset, yearOffset)
    }

    // Period-Specific Amounts
    val periodSpent = remember(periodExpenses) {
        periodExpenses.filter { it.category != ExpenseCategory.INVESTMENTS }.sumOf { it.amount }
    }
    val periodInvested = remember(periodInvestments, periodExpenses) {
        periodInvestments.sumOf { it.amount } +
                periodExpenses.filter { it.category == ExpenseCategory.INVESTMENTS }.sumOf { it.amount }
    }
    val periodTotal = periodSpent + periodInvested

    val periodEssentials = remember(periodExpenses) {
        periodExpenses.filter { it.category == ExpenseCategory.ESSENTIALS }.sumOf { it.amount }
    }
    val periodDesires = remember(periodExpenses) {
        periodExpenses.filter { it.category == ExpenseCategory.DESIRES }.sumOf { it.amount }
    }
    val periodMisc = remember(periodExpenses) {
        periodExpenses.filter { it.category == ExpenseCategory.MISCELLANEOUS }.sumOf { it.amount }
    }

    // Overall Investment Portfolio Metrics & Breakdown
    val portfolioMetrics = remember(investmentsSnapshot, expensesSnapshot) {
        AppDataRepository.getPortfolioMetrics()
    }
    val investmentTypeBreakdowns = remember(investmentsSnapshot, expensesSnapshot) {
        val breakdowns = AppDataRepository.getInvestmentsByType()
        breakdowns.map {
            com.example.mlogger.ui.components.InvestmentTypeBreakdown(
                type = it.type,
                totalAmount = it.totalAmount,
                percentage = it.percentage
            )
        }
    }

    // Subcategory breakdowns for the selected period
    val essentialsItems = remember(periodExpenses) {
        AppDataRepository.getSubcategorySpending(ExpenseCategory.ESSENTIALS, periodExpenses)
    }
    val desiresItems = remember(periodExpenses) {
        AppDataRepository.getSubcategorySpending(ExpenseCategory.DESIRES, periodExpenses)
    }
    val miscellaneousItems = remember(periodExpenses) {
        AppDataRepository.getSubcategorySpending(ExpenseCategory.MISCELLANEOUS, periodExpenses)
    }
    val investmentItems = remember(periodInvestments, periodExpenses, AppDataRepository.investments.size) {
        val items = AppDataRepository.getInvestmentBreakdown(periodInvestments, periodExpenses)
        if (items.isNotEmpty()) items else AppDataRepository.getInvestmentBreakdown()
    }

    val configuration = LocalConfiguration.current
    val isWideScreen = configuration.screenWidthDp >= 720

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
            // Screen Header
            ScreenHeader(
                title = "Analytics",
                subtitle = "Consistent financial flow: Daily, Monthly, and Yearly"
            )

            Spacer(modifier = Modifier.height(6.dp))

            // 1. Top Money Allocation Overview Card (Spent Money vs. Wealth Investments)
            val overviewTitle = when (selectedTimeframe) {
                AnalyticsTimeframe.DAILY -> "Daily Money Allocation"
                AnalyticsTimeframe.MONTHLY -> "Monthly Money Allocation"
                AnalyticsTimeframe.YEARLY -> "Yearly Money Allocation"
            }
            val overviewSubtitle = when (selectedTimeframe) {
                AnalyticsTimeframe.DAILY -> "Spent vs. Invested for $periodLabel"
                AnalyticsTimeframe.MONTHLY -> "Spent on Consumption vs. Invested in Wealth"
                AnalyticsTimeframe.YEARLY -> "Annual Consumption vs. Annual Wealth Invested"
            }
            SpentVsInvestedOverviewCard(
                spentAmount = periodSpent,
                investedAmount = periodInvested,
                currencySymbol = AppDataRepository.currencySymbol,
                title = overviewTitle,
                subtitle = overviewSubtitle,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Timeframe Selector Tabs (Daily, Monthly, Yearly)
            SegmentedTabs(
                items = listOf("Daily", "Monthly", "Yearly"),
                selectedIndex = selectedTimeframe.ordinal,
                onSelectIndex = { index ->
                    selectedTimeframe = AnalyticsTimeframe.entries[index]
                    dayOffset = 0
                    monthOffset = 0
                    yearOffset = 0
                },
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Period Navigation Row
            PeriodNavigatorRow(
                periodLabel = periodLabel,
                canGoNext = canGoNext,
                onPrevious = {
                    when (selectedTimeframe) {
                        AnalyticsTimeframe.DAILY -> dayOffset--
                        AnalyticsTimeframe.MONTHLY -> monthOffset--
                        AnalyticsTimeframe.YEARLY -> yearOffset--
                    }
                },
                onNext = {
                    when (selectedTimeframe) {
                        AnalyticsTimeframe.DAILY -> if (dayOffset < 0) dayOffset++
                        AnalyticsTimeframe.MONTHLY -> if (monthOffset < 0) monthOffset++
                        AnalyticsTimeframe.YEARLY -> if (yearOffset < 0) yearOffset++
                    }
                }
            )

            Spacer(modifier = Modifier.height(14.dp))

            // 2. Dynamic Financial Flow Chart Card (Consistent 4-Pillar Layout)
            CardContainer(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                cornerRadius = 18.dp
            ) {
                // Header of Expenses & Investments Card
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
                        Text(
                            text = when (selectedTimeframe) {
                                AnalyticsTimeframe.DAILY -> "Daily activity (Spending + Investments)"
                                AnalyticsTimeframe.MONTHLY -> "Monthly distribution (Spending & Assets)"
                                AnalyticsTimeframe.YEARLY -> "Yearly distribution (Spending & Assets)"
                            },
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${AppDataRepository.currencySymbol}${String.format(Locale.US, "%,.2f", periodTotal)}",
                            color = TextWhite,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    val rightPillText = when (selectedTimeframe) {
                        AnalyticsTimeframe.DAILY -> "${AppDataRepository.currencyCode} / day"
                        AnalyticsTimeframe.MONTHLY -> "${AppDataRepository.currencyCode} / month"
                        AnalyticsTimeframe.YEARLY -> "${AppDataRepository.currencyCode} / year"
                    }
                    Text(
                        text = rightPillText,
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // The Unified 4-Pillar Category & Investment Chart
                MonthlyCategoryChart(
                    essentialsAmount = periodEssentials,
                    desiresAmount = periodDesires,
                    miscellaneousAmount = periodMisc,
                    investmentsAmount = periodInvested,
                    subtitle = when (selectedTimeframe) {
                        AnalyticsTimeframe.DAILY -> "${AppDataRepository.currencyCode} breakdown on $periodLabel"
                        AnalyticsTimeframe.MONTHLY -> "${AppDataRepository.currencyCode} breakdown in $periodLabel"
                        AnalyticsTimeframe.YEARLY -> "${AppDataRepository.currencyCode} breakdown for $periodLabel"
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = when (selectedTimeframe) {
                        AnalyticsTimeframe.DAILY -> "Daily distribution across Essentials, Desires, Misc & Investments."
                        AnalyticsTimeframe.MONTHLY -> "Real spending proportions across Essentials, Desires, Misc & Investments."
                        AnalyticsTimeframe.YEARLY -> "Full-year spending and wealth allocation across all categories."
                    },
                    color = TextMuted,
                    fontSize = 11.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 3. Budget Pace Card (Consistent across Daily, Monthly, Yearly)
            CardContainer(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                cornerRadius = 16.dp
            ) {
                val paceTitle = when (selectedTimeframe) {
                    AnalyticsTimeframe.DAILY -> "Daily budget pace"
                    AnalyticsTimeframe.MONTHLY -> "Monthly budget pace"
                    AnalyticsTimeframe.YEARLY -> "Yearly budget pace"
                }
                Text(
                    text = paceTitle,
                    color = TextWhite,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(12.dp))

                val targetBudget = when (selectedTimeframe) {
                    AnalyticsTimeframe.DAILY -> AppDataRepository.dailyBudget.takeIf { it > 0 }
                        ?: ((AppDataRepository.monthlyBudget ?: 300.0) / 30.0)
                    AnalyticsTimeframe.MONTHLY -> AppDataRepository.activePlan?.initialPurse
                        ?: AppDataRepository.monthlyBudget ?: 400.0
                    AnalyticsTimeframe.YEARLY -> (AppDataRepository.activePlan?.initialPurse
                        ?: AppDataRepository.monthlyBudget ?: 400.0) *
                            (if (AppDataRepository.activePlan?.planType == PlanType.YEARLY) 1.0 else 12.0)
                }
                val paceMax = maxOf(
                    20.0,
                    targetBudget / 4.0,
                    periodEssentials,
                    periodDesires,
                    periodMisc,
                    periodInvested
                )

                BudgetPaceRow(
                    categoryName = "Essentials",
                    amount = periodEssentials,
                    maxAmount = paceMax,
                    barColor = AccentOrange
                )
                BudgetPaceRow(
                    categoryName = "Desires",
                    amount = periodDesires,
                    maxAmount = paceMax,
                    barColor = AccentPink
                )
                BudgetPaceRow(
                    categoryName = "Miscellaneous",
                    amount = periodMisc,
                    maxAmount = paceMax,
                    barColor = AccentPurple
                )
                BudgetPaceRow(
                    categoryName = "Investments",
                    amount = periodInvested,
                    maxAmount = paceMax,
                    barColor = AccentCyan
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 4. Investments Portfolio Integration (Allocation, Performance, and Trends)
            InvestmentsDistributionChart(
                items = investmentTypeBreakdowns,
                totalInvested = portfolioMetrics.totalInvested,
                currencySymbol = AppDataRepository.currencySymbol,
                title = "Investments Portfolio by Type",
                subtitle = when (selectedTimeframe) {
                    AnalyticsTimeframe.DAILY -> "Asset allocation & active wealth holdings"
                    AnalyticsTimeframe.MONTHLY -> "Distribution across assets & wealth instruments"
                    AnalyticsTimeframe.YEARLY -> "Annual portfolio allocation & growth trajectory"
                },
                expectedReturns = portfolioMetrics.totalGain,
                averageReturnRate = portfolioMetrics.averageReturnRate,
                activeAssetsCount = portfolioMetrics.activeAssetsCount,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            // 5. Category Breakdown Section
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Detailed Category Breakdown",
                    color = TextWhite,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = AppDataRepository.currencyCode,
                    color = TextMuted,
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            val hasBreakdownData = essentialsItems.isNotEmpty() || desiresItems.isNotEmpty() ||
                    miscellaneousItems.isNotEmpty() || investmentItems.isNotEmpty()

            if (!hasBreakdownData) {
                CardContainer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    cornerRadius = 14.dp,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp)
                ) {
                    Text(
                        text = "No category spending or investments recorded for this period",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                // Detailed Category Groups
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (isWideScreen) {
                        val groups = buildList<@Composable () -> Unit> {
                            if (essentialsItems.isNotEmpty()) add {
                                AnalyticsCategoryGroup(
                                    title = "Essentials",
                                    amount = periodEssentials,
                                    dotColor = AccentOrange,
                                    items = essentialsItems
                                )
                            }
                            if (desiresItems.isNotEmpty()) add {
                                AnalyticsCategoryGroup(
                                    title = "Desires",
                                    amount = periodDesires,
                                    dotColor = AccentPink,
                                    items = desiresItems
                                )
                            }
                            if (miscellaneousItems.isNotEmpty()) add {
                                AnalyticsCategoryGroup(
                                    title = "Miscellaneous",
                                    amount = periodMisc,
                                    dotColor = AccentPurple,
                                    items = miscellaneousItems
                                )
                            }
                            if (investmentItems.isNotEmpty()) add {
                                val invAmount = if (periodInvested > 0) periodInvested else portfolioMetrics.totalInvested
                                AnalyticsCategoryGroup(
                                    title = "Investments • Portfolio",
                                    amount = invAmount,
                                    dotColor = AccentCyan,
                                    items = investmentItems
                                )
                            }
                        }
                        val chunked = groups.chunked(2)
                        chunked.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                pair.forEach { groupComposable ->
                                    Box(modifier = Modifier.weight(1f)) {
                                        groupComposable()
                                    }
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        if (essentialsItems.isNotEmpty()) {
                            AnalyticsCategoryGroup(
                                title = "Essentials",
                                amount = periodEssentials,
                                dotColor = AccentOrange,
                                items = essentialsItems
                            )
                        }

                        if (desiresItems.isNotEmpty()) {
                            AnalyticsCategoryGroup(
                                title = "Desires",
                                amount = periodDesires,
                                dotColor = AccentPink,
                                items = desiresItems
                            )
                        }

                        if (miscellaneousItems.isNotEmpty()) {
                            AnalyticsCategoryGroup(
                                title = "Miscellaneous",
                                amount = periodMisc,
                                dotColor = AccentPurple,
                                items = miscellaneousItems
                            )
                        }

                        if (investmentItems.isNotEmpty()) {
                            val invAmount = if (periodInvested > 0) periodInvested else portfolioMetrics.totalInvested
                            AnalyticsCategoryGroup(
                                title = "Investments • Portfolio",
                                amount = invAmount,
                                dotColor = AccentCyan,
                                items = investmentItems
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PeriodNavigatorRow(
    periodLabel: String,
    canGoNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(CardBackgroundHighlight)
                .clickable { onPrevious() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Previous period",
                tint = TextWhite,
                modifier = Modifier.size(20.dp)
            )
        }

        Text(
            text = periodLabel,
            color = TextWhite,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )

        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (canGoNext) CardBackgroundHighlight else CardBackgroundHighlight.copy(alpha = 0.3f))
                .clickable(enabled = canGoNext) { onNext() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Next period",
                tint = if (canGoNext) TextWhite else TextMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun AnalyticsCategoryGroup(
    title: String,
    amount: Double,
    dotColor: Color,
    items: List<Pair<String, Double>>,
    modifier: Modifier = Modifier
) {
    CardContainer(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 14.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryDot(color = dotColor)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    color = TextWhite,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = "${AppDataRepository.currencySymbol}${String.format(Locale.US, "%,.2f", amount)}",
                color = TextWhite,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(DividerColor)
        )

        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { (subName, subAmount) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = subName,
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "${AppDataRepository.currencySymbol}${String.format(Locale.US, "%,.2f", subAmount)}",
                        color = TextWhite,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}
