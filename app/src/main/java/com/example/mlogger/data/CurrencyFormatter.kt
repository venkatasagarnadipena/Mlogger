package com.example.mlogger.data

import java.util.Locale
import kotlin.math.abs

object CurrencyFormatter {

    fun isIndianNumbering(
        currencyCode: String? = null,
        currencySymbol: String? = null
    ): Boolean {
        return currencyCode.equals("INR", ignoreCase = true) ||
            currencySymbol?.trim() == "₹"
    }

    fun formatNumber(
        amount: Double,
        decimals: Int = 2,
        currencyCode: String? = null,
        currencySymbol: String? = null
    ): String {
        val safeDecimals = decimals.coerceAtLeast(0)
        val safeAmount = if (amount.isFinite()) amount else 0.0
        val absValue = abs(safeAmount)
        val raw = String.format(Locale.US, "%.${safeDecimals}f", absValue)
        val dotIndex = raw.indexOf('.')
        val intPart = if (dotIndex >= 0) raw.substring(0, dotIndex) else raw
        val fracPart = if (dotIndex >= 0) raw.substring(dotIndex) else ""

        val groupedInt = if (intPart.length <= 3) {
            intPart
        } else if (isIndianNumbering(currencyCode, currencySymbol)) {
            val lastThree = intPart.takeLast(3)
            val rest = intPart.dropLast(3)
            val restGrouped = rest.reversed().chunked(2).joinToString(",").reversed()
            "$restGrouped,$lastThree"
        } else {
            intPart.reversed().chunked(3).joinToString(",").reversed()
        }

        val isZeroAfterRounding = intPart.all { it == '0' } &&
            (fracPart.isEmpty() || fracPart.drop(1).all { it == '0' })
        val sign = if (safeAmount < 0.0 && !isZeroAfterRounding) "-" else ""
        return "$sign$groupedInt$fracPart"
    }

    fun formatAmount(
        amount: Double,
        currencySymbol: String,
        decimals: Int = 2,
        spaceAfterSymbol: Boolean = false,
        currencyCode: String? = null
    ): String {
        val formattedNumber = formatNumber(
            amount = amount,
            decimals = decimals,
            currencyCode = currencyCode,
            currencySymbol = currencySymbol
        )
        val isNegative = formattedNumber.startsWith("-")
        val unsignedNumber = if (isNegative) formattedNumber.drop(1) else formattedNumber
        val separator = if (spaceAfterSymbol) " " else ""
        val prefix = if (isNegative) "-" else ""
        return "$prefix$currencySymbol$separator$unsignedNumber"
    }
}
