package com.example.mlogger

import com.example.mlogger.data.AppDataRepository
import com.example.mlogger.data.BillingCycle
import com.example.mlogger.data.ExpenseCategory
import com.example.mlogger.data.ExpenseItem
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
    }

    @After
    fun tearDown() {
        AppDataRepository.plans.clear()
        AppDataRepository.expenses.clear()
        AppDataRepository.investments.clear()
        AppDataRepository.pendingExtractedTransactions.clear()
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
    fun testWeeklyAndYearlyAnalyticsDistributeAmortizedAmountsSmoothly() {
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

        val weekly = AppDataRepository.getWeeklySpending()
        val weeklySum = weekly.sumOf { it.miscellaneous }
        assertEquals(3650.0, weeklySum, 0.01)
        // Dec 1, 2026 is Tuesday; 365 = 52*7 + 1 -> Tuesday has 530, others have 520
        assertEquals(530.0, weekly.first { it.dayLabel == "Tue" }.miscellaneous, 0.01)
        assertEquals(520.0, weekly.first { it.dayLabel == "Mon" }.miscellaneous, 0.01)

        val yearly = AppDataRepository.getYearlySpending()
        val yearlySum = yearly.sumOf { it.amount }
        assertEquals(3650.0, yearlySum, 0.01)
        assertEquals(900.0, yearly.first { it.quarterLabel == "Jan-Mar" }.amount, 0.01)
        assertEquals(910.0, yearly.first { it.quarterLabel == "Apr-Jun" }.amount, 0.01)
        assertEquals(920.0, yearly.first { it.quarterLabel == "Jul-Sep" }.amount, 0.01)
        assertEquals(920.0, yearly.first { it.quarterLabel == "Oct-Dec" }.amount, 0.01)
    }

    @Test
    fun testPeriodExpensesAnalyticsRespectsDailyMonthlyYearlyAmortization() {
        val todayCal = Calendar.getInstance()
        val startDateStr = java.text.SimpleDateFormat("MMM d, yyyy", java.util.Locale.US).format(todayCal.time)
        val todayEpoch = AppDataRepository.toEpochDay(todayCal.time)

        // Yearly subscription of ₹3,650 starting today
        AppDataRepository.addExpense(
            category = ExpenseCategory.DESIRES,
            subcategory = "Entertainment",
            amount = 3650.0,
            date = startDateStr,
            merchant = "",
            note = "Annual OTT",
            paymentMethod = "UPI / QR",
            timestamp = "11:00 AM",
            billingCycle = BillingCycle.YEARLY
        )

        val saved = AppDataRepository.expenses.first()
        val expectedDaily = 3650.0 / saved.coverageDays.toDouble()

        val dailyDay0 = AppDataRepository.getPeriodExpenses(com.example.mlogger.data.AnalyticsTimeframe.DAILY, dayOffset = 0)
        val dailyDay1 = AppDataRepository.getPeriodExpenses(com.example.mlogger.data.AnalyticsTimeframe.DAILY, dayOffset = 1)
        assertEquals(1, dailyDay0.size)
        assertEquals(1, dailyDay1.size)
        assertEquals(expectedDaily, dailyDay0.first().amount, 0.01)
        assertEquals(expectedDaily, dailyDay1.first().amount, 0.01)

        // Monthly view for current month should reflect only remaining days in this month from startDate
        val curYear = todayCal.get(Calendar.YEAR)
        val curMonth = todayCal.get(Calendar.MONTH)
        val monthEnd = AppDataRepository.toEpochDay(curYear, curMonth, 1) +
            todayCal.getActualMaximum(Calendar.DAY_OF_MONTH) - 1
        val expectedMonthDays = (monthEnd - todayEpoch + 1).toInt()
        val monthly = AppDataRepository.getPeriodExpenses(com.example.mlogger.data.AnalyticsTimeframe.MONTHLY, monthOffset = 0)
        assertEquals(1, monthly.size)
        assertEquals(expectedDaily * expectedMonthDays, monthly.first().amount, 0.01)

        // Yearly view for current year should reflect only days in current year from startDate
        val yearEnd = AppDataRepository.toEpochDay(curYear, Calendar.DECEMBER, 31)
        val expectedYearDays = (yearEnd - todayEpoch + 1).toInt()
        val yearly = AppDataRepository.getPeriodExpenses(com.example.mlogger.data.AnalyticsTimeframe.YEARLY, yearOffset = 0)
        assertEquals(1, yearly.size)
        assertEquals(expectedDaily * expectedYearDays, yearly.first().amount, 0.01)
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
}
