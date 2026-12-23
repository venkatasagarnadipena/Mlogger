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
import java.util.TimeZone
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

object AppDataRepository {
    const val MAX_PLANS = 1

    private const val PREFS_NAME = "mlogger_app_prefs"
    private const val KEY_INITIALIZED = "key_initialized"

    private var appContext: Context? = null
    private var dbHelper: MLoggerDatabaseHelper? = null
    @Volatile
    private var isInitializedInMemory = false

    // Tracks if app is currently in foreground to suppress notifications while active
    var isAppInForeground by mutableStateOf(false)

    // Incremented when calendar day/date changes or app resumes so date-dependent UI recalculates immediately
    var dateRefreshTick by mutableStateOf(0)
        private set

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

    // Default preset subcategories per category (excluding generic "Others" catch-all)
    val defaultSubcategories: Map<ExpenseCategory, List<String>> = mapOf(
        ExpenseCategory.ESSENTIALS to listOf("Groceries", "Rent", "Utilities", "Transportation", "Healthcare"),
        ExpenseCategory.DESIRES to listOf("Dining Out", "Entertainment", "Hobbies", "Shopping", "Travel"),
        ExpenseCategory.MISCELLANEOUS to listOf("Gifts & Donations", "Personal Care", "Maintenance", "Fees & Charges", "General"),
        ExpenseCategory.INVESTMENTS to listOf("Stocks", "Bonds", "Crypto", "Funds", "Gold", "Savings Account")
    )

    // User-created custom subcategories per category (persisted locally)
    val customSubcategories = androidx.compose.runtime.mutableStateMapOf<ExpenseCategory, List<String>>()

    fun getSubcategoriesForCategory(category: ExpenseCategory): List<String> {
        val defaults = defaultSubcategories[category].orEmpty()
        val savedCustom = customSubcategories[category].orEmpty()
        val fromExpenses = expenses
            .asSequence()
            .filter { it.category == category }
            .map { it.subcategory.trim() }
            .filter {
                it.isNotEmpty() &&
                    !it.equals("Others", ignoreCase = true) &&
                    !it.equals("Other", ignoreCase = true)
            }

        val result = mutableListOf<String>()
        val seenLower = mutableSetOf<String>()
        fun addUnique(candidate: String) {
            val trimmed = candidate.trim()
            if (trimmed.isEmpty()) return
            val key = trimmed.lowercase(Locale.US)
            if (seenLower.add(key)) {
                result.add(trimmed)
            }
        }
        defaults.forEach(::addUnique)
        savedCustom.forEach(::addUnique)
        fromExpenses.forEach(::addUnique)
        return result
    }

    fun addCustomSubcategory(category: ExpenseCategory, name: String): String {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return ""
        val defaults = defaultSubcategories[category].orEmpty()
        if (defaults.any { it.equals(trimmed, ignoreCase = true) }) {
            return defaults.first { it.equals(trimmed, ignoreCase = true) }
        }
        val existingCustom = customSubcategories[category].orEmpty()
        val existingMatch = existingCustom.firstOrNull { it.equals(trimmed, ignoreCase = true) }
        if (existingMatch != null) {
            return existingMatch
        }
        customSubcategories[category] = existingCustom + trimmed
        persistCustomSubcategories()
        return trimmed
    }

    private fun serializeCustomSubcategories(): String {
        val root = JSONObject()
        for ((cat, list) in customSubcategories) {
            if (list.isNotEmpty()) {
                val arr = JSONArray()
                list.forEach { arr.put(it) }
                root.put(cat.name, arr)
            }
        }
        return root.toString()
    }

    private fun loadCustomSubcategoriesFromJson(jsonStr: String?) {
        customSubcategories.clear()
        if (jsonStr.isNullOrBlank()) return
        try {
            val root = JSONObject(jsonStr)
            for (cat in ExpenseCategory.entries) {
                if (root.has(cat.name)) {
                    val arr = root.getJSONArray(cat.name)
                    val list = mutableListOf<String>()
                    for (i in 0 until arr.length()) {
                        val item = arr.optString(i, "").trim()
                        if (item.isNotEmpty() && list.none { it.equals(item, ignoreCase = true) }) {
                            list.add(item)
                        }
                    }
                    if (list.isNotEmpty()) {
                        customSubcategories[cat] = list
                    }
                }
            }
        } catch (_: Exception) {}
    }

    private fun persistCustomSubcategories() {
        dbHelper?.setSetting(
            MLoggerDatabaseHelper.SETTING_CUSTOM_SUBCATEGORIES,
            serializeCustomSubcategories()
        )
    }

    // Pending Extracted Transactions (from SMS, PDF statements, and receipts awaiting user review)
    val pendingExtractedTransactions = mutableStateListOf<ExtractedTransaction>()

    private val pendingLock = Any()
    private val pendingTransactionsCache = mutableListOf<ExtractedTransaction>()
    private val autoDetectionExecutor: ExecutorService by lazy {
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "mlogger-autodetect").apply { isDaemon = true }
        }
    }

    fun runOnAutoDetectionExecutor(task: () -> Unit) {
        autoDetectionExecutor.execute(task)
    }

    private fun syncPendingStateList() {
        val snapshot = synchronized(pendingLock) { pendingTransactionsCache.toList() }
        val mainLooper = try {
            android.os.Looper.getMainLooper()
        } catch (_: Throwable) {
            null
        }
        val applyToStateList = {
            val latestSnapshot = synchronized(pendingLock) { pendingTransactionsCache.toList() }
            if (pendingExtractedTransactions.toList() != latestSnapshot) {
                pendingExtractedTransactions.clear()
                pendingExtractedTransactions.addAll(latestSnapshot)
            }
        }
        if (mainLooper != null && android.os.Looper.myLooper() != mainLooper) {
            android.os.Handler(mainLooper).post { applyToStateList() }
        } else {
            if (pendingExtractedTransactions.toList() != snapshot) {
                pendingExtractedTransactions.clear()
                pendingExtractedTransactions.addAll(snapshot)
            }
        }
    }

    fun addPendingExtractedTransaction(item: ExtractedTransaction): Boolean {
        return addPendingExtractedTransactions(listOf(item)).isNotEmpty()
    }

    fun addPendingExtractedTransactions(items: List<ExtractedTransaction>): List<ExtractedTransaction> {
        if (items.isEmpty()) return emptyList()
        val addedItems = mutableListOf<ExtractedTransaction>()
        synchronized(pendingLock) {
            // Keep test-seeded Compose lists synchronized when running without SQLite
            if (pendingTransactionsCache.isEmpty() && pendingExtractedTransactions.isNotEmpty() && dbHelper == null) {
                pendingTransactionsCache.addAll(pendingExtractedTransactions)
            }
            for (item in items) {
                val isDuplicate = pendingTransactionsCache.any { existing ->
                    isDuplicatePendingTransaction(existing, item)
                }
                if (!isDuplicate) {
                    pendingTransactionsCache.add(0, item)
                    addedItems.add(item)
                }
            }
            if (addedItems.isNotEmpty()) {
                dbHelper?.insertPendingTransactionsAtTop(addedItems)
            }
        }
        if (addedItems.isNotEmpty()) {
            syncPendingStateList()
        }
        return addedItems
    }

    fun isAlreadyRecordedAutoTransaction(incoming: ExtractedTransaction): Boolean {
        val incomingRef = extractRefToken(incoming)
        val existingList = expenses.toList()
        return existingList.any { exp ->
            val sameAmount = kotlin.math.abs(exp.amount - incoming.amount) < 0.01
            if (!sameAmount || !sameCalendarDay(exp.date, incoming.date)) {
                false
            } else if (incomingRef != null && exp.note.contains(incomingRef, ignoreCase = true)) {
                true
            } else {
                exp.timestamp.isNotBlank() &&
                    incoming.timestamp.isNotBlank() &&
                    timestampsClose(exp.timestamp, incoming.timestamp, maxDiffMinutes = 1) &&
                    exp.subcategory.equals(incoming.subcategory, ignoreCase = true)
            }
        }
    }

    private fun isDuplicatePendingTransaction(
        existing: ExtractedTransaction,
        incoming: ExtractedTransaction
    ): Boolean {
        if (existing.id == incoming.id) return true

        val sameAmount = kotlin.math.abs(existing.amount - incoming.amount) < 0.01
        if (!sameAmount || existing.type != incoming.type) return false
        if (!sameCalendarDay(existing.date, incoming.date)) return false

        val normExisting = normalizeRawTextForDedup(existing.rawText)
        val normIncoming = normalizeRawTextForDedup(incoming.rawText)
        if (normExisting.length >= 16 && normIncoming.length >= 16) {
            if (normExisting == normIncoming ||
                normExisting.contains(normIncoming) ||
                normIncoming.contains(normExisting)
            ) {
                return true
            }
        }

        val refExisting = extractRefToken(existing)
        val refIncoming = extractRefToken(incoming)
        if (refExisting != null && refIncoming != null) {
            return refExisting == refIncoming
        }

        if (existing.source == ExtractionSource.SMS &&
            incoming.source == ExtractionSource.SMS &&
            timestampsClose(existing.timestamp, incoming.timestamp, maxDiffMinutes = 2)
        ) {
            val genericNames = setOf(
                "", "bank", "bank alert", "bank sms", "upi", "upi merchant",
                "phonepe payee", "paytm payee", "google pay payee", "unidentified vendor"
            )
            val m1 = existing.merchant.trim().lowercase(Locale.US)
            val m2 = incoming.merchant.trim().lowercase(Locale.US)
            val compatibleMerchant = m1 == m2 ||
                m1 in genericNames ||
                m2 in genericNames ||
                (m1.length >= 3 && m2.length >= 3 && (m1.contains(m2) || m2.contains(m1)))
            val sameSubcategory = !existing.subcategory.equals("General", ignoreCase = true) &&
                existing.subcategory.equals(incoming.subcategory, ignoreCase = true)
            if (compatibleMerchant || sameSubcategory) {
                return true
            }
        }

        return false
    }

    private fun normalizeRawTextForDedup(rawText: String): String {
        if (rawText.isBlank()) return ""
        var text = rawText.trim().lowercase(Locale.US)
            .replace(Regex("""\s+"""), " ")
            .replace(Regex("""^\d+\s+new\s+messages?\s*:\s*"""), "")

        val colonIdx = text.indexOf(':')
        if (colonIdx in 1..38) {
            val prefix = text.substring(0, colonIdx)
            val isSemanticOrTimePrefix = Regex("""(?i)\b(?:rs|inr|amt|amount|bal|utr|ref|txn|order|paid|debited|credited)\b|\d$""")
                .containsMatchIn(prefix)
            if (!isSemanticOrTimePrefix) {
                text = text.substring(colonIdx + 1).trim()
            }
        }

        return text
            .replace(Regex("""\b(?:rs|re)\.?\s*:?\s*([0-9])"""), "₹$1")
            .replace(Regex("""\binr\s*:?\s*([0-9])"""), "₹$1")
            .take(220)
    }

    private fun extractRefToken(tx: ExtractedTransaction): String? {
        val sources = listOfNotNull(tx.accountOrCard, tx.note)
        val regex = Regex("""(?i)\b(?:utr|ref)\s*[:=]\s*([A-Za-z0-9_-]{6,35})""")
        for (src in sources) {
            val match = regex.find(src)
            if (match != null) {
                return match.groupValues[1].uppercase(Locale.US)
            }
        }
        return null
    }

    private fun sameCalendarDay(dateA: String, dateB: String): Boolean {
        if (dateA.trim().equals(dateB.trim(), ignoreCase = true)) return true
        val parsedA = parseExpenseDate(dateA) ?: return false
        val parsedB = parseExpenseDate(dateB) ?: return false
        return toEpochDay(parsedA) == toEpochDay(parsedB)
    }

    private fun timestampsClose(tsA: String, tsB: String, maxDiffMinutes: Int): Boolean {
        if (tsA.isBlank() || tsB.isBlank()) return false
        if (tsA.trim().equals(tsB.trim(), ignoreCase = true)) return true
        val minA = parseMinuteOfDay(tsA) ?: return false
        val minB = parseMinuteOfDay(tsB) ?: return false
        val diff = kotlin.math.abs(minA - minB)
        return diff <= maxDiffMinutes || kotlin.math.abs(diff - 1440) <= maxDiffMinutes
    }

    private fun parseMinuteOfDay(ts: String): Int? {
        val match = Regex("""(?i)(\d{1,2}):(\d{2})(?::\d{2})?\s*([ap]m)?""").find(ts.trim()) ?: return null
        val rawHour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: return null
        val amPm = match.groupValues[3]
        if (minute !in 0..59) return null
        val hour24 = when {
            amPm.equals("am", ignoreCase = true) -> if (rawHour == 12) 0 else rawHour
            amPm.equals("pm", ignoreCase = true) -> if (rawHour < 12) rawHour + 12 else rawHour
            else -> rawHour
        }
        if (hour24 !in 0..23) return null
        return hour24 * 60 + minute
    }

    private fun prependExpensesToStateList(newExpenses: List<ExpenseItem>) {
        if (newExpenses.isEmpty()) return
        val applyToStateList = {
            val existingIds = expenses.map { it.id }.toSet()
            val toInsert = newExpenses.filterNot { it.id in existingIds }
            if (toInsert.isNotEmpty()) {
                expenses.addAll(0, toInsert)
            }
        }
        val mainLooper = try {
            android.os.Looper.getMainLooper()
        } catch (_: Throwable) {
            null
        }
        if (mainLooper != null && android.os.Looper.myLooper() != mainLooper) {
            android.os.Handler(mainLooper).post { applyToStateList() }
        } else {
            applyToStateList()
        }
    }

    fun removePendingExtractedTransaction(id: String): Boolean {
        val removed = synchronized(pendingLock) {
            if (pendingTransactionsCache.isEmpty() && pendingExtractedTransactions.isNotEmpty() && dbHelper == null) {
                pendingTransactionsCache.addAll(pendingExtractedTransactions)
            }
            val r = pendingTransactionsCache.removeAll { it.id == id }
            if (r) {
                dbHelper?.deletePendingTransaction(id)
            }
            r
        }
        val hadInStateList = pendingExtractedTransactions.any { it.id == id }
        if (removed || hadInStateList) {
            syncPendingStateList()
        }
        return removed || hadInStateList
    }

    fun updatePendingExtractedTransaction(updated: ExtractedTransaction) {
        synchronized(pendingLock) {
            val index = pendingTransactionsCache.indexOfFirst { it.id == updated.id }
            if (index != -1) {
                pendingTransactionsCache[index] = updated
            }
            dbHelper?.updatePendingTransaction(updated)
        }
        syncPendingStateList()
    }

    fun approvePendingTransactionById(id: String): ExtractedTransaction? {
        val targetPlanId = activePlan?.id ?: ""
        var approvedItem: ExtractedTransaction? = null
        var newExpense: ExpenseItem? = null
        var changed = false

        synchronized(pendingLock) {
            if (pendingTransactionsCache.isEmpty() && pendingExtractedTransactions.isNotEmpty() && dbHelper == null) {
                pendingTransactionsCache.addAll(pendingExtractedTransactions)
            }
            val index = pendingTransactionsCache.indexOfFirst { it.id == id }
            if (index != -1) {
                val item = pendingTransactionsCache.removeAt(index)
                changed = true
                if (isAlreadyRecordedAutoTransaction(item)) {
                    dbHelper?.deletePendingTransaction(id)
                } else {
                    val expense = item.toExpenseItem(planId = targetPlanId)
                    dbHelper?.insertExpensesAtTop(listOf(expense))
                    dbHelper?.deletePendingTransaction(id)
                    approvedItem = item
                    newExpense = expense
                }
            }
        }

        newExpense?.let { prependExpensesToStateList(listOf(it)) }
        if (changed) {
            syncPendingStateList()
        }
        return approvedItem
    }

    fun approveAndSaveExtractedTransactions(items: List<ExtractedTransaction>) {
        if (items.isEmpty()) return
        val targetPlanId = activePlan?.id ?: ""
        val newExpenses = items.map { it.toExpenseItem(planId = targetPlanId) }
        val idsToRemove = items.map { it.id }.toSet()

        synchronized(pendingLock) {
            if (pendingTransactionsCache.isEmpty() && pendingExtractedTransactions.isNotEmpty() && dbHelper == null) {
                pendingTransactionsCache.addAll(pendingExtractedTransactions)
            }
            pendingTransactionsCache.removeAll { idsToRemove.contains(it.id) }
            dbHelper?.insertExpensesAtTop(newExpenses)
            dbHelper?.deletePendingTransactions(idsToRemove)
        }
        prependExpensesToStateList(newExpenses)
        syncPendingStateList()
    }

    internal fun clearPendingTransactionsForTest() {
        synchronized(pendingLock) {
            pendingTransactionsCache.clear()
        }
        syncPendingStateList()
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
            "MMM d, yyyy",
            "MMM dd, yyyy",
            "MMMM d, yyyy",
            "MMMM dd, yyyy",
            "yyyy-MM-dd",
            "d MMM yyyy",
            "dd MMM yyyy",
            "d MMM, yyyy",
            "dd MMM, yyyy",
            "dd/MM/yyyy",
            "dd-MM-yyyy",
            "MM/dd/yyyy",
            "MM-dd-yyyy",
            "dd/MM/yy",
            "dd-MM-yy",
            "MMM yyyy",
            "MMMM yyyy",
            "MMM d",
            "d MMM"
        )
        for (pattern in formats) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                    isLenient = false
                }
                val parsed = fmt.parse(trimmed)
                if (parsed != null) {
                    if (!pattern.contains("yy")) {
                        val cal = Calendar.getInstance()
                        val currentYr = cal.get(Calendar.YEAR)
                        cal.time = parsed
                        cal.set(Calendar.YEAR, currentYr)
                        return cal.time
                    }
                    return parsed
                }
            } catch (_: Exception) {}
        }
        return null
    }

    private val utcTimeZone: TimeZone = TimeZone.getTimeZone("UTC")
    private const val MILLIS_PER_DAY = 86_400_000L

    data class ExpenseValidityInfo(
        val cycleLabel: String,
        val totalDays: Int,
        val remainingDays: Int,
        val startsInDays: Int,
        val validUntilFormatted: String,
        val dailyRate: Double,
        val isExpired: Boolean
    )

    fun toEpochDay(year: Int, monthZeroBased: Int, dayOfMonth: Int): Long {
        val utc = Calendar.getInstance(utcTimeZone)
        utc.clear()
        utc.set(year, monthZeroBased, dayOfMonth, 0, 0, 0)
        return utc.timeInMillis / MILLIS_PER_DAY
    }

    fun toEpochDay(date: Date): Long {
        val local = Calendar.getInstance().apply { time = date }
        return toEpochDay(
            local.get(Calendar.YEAR),
            local.get(Calendar.MONTH),
            local.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun currentEpochDay(): Long = toEpochDay(Date())

    fun formatEpochDay(epochDay: Long): String {
        val fmt = SimpleDateFormat("MMM d, yyyy", Locale.US).apply {
            timeZone = utcTimeZone
        }
        return fmt.format(Date(epochDay * MILLIS_PER_DAY))
    }

    fun computeCoverageEndAndDays(
        startDateStr: String,
        billingCycle: BillingCycle,
        customDays: Int = 1,
        customValidUntil: String = ""
    ): Pair<Int, String> {
        val startDate = parseExpenseDate(startDateStr) ?: Date()
        val startCal = Calendar.getInstance().apply { time = startDate }
        val startDay = toEpochDay(startDate)

        return when (billingCycle) {
            BillingCycle.ONE_TIME -> 1 to ""
            BillingCycle.MONTHLY -> {
                val endCal = (startCal.clone() as Calendar).apply {
                    add(Calendar.MONTH, 1)
                    add(Calendar.DAY_OF_YEAR, -1)
                }
                val endDay = maxOf(startDay, toEpochDay(endCal.time))
                val days = (endDay - startDay + 1).toInt().coerceAtLeast(1)
                days to formatEpochDay(endDay)
            }
            BillingCycle.YEARLY -> {
                val endCal = (startCal.clone() as Calendar).apply {
                    add(Calendar.YEAR, 1)
                    add(Calendar.DAY_OF_YEAR, -1)
                }
                val endDay = maxOf(startDay, toEpochDay(endCal.time))
                val days = (endDay - startDay + 1).toInt().coerceAtLeast(1)
                days to formatEpochDay(endDay)
            }
            BillingCycle.CUSTOM -> {
                if (customDays > 1) {
                    val endDay = startDay + customDays - 1
                    customDays to formatEpochDay(endDay)
                } else if (customValidUntil.isNotBlank()) {
                    val endDate = parseExpenseDate(customValidUntil)
                    if (endDate != null) {
                        val endDay = maxOf(startDay, toEpochDay(endDate))
                        val days = (endDay - startDay + 1).toInt().coerceAtLeast(1)
                        days to formatEpochDay(endDay)
                    } else {
                        1 to ""
                    }
                } else {
                    1 to ""
                }
            }
        }
    }

    fun getExpenseCoverageEpochDays(exp: ExpenseItem): Pair<Long, Long>? {
        val startDate = parseExpenseDate(exp.date) ?: return null
        val startDay = toEpochDay(startDate)
        if (!exp.isAmortized) return startDay to startDay

        val endDay = when {
            exp.coverageDays > 1 -> startDay + exp.coverageDays - 1
            exp.validUntil.isNotBlank() -> {
                parseExpenseDate(exp.validUntil)?.let { maxOf(startDay, toEpochDay(it)) }
                    ?: run {
                        val (days, _) = computeCoverageEndAndDays(exp.date, exp.billingCycle)
                        startDay + days - 1
                    }
            }
            else -> {
                val (days, _) = computeCoverageEndAndDays(exp.date, exp.billingCycle)
                startDay + days - 1
            }
        }
        return startDay to maxOf(startDay, endDay)
    }

    fun getExpenseDailyRate(exp: ExpenseItem): Double {
        val cov = getExpenseCoverageEpochDays(exp)
        return if (cov != null) {
            val totalDays = (cov.second - cov.first + 1).coerceAtLeast(1L)
            exp.amount / totalDays.toDouble()
        } else {
            exp.dailyAmortizedAmount
        }
    }

    fun getExpenseShareForRange(exp: ExpenseItem, rangeStartDay: Long, rangeEndDay: Long): Double {
        val cov = getExpenseCoverageEpochDays(exp) ?: return 0.0
        val overlapStart = maxOf(cov.first, rangeStartDay)
        val overlapEnd = minOf(cov.second, rangeEndDay)
        if (overlapEnd < overlapStart) return 0.0
        val overlapDays = overlapEnd - overlapStart + 1
        val totalDays = (cov.second - cov.first + 1).coerceAtLeast(1L)
        if (overlapDays == totalDays) return exp.amount
        return (exp.amount / totalDays.toDouble()) * overlapDays.toDouble()
    }

    fun getExpenseShareUpTo(exp: ExpenseItem, referenceDay: Long = currentEpochDay()): Double {
        val cov = getExpenseCoverageEpochDays(exp) ?: return exp.amount
        return getExpenseShareForRange(exp, cov.first, referenceDay)
    }

    fun getSpentUpTo(referenceDay: Long = currentEpochDay()): Double {
        return expenses
            .filter { it.category != ExpenseCategory.INVESTMENTS }
            .sumOf { getExpenseShareUpTo(it, referenceDay) }
    }

    fun getInvestmentsUpTo(referenceDay: Long = currentEpochDay()): List<InvestmentItem> {
        return investments.filter { inv ->
            val date = parseExpenseDate(inv.startDate)
            date == null || toEpochDay(date) <= referenceDay
        }
    }

    fun getInvestmentExpensesUpTo(referenceDay: Long = currentEpochDay()): List<ExpenseItem> {
        return expenses
            .filter { it.category == ExpenseCategory.INVESTMENTS }
            .mapNotNull { exp ->
                val share = getExpenseShareUpTo(exp, referenceDay)
                if (share > 0.0) exp.copy(amount = share) else null
            }
    }

    fun getExpenseValidityInfo(
        exp: ExpenseItem,
        referenceDay: Long = currentEpochDay()
    ): ExpenseValidityInfo? {
        if (!exp.isAmortized) return null
        val cov = getExpenseCoverageEpochDays(exp)
        val totalDays: Int
        val startDay: Long
        val endDay: Long
        if (cov != null) {
            startDay = cov.first
            endDay = cov.second
            totalDays = (endDay - startDay + 1).toInt().coerceAtLeast(1)
        } else {
            totalDays = exp.effectiveCoverageDays
            startDay = referenceDay
            endDay = referenceDay + totalDays - 1
        }

        val startsInDays = if (referenceDay < startDay) (startDay - referenceDay).toInt() else 0
        val isExpired = referenceDay > endDay
        val remainingDays = when {
            isExpired -> 0
            referenceDay < startDay -> totalDays
            else -> (endDay - referenceDay + 1).toInt().coerceAtLeast(1)
        }
        val validUntilFormatted = exp.validUntil.ifBlank { formatEpochDay(endDay) }
        val cycleLabel = if (exp.billingCycle == BillingCycle.CUSTOM) {
            "${totalDays}d Custom"
        } else {
            exp.billingCycle.displayName
        }

        return ExpenseValidityInfo(
            cycleLabel = cycleLabel,
            totalDays = totalDays,
            remainingDays = remainingDays,
            startsInDays = startsInDays,
            validUntilFormatted = validUntilFormatted,
            dailyRate = exp.amount / totalDays.toDouble(),
            isExpired = isExpired
        )
    }

    fun getPlanDateRangeEpochDays(plan: Plan): Pair<Long, Long> {
        return if (plan.planType == PlanType.YEARLY) {
            val start = toEpochDay(plan.targetYear, Calendar.JANUARY, 1)
            val end = toEpochDay(plan.targetYear, Calendar.DECEMBER, 31)
            start to end
        } else {
            val monthIdx = getMonthIndex(plan.targetMonth).let {
                if (it in 0..11) it else Calendar.getInstance().get(Calendar.MONTH)
            }
            val days = getDaysInMonth(plan.targetMonth, plan.targetYear)
            val start = toEpochDay(plan.targetYear, monthIdx, 1)
            start to (start + days - 1)
        }
    }

    fun getCurrentMonthRangeEpochDays(): Pair<Long, Long> {
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH)
        val days = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val start = toEpochDay(year, month, 1)
        return start to (start + days - 1)
    }

    fun getExpenseShareInPlan(exp: ExpenseItem, plan: Plan): Double {
        if (getExpenseCoverageEpochDays(exp) != null) {
            val (pStart, pEnd) = getPlanDateRangeEpochDays(plan)
            return getExpenseShareForRange(exp, pStart, pEnd)
        }
        return if (isExpenseInPlanPeriod(exp, plan)) exp.amount else 0.0
    }

    fun isExpenseInPlanPeriod(exp: ExpenseItem, plan: Plan): Boolean {
        val cov = getExpenseCoverageEpochDays(exp)
        if (cov != null) {
            val (pStart, pEnd) = getPlanDateRangeEpochDays(plan)
            return maxOf(cov.first, pStart) <= minOf(cov.second, pEnd)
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

    fun refreshForCurrentDate() {
        checkAndPerformRollover()
        dateRefreshTick++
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

    private fun getExpenseShareInCurrentPeriod(exp: ExpenseItem): Double {
        val plan = activePlan
        if (plan != null && !isPlanForCurrentPeriod(plan)) {
            return getExpenseShareInPlan(exp, plan)
        }
        val cov = getExpenseCoverageEpochDays(exp)
        if (cov != null) {
            val (mStart, mEnd) = getCurrentMonthRangeEpochDays()
            return getExpenseShareForRange(exp, mStart, mEnd)
        }
        val dateLower = exp.date.lowercase(Locale.US)
        val curMonthLower = currentMonthName.lowercase(Locale.US)
        val shortMonth = curMonthLower.take(3)
        val matches = dateLower.contains(curMonthLower) || dateLower.contains(shortMonth) ||
                dateLower.contains("today") || dateLower.contains("yesterday") ||
                !dateLower.contains("202")
        return if (matches) exp.amount else 0.0
    }

    val currentPeriodExpenses: List<ExpenseItem>
        get() {
            val plan = activePlan
            return if (plan != null && !isPlanForCurrentPeriod(plan)) {
                expenses.filter { isExpenseInPlanPeriod(it, plan) }
            } else {
                val (mStart, mEnd) = getCurrentMonthRangeEpochDays()
                expenses.filter { exp ->
                    val cov = getExpenseCoverageEpochDays(exp)
                    if (cov != null) {
                        maxOf(cov.first, mStart) <= minOf(cov.second, mEnd)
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

    fun getCurrentMonthExpenses(referenceDay: Long = currentEpochDay()): List<ExpenseItem> {
        val cal = calendarFromEpochDay(referenceDay)
        val targetYear = cal.get(Calendar.YEAR)
        val targetMonth = cal.get(Calendar.MONTH)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val monthStart = toEpochDay(targetYear, targetMonth, 1)
        val monthEnd = monthStart + daysInMonth - 1

        val monthName = SimpleDateFormat("MMMM", Locale.US).format(cal.time).lowercase(Locale.US)
        val shortMonth = SimpleDateFormat("MMM", Locale.US).format(cal.time).lowercase(Locale.US)
        val yearStr = targetYear.toString()

        return expenses.filter { exp ->
            val cov = getExpenseCoverageEpochDays(exp)
            if (cov != null) {
                maxOf(cov.first, monthStart) <= minOf(cov.second, monthEnd)
            } else {
                val lower = exp.date.trim().lowercase(Locale.US)
                if (lower == "today") {
                    true
                } else if (lower == "yesterday") {
                    val yesterdayCal = calendarFromEpochDay(referenceDay - 1)
                    yesterdayCal.get(Calendar.YEAR) == targetYear &&
                            yesterdayCal.get(Calendar.MONTH) == targetMonth
                } else {
                    lower.contains(yearStr) && (lower.contains(monthName) || lower.contains(shortMonth))
                }
            }
        }
    }

    /**
     * Rolling 7-day transaction window: includes transactions from [referenceDay - 6 .. referenceDay]
     * (today and the previous 6 days), updating automatically each calendar day.
     */
    fun getRollingWeekExpenses(referenceDay: Long = currentEpochDay()): List<ExpenseItem> {
        val windowStart = referenceDay - 6L
        val windowEnd = referenceDay

        return expenses.filter { exp ->
            val cov = getExpenseCoverageEpochDays(exp)
            if (cov != null) {
                maxOf(cov.first, windowStart) <= minOf(cov.second, windowEnd)
            } else {
                val lower = exp.date.trim().lowercase(Locale.US)
                lower == "today" || lower == "yesterday"
            }
        }
    }

    val currentPeriodEssentialsSpent: Double
        get() = expenses
            .filter { it.category == ExpenseCategory.ESSENTIALS }
            .sumOf { getExpenseShareInCurrentPeriod(it) }

    val currentPeriodDesiresSpent: Double
        get() = expenses
            .filter { it.category == ExpenseCategory.DESIRES }
            .sumOf { getExpenseShareInCurrentPeriod(it) }

    val currentPeriodMiscellaneousSpent: Double
        get() = expenses
            .filter { it.category == ExpenseCategory.MISCELLANEOUS }
            .sumOf { getExpenseShareInCurrentPeriod(it) }

    val lifetimeTotalSpending: Double
        get() = expenses
            .filter { it.category != ExpenseCategory.INVESTMENTS }
            .sumOf { it.amount }

    val currentPeriodTotalSpending: Double
        get() = expenses
            .filter { it.category != ExpenseCategory.INVESTMENTS }
            .sumOf { getExpenseShareInCurrentPeriod(it) }

    val totalSpending: Double
        get() = activePlan?.let { getPlanTotalSpending(it.id) } ?: currentPeriodTotalSpending

    fun getPlanTotalSpending(planId: String): Double {
        val plan = plans.firstOrNull { it.id == planId } ?: activePlan ?: return currentPeriodTotalSpending
        return expenses
            .filter { it.category != ExpenseCategory.INVESTMENTS }
            .sumOf { getExpenseShareInPlan(it, plan) }
    }

    val essentialsSpent: Double
        get() = activePlan?.let { getPlanEssentialsSpent(it.id) } ?: currentPeriodEssentialsSpent

    fun getPlanEssentialsSpent(planId: String): Double {
        val plan = plans.firstOrNull { it.id == planId } ?: activePlan ?: return currentPeriodEssentialsSpent
        return expenses
            .filter { it.category == ExpenseCategory.ESSENTIALS }
            .sumOf { getExpenseShareInPlan(it, plan) }
    }

    val desiresSpent: Double
        get() = activePlan?.let { getPlanDesiresSpent(it.id) } ?: currentPeriodDesiresSpent

    fun getPlanDesiresSpent(planId: String): Double {
        val plan = plans.firstOrNull { it.id == planId } ?: activePlan ?: return currentPeriodDesiresSpent
        return expenses
            .filter { it.category == ExpenseCategory.DESIRES }
            .sumOf { getExpenseShareInPlan(it, plan) }
    }

    val miscellaneousSpent: Double
        get() = activePlan?.let { getPlanMiscellaneousSpent(it.id) } ?: currentPeriodMiscellaneousSpent

    fun getPlanMiscellaneousSpent(planId: String): Double {
        val plan = plans.firstOrNull { it.id == planId } ?: activePlan ?: return currentPeriodMiscellaneousSpent
        return expenses
            .filter { it.category == ExpenseCategory.MISCELLANEOUS }
            .sumOf { getExpenseShareInPlan(it, plan) }
    }

    val lifetimeEssentialsSpent: Double
        get() = expenses.filter { it.category == ExpenseCategory.ESSENTIALS }.sumOf { it.amount }

    val lifetimeDesiresSpent: Double
        get() = expenses.filter { it.category == ExpenseCategory.DESIRES }.sumOf { it.amount }

    val lifetimeMiscellaneousSpent: Double
        get() = expenses.filter { it.category == ExpenseCategory.MISCELLANEOUS }.sumOf { it.amount }

    val totalInvested: Double
        get() = investments.sumOf { it.amount } + expenses.filter { it.category == ExpenseCategory.INVESTMENTS }.sumOf { it.amount }

    private fun isInvestmentInPlan(inv: InvestmentItem, plan: Plan): Boolean {
        val date = parseExpenseDate(inv.startDate) ?: return false
        val cal = Calendar.getInstance().apply { time = date }
        val expYear = cal.get(Calendar.YEAR)
        return if (plan.planType == PlanType.YEARLY) {
            expYear == plan.targetYear
        } else {
            val expMonth = cal.get(Calendar.MONTH)
            val planMonthIdx = getMonthIndex(plan.targetMonth)
            expYear == plan.targetYear && expMonth == planMonthIdx
        }
    }

    fun getPlanInvestmentsAllocated(planId: String): Double {
        val plan = plans.firstOrNull { it.id == planId } ?: return 0.0
        val periodExpensesInv = expenses
            .filter { it.category == ExpenseCategory.INVESTMENTS }
            .sumOf { getExpenseShareInPlan(it, plan) }
        val periodInvestments = investments
            .filter { isInvestmentInPlan(it, plan) }
            .sumOf { it.amount }
        return periodExpensesInv + periodInvestments
    }

    fun getPlanCategoryBreakdown(
        planId: String?,
        category: ExpenseCategory
    ): List<Pair<String, Double>> {
        val plan = planId?.let { id -> plans.firstOrNull { it.id == id } } ?: activePlan
        val map = mutableMapOf<String, Double>()

        if (category == ExpenseCategory.INVESTMENTS) {
            val matchingInvestments = if (plan != null) {
                investments.filter { isInvestmentInPlan(it, plan) }
            } else {
                investments.toList()
            }
            for (inv in matchingInvestments) {
                val key = inv.type.displayName
                map[key] = (map[key] ?: 0.0) + inv.amount
            }
            for (exp in expenses.filter { it.category == ExpenseCategory.INVESTMENTS }) {
                val share = if (plan != null) getExpenseShareInPlan(exp, plan) else getExpenseShareInCurrentPeriod(exp)
                if (share > 0.0) {
                    val key = exp.subcategory.trim().ifEmpty { "Other" }
                    map[key] = (map[key] ?: 0.0) + share
                }
            }
        } else {
            for (exp in expenses.filter { it.category == category }) {
                val share = if (plan != null) getExpenseShareInPlan(exp, plan) else getExpenseShareInCurrentPeriod(exp)
                if (share > 0.0) {
                    val key = exp.subcategory.trim().ifEmpty { "General" }
                    map[key] = (map[key] ?: 0.0) + share
                }
            }
        }

        return map.entries
            .filter { it.value > 0.0 }
            .sortedByDescending { it.value }
            .map { it.key to it.value }
    }

    val investmentsAllocated: Double
        get() = activePlan?.let { getPlanInvestmentsAllocated(it.id) } ?: totalInvested

    // Remaining purse excludes Investments — only Essentials, Desires, and Miscellaneous spending are deducted.
    fun getPlanRemainingPurse(planId: String): Double {
        val plan = plans.firstOrNull { it.id == planId } ?: return 0.0
        return plan.initialPurse - getPlanTotalSpending(planId)
    }

    // Computes non-investment spending strictly before referenceDay within [pStart, pEnd]
    private fun getPlanSpendingBeforeDay(plan: Plan, pStart: Long, referenceDay: Long): Double {
        if (referenceDay <= pStart) return 0.0
        val beforeEnd = referenceDay - 1L
        return expenses
            .filter { it.category != ExpenseCategory.INVESTMENTS }
            .sumOf { exp ->
                if (getExpenseCoverageEpochDays(exp) != null) {
                    getExpenseShareForRange(exp, pStart, beforeEnd)
                } else if (!exp.date.trim().equals("today", ignoreCase = true) && isExpenseInPlanPeriod(exp, plan)) {
                    exp.amount
                } else {
                    0.0
                }
            }
    }

    // Dynamic daily budget calculation:
    // Deducts prior days' spending from the plan purse and redistributes the remaining budget
    // across the remaining days in the plan period (including referenceDay).
    fun getPlanDailyBudget(planId: String, referenceDay: Long = currentEpochDay()): Double {
        val plan = plans.firstOrNull { it.id == planId } ?: return 0.0
        if (plan.initialPurse <= 0.0) return 0.0
        val (pStart, pEnd) = getPlanDateRangeEpochDays(plan)
        return when {
            referenceDay < pStart -> {
                val totalDays = (pEnd - pStart + 1L).toInt().coerceAtLeast(1)
                plan.initialPurse / totalDays.toDouble()
            }
            referenceDay > pEnd -> {
                plan.initialPurse - getPlanTotalSpending(planId)
            }
            else -> {
                val remainingDays = (pEnd - referenceDay + 1L).toInt().coerceAtLeast(1)
                val spentBeforeToday = getPlanSpendingBeforeDay(plan, pStart, referenceDay)
                val remainingAtStartOfDay = plan.initialPurse - spentBeforeToday
                remainingAtStartOfDay / remainingDays.toDouble()
            }
        }
    }

    // Total spent today from transactions in active plan period (amortized daily share for recurring items)
    val todaySpending: Double
        get() = activePlan?.let { getPlanTodaySpending(it.id) } ?: currentPeriodTodaySpending

    val currentPeriodTodaySpending: Double
        get() = getSpendingForDay(currentEpochDay())

    fun getSpendingForDay(dayEpoch: Long, plan: Plan? = null): Double {
        if (plan != null) {
            val (pStart, pEnd) = getPlanDateRangeEpochDays(plan)
            if (dayEpoch !in pStart..pEnd) return 0.0
        }
        val targetDate = Date(dayEpoch * MILLIS_PER_DAY)
        val utcFmt = SimpleDateFormat("MMM d, yyyy", Locale.US).apply { timeZone = utcTimeZone }
        val targetStr = utcFmt.format(targetDate)

        return expenses
            .filter { it.category != ExpenseCategory.INVESTMENTS }
            .sumOf { exp ->
                if (getExpenseCoverageEpochDays(exp) != null) {
                    getExpenseShareForRange(exp, dayEpoch, dayEpoch)
                } else if (exp.date.trim().equals(targetStr, ignoreCase = true) ||
                    exp.date.trim().equals("today", ignoreCase = true)
                ) {
                    exp.amount
                } else {
                    0.0
                }
            }
    }

    fun getPlanTodaySpending(planId: String, referenceDay: Long = currentEpochDay()): Double {
        val plan = plans.firstOrNull { it.id == planId } ?: return currentPeriodTodaySpending
        return getSpendingForDay(referenceDay, plan)
    }

    // Daily budget balance: dynamic daily budget minus today's spending.
    // If spending exceeds today's available daily budget, returns negative value.
    fun getPlanDailyBalance(planId: String, referenceDay: Long = currentEpochDay()): Double {
        val plan = plans.firstOrNull { it.id == planId } ?: return 0.0
        if (plan.initialPurse <= 0.0) return 0.0
        val dailyAllocated = getPlanDailyBudget(planId, referenceDay)
        return dailyAllocated - getPlanTodaySpending(planId, referenceDay)
    }

    // Remaining daily allowance based on remaining purse and remaining days
    fun getPlanRemainingDailyAllowance(planId: String, referenceDay: Long = currentEpochDay()): Double {
        val plan = plans.firstOrNull { it.id == planId } ?: return 0.0
        val (pStart, pEnd) = getPlanDateRangeEpochDays(plan)
        val remDays = when {
            referenceDay < pStart -> (pEnd - pStart + 1L).toInt().coerceAtLeast(1)
            referenceDay > pEnd -> 1
            else -> (pEnd - referenceDay + 1L).toInt().coerceAtLeast(1)
        }
        val remaining = getPlanRemainingPurse(planId)
        return remaining / remDays.toDouble()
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

    // Initialize repository and load persisted data from encrypted indexed SQLite
    @Synchronized
    fun initialize(context: Context) {
        appContext = context.applicationContext
        if (dbHelper == null) {
            dbHelper = MLoggerDatabaseHelper(appContext!!)
        }
        if (isInitializedInMemory) {
            return
        }

        val db = dbHelper!!
        val prefs = appContext!!.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        db.migrateFromLegacyPrefsIfNeeded(prefs)

        val isInitialized = db.getSetting(MLoggerDatabaseHelper.SETTING_INITIALIZED) == "1"
        if (!isInitialized) {
            // First run: Clean state, NO default mock plan!
            plans.clear()
            expenses.clear()
            investments.clear()
            synchronized(pendingLock) {
                pendingTransactionsCache.clear()
            }
            syncPendingStateList()
            monthlyBudget = null
            userName = "User"
            selectedCurrency = SupportedCurrencies.defaultCurrency
            save()
            db.setSetting(MLoggerDatabaseHelper.SETTING_INITIALIZED, "1")
            db.setSetting(MLoggerDatabaseHelper.SETTING_MIGRATED_PREFS, "1")
            prefs.edit().putBoolean(KEY_INITIALIZED, true).apply()
            isInitializedInMemory = true
            return
        }

        // Load saved settings
        val storedUser = db.getSetting(MLoggerDatabaseHelper.SETTING_USER_NAME) ?: "User"
        userName = SecureCryptoHelper.decryptField(storedUser).ifBlank { "User" }

        monthlyBudget = db.getSetting(MLoggerDatabaseHelper.SETTING_MONTHLY_BUDGET)?.toDoubleOrNull()

        val currCode = db.getSetting(MLoggerDatabaseHelper.SETTING_CURRENCY_CODE) ?: "USD"
        selectedCurrency = SupportedCurrencies.all.firstOrNull { it.code == currCode }
            ?: SupportedCurrencies.defaultCurrency

        // Load Plans (enforce strict single active plan)
        plans.clear()
        val loadedPlans = db.loadAllPlans().take(MAX_PLANS).toMutableList()
        if (loadedPlans.isNotEmpty() && loadedPlans.none { it.isActive }) {
            loadedPlans[0] = loadedPlans[0].copy(isActive = true)
        }
        plans.addAll(loadedPlans)

        // Load Expenses, Investments & Pending Transactions
        expenses.clear()
        expenses.addAll(db.loadAllExpenses())

        loadCustomSubcategoriesFromJson(db.getSetting(MLoggerDatabaseHelper.SETTING_CUSTOM_SUBCATEGORIES))

        investments.clear()
        investments.addAll(db.loadAllInvestments())

        reloadPendingTransactions()

        // Automatic Budget Plan Rollover check on app startup
        checkAndPerformRollover()
        isInitializedInMemory = true
    }

    /**
     * Reloads pending extracted transactions from SQLite.
     * Ensures pending transactions are synchronized across app restarts, re-openings, and background SMS receptions.
     */
    fun reloadPendingTransactions() {
        val db = dbHelper ?: return
        val loadedList = db.loadAllPendingTransactions()
        synchronized(pendingLock) {
            if (pendingTransactionsCache != loadedList) {
                pendingTransactionsCache.clear()
                pendingTransactionsCache.addAll(loadedList)
            }
        }
        syncPendingStateList()
    }

    // Persist full repository state atomically to encrypted SQLite
    fun save() {
        val db = dbHelper ?: return
        db.setSetting(MLoggerDatabaseHelper.SETTING_USER_NAME, SecureCryptoHelper.encryptField(userName))
        if (monthlyBudget != null) {
            db.setSetting(MLoggerDatabaseHelper.SETTING_MONTHLY_BUDGET, monthlyBudget!!.toString())
        } else {
            db.removeSetting(MLoggerDatabaseHelper.SETTING_MONTHLY_BUDGET)
        }
        db.setSetting(MLoggerDatabaseHelper.SETTING_CURRENCY_CODE, selectedCurrency.code)
        db.setSetting(MLoggerDatabaseHelper.SETTING_CUSTOM_SUBCATEGORIES, serializeCustomSubcategories())
        db.setSetting(MLoggerDatabaseHelper.SETTING_INITIALIZED, "1")
        db.setSetting(MLoggerDatabaseHelper.SETTING_MIGRATED_PREFS, "1")

        db.replaceAllPlans(plans.toList())
        db.replaceAllExpenses(expenses.toList())
        db.replaceAllInvestments(investments.toList())
        val pendingSnapshot = synchronized(pendingLock) { pendingTransactionsCache.toList() }
        db.replaceAllPendingTransactions(pendingSnapshot)
    }

    data class BackupSummary(
        val plansCount: Int,
        val expensesCount: Int,
        val investmentsCount: Int,
        val pendingCount: Int,
        val backupDate: String
    )

    fun exportBackup(password: String? = null): String {
        val plainJson = exportBackupJson()
        return if (!password.isNullOrBlank()) {
            SecureCryptoHelper.encryptBackupWithPassword(plainJson, password)
        } else {
            plainJson
        }
    }

    fun restoreBackup(content: String, password: String? = null): Result<BackupSummary> {
        val jsonResult = if (SecureCryptoHelper.isEncryptedBackupEnvelope(content)) {
            SecureCryptoHelper.decryptBackupWithPassword(content, password.orEmpty())
        } else {
            Result.success(content)
        }
        return jsonResult.fold(
            onSuccess = { plainJson -> restoreBackupJson(plainJson) },
            onFailure = { err -> Result.failure(err) }
        )
    }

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
            obj.put("timestamp", exp.timestamp)
            obj.put("billingCycle", exp.billingCycle.name)
            obj.put("coverageDays", exp.coverageDays)
            obj.put("validUntil", exp.validUntil)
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
            obj.put("timestamp", item.timestamp)
            obj.put("billingCycle", item.billingCycle.name)
            obj.put("coverageDays", item.coverageDays)
            obj.put("validUntil", item.validUntil)
            pendingArray.put(obj)
        }
        root.put("pendingExtractedTransactions", pendingArray)
        root.put("customSubcategories", JSONObject(serializeCustomSubcategories()))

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
                    val cycle = try {
                        BillingCycle.valueOf(obj.optString("billingCycle", BillingCycle.ONE_TIME.name))
                    } catch (_: Exception) {
                        BillingCycle.ONE_TIME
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
                            planId = obj.optString("planId", ""),
                            timestamp = obj.optString("timestamp", ""),
                            billingCycle = cycle,
                            coverageDays = obj.optInt("coverageDays", 1).coerceAtLeast(1),
                            validUntil = obj.optString("validUntil", "")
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
                    val cycle = try {
                        BillingCycle.valueOf(obj.optString("billingCycle", BillingCycle.ONE_TIME.name))
                    } catch (_: Exception) {
                        BillingCycle.ONE_TIME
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
                            notificationTimestamp = obj.optLong("notificationTimestamp", 0L),
                            timestamp = obj.optString("timestamp", ""),
                            billingCycle = cycle,
                            coverageDays = obj.optInt("coverageDays", 1).coerceAtLeast(1),
                            validUntil = obj.optString("validUntil", "")
                        )
                    )
                }
                synchronized(pendingLock) {
                    pendingTransactionsCache.clear()
                    pendingTransactionsCache.addAll(restoredPending)
                }
                syncPendingStateList()
            }

            // Restore custom subcategories if present
            if (root.has("customSubcategories")) {
                loadCustomSubcategoriesFromJson(root.getJSONObject("customSubcategories").toString())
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
        paymentMethod: String,
        timestamp: String = SimpleDateFormat("h:mm a", Locale.US).format(Date()),
        billingCycle: BillingCycle = BillingCycle.ONE_TIME,
        coverageDays: Int = 1,
        validUntil: String = ""
    ) {
        val currentPlanId = activePlan?.id ?: ""
        val (resolvedDays, resolvedValidUntil) = if (billingCycle == BillingCycle.ONE_TIME && coverageDays <= 1) {
            1 to ""
        } else {
            computeCoverageEndAndDays(date, billingCycle, coverageDays, validUntil)
        }
        val newExpense = ExpenseItem(
            id = "exp_${System.currentTimeMillis()}",
            category = category,
            subcategory = subcategory,
            amount = amount,
            date = date,
            merchant = merchant,
            note = note,
            paymentMethod = paymentMethod,
            planId = currentPlanId,
            timestamp = timestamp,
            billingCycle = billingCycle,
            coverageDays = resolvedDays,
            validUntil = resolvedValidUntil
        )
        expenses.add(0, newExpense)
        dbHelper?.insertExpenseAtTop(newExpense)
    }

    fun deleteExpense(id: String) {
        if (expenses.removeAll { it.id == id }) {
            dbHelper?.deleteExpense(id)
        }
    }

    fun deleteExpenses(ids: Set<String>) {
        if (ids.isEmpty()) return
        if (expenses.removeAll { it.id in ids }) {
            dbHelper?.deleteExpenses(ids)
        }
    }

    fun updateExpense(
        id: String,
        category: ExpenseCategory,
        subcategory: String,
        amount: Double,
        date: String,
        merchant: String,
        note: String,
        paymentMethod: String,
        timestamp: String? = null,
        billingCycle: BillingCycle? = null,
        coverageDays: Int? = null,
        validUntil: String? = null
    ) {
        val index = expenses.indexOfFirst { it.id == id }
        if (index != -1) {
            val old = expenses[index]
            val targetCycle = billingCycle ?: old.billingCycle
            val rawDays = coverageDays ?: old.coverageDays
            val rawValidUntil = validUntil ?: old.validUntil
            val (resolvedDays, resolvedValidUntil) = if (targetCycle == BillingCycle.ONE_TIME && rawDays <= 1) {
                1 to ""
            } else {
                computeCoverageEndAndDays(date, targetCycle, rawDays, rawValidUntil)
            }
            val updated = old.copy(
                category = category,
                subcategory = subcategory,
                amount = amount,
                date = date,
                merchant = merchant,
                note = note,
                paymentMethod = paymentMethod,
                timestamp = timestamp ?: old.timestamp,
                billingCycle = targetCycle,
                coverageDays = resolvedDays,
                validUntil = resolvedValidUntil
            )
            expenses[index] = updated
            dbHelper?.updateExpense(updated)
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
            note = if (note.isNotBlank()) note else if (duration > 0) "${type.displayName} • $duration months" else "${type.displayName} • Open-ended"
        )
        investments.add(0, newInv)
        dbHelper?.insertInvestmentAtTop(newInv)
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
                note = if (note.isNotBlank()) note else if (duration > 0) "${type.displayName} • $duration months" else "${type.displayName} • Open-ended"
            )
            investments[index] = updated
            dbHelper?.updateInvestment(updated)
        }
    }

    fun deleteInvestment(id: String) {
        if (investments.removeAll { it.id == id }) {
            dbHelper?.deleteInvestment(id)
        }
    }

    fun deleteInvestments(ids: Set<String>) {
        if (ids.isEmpty()) return
        if (investments.removeAll { it.id in ids }) {
            dbHelper?.deleteInvestments(ids)
        }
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
            dbHelper?.setSetting(MLoggerDatabaseHelper.SETTING_MONTHLY_BUDGET, initialPurse.toString())
        }
        SupportedCurrencies.all.firstOrNull { it.code == currencyCode }?.let {
            selectedCurrency = it
            dbHelper?.setSetting(MLoggerDatabaseHelper.SETTING_CURRENCY_CODE, it.code)
        }
        dbHelper?.replaceAllPlans(plans.toList())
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
                dbHelper?.setSetting(MLoggerDatabaseHelper.SETTING_MONTHLY_BUDGET, initialPurse.toString())
            }
            SupportedCurrencies.all.firstOrNull { it.code == currencyCode }?.let {
                selectedCurrency = it
                dbHelper?.setSetting(MLoggerDatabaseHelper.SETTING_CURRENCY_CODE, it.code)
            }
        }
        dbHelper?.upsertPlan(updatedPlan)
        return true
    }

    data class PlanBudgetDistribution(
        val essentialsPercent: Double,
        val desiresPercent: Double,
        val miscellaneousPercent: Double,
        val investmentsPercent: Double
    )

    /**
     * Resolves percentage allocations for the Create/Edit Plan screen.
     * - New plans (or plans with zero purse) start with default 50 / 25 / 10 / 15 distribution.
     * - Existing plans with initialPurse > 0 always preserve their saved category allocations,
     *   including explicit 0% allocations on any or all categories.
     */
    fun getPlanBudgetDistribution(plan: Plan?): PlanBudgetDistribution {
        if (plan == null || plan.initialPurse <= 0.0) {
            return PlanBudgetDistribution(
                essentialsPercent = 50.0,
                desiresPercent = 25.0,
                miscellaneousPercent = 10.0,
                investmentsPercent = 15.0
            )
        }

        fun toSavedPercent(allocated: Double): Double {
            val raw = (allocated / plan.initialPurse * 100.0).coerceIn(0.0, 100.0)
            return kotlin.math.round(raw * 100.0) / 100.0
        }

        return PlanBudgetDistribution(
            essentialsPercent = toSavedPercent(plan.essentialsBudget),
            desiresPercent = toSavedPercent(plan.desiresBudget),
            miscellaneousPercent = toSavedPercent(plan.miscellaneousBudget),
            investmentsPercent = toSavedPercent(plan.investmentsAllocation)
        )
    }

    fun deletePlan(id: String) {
        plans.removeAll { it.id == id }
        if (plans.isEmpty()) {
            monthlyBudget = null
            dbHelper?.removeSetting(MLoggerDatabaseHelper.SETTING_MONTHLY_BUDGET)
        }
        dbHelper?.deletePlan(id)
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
                dbHelper?.setSetting(MLoggerDatabaseHelper.SETTING_MONTHLY_BUDGET, selected.initialPurse.toString())
            }
            SupportedCurrencies.all.firstOrNull { it.code == selected.currencyCode }?.let {
                selectedCurrency = it
                dbHelper?.setSetting(MLoggerDatabaseHelper.SETTING_CURRENCY_CODE, it.code)
            }
        }
        dbHelper?.replaceAllPlans(plans.toList())
    }

    fun updatePlanPurse(planId: String, newPurse: Double) {
        val index = plans.indexOfFirst { it.id == planId }
        if (index != -1) {
            val existing = plans[index]
            val updated = existing.copy(initialPurse = newPurse, remainingPurse = newPurse)
            plans[index] = updated
            if (existing.isActive) {
                monthlyBudget = newPurse
                dbHelper?.setSetting(MLoggerDatabaseHelper.SETTING_MONTHLY_BUDGET, newPurse.toString())
            }
            dbHelper?.upsertPlan(updated)
        }
    }

    // Budget & User Profile Management
    fun updateBudget(amount: Double?, currency: CurrencyInfo? = null) {
        monthlyBudget = amount
        if (amount != null) {
            dbHelper?.setSetting(MLoggerDatabaseHelper.SETTING_MONTHLY_BUDGET, amount.toString())
        } else {
            dbHelper?.removeSetting(MLoggerDatabaseHelper.SETTING_MONTHLY_BUDGET)
        }
        if (currency != null) {
            selectedCurrency = currency
            dbHelper?.setSetting(MLoggerDatabaseHelper.SETTING_CURRENCY_CODE, currency.code)
        }
        // Sync to active plan
        val active = activePlan
        if (active != null && amount != null) {
            val index = plans.indexOfFirst { it.id == active.id }
            if (index != -1) {
                val updated = active.copy(
                    initialPurse = amount,
                    remainingPurse = amount,
                    currencyCode = currency?.code ?: active.currencyCode
                )
                plans[index] = updated
                dbHelper?.upsertPlan(updated)
            }
        }
    }

    fun updateUserName(name: String) {
        userName = name.trim().ifEmpty { "User" }
        dbHelper?.setSetting(MLoggerDatabaseHelper.SETTING_USER_NAME, SecureCryptoHelper.encryptField(userName))
    }

    data class InvestmentTypeBreakdown(
        val type: InvestmentType,
        val totalAmount: Double,
        val percentage: Float
    )

    // Analytics: Breakdown of portfolio across all investment types (Stocks, Mutual Funds, Fixed Deposits, Crypto, etc.)
    fun getInvestmentsByType(
        invList: List<InvestmentItem> = investments,
        expList: List<ExpenseItem> = expenses
    ): List<InvestmentTypeBreakdown> {
        val typeTotals = mutableMapOf<InvestmentType, Double>()
        InvestmentType.entries.forEach { typeTotals[it] = 0.0 }

        for (inv in invList) {
            typeTotals[inv.type] = (typeTotals[inv.type] ?: 0.0) + inv.amount
        }

        for (exp in expList.filter { it.category == ExpenseCategory.INVESTMENTS }) {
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

    private fun epochDayToWeekdayLabel(epochDay: Long): String {
        val utc = Calendar.getInstance(utcTimeZone).apply {
            timeInMillis = epochDay * MILLIS_PER_DAY
        }
        return when (utc.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "Mon"
            Calendar.TUESDAY -> "Tue"
            Calendar.WEDNESDAY -> "Wed"
            Calendar.THURSDAY -> "Thu"
            Calendar.FRIDAY -> "Fri"
            Calendar.SATURDAY -> "Sat"
            Calendar.SUNDAY -> "Sun"
            else -> "Mon"
        }
    }

    private fun addToCategoryDayMap(
        category: ExpenseCategory,
        dayKey: String,
        amount: Double,
        essentialsMap: MutableMap<String, Double>,
        desiresMap: MutableMap<String, Double>,
        miscMap: MutableMap<String, Double>,
        invMap: MutableMap<String, Double>
    ) {
        when (category) {
            ExpenseCategory.ESSENTIALS -> essentialsMap[dayKey] = (essentialsMap[dayKey] ?: 0.0) + amount
            ExpenseCategory.DESIRES -> desiresMap[dayKey] = (desiresMap[dayKey] ?: 0.0) + amount
            ExpenseCategory.MISCELLANEOUS -> miscMap[dayKey] = (miscMap[dayKey] ?: 0.0) + amount
            ExpenseCategory.INVESTMENTS -> invMap[dayKey] = (invMap[dayKey] ?: 0.0) + amount
        }
    }

    // Analytics: Dynamic Weekly Spending (Mon to Sun) up to referenceDay with amortized distribution
    fun getWeeklySpending(referenceDay: Long = currentEpochDay()): List<DaySpending> {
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

        for (exp in expenses) {
            val cov = getExpenseCoverageEpochDays(exp)
            if (cov != null) {
                if (cov.first > referenceDay) continue
                val totalDays = (cov.second - cov.first + 1).coerceAtLeast(1L)
                val cappedEnd = minOf(cov.second, referenceDay)
                val coveredDays = (cappedEnd - cov.first + 1).coerceAtLeast(1L)
                if (totalDays == 1L) {
                    val dayKey = epochDayToWeekdayLabel(cov.first)
                    addToCategoryDayMap(exp.category, dayKey, exp.amount, essentialsMap, desiresMap, miscMap, invMap)
                } else {
                    val dailyRate = exp.amount / totalDays.toDouble()
                    val fullWeeks = coveredDays / 7L
                    val remainder = (coveredDays % 7L).toInt()
                    if (fullWeeks > 0L) {
                        val weekContribution = dailyRate * fullWeeks.toDouble()
                        for (label in dayLabels) {
                            addToCategoryDayMap(exp.category, label, weekContribution, essentialsMap, desiresMap, miscMap, invMap)
                        }
                    }
                    for (offset in 0 until remainder) {
                        val dayKey = epochDayToWeekdayLabel(cov.first + offset)
                        addToCategoryDayMap(exp.category, dayKey, dailyRate, essentialsMap, desiresMap, miscMap, invMap)
                    }
                }
            } else {
                var matchedDay: String? = null
                for (day in dayLabels) {
                    if (exp.date.contains(day, ignoreCase = true)) {
                        matchedDay = day
                        break
                    }
                }
                val dayKey = matchedDay ?: "Mon"
                addToCategoryDayMap(exp.category, dayKey, exp.amount, essentialsMap, desiresMap, miscMap, invMap)
            }
        }

        for (inv in investments) {
            val date = parseExpenseDate(inv.startDate)
            if (date != null) {
                val invDay = toEpochDay(date)
                if (invDay > referenceDay) continue
                val dayKey = epochDayToWeekdayLabel(invDay)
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

    // Analytics: Dynamic Yearly Spending by Quarter (Q1-Q4) up to referenceDay with amortized distribution
    fun getYearlySpending(referenceDay: Long = currentEpochDay()): List<QuarterSpending> {
        val quarters = listOf("Jan-Mar", "Apr-Jun", "Jul-Sep", "Oct-Dec")
        val quarterSpent = mutableMapOf("Jan-Mar" to 0.0, "Apr-Jun" to 0.0, "Jul-Sep" to 0.0, "Oct-Dec" to 0.0)
        val quarterInv = mutableMapOf("Jan-Mar" to 0.0, "Apr-Jun" to 0.0, "Jul-Sep" to 0.0, "Oct-Dec" to 0.0)

        val utcCal = Calendar.getInstance(utcTimeZone)
        for (exp in expenses) {
            val cov = getExpenseCoverageEpochDays(exp)
            if (cov != null) {
                if (cov.first > referenceDay) continue
                val cappedEnd = minOf(cov.second, referenceDay)
                if (cov.first == cov.second) {
                    utcCal.timeInMillis = cov.first * MILLIS_PER_DAY
                    val month = utcCal.get(Calendar.MONTH)
                    val qKey = when (month) {
                        in 0..2 -> "Jan-Mar"
                        in 3..5 -> "Apr-Jun"
                        in 6..8 -> "Jul-Sep"
                        else -> "Oct-Dec"
                    }
                    if (exp.category == ExpenseCategory.INVESTMENTS) {
                        quarterInv[qKey] = (quarterInv[qKey] ?: 0.0) + exp.amount
                    } else {
                        quarterSpent[qKey] = (quarterSpent[qKey] ?: 0.0) + exp.amount
                    }
                } else {
                    utcCal.timeInMillis = cov.first * MILLIS_PER_DAY
                    val startYear = utcCal.get(Calendar.YEAR)
                    utcCal.timeInMillis = cappedEnd * MILLIS_PER_DAY
                    val endYear = minOf(utcCal.get(Calendar.YEAR), startYear + 50)
                    val targetMap = if (exp.category == ExpenseCategory.INVESTMENTS) quarterInv else quarterSpent

                    for (y in startYear..endYear) {
                        val qRanges = listOf(
                            "Jan-Mar" to (toEpochDay(y, Calendar.JANUARY, 1) to toEpochDay(y, Calendar.MARCH, 31)),
                            "Apr-Jun" to (toEpochDay(y, Calendar.APRIL, 1) to toEpochDay(y, Calendar.JUNE, 30)),
                            "Jul-Sep" to (toEpochDay(y, Calendar.JULY, 1) to toEpochDay(y, Calendar.SEPTEMBER, 30)),
                            "Oct-Dec" to (toEpochDay(y, Calendar.OCTOBER, 1) to toEpochDay(y, Calendar.DECEMBER, 31))
                        )
                        for ((qKey, qRange) in qRanges) {
                            val effectiveQEnd = minOf(qRange.second, referenceDay)
                            if (effectiveQEnd < qRange.first) continue
                            val share = getExpenseShareForRange(exp, qRange.first, effectiveQEnd)
                            if (share > 0.0) {
                                targetMap[qKey] = (targetMap[qKey] ?: 0.0) + share
                            }
                        }
                    }
                }
            } else {
                val qKey = "Oct-Dec"
                if (exp.category == ExpenseCategory.INVESTMENTS) {
                    quarterInv[qKey] = (quarterInv[qKey] ?: 0.0) + exp.amount
                } else {
                    quarterSpent[qKey] = (quarterSpent[qKey] ?: 0.0) + exp.amount
                }
            }
        }

        for (inv in investments) {
            val date = parseExpenseDate(inv.startDate)
            val month = if (date != null) {
                val invDay = toEpochDay(date)
                if (invDay > referenceDay) continue
                utcCal.timeInMillis = invDay * MILLIS_PER_DAY
                utcCal.get(Calendar.MONTH)
            } else {
                utcCal.timeInMillis = referenceDay * MILLIS_PER_DAY
                utcCal.get(Calendar.MONTH)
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

    private fun accumulateSubcategory(
        buckets: MutableMap<String, MutableMap<Pair<String, ExpenseCategory>, Double>>,
        bucketKey: String,
        subcategoryName: String,
        category: ExpenseCategory,
        amount: Double
    ) {
        if (amount <= 0.0) return
        val cleanName = subcategoryName.trim().ifEmpty {
            if (category == ExpenseCategory.INVESTMENTS) "Investment" else "General"
        }
        val bucket = buckets.getOrPut(bucketKey) { mutableMapOf() }
        val key = cleanName to category
        bucket[key] = (bucket[key] ?: 0.0) + amount
    }

    private fun finalizeSubcategoryBuckets(
        keys: List<String>,
        buckets: Map<String, Map<Pair<String, ExpenseCategory>, Double>>
    ): Map<String, List<SubcategoryTooltipEntry>> {
        return keys.associateWith { k ->
            buckets[k].orEmpty()
                .entries
                .filter { it.value > 0.0 }
                .sortedByDescending { it.value }
                .map { (key, amount) ->
                    SubcategoryTooltipEntry(
                        name = key.first,
                        amount = amount,
                        category = key.second
                    )
                }
        }
    }

    // Analytics: Weekly (Mon-Sun) subcategory breakdown matching getWeeklySpending()
    fun getWeeklySubcategoryBreakdown(
        referenceDay: Long = currentEpochDay()
    ): Map<String, List<SubcategoryTooltipEntry>> {
        val dayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val buckets = mutableMapOf<String, MutableMap<Pair<String, ExpenseCategory>, Double>>()

        for (exp in expenses) {
            val cov = getExpenseCoverageEpochDays(exp)
            if (cov != null) {
                if (cov.first > referenceDay) continue
                val totalDays = (cov.second - cov.first + 1).coerceAtLeast(1L)
                val cappedEnd = minOf(cov.second, referenceDay)
                val coveredDays = (cappedEnd - cov.first + 1).coerceAtLeast(1L)
                if (totalDays == 1L) {
                    val dayKey = epochDayToWeekdayLabel(cov.first)
                    accumulateSubcategory(buckets, dayKey, exp.subcategory, exp.category, exp.amount)
                } else {
                    val dailyRate = exp.amount / totalDays.toDouble()
                    val fullWeeks = coveredDays / 7L
                    val remainder = (coveredDays % 7L).toInt()
                    if (fullWeeks > 0L) {
                        val weekContribution = dailyRate * fullWeeks.toDouble()
                        for (label in dayLabels) {
                            accumulateSubcategory(buckets, label, exp.subcategory, exp.category, weekContribution)
                        }
                    }
                    for (offset in 0 until remainder) {
                        val dayKey = epochDayToWeekdayLabel(cov.first + offset)
                        accumulateSubcategory(buckets, dayKey, exp.subcategory, exp.category, dailyRate)
                    }
                }
            } else {
                val matchedDay = dayLabels.firstOrNull { exp.date.contains(it, ignoreCase = true) } ?: "Mon"
                accumulateSubcategory(buckets, matchedDay, exp.subcategory, exp.category, exp.amount)
            }
        }

        for (inv in investments) {
            val date = parseExpenseDate(inv.startDate) ?: continue
            val invDay = toEpochDay(date)
            if (invDay > referenceDay) continue
            val dayKey = epochDayToWeekdayLabel(invDay)
            accumulateSubcategory(buckets, dayKey, inv.type.displayName, ExpenseCategory.INVESTMENTS, inv.amount)
        }

        return finalizeSubcategoryBuckets(dayLabels, buckets)
    }

    // Analytics: Yearly quarterly (Q1-Q4) subcategory breakdown matching getYearlySpending()
    fun getYearlySubcategoryBreakdown(
        referenceDay: Long = currentEpochDay()
    ): Map<String, List<SubcategoryTooltipEntry>> {
        val quarters = listOf("Jan-Mar", "Apr-Jun", "Jul-Sep", "Oct-Dec")
        val buckets = mutableMapOf<String, MutableMap<Pair<String, ExpenseCategory>, Double>>()
        val utcCal = Calendar.getInstance(utcTimeZone)

        for (exp in expenses) {
            val cov = getExpenseCoverageEpochDays(exp)
            if (cov != null) {
                if (cov.first > referenceDay) continue
                val cappedEnd = minOf(cov.second, referenceDay)
                if (cov.first == cov.second) {
                    utcCal.timeInMillis = cov.first * MILLIS_PER_DAY
                    val qKey = when (utcCal.get(Calendar.MONTH)) {
                        in 0..2 -> "Jan-Mar"
                        in 3..5 -> "Apr-Jun"
                        in 6..8 -> "Jul-Sep"
                        else -> "Oct-Dec"
                    }
                    accumulateSubcategory(buckets, qKey, exp.subcategory, exp.category, exp.amount)
                } else {
                    utcCal.timeInMillis = cov.first * MILLIS_PER_DAY
                    val startYear = utcCal.get(Calendar.YEAR)
                    utcCal.timeInMillis = cappedEnd * MILLIS_PER_DAY
                    val endYear = minOf(utcCal.get(Calendar.YEAR), startYear + 50)
                    for (y in startYear..endYear) {
                        val qRanges = listOf(
                            "Jan-Mar" to (toEpochDay(y, Calendar.JANUARY, 1) to toEpochDay(y, Calendar.MARCH, 31)),
                            "Apr-Jun" to (toEpochDay(y, Calendar.APRIL, 1) to toEpochDay(y, Calendar.JUNE, 30)),
                            "Jul-Sep" to (toEpochDay(y, Calendar.JULY, 1) to toEpochDay(y, Calendar.SEPTEMBER, 30)),
                            "Oct-Dec" to (toEpochDay(y, Calendar.OCTOBER, 1) to toEpochDay(y, Calendar.DECEMBER, 31))
                        )
                        for ((qKey, qRange) in qRanges) {
                            val effectiveQEnd = minOf(qRange.second, referenceDay)
                            if (effectiveQEnd < qRange.first) continue
                            val share = getExpenseShareForRange(exp, qRange.first, effectiveQEnd)
                            if (share > 0.0) {
                                accumulateSubcategory(buckets, qKey, exp.subcategory, exp.category, share)
                            }
                        }
                    }
                }
            } else {
                accumulateSubcategory(buckets, "Oct-Dec", exp.subcategory, exp.category, exp.amount)
            }
        }

        for (inv in investments) {
            val date = parseExpenseDate(inv.startDate)
            val month = if (date != null) {
                val invDay = toEpochDay(date)
                if (invDay > referenceDay) continue
                utcCal.timeInMillis = invDay * MILLIS_PER_DAY
                utcCal.get(Calendar.MONTH)
            } else {
                utcCal.timeInMillis = referenceDay * MILLIS_PER_DAY
                utcCal.get(Calendar.MONTH)
            }
            val qKey = when (month) {
                in 0..2 -> "Jan-Mar"
                in 3..5 -> "Apr-Jun"
                in 6..8 -> "Jul-Sep"
                else -> "Oct-Dec"
            }
            accumulateSubcategory(buckets, qKey, inv.type.displayName, ExpenseCategory.INVESTMENTS, inv.amount)
        }

        return finalizeSubcategoryBuckets(quarters, buckets)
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

    private fun calendarFromEpochDay(epochDay: Long): Calendar {
        val utc = Calendar.getInstance(utcTimeZone).apply {
            timeInMillis = epochDay * MILLIS_PER_DAY
        }
        return Calendar.getInstance().apply {
            set(
                utc.get(Calendar.YEAR),
                utc.get(Calendar.MONTH),
                utc.get(Calendar.DAY_OF_MONTH),
                0, 0, 0
            )
            set(Calendar.MILLISECOND, 0)
        }
    }

    // Analytics: Period-filtered Expenses (Daily, Monthly, Yearly) up to referenceDay with amortized period shares
    fun getPeriodExpenses(
        timeframe: AnalyticsTimeframe,
        dayOffset: Int = 0,
        monthOffset: Int = 0,
        yearOffset: Int = 0,
        referenceDay: Long = currentEpochDay()
    ): List<ExpenseItem> {
        val targetCal = calendarFromEpochDay(referenceDay)
        when (timeframe) {
            AnalyticsTimeframe.DAILY -> {
                targetCal.add(Calendar.DAY_OF_YEAR, dayOffset)
                val targetDay = toEpochDay(targetCal.time)
                if (targetDay > referenceDay) return emptyList()
                val dayFormat = SimpleDateFormat("MMM d, yyyy", Locale.US)
                val dayStr = dayFormat.format(targetCal.time)

                return expenses.mapNotNull { exp ->
                    if (getExpenseCoverageEpochDays(exp) != null) {
                        val share = getExpenseShareForRange(exp, targetDay, targetDay)
                        if (share > 0.0) exp.copy(amount = share) else null
                    } else {
                        if (exp.date.contains(dayStr, ignoreCase = true)) exp else null
                    }
                }
            }
            AnalyticsTimeframe.MONTHLY -> {
                targetCal.add(Calendar.MONTH, monthOffset)
                val targetYear = targetCal.get(Calendar.YEAR)
                val targetMonth = targetCal.get(Calendar.MONTH)
                val daysInMonth = targetCal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val monthStart = toEpochDay(targetYear, targetMonth, 1)
                val monthEnd = minOf(monthStart + daysInMonth - 1, referenceDay)
                if (monthEnd < monthStart) return emptyList()
                val monthName = SimpleDateFormat("MMMM", Locale.US).format(targetCal.time)
                val shortMonth = SimpleDateFormat("MMM", Locale.US).format(targetCal.time)

                return expenses.mapNotNull { exp ->
                    if (getExpenseCoverageEpochDays(exp) != null) {
                        val share = getExpenseShareForRange(exp, monthStart, monthEnd)
                        if (share > 0.0) exp.copy(amount = share) else null
                    } else {
                        val lower = exp.date.lowercase(Locale.US)
                        val matches = lower.contains(targetYear.toString()) &&
                                (lower.contains(monthName.lowercase(Locale.US)) || lower.contains(shortMonth.lowercase(Locale.US)))
                        if (matches) exp else null
                    }
                }
            }
            AnalyticsTimeframe.YEARLY -> {
                targetCal.add(Calendar.YEAR, yearOffset)
                val targetYear = targetCal.get(Calendar.YEAR)
                val yearStart = toEpochDay(targetYear, Calendar.JANUARY, 1)
                val yearEnd = minOf(toEpochDay(targetYear, Calendar.DECEMBER, 31), referenceDay)
                if (yearEnd < yearStart) return emptyList()

                return expenses.mapNotNull { exp ->
                    if (getExpenseCoverageEpochDays(exp) != null) {
                        val share = getExpenseShareForRange(exp, yearStart, yearEnd)
                        if (share > 0.0) exp.copy(amount = share) else null
                    } else {
                        if (exp.date.contains(targetYear.toString())) exp else null
                    }
                }
            }
        }
    }

    // Analytics: Period-filtered Investments (Daily, Monthly, Yearly) up to referenceDay
    fun getPeriodInvestments(
        timeframe: AnalyticsTimeframe,
        dayOffset: Int = 0,
        monthOffset: Int = 0,
        yearOffset: Int = 0,
        referenceDay: Long = currentEpochDay()
    ): List<InvestmentItem> {
        val targetCal = calendarFromEpochDay(referenceDay)
        when (timeframe) {
            AnalyticsTimeframe.DAILY -> {
                targetCal.add(Calendar.DAY_OF_YEAR, dayOffset)
                val targetDay = toEpochDay(targetCal.time)
                if (targetDay > referenceDay) return emptyList()
                val targetYear = targetCal.get(Calendar.YEAR)
                val targetDayOfYear = targetCal.get(Calendar.DAY_OF_YEAR)
                val dayFormat = SimpleDateFormat("MMM d, yyyy", Locale.US)
                val dayStr = dayFormat.format(targetCal.time)

                return investments.filter { inv ->
                    val date = parseExpenseDate(inv.startDate)
                    if (date != null) {
                        val invDay = toEpochDay(date)
                        if (invDay > referenceDay) return@filter false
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
                val monthStart = toEpochDay(targetYear, targetMonth, 1)
                if (monthStart > referenceDay) return emptyList()
                val monthName = SimpleDateFormat("MMMM", Locale.US).format(targetCal.time)
                val shortMonth = SimpleDateFormat("MMM", Locale.US).format(targetCal.time)

                return investments.filter { inv ->
                    val date = parseExpenseDate(inv.startDate)
                    if (date != null) {
                        val invDay = toEpochDay(date)
                        if (invDay > referenceDay) return@filter false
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
                val yearStart = toEpochDay(targetYear, Calendar.JANUARY, 1)
                if (yearStart > referenceDay) return emptyList()

                return investments.filter { inv ->
                    val date = parseExpenseDate(inv.startDate)
                    if (date != null) {
                        val invDay = toEpochDay(date)
                        if (invDay > referenceDay) return@filter false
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
