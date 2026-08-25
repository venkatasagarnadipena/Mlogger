package com.example.mlogger.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.Date

@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: Long, // Epoch millis
    val amount: Double,
    val category: String,
    val description: String,
    val isUseless: Boolean = false
)

@Entity(tableName = "investments")
data class Investment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String, // e.g., PPF, NPS, FD, Stocks
    val amount: Double,
    val status: String, // Pending, Done, In Progress
    val maturityDate: String? = null,
    val interestRate: Double? = null,
    val termType: String // Short, Mid, Long term
)

@Entity(tableName = "budget_config")
data class BudgetConfig(
    @PrimaryKey val id: Int = 0, // Only one config row
    val monthlyIncome: Double,
    val yearlyAmount: Double,
    val needsPct: Float = 0.4f,
    val wantsPct: Float = 0.2f,
    val investPct: Float = 0.4f
)
