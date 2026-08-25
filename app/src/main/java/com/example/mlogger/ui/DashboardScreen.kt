package com.example.mlogger.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun DashboardScreen(viewModel: FinanceViewModel) {
    val summary by viewModel.monthlySummary.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Text("Monthly Dashboard", style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(16.dp))
        }

        if (summary == null) {
            item {
                Text("No budget configured. Please go to Settings.")
            }
        } else {
            val data = summary!!
            item {
                BudgetProgressBar("Needs", data.needsActual, data.needsTarget, Color.Blue)
                BudgetProgressBar("Wants", data.wantsActual, data.wantsTarget, Color.Magenta)
                BudgetProgressBar("Investments", data.investActual, data.investTarget, Color.Green)
                
                Spacer(modifier = Modifier.height(24.dp))
                
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Summary", style = MaterialTheme.typography.titleLarge)
                        Text("Income: ${data.totalIncome}")
                        Text("Total Spent: ${data.totalSpent}")
                        Text("Money Left: ${data.totalIncome - data.totalSpent}")
                        Text("Useless Spent: ${data.uselessSpent}", color = Color.Red)
                    }
                }
            }
        }
    }
}

@Composable
fun BudgetProgressBar(label: String, actual: Double, target: Double, color: Color) {
    val progress = if (target > 0) (actual / target).toFloat() else 0f
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label)
            Text("${actual.toInt()} / ${target.toInt()}")
        }
        LinearProgressIndicator(
            progress = { progress.coerceAtMost(1f) },
            modifier = Modifier.fillMaxWidth().height(8.dp),
            color = if (progress > 1f) Color.Red else color,
            trackColor = color.copy(alpha = 0.2f),
        )
    }
}
