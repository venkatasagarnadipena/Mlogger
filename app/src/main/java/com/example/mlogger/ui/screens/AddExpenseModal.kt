package com.example.mlogger.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mlogger.data.AppDataRepository
import com.example.mlogger.data.ExpenseCategory
import com.example.mlogger.data.ExpenseItem
import com.example.mlogger.data.ExtractedTransaction
import com.example.mlogger.ui.components.CategoryDot
import com.example.mlogger.ui.components.DatePickerInputField
import com.example.mlogger.ui.components.PremiumDropdownField
import com.example.mlogger.ui.components.PremiumDropdownMenuItem
import com.example.mlogger.ui.components.PrimaryActionButton
import com.example.mlogger.ui.components.SecondaryActionButton
import com.example.mlogger.ui.components.StyledInputField
import com.example.mlogger.ui.components.TimePickerInputField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.example.mlogger.ui.theme.AccentCyan
import com.example.mlogger.ui.theme.AccentOrange
import com.example.mlogger.ui.theme.AccentPink
import com.example.mlogger.ui.theme.AccentPurple
import com.example.mlogger.ui.theme.CardBackground
import com.example.mlogger.ui.theme.CardBackgroundHighlight
import com.example.mlogger.ui.theme.CardBorder
import com.example.mlogger.ui.theme.DividerColor
import com.example.mlogger.ui.theme.InputBorder
import com.example.mlogger.ui.theme.InputBorderFocused
import com.example.mlogger.ui.theme.InputBackground
import com.example.mlogger.ui.theme.TextMuted
import com.example.mlogger.ui.theme.TextSecondary
import com.example.mlogger.ui.theme.TextWhite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddExpenseModal(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    expenseToEdit: ExpenseItem? = null,
    extractedTransactionToEdit: ExtractedTransaction? = null,
    onSaveExtracted: ((ExtractedTransaction) -> Unit)? = null,
    onDeleteExtracted: ((String) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val todayStr = remember {
        SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date())
    }
    val nowTimeStr = remember {
        SimpleDateFormat("h:mm a", Locale.US).format(Date())
    }

    val isEditing = expenseToEdit != null || extractedTransactionToEdit != null

    val editKey = expenseToEdit?.id ?: extractedTransactionToEdit?.id ?: "new_expense"

    var amountText by remember(editKey) {
        mutableStateOf(
            when {
                expenseToEdit != null -> String.format(Locale.US, "%.2f", expenseToEdit.amount)
                extractedTransactionToEdit != null -> String.format(Locale.US, "%.2f", extractedTransactionToEdit.amount)
                else -> ""
            }
        )
    }
    val initialCategory = (expenseToEdit?.category ?: extractedTransactionToEdit?.category ?: ExpenseCategory.ESSENTIALS).let {
        if (it == ExpenseCategory.INVESTMENTS) ExpenseCategory.ESSENTIALS else it
    }
    var selectedCategory by remember(editKey) {
        mutableStateOf(initialCategory)
    }
    var selectedSubcategory by remember(editKey) {
        mutableStateOf(expenseToEdit?.subcategory ?: extractedTransactionToEdit?.subcategory ?: "Groceries")
    }
    var selectedDate by remember(editKey) {
        mutableStateOf(expenseToEdit?.date ?: extractedTransactionToEdit?.date ?: todayStr)
    }
    var selectedTime by remember(editKey) {
        mutableStateOf(
            when {
                expenseToEdit != null -> expenseToEdit.timestamp
                extractedTransactionToEdit != null -> extractedTransactionToEdit.timestamp.ifBlank { nowTimeStr }
                else -> nowTimeStr
            }
        )
    }
    var selectedPaymentMethod by remember(editKey) {
        mutableStateOf(
            expenseToEdit?.paymentMethod?.ifBlank { "Debit card" }
                ?: extractedTransactionToEdit?.paymentMethod?.ifBlank { "Debit card" }
                ?: "Debit card"
        )
    }
    var noteText by remember(editKey) {
        mutableStateOf(expenseToEdit?.note ?: extractedTransactionToEdit?.note ?: "")
    }

    var categoryDropdownExpanded by remember { mutableStateOf(false) }
    var subcategoryDropdownExpanded by remember { mutableStateOf(false) }
    var paymentDropdownExpanded by remember { mutableStateOf(false) }

    val availableExpenseCategories = listOf(
        ExpenseCategory.ESSENTIALS,
        ExpenseCategory.DESIRES,
        ExpenseCategory.MISCELLANEOUS
    )

    val subcategoriesForCategory = when (selectedCategory) {
        ExpenseCategory.ESSENTIALS -> listOf("Groceries", "Rent", "Utilities", "Transportation", "Healthcare", "Others")
        ExpenseCategory.DESIRES -> listOf("Dining Out", "Entertainment", "Hobbies", "Shopping", "Travel", "Others")
        ExpenseCategory.MISCELLANEOUS -> listOf("Gifts & Donations", "Personal Care", "Maintenance", "Fees & Charges", "General", "Other", "Others")
        ExpenseCategory.INVESTMENTS -> listOf("Stocks", "Bonds", "Crypto", "Funds", "Gold", "Savings Account", "Other")
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = CardBackground,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(DividerColor)
            )
        },
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            // Header with delete button if editing
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (isEditing) "Edit Transaction" else "Add Expense",
                        color = TextWhite,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (isEditing) "Update transaction details" else "Enter expense details",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }

                if (isEditing) {
                    IconButton(
                        onClick = {
                            if (expenseToEdit != null) {
                                AppDataRepository.deleteExpense(expenseToEdit.id)
                            } else if (extractedTransactionToEdit != null) {
                                onDeleteExtracted?.invoke(extractedTransactionToEdit.id)
                            }
                            onDismissRequest()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete Transaction",
                            tint = AccentPink,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Large Expense Amount Input
            Column {
                Text(
                    text = "Expense amount • ${AppDataRepository.currencyCode}",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input ->
                        if (input.isEmpty() || input.all { it.isDigit() || it == '.' || it == ',' }) {
                            amountText = input
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    placeholder = {
                        Text(
                            text = "0.00",
                            color = TextMuted,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    prefix = {
                        Text(
                            text = "${AppDataRepository.currencySymbol} ",
                            color = TextSecondary,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Light
                        )
                    },
                    textStyle = TextStyle(
                        color = TextWhite,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = InputBackground,
                        unfocusedContainerColor = InputBackground,
                        focusedBorderColor = InputBorderFocused,
                        unfocusedBorderColor = InputBorder
                    )
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Category & Subcategory Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Category Picker
                // Category Picker
                PremiumDropdownField(
                    label = "Category",
                    valueText = selectedCategory.displayName,
                    expanded = categoryDropdownExpanded,
                    onExpandedChange = { categoryDropdownExpanded = it },
                    leadingContent = {
                        CategoryDot(
                            color = selectedCategory.color,
                            size = 8.dp
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    availableExpenseCategories.forEach { cat ->
                        val isSelected = cat == selectedCategory
                        PremiumDropdownMenuItem(
                            text = cat.displayName,
                            selected = isSelected,
                            leadingContent = {
                                CategoryDot(
                                    color = cat.color,
                                    size = 8.dp
                                )
                            },
                            onClick = {
                                selectedCategory = cat
                                selectedSubcategory = when (cat) {
                                    ExpenseCategory.ESSENTIALS -> "Groceries"
                                    ExpenseCategory.DESIRES -> "Dining Out"
                                    ExpenseCategory.MISCELLANEOUS -> "General"
                                    ExpenseCategory.INVESTMENTS -> "Stocks"
                                }
                                categoryDropdownExpanded = false
                            }
                        )
                    }
                }

                // Subcategory Picker
                PremiumDropdownField(
                    label = "Subcategory",
                    valueText = selectedSubcategory,
                    expanded = subcategoryDropdownExpanded,
                    onExpandedChange = { subcategoryDropdownExpanded = it },
                    modifier = Modifier.weight(1f)
                ) {
                    subcategoriesForCategory.forEach { sub ->
                        val isSelected = sub == selectedSubcategory
                        PremiumDropdownMenuItem(
                            text = sub,
                            selected = isSelected,
                            onClick = {
                                selectedSubcategory = sub
                                subcategoryDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Date & Time Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DatePickerInputField(
                    selectedDate = selectedDate,
                    onDateSelected = { selectedDate = it },
                    label = "Date",
                    placeholder = todayStr,
                    modifier = Modifier.weight(1f)
                )

                TimePickerInputField(
                    selectedTime = selectedTime,
                    onTimeSelected = { selectedTime = it },
                    label = "Time",
                    placeholder = nowTimeStr,
                    modifier = Modifier.weight(0.9f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Payment Method
            val paymentMethods = listOf("UPI / QR", "Debit card", "Credit card", "Cash", "Bank Transfer")
            PremiumDropdownField(
                label = "Payment method",
                valueText = selectedPaymentMethod,
                expanded = paymentDropdownExpanded,
                onExpandedChange = { paymentDropdownExpanded = it },
                modifier = Modifier.fillMaxWidth()
            ) {
                paymentMethods.forEach { method ->
                    val isSelected = method == selectedPaymentMethod
                    PremiumDropdownMenuItem(
                        text = method,
                        selected = isSelected,
                        onClick = {
                            selectedPaymentMethod = method
                            paymentDropdownExpanded = false
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Note Field
            StyledInputField(
                value = noteText,
                onValueChange = { noteText = it },
                label = "Note • Optional",
                placeholder = "e.g. Groceries for dinner"
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Action Buttons (Cancel & Save / Update expense)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SecondaryActionButton(
                    text = "Cancel",
                    onClick = onDismissRequest,
                    modifier = Modifier.weight(1f)
                )

                PrimaryActionButton(
                    text = if (isEditing) "Save changes" else "Save expense",
                    onClick = {
                        val cleanAmount = amountText
                            .replace(AppDataRepository.currencySymbol, "")
                            .replace("$", "")
                            .replace("₹", "")
                            .replace(",", "")
                            .trim()
                        val parsed = cleanAmount.toDoubleOrNull()
                        if (parsed != null && parsed > 0.0) {
                            if (extractedTransactionToEdit != null) {
                                val updated = extractedTransactionToEdit.copy(
                                    amount = parsed,
                                    category = selectedCategory,
                                    subcategory = selectedSubcategory,
                                    date = selectedDate.ifBlank { todayStr },
                                    merchant = "",
                                    note = noteText.trim(),
                                    paymentMethod = selectedPaymentMethod,
                                    isVerified = true,
                                    isDuplicate = false,
                                    timestamp = selectedTime.ifBlank { nowTimeStr }
                                )
                                onSaveExtracted?.invoke(updated)
                            } else if (expenseToEdit != null) {
                                AppDataRepository.updateExpense(
                                    id = expenseToEdit.id,
                                    category = selectedCategory,
                                    subcategory = selectedSubcategory,
                                    amount = parsed,
                                    date = selectedDate.ifBlank { todayStr },
                                    merchant = "",
                                    note = noteText.trim(),
                                    paymentMethod = selectedPaymentMethod,
                                    timestamp = selectedTime
                                )
                            } else {
                                AppDataRepository.addExpense(
                                    category = selectedCategory,
                                    subcategory = selectedSubcategory,
                                    amount = parsed,
                                    date = selectedDate.ifBlank { todayStr },
                                    merchant = "",
                                    note = noteText.trim(),
                                    paymentMethod = selectedPaymentMethod,
                                    timestamp = selectedTime.ifBlank { nowTimeStr }
                                )
                            }
                            onDismissRequest()
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Footer note
            Text(
                text = "Counts towards spending and analytics immediately upon saving.",
                color = TextMuted,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                modifier = Modifier.padding(bottom = 16.dp)
            )
        }
    }
}
