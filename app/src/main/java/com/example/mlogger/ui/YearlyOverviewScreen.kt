package com.example.mlogger.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun YearlyOverviewScreen(viewModel: FinanceViewModel) {
    val summary by viewModel.yearlySummary.collectAsState()

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Yearly Overview", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(16.dp))

        if (summary == null) {
            Text("No data available. Please set yearly amount in Settings.")
        } else {
            val data = summary!!
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Yearly Performance", style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Planned Spending: ${data.plannedYearly}")
                    Text("Actual Spending: ${data.actualYearly}")
                    Text("Remaining: ${data.difference}")
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Efficiency Score")
                    LinearProgressIndicator(
                        progress = { (data.efficiencyScore / 100).toFloat().coerceAtMost(1f) },
                        modifier = Modifier.fillMaxWidth().height(12.dp)
                    )
                    Text("${data.efficiencyScore.toInt()}% of budget used", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
