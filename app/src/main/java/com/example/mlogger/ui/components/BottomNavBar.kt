package com.example.mlogger.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mlogger.ui.theme.AccentCyan
import com.example.mlogger.ui.theme.CardBackgroundElevated
import com.example.mlogger.ui.theme.CardBorder
import com.example.mlogger.ui.theme.ChipSelectedBackground
import com.example.mlogger.ui.theme.DeepBlack
import com.example.mlogger.ui.theme.MLoggerTheme
import com.example.mlogger.ui.theme.TextGray
import com.example.mlogger.ui.theme.TextSecondary
import com.example.mlogger.ui.theme.TextWhite
import kotlin.math.roundToInt


enum class NavigationTab(val label: String) {
    HOME("Home"),
    ANALYTICS("Analytics"),
    PORTFOLIO("Portfolio")
}

@Composable
fun HomeNavIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(24.dp)) {
        val strokeWidth = 1.8.dp.toPx()
        val radius = 3.2.dp.toPx()

        // Top-left open circle
        drawCircle(
            color = tint,
            radius = radius,
            center = Offset(size.width * 0.28f, size.height * 0.28f),
            style = Stroke(width = strokeWidth)
        )
        // Top-right open circle
        drawCircle(
            color = tint,
            radius = radius,
            center = Offset(size.width * 0.72f, size.height * 0.28f),
            style = Stroke(width = strokeWidth)
        )
        // Bottom-left open circle
        drawCircle(
            color = tint,
            radius = radius,
            center = Offset(size.width * 0.28f, size.height * 0.72f),
            style = Stroke(width = strokeWidth)
        )
        // Bottom-right plus sign
        val plusCenter = Offset(size.width * 0.72f, size.height * 0.72f)
        val plusArm = 4.2.dp.toPx()
        drawLine(
            color = tint,
            start = Offset(plusCenter.x - plusArm, plusCenter.y),
            end = Offset(plusCenter.x + plusArm, plusCenter.y),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(plusCenter.x, plusCenter.y - plusArm),
            end = Offset(plusCenter.x, plusCenter.y + plusArm),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun AnalyticsNavIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height

        // Clean, refined 3-bar analytics chart with perfectly balanced spacing & rounded pill caps
        // Zero overlapping lines or baseline clutter, perfectly weighted with Home and Portfolio
        val barWidth = 2.8.dp.toPx()
        val bottomY = h * 0.82f

        // Bar 1 (Left: ~38% height)
        drawLine(
            color = tint,
            start = Offset(w * 0.24f, bottomY),
            end = Offset(w * 0.24f, h * 0.50f),
            strokeWidth = barWidth,
            cap = StrokeCap.Round
        )

        // Bar 2 (Center peak: ~82% height)
        drawLine(
            color = tint,
            start = Offset(w * 0.50f, bottomY),
            end = Offset(w * 0.50f, h * 0.16f),
            strokeWidth = barWidth,
            cap = StrokeCap.Round
        )

        // Bar 3 (Right: ~60% height)
        drawLine(
            color = tint,
            start = Offset(w * 0.76f, bottomY),
            end = Offset(w * 0.76f, h * 0.33f),
            strokeWidth = barWidth,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun PortfolioNavIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(24.dp)) {
        val strokeWidth = 1.8.dp.toPx()
        val w = size.width
        val h = size.height
        val left = w * 0.16f
        val right = w * 0.84f
        val top = h * 0.18f
        val bottom = h * 0.82f
        val corner = 4.dp.toPx()

        // Outer rounded box
        drawRoundRect(
            color = tint,
            topLeft = Offset(left, top),
            size = Size(right - left, bottom - top),
            cornerRadius = CornerRadius(corner, corner),
            style = Stroke(width = strokeWidth)
        )

        // Hanging bookmark ribbon tag (filled solid)
        val ribbonLeft = w * 0.40f
        val ribbonRight = w * 0.60f
        val ribbonBottom = h * 0.52f
        val ribbonNotch = h * 0.44f

        val ribbonPath = Path().apply {
            moveTo(ribbonLeft, top)
            lineTo(ribbonRight, top)
            lineTo(ribbonRight, ribbonBottom)
            lineTo((ribbonLeft + ribbonRight) / 2f, ribbonNotch)
            lineTo(ribbonLeft, ribbonBottom)
            close()
        }
        drawPath(path = ribbonPath, color = tint)
    }
}

@Composable
fun BottomNavBar(
    selectedTab: NavigationTab,
    onTabSelected: (NavigationTab) -> Unit,
    onAddExpenseClick: () -> Unit,
    modifier: Modifier = Modifier,
    pagerProgress: (() -> Float)? = null
) {
    // Calm, smooth transition speed with FastOutSlowInEasing (zero jitter, zero bouncing)
    val animProgress by animateFloatAsState(
        targetValue = selectedTab.ordinal.toFloat(),
        animationSpec = tween(
            durationMillis = 380,
            easing = FastOutSlowInEasing
        ),
        label = "tabIndicatorProgress"
    )
    val currentProgress: () -> Float = pagerProgress ?: { animProgress }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp, top = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Main Navigation Capsule Bar with distinct elevated background & subtle floating drop shadow
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .height(68.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(Color(0xFF292934))
                    .padding(5.dp)
            ) {
                val totalWidth = this.maxWidth
                val tabCount = NavigationTab.entries.size.coerceAtLeast(1)
                val baseTabWidth = totalWidth / tabCount
                val baseTabWidthPx = with(LocalDensity.current) { baseTabWidth.toPx() }

                // Sliding pill indicator (distinct contrast inside floating pill capsule)
                Box(
                    modifier = Modifier
                        .width(baseTabWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            val progress = currentProgress().coerceIn(0f, (tabCount - 1).toFloat())
                            val offsetFromNearest = progress - progress.roundToInt()
                            val stretchFactor = kotlin.math.sin(kotlin.math.abs(offsetFromNearest) * Math.PI).toFloat()

                            translationX = baseTabWidthPx * progress
                            scaleX = 1f + (0.10f * stretchFactor)
                        }
                        .clip(RoundedCornerShape(percent = 50))
                        .background(Color(0xFF333346))
                )

                // Tab items laid out over the sliding pill
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    NavigationTab.entries.forEach { tab ->
                        val isSelected = tab == selectedTab

                        val tabColor by animateColorAsState(
                            targetValue = if (isSelected) TextWhite else TextGray,
                            animationSpec = tween(
                                durationMillis = 350,
                                easing = FastOutSlowInEasing
                            ),
                            label = "tabColor_${tab.name}"
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(percent = 50))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { onTabSelected(tab) },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.graphicsLayer {
                                    val progress = currentProgress()
                                    val distance = kotlin.math.abs(progress - tab.ordinal)
                                    val ratio = (1f - distance).coerceIn(0f, 1f)
                                    scaleX = 0.96f + (0.06f * ratio)
                                    scaleY = 0.96f + (0.06f * ratio)
                                }
                            ) {
                                when (tab) {
                                    NavigationTab.HOME -> HomeNavIcon(tint = tabColor)
                                    NavigationTab.ANALYTICS -> AnalyticsNavIcon(tint = tabColor)
                                    NavigationTab.PORTFOLIO -> PortfolioNavIcon(tint = tabColor)
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = tab.label,
                                    color = tabColor,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Separate Floating Cyan Action Button with glow/shadow
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .shadow(
                        elevation = 8.dp,
                        shape = CircleShape,
                        ambientColor = AccentCyan,
                        spotColor = AccentCyan
                    )
                    .clip(CircleShape)
                    .background(AccentCyan)
                    .clickable { onAddExpenseClick() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add Expense",
                    tint = DeepBlack,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF15151B)
@Composable
fun BottomNavBarPreview() {
    MLoggerTheme {
        BottomNavBar(
            selectedTab = NavigationTab.HOME,
            onTabSelected = {},
            onAddExpenseClick = {}
        )
    }
}
