package com.example.mlogger.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(viewModel: FinanceViewModel) {
    val config by viewModel.config.collectAsState()
    
    var monthlyIncome by remember { mutableStateOf("") }
    var yearlyAmount by remember { mutableStateOf("") }

    // Update local state when config is loaded
    LaunchedEffect(config) {
        config?.let {
            monthlyIncome = it.monthlyIncome.toString()
            yearlyAmount = it.yearlyAmount.toString()
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Budget Settings", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(16.dp))

        TextField(
            value = monthlyIncome,
            onValueChange = { monthlyIncome = it },
            label = { Text("Monthly Income") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        TextField(
            value = yearlyAmount,
            onValueChange = { yearlyAmount = it },
            label = { Text("Yearly Target Spending") },
            modifier = Modifier.fillMaxWidth()
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Button(
            onClick = {
                viewModel.updateConfig(
                    monthlyIncome.toDoubleOrNull() ?: 0.0,
                    yearlyAmount.toDoubleOrNull() ?: 0.0
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Save Configuration")
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        Text("Allocation (Fixed 40/20/40)", style = MaterialTheme.typography.bodyMedium)
        Text("Needs: 40% | Wants: 20% | Investments: 40%", style = MaterialTheme.typography.labelSmall)
    }
}
