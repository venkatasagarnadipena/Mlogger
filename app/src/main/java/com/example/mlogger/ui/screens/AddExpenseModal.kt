package com.example.mlogger.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import com.example.mlogger.data.BillingCycle
import com.example.mlogger.data.CurrencyFormatter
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
import com.example.mlogger.ui.theme.AccentPink
import com.example.mlogger.ui.theme.AccentPurple
import com.example.mlogger.ui.theme.CardBackground
import com.example.mlogger.ui.theme.CardBackgroundHighlight
import com.example.mlogger.ui.theme.CardBorder
import com.example.mlogger.ui.theme.DeleteRed
import com.example.mlogger.ui.theme.DividerColor
import com.example.mlogger.ui.theme.InputBorder
import com.example.mlogger.ui.theme.InputBorderFocused
import com.example.mlogger.ui.theme.InputBackground
import com.example.mlogger.ui.theme.PopupCardSelectedBackground
import com.example.mlogger.ui.theme.PopupCardSelectedBorder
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
    var selectedBillingCycle by remember(editKey) {
        mutableStateOf(
            expenseToEdit?.billingCycle
                ?: extractedTransactionToEdit?.billingCycle
                ?: BillingCycle.ONE_TIME
        )
    }
    var customDaysText by remember(editKey) {
        val existingDays = expenseToEdit?.coverageDays ?: extractedTransactionToEdit?.coverageDays ?: 1
        mutableStateOf(if (existingDays > 1) existingDays.toString() else "30")
    }
    var customValidUntil by remember(editKey) {
        val initialValidUntil = expenseToEdit?.validUntil?.takeIf { it.isNotBlank() }
            ?: extractedTransactionToEdit?.validUntil?.takeIf { it.isNotBlank() }
            ?: AppDataRepository.computeCoverageEndAndDays(
                selectedDate,
                BillingCycle.CUSTOM,
                customDays = 30
            ).second
        mutableStateOf(initialValidUntil)
    }

    val parsedCustomDays = (customDaysText.trim().toIntOrNull() ?: 1).coerceAtLeast(1)
    val (effectiveCoverageDays, effectiveValidUntil) = remember(
        selectedDate,
        selectedBillingCycle,
        parsedCustomDays,
        customValidUntil
    ) {
        if (selectedBillingCycle == BillingCycle.ONE_TIME) {
            1 to ""
        } else {
            AppDataRepository.computeCoverageEndAndDays(
                startDateStr = selectedDate,
                billingCycle = selectedBillingCycle,
                customDays = parsedCustomDays,
                customValidUntil = customValidUntil
            )
        }
    }

    var categoryDropdownExpanded by remember { mutableStateOf(false) }
    var subcategoryDropdownExpanded by remember { mutableStateOf(false) }
    var paymentDropdownExpanded by remember { mutableStateOf(false) }
    var isCustomSubcategoryMode by remember(editKey) { mutableStateOf(false) }
    var customSubcategoryText by remember(editKey) { mutableStateOf("") }
    var subcategoryError by remember(editKey) { mutableStateOf<String?>(null) }

    val availableExpenseCategories = listOf(
        ExpenseCategory.ESSENTIALS,
        ExpenseCategory.DESIRES,
        ExpenseCategory.MISCELLANEOUS
    )

    val subcategoriesForCategory = AppDataRepository.getSubcategoriesForCategory(selectedCategory)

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
                            tint = DeleteRed,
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
                                val nextList = AppDataRepository.getSubcategoriesForCategory(cat)
                                selectedSubcategory = nextList.firstOrNull() ?: when (cat) {
                                    ExpenseCategory.ESSENTIALS -> "Groceries"
                                    ExpenseCategory.DESIRES -> "Dining Out"
                                    ExpenseCategory.MISCELLANEOUS -> "General"
                                    ExpenseCategory.INVESTMENTS -> "Stocks"
                                }
                                isCustomSubcategoryMode = false
                                customSubcategoryText = ""
                                subcategoryError = null
                                categoryDropdownExpanded = false
                            }
                        )
                    }
                }

                // Subcategory Picker
                PremiumDropdownField(
                    label = "Subcategory",
                    valueText = if (isCustomSubcategoryMode) {
                        customSubcategoryText.ifBlank { "Custom..." }
                    } else {
                        selectedSubcategory
                    },
                    expanded = subcategoryDropdownExpanded,
                    onExpandedChange = { subcategoryDropdownExpanded = it },
                    modifier = Modifier.weight(1f)
                ) {
                    subcategoriesForCategory.forEach { sub ->
                        val isSelected = !isCustomSubcategoryMode && sub.equals(selectedSubcategory, ignoreCase = true)
                        PremiumDropdownMenuItem(
                            text = sub,
                            selected = isSelected,
                            onClick = {
                                selectedSubcategory = sub
                                isCustomSubcategoryMode = false
                                subcategoryError = null
                                subcategoryDropdownExpanded = false
                            }
                        )
                    }
                    HorizontalDivider(
                        color = DividerColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    PremiumDropdownMenuItem(
                        text = "Custom subcategory",
                        selected = isCustomSubcategoryMode,
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = AccentCyan,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        onClick = {
                            isCustomSubcategoryMode = true
                            val isExistingCustom = selectedSubcategory.isNotBlank() &&
                                AppDataRepository.defaultSubcategories[selectedCategory]
                                    .orEmpty()
                                    .none { it.equals(selectedSubcategory, ignoreCase = true) } &&
                                !selectedSubcategory.equals("Others", ignoreCase = true) &&
                                !selectedSubcategory.equals("Other", ignoreCase = true)
                            if (customSubcategoryText.isBlank() && isExistingCustom) {
                                customSubcategoryText = selectedSubcategory
                            }
                            subcategoryError = null
                            subcategoryDropdownExpanded = false
                        }
                    )
                }
            }

            AnimatedVisibility(visible = isCustomSubcategoryMode) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    StyledInputField(
                        value = customSubcategoryText,
                        onValueChange = { input ->
                            customSubcategoryText = input.take(40)
                            subcategoryError = null
                        },
                        label = "Custom subcategory name",
                        placeholder = "e.g. Coffee, Gym, Pet Care"
                    )
                    if (subcategoryError != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = subcategoryError!!,
                            color = DeleteRed,
                            fontSize = 11.sp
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
                    onDateSelected = { newDate ->
                        selectedDate = newDate
                        if (selectedBillingCycle == BillingCycle.CUSTOM) {
                            customValidUntil = AppDataRepository.computeCoverageEndAndDays(
                                startDateStr = newDate,
                                billingCycle = BillingCycle.CUSTOM,
                                customDays = parsedCustomDays
                            ).second
                        }
                    },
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

            // Expense Duration / Amortization Selector
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Expense duration",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BillingCycle.entries.forEach { cycle ->
                        val isSelected = selectedBillingCycle == cycle
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) PopupCardSelectedBackground else InputBackground
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) PopupCardSelectedBorder else CardBorder,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    selectedBillingCycle = cycle
                                    if (cycle == BillingCycle.CUSTOM) {
                                        val days = (customDaysText.trim().toIntOrNull() ?: 30).coerceAtLeast(2)
                                        customDaysText = days.toString()
                                        customValidUntil = AppDataRepository.computeCoverageEndAndDays(
                                            startDateStr = selectedDate,
                                            billingCycle = BillingCycle.CUSTOM,
                                            customDays = days
                                        ).second
                                    }
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cycle.displayName,
                                color = if (isSelected) TextWhite else TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (selectedBillingCycle == BillingCycle.CUSTOM) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StyledInputField(
                            value = customDaysText,
                            onValueChange = { input ->
                                if (input.isEmpty() || input.all { it.isDigit() }) {
                                    customDaysText = input.take(4)
                                    val days = input.toIntOrNull()
                                    if (days != null && days >= 1) {
                                        customValidUntil = AppDataRepository.computeCoverageEndAndDays(
                                            startDateStr = selectedDate,
                                            billingCycle = BillingCycle.CUSTOM,
                                            customDays = days
                                        ).second
                                    }
                                }
                            },
                            label = "Duration (days)",
                            placeholder = "30",
                            trailingText = "days",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(0.85f)
                        )

                        DatePickerInputField(
                            selectedDate = customValidUntil,
                            onDateSelected = { pickedEnd ->
                                customValidUntil = pickedEnd
                                val (days, formattedEnd) = AppDataRepository.computeCoverageEndAndDays(
                                    startDateStr = selectedDate,
                                    billingCycle = BillingCycle.CUSTOM,
                                    customDays = 1,
                                    customValidUntil = pickedEnd
                                )
                                customDaysText = days.toString()
                                if (formattedEnd.isNotBlank()) customValidUntil = formattedEnd
                            },
                            label = "Valid until",
                            placeholder = selectedDate,
                            modifier = Modifier.weight(1.15f)
                        )
                    }
                }

                if (selectedBillingCycle != BillingCycle.ONE_TIME) {
                    Spacer(modifier = Modifier.height(10.dp))
                    val parsedAmountPreview = amountText
                        .replace(AppDataRepository.currencySymbol, "")
                        .replace("$", "")
                        .replace("₹", "")
                        .replace(",", "")
                        .trim()
                        .toDoubleOrNull() ?: 0.0
                    val dailySharePreview = if (effectiveCoverageDays > 0) {
                        parsedAmountPreview / effectiveCoverageDays.toDouble()
                    } else 0.0

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CardBackgroundHighlight)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${CurrencyFormatter.formatAmount(dailySharePreview, AppDataRepository.currencySymbol, currencyCode = AppDataRepository.currencyCode)} / day",
                                color = AccentCyan,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$effectiveCoverageDays days coverage",
                                color = TextWhite,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Valid ${selectedDate.ifBlank { todayStr }} → $effectiveValidUntil • Deducted smoothly per day & month",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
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
                        val resolvedSubcategory = if (isCustomSubcategoryMode) {
                            customSubcategoryText.trim()
                        } else {
                            selectedSubcategory.trim()
                        }
                        if (isCustomSubcategoryMode && resolvedSubcategory.isEmpty()) {
                            subcategoryError = "Please enter a subcategory name"
                            return@PrimaryActionButton
                        }
                        if (parsed != null && parsed > 0.0 && resolvedSubcategory.isNotEmpty()) {
                            val isLegacyOthers = !isCustomSubcategoryMode && (
                                resolvedSubcategory.equals("Others", ignoreCase = true) ||
                                    resolvedSubcategory.equals("Other", ignoreCase = true)
                                )
                            val savedSubcategory = if (isCustomSubcategoryMode ||
                                (!isLegacyOthers && AppDataRepository.defaultSubcategories[selectedCategory]
                                    .orEmpty()
                                    .none { it.equals(resolvedSubcategory, ignoreCase = true) })
                            ) {
                                AppDataRepository.addCustomSubcategory(selectedCategory, resolvedSubcategory)
                            } else {
                                resolvedSubcategory
                            }
                            val finalDate = selectedDate.ifBlank { todayStr }
                            val (saveDays, saveValidUntil) = if (selectedBillingCycle == BillingCycle.ONE_TIME) {
                                1 to ""
                            } else {
                                AppDataRepository.computeCoverageEndAndDays(
                                    startDateStr = finalDate,
                                    billingCycle = selectedBillingCycle,
                                    customDays = effectiveCoverageDays,
                                    customValidUntil = effectiveValidUntil
                                )
                            }
                            val saveCycle = if (saveDays <= 1 && selectedBillingCycle == BillingCycle.CUSTOM) {
                                BillingCycle.ONE_TIME
                            } else {
                                selectedBillingCycle
                            }

                            if (extractedTransactionToEdit != null) {
                                val updated = extractedTransactionToEdit.copy(
                                    amount = parsed,
                                    category = selectedCategory,
                                    subcategory = savedSubcategory,
                                    date = finalDate,
                                    merchant = "",
                                    note = noteText.trim(),
                                    paymentMethod = selectedPaymentMethod,
                                    isVerified = true,
                                    isDuplicate = false,
                                    timestamp = selectedTime.ifBlank { nowTimeStr },
                                    billingCycle = saveCycle,
                                    coverageDays = saveDays,
                                    validUntil = saveValidUntil
                                )
                                onSaveExtracted?.invoke(updated)
                            } else if (expenseToEdit != null) {
                                AppDataRepository.updateExpense(
                                    id = expenseToEdit.id,
                                    category = selectedCategory,
                                    subcategory = savedSubcategory,
                                    amount = parsed,
                                    date = finalDate,
                                    merchant = "",
                                    note = noteText.trim(),
                                    paymentMethod = selectedPaymentMethod,
                                    timestamp = selectedTime,
                                    billingCycle = saveCycle,
                                    coverageDays = saveDays,
                                    validUntil = saveValidUntil
                                )
                            } else {
                                AppDataRepository.addExpense(
                                    category = selectedCategory,
                                    subcategory = savedSubcategory,
                                    amount = parsed,
                                    date = finalDate,
                                    merchant = "",
                                    note = noteText.trim(),
                                    paymentMethod = selectedPaymentMethod,
                                    timestamp = selectedTime.ifBlank { nowTimeStr },
                                    billingCycle = saveCycle,
                                    coverageDays = saveDays,
                                    validUntil = saveValidUntil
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
                text = if (selectedBillingCycle == BillingCycle.ONE_TIME)
                    "Counts towards spending and analytics immediately upon saving."
                else
                    "Logged as a single transaction and spread across its coverage duration in budgets and analytics.",
                color = TextMuted,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                modifier = Modifier.padding(bottom = 16.dp)
            )
        }
    }
}
