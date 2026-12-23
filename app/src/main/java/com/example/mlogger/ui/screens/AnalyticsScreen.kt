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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.mlogger.data.CurrencyFormatter
import com.example.mlogger.data.ExpenseCategory
import com.example.mlogger.data.SubcategoryTooltipEntry
import com.example.mlogger.ui.components.BottomNavBar
import com.example.mlogger.ui.components.CardContainer
import com.example.mlogger.ui.components.CategoryDot
import com.example.mlogger.ui.components.InvestmentsDistributionChart
import com.example.mlogger.ui.components.MonthlyCategoryChart
import com.example.mlogger.ui.components.NavigationTab
import com.example.mlogger.ui.components.ScreenHeader
import com.example.mlogger.ui.components.SegmentedTabs
import com.example.mlogger.ui.components.SpentVsInvestedOverviewCard
import com.example.mlogger.ui.components.WeeklyBarChart
import com.example.mlogger.ui.components.YearlyQuarterlyChart
import com.example.mlogger.ui.theme.AccentCyan
import com.example.mlogger.ui.theme.AccentGreen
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
    val dateTick = AppDataRepository.dateRefreshTick

    // Period Navigation Label & Boundaries
    val periodLabel = remember(selectedTimeframe, dayOffset, monthOffset, yearOffset, dateTick) {
        AppDataRepository.getPeriodLabel(selectedTimeframe, dayOffset, monthOffset, yearOffset)
    }
    val canGoNext = when (selectedTimeframe) {
        AnalyticsTimeframe.DAILY -> dayOffset < 0
        AnalyticsTimeframe.MONTHLY -> monthOffset < 0
        AnalyticsTimeframe.YEARLY -> yearOffset < 0
    }

    // Dynamic Period-Filtered Expenses & Investments (capped at current date)
    val referenceDay = remember(dateTick) { AppDataRepository.currentEpochDay() }
    val expensesSnapshot = AppDataRepository.expenses.toList()
    val investmentsSnapshot = AppDataRepository.investments.toList()

    val periodExpenses = remember(
        selectedTimeframe,
        dayOffset,
        monthOffset,
        yearOffset,
        expensesSnapshot,
        referenceDay
    ) {
        AppDataRepository.getPeriodExpenses(
            timeframe = selectedTimeframe,
            dayOffset = dayOffset,
            monthOffset = monthOffset,
            yearOffset = yearOffset,
            referenceDay = referenceDay
        )
    }

    val periodInvestments = remember(
        selectedTimeframe,
        dayOffset,
        monthOffset,
        yearOffset,
        investmentsSnapshot,
        referenceDay
    ) {
        AppDataRepository.getPeriodInvestments(
            timeframe = selectedTimeframe,
            dayOffset = dayOffset,
            monthOffset = monthOffset,
            yearOffset = yearOffset,
            referenceDay = referenceDay
        )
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

    // Overall Financial Picture & Charts (Only up to current date; future transactions & subscriptions excluded)
    val upToDateInvestments = remember(investmentsSnapshot, referenceDay) {
        AppDataRepository.getInvestmentsUpTo(referenceDay)
    }
    val upToDateInvestmentExpenses = remember(expensesSnapshot, referenceDay) {
        AppDataRepository.getInvestmentExpensesUpTo(referenceDay)
    }
    val portfolioMetrics = remember(upToDateInvestments, upToDateInvestmentExpenses) {
        AppDataRepository.getPortfolioMetrics(upToDateInvestments, upToDateInvestmentExpenses)
    }
    val lifetimeSpent = remember(expensesSnapshot, referenceDay) {
        AppDataRepository.getSpentUpTo(referenceDay)
    }
    val lifetimeInvested = portfolioMetrics.totalInvested
    val lifetimeCombined = lifetimeSpent + lifetimeInvested
    val weeklyCombined = remember(expensesSnapshot, investmentsSnapshot, referenceDay) {
        AppDataRepository.getWeeklySpending(referenceDay)
    }
    val yearlyCombined = remember(expensesSnapshot, investmentsSnapshot, referenceDay) {
        AppDataRepository.getYearlySpending(referenceDay)
    }

    val investmentTypeBreakdowns = remember(upToDateInvestments, upToDateInvestmentExpenses) {
        val breakdowns = AppDataRepository.getInvestmentsByType(upToDateInvestments, upToDateInvestmentExpenses)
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
    val periodInvestmentBreakdown = remember(periodInvestments, periodExpenses) {
        AppDataRepository.getInvestmentBreakdown(periodInvestments, periodExpenses)
    }
    val investmentItems = remember(periodInvestmentBreakdown, upToDateInvestments, upToDateInvestmentExpenses) {
        if (periodInvestmentBreakdown.isNotEmpty()) periodInvestmentBreakdown
        else AppDataRepository.getInvestmentBreakdown(upToDateInvestments, upToDateInvestmentExpenses)
    }
    val periodSpentSubcategories = remember(essentialsItems, desiresItems, miscellaneousItems) {
        buildList {
            essentialsItems.forEach { (name, amt) -> add(SubcategoryTooltipEntry(name, amt, ExpenseCategory.ESSENTIALS)) }
            desiresItems.forEach { (name, amt) -> add(SubcategoryTooltipEntry(name, amt, ExpenseCategory.DESIRES)) }
            miscellaneousItems.forEach { (name, amt) -> add(SubcategoryTooltipEntry(name, amt, ExpenseCategory.MISCELLANEOUS)) }
        }.sortedByDescending { it.amount }
    }
    val monthlySubcategoryBreakdowns = remember(
        essentialsItems,
        desiresItems,
        miscellaneousItems,
        periodInvestmentBreakdown
    ) {
        mapOf(
            ExpenseCategory.ESSENTIALS to essentialsItems,
            ExpenseCategory.DESIRES to desiresItems,
            ExpenseCategory.MISCELLANEOUS to miscellaneousItems,
            ExpenseCategory.INVESTMENTS to periodInvestmentBreakdown
        )
    }
    val weeklySubcategories = remember(expensesSnapshot, investmentsSnapshot, referenceDay) {
        AppDataRepository.getWeeklySubcategoryBreakdown(referenceDay)
    }
    val yearlySubcategories = remember(expensesSnapshot, investmentsSnapshot, referenceDay) {
        AppDataRepository.getYearlySubcategoryBreakdown(referenceDay)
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
                AnalyticsTimeframe.DAILY -> "Daily Combined Spending"
                AnalyticsTimeframe.MONTHLY -> "Monthly Combined Spending"
                AnalyticsTimeframe.YEARLY -> "Yearly Combined Spending"
            }
            val overviewSubtitle = when (selectedTimeframe) {
                AnalyticsTimeframe.DAILY -> "Spending + Investments for $periodLabel"
                AnalyticsTimeframe.MONTHLY -> "Spending + Investments in $periodLabel"
                AnalyticsTimeframe.YEARLY -> "Annual Spending + Wealth Invested"
            }
            SpentVsInvestedOverviewCard(
                spentAmount = periodSpent,
                investedAmount = periodInvested,
                currencySymbol = AppDataRepository.currencySymbol,
                title = overviewTitle,
                subtitle = overviewSubtitle,
                spentSubcategories = periodSpentSubcategories,
                investedSubcategories = periodInvestmentBreakdown,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Overall All-Time Combined Financial Picture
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
                    Column {
                        Text(
                            text = "Overall investments Picture",
                            color = TextWhite,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "All-time spending & investments combined",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    Text(
                        text = CurrencyFormatter.formatAmount(
                            lifetimeCombined,
                            AppDataRepository.currencySymbol,
                            currencyCode = AppDataRepository.currencyCode
                        ),
                        color = AccentGreen,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(CardBackgroundHighlight)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(text = "Total Spending", color = TextMuted, fontSize = 10.sp)
                        Text(
                            text = CurrencyFormatter.formatAmount(
                                lifetimeSpent,
                                AppDataRepository.currencySymbol,
                                currencyCode = AppDataRepository.currencyCode
                            ),
                            color = TextWhite,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "Total Invested", color = TextMuted, fontSize = 10.sp)
                        Text(
                            text = CurrencyFormatter.formatAmount(
                                lifetimeInvested,
                                AppDataRepository.currencySymbol,
                                currencyCode = AppDataRepository.currencyCode
                            ),
                            color = AccentCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(text = "Est. Portfolio Value", color = TextMuted, fontSize = 10.sp)
                        Text(
                            text = CurrencyFormatter.formatAmount(
                                portfolioMetrics.expectedMaturityValue,
                                AppDataRepository.currencySymbol,
                                currencyCode = AppDataRepository.currencyCode
                            ),
                            color = AccentGreen,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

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
                            text = CurrencyFormatter.formatAmount(
                                periodTotal,
                                AppDataRepository.currencySymbol,
                                currencyCode = AppDataRepository.currencyCode
                            ),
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
                    },
                    subcategoryBreakdowns = monthlySubcategoryBreakdowns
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

            // 3. Combined Trend Chart (Spending + Investments over Weekdays or Quarters)
            CardContainer(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                cornerRadius = 18.dp
            ) {
                Text(
                    text = if (selectedTimeframe == AnalyticsTimeframe.YEARLY) {
                        "Quarterly Flow (Spending + Investments)"
                    } else {
                        "Weekly Flow (Spending + Investments)"
                    },
                    color = TextWhite,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (selectedTimeframe == AnalyticsTimeframe.YEARLY) {
                        "Combined spending & investments across quarters"
                    } else {
                        "Combined amortized spending & investments by weekday"
                    },
                    color = TextSecondary,
                    fontSize = 11.sp
                )
                Spacer(modifier = Modifier.height(14.dp))

                if (selectedTimeframe == AnalyticsTimeframe.YEARLY) {
                    val maxQ = yearlyCombined.maxOfOrNull { it.amount + it.investments } ?: 100.0
                    YearlyQuarterlyChart(
                        quarters = yearlyCombined,
                        maxQuarterAmount = maxOf(maxQ, 100.0),
                        subcategoryBreakdowns = yearlySubcategories
                    )
                } else {
                    val maxDay = weeklyCombined.maxOfOrNull {
                        it.essentials + it.desires + it.miscellaneous + it.investments
                    } ?: 60.0
                    WeeklyBarChart(
                        days = weeklyCombined,
                        maxAmount = maxOf(maxDay, 60.0),
                        subcategoryBreakdowns = weeklySubcategories
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (selectedTimeframe == AnalyticsTimeframe.YEARLY) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CategoryDot(color = AccentOrange, size = 6.dp)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Spending", color = TextSecondary, fontSize = 10.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CategoryDot(color = AccentCyan, size = 6.dp)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Investments", color = TextSecondary, fontSize = 10.sp)
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CategoryDot(color = AccentOrange, size = 6.dp)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Essentials", color = TextSecondary, fontSize = 10.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CategoryDot(color = AccentPink, size = 6.dp)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Desires", color = TextSecondary, fontSize = 10.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CategoryDot(color = AccentPurple, size = 6.dp)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Misc", color = TextSecondary, fontSize = 10.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CategoryDot(color = AccentCyan, size = 6.dp)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Investments", color = TextSecondary, fontSize = 10.sp)
                        }
                    }
                }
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
                text = CurrencyFormatter.formatAmount(
                    amount,
                    AppDataRepository.currencySymbol,
                    currencyCode = AppDataRepository.currencyCode
                ),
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
                        text = CurrencyFormatter.formatAmount(
                            subAmount,
                            AppDataRepository.currencySymbol,
                            currencyCode = AppDataRepository.currencyCode
                        ),
                        color = TextWhite,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}
