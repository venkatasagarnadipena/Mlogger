package com.example.mlogger

import android.app.Application
import com.example.mlogger.data.AppDatabase
import com.example.mlogger.data.FinanceRepository

class MloggerApplication : Application() {
    val database by lazy { AppDatabase.getDatabase(this) }
    val repository by lazy { 
        FinanceRepository(
            database.expenseDao(),
            database.investmentDao(),
            database.budgetConfigDao()
        ) 
    }
}
