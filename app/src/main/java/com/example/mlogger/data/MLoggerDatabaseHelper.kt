package com.example.mlogger.data

import android.content.ContentValues
import android.content.Context
import android.content.SharedPreferences
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Indexed local SQLite database for MLogger financial records.
 * Replaces full-JSON SharedPreferences rewrites with incremental O(1) ACID writes,
 * epoch-millis indexing for date-range queries, Double precision budgets,
 * and AES-256-GCM encrypted sensitive columns via [SecureCryptoHelper].
 */
class MLoggerDatabaseHelper(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {

    companion object {
        private const val DATABASE_NAME = "mlogger_secure.db"
        private const val DATABASE_VERSION = 3

        const val SETTING_USER_NAME = "user_name"
        const val SETTING_CURRENCY_CODE = "currency_code"
        const val SETTING_MONTHLY_BUDGET = "monthly_budget"
        const val SETTING_CUSTOM_SUBCATEGORIES = "custom_subcategories"
        const val SETTING_MIGRATED_PREFS = "migrated_from_prefs"
        const val SETTING_INITIALIZED = "initialized"
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS app_settings (
                setting_key TEXT PRIMARY KEY,
                setting_value TEXT NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS plans (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                initial_purse REAL NOT NULL,
                remaining_purse REAL NOT NULL,
                essentials_budget REAL NOT NULL,
                desires_budget REAL NOT NULL,
                investments_allocation REAL NOT NULL,
                miscellaneous_budget REAL NOT NULL,
                is_active INTEGER NOT NULL,
                plan_type TEXT NOT NULL,
                target_month TEXT NOT NULL,
                target_year INTEGER NOT NULL,
                currency_code TEXT NOT NULL,
                sort_order INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS expenses (
                id TEXT PRIMARY KEY,
                category TEXT NOT NULL,
                subcategory TEXT NOT NULL,
                amount REAL NOT NULL,
                date TEXT NOT NULL,
                timestamp TEXT NOT NULL,
                epoch_millis INTEGER NOT NULL,
                merchant TEXT NOT NULL,
                note TEXT NOT NULL,
                payment_method TEXT NOT NULL,
                plan_id TEXT NOT NULL,
                sort_order INTEGER NOT NULL,
                billing_cycle TEXT NOT NULL DEFAULT 'ONE_TIME',
                coverage_days INTEGER NOT NULL DEFAULT 1,
                valid_until TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_expenses_epoch ON expenses(epoch_millis DESC)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_expenses_cat_plan ON expenses(category, plan_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_expenses_sort ON expenses(sort_order DESC)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS investments (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                type TEXT NOT NULL,
                provider TEXT NOT NULL,
                amount REAL NOT NULL,
                annual_interest_rate REAL NOT NULL,
                duration_months INTEGER NOT NULL,
                start_date TEXT NOT NULL,
                maturity_date TEXT NOT NULL,
                expected_maturity_value REAL NOT NULL,
                note TEXT NOT NULL,
                sort_order INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_investments_sort ON investments(sort_order DESC)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS pending_extracted_transactions (
                id TEXT PRIMARY KEY,
                date TEXT NOT NULL,
                timestamp TEXT NOT NULL,
                epoch_millis INTEGER NOT NULL,
                amount REAL NOT NULL,
                merchant TEXT NOT NULL,
                note TEXT NOT NULL,
                raw_text TEXT NOT NULL,
                type TEXT NOT NULL,
                category TEXT NOT NULL,
                subcategory TEXT NOT NULL,
                payment_method TEXT NOT NULL,
                source TEXT NOT NULL,
                account_or_card TEXT,
                is_duplicate INTEGER NOT NULL,
                duplicate_reason TEXT,
                is_selected INTEGER NOT NULL,
                is_verified INTEGER NOT NULL,
                is_notification_sent INTEGER NOT NULL,
                notification_timestamp INTEGER NOT NULL,
                sort_order INTEGER NOT NULL,
                billing_cycle TEXT NOT NULL DEFAULT 'ONE_TIME',
                coverage_days INTEGER NOT NULL DEFAULT 1,
                valid_until TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_pending_epoch ON pending_extracted_transactions(epoch_millis DESC)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_pending_sort ON pending_extracted_transactions(sort_order DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onCreate(db)
        ensureSchemaColumns(db)
    }

    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        if (!db.isReadOnly) {
            ensureSchemaColumns(db)
        }
    }

    private fun ensureSchemaColumns(db: SQLiteDatabase) {
        ensureColumnExists(db, "expenses", "billing_cycle", "TEXT NOT NULL DEFAULT 'ONE_TIME'")
        ensureColumnExists(db, "expenses", "coverage_days", "INTEGER NOT NULL DEFAULT 1")
        ensureColumnExists(db, "expenses", "valid_until", "TEXT NOT NULL DEFAULT ''")
        ensureColumnExists(db, "pending_extracted_transactions", "billing_cycle", "TEXT NOT NULL DEFAULT 'ONE_TIME'")
        ensureColumnExists(db, "pending_extracted_transactions", "coverage_days", "INTEGER NOT NULL DEFAULT 1")
        ensureColumnExists(db, "pending_extracted_transactions", "valid_until", "TEXT NOT NULL DEFAULT ''")
    }

    private fun ensureColumnExists(db: SQLiteDatabase, table: String, column: String, definition: String) {
        var exists = false
        db.rawQuery("PRAGMA table_info($table)", null).use { cursor ->
            val nameIdx = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
                if (nameIdx != -1 && cursor.getString(nameIdx).equals(column, ignoreCase = true)) {
                    exists = true
                    break
                }
            }
        }
        if (!exists) {
            db.execSQL("ALTER TABLE $table ADD COLUMN $column $definition")
        }
    }

    // --- Settings ---

    fun getSetting(key: String): String? {
        val db = readableDatabase
        db.rawQuery("SELECT setting_value FROM app_settings WHERE setting_key = ?", arrayOf(key)).use { cursor ->
            if (cursor.moveToFirst()) {
                return cursor.getString(0)
            }
        }
        return null
    }

    fun setSetting(key: String, value: String) {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("setting_key", key)
            put("setting_value", value)
        }
        db.insertWithOnConflict("app_settings", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun removeSetting(key: String) {
        writableDatabase.delete("app_settings", "setting_key = ?", arrayOf(key))
    }

    // --- Plans ---

    fun loadAllPlans(): List<Plan> {
        val list = mutableListOf<Plan>()
        readableDatabase.rawQuery("SELECT * FROM plans ORDER BY sort_order DESC", null).use { c ->
            val idIdx = c.getColumnIndexOrThrow("id")
            val nameIdx = c.getColumnIndexOrThrow("name")
            val initIdx = c.getColumnIndexOrThrow("initial_purse")
            val remIdx = c.getColumnIndexOrThrow("remaining_purse")
            val essIdx = c.getColumnIndexOrThrow("essentials_budget")
            val desIdx = c.getColumnIndexOrThrow("desires_budget")
            val invIdx = c.getColumnIndexOrThrow("investments_allocation")
            val miscIdx = c.getColumnIndexOrThrow("miscellaneous_budget")
            val actIdx = c.getColumnIndexOrThrow("is_active")
            val typeIdx = c.getColumnIndexOrThrow("plan_type")
            val monthIdx = c.getColumnIndexOrThrow("target_month")
            val yearIdx = c.getColumnIndexOrThrow("target_year")
            val currIdx = c.getColumnIndexOrThrow("currency_code")

            while (c.moveToNext()) {
                val pType = try {
                    PlanType.valueOf(c.getString(typeIdx))
                } catch (_: Exception) {
                    PlanType.MONTHLY
                }
                list.add(
                    Plan(
                        id = c.getString(idIdx),
                        name = SecureCryptoHelper.decryptField(c.getString(nameIdx)),
                        initialPurse = c.getDouble(initIdx),
                        remainingPurse = c.getDouble(remIdx),
                        essentialsBudget = c.getDouble(essIdx),
                        desiresBudget = c.getDouble(desIdx),
                        investmentsAllocation = c.getDouble(invIdx),
                        miscellaneousBudget = c.getDouble(miscIdx),
                        isActive = c.getInt(actIdx) == 1,
                        planType = pType,
                        targetMonth = c.getString(monthIdx),
                        targetYear = c.getInt(yearIdx),
                        currencyCode = c.getString(currIdx)
                    )
                )
            }
        }
        return list
    }

    fun replaceAllPlans(plans: List<Plan>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("plans", null, null)
            plans.forEachIndexed { idx, plan ->
                db.insertWithOnConflict(
                    "plans",
                    null,
                    planToContentValues(plan, (plans.size - idx).toLong()),
                    SQLiteDatabase.CONFLICT_REPLACE
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun upsertPlan(plan: Plan) {
        val db = writableDatabase
        val sortOrder = nextSortOrder(db, "plans")
        db.insertWithOnConflict("plans", null, planToContentValues(plan, sortOrder), SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deletePlan(id: String) {
        writableDatabase.delete("plans", "id = ?", arrayOf(id))
    }

    // --- Expenses ---

    fun loadAllExpenses(): List<ExpenseItem> {
        val list = mutableListOf<ExpenseItem>()
        readableDatabase.rawQuery("SELECT * FROM expenses ORDER BY sort_order DESC", null).use { c ->
            val idIdx = c.getColumnIndexOrThrow("id")
            val catIdx = c.getColumnIndexOrThrow("category")
            val subIdx = c.getColumnIndexOrThrow("subcategory")
            val amtIdx = c.getColumnIndexOrThrow("amount")
            val dateIdx = c.getColumnIndexOrThrow("date")
            val tsIdx = c.getColumnIndexOrThrow("timestamp")
            val merchIdx = c.getColumnIndexOrThrow("merchant")
            val noteIdx = c.getColumnIndexOrThrow("note")
            val payIdx = c.getColumnIndexOrThrow("payment_method")
            val planIdx = c.getColumnIndexOrThrow("plan_id")
            val cycleIdx = c.getColumnIndex("billing_cycle")
            val daysIdx = c.getColumnIndex("coverage_days")
            val validUntilIdx = c.getColumnIndex("valid_until")

            while (c.moveToNext()) {
                val cat = try {
                    ExpenseCategory.valueOf(c.getString(catIdx))
                } catch (_: Exception) {
                    ExpenseCategory.ESSENTIALS
                }
                val cycle = if (cycleIdx != -1 && !c.isNull(cycleIdx)) {
                    try {
                        BillingCycle.valueOf(c.getString(cycleIdx))
                    } catch (_: Exception) {
                        BillingCycle.ONE_TIME
                    }
                } else {
                    BillingCycle.ONE_TIME
                }
                val covDays = if (daysIdx != -1 && !c.isNull(daysIdx)) {
                    c.getInt(daysIdx).coerceAtLeast(1)
                } else {
                    1
                }
                val validUntil = if (validUntilIdx != -1 && !c.isNull(validUntilIdx)) {
                    c.getString(validUntilIdx)
                } else {
                    ""
                }
                list.add(
                    ExpenseItem(
                        id = c.getString(idIdx),
                        category = cat,
                        subcategory = c.getString(subIdx),
                        amount = c.getDouble(amtIdx),
                        date = c.getString(dateIdx),
                        merchant = SecureCryptoHelper.decryptField(c.getString(merchIdx)),
                        note = SecureCryptoHelper.decryptField(c.getString(noteIdx)),
                        paymentMethod = c.getString(payIdx),
                        planId = c.getString(planIdx),
                        timestamp = c.getString(tsIdx),
                        billingCycle = cycle,
                        coverageDays = covDays,
                        validUntil = validUntil
                    )
                )
            }
        }
        return list
    }

    fun insertExpenseAtTop(item: ExpenseItem) {
        val db = writableDatabase
        val sortOrder = nextSortOrder(db, "expenses")
        db.insertWithOnConflict("expenses", null, expenseToContentValues(item, sortOrder), SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun insertExpensesAtTop(items: List<ExpenseItem>) {
        if (items.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            var order = nextSortOrder(db, "expenses")
            for (i in items.indices.reversed()) {
                db.insertWithOnConflict(
                    "expenses",
                    null,
                    expenseToContentValues(items[i], order++),
                    SQLiteDatabase.CONFLICT_REPLACE
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun updateExpense(item: ExpenseItem) {
        val db = writableDatabase
        val cv = expenseToContentValues(item, existingSortOrder(db, "expenses", item.id) ?: nextSortOrder(db, "expenses"))
        db.insertWithOnConflict("expenses", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteExpense(id: String) {
        writableDatabase.delete("expenses", "id = ?", arrayOf(id))
    }

    fun deleteExpenses(ids: Set<String>) {
        if (ids.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (id in ids) {
                db.delete("expenses", "id = ?", arrayOf(id))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun replaceAllExpenses(items: List<ExpenseItem>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("expenses", null, null)
            items.forEachIndexed { idx, exp ->
                db.insertWithOnConflict(
                    "expenses",
                    null,
                    expenseToContentValues(exp, (items.size - idx).toLong()),
                    SQLiteDatabase.CONFLICT_REPLACE
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // --- Investments ---

    fun loadAllInvestments(): List<InvestmentItem> {
        val list = mutableListOf<InvestmentItem>()
        readableDatabase.rawQuery("SELECT * FROM investments ORDER BY sort_order DESC", null).use { c ->
            val idIdx = c.getColumnIndexOrThrow("id")
            val nameIdx = c.getColumnIndexOrThrow("name")
            val typeIdx = c.getColumnIndexOrThrow("type")
            val provIdx = c.getColumnIndexOrThrow("provider")
            val amtIdx = c.getColumnIndexOrThrow("amount")
            val rateIdx = c.getColumnIndexOrThrow("annual_interest_rate")
            val durIdx = c.getColumnIndexOrThrow("duration_months")
            val startIdx = c.getColumnIndexOrThrow("start_date")
            val matDateIdx = c.getColumnIndexOrThrow("maturity_date")
            val matValIdx = c.getColumnIndexOrThrow("expected_maturity_value")
            val noteIdx = c.getColumnIndexOrThrow("note")

            while (c.moveToNext()) {
                val type = try {
                    InvestmentType.valueOf(c.getString(typeIdx))
                } catch (_: Exception) {
                    InvestmentType.OTHER
                }
                list.add(
                    InvestmentItem(
                        id = c.getString(idIdx),
                        name = SecureCryptoHelper.decryptField(c.getString(nameIdx)),
                        type = type,
                        provider = SecureCryptoHelper.decryptField(c.getString(provIdx)),
                        amount = c.getDouble(amtIdx),
                        annualInterestRate = c.getDouble(rateIdx),
                        durationMonths = c.getInt(durIdx),
                        startDate = c.getString(startIdx),
                        maturityDate = c.getString(matDateIdx),
                        expectedMaturityValue = c.getDouble(matValIdx),
                        note = SecureCryptoHelper.decryptField(c.getString(noteIdx))
                    )
                )
            }
        }
        return list
    }

    fun insertInvestmentAtTop(item: InvestmentItem) {
        val db = writableDatabase
        val sortOrder = nextSortOrder(db, "investments")
        db.insertWithOnConflict("investments", null, investmentToContentValues(item, sortOrder), SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun updateInvestment(item: InvestmentItem) {
        val db = writableDatabase
        val cv = investmentToContentValues(item, existingSortOrder(db, "investments", item.id) ?: nextSortOrder(db, "investments"))
        db.insertWithOnConflict("investments", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteInvestment(id: String) {
        writableDatabase.delete("investments", "id = ?", arrayOf(id))
    }

    fun deleteInvestments(ids: Set<String>) {
        if (ids.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (id in ids) {
                db.delete("investments", "id = ?", arrayOf(id))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun replaceAllInvestments(items: List<InvestmentItem>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("investments", null, null)
            items.forEachIndexed { idx, inv ->
                db.insertWithOnConflict(
                    "investments",
                    null,
                    investmentToContentValues(inv, (items.size - idx).toLong()),
                    SQLiteDatabase.CONFLICT_REPLACE
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // --- Pending Extracted Transactions ---

    fun loadAllPendingTransactions(): List<ExtractedTransaction> {
        val list = mutableListOf<ExtractedTransaction>()
        readableDatabase.rawQuery("SELECT * FROM pending_extracted_transactions ORDER BY sort_order DESC", null).use { c ->
            val idIdx = c.getColumnIndexOrThrow("id")
            val dateIdx = c.getColumnIndexOrThrow("date")
            val tsIdx = c.getColumnIndexOrThrow("timestamp")
            val amtIdx = c.getColumnIndexOrThrow("amount")
            val merchIdx = c.getColumnIndexOrThrow("merchant")
            val noteIdx = c.getColumnIndexOrThrow("note")
            val rawIdx = c.getColumnIndexOrThrow("raw_text")
            val typeIdx = c.getColumnIndexOrThrow("type")
            val catIdx = c.getColumnIndexOrThrow("category")
            val subIdx = c.getColumnIndexOrThrow("subcategory")
            val payIdx = c.getColumnIndexOrThrow("payment_method")
            val srcIdx = c.getColumnIndexOrThrow("source")
            val accIdx = c.getColumnIndexOrThrow("account_or_card")
            val dupIdx = c.getColumnIndexOrThrow("is_duplicate")
            val dupReasonIdx = c.getColumnIndexOrThrow("duplicate_reason")
            val selIdx = c.getColumnIndexOrThrow("is_selected")
            val verIdx = c.getColumnIndexOrThrow("is_verified")
            val notifIdx = c.getColumnIndexOrThrow("is_notification_sent")
            val notifTsIdx = c.getColumnIndexOrThrow("notification_timestamp")
            val cycleIdx = c.getColumnIndex("billing_cycle")
            val daysIdx = c.getColumnIndex("coverage_days")
            val validUntilIdx = c.getColumnIndex("valid_until")

            while (c.moveToNext()) {
                val type = try {
                    TransactionType.valueOf(c.getString(typeIdx))
                } catch (_: Exception) {
                    TransactionType.DEBIT
                }
                val cat = try {
                    ExpenseCategory.valueOf(c.getString(catIdx))
                } catch (_: Exception) {
                    ExpenseCategory.ESSENTIALS
                }
                val src = try {
                    ExtractionSource.valueOf(c.getString(srcIdx))
                } catch (_: Exception) {
                    ExtractionSource.SMS
                }
                val cycle = if (cycleIdx != -1 && !c.isNull(cycleIdx)) {
                    try {
                        BillingCycle.valueOf(c.getString(cycleIdx))
                    } catch (_: Exception) {
                        BillingCycle.ONE_TIME
                    }
                } else {
                    BillingCycle.ONE_TIME
                }
                val covDays = if (daysIdx != -1 && !c.isNull(daysIdx)) {
                    c.getInt(daysIdx).coerceAtLeast(1)
                } else {
                    1
                }
                val validUntil = if (validUntilIdx != -1 && !c.isNull(validUntilIdx)) {
                    c.getString(validUntilIdx)
                } else {
                    ""
                }
                list.add(
                    ExtractedTransaction(
                        id = c.getString(idIdx),
                        date = c.getString(dateIdx),
                        amount = c.getDouble(amtIdx),
                        merchant = SecureCryptoHelper.decryptField(c.getString(merchIdx)),
                        note = SecureCryptoHelper.decryptField(c.getString(noteIdx)),
                        rawText = SecureCryptoHelper.decryptField(c.getString(rawIdx)),
                        type = type,
                        category = cat,
                        subcategory = c.getString(subIdx),
                        paymentMethod = c.getString(payIdx),
                        source = src,
                        accountOrCard = if (c.isNull(accIdx)) null else SecureCryptoHelper.decryptNullableField(c.getString(accIdx)),
                        isDuplicate = c.getInt(dupIdx) == 1,
                        duplicateReason = if (c.isNull(dupReasonIdx)) null else SecureCryptoHelper.decryptNullableField(c.getString(dupReasonIdx)),
                        isSelected = c.getInt(selIdx) == 1,
                        isVerified = c.getInt(verIdx) == 1,
                        isNotificationSent = c.getInt(notifIdx) == 1,
                        notificationTimestamp = c.getLong(notifTsIdx),
                        timestamp = c.getString(tsIdx),
                        billingCycle = cycle,
                        coverageDays = covDays,
                        validUntil = validUntil
                    )
                )
            }
        }
        return list
    }

    fun insertPendingTransactionsAtTop(items: List<ExtractedTransaction>) {
        if (items.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            var order = nextSortOrder(db, "pending_extracted_transactions")
            for (i in items.indices.reversed()) {
                db.insertWithOnConflict(
                    "pending_extracted_transactions",
                    null,
                    pendingToContentValues(items[i], order++),
                    SQLiteDatabase.CONFLICT_REPLACE
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun updatePendingTransaction(item: ExtractedTransaction) {
        val db = writableDatabase
        val sortOrder = existingSortOrder(db, "pending_extracted_transactions", item.id)
            ?: nextSortOrder(db, "pending_extracted_transactions")
        db.insertWithOnConflict(
            "pending_extracted_transactions",
            null,
            pendingToContentValues(item, sortOrder),
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun deletePendingTransaction(id: String) {
        writableDatabase.delete("pending_extracted_transactions", "id = ?", arrayOf(id))
    }

    fun deletePendingTransactions(ids: Set<String>) {
        if (ids.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (id in ids) {
                db.delete("pending_extracted_transactions", "id = ?", arrayOf(id))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun replaceAllPendingTransactions(items: List<ExtractedTransaction>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("pending_extracted_transactions", null, null)
            items.forEachIndexed { idx, item ->
                db.insertWithOnConflict(
                    "pending_extracted_transactions",
                    null,
                    pendingToContentValues(item, (items.size - idx).toLong()),
                    SQLiteDatabase.CONFLICT_REPLACE
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // --- One-time Legacy SharedPreferences Migration ---

    fun migrateFromLegacyPrefsIfNeeded(prefs: SharedPreferences): Boolean {
        if (getSetting(SETTING_MIGRATED_PREFS) == "1") return false

        val wasInitialized = prefs.getBoolean("key_initialized", false)
        if (!wasInitialized) {
            setSetting(SETTING_MIGRATED_PREFS, "1")
            return false
        }

        val userName = prefs.getString("key_user_name", "User") ?: "User"
        val budgetVal = prefs.getFloat("key_monthly_budget", -1f)
        val currCode = prefs.getString("key_currency_code", "USD") ?: "USD"

        val migratedPlans = mutableListOf<Plan>()
        val plansJson = prefs.getString("key_plans", null)
        if (!plansJson.isNullOrEmpty()) {
            try {
                val array = JSONArray(plansJson)
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val pType = try {
                        PlanType.valueOf(obj.optString("planType", PlanType.MONTHLY.name))
                    } catch (_: Exception) {
                        PlanType.MONTHLY
                    }
                    migratedPlans.add(
                        Plan(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            initialPurse = obj.optDouble("initialPurse", 0.0),
                            remainingPurse = obj.optDouble("remainingPurse", 0.0),
                            essentialsBudget = obj.optDouble("essentialsBudget", 0.0),
                            desiresBudget = obj.optDouble("desiresBudget", 0.0),
                            investmentsAllocation = obj.optDouble("investmentsAllocation", 0.0),
                            miscellaneousBudget = obj.optDouble("miscellaneousBudget", 0.0),
                            isActive = obj.optBoolean("isActive", false),
                            planType = pType,
                            targetMonth = obj.optString("targetMonth", "November"),
                            targetYear = obj.optInt("targetYear", Calendar.getInstance().get(Calendar.YEAR)),
                            currencyCode = obj.optString("currencyCode", currCode)
                        )
                    )
                }
            } catch (_: Exception) {}
        }

        val migratedExpenses = mutableListOf<ExpenseItem>()
        val expensesJson = prefs.getString("key_expenses", null)
        if (!expensesJson.isNullOrEmpty()) {
            try {
                val array = JSONArray(expensesJson)
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val cat = try {
                        ExpenseCategory.valueOf(obj.optString("category", ExpenseCategory.ESSENTIALS.name))
                    } catch (_: Exception) {
                        ExpenseCategory.ESSENTIALS
                    }
                    migratedExpenses.add(
                        ExpenseItem(
                            id = obj.getString("id"),
                            category = cat,
                            subcategory = obj.getString("subcategory"),
                            amount = obj.getDouble("amount"),
                            date = obj.getString("date"),
                            merchant = obj.optString("merchant", ""),
                            note = obj.optString("note", ""),
                            paymentMethod = obj.optString("paymentMethod", "Debit card"),
                            planId = obj.optString("planId", ""),
                            timestamp = obj.optString("timestamp", "")
                        )
                    )
                }
            } catch (_: Exception) {}
        }

        val migratedInvestments = mutableListOf<InvestmentItem>()
        val investmentsJson = prefs.getString("key_investments", null)
        if (!investmentsJson.isNullOrEmpty()) {
            try {
                val array = JSONArray(investmentsJson)
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val type = try {
                        InvestmentType.valueOf(obj.optString("type", InvestmentType.STOCKS.name))
                    } catch (_: Exception) {
                        InvestmentType.OTHER
                    }
                    migratedInvestments.add(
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
            } catch (_: Exception) {}
        }

        val migratedPending = mutableListOf<ExtractedTransaction>()
        val pendingJson = prefs.getString("key_pending_transactions", null)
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
                    migratedPending.add(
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
                            timestamp = obj.optString("timestamp", "")
                        )
                    )
                }
            } catch (_: Exception) {}
        }

        val db = writableDatabase
        db.beginTransaction()
        try {
            replaceAllPlans(migratedPlans)
            replaceAllExpenses(migratedExpenses)
            replaceAllInvestments(migratedInvestments)
            replaceAllPendingTransactions(migratedPending)

            setSetting(SETTING_USER_NAME, SecureCryptoHelper.encryptField(userName))
            setSetting(SETTING_CURRENCY_CODE, currCode)
            if (budgetVal >= 0f) {
                setSetting(SETTING_MONTHLY_BUDGET, budgetVal.toDouble().toString())
            }
            setSetting(SETTING_INITIALIZED, "1")
            setSetting(SETTING_MIGRATED_PREFS, "1")
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        // Scrub legacy plaintext financial JSON keys from SharedPreferences after successful migration
        prefs.edit()
            .remove("key_plans")
            .remove("key_expenses")
            .remove("key_investments")
            .remove("key_pending_transactions")
            .remove("key_monthly_budget")
            .remove("key_user_name")
            .remove("key_currency_code")
            .apply()

        return true
    }

    // --- Helpers ---

    private fun nextSortOrder(db: SQLiteDatabase, table: String): Long {
        db.rawQuery("SELECT COALESCE(MAX(sort_order), 0) FROM $table", null).use { c ->
            return if (c.moveToFirst()) c.getLong(0) + 1L else 1L
        }
    }

    private fun existingSortOrder(db: SQLiteDatabase, table: String, id: String): Long? {
        db.rawQuery("SELECT sort_order FROM $table WHERE id = ?", arrayOf(id)).use { c ->
            return if (c.moveToFirst()) c.getLong(0) else null
        }
    }

    private fun planToContentValues(plan: Plan, sortOrder: Long): ContentValues {
        return ContentValues().apply {
            put("id", plan.id)
            put("name", SecureCryptoHelper.encryptField(plan.name))
            put("initial_purse", plan.initialPurse)
            put("remaining_purse", plan.remainingPurse)
            put("essentials_budget", plan.essentialsBudget)
            put("desires_budget", plan.desiresBudget)
            put("investments_allocation", plan.investmentsAllocation)
            put("miscellaneous_budget", plan.miscellaneousBudget)
            put("is_active", if (plan.isActive) 1 else 0)
            put("plan_type", plan.planType.name)
            put("target_month", plan.targetMonth)
            put("target_year", plan.targetYear)
            put("currency_code", plan.currencyCode)
            put("sort_order", sortOrder)
        }
    }

    private fun expenseToContentValues(item: ExpenseItem, sortOrder: Long): ContentValues {
        return ContentValues().apply {
            put("id", item.id)
            put("category", item.category.name)
            put("subcategory", item.subcategory)
            put("amount", item.amount)
            put("date", item.date)
            put("timestamp", item.timestamp)
            put("epoch_millis", computeEpochMillis(item.date, item.timestamp))
            put("merchant", SecureCryptoHelper.encryptField(item.merchant))
            put("note", SecureCryptoHelper.encryptField(item.note))
            put("payment_method", item.paymentMethod)
            put("plan_id", item.planId)
            put("sort_order", sortOrder)
            put("billing_cycle", item.billingCycle.name)
            put("coverage_days", item.coverageDays.coerceAtLeast(1))
            put("valid_until", item.validUntil)
        }
    }

    private fun investmentToContentValues(item: InvestmentItem, sortOrder: Long): ContentValues {
        return ContentValues().apply {
            put("id", item.id)
            put("name", SecureCryptoHelper.encryptField(item.name))
            put("type", item.type.name)
            put("provider", SecureCryptoHelper.encryptField(item.provider))
            put("amount", item.amount)
            put("annual_interest_rate", item.annualInterestRate)
            put("duration_months", item.durationMonths)
            put("start_date", item.startDate)
            put("maturity_date", item.maturityDate)
            put("expected_maturity_value", item.expectedMaturityValue)
            put("note", SecureCryptoHelper.encryptField(item.note))
            put("sort_order", sortOrder)
        }
    }

    private fun pendingToContentValues(item: ExtractedTransaction, sortOrder: Long): ContentValues {
        val scrubbedRaw = SecureCryptoHelper.scrubSensitiveRawText(item.rawText)
        return ContentValues().apply {
            put("id", item.id)
            put("date", item.date)
            put("timestamp", item.timestamp)
            put("epoch_millis", computeEpochMillis(item.date, item.timestamp))
            put("amount", item.amount)
            put("merchant", SecureCryptoHelper.encryptField(item.merchant))
            put("note", SecureCryptoHelper.encryptField(item.note))
            put("raw_text", SecureCryptoHelper.encryptField(scrubbedRaw))
            put("type", item.type.name)
            put("category", item.category.name)
            put("subcategory", item.subcategory)
            put("payment_method", item.paymentMethod)
            put("source", item.source.name)
            if (item.accountOrCard != null) {
                put("account_or_card", SecureCryptoHelper.encryptField(item.accountOrCard))
            } else {
                putNull("account_or_card")
            }
            put("is_duplicate", if (item.isDuplicate) 1 else 0)
            if (item.duplicateReason != null) {
                put("duplicate_reason", SecureCryptoHelper.encryptField(item.duplicateReason!!))
            } else {
                putNull("duplicate_reason")
            }
            put("is_selected", if (item.isSelected) 1 else 0)
            put("is_verified", if (item.isVerified) 1 else 0)
            put("is_notification_sent", if (item.isNotificationSent) 1 else 0)
            put("notification_timestamp", item.notificationTimestamp)
            put("sort_order", sortOrder)
            put("billing_cycle", item.billingCycle.name)
            put("coverage_days", item.coverageDays.coerceAtLeast(1))
            put("valid_until", item.validUntil)
        }
    }

    private fun computeEpochMillis(dateStr: String, timeStr: String): Long {
        val baseDate = AppDataRepository.parseExpenseDate(dateStr) ?: return System.currentTimeMillis()
        val cal = Calendar.getInstance().apply { time = baseDate }
        if (timeStr.isNotBlank()) {
            val timeFormats = listOf("h:mm a", "hh:mm a", "H:mm", "HH:mm")
            for (pattern in timeFormats) {
                try {
                    val fmt = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                    val parsedTime = fmt.parse(timeStr.trim())
                    if (parsedTime != null) {
                        val tCal = Calendar.getInstance().apply { time = parsedTime }
                        cal.set(Calendar.HOUR_OF_DAY, tCal.get(Calendar.HOUR_OF_DAY))
                        cal.set(Calendar.MINUTE, tCal.get(Calendar.MINUTE))
                        cal.set(Calendar.SECOND, 0)
                        break
                    }
                } catch (_: Exception) {}
            }
        }
        return cal.timeInMillis
    }
}
