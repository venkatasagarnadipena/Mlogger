package com.example.mlogger.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mlogger.data.AppDataRepository
import com.example.mlogger.data.ExpenseCategory
import com.example.mlogger.data.ExpenseItem
import com.example.mlogger.data.SupportedCurrencies
import com.example.mlogger.ui.components.CardContainer
import com.example.mlogger.ui.components.ExpenseIcons
import com.example.mlogger.ui.components.ScreenHeader
import com.example.mlogger.ui.components.StatusBadge
import androidx.compose.ui.draw.shadow
import com.example.mlogger.ui.theme.AccentCyan
import com.example.mlogger.ui.theme.AccentOrange
import com.example.mlogger.ui.theme.AccentPink
import com.example.mlogger.ui.theme.CardBackground
import com.example.mlogger.ui.theme.CardBackgroundHighlight
import com.example.mlogger.ui.theme.CardBorder
import com.example.mlogger.ui.theme.ChipBackground
import com.example.mlogger.ui.theme.ChipSelectedBackground
import com.example.mlogger.ui.theme.DarkBackground
import com.example.mlogger.ui.theme.DeepBlack
import com.example.mlogger.ui.theme.InputBorder
import com.example.mlogger.ui.theme.InputBorderFocused
import com.example.mlogger.ui.theme.InputBackground
import com.example.mlogger.ui.theme.MLoggerTheme
import com.example.mlogger.ui.theme.PopupCardSelectedBackground
import com.example.mlogger.ui.theme.PopupCardSelectedBorder
import com.example.mlogger.ui.theme.TextMuted
import com.example.mlogger.ui.theme.TextSecondary
import com.example.mlogger.ui.theme.TextWhite
import java.util.Locale

@Composable
fun AllTransactionsScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategoryFilter by remember { mutableStateOf<ExpenseCategory?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var expenseToEdit by remember { mutableStateOf<ExpenseItem?>(null) }
    var isSelectionMode by remember { mutableStateOf(false) }
    val selectedExpenseIds = remember { mutableStateListOf<String>() }

    val activePlan = AppDataRepository.activePlan
    // All Transactions retains complete historical transactions from day one
    val allExpenses = AppDataRepository.expenses

    val filteredExpenses = allExpenses.filter { item ->
        val matchesCategory = selectedCategoryFilter == null || item.category == selectedCategoryFilter
        val matchesSearch = searchQuery.isBlank() ||
                item.merchant.contains(searchQuery, ignoreCase = true) ||
                item.subcategory.contains(searchQuery, ignoreCase = true) ||
                item.note.contains(searchQuery, ignoreCase = true)
        matchesCategory && matchesSearch
    }

    val totalFilteredSpending = filteredExpenses.sumOf { it.amount }

    val currency = activePlan?.let { p ->
        SupportedCurrencies.all.firstOrNull { it.code == p.currencyCode }
    } ?: AppDataRepository.selectedCurrency
    val currencySymbol = currency.symbol

    val configuration = LocalConfiguration.current
    val isWideScreen = configuration.screenWidthDp >= 600

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { /* Consume touches to prevent pass-through */ },
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
        // Top Header with Back button
        ScreenHeader(
            title = "All Transactions",
            subtitle = "${filteredExpenses.size} records • ${currencySymbol}${String.format(Locale.US, "%,.2f", totalFilteredSpending)} total",
            onBackClick = onNavigateBack
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search transactions...", color = TextMuted, fontSize = 13.sp) },
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = InputBackground,
                unfocusedContainerColor = InputBackground,
                focusedBorderColor = InputBorderFocused,
                unfocusedBorderColor = InputBorder
            )
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Category Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val chips = listOf<Pair<String, ExpenseCategory?>>(
                "All" to null,
                "Essentials" to ExpenseCategory.ESSENTIALS,
                "Desires" to ExpenseCategory.DESIRES,
                "Miscellaneous" to ExpenseCategory.MISCELLANEOUS,
                "Investments" to ExpenseCategory.INVESTMENTS
            )

            chips.forEach { (label, cat) ->
                val isSelected = selectedCategoryFilter == cat
                Box(
                    modifier = Modifier
                        .then(if (isSelected) Modifier.shadow(2.dp, RoundedCornerShape(8.dp)) else Modifier)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) PopupCardSelectedBackground else ChipBackground)
                        .clickable { selectedCategoryFilter = cat }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) TextWhite else TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Multi-Select & Bulk Delete Action Banner
        AnimatedVisibility(
            visible = isSelectionMode,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            CardContainer(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                backgroundColor = CardBackgroundHighlight,
                borderColor = PopupCardSelectedBorder,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                isSelectionMode = false
                                selectedExpenseIds.clear()
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Exit Selection",
                                tint = TextWhite,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${selectedExpenseIds.size} selected",
                            color = TextWhite,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val allFilteredSelected = filteredExpenses.isNotEmpty() &&
                                filteredExpenses.all { selectedExpenseIds.contains(it.id) }

                        Text(
                            text = if (allFilteredSelected) "Deselect all" else "Select all",
                            color = AccentCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    if (allFilteredSelected) {
                                        filteredExpenses.forEach { selectedExpenseIds.remove(it.id) }
                                        if (selectedExpenseIds.isEmpty()) isSelectionMode = false
                                    } else {
                                        filteredExpenses.forEach {
                                            if (!selectedExpenseIds.contains(it.id)) {
                                                selectedExpenseIds.add(it.id)
                                            }
                                        }
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )

                        // Bulk Delete Button
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selectedExpenseIds.isNotEmpty()) AccentPink else CardBackgroundHighlight)
                                .clickable(enabled = selectedExpenseIds.isNotEmpty()) {
                                    AppDataRepository.deleteExpenses(selectedExpenseIds.toSet())
                                    selectedExpenseIds.clear()
                                    isSelectionMode = false
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Delete Selected",
                                    tint = if (selectedExpenseIds.isNotEmpty()) TextWhite else TextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Delete (${selectedExpenseIds.size})",
                                    color = if (selectedExpenseIds.isNotEmpty()) TextWhite else TextMuted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Transaction List or Empty State
        if (filteredExpenses.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(CardBackgroundHighlight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = null,
                            tint = AccentCyan,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "No transactions found",
                        color = TextWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (searchQuery.isNotBlank() || selectedCategoryFilter != null)
                            "Try clearing filters or search query"
                        else
                            "No transactions recorded for this plan yet",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isWideScreen) {
                    val chunked = filteredExpenses.chunked(2)
                    items(chunked, key = { it.first().id + (it.getOrNull(1)?.id ?: "") }) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { item ->
                                Box(modifier = Modifier.weight(1f)) {
                                    TransactionItemCard(
                                        item = item,
                                        currencySymbol = currencySymbol,
                                        isSelectionMode = isSelectionMode,
                                        isSelected = selectedExpenseIds.contains(item.id),
                                        onClick = {
                                            if (isSelectionMode) {
                                                if (selectedExpenseIds.contains(item.id)) {
                                                    selectedExpenseIds.remove(item.id)
                                                    if (selectedExpenseIds.isEmpty()) {
                                                        isSelectionMode = false
                                                    }
                                                } else {
                                                    selectedExpenseIds.add(item.id)
                                                }
                                            } else {
                                                expenseToEdit = item
                                            }
                                        },
                                        onLongClick = {
                                            if (!isSelectionMode) {
                                                isSelectionMode = true
                                                selectedExpenseIds.clear()
                                                selectedExpenseIds.add(item.id)
                                            } else {
                                                if (selectedExpenseIds.contains(item.id)) {
                                                    selectedExpenseIds.remove(item.id)
                                                    if (selectedExpenseIds.isEmpty()) {
                                                        isSelectionMode = false
                                                    }
                                                } else {
                                                    selectedExpenseIds.add(item.id)
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(filteredExpenses, key = { it.id }) { item ->
                        TransactionItemCard(
                            item = item,
                            currencySymbol = currencySymbol,
                            isSelectionMode = isSelectionMode,
                            isSelected = selectedExpenseIds.contains(item.id),
                            onClick = {
                                if (isSelectionMode) {
                                    if (selectedExpenseIds.contains(item.id)) {
                                        selectedExpenseIds.remove(item.id)
                                        if (selectedExpenseIds.isEmpty()) {
                                            isSelectionMode = false
                                        }
                                    } else {
                                        selectedExpenseIds.add(item.id)
                                    }
                                } else {
                                    expenseToEdit = item
                                }
                            },
                            onLongClick = {
                                if (!isSelectionMode) {
                                    isSelectionMode = true
                                    selectedExpenseIds.clear()
                                    selectedExpenseIds.add(item.id)
                                } else {
                                    if (selectedExpenseIds.contains(item.id)) {
                                        selectedExpenseIds.remove(item.id)
                                        if (selectedExpenseIds.isEmpty()) {
                                            isSelectionMode = false
                                        }
                                    } else {
                                        selectedExpenseIds.add(item.id)
                                    }
                                }
                            }
                        )
                    }
                }
                item {
                    Spacer(modifier = Modifier.height(96.dp))
                }
            }
        }
    }
}

    // Edit Transaction Modal
    if (expenseToEdit != null) {
        AddExpenseModal(
            expenseToEdit = expenseToEdit,
            onDismissRequest = { expenseToEdit = null }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransactionItemCard(
    item: ExpenseItem,
    currencySymbol: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    modifier: Modifier = Modifier
) {
    val categoryDotColor = item.category.color

    CardContainer(
        modifier = modifier
            .fillMaxWidth()
            .then(if (isSelected) Modifier.shadow(3.dp, RoundedCornerShape(14.dp)) else Modifier)
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        cornerRadius = 14.dp,
        backgroundColor = if (isSelected) PopupCardSelectedBackground else CardBackground,
        borderColor = if (isSelected) PopupCardSelectedBorder else CardBorder,
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                // When in selection mode, show selection circle indicator
                if (isSelectionMode) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) PopupCardSelectedBackground else CardBackgroundHighlight),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = TextWhite,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                }

                // Category Icon Box
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(CardBackgroundHighlight),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = ExpenseIcons.getIconForSubcategory(item.subcategory),
                        contentDescription = null,
                        tint = categoryDotColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = item.merchant.ifBlank { item.subcategory },
                            color = TextWhite,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        StatusBadge(
                            text = item.category.displayName.uppercase(),
                            color = categoryDotColor
                        )
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    val dateTimeDisplay = listOf(item.date.trim(), item.timestamp.trim())
                        .filter { it.isNotEmpty() }
                        .joinToString(", ")

                    val subtitleParts = buildList {
                        if (item.merchant.isNotBlank() && !item.merchant.equals(item.subcategory, ignoreCase = true) && item.subcategory.isNotBlank()) {
                            add(item.subcategory)
                        }
                        if (dateTimeDisplay.isNotEmpty()) {
                            add(dateTimeDisplay)
                        }
                        if (item.paymentMethod.isNotBlank()) {
                            add(item.paymentMethod)
                        }
                    }
                    Text(
                        text = subtitleParts.joinToString(" • "),
                        color = TextMuted,
                        fontSize = 11.sp
                    )

                    if (item.note.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "\"${item.note}\"",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }

                    val validityInfo = AppDataRepository.getExpenseValidityInfo(item)
                    if (validityInfo != null) {
                        Spacer(modifier = Modifier.height(5.dp))
                        val validityText = when {
                            validityInfo.isExpired -> "${validityInfo.cycleLabel} • Expired (${validityInfo.validUntilFormatted})"
                            validityInfo.startsInDays > 0 -> "${validityInfo.cycleLabel} • Starts in ${validityInfo.startsInDays}d • Until ${validityInfo.validUntilFormatted}"
                            validityInfo.remainingDays == 1 -> "${validityInfo.cycleLabel} • Ends today (${validityInfo.validUntilFormatted})"
                            else -> "${validityInfo.cycleLabel} • ${validityInfo.remainingDays}d left • Until ${validityInfo.validUntilFormatted}"
                        }
                        val badgeColor = when {
                            validityInfo.isExpired -> TextMuted
                            validityInfo.remainingDays <= 5 -> AccentOrange
                            else -> AccentCyan
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(CardBackgroundHighlight)
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = validityText,
                                color = badgeColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Right side: Total paid amount + amortized daily rate when applicable
            val dailyRate = if (item.isAmortized) AppDataRepository.getExpenseDailyRate(item) else null
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$currencySymbol ${String.format(Locale.US, "%.2f", item.amount)}",
                    color = TextWhite,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                if (dailyRate != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$currencySymbol${String.format(Locale.US, "%.2f", dailyRate)}/day",
                        color = AccentCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

fun getIconForSubcategory(name: String): ImageVector {
    return ExpenseIcons.getIconForSubcategory(name)
}

@Preview(showBackground = true, backgroundColor = 0xFF15151B)
@Composable
fun AllTransactionsScreenPreview() {
    MLoggerTheme {
        AllTransactionsScreen(onNavigateBack = {})
    }
}
