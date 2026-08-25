package com.example.mlogger.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.mlogger.data.*
import com.example.mlogger.logic.FinanceCalculator
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar

class FinanceViewModel(private val repository: FinanceRepository) : ViewModel() {

    val config = repository.config.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val allExpenses = repository.allExpenses.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allInvestments = repository.allInvestments.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Derived states
    val monthlySummary = combine(config, allExpenses, allInvestments) { cfg, expenses, invests ->
        if (cfg == null) null
        else {
            // Filter expenses for current month
            val now = Calendar.getInstance()
            val startOfMonth = now.apply {
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            
            val monthExpenses = expenses.filter { it.date >= startOfMonth }
            FinanceCalculator.calculateMonthlySummary(cfg, monthExpenses, invests)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val yearlySummary = combine(config, allExpenses) { cfg, expenses ->
        if (cfg == null) null
        else FinanceCalculator.calculateYearlySummary(cfg, expenses)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun addExpense(amount: Double, category: String, description: String, isUseless: Boolean) {
        viewModelScope.launch {
            repository.insertExpense(Expense(date = System.currentTimeMillis(), amount = amount, category = category, description = description, isUseless = isUseless))
        }
    }

    fun updateConfig(monthlyIncome: Double, yearlyAmount: Double) {
        viewModelScope.launch {
            repository.updateConfig(BudgetConfig(monthlyIncome = monthlyIncome, yearlyAmount = yearlyAmount))
        }
    }

    fun addInvestment(name: String, type: String, amount: Double, status: String, termType: String, maturity: String?, interest: Double?) {
        viewModelScope.launch {
            repository.insertInvestment(
                Investment(
                    name = name,
                    type = type,
                    amount = amount,
                    status = status,
                    maturityDate = maturity,
                    interestRate = interest,
                    termType = termType
                )
            )
        }
    }
}

class FinanceViewModelFactory(private val repository: FinanceRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(FinanceViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return FinanceViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
