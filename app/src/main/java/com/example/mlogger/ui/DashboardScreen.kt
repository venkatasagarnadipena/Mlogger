package com.example.mlogger.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.mlogger.logic.FinanceCalculator
import com.example.mlogger.ui.theme.InvestColor
import com.example.mlogger.ui.theme.NeedsColor
import com.example.mlogger.ui.theme.WantsColor
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.columnSeries

@Composable
fun DashboardScreen(viewModel: FinanceViewModel) {
    val summary by viewModel.monthlySummary.collectAsState()
    val expenses by viewModel.allExpenses.collectAsState()

    val modelProducer = remember { CartesianChartModelProducer() }
    
    LaunchedEffect(expenses) {
        if (expenses.isNotEmpty()) {
            // Group by day for simple bar chart
            val dailySums = expenses.groupBy { 
                val cal = java.util.Calendar.getInstance().apply { timeInMillis = it.date }
                cal.get(java.util.Calendar.DAY_OF_MONTH)
            }.mapValues { it.value.sumOf { e -> e.amount } }
            
            modelProducer.runTransaction {
                columnSeries {
                    series(dailySums.keys.toList(), dailySums.values.toList())
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Overview", style = MaterialTheme.typography.headlineLarge)
        }

        if (summary == null) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Welcome to Mlogger! Configure your budget in Settings to see insights.",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        } else {
            val data = summary!!
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    SummaryCard("Income", "${data.totalIncome}", Modifier.weight(1f), MaterialTheme.colorScheme.primaryContainer)
                    SummaryCard("Balance", "${data.totalIncome - data.totalSpent}", Modifier.weight(1f), MaterialTheme.colorScheme.secondaryContainer)
                }
            }

            item {
                SpendingDonutChart(data)
            }

            item {
                Text("Budget Progress", style = MaterialTheme.typography.titleMedium)
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        BudgetProgressBar("Needs", data.needsActual, data.needsTarget, NeedsColor)
                        BudgetProgressBar("Wants", data.wantsActual, data.wantsTarget, WantsColor)
                        BudgetProgressBar("Investments", data.investActual, data.investTarget, InvestColor)
                    }
                }
            }

            item {
                Text("Daily Spending Trend", style = MaterialTheme.typography.titleMedium)
                Card(modifier = Modifier.fillMaxWidth().height(200.dp)) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        CartesianChartHost(
                            chart = rememberCartesianChart(
                                rememberColumnCartesianLayer(),
                            ),
                            modelProducer = modelProducer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SummaryCard(label: String, value: String, modifier: Modifier = Modifier, containerColor: Color) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.headlineSmall)
        }
    }
}

@Composable
fun SpendingDonutChart(data: FinanceCalculator.BudgetSummary) {
    val total = data.totalSpent.coerceAtLeast(1.0)
    val needsSweep = (data.needsActual / total * 360).toFloat()
    val wantsSweep = (data.wantsActual / total * 360).toFloat()

    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
        Row(
            modifier = Modifier.padding(24.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Canvas(modifier = Modifier.size(120.dp)) {
                drawArc(
                    color = NeedsColor,
                    startAngle = -90f,
                    sweepAngle = needsSweep,
                    useCenter = false,
                    style = Stroke(width = 30f)
                )
                drawArc(
                    color = WantsColor,
                    startAngle = -90f + needsSweep,
                    sweepAngle = wantsSweep,
                    useCenter = false,
                    style = Stroke(width = 30f)
                )
            }
            
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LegendItem("Needs", NeedsColor, "${(data.needsActual / total * 100).toInt()}%")
                LegendItem("Wants", WantsColor, "${(data.wantsActual / total * 100).toInt()}%")
            }
        }
    }
}

@Composable
fun LegendItem(label: String, color: Color, percentage: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(modifier = Modifier.size(12.dp), color = color, shape = RoundedCornerShape(2.dp)) {}
        Spacer(modifier = Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(60.dp))
        Text(percentage, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun BudgetProgressBar(label: String, actual: Double, target: Double, color: Color) {
    val progress = if (target > 0) (actual / target).toFloat() else 0f
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text("${actual.toInt()} / ${target.toInt()}", style = MaterialTheme.typography.labelMedium)
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { progress.coerceAtMost(1f) },
            modifier = Modifier.fillMaxWidth().height(10.dp),
            color = if (progress > 1f) Color.Red else color,
            trackColor = color.copy(alpha = 0.15f),
            strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
        )
    }
}
