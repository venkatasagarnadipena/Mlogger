package com.example.mlogger.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mlogger.data.AppDataRepository
import com.example.mlogger.data.CurrencyFormatter
import com.example.mlogger.data.DaySpending
import com.example.mlogger.data.InvestmentType
import com.example.mlogger.data.QuarterSpending
import com.example.mlogger.ui.theme.AccentCyan
import com.example.mlogger.ui.theme.AccentGreen
import com.example.mlogger.ui.theme.AccentOrange
import com.example.mlogger.ui.theme.AccentPink
import com.example.mlogger.ui.theme.AccentPurple
import com.example.mlogger.ui.theme.CardBackground
import com.example.mlogger.ui.theme.CardBackgroundHighlight
import com.example.mlogger.ui.theme.DividerColor
import com.example.mlogger.ui.theme.TextMuted
import com.example.mlogger.ui.theme.TextSecondary
import com.example.mlogger.ui.theme.TextWhite
import java.util.Locale

@Composable
fun WeeklyBarChart(
    days: List<DaySpending>,
    modifier: Modifier = Modifier,
    maxAmount: Double = 60.0
) {
    val effectiveMax = maxOf(maxAmount, 10.0)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(140.dp)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        days.forEach { day ->
            val dayTotal = day.essentials + day.desires + day.miscellaneous + day.investments
            val barRatio = (dayTotal / effectiveMax).coerceIn(0.0, 1.0).toFloat()

            val animHeight by animateFloatAsState(
                targetValue = barRatio,
                animationSpec = tween(600),
                label = "weeklyDayBarHeight"
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    if (dayTotal > 0.0) {
                        val barHeightDp = (animHeight * 85).coerceAtLeast(4f).dp
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                            modifier = Modifier
                                .width(22.dp)
                                .height(barHeightDp)
                                .clip(RoundedCornerShape(4.dp))
                        ) {
                            if (day.investments > 0) {
                                Box(
                                    modifier = Modifier
                                        .weight((day.investments / dayTotal).toFloat())
                                        .fillMaxWidth()
                                        .background(AccentCyan)
                                )
                            }
                            if (day.miscellaneous > 0) {
                                Box(
                                    modifier = Modifier
                                        .weight((day.miscellaneous / dayTotal).toFloat())
                                        .fillMaxWidth()
                                        .background(AccentPurple)
                                )
                            }
                            if (day.desires > 0) {
                                Box(
                                    modifier = Modifier
                                        .weight((day.desires / dayTotal).toFloat())
                                        .fillMaxWidth()
                                        .background(AccentPink)
                                )
                            }
                            if (day.essentials > 0) {
                                Box(
                                    modifier = Modifier
                                        .weight((day.essentials / dayTotal).toFloat())
                                        .fillMaxWidth()
                                        .background(AccentOrange)
                                )
                            }
                        }
                    } else {
                        // Subtle baseline indicator for zero activity
                        Box(
                            modifier = Modifier
                                .width(18.dp)
                                .height(2.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(DividerColor)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = day.dayLabel,
                    color = if (dayTotal > 0) TextWhite else TextMuted,
                    fontSize = 11.sp,
                    fontWeight = if (dayTotal > 0) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
fun MonthlyCategoryChart(
    essentialsAmount: Double,
    desiresAmount: Double,
    miscellaneousAmount: Double = 0.0,
    investmentsAmount: Double = 0.0,
    subtitle: String = "${AppDataRepository.currencyCode} by spending & investments",
    modifier: Modifier = Modifier
) {
    val maxCat = maxOf(essentialsAmount, desiresAmount, miscellaneousAmount, investmentsAmount, 10.0)

    val essRatio = (essentialsAmount / maxCat).coerceIn(0.0, 1.0).toFloat()
    val desRatio = (desiresAmount / maxCat).coerceIn(0.0, 1.0).toFloat()
    val miscRatio = (miscellaneousAmount / maxCat).coerceIn(0.0, 1.0).toFloat()
    val invRatio = (investmentsAmount / maxCat).coerceIn(0.0, 1.0).toFloat()

    val animEss by animateFloatAsState(targetValue = essRatio, animationSpec = tween(600), label = "mEss")
    val animDes by animateFloatAsState(targetValue = desRatio, animationSpec = tween(600), label = "mDes")
    val animMisc by animateFloatAsState(targetValue = miscRatio, animationSpec = tween(600), label = "mMisc")
    val animInv by animateFloatAsState(targetValue = invRatio, animationSpec = tween(600), label = "mInv")

    val categories = listOf(
        Triple("Essentials", essentialsAmount, AccentOrange to animEss),
        Triple("Desires", desiresAmount, AccentPink to animDes),
        Triple("Misc", miscellaneousAmount, AccentPurple to animMisc),
        Triple("Investments", investmentsAmount, AccentCyan to animInv)
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 12.sp
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            categories.forEach { (name, amount, styling) ->
                val (color, anim) = styling
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Text(
                        text = CurrencyFormatter.formatAmount(
                            amount = amount,
                            currencySymbol = AppDataRepository.currencySymbol,
                            decimals = 0,
                            currencyCode = AppDataRepository.currencyCode
                        ),
                        color = if (amount > 0) TextWhite else TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .height((anim * 75).coerceAtLeast(3f).dp)
                            .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                            .background(if (amount > 0) color else DividerColor)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = name,
                        color = TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun YearlyQuarterlyChart(
    quarters: List<QuarterSpending>,
    modifier: Modifier = Modifier,
    maxQuarterAmount: Double = 1200.0
) {
    val effectiveMax = maxOf(maxQuarterAmount, 10.0)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            quarters.forEach { quarter ->
                val totalQuarter = quarter.amount + quarter.investments
                val ratio = (totalQuarter / effectiveMax).coerceIn(0.0, 1.0).toFloat()
                val animHeight by animateFloatAsState(
                    targetValue = ratio,
                    animationSpec = tween(600),
                    label = "quarterBar"
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Text(
                        text = CurrencyFormatter.formatAmount(
                            amount = totalQuarter,
                            currencySymbol = AppDataRepository.currencySymbol,
                            decimals = 0,
                            currencyCode = AppDataRepository.currencyCode
                        ),
                        color = if (totalQuarter > 0) TextWhite else TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        if (totalQuarter > 0.0) {
                            val barHeightDp = (animHeight * 75).coerceAtLeast(4f).dp
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                                modifier = Modifier
                                    .width(32.dp)
                                    .height(barHeightDp)
                                    .clip(RoundedCornerShape(4.dp))
                            ) {
                                if (quarter.investments > 0) {
                                    Box(
                                        modifier = Modifier
                                            .weight((quarter.investments / totalQuarter).toFloat())
                                            .fillMaxWidth()
                                            .background(AccentCyan)
                                    )
                                }
                                if (quarter.amount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .weight((quarter.amount / totalQuarter).toFloat())
                                            .fillMaxWidth()
                                            .background(AccentOrange)
                                    )
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .width(26.dp)
                                    .height(2.dp)
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(DividerColor)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = quarter.quarterLabel,
                        color = TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

data class InvestmentTypeBreakdown(
    val type: InvestmentType,
    val totalAmount: Double,
    val percentage: Float
)

/**
 * Visual breakdown of the user's investment portfolio across different investment types
 * (Stocks, Mutual Funds, Fixed Deposits, Crypto, Bonds, Other).
 */
@Composable
fun InvestmentsDistributionChart(
    items: List<InvestmentTypeBreakdown>,
    totalInvested: Double,
    currencySymbol: String,
    title: String = "Investments Portfolio by Type",
    subtitle: String = "Distribution across assets & wealth instruments",
    expectedReturns: Double = 0.0,
    averageReturnRate: Double = 0.0,
    activeAssetsCount: Int = 0,
    modifier: Modifier = Modifier
) {
    CardContainer(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 18.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = title,
                    color = TextWhite,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }
            Text(
                text = CurrencyFormatter.formatAmount(totalInvested, currencySymbol),
                color = AccentCyan,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (totalInvested > 0.0 && (expectedReturns > 0.0 || activeAssetsCount > 0)) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(CardBackgroundHighlight)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (activeAssetsCount > 0) {
                    Text(
                        text = "$activeAssetsCount active asset${if (activeAssetsCount > 1) "s" else ""}",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
                if (expectedReturns > 0.0) {
                    Text(
                        text = "Projected gain: +${CurrencyFormatter.formatAmount(expectedReturns, currencySymbol, decimals = 0)}${if (averageReturnRate > 0) " (${String.format(Locale.US, "%.1f", averageReturnRate)}% avg)" else ""}",
                        color = AccentGreen,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (items.isEmpty() || totalInvested <= 0.0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(CardBackgroundHighlight)
                    .padding(vertical = 18.dp, horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No investments recorded yet. Add Fixed Deposits, Stocks, or Funds from the Portfolio tab.",
                    color = TextMuted,
                    fontSize = 12.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        } else {
            // Horizontal Multi-Segment Proportional Distribution Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(CardBackgroundHighlight)
            ) {
                items.forEach { breakdown ->
                    if (breakdown.percentage > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(breakdown.percentage)
                                .fillMaxHeight()
                                .background(breakdown.type.color)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Breakdown Rows for Each Investment Type
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items.forEach { breakdown ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(CardBackgroundHighlight.copy(alpha = 0.5f))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(breakdown.type.color)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = breakdown.type.displayName,
                                color = TextWhite,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${String.format(Locale.US, "%.1f", breakdown.percentage)}%",
                                color = TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = CurrencyFormatter.formatAmount(breakdown.totalAmount, currencySymbol),
                                color = TextWhite,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Comparative Overview Chart: Spent Money (Consumption) vs. Investments (Wealth Allocation).
 */
@Composable
fun SpentVsInvestedOverviewCard(
    spentAmount: Double,
    investedAmount: Double,
    currencySymbol: String,
    title: String = "Money Allocation Overview",
    subtitle: String = "Spent on Consumption vs. Invested in Wealth",
    modifier: Modifier = Modifier
) {
    val total = (spentAmount + investedAmount).coerceAtLeast(1.0)
    val spentPct = ((spentAmount / total) * 100).toFloat()
    val investedPct = ((investedAmount / total) * 100).toFloat()

    CardContainer(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 18.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = title,
                    color = TextWhite,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }
            Text(
                text = CurrencyFormatter.formatAmount(spentAmount + investedAmount, currencySymbol),
                color = TextWhite,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Dual Proportional Ratio Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(CardBackgroundHighlight)
        ) {
            if (spentAmount > 0.0) {
                Box(
                    modifier = Modifier
                        .weight(spentPct.coerceAtLeast(0.01f))
                        .fillMaxHeight()
                        .background(AccentOrange)
                )
            }
            if (investedAmount > 0.0) {
                Box(
                    modifier = Modifier
                        .weight(investedPct.coerceAtLeast(0.01f))
                        .fillMaxHeight()
                        .background(AccentCyan)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Two Side-by-Side Stat Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Spent Money Card
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(CardBackgroundHighlight)
                    .padding(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(AccentOrange))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Spent Money",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = CurrencyFormatter.formatAmount(spentAmount, currencySymbol),
                    color = TextWhite,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${String.format(Locale.US, "%.1f", spentPct)}% of total capital",
                    color = TextMuted,
                    fontSize = 10.sp
                )
            }

            // Invested Money Card
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(CardBackgroundHighlight)
                    .padding(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(AccentCyan))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Investments",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = CurrencyFormatter.formatAmount(investedAmount, currencySymbol),
                    color = AccentCyan,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${String.format(Locale.US, "%.1f", investedPct)}% of total capital",
                    color = TextMuted,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
fun BudgetPaceRow(
    categoryName: String,
    amount: Double,
    maxAmount: Double,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    val progress = (amount / maxAmount).coerceIn(0.0, 1.0).toFloat()
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(500),
        label = "paceProgress"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryDot(color = barColor)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = categoryName,
            color = TextWhite,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(90.dp)
        )

        Spacer(modifier = Modifier.width(12.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(CardBackgroundHighlight)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(barColor)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = CurrencyFormatter.formatAmount(
                amount = amount,
                currencySymbol = AppDataRepository.currencySymbol,
                currencyCode = AppDataRepository.currencyCode
            ),
            color = TextWhite,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
