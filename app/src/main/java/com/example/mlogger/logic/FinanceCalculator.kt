package com.example.mlogger.logic

import com.example.mlogger.data.BudgetConfig
import com.example.mlogger.data.Expense
import com.example.mlogger.data.Investment

object FinanceCalculator {

    data class BudgetSummary(
        val needsTarget: Double,
        val needsActual: Double,
        val wantsTarget: Double,
        val wantsActual: Double,
        val investTarget: Double,
        val investActual: Double,
        val totalIncome: Double,
        val totalSpent: Double,
        val uselessSpent: Double
    )

    fun calculateMonthlySummary(config: BudgetConfig, expenses: List<Expense>, investments: List<Investment>): BudgetSummary {
        val income = config.monthlyIncome
        val needsTarget = income * config.needsPct
        val wantsTarget = income * config.wantsPct
        val investTarget = income * config.investPct

        // Simple category mapping logic (this could be expanded)
        // For now, let's assume some categories are Needs, some are Wants
        // Real logic in Excel had specific mapping which we can refine
        val needsCategories = listOf("Rent", "Electricity", "Internet", "Daily Supplies", "Food")
        
        var needsActual = 0.0
        var wantsActual = 0.0
        var uselessSpent = 0.0

        expenses.forEach {
            if (it.category in needsCategories) {
                needsActual += it.amount
            } else {
                wantsActual += it.amount
            }
            if (it.isUseless) {
                uselessSpent += it.amount
            }
        }

        val investActual = investments.filter { it.status == "Done" }.sumOf { it.amount }

        return BudgetSummary(
            needsTarget = needsTarget,
            needsActual = needsActual,
            wantsTarget = wantsTarget,
            wantsActual = wantsActual,
            investTarget = investTarget,
            investActual = investActual,
            totalIncome = income,
            totalSpent = needsActual + wantsActual,
            uselessSpent = uselessSpent
        )
    }

    data class YearlySummary(
        val plannedYearly: Double,
        val actualYearly: Double,
        val difference: Double,
        val efficiencyScore: Double
    )

    fun calculateYearlySummary(config: BudgetConfig, allYearExpenses: List<Expense>): YearlySummary {
        val planned = config.yearlyAmount
        val actual = allYearExpenses.sumOf { it.amount }
        val diff = planned - actual
        val score = if (planned > 0) (actual / planned) * 100 else 0.0
        
        return YearlySummary(
            plannedYearly = planned,
            actualYearly = actual,
            difference = diff,
            efficiencyScore = score
        )
    }
}
