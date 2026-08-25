package com.example.mlogger.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.mlogger.ui.theme.NeedsColor
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.columnSeries

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YearlyOverviewScreen(viewModel: FinanceViewModel) {
    val summary by viewModel.yearlySummary.collectAsState()
    val expenses by viewModel.allExpenses.collectAsState()

    val modelProducer = remember { CartesianChartModelProducer() }

    LaunchedEffect(expenses) {
        if (expenses.isNotEmpty()) {
            val monthlySums = expenses.groupBy {
                val cal = java.util.Calendar.getInstance().apply { timeInMillis = it.date }
                cal.get(java.util.Calendar.MONTH) + 1 // 1-12
            }.mapValues { it.value.sumOf { e -> e.amount } }

            modelProducer.runTransaction {
                columnSeries {
                    series(monthlySums.keys.toList(), monthlySums.values.toList())
                }
            }
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Yearly Performance") }) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            if (summary == null) {
                item {
                    Text("No data available. Please set yearly amount in Settings.")
                }
            } else {
                val data = summary!!
                item {
                    YearlySummaryCard(data.plannedYearly, data.actualYearly, data.efficiencyScore)
                }

                item {
                    Text("Monthly Spending Trend", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Card(
                        modifier = Modifier.fillMaxWidth().height(250.dp).padding(top = 8.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Box(modifier = Modifier.padding(16.dp)) {
                            CartesianChartHost(
                                chart = rememberCartesianChart(rememberColumnCartesianLayer()),
                                modelProducer = modelProducer,
                            )
                        }
                    }
                }
                
                item {
                    EfficiencySection(data.efficiencyScore)
                }
            }
        }
    }
}

@Composable
fun YearlySummaryCard(planned: Double, actual: Double, score: Double) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Planned Yearly", style = MaterialTheme.typography.labelMedium)
                    Text("₹$planned", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Actual Spent", style = MaterialTheme.typography.labelMedium)
                    Text("₹$actual", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            Divider(color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.1f))
            Spacer(modifier = Modifier.height(16.dp))
            
            val remaining = (planned - actual).coerceAtLeast(0.0)
            Text("Remaining Budget", style = MaterialTheme.typography.labelMedium)
            Text("₹$remaining", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = NeedsColor)
        }
    }
}

@Composable
fun EfficiencySection(score: Double) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Efficiency Score", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (score / 100).toFloat().coerceAtMost(1f) },
                modifier = Modifier.fillMaxWidth().height(12.dp),
                strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (score > 100) "Over Budget!" else "${score.toInt()}% of budget utilized",
                style = MaterialTheme.typography.labelMedium,
                color = if (score > 100) Color.Red else Color.Unspecified
            )
        }
    }
}
