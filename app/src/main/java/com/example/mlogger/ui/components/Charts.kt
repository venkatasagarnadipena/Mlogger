package com.example.mlogger.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.mlogger.data.AppDataRepository
import com.example.mlogger.data.CurrencyFormatter
import com.example.mlogger.data.DaySpending
import com.example.mlogger.data.ExpenseCategory
import com.example.mlogger.data.InvestmentType
import com.example.mlogger.data.QuarterSpending
import com.example.mlogger.data.SubcategoryTooltipEntry
import com.example.mlogger.ui.theme.AccentCyan
import com.example.mlogger.ui.theme.AccentGreen
import com.example.mlogger.ui.theme.AccentOrange
import com.example.mlogger.ui.theme.AccentPink
import com.example.mlogger.ui.theme.AccentPurple
import com.example.mlogger.ui.theme.CardBackgroundElevated
import com.example.mlogger.ui.theme.CardBackgroundHighlight
import com.example.mlogger.ui.theme.DividerColor
import com.example.mlogger.ui.theme.PopupCardSelectedBackground
import com.example.mlogger.ui.theme.TextMuted
import com.example.mlogger.ui.theme.TextSecondary
import com.example.mlogger.ui.theme.TextWhite
import java.util.Locale

@Composable
private fun ChartTooltipPopup(
    onDismiss: () -> Unit,
    offsetYDp: Int = -8,
    content: @Composable ColumnScope.() -> Unit
) {
    val offsetYPx = with(LocalDensity.current) { offsetYDp.dp.roundToPx() }
    Popup(
        alignment = Alignment.TopCenter,
        offset = IntOffset(0, offsetYPx),
        onDismissRequest = onDismiss,
        properties = PopupProperties(
            focusable = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 148.dp, max = 236.dp)
                .heightIn(max = 220.dp)
                .shadow(10.dp, RoundedCornerShape(10.dp))
                .clip(RoundedCornerShape(10.dp))
                .background(CardBackgroundElevated)
                .border(1.dp, AccentCyan.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
            content = content
        )
    }
}

@Composable
fun WeeklyBarChart(
    days: List<DaySpending>,
    modifier: Modifier = Modifier,
    maxAmount: Double = 60.0,
    subcategoryBreakdowns: Map<String, List<SubcategoryTooltipEntry>> = emptyMap()
) {
    val effectiveMax = maxOf(maxAmount, 10.0)
    var selectedDayIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(days) {
        selectedDayIndex = null
    }

    val currencySymbol = AppDataRepository.currencySymbol
    val currencyCode = AppDataRepository.currencyCode

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(140.dp)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        days.forEachIndexed { index, day ->
            val dayTotal = day.essentials + day.desires + day.miscellaneous + day.investments
            val barRatio = (dayTotal / effectiveMax).coerceIn(0.0, 1.0).toFloat()
            val isSelected = selectedDayIndex == index

            val animHeight by animateFloatAsState(
                targetValue = barRatio,
                animationSpec = tween(600),
                label = "weeklyDayBarHeight"
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        selectedDayIndex = if (isSelected) null else index
                    }
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                    modifier = Modifier
                        .fillMaxWidth()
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
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(
                                                1.5.dp,
                                                TextWhite.copy(alpha = 0.85f),
                                                RoundedCornerShape(4.dp)
                                            )
                                        } else Modifier
                                    )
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
                                    .height(if (isSelected) 4.dp else 2.dp)
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(if (isSelected) AccentCyan else DividerColor)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = day.dayLabel,
                        color = if (isSelected) AccentCyan else if (dayTotal > 0) TextWhite else TextMuted,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected || dayTotal > 0) FontWeight.SemiBold else FontWeight.Normal
                    )
                }

                if (isSelected) {
                    ChartTooltipPopup(
                        onDismiss = { selectedDayIndex = null },
                        offsetYDp = -12
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = day.dayLabel,
                                color = AccentCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = CurrencyFormatter.formatAmount(dayTotal, currencySymbol, currencyCode = currencyCode),
                                color = TextWhite,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        val daySubcategories = subcategoryBreakdowns[day.dayLabel].orEmpty()
                        if (dayTotal > 0.0 && daySubcategories.isNotEmpty()) {
                            HorizontalDivider(
                                color = DividerColor.copy(alpha = 0.6f),
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                            daySubcategories.forEach { sub ->
                                TooltipBreakdownLine(sub.name, sub.amount, sub.category.color, currencySymbol, currencyCode)
                            }
                        } else if (dayTotal > 0.0) {
                            Text(
                                text = "No subcategory details",
                                color = TextMuted,
                                fontSize = 10.sp
                            )
                        } else {
                            Text(
                                text = "No spending recorded",
                                color = TextMuted,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TooltipBreakdownLine(
    label: String,
    amount: Double,
    dotColor: Color,
    currencySymbol: String,
    currencyCode: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CategoryDot(color = dotColor, size = 6.dp)
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                color = TextSecondary,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = CurrencyFormatter.formatAmount(amount, currencySymbol, currencyCode = currencyCode),
            color = TextWhite,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun MonthlyCategoryChart(
    essentialsAmount: Double,
    desiresAmount: Double,
    miscellaneousAmount: Double = 0.0,
    investmentsAmount: Double = 0.0,
    subtitle: String = "${AppDataRepository.currencyCode} by spending & investments",
    modifier: Modifier = Modifier,
    subcategoryBreakdowns: Map<ExpenseCategory, List<Pair<String, Double>>> = emptyMap()
) {
    val maxCat = maxOf(essentialsAmount, desiresAmount, miscellaneousAmount, investmentsAmount, 10.0)
    val totalAll = essentialsAmount + desiresAmount + miscellaneousAmount + investmentsAmount

    var selectedCategoryIndex by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(essentialsAmount, desiresAmount, miscellaneousAmount, investmentsAmount, subtitle) {
        selectedCategoryIndex = null
    }

    val essRatio = (essentialsAmount / maxCat).coerceIn(0.0, 1.0).toFloat()
    val desRatio = (desiresAmount / maxCat).coerceIn(0.0, 1.0).toFloat()
    val miscRatio = (miscellaneousAmount / maxCat).coerceIn(0.0, 1.0).toFloat()
    val invRatio = (investmentsAmount / maxCat).coerceIn(0.0, 1.0).toFloat()

    val animEss by animateFloatAsState(targetValue = essRatio, animationSpec = tween(600), label = "mEss")
    val animDes by animateFloatAsState(targetValue = desRatio, animationSpec = tween(600), label = "mDes")
    val animMisc by animateFloatAsState(targetValue = miscRatio, animationSpec = tween(600), label = "mMisc")
    val animInv by animateFloatAsState(targetValue = invRatio, animationSpec = tween(600), label = "mInv")

    val categories = listOf(
        ExpenseCategory.ESSENTIALS to Triple("Essentials", essentialsAmount, AccentOrange to animEss),
        ExpenseCategory.DESIRES to Triple("Desires", desiresAmount, AccentPink to animDes),
        ExpenseCategory.MISCELLANEOUS to Triple("Misc", miscellaneousAmount, AccentPurple to animMisc),
        ExpenseCategory.INVESTMENTS to Triple("Investments", investmentsAmount, AccentCyan to animInv)
    )

    val currencySymbol = AppDataRepository.currencySymbol
    val currencyCode = AppDataRepository.currencyCode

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
            Text(
                text = "Tap bar for exact value",
                color = TextMuted,
                fontSize = 10.sp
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
            categories.forEachIndexed { index, (category, entry) ->
                val (name, amount, styling) = entry
                val (color, anim) = styling
                val isSelected = selectedCategoryIndex == index

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            selectedCategoryIndex = if (isSelected) null else index
                        }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text(
                            text = CurrencyFormatter.formatAmount(
                                amount = amount,
                                currencySymbol = currencySymbol,
                                decimals = 0,
                                currencyCode = currencyCode
                            ),
                            color = if (isSelected) color else if (amount > 0) TextWhite else TextMuted,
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
                                .then(
                                    if (isSelected) {
                                        Modifier.border(
                                            1.5.dp,
                                            TextWhite.copy(alpha = 0.85f),
                                            RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)
                                        )
                                    } else Modifier
                                )
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = name,
                            color = if (isSelected) TextWhite else TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }

                    if (isSelected) {
                        val sharePct = if (totalAll > 0.0) (amount / totalAll * 100.0) else 0.0
                        val subItems = subcategoryBreakdowns[category].orEmpty()
                        ChartTooltipPopup(
                            onDismiss = { selectedCategoryIndex = null },
                            offsetYDp = -10
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CategoryDot(color = color, size = 7.dp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = name,
                                        color = TextWhite,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${String.format(Locale.US, "%.1f", sharePct)}%",
                                    color = color,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = CurrencyFormatter.formatAmount(
                                    amount = amount,
                                    currencySymbol = currencySymbol,
                                    currencyCode = currencyCode
                                ),
                                color = color,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (subItems.isNotEmpty()) {
                                HorizontalDivider(
                                    color = DividerColor.copy(alpha = 0.6f),
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                                subItems.forEach { (subName, subAmount) ->
                                    TooltipBreakdownLine(subName, subAmount, color, currencySymbol, currencyCode)
                                }
                            } else {
                                Text(
                                    text = if (amount > 0.0) "No subcategories recorded" else "No activity recorded",
                                    color = TextMuted,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun YearlyQuarterlyChart(
    quarters: List<QuarterSpending>,
    modifier: Modifier = Modifier,
    maxQuarterAmount: Double = 1200.0,
    subcategoryBreakdowns: Map<String, List<SubcategoryTooltipEntry>> = emptyMap()
) {
    val effectiveMax = maxOf(maxQuarterAmount, 10.0)
    var selectedQuarterIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(quarters) {
        selectedQuarterIndex = null
    }

    val currencySymbol = AppDataRepository.currencySymbol
    val currencyCode = AppDataRepository.currencyCode

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            quarters.forEachIndexed { index, quarter ->
                val totalQuarter = quarter.amount + quarter.investments
                val ratio = (totalQuarter / effectiveMax).coerceIn(0.0, 1.0).toFloat()
                val isSelected = selectedQuarterIndex == index
                val animHeight by animateFloatAsState(
                    targetValue = ratio,
                    animationSpec = tween(600),
                    label = "quarterBar"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            selectedQuarterIndex = if (isSelected) null else index
                        }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                    ) {
                        Text(
                            text = CurrencyFormatter.formatAmount(
                                amount = totalQuarter,
                                currencySymbol = currencySymbol,
                                decimals = 0,
                                currencyCode = currencyCode
                            ),
                            color = if (isSelected) AccentCyan else if (totalQuarter > 0) TextWhite else TextMuted,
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
                                        .then(
                                            if (isSelected) {
                                                Modifier.border(
                                                    1.5.dp,
                                                    TextWhite.copy(alpha = 0.85f),
                                                    RoundedCornerShape(4.dp)
                                                )
                                            } else Modifier
                                        )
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
                                        .height(if (isSelected) 4.dp else 2.dp)
                                        .clip(RoundedCornerShape(1.dp))
                                        .background(if (isSelected) AccentCyan else DividerColor)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = quarter.quarterLabel,
                            color = if (isSelected) AccentCyan else TextMuted,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }

                    if (isSelected) {
                        ChartTooltipPopup(
                            onDismiss = { selectedQuarterIndex = null },
                            offsetYDp = -10
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = quarter.quarterLabel,
                                    color = AccentCyan,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = CurrencyFormatter.formatAmount(totalQuarter, currencySymbol, currencyCode = currencyCode),
                                    color = TextWhite,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            val quarterSubcategories = subcategoryBreakdowns[quarter.quarterLabel].orEmpty()
                            if (totalQuarter > 0.0 && quarterSubcategories.isNotEmpty()) {
                                HorizontalDivider(
                                    color = DividerColor.copy(alpha = 0.6f),
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                                quarterSubcategories.forEach { sub ->
                                    TooltipBreakdownLine(sub.name, sub.amount, sub.category.color, currencySymbol, currencyCode)
                                }
                            } else if (totalQuarter > 0.0) {
                                Text(
                                    text = "No subcategory details",
                                    color = TextMuted,
                                    fontSize = 10.sp
                                )
                            } else {
                                Text(
                                    text = "No activity in quarter",
                                    color = TextMuted,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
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
    var selectedType by remember { mutableStateOf<InvestmentType?>(null) }
    LaunchedEffect(items, totalInvested) {
        if (selectedType != null && items.none { it.type == selectedType }) {
            selectedType = null
        }
    }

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
            val selectedBreakdown = items.firstOrNull { it.type == selectedType }

            AnimatedVisibility(
                visible = selectedBreakdown != null,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(150))
            ) {
                if (selectedBreakdown != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CardBackgroundElevated)
                            .border(1.dp, selectedBreakdown.type.color.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            .clickable { selectedType = null }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(selectedBreakdown.type.color)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = selectedBreakdown.type.displayName,
                                color = TextWhite,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "${CurrencyFormatter.formatAmount(selectedBreakdown.totalAmount, currencySymbol)} (${String.format(Locale.US, "%.1f", selectedBreakdown.percentage)}%)",
                            color = selectedBreakdown.type.color,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Horizontal Multi-Segment Proportional Distribution Bar (interactive segments)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(CardBackgroundHighlight)
            ) {
                items.forEach { breakdown ->
                    if (breakdown.percentage > 0f) {
                        val isSegSelected = selectedType == breakdown.type
                        Box(
                            modifier = Modifier
                                .weight(breakdown.percentage)
                                .fillMaxHeight()
                                .background(
                                    if (selectedType == null || isSegSelected) breakdown.type.color
                                    else breakdown.type.color.copy(alpha = 0.4f)
                                )
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    selectedType = if (isSegSelected) null else breakdown.type
                                }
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
                    val isRowSelected = selectedType == breakdown.type
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isRowSelected) PopupCardSelectedBackground
                                else CardBackgroundHighlight.copy(alpha = 0.5f)
                            )
                            .then(
                                if (isRowSelected) {
                                    Modifier.border(
                                        1.dp,
                                        breakdown.type.color.copy(alpha = 0.55f),
                                        RoundedCornerShape(8.dp)
                                    )
                                } else Modifier
                            )
                            .clickable {
                                selectedType = if (isRowSelected) null else breakdown.type
                            }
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
                                fontWeight = if (isRowSelected) FontWeight.Bold else FontWeight.Medium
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
    modifier: Modifier = Modifier,
    spentSubcategories: List<SubcategoryTooltipEntry> = emptyList(),
    investedSubcategories: List<Pair<String, Double>> = emptyList()
) {
    val total = (spentAmount + investedAmount).coerceAtLeast(1.0)
    val spentPct = if (spentAmount + investedAmount > 0.0) ((spentAmount / total) * 100).toFloat() else 0f
    val investedPct = if (spentAmount + investedAmount > 0.0) ((investedAmount / total) * 100).toFloat() else 0f

    var selectedSide by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(spentAmount, investedAmount) {
        selectedSide = null
    }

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

        AnimatedVisibility(
            visible = selectedSide != null,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150))
        ) {
            val side = selectedSide
            if (side != null) {
                val label = if (side == 0) "Spent Money" else "Investments"
                val amount = if (side == 0) spentAmount else investedAmount
                val pct = if (side == 0) spentPct else investedPct
                val accent = if (side == 0) AccentOrange else AccentCyan
                val currencyCode = AppDataRepository.currencyCode
                val tooltipSubItems: List<SubcategoryTooltipEntry> = if (side == 0) {
                    spentSubcategories
                } else {
                    investedSubcategories.map { (name, amt) ->
                        SubcategoryTooltipEntry(name, amt, ExpenseCategory.INVESTMENTS)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(CardBackgroundElevated)
                        .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .clickable { selectedSide = null }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CategoryDot(color = accent, size = 7.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = label, color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "${CurrencyFormatter.formatAmount(amount, currencySymbol, currencyCode = currencyCode)} (${String.format(Locale.US, "%.1f", pct)}%)",
                            color = accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (tooltipSubItems.isNotEmpty()) {
                        HorizontalDivider(
                            color = DividerColor.copy(alpha = 0.6f),
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                        tooltipSubItems.forEach { sub ->
                            TooltipBreakdownLine(sub.name, sub.amount, sub.category.color, currencySymbol, currencyCode)
                        }
                    } else if (amount <= 0.0) {
                        Text(
                            text = "No activity recorded",
                            color = TextMuted,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }

        // Dual Proportional Ratio Bar (tappable segments)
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
                        .background(
                            if (selectedSide == null || selectedSide == 0) AccentOrange
                            else AccentOrange.copy(alpha = 0.4f)
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            selectedSide = if (selectedSide == 0) null else 0
                        }
                )
            }
            if (investedAmount > 0.0) {
                Box(
                    modifier = Modifier
                        .weight(investedPct.coerceAtLeast(0.01f))
                        .fillMaxHeight()
                        .background(
                            if (selectedSide == null || selectedSide == 1) AccentCyan
                            else AccentCyan.copy(alpha = 0.4f)
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            selectedSide = if (selectedSide == 1) null else 1
                        }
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
                    .background(if (selectedSide == 0) PopupCardSelectedBackground else CardBackgroundHighlight)
                    .then(
                        if (selectedSide == 0) Modifier.border(1.dp, AccentOrange.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        else Modifier
                    )
                    .clickable { selectedSide = if (selectedSide == 0) null else 0 }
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
                    .background(if (selectedSide == 1) PopupCardSelectedBackground else CardBackgroundHighlight)
                    .then(
                        if (selectedSide == 1) Modifier.border(1.dp, AccentCyan.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        else Modifier
                    )
                    .clickable { selectedSide = if (selectedSide == 1) null else 1 }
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
