package com.example.mlogger.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mlogger.data.AppDataRepository
import com.example.mlogger.data.InvestmentItem
import com.example.mlogger.data.InvestmentType
import com.example.mlogger.ui.components.CardContainer
import com.example.mlogger.ui.components.DatePickerInputField
import com.example.mlogger.ui.components.DeleteInvestmentConfirmationDialog
import com.example.mlogger.ui.components.PrimaryActionButton
import com.example.mlogger.ui.components.ScreenHeader
import com.example.mlogger.ui.components.SecondaryActionButton
import com.example.mlogger.ui.components.StyledInputField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.draw.shadow
import com.example.mlogger.ui.theme.AccentCyan
import com.example.mlogger.ui.theme.AccentPink
import com.example.mlogger.ui.theme.CardBackground
import com.example.mlogger.ui.theme.CardBackgroundHighlight
import com.example.mlogger.ui.theme.CardBorder
import com.example.mlogger.ui.theme.ChipBackground
import com.example.mlogger.ui.theme.ChipSelectedBackground
import com.example.mlogger.ui.theme.DarkBackground
import com.example.mlogger.ui.theme.MLoggerTheme
import com.example.mlogger.ui.theme.PopupCardSelectedBackground
import com.example.mlogger.ui.theme.PopupCardSelectedBorder
import com.example.mlogger.ui.theme.TextMuted
import com.example.mlogger.ui.theme.TextSecondary
import com.example.mlogger.ui.theme.TextWhite
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Preview(showBackground = true, backgroundColor = 0xFF15151B)
@Composable
fun AddInvestmentScreenPreview() {
    MLoggerTheme {
        AddInvestmentScreen(onNavigateBack = {})
    }
}

@Composable
fun AddInvestmentScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    investmentToEdit: InvestmentItem? = null
) {
    val isEditing = investmentToEdit != null
    val scrollState = rememberScrollState()

    val todayStr = remember {
        SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date())
    }

    val defaultMaturityStr = remember {
        val cal = Calendar.getInstance()
        cal.add(Calendar.MONTH, 24)
        SimpleDateFormat("MMM d, yyyy", Locale.US).format(cal.time)
    }

    var selectedType by remember(investmentToEdit) { mutableStateOf(investmentToEdit?.type ?: InvestmentType.FIXED_DEPOSIT) }
    var investmentName by remember(investmentToEdit) { mutableStateOf(investmentToEdit?.name ?: "") }
    var providerName by remember(investmentToEdit) { mutableStateOf(investmentToEdit?.provider ?: "") }
    var amountInput by remember(investmentToEdit) {
        mutableStateOf(investmentToEdit?.let { String.format(Locale.US, "%.2f", it.amount) } ?: "")
    }
    var durationMonths by remember(investmentToEdit) { mutableIntStateOf(investmentToEdit?.durationMonths ?: 24) }
    var interestRateInput by remember(investmentToEdit) {
        mutableStateOf(investmentToEdit?.let { String.format(Locale.US, "%.2f", it.annualInterestRate) } ?: "6.5")
    }
    var startDate by remember(investmentToEdit) { mutableStateOf(investmentToEdit?.startDate?.ifBlank { todayStr } ?: todayStr) }
    var maturityDate by remember(investmentToEdit) { mutableStateOf(investmentToEdit?.maturityDate?.ifBlank { defaultMaturityStr } ?: defaultMaturityStr) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }

    val parsedAmount by remember(amountInput) {
        derivedStateOf {
            amountInput.replace(",", "").replace(AppDataRepository.currencySymbol, "").replace("$", "").trim().toDoubleOrNull() ?: 0.0
        }
    }

    val parsedRate by remember(interestRateInput) {
        derivedStateOf {
            interestRateInput.replace("%", "").trim().toDoubleOrNull() ?: 0.0
        }
    }

    val expectedInterest by remember(parsedAmount, parsedRate, durationMonths) {
        derivedStateOf {
            if (parsedAmount > 0.0 && parsedRate > 0.0) {
                parsedAmount * (parsedRate / 100.0) * (durationMonths / 12.0)
            } else 0.0
        }
    }

    val expectedMaturityValue by remember(parsedAmount, expectedInterest) {
        derivedStateOf {
            parsedAmount + expectedInterest
        }
    }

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
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .statusBarsPadding()
                .verticalScroll(scrollState)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
        // Screen Header with Back Arrow and optional Delete button
        ScreenHeader(
            title = if (isEditing) "Edit investment" else "Add investment",
            subtitle = if (isEditing) "Update your asset details" else "Build your portfolio, one asset at a time",
            onBackClick = onNavigateBack,
            trailingContent = if (isEditing) {
                {
                    IconButton(
                        onClick = { showDeleteConfirmation = true },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(CardBackground)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete Investment",
                            tint = AccentPink,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else null
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Investment type chips
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = "Investment type",
                color = TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(8.dp))

            val types = listOf(
                InvestmentType.FIXED_DEPOSIT,
                InvestmentType.SAVINGS_ACCOUNT,
                InvestmentType.STOCKS,
                InvestmentType.BONDS,
                InvestmentType.FUNDS,
                InvestmentType.CRYPTO,
                InvestmentType.GOLD,
                InvestmentType.OTHER
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                types.forEach { type ->
                    val isSelected = selectedType == type
                    Box(
                        modifier = Modifier
                            .then(if (isSelected) Modifier.shadow(2.dp, RoundedCornerShape(10.dp)) else Modifier)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) PopupCardSelectedBackground else ChipBackground)
                            .clickable { selectedType = type }
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = type.displayName,
                            color = if (isSelected) TextWhite else TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Form fields container
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "${selectedType.displayName} details",
                color = TextWhite,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )

            // Row 1: Name & Bank/Provider Name
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StyledInputField(
                    value = investmentName,
                    onValueChange = { investmentName = it },
                    label = "Asset Name",
                    placeholder = when (selectedType) {
                        InvestmentType.FIXED_DEPOSIT -> "e.g. 2-Year Term Deposit"
                        InvestmentType.SAVINGS_ACCOUNT -> "e.g. High Yield Savings"
                        InvestmentType.STOCKS -> "e.g. Apple / Index Fund"
                        InvestmentType.BONDS -> "e.g. 10-Year Treasury Bond"
                        InvestmentType.FUNDS -> "e.g. Vanguard Total Market ETF"
                        InvestmentType.CRYPTO -> "e.g. Bitcoin / Ethereum"
                        InvestmentType.GOLD -> "e.g. Sovereign Gold / Gold ETF"
                        InvestmentType.OTHER -> "e.g. Portfolio Asset"
                    },
                    modifier = Modifier.weight(1f)
                )

                StyledInputField(
                    value = providerName,
                    onValueChange = { providerName = it },
                    label = "Provider / Platform",
                    placeholder = "e.g. Bank, Broker",
                    modifier = Modifier.weight(1f)
                )
            }

            // Row 2: Amount & Duration
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StyledInputField(
                    value = amountInput,
                    onValueChange = { input ->
                        if (input.isEmpty() || input.all { it.isDigit() || it == '.' || it == ',' }) {
                            amountInput = input
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    label = "Amount (${AppDataRepository.currencyCode})",
                    placeholder = "e.g. 1000.00",
                    modifier = Modifier.weight(1f)
                )

                StyledInputField(
                    value = if (durationMonths > 0) "$durationMonths months" else "",
                    onValueChange = { input ->
                        val digits = input.filter { it.isDigit() }
                        durationMonths = if (digits.isNotEmpty()) digits.toIntOrNull() ?: 12 else 0
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    label = "Duration",
                    placeholder = "e.g. 12 months",
                    modifier = Modifier.weight(1f)
                )
            }

            // Row 3: Annual interest rate / Expected Return
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StyledInputField(
                    value = interestRateInput,
                    onValueChange = { input ->
                        if (input.isEmpty() || input.all { it.isDigit() || it == '.' }) {
                            interestRateInput = input
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    label = "Annual Return / Rate",
                    placeholder = "e.g. 6.5",
                    trailingText = "% per year",
                    modifier = Modifier.weight(1f)
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Estimate",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(CardBackgroundHighlight)
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = if (selectedType == InvestmentType.FIXED_DEPOSIT) "Simple interest" else "Projected growth",
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            // Row 4: Start Date & Maturity Date
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DatePickerInputField(
                    selectedDate = startDate,
                    onDateSelected = { startDate = it },
                    label = "Start date",
                    placeholder = todayStr,
                    modifier = Modifier.weight(1f)
                )

                DatePickerInputField(
                    selectedDate = maturityDate,
                    onDateSelected = { maturityDate = it },
                    label = "Maturity / Target date",
                    placeholder = defaultMaturityStr,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Investment Progress & Expected Maturity Value Card
        CardContainer(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            cornerRadius = 16.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Investment progress",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                Text(
                    text = "0 / $durationMonths months",
                    color = TextMuted,
                    fontSize = 11.sp
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Expected maturity / portfolio value",
                color = TextSecondary,
                fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${AppDataRepository.currencySymbol}${String.format(Locale.US, "%,.2f", expectedMaturityValue)}",
                color = TextWhite,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Breakdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(text = "Principal", color = TextSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${AppDataRepository.currencySymbol}${String.format(Locale.US, "%,.2f", parsedAmount)}",
                        color = TextWhite,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(text = "Expected return", color = TextSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${AppDataRepository.currencySymbol}${String.format(Locale.US, "%,.2f", expectedInterest)}",
                        color = AccentCyan,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Action Buttons (Cancel & Save)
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
                text = if (isEditing) "Save changes" else "Save",
                onClick = {
                    if (parsedAmount > 0.0) {
                        val finalName = investmentName.trim().ifEmpty { selectedType.displayName }
                        val finalProvider = providerName.trim().ifEmpty { "Platform" }
                        if (investmentToEdit != null) {
                            AppDataRepository.updateInvestment(
                                id = investmentToEdit.id,
                                name = finalName,
                                type = selectedType,
                                provider = finalProvider,
                                amount = parsedAmount,
                                rate = parsedRate,
                                duration = durationMonths,
                                startDate = startDate.ifBlank { todayStr },
                                maturityDate = maturityDate.ifBlank { defaultMaturityStr },
                                maturityValue = expectedMaturityValue,
                                note = "${selectedType.displayName} • $durationMonths months"
                            )
                        } else {
                            AppDataRepository.addInvestment(
                                name = finalName,
                                type = selectedType,
                                provider = finalProvider,
                                amount = parsedAmount,
                                rate = parsedRate,
                                duration = durationMonths,
                                startDate = startDate.ifBlank { todayStr },
                                maturityDate = maturityDate.ifBlank { defaultMaturityStr },
                                maturityValue = expectedMaturityValue,
                                note = "${selectedType.displayName} • $durationMonths months"
                            )
                        }
                        onNavigateBack()
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Explanatory footer note
        Text(
            text = "Allocated to portfolio upon saving. Stored securely and dynamically.",
            color = TextMuted,
            fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 16.dp),
            lineHeight = 15.sp
        )
    }

    if (showDeleteConfirmation && investmentToEdit != null) {
        DeleteInvestmentConfirmationDialog(
            investmentName = investmentName.ifBlank { investmentToEdit.name },
            onDismissRequest = { showDeleteConfirmation = false },
            onConfirmDelete = {
                AppDataRepository.deleteInvestment(investmentToEdit.id)
                showDeleteConfirmation = false
                onNavigateBack()
            }
        )
    }
}
}
