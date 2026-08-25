package com.example.mlogger.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.mlogger.data.Investment
import com.example.mlogger.ui.theme.InvestColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvestmentScreen(viewModel: FinanceViewModel) {
    val investments by viewModel.allInvestments.collectAsState()
    var showDialog by remember { mutableStateOf(false) }

    val totalInvested = investments.filter { it.status == "Done" }.sumOf { it.amount }
    val pendingInvested = investments.filter { it.status != "Done" }.sumOf { it.amount }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Investments") }) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showDialog = true },
                shape = CircleShape,
                containerColor = InvestColor
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Investment", tint = Color.White)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                InvestmentSummaryHeader(totalInvested, pendingInvested)
            }
            
            item {
                Text("Your Portfolio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }

            items(investments) { investment ->
                ModernInvestmentItem(investment)
            }
            
            item { Spacer(modifier = Modifier.height(80.dp)) }
        }
    }

    if (showDialog) {
        AddInvestmentDialog(
            onDismiss = { showDialog = false },
            onConfirm = { name, type, amount, status, term, maturity, interest ->
                viewModel.addInvestment(name, type, amount, status, term, maturity, interest)
                showDialog = false
            }
        )
    }
}

@Composable
fun InvestmentSummaryHeader(total: Double, pending: Double) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text("Total Invested", style = MaterialTheme.typography.labelMedium)
            Text("₹$total", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Pending: ₹$pending", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun ModernInvestmentItem(investment: Investment) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val statusColor = when(investment.status.lowercase()) {
                "done" -> InvestColor
                "in progress" -> Color(0xFFFFA000)
                else -> Color.Gray
            }
            
            Surface(
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = statusColor.copy(alpha = 0.1f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (investment.status == "Done") Icons.Default.CheckCircle else Icons.Default.Refresh,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(investment.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("${investment.type} • ${investment.termType}", style = MaterialTheme.typography.bodySmall)
                if (investment.interestRate != null) {
                    Text("Interest: ${investment.interestRate}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text("₹${investment.amount}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(investment.status, style = MaterialTheme.typography.labelSmall, color = statusColor)
            }
            
            Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = Color.LightGray)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddInvestmentDialog(onDismiss: () -> Unit, onConfirm: (String, String, Double, String, String, String?, Double?) -> Unit) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("PPF") }
    var amount by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Done") }
    var termType by remember { mutableStateOf("Long Term") }
    var maturityDate by remember { mutableStateOf("") }
    var interestRate by remember { mutableStateOf("") }

    val types = listOf("PPF", "NPS", "FD", "Stocks", "Gold ETF", "Bonds", "KVP", "POMIS")
    val terms = listOf("Short Term", "Mid Term", "Long Term")
    val statuses = listOf("Pending", "In Progress", "Done")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Investment Instrument") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name (e.g. SBI PPF)") })
                
                Text("Instrument Type", style = MaterialTheme.typography.labelSmall)
                SecondaryScrollableTabRow(selectedTabIndex = types.indexOf(type), edgePadding = 0.dp, divider = {}) {
                    types.forEach { t ->
                        Tab(selected = type == t, onClick = { type = t }, text = { Text(t) })
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = interestRate, onValueChange = { interestRate = it }, label = { Text("Rate %") }, modifier = Modifier.weight(0.6f))
                }
                
                OutlinedTextField(value = maturityDate, onValueChange = { maturityDate = it }, label = { Text("Maturity (e.g. 2035)") }, modifier = Modifier.fillMaxWidth())

                Text("Status", style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    statuses.forEach { s ->
                        FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s) })
                    }
                }

                Text("Term", style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    terms.forEach { t ->
                        FilterChip(selected = termType == t, onClick = { termType = t }, label = { Text(t) })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { 
                onConfirm(
                    name, 
                    type, 
                    amount.toDoubleOrNull() ?: 0.0, 
                    status, 
                    termType, 
                    maturityDate.ifEmpty { null }, 
                    interestRate.toDoubleOrNull()
                ) 
            }) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
