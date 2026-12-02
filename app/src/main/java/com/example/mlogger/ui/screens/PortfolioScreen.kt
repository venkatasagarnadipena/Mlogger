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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mlogger.data.AppDataRepository
import com.example.mlogger.data.CurrencyFormatter
import com.example.mlogger.data.InvestmentItem
import com.example.mlogger.data.InvestmentType
import com.example.mlogger.ui.components.BottomNavBar
import com.example.mlogger.ui.components.CardContainer
import com.example.mlogger.ui.components.NavigationTab
import com.example.mlogger.ui.components.ScreenHeader
import com.example.mlogger.ui.components.icon
import androidx.compose.ui.draw.shadow
import com.example.mlogger.ui.theme.AccentCyan
import com.example.mlogger.ui.theme.AccentGreen
import com.example.mlogger.ui.theme.AccentPink
import com.example.mlogger.ui.theme.CardBackground
import com.example.mlogger.ui.theme.CardBackgroundHighlight
import com.example.mlogger.ui.theme.CardBorder
import com.example.mlogger.ui.theme.ChipBackground
import com.example.mlogger.ui.theme.ChipSelectedBackground
import com.example.mlogger.ui.theme.DarkBackground
import com.example.mlogger.ui.theme.DeepBlack
import com.example.mlogger.ui.theme.DeleteRed
import com.example.mlogger.ui.theme.DividerColor
import com.example.mlogger.ui.theme.MLoggerTheme
import com.example.mlogger.ui.theme.PopupCardSelectedBackground
import com.example.mlogger.ui.theme.PopupCardSelectedBorder
import com.example.mlogger.ui.theme.TextMuted
import com.example.mlogger.ui.theme.TextSecondary
import com.example.mlogger.ui.theme.TextWhite
import java.util.Locale

@Preview(showBackground = true, backgroundColor = 0xFF15151B)
@Composable
fun PortfolioScreenPreview() {
    MLoggerTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkBackground)
        ) {
            PortfolioScreen(onAddInvestmentClick = {})
            BottomNavBar(
                selectedTab = NavigationTab.PORTFOLIO,
                onTabSelected = {},
                onAddExpenseClick = {},
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .background(Color.Transparent)
            )
        }
    }
}

@Composable
fun PortfolioScreen(
    onAddInvestmentClick: () -> Unit,
    modifier: Modifier = Modifier,
    onEditInvestmentClick: (InvestmentItem) -> Unit = {}
) {
    val scrollState = rememberScrollState()
    var selectedFilter by remember { mutableStateOf<InvestmentType?>(null) }
    var isSelectionMode by remember { mutableStateOf(false) }
    val selectedInvestmentIds = remember { mutableStateListOf<String>() }

    val configuration = LocalConfiguration.current
    val isWideScreen = configuration.screenWidthDp >= 600

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxWidth()
                .statusBarsPadding()
                .verticalScroll(scrollState)
                .padding(bottom = 96.dp)
        ) {
        // Screen Header
        ScreenHeader(
            title = "Portfolio",
            subtitle = "All your investments, in one place"
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Current Month Allocations Card
        val dateTick = AppDataRepository.dateRefreshTick
        val currentMonthLabel = remember(dateTick) { AppDataRepository.currentMonthName }
        val totalInvested = AppDataRepository.totalInvested
        val portfolioMetrics = AppDataRepository.getPortfolioMetrics()
        val activePlan = AppDataRepository.activePlan
        val planInvBudget = activePlan?.investmentsAllocation ?: 0.0
        val hasInvBudget = planInvBudget > 0.0
        val remainingBalance = if (hasInvBudget) {
            planInvBudget - totalInvested
        } else {
            AppDataRepository.remainingPurse
        }
        val isNegative = remainingBalance < 0
        val currencySymbol = AppDataRepository.currencySymbol

        CardContainer(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            cornerRadius = 20.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$currentMonthLabel Portfolio Overview",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                if (hasInvBudget) {
                    val progressPercent = (totalInvested / planInvBudget * 100).toInt()
                    Text(
                        text = "$progressPercent% utilized",
                        color = AccentCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Remaining Balance Column (First)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (hasInvBudget) "Remaining Budget" else "Remaining Purse",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = CurrencyFormatter.formatAmount(remainingBalance, currencySymbol),
                        color = if (isNegative) AccentPink else AccentGreen,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Total Invested Column (Alongside it)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = "Total Invested",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = CurrencyFormatter.formatAmount(totalInvested, currencySymbol),
                        color = TextWhite,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (hasInvBudget) {
                val progress = (totalInvested / planInvBudget).toFloat().coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = if (isNegative) AccentPink else AccentCyan,
                    trackColor = CardBackgroundHighlight
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Allocated: ${CurrencyFormatter.formatAmount(planInvBudget, currencySymbol)}",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                    Text(
                        text = "Plan: ${activePlan?.name ?: ""}",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
            } else {
                Text(
                    text = "Total purse balance: ${CurrencyFormatter.formatAmount(AppDataRepository.remainingPurse, currencySymbol)}",
                    color = TextMuted,
                    fontSize = 11.sp
                )
            }

            if (portfolioMetrics.totalInvested > 0.0) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardBackgroundHighlight)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Assets",
                            color = TextMuted,
                            fontSize = 10.sp
                        )
                        Text(
                            text = "${portfolioMetrics.activeAssetsCount}",
                            color = TextWhite,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Projected Gain",
                            color = TextMuted,
                            fontSize = 10.sp
                        )
                        Text(
                            text = if (portfolioMetrics.totalGain > 0.0) {
                                "+${CurrencyFormatter.formatAmount(portfolioMetrics.totalGain, currencySymbol)}"
                            } else if (portfolioMetrics.averageReturnRate > 0.0) {
                                "${String.format(Locale.US, "%.1f", portfolioMetrics.averageReturnRate)}% avg"
                            } else {
                                "Market-linked"
                            },
                            color = if (portfolioMetrics.totalGain > 0.0) AccentGreen else AccentCyan,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Est. Value",
                            color = TextMuted,
                            fontSize = 10.sp
                        )
                        Text(
                            text = CurrencyFormatter.formatAmount(portfolioMetrics.expectedMaturityValue, currencySymbol),
                            color = TextWhite,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onAddInvestmentClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentCyan,
                    contentColor = DeepBlack
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Add investment",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Filter chips row
        val filterOptions = listOf(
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
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            filterOptions.forEach { type ->
                val isSelected = selectedFilter == type
                Box(
                    modifier = Modifier
                        .then(if (isSelected) Modifier.shadow(2.dp, RoundedCornerShape(10.dp)) else Modifier)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) PopupCardSelectedBackground else ChipBackground)
                        .clickable {
                            selectedFilter = if (isSelected) null else type
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = type.displayName,
                        color = if (isSelected) TextWhite else TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // "Your Investments" Section Header
        val filteredInvestments = if (selectedFilter == null) {
            AppDataRepository.investments
        } else {
            AppDataRepository.investments.filter { it.type == selectedFilter }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Your Investments",
                color = TextWhite,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${filteredInvestments.size} assets",
                color = TextMuted,
                fontSize = 12.sp
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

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
                                selectedInvestmentIds.clear()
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
                            text = "${selectedInvestmentIds.size} selected",
                            color = TextWhite,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val allFilteredSelected = filteredInvestments.isNotEmpty() &&
                                filteredInvestments.all { selectedInvestmentIds.contains(it.id) }

                        Text(
                            text = if (allFilteredSelected) "Deselect all" else "Select all",
                            color = AccentCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    if (allFilteredSelected) {
                                        filteredInvestments.forEach { selectedInvestmentIds.remove(it.id) }
                                        if (selectedInvestmentIds.isEmpty()) isSelectionMode = false
                                    } else {
                                        filteredInvestments.forEach {
                                            if (!selectedInvestmentIds.contains(it.id)) {
                                                selectedInvestmentIds.add(it.id)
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
                                .clickable(enabled = selectedInvestmentIds.isNotEmpty()) {
                                    AppDataRepository.deleteInvestments(selectedInvestmentIds.toSet())
                                    selectedInvestmentIds.clear()
                                    isSelectionMode = false
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Delete Selected",
                                    tint = if (selectedInvestmentIds.isNotEmpty()) TextSecondary else TextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Delete (${selectedInvestmentIds.size})",
                                    color = if (selectedInvestmentIds.isNotEmpty()) DeleteRed else TextMuted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Investment Items List or Empty State
        if (filteredInvestments.isEmpty()) {
            CardContainer(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                cornerRadius = 14.dp,
                contentPadding = PaddingValues(24.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(CardBackgroundHighlight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                            contentDescription = null,
                            tint = AccentCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = if (selectedFilter != null) "No ${selectedFilter?.displayName} investments" else "No investments recorded yet",
                        color = TextWhite,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Tap 'Add investment' above to track stocks, fixed deposits, crypto, and other assets.",
                        color = TextMuted,
                        fontSize = 12.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        } else {
            val handleInvestmentClick: (InvestmentItem) -> Unit = { item ->
                if (isSelectionMode) {
                    if (selectedInvestmentIds.contains(item.id)) {
                        selectedInvestmentIds.remove(item.id)
                        if (selectedInvestmentIds.isEmpty()) {
                            isSelectionMode = false
                        }
                    } else {
                        selectedInvestmentIds.add(item.id)
                    }
                } else {
                    onEditInvestmentClick(item)
                }
            }
            val handleInvestmentLongClick: (InvestmentItem) -> Unit = { item ->
                if (!isSelectionMode) {
                    isSelectionMode = true
                    selectedInvestmentIds.clear()
                    selectedInvestmentIds.add(item.id)
                } else {
                    if (selectedInvestmentIds.contains(item.id)) {
                        selectedInvestmentIds.remove(item.id)
                        if (selectedInvestmentIds.isEmpty()) {
                            isSelectionMode = false
                        }
                    } else {
                        selectedInvestmentIds.add(item.id)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isWideScreen) {
                    val chunked = filteredInvestments.chunked(2)
                    chunked.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { item ->
                                Box(modifier = Modifier.weight(1f)) {
                                    InvestmentCard(
                                        item = item,
                                        isSelectionMode = isSelectionMode,
                                        isSelected = selectedInvestmentIds.contains(item.id),
                                        onClick = { handleInvestmentClick(item) },
                                        onLongClick = { handleInvestmentLongClick(item) }
                                    )
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    filteredInvestments.forEach { item ->
                        InvestmentCard(
                            item = item,
                            isSelectionMode = isSelectionMode,
                            isSelected = selectedInvestmentIds.contains(item.id),
                            onClick = { handleInvestmentClick(item) },
                            onLongClick = { handleInvestmentLongClick(item) }
                        )
                    }
                }
            }
        }
    }
}
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun InvestmentCard(
    item: InvestmentItem,
    modifier: Modifier = Modifier,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {}
) {
    val currencySymbol = AppDataRepository.currencySymbol

    // Calculate actual earnings and values without assuming data
    val hasInterestRate = item.annualInterestRate > 0.0
    val hasDuration = item.durationMonths > 0
    val hasCalculationData = hasInterestRate && hasDuration && item.amount > 0.0

    val expectedInterestEarnings: Double? = if (hasCalculationData) {
        item.amount * (item.annualInterestRate / 100.0) * (item.durationMonths / 12.0)
    } else if (item.expectedMaturityValue > item.amount) {
        item.expectedMaturityValue - item.amount
    } else {
        null
    }

    val totalEstimatedMaturityValue: Double? = if (item.expectedMaturityValue > 0.0) {
        item.expectedMaturityValue
    } else if (expectedInterestEarnings != null) {
        item.amount + expectedInterestEarnings
    } else {
        null
    }

    val hasMaturityDate = item.maturityDate.isNotBlank()
    val rateOrTenureLabel = when {
        hasInterestRate && hasDuration -> "${item.annualInterestRate}% p.a. • ${item.durationMonths}m"
        hasInterestRate -> "${item.annualInterestRate}% p.a."
        hasDuration -> "${item.durationMonths}m tenure"
        !hasMaturityDate -> "Open-ended"
        else -> item.type.displayName
    }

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
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
    ) {
        // Header: Selection Check (optional), Icon, Name/Type/Provider, and Invested Amount/Rate
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (isSelectionMode) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) PopupCardSelectedBackground else CardBackgroundHighlight),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = TextWhite,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }

                val icon: ImageVector = item.type.icon

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(CardBackgroundHighlight),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = AccentCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        color = TextWhite,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (item.provider.isNotBlank()) "${item.type.displayName} • ${item.provider}" else item.type.displayName,
                        color = TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = CurrencyFormatter.formatAmount(item.amount, currencySymbol),
                    color = TextWhite,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = rateOrTenureLabel,
                    color = if (hasInterestRate) AccentCyan else TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(modifier = Modifier.height(7.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(DividerColor)
        )

        Spacer(modifier = Modifier.height(7.dp))

        // Compact Footer: Date Range on left, Interest / Est. Maturity on right
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val dateSummary = when {
                hasMaturityDate -> "${item.startDate.ifBlank { "—" }} → ${item.maturityDate}"
                item.startDate.isNotBlank() -> "Since ${item.startDate}"
                else -> "Open-ended"
            }
            Text(
                text = dateSummary,
                color = TextMuted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (expectedInterestEarnings != null) {
                    Text(
                        text = "+${CurrencyFormatter.formatAmount(expectedInterestEarnings, currencySymbol)}",
                        color = AccentCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = " • ",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
                if (hasMaturityDate || totalEstimatedMaturityValue != null) {
                    Text(
                        text = "Est. ${CurrencyFormatter.formatAmount(totalEstimatedMaturityValue ?: item.amount, currencySymbol)}",
                        color = AccentGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Text(
                        text = if (hasInterestRate) "${item.annualInterestRate}% p.a." else "Market-linked",
                        color = if (hasInterestRate) AccentCyan else TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        val hasCustomNote = item.note.isNotBlank() &&
                !item.note.startsWith("${item.type.displayName} •", ignoreCase = true)
        if (hasCustomNote) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = item.note,
                color = TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

