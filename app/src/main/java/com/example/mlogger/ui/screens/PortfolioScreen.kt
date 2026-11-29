package com.example.mlogger.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.mlogger.ui.theme.CardBackgroundHighlight
import com.example.mlogger.ui.theme.CardBorder
import com.example.mlogger.ui.theme.ChipBackground
import com.example.mlogger.ui.theme.ChipSelectedBackground
import com.example.mlogger.ui.theme.DarkBackground
import com.example.mlogger.ui.theme.DeepBlack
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
        val totalInvested = AppDataRepository.totalInvested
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
                    text = "${AppDataRepository.currentMonthName} Portfolio Overview",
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
                        text = "$currencySymbol${String.format(Locale.US, "%.2f", remainingBalance)}",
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
                        text = "$currencySymbol${String.format(Locale.US, "%.2f", totalInvested)}",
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
                        text = "Allocated: $currencySymbol${String.format(Locale.US, "%.2f", planInvBudget)}",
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
                    text = "Total purse balance: $currencySymbol${String.format(Locale.US, "%.2f", AppDataRepository.remainingPurse)}",
                    color = TextMuted,
                    fontSize = 11.sp
                )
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

        Spacer(modifier = Modifier.height(18.dp))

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
                        .padding(horizontal = 14.dp, vertical = 8.dp)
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

        Spacer(modifier = Modifier.height(20.dp))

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

        Spacer(modifier = Modifier.height(12.dp))

        // Investment Items List or Empty State
        if (filteredInvestments.isEmpty()) {
            CardContainer(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                cornerRadius = 14.dp,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(24.dp)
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isWideScreen) {
                    val chunked = filteredInvestments.chunked(2)
                    chunked.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { item ->
                                Box(modifier = Modifier.weight(1f)) {
                                    InvestmentCard(
                                        item = item,
                                        onClick = { onEditInvestmentClick(item) }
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
                            onClick = { onEditInvestmentClick(item) }
                        )
                    }
                }
            }
        }
    }
}
}

@Composable
fun InvestmentCard(
    item: InvestmentItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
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

    CardContainer(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() },
        cornerRadius = 16.dp,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)
    ) {
        // Header: Icon, Name/Type, Provider, and Invested Amount
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                val icon: ImageVector = item.type.icon

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(CardBackgroundHighlight),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = AccentCyan,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        color = TextWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (item.provider.isNotBlank()) "${item.type.displayName} • ${item.provider}" else item.type.displayName,
                        color = TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$currencySymbol${String.format(Locale.US, "%,.2f", item.amount)}",
                    color = TextWhite,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Invested",
                    color = TextMuted,
                    fontSize = 11.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Highlight Pill: Interest Rate (%) & Duration / Tenure
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(CardBackgroundHighlight)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            val pillText = if (hasInterestRate && hasDuration) {
                "${item.annualInterestRate}% p.a. • ${item.durationMonths} ${if (item.durationMonths == 1) "month" else "months"}"
            } else if (hasInterestRate) {
                "${item.annualInterestRate}% p.a."
            } else if (hasDuration) {
                "${item.durationMonths} ${if (item.durationMonths == 1) "month" else "months"} tenure"
            } else {
                "${item.type.displayName} asset"
            }

            Text(
                text = pillText,
                color = TextWhite,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Start Date & Estimated Maturity Date Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Start date",
                    color = TextMuted,
                    fontSize = 11.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.startDate.ifBlank { "—" },
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Estimated maturity",
                    color = TextMuted,
                    fontSize = 11.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.maturityDate.ifBlank { "—" },
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Subtle divider
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(DividerColor)
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Expected Interest Earnings & Total Estimated Maturity Value (Principal + Interest)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column {
                Text(
                    text = "Expected interest",
                    color = TextMuted,
                    fontSize = 11.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (expectedInterestEarnings != null) {
                        "+$currencySymbol${String.format(Locale.US, "%,.2f", expectedInterestEarnings)}"
                    } else {
                        "—"
                    },
                    color = if (expectedInterestEarnings != null) AccentCyan else TextMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Total est. maturity value",
                    color = TextMuted,
                    fontSize = 11.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (totalEstimatedMaturityValue != null) {
                        "$currencySymbol${String.format(Locale.US, "%,.2f", totalEstimatedMaturityValue)}"
                    } else {
                        "$currencySymbol${String.format(Locale.US, "%,.2f", item.amount)}"
                    },
                    color = AccentGreen,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

