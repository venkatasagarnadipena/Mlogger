package com.example.mlogger.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object AppDataRepository {
    const val MAX_PLANS = 1

    private const val PREFS_NAME = "mlogger_app_prefs"
    private const val KEY_INITIALIZED = "key_initialized"
    private const val KEY_USER_NAME = "key_user_name"
    private const val KEY_MONTHLY_BUDGET = "key_monthly_budget"
    private const val KEY_CURRENCY_CODE = "key_currency_code"
    private const val KEY_PLANS = "key_plans"
    private const val KEY_EXPENSES = "key_expenses"
    private const val KEY_INVESTMENTS = "key_investments"
    private const val KEY_PENDING_TRANSACTIONS = "key_pending_transactions"

    private var appContext: Context? = null

    // Tracks if app is currently in foreground to suppress notifications while active
    var isAppInForeground by mutableStateOf(false)

    // User Profile
    var userName by mutableStateOf("User")

    // Current Month Name (e.g. "November")
    val currentMonthName: String
        get() = SimpleDateFormat("MMMM", Locale.US).format(Calendar.getInstance().time)

    // Current Year (e.g. 2026)
    val currentYear: Int
        get() = Calendar.getInstance().get(Calendar.YEAR)

    // Monthly Budget & Currency
    var monthlyBudget by mutableStateOf<Double?>(null) // null = "Not set"
    var selectedCurrency by mutableStateOf(SupportedCurrencies.defaultCurrency)

    val currencySymbol: String get() = selectedCurrency.symbol
    val currencyCode: String get() = selectedCurrency.code

    // Single active budget plan list (at most 1 plan maintained)
    val plans = mutableStateListOf<Plan>()

    val activePlan: Plan?
        get() = plans.firstOrNull { it.isActive } ?: plans.firstOrNull()

    val activePlanName: String
        get() = activePlan?.name ?: ""

    val plansCount: Int
        get() = plans.size

    val canAddPlan: Boolean
        get() = plans.isEmpty()

    // User Expenses (starts empty, completely dynamic)
    val expenses = mutableStateListOf<ExpenseItem>()

    // User Investments (starts empty, completely dynamic)
    val investments = mutableStateListOf<InvestmentItem>()

    // Pending Extracted Transactions (from SMS, PDF statements, and receipts awaiting user review)
    val pendingExtractedTransactions = mutableStateListOf<ExtractedTransaction>()

    fun addPendingExtractedTransaction(item: ExtractedTransaction) {
        // Prevent duplicate queueing of the same raw extraction, preserving genuine separate transactions
        val isExactDuplicate = pendingExtractedTransactions.any { existing ->
            existing.id == item.id ||
            (existing.amount == item.amount &&
             existing.merchant.equals(item.merchant, ignoreCase = true) &&
             existing.date.equals(item.date, ignoreCase = true) &&
             existing.rawText.isNotBlank() &&
             existing.rawText == item.rawText)
        }
        if (!isExactDuplicate) {
            pendingExtractedTransactions.add(0, item)
            save()
        }
    }

    fun addPendingExtractedTransactions(items: List<ExtractedTransaction>) {
        var addedAny = false
        for (item in items) {
            val isExactDuplicate = pendingExtractedTransactions.any { existing ->
                existing.id == item.id ||
                (existing.amount == item.amount &&
                 existing.merchant.equals(item.merchant, ignoreCase = true) &&
                 existing.date.equals(item.date, ignoreCase = true) &&
                 existing.rawText.isNotBlank() &&
                 existing.rawText == item.rawText)
            }
            if (!isExactDuplicate) {
                pendingExtractedTransactions.add(0, item)
                addedAny = true
            }
        }
        if (addedAny) {
            save()
        }
    }

    fun removePendingExtractedTransaction(id: String) {
        val removed = pendingExtractedTransactions.removeAll { it.id == id }
        if (removed) {
            save()
        }
    }

    fun updatePendingExtractedTransaction(updated: ExtractedTransaction) {
        val index = pendingExtractedTransactions.indexOfFirst { it.id == updated.id }
        if (index != -1) {
            pendingExtractedTransactions[index] = updated
            save()
        }
    }

    fun approveAndSaveExtractedTransactions(items: List<ExtractedTransaction>) {
        val targetPlanId = activePlan?.id ?: ""
        val newExpenses = items.map { it.toExpenseItem(planId = targetPlanId) }
        expenses.addAll(0, newExpenses)

        val idsToRemove = items.map { it.id }.toSet()
        pendingExtractedTransactions.removeAll { idsToRemove.contains(it.id) }
        save()
    }

    // Featured Fixed Deposit (derived dynamically from user's actual FD investments)
    val featuredFixedDeposit: InvestmentItem?
        get() = investments.firstOrNull { it.type == InvestmentType.FIXED_DEPOSIT }

    // Helpers for leap years and exact days in periods
    fun isLeapYear(year: Int): Boolean {
        return (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
    }

    fun getDaysInMonth(monthName: String, year: Int): Int {
        return when (monthName.trim().lowercase()) {
            "january" -> 31
            "february" -> if (isLeapYear(year)) 29 else 28
            "march" -> 31
            "april" -> 30
            "may" -> 31
            "june" -> 30
            "july" -> 31
            "august" -> 31
            "september" -> 30
            "october" -> 31
            "november" -> 30
            "december" -> 31
            else -> 30
        }
    }

    fun getTotalDaysInPlanPeriod(plan: Plan): Int {
        return if (plan.planType == PlanType.YEARLY) {
            if (isLeapYear(plan.targetYear)) 366 else 365
        } else {
            getDaysInMonth(plan.targetMonth, plan.targetYear)
        }
    }

    fun getMonthIndex(monthName: String): Int {
        return when (monthName.trim().lowercase(Locale.US)) {
            "january" -> 0
            "february" -> 1
            "march" -> 2
            "april" -> 3
            "may" -> 4
            "june" -> 5
            "july" -> 6
            "august" -> 7
            "september" -> 8
            "october" -> 9
            "november" -> 10
            "december" -> 11
            else -> -1
        }
    }

    fun parseExpenseDate(dateStr: String): Date? {
        if (dateStr.isBlank()) return null
        val trimmed = dateStr.trim()
        val formats = listOf(
            SimpleDateFormat("MMM d, yyyy", Locale.US),
            SimpleDateFormat("MMM dd, yyyy", Locale.US),
            SimpleDateFormat("MMMM d, yyyy", Locale.US),
            SimpleDateFormat("MMMM dd, yyyy", Locale.US),
            SimpleDateFormat("yyyy-MM-dd", Locale.US),
            SimpleDateFormat("MM/dd/yyyy", Locale.US),
            SimpleDateFormat("dd/MM/yyyy", Locale.US),
            SimpleDateFormat("d MMM yyyy", Locale.US),
            SimpleDateFormat("dd MMM yyyy", Locale.US),
            SimpleDateFormat("MMM yyyy", Locale.US),
            SimpleDateFormat("MMMM yyyy", Locale.US)
        )
        for (fmt in formats) {
            try {
                fmt.isLenient = true
                val parsed = fmt.parse(trimmed)
                if (parsed != null) return parsed
            } catch (_: Exception) {}
        }
        return null
    }

    fun isExpenseInPlanPeriod(exp: ExpenseItem, plan: Plan): Boolean {
        val date = parseExpenseDate(exp.date)
        if (date != null) {
            val cal = Calendar.getInstance()
            cal.time = date
            val expYear = cal.get(Calendar.YEAR)
            return if (plan.planType == PlanType.YEARLY) {
                expYear == plan.targetYear
            } else {
                val expMonth = cal.get(Calendar.MONTH)
                val planMonthIdx = getMonthIndex(plan.targetMonth)
                expYear == plan.targetYear && expMonth == planMonthIdx
            }
        }

        // String matching fallback
        val dateLower = exp.date.lowercase(Locale.US)
        val yearStr = plan.targetYear.toString()
        if (dateLower.contains(yearStr)) {
            return if (plan.planType == PlanType.YEARLY) {
                true
            } else {
                val targetMonthLower = plan.targetMonth.lowercase(Locale.US)
                val shortMonth = if (targetMonthLower.length >= 3) targetMonthLower.take(3) else targetMonthLower
                dateLower.contains(targetMonthLower) || dateLower.contains(shortMonth)
            }
        }

        val targetMonthLower = plan.targetMonth.lowercase(Locale.US)
        val shortMonth = if (targetMonthLower.length >= 3) targetMonthLower.take(3) else targetMonthLower
        if (dateLower.contains(targetMonthLower) || dateLower.contains(shortMonth)) {
            return true
        }

        // If the plan is for the current ongoing period, include current/recent transactions
        if (isPlanForCurrentPeriod(plan)) {
            return true
        }

        return exp.planId.isNotEmpty() && exp.planId == plan.id
    }

    fun isPlanPeriodEnded(plan: Plan): Boolean {
        val curYear = currentYear
        val curMonthIdx = Calendar.getInstance().get(Calendar.MONTH)
        return if (plan.planType == PlanType.YEARLY) {
            plan.targetYear < curYear
        } else {
            if (plan.targetYear < curYear) {
                true
            } else if (plan.targetYear == curYear) {
                val planMonthIdx = getMonthIndex(plan.targetMonth)
                planMonthIdx != -1 && planMonthIdx < curMonthIdx
            } else {
                false
            }
        }
    }

    fun isPlanForCurrentPeriod(plan: Plan): Boolean {
        val curYear = currentYear
        val curMonth = currentMonthName
        return if (plan.planType == PlanType.YEARLY) {
            plan.targetYear == curYear
        } else {
            plan.targetYear == curYear && plan.targetMonth.equals(curMonth, ignoreCase = true)
        }
    }

    // AUTOMATIC BUDGET PLAN ROLLOVER:
    // Automatically carry forward monthly or yearly plans once period ends,
    // without overriding or reverting the user's actively selected plan.
    fun checkAndPerformRollover() {
        if (plans.isEmpty()) return

        // 1. If an active plan is already selected and its period has NOT ended, preserve user choice!
        val active = plans.firstOrNull { it.isActive }
        if (active != null && !isPlanPeriodEnded(active)) {
            return
        }

        val curYear = currentYear
        val curMonth = currentMonthName

        val hasMonthlyPlanForCurrent = plans.any {
            it.planType == PlanType.MONTHLY && it.targetYear == curYear && it.targetMonth.equals(curMonth, ignoreCase = true)
        }
        val hasYearlyPlanForCurrent = plans.any {
            it.planType == PlanType.YEARLY && it.targetYear == curYear
        }

        var changed = false

        // 2. If no valid active plan, select a plan for the current period
        val currentPeriodPlan = plans.firstOrNull { isPlanForCurrentPeriod(it) }
        if (currentPeriodPlan != null) {
            for (i in plans.indices) {
                val makeActive = (plans[i].id == currentPeriodPlan.id)
                if (plans[i].isActive != makeActive) {
                    plans[i] = plans[i].copy(isActive = makeActive)
                    changed = true
                }
            }
        } else {
            // 3. No plan exists for current period: carry forward existing plan(s) to next month/year
            for (i in plans.indices) {
                val p = plans[i]
                if (isPlanPeriodEnded(p)) {
                    val rolled = if (p.planType == PlanType.YEARLY) {
                        if (!hasYearlyPlanForCurrent) {
                            p.copy(
                                targetYear = curYear,
                                remainingPurse = p.initialPurse
                            )
                        } else p
                    } else {
                        if (!hasMonthlyPlanForCurrent) {
                            p.copy(
                                targetMonth = curMonth,
                                targetYear = curYear,
                                remainingPurse = p.initialPurse
                            )
                        } else p
                    }
                    if (rolled != p) {
                        plans[i] = rolled
                        changed = true
                    }
                }
            }

            // Ensure at least one plan is active
            if (plans.isNotEmpty() && plans.none { it.isActive }) {
                plans[0] = plans[0].copy(isActive = true)
                changed = true
            }
        }

        if (changed) {
            save()
        }
    }

    fun getRemainingDaysInPlanPeriod(plan: Plan): Int {
        val cal = Calendar.getInstance()
        return if (plan.planType == PlanType.YEARLY) {
            val totalDays = if (isLeapYear(plan.targetYear)) 366 else 365
            val currentDayOfYear = cal.get(Calendar.DAY_OF_YEAR)
            maxOf(1, totalDays - currentDayOfYear + 1)
        } else {
            val totalDays = getDaysInMonth(plan.targetMonth, plan.targetYear)
            val currentDayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
            maxOf(1, totalDays - currentDayOfMonth + 1)
        }
    }

    // PERIOD-AWARE FINANCIAL AGGREGATES FOR ACTIVE PERIOD
    // Filters expenses to only the period targeted by the plan, resetting displayed summaries to 0 for new periods
    fun getPlanExpenses(planId: String): List<ExpenseItem> {
        val plan = plans.firstOrNull { it.id == planId } ?: activePlan
        return if (plan != null) {
            expenses.filter { isExpenseInPlanPeriod(it, plan) }
        } else {
            currentPeriodExpenses
        }
    }

    val currentPeriodExpenses: List<ExpenseItem>
        get() {
            val cal = Calendar.getInstance()
            val curYear = cal.get(Calendar.YEAR)
            val curMonth = cal.get(Calendar.MONTH)
            val plan = activePlan
            return if (plan != null && !isPlanForCurrentPeriod(plan)) {
                expenses.filter { isExpenseInPlanPeriod(it, plan) }
            } else {
                expenses.filter { exp ->
                    val date = parseExpenseDate(exp.date)
                    if (date != null) {
                        val c = Calendar.getInstance()
                        c.time = date
                        c.get(Calendar.YEAR) == curYear && c.get(Calendar.MONTH) == curMonth
                    } else {
                        val dateLower = exp.date.lowercase(Locale.US)
                        val curMonthLower = currentMonthName.lowercase(Locale.US)
                        val shortMonth = curMonthLower.take(3)
                        dateLower.contains(curMonthLower) || dateLower.contains(shortMonth) ||
                                dateLower.contains("today") || dateLower.contains("yesterday") ||
                                !dateLower.contains("202")
                    }
                }
            }
        }

    val currentPeriodEssentialsSpent: Double
        get() = currentPeriodExpenses.filter { it.category == ExpenseCategory.ESSENTIALS }.sumOf { it.amount }

    val currentPeriodDesiresSpent: Double
        get() = currentPeriodExpenses.filter { it.category == ExpenseCategory.DESIRES }.sumOf { it.amount }

    val currentPeriodMiscellaneousSpent: Double
        get() = currentPeriodExpenses.filter { it.category == ExpenseCategory.MISCELLANEOUS }.sumOf { it.amount }

    val lifetimeTotalSpending: Double
        get() = expenses
            .filter { it.category != ExpenseCategory.INVESTMENTS }
            .sumOf { it.amount }

    val currentPeriodTotalSpending: Double
        get() = currentPeriodExpenses
            .filter { it.category != ExpenseCategory.INVESTMENTS }
            .sumOf { it.amount }

    val totalSpending: Double
        get() = activePlan?.let { getPlanTotalSpending(it.id) } ?: currentPeriodTotalSpending

    fun getPlanTotalSpending(planId: String): Double {
        return getPlanExpenses(planId)
            .filter { it.category != ExpenseCategory.INVESTMENTS }
            .sumOf { it.amount }
    }

    val essentialsSpent: Double
        get() = activePlan?.let { getPlanEssentialsSpent(it.id) }
            ?: currentPeriodExpenses.filter { it.category == ExpenseCategory.ESSENTIALS }.sumOf { it.amount }

    fun getPlanEssentialsSpent(planId: String): Double {
        return getPlanExpenses(planId)
            .filter { it.category == ExpenseCategory.ESSENTIALS }
            .sumOf { it.amount }
    }

    val desiresSpent: Double
        get() = activePlan?.let { getPlanDesiresSpent(it.id) }
            ?: currentPeriodExpenses.filter { it.category == ExpenseCategory.DESIRES }.sumOf { it.amount }

    fun getPlanDesiresSpent(planId: String): Double {
        return getPlanExpenses(planId)
            .filter { it.category == ExpenseCategory.DESIRES }
            .sumOf { it.amount }
    }

    val miscellaneousSpent: Double
        get() = activePlan?.let { getPlanMiscellaneousSpent(it.id) }
            ?: currentPeriodExpenses.filter { it.category == ExpenseCategory.MISCELLANEOUS }.sumOf { it.amount }

    fun getPlanMiscellaneousSpent(planId: String): Double {
        return getPlanExpenses(planId)
            .filter { it.category == ExpenseCategory.MISCELLANEOUS }
            .sumOf { it.amount }
    }

    val lifetimeEssentialsSpent: Double
        get() = expenses.filter { it.category == ExpenseCategory.ESSENTIALS }.sumOf { it.amount }

    val lifetimeDesiresSpent: Double
        get() = expenses.filter { it.category == ExpenseCategory.DESIRES }.sumOf { it.amount }

    val lifetimeMiscellaneousSpent: Double
        get() = expenses.filter { it.category == ExpenseCategory.MISCELLANEOUS }.sumOf { it.amount }

    val totalInvested: Double
        get() = investments.sumOf { it.amount } + expenses.filter { it.category == ExpenseCategory.INVESTMENTS }.sumOf { it.amount }

    fun getPlanInvestmentsAllocated(planId: String): Double {
        val plan = plans.firstOrNull { it.id == planId } ?: return 0.0
        val periodExpensesInv = getPlanExpenses(planId)
            .filter { it.category == ExpenseCategory.INVESTMENTS }
            .sumOf { it.amount }
        val periodInvestments = investments.filter { inv ->
            val date = parseExpenseDate(inv.startDate)
            if (date != null) {
                val cal = Calendar.getInstance()
                cal.time = date
                val expYear = cal.get(Calendar.YEAR)
                if (plan.planType == PlanType.YEARLY) {
                    expYear == plan.targetYear
                } else {
                    val expMonth = cal.get(Calendar.MONTH)
                    val planMonthIdx = getMonthIndex(plan.targetMonth)
                    expYear == plan.targetYear && expMonth == planMonthIdx
                }
            } else {
                false
            }
        }.sumOf { it.amount }
        return periodExpensesInv + periodInvestments
    }

    val investmentsAllocated: Double
        get() = activePlan?.let { getPlanInvestmentsAllocated(it.id) } ?: totalInvested

    fun getPlanRemainingPurse(planId: String): Double {
        val plan = plans.firstOrNull { it.id == planId } ?: return 0.0
        return plan.initialPurse - getPlanTotalSpending(planId) - getPlanInvestmentsAllocated(planId)
    }

    // Daily budget calculation: total budget divided by exact days in period
    fun getPlanDailyBudget(planId: String): Double {
        val plan = plans.firstOrNull { it.id == planId } ?: return 0.0
        if (plan.initialPurse <= 0.0) return 0.0
        val days = getTotalDaysInPlanPeriod(plan)
        return plan.initialPurse / days
    }

    // Total spent today from transactions in active plan period
    val todaySpending: Double
        get() = activePlan?.let { getPlanTodaySpending(it.id) } ?: currentPeriodTodaySpending

    val currentPeriodTodaySpending: Double
        get() {
            val todayFormats = listOf(
                SimpleDateFormat("MMM d, yyyy", Locale.US),
                SimpleDateFormat("MMM dd, yyyy", Locale.US),
                SimpleDateFormat("MMMM d, yyyy", Locale.US),
                SimpleDateFormat("yyyy-MM-dd", Locale.US),
                SimpleDateFormat("MM/dd/yyyy", Locale.US)
            )
            val todayDate = Date()
            val todayStrings = todayFormats.map { it.format(todayDate) }

            return currentPeriodExpenses
                .filter { exp ->
                    exp.category != ExpenseCategory.INVESTMENTS &&
                    todayStrings.any { it.equals(exp.date.trim(), ignoreCase = true) }
                }
                .sumOf { it.amount }
        }

    fun getPlanTodaySpending(planId: String): Double {
        val todayFormats = listOf(
            SimpleDateFormat("MMM d, yyyy", Locale.US),
            SimpleDateFormat("MMM dd, yyyy", Locale.US),
            SimpleDateFormat("MMMM d, yyyy", Locale.US),
            SimpleDateFormat("yyyy-MM-dd", Locale.US),
            SimpleDateFormat("MM/dd/yyyy", Locale.US)
        )
        val todayDate = Date()
        val todayStrings = todayFormats.map { it.format(todayDate) }

        return getPlanExpenses(planId)
            .filter { exp ->
                exp.category != ExpenseCategory.INVESTMENTS &&
                todayStrings.any { it.equals(exp.date.trim(), ignoreCase = true) }
            }
            .sumOf { it.amount }
    }

    // Daily budget balance: allocated daily budget minus today's spending.
    // If spending exceeds allocated daily budget, returns negative value.
    fun getPlanDailyBalance(planId: String): Double {
        val plan = plans.firstOrNull { it.id == planId } ?: return 0.0
        if (plan.initialPurse <= 0.0) return 0.0
        val dailyAllocated = getPlanDailyBudget(planId)
        return dailyAllocated - getPlanTodaySpending(planId)
    }

    // Remaining daily allowance based on remaining purse and remaining days
    fun getPlanRemainingDailyAllowance(planId: String): Double {
        val plan = plans.firstOrNull { it.id == planId } ?: return 0.0
        val remaining = getPlanRemainingPurse(planId)
        val remDays = getRemainingDaysInPlanPeriod(plan)
        return remaining / remDays.coerceAtLeast(1)
    }

    // ACTIVE PLAN REACTIVE PROPERTIES
    val remainingPurse: Double
        get() = activePlan?.let { getPlanRemainingPurse(it.id) }
            ?: ((monthlyBudget ?: 0.0) - totalSpending)

    val dailyBudget: Double
        get() = activePlan?.let { getPlanDailyBudget(it.id) } ?: 0.0

    val dailyBalance: Double
        get() = activePlan?.let { getPlanDailyBalance(it.id) } ?: 0.0

    val dailyAllowance: Double
        get() = activePlan?.let { getPlanRemainingDailyAllowance(it.id) } ?: 0.0

    fun calculateDailyBudget(): Double = dailyBudget

    fun getRemainingDaysInPeriod(): Int {
        val plan = activePlan ?: return 30
        return getRemainingDaysInPlanPeriod(plan)
    }

    // Initialize repository and load persisted data
    fun initialize(context: Context) {
        appContext = context.applicationContext
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        val isInitialized = prefs.getBoolean(KEY_INITIALIZED, false)
        if (!isInitialized) {
            // First run: Clean state, NO default mock plan!
            plans.clear()
            expenses.clear()
            investments.clear()
            pendingExtractedTransactions.clear()
            monthlyBudget = null
            userName = "User"
            selectedCurrency = SupportedCurrencies.defaultCurrency
            save()
            prefs.edit().putBoolean(KEY_INITIALIZED, true).apply()
            return
        }

        // Load saved state
        userName = prefs.getString(KEY_USER_NAME, "User") ?: "User"

        val budgetVal = prefs.getFloat(KEY_MONTHLY_BUDGET, -1f)
        monthlyBudget = if (budgetVal >= 0f) budgetVal.toDouble() else null

        val currCode = prefs.getString(KEY_CURRENCY_CODE, "USD") ?: "USD"
        selectedCurrency = SupportedCurrencies.all.firstOrNull { it.code == currCode }
            ?: SupportedCurrencies.defaultCurrency

        // Load Plans
        plans.clear()
        val plansJson = prefs.getString(KEY_PLANS, null)
        if (!plansJson.isNullOrEmpty()) {
            try {
                val array = JSONArray(plansJson)
                var activeFound = false
                for (i in 0 until minOf(MAX_PLANS, array.length())) {
                    val obj = array.getJSONObject(i)
                    val pType = try {
                        PlanType.valueOf(obj.optString("planType", PlanType.MONTHLY.name))
                    } catch (_: Exception) {
                        PlanType.MONTHLY
                    }
                    val isPlanActive = obj.optBoolean("isActive", false)
                    val effectiveActive = if (isPlanActive && !activeFound) {
                        activeFound = true
                        true
                    } else if (i == 0 && !activeFound && i == array.length() - 1) {
                        true
                    } else false

                    plans.add(
                        Plan(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            initialPurse = obj.optDouble("initialPurse", 0.0),
                            remainingPurse = obj.optDouble("remainingPurse", 0.0),
                            essentialsBudget = obj.optDouble("essentialsBudget", 0.0),
                            desiresBudget = obj.optDouble("desiresBudget", 0.0),
                            investmentsAllocation = obj.optDouble("investmentsAllocation", 0.0),
                            miscellaneousBudget = obj.optDouble("miscellaneousBudget", 0.0),
                            isActive = effectiveActive,
                            planType = pType,
                            targetMonth = obj.optString("targetMonth", currentMonthName),
                            targetYear = obj.optInt("targetYear", currentYear),
                            currencyCode = obj.optString("currencyCode", selectedCurrency.code)
                        )
                    )
                }
                // Ensure at most one plan is active
                if (plans.isNotEmpty() && plans.none { it.isActive }) {
                    plans[0] = plans[0].copy(isActive = true)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // Load Expenses
        expenses.clear()
        val expensesJson = prefs.getString(KEY_EXPENSES, null)
        if (!expensesJson.isNullOrEmpty()) {
            try {
                val array = JSONArray(expensesJson)
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val catName = obj.optString("category", ExpenseCategory.ESSENTIALS.name)
                    val cat = try {
                        ExpenseCategory.valueOf(catName)
                    } catch (e: Exception) {
                        ExpenseCategory.ESSENTIALS
                    }
                    expenses.add(
                        ExpenseItem(
                            id = obj.getString("id"),
                            category = cat,
                            subcategory = obj.getString("subcategory"),
                            amount = obj.getDouble("amount"),
                            date = obj.getString("date"),
                            merchant = obj.optString("merchant", ""),
                            note = obj.optString("note", ""),
                            paymentMethod = obj.optString("paymentMethod", "Debit card"),
                            planId = obj.optString("planId", "")
                        )
                    )
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // Load Investments
        investments.clear()
        val investmentsJson = prefs.getString(KEY_INVESTMENTS, null)
        if (!investmentsJson.isNullOrEmpty()) {
            try {
                val array = JSONArray(investmentsJson)
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val typeName = obj.optString("type", InvestmentType.STOCKS.name)
                    val type = try {
                        InvestmentType.valueOf(typeName)
                    } catch (e: Exception) {
                        InvestmentType.OTHER
                    }
                    investments.add(
                        InvestmentItem(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            type = type,
                            provider = obj.getString("provider"),
                            amount = obj.getDouble("amount"),
                            annualInterestRate = obj.optDouble("annualInterestRate", 0.0),
                            durationMonths = obj.optInt("durationMonths", 0),
                            startDate = obj.optString("startDate", ""),
                            maturityDate = obj.optString("maturityDate", ""),
                            expectedMaturityValue = obj.optDouble("expectedMaturityValue", 0.0),
                            note = obj.optString("note", "")
                        )
                    )
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // Load Pending Extracted Transactions
        reloadPendingTransactions()

        // Automatic Budget Plan Rollover check on app startup
        checkAndPerformRollover()
    }

    /**
     * Reloads pending extracted transactions from SharedPreferences.
     * Ensures pending transactions are synchronized across app restarts, re-openings, and background SMS receptions.
     */
    fun reloadPendingTransactions() {
        val context = appContext ?: return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val pendingJson = prefs.getString(KEY_PENDING_TRANSACTIONS, null)
        val loadedList = mutableListOf<ExtractedTransaction>()
        if (!pendingJson.isNullOrEmpty()) {
            try {
                val array = JSONArray(pendingJson)
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val type = try {
                        TransactionType.valueOf(obj.optString("type", TransactionType.DEBIT.name))
                    } catch (_: Exception) {
                        TransactionType.DEBIT
                    }
                    val cat = try {
                        ExpenseCategory.valueOf(obj.optString("category", ExpenseCategory.ESSENTIALS.name))
                    } catch (_: Exception) {
                        ExpenseCategory.ESSENTIALS
                    }
                    val src = try {
                        ExtractionSource.valueOf(obj.optString("source", ExtractionSource.SMS.name))
                    } catch (_: Exception) {
                        ExtractionSource.SMS
                    }
                    loadedList.add(
                        ExtractedTransaction(
                            id = obj.optString("id", "ext_${System.currentTimeMillis()}_$i"),
                            date = obj.optString("date", ""),
                            amount = obj.getDouble("amount"),
                            merchant = obj.optString("merchant", ""),
                            note = obj.optString("note", ""),
                            rawText = obj.optString("rawText", ""),
                            type = type,
                            category = cat,
                            subcategory = obj.optString("subcategory", "General"),
                            paymentMethod = obj.optString("paymentMethod", "Unknown"),
                            source = src,
                            accountOrCard = if (obj.has("accountOrCard")) obj.optString("accountOrCard") else null,
                            isDuplicate = obj.optBoolean("isDuplicate", false),
                            duplicateReason = if (obj.has("duplicateReason")) obj.optString("duplicateReason") else null,
                            isSelected = obj.optBoolean("isSelected", true),
                            isVerified = obj.optBoolean("isVerified", false),
                            isNotificationSent = obj.optBoolean("isNotificationSent", false),
                            notificationTimestamp = obj.optLong("notificationTimestamp", 0L)
                        )
                    )
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        if (pendingExtractedTransactions.map { it.id } != loadedList.map { it.id }) {
            pendingExtractedTransactions.clear()
            pendingExtractedTransactions.addAll(loadedList)
        }
    }

    // Persist all data to SharedPreferences
    fun save() {
        val context = appContext ?: return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()

        editor.putString(KEY_USER_NAME, userName)
        if (monthlyBudget != null) {
            editor.putFloat(KEY_MONTHLY_BUDGET, monthlyBudget!!.toFloat())
        } else {
            editor.remove(KEY_MONTHLY_BUDGET)
        }
        editor.putString(KEY_CURRENCY_CODE, selectedCurrency.code)

        // Serialize Plans
        val plansArray = JSONArray()
        for (plan in plans) {
            val obj = JSONObject()
            obj.put("id", plan.id)
            obj.put("name", plan.name)
            obj.put("initialPurse", plan.initialPurse)
            obj.put("remainingPurse", plan.remainingPurse)
            obj.put("essentialsBudget", plan.essentialsBudget)
            obj.put("desiresBudget", plan.desiresBudget)
            obj.put("investmentsAllocation", plan.investmentsAllocation)
            obj.put("miscellaneousBudget", plan.miscellaneousBudget)
            obj.put("isActive", plan.isActive)
            obj.put("planType", plan.planType.name)
            obj.put("targetMonth", plan.targetMonth)
            obj.put("targetYear", plan.targetYear)
            obj.put("currencyCode", plan.currencyCode)
            plansArray.put(obj)
        }
        editor.putString(KEY_PLANS, plansArray.toString())

        // Serialize Expenses
        val expensesArray = JSONArray()
        for (exp in expenses) {
            val obj = JSONObject()
            obj.put("id", exp.id)
            obj.put("category", exp.category.name)
            obj.put("subcategory", exp.subcategory)
            obj.put("amount", exp.amount)
            obj.put("date", exp.date)
            obj.put("merchant", exp.merchant)
            obj.put("note", exp.note)
            obj.put("paymentMethod", exp.paymentMethod)
            obj.put("planId", exp.planId)
            expensesArray.put(obj)
        }
        editor.putString(KEY_EXPENSES, expensesArray.toString())

        // Serialize Investments
        val investmentsArray = JSONArray()
        for (inv in investments) {
            val obj = JSONObject()
            obj.put("id", inv.id)
            obj.put("name", inv.name)
            obj.put("type", inv.type.name)
            obj.put("provider", inv.provider)
            obj.put("amount", inv.amount)
            obj.put("annualInterestRate", inv.annualInterestRate)
            obj.put("durationMonths", inv.durationMonths)
            obj.put("startDate", inv.startDate)
            obj.put("maturityDate", inv.maturityDate)
            obj.put("expectedMaturityValue", inv.expectedMaturityValue)
            obj.put("note", inv.note)
            investmentsArray.put(obj)
        }
        editor.putString(KEY_INVESTMENTS, investmentsArray.toString())

        // Serialize Pending Extracted Transactions
        val pendingArray = JSONArray()
        for (item in pendingExtractedTransactions) {
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("date", item.date)
            obj.put("amount", item.amount)
            obj.put("merchant", item.merchant)
            obj.put("note", item.note)
            obj.put("rawText", item.rawText)
            obj.put("type", item.type.name)
            obj.put("category", item.category.name)
            obj.put("subcategory", item.subcategory)
            obj.put("paymentMethod", item.paymentMethod)
            obj.put("source", item.source.name)
            if (item.accountOrCard != null) obj.put("accountOrCard", item.accountOrCard)
            obj.put("isDuplicate", item.isDuplicate)
            if (item.duplicateReason != null) obj.put("duplicateReason", item.duplicateReason)
            obj.put("isSelected", item.isSelected)
            obj.put("isVerified", item.isVerified)
            obj.put("isNotificationSent", item.isNotificationSent)
            obj.put("notificationTimestamp", item.notificationTimestamp)
            pendingArray.put(obj)
        }
        editor.putString(KEY_PENDING_TRANSACTIONS, pendingArray.toString())

        editor.apply()
    }

    data class BackupSummary(
        val plansCount: Int,
        val expensesCount: Int,
        val investmentsCount: Int,
        val pendingCount: Int,
        val backupDate: String
    )

    fun exportBackupJson(): String {
        val root = JSONObject()
        root.put("app", "MLogger")
        root.put("version", 1)
        root.put("exportedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date()))
        root.put("userName", userName)
        root.put("currencyCode", selectedCurrency.code)
        if (monthlyBudget != null) {
            root.put("monthlyBudget", monthlyBudget!!)
        }

        // Serialize Plans
        val plansArray = JSONArray()
        for (plan in plans) {
            val obj = JSONObject()
            obj.put("id", plan.id)
            obj.put("name", plan.name)
            obj.put("initialPurse", plan.initialPurse)
            obj.put("remainingPurse", plan.remainingPurse)
            obj.put("essentialsBudget", plan.essentialsBudget)
            obj.put("desiresBudget", plan.desiresBudget)
            obj.put("investmentsAllocation", plan.investmentsAllocation)
            obj.put("miscellaneousBudget", plan.miscellaneousBudget)
            obj.put("isActive", plan.isActive)
            obj.put("planType", plan.planType.name)
            obj.put("targetMonth", plan.targetMonth)
            obj.put("targetYear", plan.targetYear)
            obj.put("currencyCode", plan.currencyCode)
            plansArray.put(obj)
        }
        root.put("plans", plansArray)

        // Serialize Expenses
        val expensesArray = JSONArray()
        for (exp in expenses) {
            val obj = JSONObject()
            obj.put("id", exp.id)
            obj.put("category", exp.category.name)
            obj.put("subcategory", exp.subcategory)
            obj.put("amount", exp.amount)
            obj.put("date", exp.date)
            obj.put("merchant", exp.merchant)
            obj.put("note", exp.note)
            obj.put("paymentMethod", exp.paymentMethod)
            obj.put("planId", exp.planId)
            expensesArray.put(obj)
        }
        root.put("expenses", expensesArray)

        // Serialize Investments
        val investmentsArray = JSONArray()
        for (inv in investments) {
            val obj = JSONObject()
            obj.put("id", inv.id)
            obj.put("name", inv.name)
            obj.put("type", inv.type.name)
            obj.put("provider", inv.provider)
            obj.put("amount", inv.amount)
            obj.put("annualInterestRate", inv.annualInterestRate)
            obj.put("durationMonths", inv.durationMonths)
            obj.put("startDate", inv.startDate)
            obj.put("maturityDate", inv.maturityDate)
            obj.put("expectedMaturityValue", inv.expectedMaturityValue)
            obj.put("note", inv.note)
            investmentsArray.put(obj)
        }
        root.put("investments", investmentsArray)

        // Serialize Pending Extracted Transactions
        val pendingArray = JSONArray()
        for (item in pendingExtractedTransactions) {
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("date", item.date)
            obj.put("amount", item.amount)
            obj.put("merchant", item.merchant)
            obj.put("note", item.note)
            obj.put("rawText", item.rawText)
            obj.put("type", item.type.name)
            obj.put("category", item.category.name)
            obj.put("subcategory", item.subcategory)
            obj.put("paymentMethod", item.paymentMethod)
            obj.put("source", item.source.name)
            if (item.accountOrCard != null) obj.put("accountOrCard", item.accountOrCard)
            obj.put("isDuplicate", item.isDuplicate)
            if (item.duplicateReason != null) obj.put("duplicateReason", item.duplicateReason)
            obj.put("isSelected", item.isSelected)
            obj.put("isVerified", item.isVerified)
            obj.put("isNotificationSent", item.isNotificationSent)
            obj.put("notificationTimestamp", item.notificationTimestamp)
            pendingArray.put(obj)
        }
        root.put("pendingExtractedTransactions", pendingArray)

        return root.toString(2)
    }

    fun restoreBackupJson(jsonString: String): Result<BackupSummary> {
        return try {
            val root = JSONObject(jsonString)
            if (!root.has("plans") && !root.has("expenses") && !root.has("investments")) {
                return Result.failure(IllegalArgumentException("Selected file is not a valid MLogger backup."))
            }

            // Restore user profile & preferences
            if (root.has("userName")) {
                userName = root.getString("userName")
            }
            if (root.has("currencyCode")) {
                val code = root.getString("currencyCode")
                selectedCurrency = SupportedCurrencies.all.firstOrNull { it.code == code }
                    ?: SupportedCurrencies.defaultCurrency
            }
            if (root.has("monthlyBudget")) {
                monthlyBudget = root.getDouble("monthlyBudget")
            }

            // Restore Plans
            if (root.has("plans")) {
                val plansArray = root.getJSONArray("plans")
                val restoredPlans = mutableListOf<Plan>()
                for (i in 0 until plansArray.length()) {
                    val obj = plansArray.getJSONObject(i)
                    val pType = try {
                        PlanType.valueOf(obj.optString("planType", PlanType.MONTHLY.name))
                    } catch (e: Exception) {
                        PlanType.MONTHLY
                    }
                    restoredPlans.add(
                        Plan(
                            id = obj.optString("id", "plan_${System.currentTimeMillis()}_$i"),
                            name = obj.getString("name"),
                            initialPurse = obj.getDouble("initialPurse"),
                            remainingPurse = obj.optDouble("remainingPurse", obj.getDouble("initialPurse")),
                            essentialsBudget = obj.optDouble("essentialsBudget", 0.0),
                            desiresBudget = obj.optDouble("desiresBudget", 0.0),
                            investmentsAllocation = obj.optDouble("investmentsAllocation", 0.0),
                            miscellaneousBudget = obj.optDouble("miscellaneousBudget", 0.0),
                            isActive = obj.optBoolean("isActive", false),
                            planType = pType,
                            targetMonth = obj.optString("targetMonth", currentMonthName),
                            targetYear = obj.optInt("targetYear", currentYear),
                            currencyCode = obj.optString("currencyCode", selectedCurrency.code)
                        )
                    )
                }
                plans.clear()
                plans.addAll(restoredPlans)
                if (plans.isNotEmpty() && plans.none { it.isActive }) {
                    plans[0] = plans[0].copy(isActive = true)
                }
            }

            // Restore Expenses
            if (root.has("expenses")) {
                val expensesArray = root.getJSONArray("expenses")
                val restoredExpenses = mutableListOf<ExpenseItem>()
                for (i in 0 until expensesArray.length()) {
                    val obj = expensesArray.getJSONObject(i)
                    val cat = try {
                        ExpenseCategory.valueOf(obj.optString("category", ExpenseCategory.ESSENTIALS.name))
                    } catch (e: Exception) {
                        ExpenseCategory.ESSENTIALS
                    }
                    restoredExpenses.add(
                        ExpenseItem(
                            id = obj.optString("id", "exp_${System.currentTimeMillis()}_$i"),
                            category = cat,
                            subcategory = obj.optString("subcategory", "General"),
                            amount = obj.getDouble("amount"),
                            date = obj.optString("date", ""),
                            merchant = obj.optString("merchant", ""),
                            note = obj.optString("note", ""),
                            paymentMethod = obj.optString("paymentMethod", "Debit card"),
                            planId = obj.optString("planId", "")
                        )
                    )
                }
                expenses.clear()
                expenses.addAll(restoredExpenses)
            }

            // Restore Investments
            if (root.has("investments")) {
                val investmentsArray = root.getJSONArray("investments")
                val restoredInvestments = mutableListOf<InvestmentItem>()
                for (i in 0 until investmentsArray.length()) {
                    val obj = investmentsArray.getJSONObject(i)
                    val type = try {
                        InvestmentType.valueOf(obj.optString("type", InvestmentType.OTHER.name))
                    } catch (e: Exception) {
                        InvestmentType.OTHER
                    }
                    restoredInvestments.add(
                        InvestmentItem(
                            id = obj.optString("id", "inv_${System.currentTimeMillis()}_$i"),
                            name = obj.getString("name"),
                            type = type,
                            provider = obj.optString("provider", "Platform"),
                            amount = obj.getDouble("amount"),
                            annualInterestRate = obj.optDouble("annualInterestRate", 0.0),
                            durationMonths = obj.optInt("durationMonths", 0),
                            startDate = obj.optString("startDate", ""),
                            maturityDate = obj.optString("maturityDate", ""),
                            expectedMaturityValue = obj.optDouble("expectedMaturityValue", obj.getDouble("amount")),
                            note = obj.optString("note", "")
                        )
                    )
                }
                investments.clear()
                investments.addAll(restoredInvestments)
            }

            // Restore Pending Extracted Transactions
            if (root.has("pendingExtractedTransactions")) {
                val pendingArray = root.getJSONArray("pendingExtractedTransactions")
                val restoredPending = mutableListOf<ExtractedTransaction>()
                for (i in 0 until pendingArray.length()) {
                    val obj = pendingArray.getJSONObject(i)
                    val type = try {
                        TransactionType.valueOf(obj.optString("type", TransactionType.DEBIT.name))
                    } catch (e: Exception) {
                        TransactionType.DEBIT
                    }
                    val cat = try {
                        ExpenseCategory.valueOf(obj.optString("category", ExpenseCategory.ESSENTIALS.name))
                    } catch (e: Exception) {
                        ExpenseCategory.ESSENTIALS
                    }
                    val src = try {
                        ExtractionSource.valueOf(obj.optString("source", ExtractionSource.SMS.name))
                    } catch (e: Exception) {
                        ExtractionSource.SMS
                    }
                    restoredPending.add(
                        ExtractedTransaction(
                            id = obj.optString("id", "ext_${System.currentTimeMillis()}_$i"),
                            date = obj.optString("date", ""),
                            amount = obj.getDouble("amount"),
                            merchant = obj.optString("merchant", ""),
                            note = obj.optString("note", ""),
                            rawText = obj.optString("rawText", ""),
                            type = type,
                            category = cat,
                            subcategory = obj.optString("subcategory", "General"),
                            paymentMethod = obj.optString("paymentMethod", "Unknown"),
                            source = src,
                            accountOrCard = if (obj.has("accountOrCard")) obj.optString("accountOrCard") else null,
                            isDuplicate = obj.optBoolean("isDuplicate", false),
                            duplicateReason = if (obj.has("duplicateReason")) obj.optString("duplicateReason") else null,
                            isSelected = obj.optBoolean("isSelected", true),
                            isVerified = obj.optBoolean("isVerified", false),
                            isNotificationSent = obj.optBoolean("isNotificationSent", false),
                            notificationTimestamp = obj.optLong("notificationTimestamp", 0L)
                        )
                    )
                }
                pendingExtractedTransactions.clear()
                pendingExtractedTransactions.addAll(restoredPending)
            }

            // Save all to local preferences
            save()

            val summary = BackupSummary(
                plansCount = plans.size,
                expensesCount = expenses.size,
                investmentsCount = investments.size,
                pendingCount = pendingExtractedTransactions.size,
                backupDate = root.optString("exportedAt", "Recently")
            )
            Result.success(summary)
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        }
    }

    // Expense Management (attaches active plan id)
    fun addExpense(
        category: ExpenseCategory,
        subcategory: String,
        amount: Double,
        date: String,
        merchant: String,
        note: String,
        paymentMethod: String
    ) {
        val currentPlanId = activePlan?.id ?: ""
        val newExpense = ExpenseItem(
            id = "exp_${System.currentTimeMillis()}",
            category = category,
            subcategory = subcategory,
            amount = amount,
            date = date,
            merchant = merchant,
            note = note,
            paymentMethod = paymentMethod,
            planId = currentPlanId
        )
        expenses.add(0, newExpense)
        save()
    }

    fun deleteExpense(id: String) {
        expenses.removeAll { it.id == id }
        save()
    }

    fun deleteExpenses(ids: Set<String>) {
        if (ids.isEmpty()) return
        expenses.removeAll { it.id in ids }
        save()
    }

    fun updateExpense(
        id: String,
        category: ExpenseCategory,
        subcategory: String,
        amount: Double,
        date: String,
        merchant: String,
        note: String,
        paymentMethod: String
    ) {
        val index = expenses.indexOfFirst { it.id == id }
        if (index != -1) {
            val old = expenses[index]
            expenses[index] = old.copy(
                category = category,
                subcategory = subcategory,
                amount = amount,
                date = date,
                merchant = merchant,
                note = note,
                paymentMethod = paymentMethod
            )
            save()
        }
    }

    // Investment Management
    fun addInvestment(
        name: String,
        type: InvestmentType,
        provider: String,
        amount: Double,
        rate: Double,
        duration: Int,
        startDate: String,
        maturityDate: String,
        maturityValue: Double,
        note: String = ""
    ) {
        val newInv = InvestmentItem(
            id = "inv_${System.currentTimeMillis()}",
            name = name,
            type = type,
            provider = provider,
            amount = amount,
            annualInterestRate = rate,
            durationMonths = duration,
            startDate = startDate,
            maturityDate = maturityDate,
            expectedMaturityValue = maturityValue,
            note = if (note.isNotBlank()) note else "${type.displayName} • $duration months"
        )
        investments.add(0, newInv)
        save()
    }

    fun updateInvestment(
        id: String,
        name: String,
        type: InvestmentType,
        provider: String,
        amount: Double,
        rate: Double,
        duration: Int,
        startDate: String,
        maturityDate: String,
        maturityValue: Double,
        note: String = ""
    ) {
        val index = investments.indexOfFirst { it.id == id }
        if (index != -1) {
            val updated = investments[index].copy(
                name = name,
                type = type,
                provider = provider,
                amount = amount,
                annualInterestRate = rate,
                durationMonths = duration,
                startDate = startDate,
                maturityDate = maturityDate,
                expectedMaturityValue = maturityValue,
                note = if (note.isNotBlank()) note else "${type.displayName} • $duration months"
            )
            investments[index] = updated
            save()
        }
    }

    fun deleteInvestment(id: String) {
        investments.removeAll { it.id == id }
        save()
    }

    // Plan Management (Single active plan maintained)
    fun addPlan(
        name: String,
        initialPurse: Double,
        planType: PlanType = PlanType.MONTHLY,
        targetMonth: String = currentMonthName,
        targetYear: Int = currentYear,
        essentialsBudget: Double = 0.0,
        desiresBudget: Double = 0.0,
        investmentsAllocation: Double = 0.0,
        miscellaneousBudget: Double = 0.0,
        currencyCode: String = selectedCurrency.code
    ): Boolean {
        // Enforce strict single plan
        plans.clear()

        val newPlan = Plan(
            id = "plan_${System.currentTimeMillis()}",
            name = name.trim().ifEmpty { if (planType == PlanType.YEARLY) "$targetYear Yearly Plan" else "$targetMonth Plan" },
            initialPurse = initialPurse,
            remainingPurse = initialPurse,
            essentialsBudget = essentialsBudget,
            desiresBudget = desiresBudget,
            investmentsAllocation = investmentsAllocation,
            miscellaneousBudget = miscellaneousBudget,
            isActive = true,
            planType = planType,
            targetMonth = targetMonth,
            targetYear = targetYear,
            currencyCode = currencyCode
        )
        plans.add(newPlan)
        if (initialPurse > 0) {
            monthlyBudget = initialPurse
        }
        SupportedCurrencies.all.firstOrNull { it.code == currencyCode }?.let {
            selectedCurrency = it
        }
        save()
        return true
    }

    fun updatePlan(
        id: String,
        name: String,
        initialPurse: Double,
        planType: PlanType = PlanType.MONTHLY,
        targetMonth: String = currentMonthName,
        targetYear: Int = currentYear,
        essentialsBudget: Double = 0.0,
        desiresBudget: Double = 0.0,
        investmentsAllocation: Double = 0.0,
        miscellaneousBudget: Double = 0.0,
        currencyCode: String = selectedCurrency.code
    ): Boolean {
        val index = plans.indexOfFirst { it.id == id }
        if (index == -1) return false

        val existing = plans[index]
        val updatedPlan = existing.copy(
            name = name.trim().ifEmpty { existing.name },
            initialPurse = initialPurse,
            remainingPurse = initialPurse - totalSpending,
            essentialsBudget = essentialsBudget,
            desiresBudget = desiresBudget,
            investmentsAllocation = investmentsAllocation,
            miscellaneousBudget = miscellaneousBudget,
            planType = planType,
            targetMonth = targetMonth,
            targetYear = targetYear,
            currencyCode = currencyCode
        )
        plans[index] = updatedPlan

        if (updatedPlan.isActive) {
            if (initialPurse > 0) {
                monthlyBudget = initialPurse
            }
            SupportedCurrencies.all.firstOrNull { it.code == currencyCode }?.let {
                selectedCurrency = it
            }
        }
        save()
        return true
    }

    fun deletePlan(id: String) {
        plans.removeAll { it.id == id }
        if (plans.isEmpty()) {
            monthlyBudget = null
        }
        save()
    }

    fun selectPlan(planId: String) {
        // Enforce STRICT single active plan in-place without clearing the collection
        for (i in plans.indices) {
            val shouldBeActive = (plans[i].id == planId)
            if (plans[i].isActive != shouldBeActive) {
                plans[i] = plans[i].copy(isActive = shouldBeActive)
            }
        }
        val selected = plans.firstOrNull { it.id == planId }
        if (selected != null) {
            if (selected.initialPurse > 0) {
                monthlyBudget = selected.initialPurse
            }
            SupportedCurrencies.all.firstOrNull { it.code == selected.currencyCode }?.let {
                selectedCurrency = it
            }
        }
        save()
    }

    fun updatePlanPurse(planId: String, newPurse: Double) {
        val index = plans.indexOfFirst { it.id == planId }
        if (index != -1) {
            val existing = plans[index]
            plans[index] = existing.copy(initialPurse = newPurse, remainingPurse = newPurse)
            if (existing.isActive) {
                monthlyBudget = newPurse
            }
            save()
        }
    }

    // Budget & User Profile Management
    fun updateBudget(amount: Double?, currency: CurrencyInfo? = null) {
        monthlyBudget = amount
        if (currency != null) {
            selectedCurrency = currency
        }
        // Sync to active plan
        val active = activePlan
        if (active != null && amount != null) {
            val index = plans.indexOfFirst { it.id == active.id }
            if (index != -1) {
                plans[index] = active.copy(
                    initialPurse = amount,
                    remainingPurse = amount,
                    currencyCode = currency?.code ?: active.currencyCode
                )
            }
        }
        save()
    }

    fun updateUserName(name: String) {
        userName = name.trim().ifEmpty { "User" }
        save()
    }

    data class InvestmentTypeBreakdown(
        val type: InvestmentType,
        val totalAmount: Double,
        val percentage: Float
    )

    // Analytics: Breakdown of portfolio across all investment types (Stocks, Mutual Funds, Fixed Deposits, Crypto, etc.)
    fun getInvestmentsByType(): List<InvestmentTypeBreakdown> {
        val typeTotals = mutableMapOf<InvestmentType, Double>()
        InvestmentType.entries.forEach { typeTotals[it] = 0.0 }

        for (inv in investments) {
            typeTotals[inv.type] = (typeTotals[inv.type] ?: 0.0) + inv.amount
        }

        for (exp in expenses.filter { it.category == ExpenseCategory.INVESTMENTS }) {
            val matchedType = InvestmentType.entries.firstOrNull {
                exp.subcategory.contains(it.displayName, ignoreCase = true) ||
                exp.note.contains(it.displayName, ignoreCase = true)
            } ?: InvestmentType.OTHER
            typeTotals[matchedType] = (typeTotals[matchedType] ?: 0.0) + exp.amount
        }

        val total = typeTotals.values.sum()
        if (total <= 0.0) return emptyList()

        return typeTotals.entries
            .filter { it.value > 0.0 }
            .sortedByDescending { it.value }
            .map { (type, amount) ->
                InvestmentTypeBreakdown(
                    type = type,
                    totalAmount = amount,
                    percentage = ((amount / total) * 100).toFloat()
                )
            }
    }

    // Analytics: Dynamic Weekly Spending (Mon to Sun) with Essentials, Desires, Misc, and Investments
    fun getWeeklySpending(): List<DaySpending> {
        val dayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val essentialsMap = mutableMapOf<String, Double>()
        val desiresMap = mutableMapOf<String, Double>()
        val miscMap = mutableMapOf<String, Double>()
        val invMap = mutableMapOf<String, Double>()

        dayLabels.forEach {
            essentialsMap[it] = 0.0
            desiresMap[it] = 0.0
            miscMap[it] = 0.0
            invMap[it] = 0.0
        }

        val cal = Calendar.getInstance()
        for (exp in expenses) {
            var matchedDay: String? = null
            val date = parseExpenseDate(exp.date)
            if (date != null) {
                cal.time = date
                matchedDay = when (cal.get(Calendar.DAY_OF_WEEK)) {
                    Calendar.MONDAY -> "Mon"
                    Calendar.TUESDAY -> "Tue"
                    Calendar.WEDNESDAY -> "Wed"
                    Calendar.THURSDAY -> "Thu"
                    Calendar.FRIDAY -> "Fri"
                    Calendar.SATURDAY -> "Sat"
                    Calendar.SUNDAY -> "Sun"
                    else -> null
                }
            }

            if (matchedDay == null) {
                for (day in dayLabels) {
                    if (exp.date.contains(day, ignoreCase = true)) {
                        matchedDay = day
                        break
                    }
                }
            }

            val dayKey = matchedDay ?: "Mon"

            when (exp.category) {
                ExpenseCategory.ESSENTIALS -> essentialsMap[dayKey] = (essentialsMap[dayKey] ?: 0.0) + exp.amount
                ExpenseCategory.DESIRES -> desiresMap[dayKey] = (desiresMap[dayKey] ?: 0.0) + exp.amount
                ExpenseCategory.MISCELLANEOUS -> miscMap[dayKey] = (miscMap[dayKey] ?: 0.0) + exp.amount
                ExpenseCategory.INVESTMENTS -> invMap[dayKey] = (invMap[dayKey] ?: 0.0) + exp.amount
            }
        }

        for (inv in investments) {
            val date = parseExpenseDate(inv.startDate)
            if (date != null) {
                cal.time = date
                val dayKey = when (cal.get(Calendar.DAY_OF_WEEK)) {
                    Calendar.MONDAY -> "Mon"
                    Calendar.TUESDAY -> "Tue"
                    Calendar.WEDNESDAY -> "Wed"
                    Calendar.THURSDAY -> "Thu"
                    Calendar.FRIDAY -> "Fri"
                    Calendar.SATURDAY -> "Sat"
                    Calendar.SUNDAY -> "Sun"
                    else -> "Mon"
                }
                invMap[dayKey] = (invMap[dayKey] ?: 0.0) + inv.amount
            }
        }

        return dayLabels.map { label ->
            DaySpending(
                dayLabel = label,
                essentials = essentialsMap[label] ?: 0.0,
                desires = desiresMap[label] ?: 0.0,
                miscellaneous = miscMap[label] ?: 0.0,
                investments = invMap[label] ?: 0.0
            )
        }
    }

    // Analytics: Dynamic Yearly Spending by Quarter (Q1-Q4) with Consumer Spending & Investments
    fun getYearlySpending(): List<QuarterSpending> {
        val quarters = listOf("Jan-Mar", "Apr-Jun", "Jul-Sep", "Oct-Dec")
        val quarterSpent = mutableMapOf("Jan-Mar" to 0.0, "Apr-Jun" to 0.0, "Jul-Sep" to 0.0, "Oct-Dec" to 0.0)
        val quarterInv = mutableMapOf("Jan-Mar" to 0.0, "Apr-Jun" to 0.0, "Jul-Sep" to 0.0, "Oct-Dec" to 0.0)

        val cal = Calendar.getInstance()
        for (exp in expenses) {
            var qKey = "Oct-Dec"
            val date = parseExpenseDate(exp.date)
            if (date != null) {
                cal.time = date
                val month = cal.get(Calendar.MONTH)
                qKey = when (month) {
                    in 0..2 -> "Jan-Mar"
                    in 3..5 -> "Apr-Jun"
                    in 6..8 -> "Jul-Sep"
                    else -> "Oct-Dec"
                }
            }
            if (exp.category == ExpenseCategory.INVESTMENTS) {
                quarterInv[qKey] = (quarterInv[qKey] ?: 0.0) + exp.amount
            } else {
                quarterSpent[qKey] = (quarterSpent[qKey] ?: 0.0) + exp.amount
            }
        }

        for (inv in investments) {
            val date = parseExpenseDate(inv.startDate)
            val month = if (date != null) {
                cal.time = date
                cal.get(Calendar.MONTH)
            } else {
                Calendar.getInstance().get(Calendar.MONTH)
            }
            val qKey = when (month) {
                in 0..2 -> "Jan-Mar"
                in 3..5 -> "Apr-Jun"
                in 6..8 -> "Jul-Sep"
                else -> "Oct-Dec"
            }
            quarterInv[qKey] = (quarterInv[qKey] ?: 0.0) + inv.amount
        }

        return quarters.map { q ->
            QuarterSpending(
                quarterLabel = q,
                amount = quarterSpent[q] ?: 0.0,
                investments = quarterInv[q] ?: 0.0
            )
        }
    }

    // Analytics: Category Breakdown grouped by subcategory across complete historical expenses
    fun getSubcategorySpending(category: ExpenseCategory): List<Pair<String, Double>> {
        val filtered = expenses.filter { it.category == category }
        if (filtered.isEmpty()) return emptyList()
        val map = mutableMapOf<String, Double>()
        for (exp in filtered) {
            val key = exp.subcategory.trim().ifEmpty { "General" }
            map[key] = (map[key] ?: 0.0) + exp.amount
        }
        return map.entries.sortedByDescending { it.value }.map { it.key to it.value }
    }

    // Analytics: Category Breakdown grouped by subcategory for a specific list of expenses
    fun getSubcategorySpending(category: ExpenseCategory, items: List<ExpenseItem>): List<Pair<String, Double>> {
        val filtered = items.filter { it.category == category }
        if (filtered.isEmpty()) return emptyList()
        val map = mutableMapOf<String, Double>()
        for (exp in filtered) {
            val key = exp.subcategory.trim().ifEmpty { "General" }
            map[key] = (map[key] ?: 0.0) + exp.amount
        }
        return map.entries.sortedByDescending { it.value }.map { it.key to it.value }
    }

    // Investment Subcategories Breakdown from complete historical data
    fun getInvestmentBreakdown(): List<Pair<String, Double>> {
        return getInvestmentBreakdown(investments, expenses)
    }

    // Investment Subcategories Breakdown for specific lists of investments and expenses
    fun getInvestmentBreakdown(
        invList: List<InvestmentItem>,
        expList: List<ExpenseItem>
    ): List<Pair<String, Double>> {
        val map = mutableMapOf<String, Double>()
        for (inv in invList) {
            val key = inv.type.displayName
            map[key] = (map[key] ?: 0.0) + inv.amount
        }
        for (exp in expList.filter { it.category == ExpenseCategory.INVESTMENTS }) {
            val key = exp.subcategory.trim().ifEmpty { "Other" }
            map[key] = (map[key] ?: 0.0) + exp.amount
        }
        return map.entries.sortedByDescending { it.value }.map { it.key to it.value }
    }

    // Analytics: Period-filtered Expenses (Daily, Monthly, Yearly)
    fun getPeriodExpenses(
        timeframe: AnalyticsTimeframe,
        dayOffset: Int = 0,
        monthOffset: Int = 0,
        yearOffset: Int = 0
    ): List<ExpenseItem> {
        val targetCal = Calendar.getInstance()
        when (timeframe) {
            AnalyticsTimeframe.DAILY -> {
                targetCal.add(Calendar.DAY_OF_YEAR, dayOffset)
                val targetYear = targetCal.get(Calendar.YEAR)
                val targetDayOfYear = targetCal.get(Calendar.DAY_OF_YEAR)
                val dayFormat = SimpleDateFormat("MMM d, yyyy", Locale.US)
                val dayStr = dayFormat.format(targetCal.time)

                return expenses.filter { exp ->
                    val date = parseExpenseDate(exp.date)
                    if (date != null) {
                        val c = Calendar.getInstance()
                        c.time = date
                        c.get(Calendar.YEAR) == targetYear && c.get(Calendar.DAY_OF_YEAR) == targetDayOfYear
                    } else {
                        exp.date.contains(dayStr, ignoreCase = true)
                    }
                }
            }
            AnalyticsTimeframe.MONTHLY -> {
                targetCal.add(Calendar.MONTH, monthOffset)
                val targetYear = targetCal.get(Calendar.YEAR)
                val targetMonth = targetCal.get(Calendar.MONTH)
                val monthName = SimpleDateFormat("MMMM", Locale.US).format(targetCal.time)
                val shortMonth = SimpleDateFormat("MMM", Locale.US).format(targetCal.time)

                return expenses.filter { exp ->
                    val date = parseExpenseDate(exp.date)
                    if (date != null) {
                        val c = Calendar.getInstance()
                        c.time = date
                        c.get(Calendar.YEAR) == targetYear && c.get(Calendar.MONTH) == targetMonth
                    } else {
                        val lower = exp.date.lowercase(Locale.US)
                        lower.contains(targetYear.toString()) &&
                                (lower.contains(monthName.lowercase(Locale.US)) || lower.contains(shortMonth.lowercase(Locale.US)))
                    }
                }
            }
            AnalyticsTimeframe.YEARLY -> {
                targetCal.add(Calendar.YEAR, yearOffset)
                val targetYear = targetCal.get(Calendar.YEAR)

                return expenses.filter { exp ->
                    val date = parseExpenseDate(exp.date)
                    if (date != null) {
                        val c = Calendar.getInstance()
                        c.time = date
                        c.get(Calendar.YEAR) == targetYear
                    } else {
                        exp.date.contains(targetYear.toString())
                    }
                }
            }
        }
    }

    // Analytics: Period-filtered Investments (Daily, Monthly, Yearly)
    fun getPeriodInvestments(
        timeframe: AnalyticsTimeframe,
        dayOffset: Int = 0,
        monthOffset: Int = 0,
        yearOffset: Int = 0
    ): List<InvestmentItem> {
        val targetCal = Calendar.getInstance()
        when (timeframe) {
            AnalyticsTimeframe.DAILY -> {
                targetCal.add(Calendar.DAY_OF_YEAR, dayOffset)
                val targetYear = targetCal.get(Calendar.YEAR)
                val targetDayOfYear = targetCal.get(Calendar.DAY_OF_YEAR)
                val dayFormat = SimpleDateFormat("MMM d, yyyy", Locale.US)
                val dayStr = dayFormat.format(targetCal.time)

                return investments.filter { inv ->
                    val date = parseExpenseDate(inv.startDate)
                    if (date != null) {
                        val c = Calendar.getInstance()
                        c.time = date
                        c.get(Calendar.YEAR) == targetYear && c.get(Calendar.DAY_OF_YEAR) == targetDayOfYear
                    } else {
                        inv.startDate.contains(dayStr, ignoreCase = true)
                    }
                }
            }
            AnalyticsTimeframe.MONTHLY -> {
                targetCal.add(Calendar.MONTH, monthOffset)
                val targetYear = targetCal.get(Calendar.YEAR)
                val targetMonth = targetCal.get(Calendar.MONTH)
                val monthName = SimpleDateFormat("MMMM", Locale.US).format(targetCal.time)
                val shortMonth = SimpleDateFormat("MMM", Locale.US).format(targetCal.time)

                return investments.filter { inv ->
                    val date = parseExpenseDate(inv.startDate)
                    if (date != null) {
                        val c = Calendar.getInstance()
                        c.time = date
                        c.get(Calendar.YEAR) == targetYear && c.get(Calendar.MONTH) == targetMonth
                    } else {
                        val lower = inv.startDate.lowercase(Locale.US)
                        lower.contains(targetYear.toString()) &&
                                (lower.contains(monthName.lowercase(Locale.US)) || lower.contains(shortMonth.lowercase(Locale.US)))
                    }
                }
            }
            AnalyticsTimeframe.YEARLY -> {
                targetCal.add(Calendar.YEAR, yearOffset)
                val targetYear = targetCal.get(Calendar.YEAR)

                return investments.filter { inv ->
                    val date = parseExpenseDate(inv.startDate)
                    if (date != null) {
                        val c = Calendar.getInstance()
                        c.time = date
                        c.get(Calendar.YEAR) == targetYear
                    } else {
                        inv.startDate.contains(targetYear.toString())
                    }
                }
            }
        }
    }

    // Analytics: Format Period Label for Navigator
    fun getPeriodLabel(
        timeframe: AnalyticsTimeframe,
        dayOffset: Int = 0,
        monthOffset: Int = 0,
        yearOffset: Int = 0
    ): String {
        val cal = Calendar.getInstance()
        return when (timeframe) {
            AnalyticsTimeframe.DAILY -> {
                cal.add(Calendar.DAY_OF_YEAR, dayOffset)
                when (dayOffset) {
                    0 -> "Today • " + SimpleDateFormat("MMM d, yyyy", Locale.US).format(cal.time)
                    -1 -> "Yesterday • " + SimpleDateFormat("MMM d, yyyy", Locale.US).format(cal.time)
                    else -> SimpleDateFormat("EEE, MMM d, yyyy", Locale.US).format(cal.time)
                }
            }
            AnalyticsTimeframe.MONTHLY -> {
                cal.add(Calendar.MONTH, monthOffset)
                SimpleDateFormat("MMMM yyyy", Locale.US).format(cal.time)
            }
            AnalyticsTimeframe.YEARLY -> {
                cal.add(Calendar.YEAR, yearOffset)
                "Year " + SimpleDateFormat("yyyy", Locale.US).format(cal.time)
            }
        }
    }

    data class PortfolioMetrics(
        val totalInvested: Double,
        val expectedMaturityValue: Double,
        val totalGain: Double,
        val averageReturnRate: Double,
        val activeAssetsCount: Int
    )

    fun getPortfolioMetrics(
        invList: List<InvestmentItem> = investments,
        expList: List<ExpenseItem> = expenses
    ): PortfolioMetrics {
        val totalInv = invList.sumOf { it.amount } + expList.filter { it.category == ExpenseCategory.INVESTMENTS }.sumOf { it.amount }
        val totalMaturity = invList.sumOf { if (it.expectedMaturityValue > 0) it.expectedMaturityValue else it.amount } +
                expList.filter { it.category == ExpenseCategory.INVESTMENTS }.sumOf { it.amount }
        val gain = maxOf(0.0, totalMaturity - totalInv)
        val rateList = invList.filter { it.annualInterestRate > 0 }
        val avgRate = if (rateList.isNotEmpty()) rateList.map { it.annualInterestRate }.average() else 0.0
        val activeCount = invList.size + expList.filter { it.category == ExpenseCategory.INVESTMENTS }.size

        return PortfolioMetrics(
            totalInvested = totalInv,
            expectedMaturityValue = totalMaturity,
            totalGain = gain,
            averageReturnRate = avgRate,
            activeAssetsCount = activeCount
        )
    }
}
