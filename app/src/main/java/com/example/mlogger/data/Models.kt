package com.example.mlogger.data

import androidx.compose.ui.graphics.Color
import com.example.mlogger.ui.theme.AccentCyan
import com.example.mlogger.ui.theme.AccentOrange
import com.example.mlogger.ui.theme.AccentPink
import com.example.mlogger.ui.theme.AccentPurple

data class CurrencyInfo(
    val code: String,
    val symbol: String,
    val name: String
)

object SupportedCurrencies {
    val defaultCurrency = CurrencyInfo("USD", "$", "US Dollar")

    val all = listOf(
        CurrencyInfo("USD", "$", "US Dollar"),
        CurrencyInfo("EUR", "€", "Euro"),
        CurrencyInfo("GBP", "£", "British Pound"),
        CurrencyInfo("INR", "₹", "Indian Rupee"),
        CurrencyInfo("JPY", "¥", "Japanese Yen"),
        CurrencyInfo("CAD", "C$", "Canadian Dollar"),
        CurrencyInfo("AUD", "A$", "Australian Dollar"),
        CurrencyInfo("CHF", "CHF", "Swiss Franc"),
        CurrencyInfo("CNY", "¥", "Chinese Yuan"),
        CurrencyInfo("SGD", "S$", "Singapore Dollar"),
        CurrencyInfo("AED", "AED", "UAE Dirham"),
        CurrencyInfo("SAR", "SAR", "Saudi Riyal"),
        CurrencyInfo("NZD", "NZ$", "New Zealand Dollar"),
        CurrencyInfo("BRL", "R$", "Brazilian Real"),
        CurrencyInfo("KRW", "₩", "South Korean Won"),
        CurrencyInfo("MXN", "Mex$", "Mexican Peso"),
        CurrencyInfo("ZAR", "R", "South African Rand"),
        CurrencyInfo("SEK", "kr", "Swedish Krona"),
        CurrencyInfo("NOK", "kr", "Norwegian Krone"),
        CurrencyInfo("TRY", "₺", "Turkish Lira"),
        CurrencyInfo("RUB", "₽", "Russian Ruble"),
        CurrencyInfo("HKD", "HK$", "Hong Kong Dollar"),
        CurrencyInfo("MYR", "RM", "Malaysian Ringgit"),
        CurrencyInfo("IDR", "Rp", "Indonesian Rupiah"),
        CurrencyInfo("THB", "฿", "Thai Baht"),
        CurrencyInfo("PHP", "₱", "Philippine Peso"),
        CurrencyInfo("PLN", "zł", "Polish Zloty")
    )
}

enum class ExpenseCategory(val displayName: String, val color: Color) {
    ESSENTIALS("Essentials", AccentOrange),
    DESIRES("Desires", AccentPink),
    MISCELLANEOUS("Miscellaneous", AccentPurple),
    INVESTMENTS("Investments", AccentCyan)
}

enum class InvestmentType(
    val displayName: String,
    val color: Color = AccentCyan,
    val supportsMaturityByDefault: Boolean = false
) {
    FIXED_DEPOSIT("Fixed Deposit", Color(0xFFFFD700), supportsMaturityByDefault = true),
    SAVINGS_ACCOUNT("Savings Account", Color(0xFF4DD0E1), supportsMaturityByDefault = false),
    STOCKS("Stocks", AccentCyan, supportsMaturityByDefault = false),
    BONDS("Bonds", Color(0xFFB388FF), supportsMaturityByDefault = true),
    FUNDS("Mutual Funds", Color(0xFF69F0AE), supportsMaturityByDefault = false),
    CRYPTO("Crypto", Color(0xFFFF9100), supportsMaturityByDefault = false),
    GOLD("Gold", Color(0xFFFFC107), supportsMaturityByDefault = false),
    OTHER("Other", Color(0xFF80CBC4), supportsMaturityByDefault = false)
}

enum class PlanType(val displayName: String) {
    MONTHLY("Monthly"),
    YEARLY("Yearly")
}

enum class BillingCycle(val displayName: String) {
    ONE_TIME("One-time"),
    MONTHLY("Monthly"),
    YEARLY("Yearly"),
    CUSTOM("Custom")
}

data class Plan(
    val id: String,
    val name: String,
    val initialPurse: Double,
    val remainingPurse: Double,
    val essentialsBudget: Double,
    val desiresBudget: Double,
    val investmentsAllocation: Double,
    val miscellaneousBudget: Double = 0.0,
    val isActive: Boolean = false,
    val planType: PlanType = PlanType.MONTHLY,
    val targetMonth: String = "November",
    val targetYear: Int = 2026,
    val currencyCode: String = "USD"
)

data class ExpenseItem(
    val id: String,
    val category: ExpenseCategory,
    val subcategory: String,
    val amount: Double,
    val date: String,
    val merchant: String = "",
    val note: String = "",
    val paymentMethod: String = "Debit card",
    val planId: String = "",
    val timestamp: String = "",
    val billingCycle: BillingCycle = BillingCycle.ONE_TIME,
    val coverageDays: Int = 1,
    val validUntil: String = ""
) {
    val isAmortized: Boolean
        get() = billingCycle != BillingCycle.ONE_TIME || coverageDays > 1

    val effectiveCoverageDays: Int
        get() = when {
            coverageDays > 1 -> coverageDays
            billingCycle == BillingCycle.MONTHLY -> 30
            billingCycle == BillingCycle.YEARLY -> 365
            else -> 1
        }

    val dailyAmortizedAmount: Double
        get() = if (effectiveCoverageDays > 1) amount / effectiveCoverageDays else amount
}

data class InvestmentItem(
    val id: String,
    val name: String,
    val type: InvestmentType,
    val provider: String,
    val amount: Double,
    val annualInterestRate: Double = 0.0,
    val durationMonths: Int = 0,
    val startDate: String = "",
    val maturityDate: String = "",
    val expectedMaturityValue: Double = 0.0,
    val note: String = "October 2026 Allocation recorded"
)

enum class AnalyticsTimeframe(val label: String) {
    DAILY("Daily"),
    MONTHLY("Monthly"),
    YEARLY("Yearly")
}

data class DaySpending(
    val dayLabel: String,
    val essentials: Double,
    val desires: Double,
    val miscellaneous: Double = 0.0,
    val investments: Double = 0.0
) {
    constructor(dayLabel: String, essentials: Double, desires: Double) : this(
        dayLabel = dayLabel,
        essentials = essentials,
        desires = desires,
        miscellaneous = 0.0,
        investments = 0.0
    )
}

data class QuarterSpending(
    val quarterLabel: String,
    val amount: Double,
    val investments: Double = 0.0
) {
    constructor(quarterLabel: String, amount: Double) : this(
        quarterLabel = quarterLabel,
        amount = amount,
        investments = 0.0
    )
}

data class SubcategoryTooltipEntry(
    val name: String,
    val amount: Double,
    val category: ExpenseCategory
)

