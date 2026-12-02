package com.example.mlogger

import com.example.mlogger.data.AppDataRepository
import com.example.mlogger.data.InvestmentType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class InvestmentMaturityTest {

    @Before
    fun setUp() {
        AppDataRepository.plans.clear()
        AppDataRepository.expenses.clear()
        AppDataRepository.investments.clear()
    }

    @After
    fun tearDown() {
        AppDataRepository.plans.clear()
        AppDataRepository.expenses.clear()
        AppDataRepository.investments.clear()
    }

    @Test
    fun testInvestmentTypesDefaultMaturityBehavior() {
        assertTrue(InvestmentType.FIXED_DEPOSIT.supportsMaturityByDefault)
        assertTrue(InvestmentType.BONDS.supportsMaturityByDefault)

        assertFalse(InvestmentType.STOCKS.supportsMaturityByDefault)
        assertFalse(InvestmentType.FUNDS.supportsMaturityByDefault)
        assertFalse(InvestmentType.CRYPTO.supportsMaturityByDefault)
        assertFalse(InvestmentType.GOLD.supportsMaturityByDefault)
        assertFalse(InvestmentType.SAVINGS_ACCOUNT.supportsMaturityByDefault)
        assertFalse(InvestmentType.OTHER.supportsMaturityByDefault)
    }

    @Test
    fun testOpenEndedStockInvestmentSavesWithoutMaturityDateAndMetricsStayAccurate() {
        AppDataRepository.addInvestment(
            name = "Apple Inc.",
            type = InvestmentType.STOCKS,
            provider = "Zerodha",
            amount = 15000.0,
            rate = 0.0,
            duration = 0,
            startDate = "Dec 2, 2026",
            maturityDate = "",
            maturityValue = 15000.0
        )

        assertEquals(1, AppDataRepository.investments.size)
        val saved = AppDataRepository.investments.first()
        assertEquals("", saved.maturityDate)
        assertEquals(0, saved.durationMonths)
        assertEquals("Stocks • Open-ended", saved.note)

        val metrics = AppDataRepository.getPortfolioMetrics()
        assertEquals(15000.0, metrics.totalInvested, 0.001)
        assertEquals(15000.0, metrics.expectedMaturityValue, 0.001)
        assertEquals(0.0, metrics.totalGain, 0.001)
    }
}
