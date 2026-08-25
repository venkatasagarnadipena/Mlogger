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
import com.example.mlogger.data.Expense
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun DailyLogScreen(viewModel: FinanceViewModel) {
    val expenses by viewModel.allExpenses.collectAsState()
    var showDialog by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add Expense")
            }
        }
    ) { padding ->
        LazyColumn(modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp)) {
            item {
                Text("Daily Log", style = MaterialTheme.typography.headlineMedium)
                Spacer(modifier = Modifier.height(16.dp))
            }
            items(expenses) { expense ->
                ExpenseItem(expense)
            }
        }
    }

    if (showDialog) {
        AddExpenseDialog(
            onDismiss = { showDialog = false },
            onConfirm = { amount, cat, desc, useless ->
                viewModel.addExpense(amount, cat, desc, useless)
                showDialog = false
            }
        )
    }
}

@Composable
fun ExpenseItem(expense: Expense) {
    val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(expense.category, style = MaterialTheme.typography.titleMedium)
                Text("${expense.amount}", style = MaterialTheme.typography.titleMedium)
            }
            Text(expense.description, style = MaterialTheme.typography.bodyMedium)
            Text(sdf.format(Date(expense.date)), style = MaterialTheme.typography.bodySmall)
            if (expense.isUseless) {
                Text("Useless", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
fun AddExpenseDialog(onDismiss: () -> Unit, onConfirm: (Double, String, String, Boolean) -> Unit) {
    var amount by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var isUseless by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Expense") },
        text = {
            Column {
                TextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount") })
                TextField(value = category, onValueChange = { category = it }, label = { Text("Category") })
                TextField(value = description, onValueChange = { description = it }, label = { Text("Description") })
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = isUseless, onCheckedChange = { isUseless = it })
                    Text("Useless?")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(amount.toDoubleOrNull() ?: 0.0, category, description, isUseless) }) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
