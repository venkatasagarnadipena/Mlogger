package com.example.mlogger

import com.example.mlogger.data.AppDataRepository
import com.example.mlogger.data.BillingCycle
import com.example.mlogger.data.ExpenseCategory
import com.example.mlogger.data.ExpenseItem
import com.example.mlogger.data.InvestmentType
import com.example.mlogger.data.Plan
import com.example.mlogger.data.PlanType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Calendar

class ExpenseAmortizationTest {

    @Before
    fun setUp() {
        AppDataRepository.plans.clear()
        AppDataRepository.expenses.clear()
        AppDataRepository.investments.clear()
        AppDataRepository.pendingExtractedTransactions.clear()
        AppDataRepository.customSubcategories.clear()
    }

    @After
    fun tearDown() {
        AppDataRepository.plans.clear()
        AppDataRepository.expenses.clear()
        AppDataRepository.investments.clear()
        AppDataRepository.pendingExtractedTransactions.clear()
        AppDataRepository.customSubcategories.clear()
    }

    @Test
    fun testOneTimeExpenseRemainsSingleDayDeduction() {
        val decPlan = Plan(
            id = "plan_dec",
            name = "December Plan",
            initialPurse = 3100.0,
            remainingPurse = 3100.0,
            essentialsBudget = 1550.0,
            desiresBudget = 930.0,
            investmentsAllocation = 310.0,
            miscellaneousBudget = 310.0,
            isActive = true,
            planType = PlanType.MONTHLY,
            targetMonth = "December",
            targetYear = 2026,
            currencyCode = "INR"
        )
        AppDataRepository.plans.add(decPlan)

        AppDataRepository.addExpense(
            category = ExpenseCategory.ESSENTIALS,
            subcategory = "Groceries",
            amount = 250.0,
            date = "Dec 1, 2026",
            merchant = "",
            note = "Daily groceries",
            paymentMethod = "UPI / QR",
            timestamp = "9:00 AM",
            billingCycle = BillingCycle.ONE_TIME
        )

        val saved = AppDataRepository.expenses.first()
        assertFalse(saved.isAmortized)
        assertEquals(1, saved.coverageDays)
        assertNull(AppDataRepository.getExpenseValidityInfo(saved))

        val dec1 = AppDataRepository.toEpochDay(2026, Calendar.DECEMBER, 1)
        val dec2 = AppDataRepository.toEpochDay(2026, Calendar.DECEMBER, 2)

        assertEquals(250.0, AppDataRepository.getPlanTodaySpending(decPlan.id, dec1), 0.001)
        assertEquals(0.0, AppDataRepository.getPlanTodaySpending(decPlan.id, dec2), 0.001)
        assertEquals(250.0, AppDataRepository.getPlanTotalSpending(decPlan.id), 0.001)
        assertEquals(-150.0, AppDataRepository.getPlanDailyBalance(decPlan.id, dec1), 0.001)
    }

    @Test
    fun testYearlySubscriptionAmortizesAcrossDaysAndMonthlyPlans() {
        val decPlan = Plan(
            id = "plan_dec_2026",
            name = "December Plan",
            initialPurse = 31000.0, // 1000/day
            remainingPurse = 31000.0,
            essentialsBudget = 15500.0,
            desiresBudget = 9300.0,
            investmentsAllocation = 3100.0,
            miscellaneousBudget = 3100.0,
            isActive = true,
            planType = PlanType.MONTHLY,
            targetMonth = "December",
            targetYear = 2026,
            currencyCode = "INR"
        )
        val janPlan = Plan(
            id = "plan_jan_2027",
            name = "January Plan",
            initialPurse = 31000.0,
            remainingPurse = 31000.0,
            essentialsBudget = 15500.0,
            desiresBudget = 9300.0,
            investmentsAllocation = 3100.0,
            miscellaneousBudget = 3100.0,
            isActive = false,
            planType = PlanType.MONTHLY,
            targetMonth = "January",
            targetYear = 2027,
            currencyCode = "INR"
        )
        val febPlan = janPlan.copy(
            id = "plan_feb_2027",
            name = "February Plan",
            initialPurse = 28000.0,
            remainingPurse = 28000.0,
            targetMonth = "February",
            targetYear = 2027
        )
        AppDataRepository.plans.addAll(listOf(decPlan, janPlan, febPlan))

        AppDataRepository.addExpense(
            category = ExpenseCategory.DESIRES,
            subcategory = "Entertainment",
            amount = 3650.0,
            date = "Dec 1, 2026",
            merchant = "",
            note = "Annual Streaming Subscription",
            paymentMethod = "Credit card",
            timestamp = "10:15 AM",
            billingCycle = BillingCycle.YEARLY
        )

        assertEquals(1, AppDataRepository.expenses.size)
        val sub = AppDataRepository.expenses.first()
        assertTrue(sub.isAmortized)
        assertEquals(365, sub.coverageDays)
        assertEquals("Nov 30, 2027", sub.validUntil)
        assertEquals(10.0, AppDataRepository.getExpenseDailyRate(sub), 0.001)

        val dec1 = AppDataRepository.toEpochDay(2026, Calendar.DECEMBER, 1)
        val dec2 = AppDataRepository.toEpochDay(2026, Calendar.DECEMBER, 2)

        // Daily spending only deducts ₹10/day, keeping dailyBalance positive (₹990)
        assertEquals(10.0, AppDataRepository.getPlanTodaySpending(decPlan.id, dec1), 0.001)
        assertEquals(990.0, AppDataRepository.getPlanDailyBalance(decPlan.id, dec1), 0.001)
        assertEquals(10.0, AppDataRepository.getPlanTodaySpending(decPlan.id, dec2), 0.001)

        // Monthly plan purses deduct only the overlapping month's share
        assertEquals(310.0, AppDataRepository.getPlanTotalSpending(decPlan.id), 0.001)
        assertEquals(30690.0, AppDataRepository.getPlanRemainingPurse(decPlan.id), 0.001)
        assertEquals(310.0, AppDataRepository.getPlanDesiresSpent(decPlan.id), 0.001)

        // Future months automatically inherit their monthly share from the single entry
        assertEquals(310.0, AppDataRepository.getPlanTotalSpending(janPlan.id), 0.001)
        assertEquals(280.0, AppDataRepository.getPlanTotalSpending(febPlan.id), 0.001)
    }

    @Test
    fun testMonthlySubscriptionSplitsAcrossTwoCalendarMonths() {
        val decPlan = Plan(
            id = "dec",
            name = "Dec",
            initialPurse = 5000.0,
            remainingPurse = 5000.0,
            essentialsBudget = 0.0,
            desiresBudget = 0.0,
            investmentsAllocation = 0.0,
            isActive = true,
            planType = PlanType.MONTHLY,
            targetMonth = "December",
            targetYear = 2026
        )
        val janPlan = decPlan.copy(id = "jan", name = "Jan", targetMonth = "January", targetYear = 2027, isActive = false)
        AppDataRepository.plans.addAll(listOf(decPlan, janPlan))

        // Dec 15, 2026 -> Jan 14, 2027 = 31 days (17 days in Dec, 14 days in Jan)
        AppDataRepository.addExpense(
            category = ExpenseCategory.ESSENTIALS,
            subcategory = "Utilities",
            amount = 3100.0,
            date = "Dec 15, 2026",
            merchant = "",
            note = "Broadband monthly",
            paymentMethod = "UPI / QR",
            billingCycle = BillingCycle.MONTHLY
        )

        val item = AppDataRepository.expenses.first()
        assertEquals(31, item.coverageDays)
        assertEquals("Jan 14, 2027", item.validUntil)

        val decShare = AppDataRepository.getPlanTotalSpending(decPlan.id)
        val janShare = AppDataRepository.getPlanTotalSpending(janPlan.id)
        assertEquals(1700.0, decShare, 0.001)
        assertEquals(1400.0, janShare, 0.001)
        assertEquals(3100.0, decShare + janShare, 0.001)
    }

    @Test
    fun testCustomDurationAndValidityLifecycle() {
        AppDataRepository.addExpense(
            category = ExpenseCategory.ESSENTIALS,
            subcategory = "Utilities",
            amount = 840.0,
            date = "Dec 1, 2026",
            merchant = "",
            note = "84-day recharge",
            paymentMethod = "UPI / QR",
            billingCycle = BillingCycle.CUSTOM,
            coverageDays = 84
        )

        val item = AppDataRepository.expenses.first()
        assertEquals(84, item.coverageDays)
        assertEquals(10.0, AppDataRepository.getExpenseDailyRate(item), 0.001)

        val beforeStart = AppDataRepository.toEpochDay(2026, Calendar.NOVEMBER, 29)
        val onStart = AppDataRepository.toEpochDay(2026, Calendar.DECEMBER, 1)
        val lastDay = onStart + 83
        val afterEnd = onStart + 84

        val infoBefore = AppDataRepository.getExpenseValidityInfo(item, beforeStart)!!
        assertEquals(2, infoBefore.startsInDays)
        assertEquals(84, infoBefore.remainingDays)
        assertFalse(infoBefore.isExpired)

        val infoStart = AppDataRepository.getExpenseValidityInfo(item, onStart)!!
        assertEquals(0, infoStart.startsInDays)
        assertEquals(84, infoStart.remainingDays)
        assertFalse(infoStart.isExpired)

        val infoLast = AppDataRepository.getExpenseValidityInfo(item, lastDay)!!
        assertEquals(1, infoLast.remainingDays)
        assertFalse(infoLast.isExpired)

        val infoExpired = AppDataRepository.getExpenseValidityInfo(item, afterEnd)!!
        assertEquals(0, infoExpired.remainingDays)
        assertTrue(infoExpired.isExpired)
    }

    @Test
    fun testWeeklyAndYearlyAnalyticsDistributeAmortizedAmountsSmoothlyUpToReferenceDate() {
        AppDataRepository.addExpense(
            category = ExpenseCategory.MISCELLANEOUS,
            subcategory = "Maintenance",
            amount = 3650.0,
            date = "Dec 1, 2026",
            merchant = "",
            note = "Annual Insurance",
            paymentMethod = "Bank Transfer",
            billingCycle = BillingCycle.YEARLY
        )

        // When viewed on Dec 2, 2026, only Dec 1 (Tue) and Dec 2 (Wed) are included (future days excluded)
        val dec2 = AppDataRepository.toEpochDay(2026, Calendar.DECEMBER, 2)
        val weeklyDec2 = AppDataRepository.getWeeklySpending(referenceDay = dec2)
        assertEquals(20.0, weeklyDec2.sumOf { it.miscellaneous }, 0.01)
        assertEquals(10.0, weeklyDec2.first { it.dayLabel == "Tue" }.miscellaneous, 0.01)
        assertEquals(10.0, weeklyDec2.first { it.dayLabel == "Wed" }.miscellaneous, 0.01)

        val yearlyDec2 = AppDataRepository.getYearlySpending(referenceDay = dec2)
        assertEquals(20.0, yearlyDec2.sumOf { it.amount }, 0.01)
        assertEquals(20.0, yearlyDec2.first { it.quarterLabel == "Oct-Dec" }.amount, 0.01)
        assertEquals(0.0, yearlyDec2.first { it.quarterLabel == "Jan-Mar" }.amount, 0.01)

        // Once the full year completes (Nov 30, 2027), all 365 days distribute smoothly
        val nov30NextYear = AppDataRepository.toEpochDay(2027, Calendar.NOVEMBER, 30)
        val weeklyFull = AppDataRepository.getWeeklySpending(referenceDay = nov30NextYear)
        assertEquals(3650.0, weeklyFull.sumOf { it.miscellaneous }, 0.01)
        // Dec 1, 2026 is Tuesday; 365 = 52*7 + 1 -> Tuesday has 530, others have 520
        assertEquals(530.0, weeklyFull.first { it.dayLabel == "Tue" }.miscellaneous, 0.01)
        assertEquals(520.0, weeklyFull.first { it.dayLabel == "Mon" }.miscellaneous, 0.01)

        val yearlyFull = AppDataRepository.getYearlySpending(referenceDay = nov30NextYear)
        assertEquals(3650.0, yearlyFull.sumOf { it.amount }, 0.01)
        assertEquals(900.0, yearlyFull.first { it.quarterLabel == "Jan-Mar" }.amount, 0.01)
        assertEquals(910.0, yearlyFull.first { it.quarterLabel == "Apr-Jun" }.amount, 0.01)
        assertEquals(920.0, yearlyFull.first { it.quarterLabel == "Jul-Sep" }.amount, 0.01)
        assertEquals(920.0, yearlyFull.first { it.quarterLabel == "Oct-Dec" }.amount, 0.01)
    }

    @Test
    fun testPeriodExpensesAnalyticsRespectsDailyMonthlyYearlyUpToCurrentDate() {
        val dec1 = "Dec 1, 2026"
        val dec5Epoch = AppDataRepository.toEpochDay(2026, Calendar.DECEMBER, 5)

        // Yearly subscription of ₹3,650 starting Dec 1, 2026
        AppDataRepository.addExpense(
            category = ExpenseCategory.DESIRES,
            subcategory = "Entertainment",
            amount = 3650.0,
            date = dec1,
            merchant = "",
            note = "Annual OTT",
            paymentMethod = "UPI / QR",
            timestamp = "11:00 AM",
            billingCycle = BillingCycle.YEARLY
        )

        val saved = AppDataRepository.expenses.first()
        val expectedDaily = 3650.0 / saved.coverageDays.toDouble()

        // Today (Dec 5) and past days return daily share; tomorrow (dayOffset = 1) is future and excluded
        val dailyDay0 = AppDataRepository.getPeriodExpenses(
            com.example.mlogger.data.AnalyticsTimeframe.DAILY,
            dayOffset = 0,
            referenceDay = dec5Epoch
        )
        val dailyDayMinus1 = AppDataRepository.getPeriodExpenses(
            com.example.mlogger.data.AnalyticsTimeframe.DAILY,
            dayOffset = -1,
            referenceDay = dec5Epoch
        )
        val dailyDay1 = AppDataRepository.getPeriodExpenses(
            com.example.mlogger.data.AnalyticsTimeframe.DAILY,
            dayOffset = 1,
            referenceDay = dec5Epoch
        )
        assertEquals(1, dailyDay0.size)
        assertEquals(1, dailyDayMinus1.size)
        assertTrue(dailyDay1.isEmpty())
        assertEquals(expectedDaily, dailyDay0.first().amount, 0.01)
        assertEquals(expectedDaily, dailyDayMinus1.first().amount, 0.01)

        // Monthly and Yearly views on Dec 5 must only include Dec 1..Dec 5 (5 days), excluding Dec 6..31
        val monthly = AppDataRepository.getPeriodExpenses(
            com.example.mlogger.data.AnalyticsTimeframe.MONTHLY,
            monthOffset = 0,
            referenceDay = dec5Epoch
        )
        assertEquals(1, monthly.size)
        assertEquals(expectedDaily * 5.0, monthly.first().amount, 0.01)

        val yearly = AppDataRepository.getPeriodExpenses(
            com.example.mlogger.data.AnalyticsTimeframe.YEARLY,
            yearOffset = 0,
            referenceDay = dec5Epoch
        )
        assertEquals(1, yearly.size)
        assertEquals(expectedDaily * 5.0, yearly.first().amount, 0.01)
    }

    @Test
    fun testAnalyticsChartsExcludeFutureOneTimeAndSubscriptionEntries() {
        val dec2 = AppDataRepository.toEpochDay(2026, Calendar.DECEMBER, 2)

        // Past/current one-time spending (included)
        AppDataRepository.addExpense(
            category = ExpenseCategory.ESSENTIALS,
            subcategory = "Groceries",
            amount = 500.0,
            date = "Dec 2, 2026",
            merchant = "Store",
            note = "today groceries",
            paymentMethod = "UPI / QR",
            billingCycle = BillingCycle.ONE_TIME
        )
        // Future one-time spending (excluded on Dec 2)
        AppDataRepository.addExpense(
            category = ExpenseCategory.DESIRES,
            subcategory = "Dining",
            amount = 1200.0,
            date = "Dec 15, 2026",
            merchant = "Cafe",
            note = "future dinner",
            paymentMethod = "UPI / QR",
            billingCycle = BillingCycle.ONE_TIME
        )
        // Upcoming subscription starting in the future (excluded on Dec 2)
        AppDataRepository.addExpense(
            category = ExpenseCategory.MISCELLANEOUS,
            subcategory = "General",
            amount = 3100.0,
            date = "Dec 10, 2026",
            merchant = "Club",
            note = "upcoming subscription",
            paymentMethod = "UPI / QR",
            billingCycle = BillingCycle.MONTHLY
        )
        // Current-day investment + future-dated investment
        AppDataRepository.addInvestment(
            name = "Current Stock",
            type = InvestmentType.STOCKS,
            provider = "Zerodha",
            amount = 2000.0,
            rate = 0.0,
            duration = 0,
            startDate = "Dec 2, 2026",
            maturityDate = "",
            maturityValue = 2000.0
        )
        AppDataRepository.addInvestment(
            name = "Future FD",
            type = InvestmentType.FIXED_DEPOSIT,
            provider = "SBI",
            amount = 10000.0,
            rate = 7.0,
            duration = 12,
            startDate = "Dec 20, 2026",
            maturityDate = "Dec 20, 2027",
            maturityValue = 10700.0
        )

        // On Dec 2: only Dec 2 spending (500) and Dec 2 investment (2000) appear
        val monthlyExpDec2 = AppDataRepository.getPeriodExpenses(
            com.example.mlogger.data.AnalyticsTimeframe.MONTHLY,
            monthOffset = 0,
            referenceDay = dec2
        )
        assertEquals(500.0, monthlyExpDec2.sumOf { it.amount }, 0.01)

        val monthlyInvDec2 = AppDataRepository.getPeriodInvestments(
            com.example.mlogger.data.AnalyticsTimeframe.MONTHLY,
            monthOffset = 0,
            referenceDay = dec2
        )
        assertEquals(1, monthlyInvDec2.size)
        assertEquals(2000.0, monthlyInvDec2.sumOf { it.amount }, 0.01)

        val weeklyDec2 = AppDataRepository.getWeeklySpending(referenceDay = dec2)
        assertEquals(500.0, weeklyDec2.sumOf { it.essentials + it.desires + it.miscellaneous }, 0.01)
        assertEquals(2000.0, weeklyDec2.sumOf { it.investments }, 0.01)

        val yearlyDec2 = AppDataRepository.getYearlySpending(referenceDay = dec2)
        assertEquals(500.0, yearlyDec2.sumOf { it.amount }, 0.01)
        assertEquals(2000.0, yearlyDec2.sumOf { it.investments }, 0.01)

        assertEquals(500.0, AppDataRepository.getSpentUpTo(dec2), 0.01)
        val invByTypeDec2 = AppDataRepository.getInvestmentsByType(
            AppDataRepository.getInvestmentsUpTo(dec2),
            AppDataRepository.getInvestmentExpensesUpTo(dec2)
        )
        assertEquals(1, invByTypeDec2.size)
        assertEquals(2000.0, invByTypeDec2.first().totalAmount, 0.01)

        // Once Dec 20 arrives, future one-time (1200), Dec 10..20 (11/31 of 3100 = 1100), and Future FD (10000) appear
        val dec20 = AppDataRepository.toEpochDay(2026, Calendar.DECEMBER, 20)
        val expectedSpentDec20 = 500.0 + 1200.0 + (3100.0 * 11.0 / 31.0)
        assertEquals(expectedSpentDec20, AppDataRepository.getSpentUpTo(dec20), 0.01)
        assertEquals(
            expectedSpentDec20,
            AppDataRepository.getPeriodExpenses(
                com.example.mlogger.data.AnalyticsTimeframe.MONTHLY,
                monthOffset = 0,
                referenceDay = dec20
            ).sumOf { it.amount },
            0.01
        )
        assertEquals(
            12000.0,
            AppDataRepository.getPeriodInvestments(
                com.example.mlogger.data.AnalyticsTimeframe.MONTHLY,
                monthOffset = 0,
                referenceDay = dec20
            ).sumOf { it.amount },
            0.01
        )
    }

    @Test
    fun testLegacyExpenseItemDefaultsAndToExpenseItemPreservesAmortization() {
        val legacy = ExpenseItem(
            id = "legacy_1",
            category = ExpenseCategory.ESSENTIALS,
            subcategory = "Groceries",
            amount = 500.0,
            date = "Dec 1, 2026"
        )
        assertEquals(BillingCycle.ONE_TIME, legacy.billingCycle)
        assertEquals(1, legacy.coverageDays)
        assertFalse(legacy.isAmortized)
        assertEquals(500.0, legacy.dailyAmortizedAmount, 0.001)

        val extracted = com.example.mlogger.data.ExtractedTransaction(
            date = "Dec 1, 2026",
            amount = 1200.0,
            merchant = "Cloud Storage",
            category = ExpenseCategory.MISCELLANEOUS,
            subcategory = "General",
            billingCycle = BillingCycle.YEARLY,
            coverageDays = 365,
            validUntil = "Nov 30, 2027"
        )
        val converted = extracted.toExpenseItem(planId = "p1")
        assertEquals(BillingCycle.YEARLY, converted.billingCycle)
        assertEquals(365, converted.coverageDays)
        assertEquals("Nov 30, 2027", converted.validUntil)
        assertNotNull(AppDataRepository.getExpenseValidityInfo(converted))
    }

    @Test
    fun testSlashAndDashDatesParseAccuratelyAndAmortizeRemainingPurse() {
        val decPlan = Plan(
            id = "plan_dec_purse",
            name = "December Plan",
            initialPurse = 5000.0,
            remainingPurse = 5000.0,
            essentialsBudget = 2500.0,
            desiresBudget = 1500.0,
            investmentsAllocation = 500.0,
            miscellaneousBudget = 500.0,
            isActive = true,
            planType = PlanType.MONTHLY,
            targetMonth = "December",
            targetYear = 2026,
            currencyCode = "INR"
        )
        AppDataRepository.plans.add(decPlan)

        // Indian dd/MM/yyyy and dd-MM-yyyy formats must parse as Dec 1 & Dec 2, not Jan 12 or null
        AppDataRepository.addExpense(
            category = ExpenseCategory.ESSENTIALS,
            subcategory = "Utilities",
            amount = 12000.0,
            date = "01/12/2026",
            merchant = "",
            note = "Annual Fiber Plan",
            paymentMethod = "UPI / QR",
            billingCycle = BillingCycle.YEARLY
        )
        AppDataRepository.addExpense(
            category = ExpenseCategory.DESIRES,
            subcategory = "Entertainment",
            amount = 620.0,
            date = "02-12-2026",
            merchant = "",
            note = "Monthly OTT",
            paymentMethod = "UPI / QR",
            billingCycle = BillingCycle.MONTHLY
        )

        // Dec 2026 shares: (12000 * 31 / 365 = 1019.18) + (620 * 30 / 31 = 600.00) = 1619.18
        // Remaining purse must stay positive (~3380.82), never full 12620 (-7620)
        val remainingPurse = AppDataRepository.getPlanRemainingPurse(decPlan.id)
        assertTrue("Expected positive remaining purse, got $remainingPurse", remainingPurse > 3300.0)
        assertEquals(5000.0 - (12000.0 * 31.0 / 365.0) - (620.0 * 30.0 / 31.0), remainingPurse, 0.01)

        val dec2 = AppDataRepository.toEpochDay(2026, Calendar.DECEMBER, 2)
        val dec3 = AppDataRepository.toEpochDay(2026, Calendar.DECEMBER, 3)
        val expectedDaily = (12000.0 / 365.0) + (620.0 / 31.0)
        assertEquals(expectedDaily, AppDataRepository.getPlanTodaySpending(decPlan.id, dec2), 0.01)
        assertEquals(expectedDaily, AppDataRepository.getPlanTodaySpending(decPlan.id, dec3), 0.01)
        assertTrue(AppDataRepository.getPlanDailyBalance(decPlan.id, dec2) > 0.0)
        assertTrue(AppDataRepository.getPlanDailyBalance(decPlan.id, dec3) > 0.0)
    }

    @Test
    fun testDailyBalanceAndRemainingPurseStayConsistentAcrossDatesAndRefresh() {
        val decPlan = Plan(
            id = "plan_multi_day",
            name = "December Plan",
            initialPurse = 6200.0, // ₹200/day
            remainingPurse = 6200.0,
            essentialsBudget = 3100.0,
            desiresBudget = 1860.0,
            investmentsAllocation = 620.0,
            miscellaneousBudget = 620.0,
            isActive = true,
            planType = PlanType.MONTHLY,
            targetMonth = "December",
            targetYear = 2026,
            currencyCode = "INR"
        )
        AppDataRepository.plans.add(decPlan)

        AppDataRepository.addExpense(
            category = ExpenseCategory.ESSENTIALS,
            subcategory = "Rent",
            amount = 3100.0, // ₹100/day
            date = "Dec 1, 2026",
            merchant = "",
            note = "Monthly plan",
            paymentMethod = "Bank Transfer",
            billingCycle = BillingCycle.MONTHLY
        )
        AppDataRepository.addExpense(
            category = ExpenseCategory.DESIRES,
            subcategory = "Entertainment",
            amount = 7300.0, // ₹20/day across 365 days -> ₹620 in Dec
            date = "Dec 1, 2026",
            merchant = "",
            note = "Annual Gym",
            paymentMethod = "Credit card",
            billingCycle = BillingCycle.YEARLY
        )

        val expectedPurse = 6200.0 - 3100.0 - (7300.0 * 31.0 / 365.0)
        assertEquals(expectedPurse, AppDataRepository.getPlanRemainingPurse(decPlan.id), 0.01)

        // Verify dynamic daily budget redistribution across Dec 1, Dec 2, Dec 15, Dec 31
        for (dayOfMonth in listOf(1, 2, 15, 31)) {
            val epoch = AppDataRepository.toEpochDay(2026, Calendar.DECEMBER, dayOfMonth)
            val daysBefore = dayOfMonth - 1
            val remainingDays = 31 - dayOfMonth + 1
            val expectedDailyBudget = (6200.0 - daysBefore * 120.0) / remainingDays.toDouble()
            val expectedDailyBalance = expectedDailyBudget - 120.0
            assertEquals(120.0, AppDataRepository.getPlanTodaySpending(decPlan.id, epoch), 0.01)
            assertEquals(expectedDailyBudget, AppDataRepository.getPlanDailyBudget(decPlan.id, epoch), 0.01)
            assertEquals(expectedDailyBalance, AppDataRepository.getPlanDailyBalance(decPlan.id, epoch), 0.01)
            assertEquals(expectedPurse, AppDataRepository.getPlanRemainingPurse(decPlan.id), 0.01)
        }

        val initialTick = AppDataRepository.dateRefreshTick
        AppDataRepository.refreshForCurrentDate()
        assertEquals(initialTick + 1, AppDataRepository.dateRefreshTick)
    }

    @Test
    fun testInvestmentsExcludedFromDailyAndRemainingPurseButTrackedForDisplayAndAnalytics() {
        val decPlan = Plan(
            id = "plan_dec_real",
            name = "December Plan",
            initialPurse = 30000.0,
            remainingPurse = 30000.0,
            essentialsBudget = 15000.0,
            desiresBudget = 7500.0,
            miscellaneousBudget = 3000.0,
            investmentsAllocation = 4500.0,
            isActive = true,
            planType = PlanType.MONTHLY,
            targetMonth = "December",
            targetYear = 2026,
            currencyCode = "INR"
        )
        AppDataRepository.plans.add(decPlan)

        AppDataRepository.addExpense(
            category = ExpenseCategory.ESSENTIALS,
            subcategory = "Others",
            amount = 10000.0,
            date = "Dec 1, 2026",
            merchant = "",
            note = "jio internet",
            paymentMethod = "UPI / QR",
            billingCycle = BillingCycle.YEARLY
        )
        AppDataRepository.addExpense(
            category = ExpenseCategory.ESSENTIALS,
            subcategory = "Others",
            amount = 144.0,
            date = "Dec 1, 2026",
            merchant = "",
            note = "office",
            paymentMethod = "UPI / QR",
            billingCycle = BillingCycle.ONE_TIME
        )
        AppDataRepository.addInvestment(
            name = "f",
            type = InvestmentType.STOCKS,
            provider = "ff",
            amount = 50095.0,
            rate = 1.0,
            duration = 0,
            startDate = "Dec 2, 2026",
            maturityDate = "",
            maturityValue = 50095.0
        )
        AppDataRepository.addExpense(
            category = ExpenseCategory.INVESTMENTS,
            subcategory = "Funds",
            amount = 1000.0,
            date = "Dec 2, 2026",
            merchant = "",
            note = "SIP",
            paymentMethod = "UPI / QR",
            billingCycle = BillingCycle.ONE_TIME
        )

        val expectedDecSpending = (10000.0 * 31.0 / 365.0) + 144.0 // ~993.32
        val expectedRemainingPurse = 30000.0 - expectedDecSpending   // ~29006.68

        assertEquals(expectedDecSpending, AppDataRepository.getPlanTotalSpending(decPlan.id), 0.01)
        assertEquals(expectedRemainingPurse, AppDataRepository.getPlanRemainingPurse(decPlan.id), 0.01)
        assertTrue(AppDataRepository.getPlanRemainingPurse(decPlan.id) > 29000.0)

        val dec2 = AppDataRepository.toEpochDay(2026, Calendar.DECEMBER, 2)
        val dec1Spending = (10000.0 / 365.0) + 144.0
        val expectedDailyBudgetDec2 = (30000.0 - dec1Spending) / 30.0
        val expectedDailyBalance = expectedDailyBudgetDec2 - (10000.0 / 365.0)
        assertEquals(expectedDailyBalance, AppDataRepository.getPlanDailyBalance(decPlan.id, dec2), 0.01)

        // Investments are still tracked for visual display, Portfolio, and Analytics combined totals
        assertEquals(51095.0, AppDataRepository.getPlanInvestmentsAllocated(decPlan.id), 0.01)
        assertEquals(51095.0, AppDataRepository.totalInvested, 0.01)
        assertEquals(10144.0, AppDataRepository.lifetimeTotalSpending, 0.01)
        assertEquals(61239.0, AppDataRepository.lifetimeTotalSpending + AppDataRepository.totalInvested, 0.01)
    }

    @Test
    fun testPlanCategoryBreakdownMatchesAmortizedAndInvestmentTotals() {
        val decPlan = Plan(
            id = "plan_dec_breakdown",
            name = "December Breakdown Plan",
            initialPurse = 30000.0,
            remainingPurse = 30000.0,
            essentialsBudget = 15000.0,
            desiresBudget = 7500.0,
            miscellaneousBudget = 3000.0,
            investmentsAllocation = 4500.0,
            isActive = true,
            planType = PlanType.MONTHLY,
            targetMonth = "December",
            targetYear = 2026,
            currencyCode = "INR"
        )
        AppDataRepository.plans.add(decPlan)

        // Essentials: Yearly subscription + One-time across subcategories
        AppDataRepository.addExpense(
            category = ExpenseCategory.ESSENTIALS,
            subcategory = "Utilities",
            amount = 10000.0,
            date = "Dec 1, 2026",
            merchant = "Jio",
            note = "jio internet",
            paymentMethod = "UPI / QR",
            billingCycle = BillingCycle.YEARLY
        )
        AppDataRepository.addExpense(
            category = ExpenseCategory.ESSENTIALS,
            subcategory = "Rent",
            amount = 8000.0,
            date = "Dec 1, 2026",
            merchant = "Landlord",
            note = "rent",
            paymentMethod = "Bank Transfer",
            billingCycle = BillingCycle.ONE_TIME
        )
        // Out-of-period essential (should not appear in December breakdown)
        AppDataRepository.addExpense(
            category = ExpenseCategory.ESSENTIALS,
            subcategory = "Groceries",
            amount = 2000.0,
            date = "Nov 15, 2026",
            merchant = "Store",
            note = "november groceries",
            paymentMethod = "UPI / QR",
            billingCycle = BillingCycle.ONE_TIME
        )

        // Investments: Dec Portfolio stock + Dec expense SIP + Nov Portfolio mutual fund (excluded)
        AppDataRepository.addInvestment(
            name = "Nifty 50",
            type = InvestmentType.STOCKS,
            provider = "Zerodha",
            amount = 5000.0,
            rate = 12.0,
            duration = 0,
            startDate = "Dec 2, 2026",
            maturityDate = "",
            maturityValue = 5000.0
        )
        AppDataRepository.addInvestment(
            name = "Nov Fund",
            type = InvestmentType.FUNDS,
            provider = "Groww",
            amount = 3000.0,
            rate = 10.0,
            duration = 12,
            startDate = "Nov 10, 2026",
            maturityDate = "Nov 10, 2027",
            maturityValue = 3300.0
        )
        AppDataRepository.addExpense(
            category = ExpenseCategory.INVESTMENTS,
            subcategory = "Funds",
            amount = 1000.0,
            date = "Dec 2, 2026",
            merchant = "",
            note = "SIP",
            paymentMethod = "UPI / QR",
            billingCycle = BillingCycle.ONE_TIME
        )

        val essentialsBreakdown = AppDataRepository.getPlanCategoryBreakdown(decPlan.id, ExpenseCategory.ESSENTIALS)
        assertEquals(2, essentialsBreakdown.size)
        assertEquals("Rent", essentialsBreakdown[0].first)
        assertEquals(8000.0, essentialsBreakdown[0].second, 0.01)
        assertEquals("Utilities", essentialsBreakdown[1].first)
        assertEquals(10000.0 * 31.0 / 365.0, essentialsBreakdown[1].second, 0.01)
        assertEquals(
            AppDataRepository.getPlanEssentialsSpent(decPlan.id),
            essentialsBreakdown.sumOf { it.second },
            0.01
        )

        val investmentsBreakdown = AppDataRepository.getPlanCategoryBreakdown(decPlan.id, ExpenseCategory.INVESTMENTS)
        assertEquals(2, investmentsBreakdown.size)
        assertEquals(InvestmentType.STOCKS.displayName, investmentsBreakdown[0].first)
        assertEquals(5000.0, investmentsBreakdown[0].second, 0.01)
        assertEquals("Funds", investmentsBreakdown[1].first)
        assertEquals(1000.0, investmentsBreakdown[1].second, 0.01)
        assertEquals(
            AppDataRepository.getPlanInvestmentsAllocated(decPlan.id),
            investmentsBreakdown.sumOf { it.second },
            0.01
        )

        val desiresBreakdown = AppDataRepository.getPlanCategoryBreakdown(decPlan.id, ExpenseCategory.DESIRES)
        assertTrue(desiresBreakdown.isEmpty())
    }

    @Test
    fun testCustomBudgetDistributionAndZeroAllocationPreservedOnEdit() {
        // 1. New plan (null) uses default 50 / 25 / 10 / 15 distribution
        val defaults = AppDataRepository.getPlanBudgetDistribution(null)
        assertEquals(50.0, defaults.essentialsPercent, 0.01)
        assertEquals(25.0, defaults.desiresPercent, 0.01)
        assertEquals(10.0, defaults.miscellaneousPercent, 0.01)
        assertEquals(15.0, defaults.investmentsPercent, 0.01)

        // 2. Customized distribution with 0% on Essentials and Investments is preserved (not reset to defaults)
        AppDataRepository.addPlan(
            name = "Custom Plan",
            initialPurse = 1234.56,
            planType = PlanType.MONTHLY,
            targetMonth = "December",
            targetYear = 2026,
            essentialsBudget = 0.0,
            desiresBudget = 1234.56 * 0.70,
            investmentsAllocation = 0.0,
            miscellaneousBudget = 1234.56 * 0.30,
            currencyCode = "INR"
        )
        val savedPlan = AppDataRepository.activePlan!!
        val customDist = AppDataRepository.getPlanBudgetDistribution(savedPlan)
        assertEquals(0.0, customDist.essentialsPercent, 0.01)
        assertEquals(70.0, customDist.desiresPercent, 0.01)
        assertEquals(30.0, customDist.miscellaneousPercent, 0.01)
        assertEquals(0.0, customDist.investmentsPercent, 0.01)

        // 3. Updating all categories to 0% preserves 0% across every category
        AppDataRepository.updatePlan(
            id = savedPlan.id,
            name = savedPlan.name,
            initialPurse = 20000.0,
            planType = PlanType.MONTHLY,
            targetMonth = "December",
            targetYear = 2026,
            essentialsBudget = 0.0,
            desiresBudget = 0.0,
            investmentsAllocation = 0.0,
            miscellaneousBudget = 0.0,
            currencyCode = "INR"
        )
        val allZeroDist = AppDataRepository.getPlanBudgetDistribution(AppDataRepository.activePlan!!)
        assertEquals(0.0, allZeroDist.essentialsPercent, 0.01)
        assertEquals(0.0, allZeroDist.desiresPercent, 0.01)
        assertEquals(0.0, allZeroDist.miscellaneousPercent, 0.01)
        assertEquals(0.0, allZeroDist.investmentsPercent, 0.01)
    }

    @Test
    fun testCurrentMonthExpensesExcludesPreviousAndFutureMonths() {
        val dec2 = AppDataRepository.toEpochDay(2026, Calendar.DECEMBER, 2)

        // Current month one-time (included)
        AppDataRepository.addExpense(
            category = ExpenseCategory.ESSENTIALS,
            subcategory = "Groceries",
            amount = 450.0,
            date = "Dec 2, 2026",
            merchant = "Dec Market",
            note = "current month",
            paymentMethod = "UPI / QR",
            billingCycle = BillingCycle.ONE_TIME
        )
        // Subscription started in Nov that overlaps Dec (included)
        AppDataRepository.addExpense(
            category = ExpenseCategory.DESIRES,
            subcategory = "Entertainment",
            amount = 300.0,
            date = "Nov 15, 2026",
            merchant = "Streaming",
            note = "active into dec",
            paymentMethod = "UPI / QR",
            billingCycle = BillingCycle.MONTHLY
        )
        // Previous month one-time (excluded)
        AppDataRepository.addExpense(
            category = ExpenseCategory.ESSENTIALS,
            subcategory = "Rent",
            amount = 9000.0,
            date = "Nov 30, 2026",
            merchant = "Prev Month",
            note = "november expense",
            paymentMethod = "Bank Transfer",
            billingCycle = BillingCycle.ONE_TIME
        )
        // Previous year same month one-time (excluded)
        AppDataRepository.addExpense(
            category = ExpenseCategory.MISCELLANEOUS,
            subcategory = "General",
            amount = 700.0,
            date = "Dec 2, 2025",
            merchant = "Last Year",
            note = "dec 2025",
            paymentMethod = "UPI / QR",
            billingCycle = BillingCycle.ONE_TIME
        )
        // Future month one-time (excluded)
        AppDataRepository.addExpense(
            category = ExpenseCategory.INVESTMENTS,
            subcategory = "Funds",
            amount = 2500.0,
            date = "Jan 5, 2027",
            merchant = "Future Jan",
            note = "jan 2027",
            paymentMethod = "UPI / QR",
            billingCycle = BillingCycle.ONE_TIME
        )
        // Future month subscription (excluded)
        AppDataRepository.addExpense(
            category = ExpenseCategory.ESSENTIALS,
            subcategory = "Utilities",
            amount = 1000.0,
            date = "Jan 1, 2027",
            merchant = "Future Fiber",
            note = "future sub",
            paymentMethod = "UPI / QR",
            billingCycle = BillingCycle.MONTHLY
        )

        val currentMonthList = AppDataRepository.getCurrentMonthExpenses(referenceDay = dec2)
        assertEquals(2, currentMonthList.size)
        assertTrue(currentMonthList.any { it.merchant == "Dec Market" })
        assertTrue(currentMonthList.any { it.merchant == "Streaming" })
        assertFalse(currentMonthList.any { it.merchant == "Prev Month" })
        assertFalse(currentMonthList.any { it.merchant == "Last Year" })
        assertFalse(currentMonthList.any { it.merchant == "Future Jan" })
        assertFalse(currentMonthList.any { it.merchant == "Future Fiber" })

        // All Transactions retains complete history (all 6 entries)
        assertEquals(6, AppDataRepository.expenses.size)
    }

    @Test
    fun testDynamicDailyBudgetRedistributesRemainingPurseAcrossRemainingDays() {
        // 30-day November plan with ₹900 budget -> ₹30/day initially
        val novPlan = Plan(
            id = "plan_nov_dynamic",
            name = "November Plan",
            initialPurse = 900.0,
            remainingPurse = 900.0,
            essentialsBudget = 450.0,
            desiresBudget = 225.0,
            investmentsAllocation = 135.0,
            miscellaneousBudget = 90.0,
            isActive = true,
            planType = PlanType.MONTHLY,
            targetMonth = "November",
            targetYear = 2026,
            currencyCode = "INR"
        )
        AppDataRepository.plans.add(novPlan)

        val nov1 = AppDataRepository.toEpochDay(2026, Calendar.NOVEMBER, 1)
        val nov2 = AppDataRepository.toEpochDay(2026, Calendar.NOVEMBER, 2)
        val nov3 = AppDataRepository.toEpochDay(2026, Calendar.NOVEMBER, 3)

        // Before any spend, Day 1 daily budget is 900 / 30 = 30
        assertEquals(30.0, AppDataRepository.getPlanDailyBudget(novPlan.id, nov1), 0.01)

        // Spend ₹300 on Day 1
        AppDataRepository.addExpense(
            category = ExpenseCategory.ESSENTIALS,
            subcategory = "Groceries",
            amount = 300.0,
            date = "Nov 1, 2026",
            merchant = "Mart",
            note = "Bulk groceries",
            paymentMethod = "UPI / QR",
            billingCycle = BillingCycle.ONE_TIME
        )

        // Remaining purse becomes ₹600; Day 1 balance is 30 - 300 = -270
        assertEquals(600.0, AppDataRepository.getPlanRemainingPurse(novPlan.id), 0.01)
        assertEquals(30.0, AppDataRepository.getPlanDailyBudget(novPlan.id, nov1), 0.01)
        assertEquals(-270.0, AppDataRepository.getPlanDailyBalance(novPlan.id, nov1), 0.01)

        // Day 2 daily budget redistributes ₹600 across 29 remaining days -> 600 / 29 ≈ 20.69
        assertEquals(600.0 / 29.0, AppDataRepository.getPlanDailyBudget(novPlan.id, nov2), 0.01)
        assertEquals(600.0 / 29.0, AppDataRepository.getPlanDailyBalance(novPlan.id, nov2), 0.01)

        // Spend ₹20 on Day 2 -> Day 3 budget redistributes (600 - 20) across 28 remaining days
        AppDataRepository.addExpense(
            category = ExpenseCategory.DESIRES,
            subcategory = "Dining Out",
            amount = 20.0,
            date = "Nov 2, 2026",
            merchant = "Cafe",
            note = "Coffee",
            paymentMethod = "Cash",
            billingCycle = BillingCycle.ONE_TIME
        )
        assertEquals((600.0 / 29.0) - 20.0, AppDataRepository.getPlanDailyBalance(novPlan.id, nov2), 0.01)
        assertEquals(580.0 / 28.0, AppDataRepository.getPlanDailyBudget(novPlan.id, nov3), 0.01)
    }

    @Test
    fun testRollingWeekExpensesIncludesCurrentAndPreviousSixDaysOnly() {
        val dec10 = AppDataRepository.toEpochDay(2026, Calendar.DECEMBER, 10)
        val dec11 = AppDataRepository.toEpochDay(2026, Calendar.DECEMBER, 11)

        // Today (Dec 10) -> included
        AppDataRepository.addExpense(
            category = ExpenseCategory.ESSENTIALS,
            subcategory = "Groceries",
            amount = 100.0,
            date = "Dec 10, 2026",
            merchant = "Today Store",
            note = "today",
            paymentMethod = "UPI / QR",
            billingCycle = BillingCycle.ONE_TIME
        )
        // Exactly 6 days ago (Dec 4) -> included on Dec 10, excluded on Dec 11
        AppDataRepository.addExpense(
            category = ExpenseCategory.DESIRES,
            subcategory = "Dining Out",
            amount = 200.0,
            date = "Dec 4, 2026",
            merchant = "Six Days Ago",
            note = "boundary",
            paymentMethod = "UPI / QR",
            billingCycle = BillingCycle.ONE_TIME
        )
        // 7 days ago (Dec 3) -> excluded
        AppDataRepository.addExpense(
            category = ExpenseCategory.ESSENTIALS,
            subcategory = "Utilities",
            amount = 300.0,
            date = "Dec 3, 2026",
            merchant = "Seven Days Ago",
            note = "too old",
            paymentMethod = "UPI / QR",
            billingCycle = BillingCycle.ONE_TIME
        )
        // Future date (Dec 11) -> excluded on Dec 10, included on Dec 11
        AppDataRepository.addExpense(
            category = ExpenseCategory.MISCELLANEOUS,
            subcategory = "Maintenance",
            amount = 150.0,
            date = "Dec 11, 2026",
            merchant = "Tomorrow",
            note = "future",
            paymentMethod = "Cash",
            billingCycle = BillingCycle.ONE_TIME
        )
        // Active monthly subscription overlapping the rolling 7-day window -> included
        AppDataRepository.addExpense(
            category = ExpenseCategory.DESIRES,
            subcategory = "Entertainment",
            amount = 499.0,
            date = "Nov 25, 2026",
            merchant = "Streaming",
            note = "active sub",
            paymentMethod = "Credit card",
            billingCycle = BillingCycle.MONTHLY
        )

        val windowDec10 = AppDataRepository.getRollingWeekExpenses(referenceDay = dec10)
        assertEquals(3, windowDec10.size)
        assertTrue(windowDec10.any { it.merchant == "Today Store" })
        assertTrue(windowDec10.any { it.merchant == "Six Days Ago" })
        assertTrue(windowDec10.any { it.merchant == "Streaming" })
        assertFalse(windowDec10.any { it.merchant == "Seven Days Ago" })
        assertFalse(windowDec10.any { it.merchant == "Tomorrow" })

        val windowDec11 = AppDataRepository.getRollingWeekExpenses(referenceDay = dec11)
        assertEquals(3, windowDec11.size)
        assertTrue(windowDec11.any { it.merchant == "Tomorrow" })
        assertTrue(windowDec11.any { it.merchant == "Today Store" })
        assertTrue(windowDec11.any { it.merchant == "Streaming" })
        assertFalse(windowDec11.any { it.merchant == "Six Days Ago" })
    }

    @Test
    fun testCustomSubcategoriesExcludeOthersAndDeduplicateCaseInsensitively() {
        for (category in ExpenseCategory.entries) {
            val presets = AppDataRepository.getSubcategoriesForCategory(category)
            assertFalse(presets.any { it.equals("Others", ignoreCase = true) || it.equals("Other", ignoreCase = true) })
        }

        val added = AppDataRepository.addCustomSubcategory(ExpenseCategory.DESIRES, "  Pet Care  ")
        assertEquals("Pet Care", added)

        val duplicate = AppDataRepository.addCustomSubcategory(ExpenseCategory.DESIRES, "pet care")
        assertEquals("Pet Care", duplicate)

        val desiresList = AppDataRepository.getSubcategoriesForCategory(ExpenseCategory.DESIRES)
        assertTrue(desiresList.contains("Pet Care"))
        assertEquals(1, desiresList.count { it.equals("Pet Care", ignoreCase = true) })

        val existingDefault = AppDataRepository.addCustomSubcategory(ExpenseCategory.ESSENTIALS, "groceries")
        assertEquals("Groceries", existingDefault)
        assertTrue(AppDataRepository.customSubcategories[ExpenseCategory.ESSENTIALS].isNullOrEmpty())
    }

    @Test
    fun testWeeklyAndYearlySubcategoryBreakdownsMatchChartTotals() {
        val dec10 = AppDataRepository.toEpochDay(2026, Calendar.DECEMBER, 10) // Thursday

        // One-time custom subcategory on Thu Dec 10
        AppDataRepository.addExpense(
            category = ExpenseCategory.DESIRES,
            subcategory = "Pet Care",
            amount = 250.0,
            date = "Dec 10, 2026",
            merchant = "Vet",
            note = "Checkup",
            paymentMethod = "UPI / QR",
            billingCycle = BillingCycle.ONE_TIME
        )
        // One-time essential on Mon Dec 7
        AppDataRepository.addExpense(
            category = ExpenseCategory.ESSENTIALS,
            subcategory = "Groceries",
            amount = 400.0,
            date = "Dec 7, 2026",
            merchant = "Market",
            note = "Weekly groceries",
            paymentMethod = "UPI / QR",
            billingCycle = BillingCycle.ONE_TIME
        )
        // Amortized monthly subscription overlapping Dec 1..Dec 10
        AppDataRepository.addExpense(
            category = ExpenseCategory.ESSENTIALS,
            subcategory = "Utilities",
            amount = 310.0,
            date = "Dec 1, 2026",
            merchant = "ISP",
            note = "Fiber",
            paymentMethod = "UPI / QR",
            billingCycle = BillingCycle.MONTHLY
        )
        // Investment on Thu Dec 10
        AppDataRepository.addInvestment(
            name = "Index Fund",
            type = InvestmentType.FUNDS,
            provider = "Groww",
            amount = 1000.0,
            rate = 12.0,
            duration = 12,
            startDate = "Dec 10, 2026",
            maturityDate = "Dec 10, 2027",
            maturityValue = 1120.0
        )
        // Future expense (must be excluded)
        AppDataRepository.addExpense(
            category = ExpenseCategory.DESIRES,
            subcategory = "Future Trip",
            amount = 5000.0,
            date = "Dec 20, 2026",
            merchant = "Airlines",
            note = "future",
            paymentMethod = "Credit card",
            billingCycle = BillingCycle.ONE_TIME
        )

        val weeklyTotals = AppDataRepository.getWeeklySpending(dec10)
        val weeklySubs = AppDataRepository.getWeeklySubcategoryBreakdown(dec10)
        for (day in weeklyTotals) {
            val expectedTotal = day.essentials + day.desires + day.miscellaneous + day.investments
            val subSum = weeklySubs[day.dayLabel].orEmpty().sumOf { it.amount }
            assertEquals("Mismatch on ${day.dayLabel}", expectedTotal, subSum, 0.01)
        }
        val thuSubs = weeklySubs["Thu"].orEmpty()
        assertTrue(thuSubs.any { it.name == "Pet Care" && it.category == ExpenseCategory.DESIRES })
        assertTrue(thuSubs.any { it.name == InvestmentType.FUNDS.displayName && it.category == ExpenseCategory.INVESTMENTS })
        assertTrue(thuSubs.any { it.name == "Utilities" && it.category == ExpenseCategory.ESSENTIALS })
        assertFalse(weeklySubs.values.flatten().any { it.name == "Future Trip" })

        val yearlyTotals = AppDataRepository.getYearlySpending(dec10)
        val yearlySubs = AppDataRepository.getYearlySubcategoryBreakdown(dec10)
        for (q in yearlyTotals) {
            val expectedTotal = q.amount + q.investments
            val subSum = yearlySubs[q.quarterLabel].orEmpty().sumOf { it.amount }
            assertEquals("Mismatch on ${q.quarterLabel}", expectedTotal, subSum, 0.01)
        }
        val q4Subs = yearlySubs["Oct-Dec"].orEmpty()
        assertTrue(q4Subs.any { it.name == "Pet Care" })
        assertTrue(q4Subs.any { it.name == "Groceries" })
        assertTrue(q4Subs.any { it.name == "Utilities" })
        assertTrue(q4Subs.any { it.name == InvestmentType.FUNDS.displayName })
        assertFalse(q4Subs.any { it.name == "Future Trip" })
    }
}
