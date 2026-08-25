package com.example.mlogger.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.mlogger.data.Investment

@Composable
fun InvestmentScreen(viewModel: FinanceViewModel) {
    val investments by viewModel.allInvestments.collectAsState()
    var showDialog by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add Investment")
            }
        }
    ) { padding ->
        LazyColumn(modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp)) {
            item {
                Text("Investments", style = MaterialTheme.typography.headlineMedium)
                Spacer(modifier = Modifier.height(16.dp))
            }
            items(investments) { investment ->
                InvestmentItem(investment)
            }
        }
    }

    if (showDialog) {
        AddInvestmentDialog(
            onDismiss = { showDialog = false },
            onConfirm = { name, type, amount, status, term ->
                viewModel.addInvestment(name, type, amount, status, term)
                showDialog = false
            }
        )
    }
}

@Composable
fun InvestmentItem(investment: Investment) {
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(investment.name, style = MaterialTheme.typography.titleMedium)
                Text("${investment.amount}", style = MaterialTheme.typography.titleMedium)
            }
            Text("Type: ${investment.type} | Term: ${investment.termType}")
            Text("Status: ${investment.status}", color = if (investment.status == "Done") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary)
        }
    }
}

@Composable
fun AddInvestmentDialog(onDismiss: () -> Unit, onConfirm: (String, String, Double, String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Pending") }
    var termType by remember { mutableStateOf("Long Term") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Investment") },
        text = {
            Column {
                TextField(value = name, onValueChange = { name = it }, label = { Text("Name") })
                TextField(value = type, onValueChange = { type = it }, label = { Text("Type (PPF, NPS...)") })
                TextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount") })
                TextField(value = status, onValueChange = { status = it }, label = { Text("Status (Done/Pending)") })
                TextField(value = termType, onValueChange = { termType = it }, label = { Text("Term (Short/Mid/Long)") })
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name, type, amount.toDoubleOrNull() ?: 0.0, status, termType) }) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
