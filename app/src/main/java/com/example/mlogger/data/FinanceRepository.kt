package com.example.mlogger.data

import kotlinx.coroutines.flow.Flow

class FinanceRepository(
    private val expenseDao: ExpenseDao,
    private val investmentDao: InvestmentDao,
    private val budgetConfigDao: BudgetConfigDao
) {
    val allExpenses: Flow<List<Expense>> = expenseDao.getAllExpenses()
    val allInvestments: Flow<List<Investment>> = investmentDao.getAllInvestments()
    val config: Flow<BudgetConfig?> = budgetConfigDao.getConfig()

    fun getExpensesInRange(start: Long, end: Long): Flow<List<Expense>> = 
        expenseDao.getExpensesInRange(start, end)

    suspend fun insertExpense(expense: Expense) = expenseDao.insertExpense(expense)
    suspend fun deleteExpense(expense: Expense) = expenseDao.deleteExpense(expense)

    suspend fun insertInvestment(investment: Investment) = investmentDao.insertInvestment(investment)
    suspend fun deleteInvestment(investment: Investment) = investmentDao.deleteInvestment(investment)

    suspend fun updateConfig(config: BudgetConfig) = budgetConfigDao.updateConfig(config)
}
