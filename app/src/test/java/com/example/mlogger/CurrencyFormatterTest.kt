package com.example.mlogger

import com.example.mlogger.data.CurrencyFormatter
import org.junit.Assert.assertEquals
import org.junit.Test

class CurrencyFormatterTest {

    @Test
    fun testIndianNumberingFormatForINR() {
        assertEquals("0", CurrencyFormatter.formatNumber(0.0, decimals = 0, currencyCode = "INR"))
        assertEquals("999", CurrencyFormatter.formatNumber(999.0, decimals = 0, currencyCode = "INR"))
        assertEquals("1,000", CurrencyFormatter.formatNumber(1000.0, decimals = 0, currencyCode = "INR"))
        assertEquals("10,000", CurrencyFormatter.formatNumber(10000.0, decimals = 0, currencyCode = "INR"))
        assertEquals("1,00,000", CurrencyFormatter.formatNumber(100000.0, decimals = 0, currencyCode = "INR"))
        assertEquals("10,00,000", CurrencyFormatter.formatNumber(1000000.0, decimals = 0, currencyCode = "INR"))
        assertEquals("1,00,00,000.00", CurrencyFormatter.formatNumber(10000000.0, decimals = 2, currencyCode = "INR"))
        assertEquals("₹1,00,000.50", CurrencyFormatter.formatAmount(100000.5, "₹"))
        assertEquals("-₹ 10,00,000.00", CurrencyFormatter.formatAmount(-1000000.0, "₹", spaceAfterSymbol = true))
    }

    @Test
    fun testWesternNumberingFormatForNonINR() {
        assertEquals("1,000", CurrencyFormatter.formatNumber(1000.0, decimals = 0, currencyCode = "USD"))
        assertEquals("100,000", CurrencyFormatter.formatNumber(100000.0, decimals = 0, currencyCode = "USD"))
        assertEquals("1,000,000", CurrencyFormatter.formatNumber(1000000.0, decimals = 0, currencyCode = "USD"))
        assertEquals("$1,000,000.00", CurrencyFormatter.formatAmount(1000000.0, "$", currencyCode = "USD"))
        assertEquals("-$ 100,000.00", CurrencyFormatter.formatAmount(-100000.0, "$", spaceAfterSymbol = true, currencyCode = "USD"))
    }

    @Test
    fun testRoundingCarryOverAndNegativeZeroGuard() {
        assertEquals("₹1,000.00", CurrencyFormatter.formatAmount(999.996, "₹"))
        assertEquals("₹0.00", CurrencyFormatter.formatAmount(-0.001, "₹"))
    }
}
