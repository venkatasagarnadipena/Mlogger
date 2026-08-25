package com.example.mlogger.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.mlogger.ui.theme.InvestColor
import com.example.mlogger.ui.theme.NeedsColor
import com.example.mlogger.ui.theme.WantsColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: FinanceViewModel) {
    val config by viewModel.config.collectAsState()
    
    var monthlyIncome by remember { mutableStateOf("") }
    var yearlyAmount by remember { mutableStateOf("") }

    LaunchedEffect(config) {
        config?.let {
            monthlyIncome = it.monthlyIncome.toString()
            yearlyAmount = it.yearlyAmount.toString()
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Settings") }) }
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Text("Budget Configuration", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = monthlyIncome,
                    onValueChange = { monthlyIncome = it },
                    label = { Text("Monthly Income (₹)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                
                OutlinedTextField(
                    value = yearlyAmount,
                    onValueChange = { yearlyAmount = it },
                    label = { Text("Yearly Target Spending (₹)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }
            
            Button(
                onClick = {
                    viewModel.updateConfig(
                        monthlyIncome.toDoubleOrNull() ?: 0.0,
                        yearlyAmount.toDoubleOrNull() ?: 0.0
                    )
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Save Configuration")
            }
            
            Divider()
            
            Text("Allocation Strategy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AllocationItem("Needs", "40%", NeedsColor)
                    AllocationItem("Wants", "20%", WantsColor)
                    AllocationItem("Investments", "40%", InvestColor)
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("These percentages are currently fixed based on your original strategy.", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    }
                }
            }
        }
    }
}

@Composable
fun AllocationItem(label: String, pct: String, color: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(modifier = Modifier.size(12.dp), color = color, shape = CircleShape) {}
            Spacer(modifier = Modifier.width(12.dp))
            Text(label, style = MaterialTheme.typography.bodyLarge)
        }
        Text(pct, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
    }
}
