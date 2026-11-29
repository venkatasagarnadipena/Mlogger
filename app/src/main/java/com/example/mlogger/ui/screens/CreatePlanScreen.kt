package com.example.mlogger.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.mlogger.data.AppDataRepository
import com.example.mlogger.data.Plan
import com.example.mlogger.data.PlanType
import com.example.mlogger.data.SupportedCurrencies
import com.example.mlogger.ui.components.CardContainer
import com.example.mlogger.ui.components.CategoryDot
import com.example.mlogger.ui.components.PremiumDropdownField
import com.example.mlogger.ui.components.PremiumDropdownMenuItem
import com.example.mlogger.ui.components.PrimaryActionButton
import com.example.mlogger.ui.components.ScreenHeader
import com.example.mlogger.ui.components.SecondaryActionButton
import com.example.mlogger.ui.components.SegmentedTabs
import com.example.mlogger.ui.components.StyledInputField
import androidx.compose.ui.draw.shadow
import com.example.mlogger.ui.theme.AccentCyan
import com.example.mlogger.ui.theme.AccentCyanSurface
import com.example.mlogger.ui.theme.AccentGreen
import com.example.mlogger.ui.theme.AccentOrange
import com.example.mlogger.ui.theme.AccentPink
import com.example.mlogger.ui.theme.AccentPurple
import com.example.mlogger.ui.theme.CardBackground
import com.example.mlogger.ui.theme.CardBackgroundHighlight
import com.example.mlogger.ui.theme.CardBorder
import com.example.mlogger.ui.theme.ChipBackground
import com.example.mlogger.ui.theme.ChipSelectedBackground
import com.example.mlogger.ui.theme.DarkBackground
import com.example.mlogger.ui.theme.DividerColor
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
fun CreatePlanScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    planToEdit: Plan? = null
) {
    val scrollState = rememberScrollState()
    val isEditing = planToEdit != null

    var planName by remember { mutableStateOf(planToEdit?.name ?: "") }
    var selectedPlanType by remember { mutableStateOf(planToEdit?.planType ?: PlanType.MONTHLY) }

    val months = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )
    var selectedMonth by remember { mutableStateOf(planToEdit?.targetMonth ?: AppDataRepository.currentMonthName) }
    var selectedYear by remember { mutableIntStateOf(planToEdit?.targetYear ?: AppDataRepository.currentYear) }

    var selectedCurrency by remember {
        mutableStateOf(
            if (planToEdit != null) {
                SupportedCurrencies.all.firstOrNull { it.code == planToEdit.currencyCode }
                    ?: AppDataRepository.selectedCurrency
            } else {
                AppDataRepository.selectedCurrency
            }
        )
    }
    var currencyDropdownExpanded by remember { mutableStateOf(false) }

    var targetBudgetInput by remember {
        mutableStateOf(
            if (planToEdit != null && planToEdit.initialPurse > 0)
                String.format(Locale.US, "%.2f", planToEdit.initialPurse)
            else "600.00"
        )
    }

    val parsedBudget by remember(targetBudgetInput, selectedCurrency) {
        derivedStateOf {
            targetBudgetInput.replace(",", "").replace(selectedCurrency.symbol, "").replace("$", "").trim().toDoubleOrNull() ?: 600.0
        }
    }

    val initEssPct = remember(planToEdit) {
        if (planToEdit != null && planToEdit.initialPurse > 0 && planToEdit.essentialsBudget > 0)
            (planToEdit.essentialsBudget / planToEdit.initialPurse * 100.0).coerceIn(0.0, 100.0)
        else 50.0
    }
    val initDesPct = remember(planToEdit) {
        if (planToEdit != null && planToEdit.initialPurse > 0 && planToEdit.desiresBudget > 0)
            (planToEdit.desiresBudget / planToEdit.initialPurse * 100.0).coerceIn(0.0, 100.0)
        else 25.0
    }
    val initMiscPct = remember(planToEdit) {
        if (planToEdit != null && planToEdit.initialPurse > 0 && planToEdit.miscellaneousBudget > 0)
            (planToEdit.miscellaneousBudget / planToEdit.initialPurse * 100.0).coerceIn(0.0, 100.0)
        else if (planToEdit != null) 0.0
        else 10.0
    }
    val initInvPct = remember(planToEdit) {
        if (planToEdit != null && planToEdit.initialPurse > 0 && planToEdit.investmentsAllocation > 0)
            (planToEdit.investmentsAllocation / planToEdit.initialPurse * 100.0).coerceIn(0.0, 100.0)
        else 15.0
    }

    var essentialsPercent by remember { mutableDoubleStateOf(initEssPct) }
    var desiresPercent by remember { mutableDoubleStateOf(initDesPct) }
    var miscellaneousPercent by remember { mutableDoubleStateOf(initMiscPct) }
    var investmentsPercent by remember { mutableDoubleStateOf(initInvPct) }

    val totalAllocatedPercent by remember(essentialsPercent, desiresPercent, miscellaneousPercent, investmentsPercent) {
        derivedStateOf { essentialsPercent + desiresPercent + miscellaneousPercent + investmentsPercent }
    }
    val unallocatedPercent by remember(totalAllocatedPercent) {
        derivedStateOf { (100.0 - totalAllocatedPercent).coerceAtLeast(0.0) }
    }
    val isExceeding100 by remember(totalAllocatedPercent) {
        derivedStateOf { totalAllocatedPercent > 100.001 }
    }

    val essentialsAmount by remember(parsedBudget, essentialsPercent) {
        derivedStateOf { parsedBudget * (essentialsPercent / 100.0) }
    }
    val desiresAmount by remember(parsedBudget, desiresPercent) {
        derivedStateOf { parsedBudget * (desiresPercent / 100.0) }
    }
    val miscellaneousAmount by remember(parsedBudget, miscellaneousPercent) {
        derivedStateOf { parsedBudget * (miscellaneousPercent / 100.0) }
    }
    val investmentsAmount by remember(parsedBudget, investmentsPercent) {
        derivedStateOf { parsedBudget * (investmentsPercent / 100.0) }
    }

    // Modal dialog states
    var showDeleteConfirmationDialog by remember { mutableStateOf(false) }
    var editingCategoryTitle by remember { mutableStateOf<String?>(null) }
    var editingCategoryInitialPercent by remember { mutableDoubleStateOf(0.0) }
    var onSavePercentCallback by remember { mutableStateOf<((Double) -> Unit)?>(null) }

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
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(scrollState)
                .padding(bottom = 16.dp)
        ) {
            // Screen Header with back arrow and Delete icon at top when editing
            ScreenHeader(
                title = if (isEditing) "Edit Budget Plan" else "Create Budget Plan",
                subtitle = if (isEditing) "Modify your budget plan details" else "Design a monthly or yearly financial roadmap",
                onBackClick = onNavigateBack,
                trailingContent = if (isEditing) {
                    {
                        IconButton(
                            onClick = { showDeleteConfirmationDialog = true },
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(AccentPink.copy(alpha = 0.15f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete Plan",
                                tint = AccentPink,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                } else null
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Planning Form
            CardContainer(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Plan configuration",
                    color = TextWhite,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Plan Name Input
                StyledInputField(
                    value = planName,
                    onValueChange = { planName = it },
                    label = "Plan Name",
                    placeholder = "e.g. Everyday, Savings First, Vacation Plan"
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Planning Type Selector: Monthly vs Yearly
                Text(
                    text = "Planning Type",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(6.dp))
                SegmentedTabs(
                    items = listOf("Monthly-Based", "Yearly-Based"),
                    selectedIndex = selectedPlanType.ordinal,
                    onSelectIndex = { index ->
                        selectedPlanType = PlanType.entries[index]
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Period Configuration
                if (selectedPlanType == PlanType.MONTHLY) {
                    Text(
                        text = "Target Month",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        months.forEach { m ->
                            val isSelected = m == selectedMonth
                            Box(
                                modifier = Modifier
                                    .then(if (isSelected) Modifier.shadow(2.dp, RoundedCornerShape(8.dp)) else Modifier)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) PopupCardSelectedBackground else ChipBackground)
                                    .clickable { selectedMonth = m }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = m,
                                    color = if (isSelected) TextWhite else TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Target Year",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(2026, 2027, 2028).forEach { yr ->
                            val isSelected = yr == selectedYear
                            Box(
                                modifier = Modifier
                                    .then(if (isSelected) Modifier.shadow(2.dp, RoundedCornerShape(8.dp)) else Modifier)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) PopupCardSelectedBackground else ChipBackground)
                                    .clickable { selectedYear = yr }
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = yr.toString(),
                                    color = if (isSelected) TextWhite else TextSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Currency Selection and Budget Amount Fields alongside each other
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    // Currency Type Selector Field
                    Column(modifier = Modifier.width(115.dp)) {
                        // Currency Picker (Dropdown)
                        PremiumDropdownField(
                            label = "Currency",
                            valueText = selectedCurrency.code,
                            expanded = currencyDropdownExpanded,
                            onExpandedChange = { currencyDropdownExpanded = it },
                            menuModifier = Modifier.heightIn(max = 280.dp),
                            leadingContent = {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .shadow(1.dp, RoundedCornerShape(6.dp))
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(PopupCardSelectedBackground),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = selectedCurrency.symbol,
                                        color = TextWhite,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            SupportedCurrencies.all.forEach { curr ->
                                val isCurrSelected = curr.code == selectedCurrency.code
                                PremiumDropdownMenuItem(
                                    text = "${curr.code} - ${curr.name}",
                                    selected = isCurrSelected,
                                    leadingContent = {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .then(if (isCurrSelected) Modifier.shadow(1.dp, RoundedCornerShape(6.dp)) else Modifier)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(if (isCurrSelected) PopupCardSelectedBackground else CardBackground),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = curr.symbol,
                                                color = if (isCurrSelected) TextWhite else TextSecondary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    },
                                    onClick = {
                                        selectedCurrency = curr
                                        currencyDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // Total Plan Budget Input Field
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Total Plan Budget",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = targetBudgetInput,
                            onValueChange = { input ->
                                if (input.isEmpty() || input.all { it.isDigit() || it == '.' || it == ',' }) {
                                    targetBudgetInput = input
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            prefix = {
                                Text(
                                    text = "${selectedCurrency.symbol} ",
                                    color = TextSecondary,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Light
                                )
                            },
                            textStyle = TextStyle(
                                color = TextWhite,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = InputBackground,
                                unfocusedContainerColor = InputBackground,
                                focusedBorderColor = InputBorderFocused,
                                unfocusedBorderColor = InputBorder
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Category Budget Distribution Card
            CardContainer(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Budget distribution",
                    color = TextWhite,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))

                // Multi-segment progress bar with proportional distribution and unallocated space
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(CardBackgroundHighlight)
                ) {
                    val essWeight = essentialsPercent.coerceAtLeast(0.0).toFloat()
                    val desWeight = desiresPercent.coerceAtLeast(0.0).toFloat()
                    val miscWeight = miscellaneousPercent.coerceAtLeast(0.0).toFloat()
                    val invWeight = investmentsPercent.coerceAtLeast(0.0).toFloat()
                    val totalWeight = essWeight + desWeight + miscWeight + invWeight
                    val remainingWeight = (100f - totalWeight).coerceAtLeast(0f)

                    if (essWeight > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(essWeight)
                                .fillMaxHeight()
                                .background(AccentOrange)
                        )
                    }
                    if (desWeight > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(desWeight)
                                .fillMaxHeight()
                                .background(AccentPink)
                        )
                    }
                    if (miscWeight > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(miscWeight)
                                .fillMaxHeight()
                                .background(AccentPurple)
                        )
                    }
                    if (invWeight > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(invWeight)
                                .fillMaxHeight()
                                .background(AccentCyan)
                        )
                    }
                    if (remainingWeight > 0f && !isExceeding100) {
                        Box(
                            modifier = Modifier
                                .weight(remainingWeight)
                                .fillMaxHeight()
                                .background(CardBackgroundHighlight)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Percentage status & legend
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val statusText = if (isExceeding100) {
                        "Exceeds 100% (${String.format(Locale.US, "%.0f", totalAllocatedPercent)}%)"
                    } else if (unallocatedPercent > 0.0) {
                        "${String.format(Locale.US, "%.0f", totalAllocatedPercent)}% allocated (${String.format(Locale.US, "%.0f", unallocatedPercent)}% unallocated)"
                    } else {
                        "100% allocated"
                    }

                    Text(
                        text = statusText,
                        color = if (isExceeding100) AccentPink else AccentGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CategoryDot(color = AccentOrange, size = 5.dp)
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Essentials", color = TextSecondary, fontSize = 10.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CategoryDot(color = AccentPink, size = 5.dp)
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Desires", color = TextSecondary, fontSize = 10.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CategoryDot(color = AccentPurple, size = 5.dp)
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Misc", color = TextSecondary, fontSize = 10.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CategoryDot(color = AccentCyan, size = 5.dp)
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Investments", color = TextSecondary, fontSize = 10.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Category rows with clickable percentage badge & +/- buttons
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PlanCategoryRow(
                        title = "Essentials",
                        subtext = "Rent • Groceries • Bills",
                        dotColor = AccentOrange,
                        amount = essentialsAmount,
                        percent = essentialsPercent,
                        currencySymbol = selectedCurrency.symbol,
                        onPercentChange = { essentialsPercent = it },
                        onPercentBadgeClick = {
                            editingCategoryTitle = "Essentials"
                            editingCategoryInitialPercent = essentialsPercent
                            onSavePercentCallback = { essentialsPercent = it }
                        }
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(DividerColor)
                    )

                    PlanCategoryRow(
                        title = "Desires",
                        subtext = "Shopping • Entertainment",
                        dotColor = AccentPink,
                        amount = desiresAmount,
                        percent = desiresPercent,
                        currencySymbol = selectedCurrency.symbol,
                        onPercentChange = { desiresPercent = it },
                        onPercentBadgeClick = {
                            editingCategoryTitle = "Desires"
                            editingCategoryInitialPercent = desiresPercent
                            onSavePercentCallback = { desiresPercent = it }
                        }
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(DividerColor)
                    )

                    PlanCategoryRow(
                        title = "Miscellaneous",
                        subtext = "Gifts • Care • General",
                        dotColor = AccentPurple,
                        amount = miscellaneousAmount,
                        percent = miscellaneousPercent,
                        currencySymbol = selectedCurrency.symbol,
                        onPercentChange = { miscellaneousPercent = it },
                        onPercentBadgeClick = {
                            editingCategoryTitle = "Miscellaneous"
                            editingCategoryInitialPercent = miscellaneousPercent
                            onSavePercentCallback = { miscellaneousPercent = it }
                        }
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(DividerColor)
                    )

                    PlanCategoryRow(
                        title = "Investments",
                        subtext = "Savings • Financial goals",
                        dotColor = AccentCyan,
                        amount = investmentsAmount,
                        percent = investmentsPercent,
                        currencySymbol = selectedCurrency.symbol,
                        onPercentChange = { investmentsPercent = it },
                        onPercentBadgeClick = {
                            editingCategoryTitle = "Investments"
                            editingCategoryInitialPercent = investmentsPercent
                            onSavePercentCallback = { investmentsPercent = it }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Action Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SecondaryActionButton(
                    text = "Cancel",
                    onClick = onNavigateBack,
                    modifier = Modifier.weight(1f)
                )

                PrimaryActionButton(
                    text = if (isEditing) "Save Changes" else "Save & Activate Plan",
                    enabled = parsedBudget > 0 && !isExceeding100,
                    onClick = {
                        if (!isExceeding100 && parsedBudget > 0) {
                            val finalName = planName.trim().ifEmpty {
                                if (selectedPlanType == PlanType.YEARLY) "$selectedYear Yearly Plan" else "$selectedMonth Plan"
                            }
                            if (isEditing) {
                                AppDataRepository.updatePlan(
                                    id = planToEdit!!.id,
                                    name = finalName,
                                    initialPurse = parsedBudget,
                                    planType = selectedPlanType,
                                    targetMonth = selectedMonth,
                                    targetYear = selectedYear,
                                    currencyCode = selectedCurrency.code,
                                    essentialsBudget = essentialsAmount,
                                    desiresBudget = desiresAmount,
                                    investmentsAllocation = investmentsAmount,
                                    miscellaneousBudget = miscellaneousAmount
                                )
                            } else {
                                AppDataRepository.addPlan(
                                    name = finalName,
                                    initialPurse = parsedBudget,
                                    planType = selectedPlanType,
                                    targetMonth = selectedMonth,
                                    targetYear = selectedYear,
                                    currencyCode = selectedCurrency.code,
                                    essentialsBudget = essentialsAmount,
                                    desiresBudget = desiresAmount,
                                    investmentsAllocation = investmentsAmount,
                                    miscellaneousBudget = miscellaneousAmount
                                )
                            }
                            onNavigateBack()
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    // Dialog for directly editing category percentage
    if (editingCategoryTitle != null && onSavePercentCallback != null) {
        EditCategoryPercentDialog(
            categoryName = editingCategoryTitle!!,
            initialPercent = editingCategoryInitialPercent,
            onDismissRequest = {
                editingCategoryTitle = null
                onSavePercentCallback = null
            },
            onSavePercent = { newPct ->
                onSavePercentCallback?.invoke(newPct)
                editingCategoryTitle = null
                onSavePercentCallback = null
            }
        )
    }

    // Confirmation dialog before deleting a plan
    if (showDeleteConfirmationDialog && planToEdit != null) {
        DeletePlanConfirmationDialog(
            planName = planToEdit.name,
            onDismissRequest = { showDeleteConfirmationDialog = false },
            onConfirmDelete = {
                showDeleteConfirmationDialog = false
                AppDataRepository.deletePlan(planToEdit.id)
                onNavigateBack()
            }
        )
    }
}

@Composable
fun PlanCategoryRow(
    title: String,
    subtext: String,
    dotColor: Color,
    amount: Double,
    percent: Double,
    currencySymbol: String,
    onPercentChange: (Double) -> Unit,
    onPercentBadgeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            CategoryDot(color = dotColor, size = 6.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = title,
                    color = TextWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtext,
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "$currencySymbol${String.format(Locale.US, "%,.0f", amount)}",
                color = TextWhite,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                // Decrement button
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(CardBackgroundHighlight)
                        .clickable { onPercentChange((percent - 5.0).coerceAtLeast(0.0)) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("-", color = TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }

                // Clickable percentage badge
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(CardBackgroundHighlight)
                        .clickable { onPercentBadgeClick() }
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val formatted = if (percent % 1.0 == 0.0) "${percent.toInt()}%" else String.format(Locale.US, "%.1f%%", percent)
                    Text(
                        text = formatted,
                        color = TextWhite,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Increment button
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(CardBackgroundHighlight)
                        .clickable { onPercentChange((percent + 5.0).coerceAtMost(100.0)) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("+", color = TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun EditCategoryPercentDialog(
    categoryName: String,
    initialPercent: Double,
    onDismissRequest: () -> Unit,
    onSavePercent: (Double) -> Unit
) {
    var percentText by remember {
        mutableStateOf(
            if (initialPercent % 1.0 == 0.0) initialPercent.toInt().toString()
            else String.format(Locale.US, "%.1f", initialPercent)
        )
    }

    Dialog(onDismissRequest = onDismissRequest) {
        CardContainer(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            cornerRadius = 20.dp,
            backgroundColor = CardBackgroundHighlight,
            borderColor = PopupCardSelectedBorder
        ) {
            Text(
                text = "Edit $categoryName Allocation",
                color = TextWhite,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Enter percentage allocation (0 - 100%)",
                color = TextSecondary,
                fontSize = 12.sp
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = percentText,
                onValueChange = { input ->
                    if (input.isEmpty() || input.all { it.isDigit() || it == '.' }) {
                        percentText = input
                    }
                },
                suffix = {
                    Text("%", color = AccentCyan, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                },
                textStyle = TextStyle(
                    color = TextWhite,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = InputBackground,
                    unfocusedContainerColor = InputBackground,
                    focusedBorderColor = InputBorderFocused,
                    unfocusedBorderColor = InputBorder
                )
            )

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SecondaryActionButton(
                    text = "Cancel",
                    onClick = onDismissRequest,
                    modifier = Modifier.weight(1f)
                )
                PrimaryActionButton(
                    text = "Set",
                    onClick = {
                        val parsed = percentText.toDoubleOrNull() ?: initialPercent
                        val clamped = parsed.coerceIn(0.0, 100.0)
                        onSavePercent(clamped)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun DeletePlanConfirmationDialog(
    planName: String,
    onDismissRequest: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    Dialog(onDismissRequest = onDismissRequest) {
        CardContainer(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            cornerRadius = 20.dp,
            backgroundColor = CardBackgroundHighlight,
            borderColor = AccentPink.copy(alpha = 0.5f)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(AccentPink.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = null,
                        tint = AccentPink,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Delete Budget Plan",
                    color = TextWhite,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Are you sure you want to delete \"$planName\"? This action cannot be undone.",
                color = TextSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SecondaryActionButton(
                    text = "Cancel",
                    onClick = onDismissRequest,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AccentPink)
                        .clickable { onConfirmDelete() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Delete Plan",
                        color = TextWhite,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF15151B)
@Composable
fun CreatePlanScreenPreview() {
    MLoggerTheme {
        CreatePlanScreen(onNavigateBack = {})
    }
}
