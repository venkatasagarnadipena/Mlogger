package com.example.mlogger.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mlogger.data.ExpenseCategory
import com.example.mlogger.ui.theme.AccentCyan
import com.example.mlogger.ui.theme.AccentOrange
import com.example.mlogger.ui.theme.AccentPink
import com.example.mlogger.ui.theme.CardBackground
import com.example.mlogger.ui.theme.CardBackgroundElevated
import com.example.mlogger.ui.theme.CardBackgroundHighlight
import com.example.mlogger.ui.theme.CardBorder
import com.example.mlogger.ui.theme.ChipBackground
import com.example.mlogger.ui.theme.ChipSelectedBackground
import com.example.mlogger.ui.theme.DarkBackground
import com.example.mlogger.ui.theme.DeepBlack
import com.example.mlogger.ui.theme.DeleteRed
import com.example.mlogger.ui.theme.InputBorder
import com.example.mlogger.ui.theme.InputBorderFocused
import com.example.mlogger.ui.theme.InputBackground
import com.example.mlogger.ui.theme.PopupCardSelectedBackground
import com.example.mlogger.ui.theme.PopupCardSelectedBorder
import com.example.mlogger.ui.theme.TextDisabled
import com.example.mlogger.ui.theme.TextMuted
import com.example.mlogger.ui.theme.TextSecondary
import com.example.mlogger.ui.theme.TextWhite

@Composable
fun CardContainer(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    backgroundColor: Color = CardBackground,
    borderColor: Color = Color.Transparent,
    borderWidth: Dp = 0.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(backgroundColor)
            .then(
                if (borderWidth > 0.dp && borderColor != Color.Transparent) {
                    Modifier.border(borderWidth, borderColor, RoundedCornerShape(cornerRadius))
                } else Modifier
            )
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun CategoryDot(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 6.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun StatusBadge(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = TextSecondary,
    borderColor: Color = Color.Transparent,
    backgroundColor: Color = CardBackgroundElevated
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(100.dp))
            .background(backgroundColor)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
    }
}

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onBackClick: (() -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBackClick != null) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(CardBackground)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextWhite,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextWhite,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 12.sp
            )
        }

        if (trailingContent != null) {
            trailingContent()
        }
    }
}

@Composable
fun UserHomeHeader(
    userName: String,
    modifier: Modifier = Modifier,
    onAvatarClick: () -> Unit = {},
    onSmartImportClick: () -> Unit = {},
    onBackupClick: () -> Unit = {},
    pendingImportCount: Int = 0
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(CardBackground)
                    .clickable { onAvatarClick() },
                contentAlignment = Alignment.Center
            ) {
                GenderNeutralAvatar(
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.clickable { onAvatarClick() }
            ) {
                Text(
                    text = "Welcome back,",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                Text(
                    text = userName,
                    color = TextWhite,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Two separate icons beside user name: Smart Import & Data Backup
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val hasPending = pendingImportCount > 0

            // The reminder animation is active IF AND ONLY IF there are pending transactions
            val iconScale: Float
            val iconRotation: Float
            if (hasPending) {
                val infiniteTransition = rememberInfiniteTransition(label = "smartImportReminderHighlight")
                val animatedScale by infiniteTransition.animateFloat(
                    initialValue = 0.90f,
                    targetValue = 1.12f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1000, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "smartImportScale"
                )
                val animatedRotation by infiniteTransition.animateFloat(
                    initialValue = -12f,
                    targetValue = 12f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1000, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "smartImportRotate"
                )
                iconScale = animatedScale
                iconRotation = animatedRotation
            } else {
                iconScale = 1f
                iconRotation = 0f
            }

            // Smart Import icon button with unclipped high-visibility badge & dynamic reminder animation
            Box(
                modifier = Modifier.size(46.dp),
                contentAlignment = Alignment.Center
            ) {
                // Main Button Circle
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(if (hasPending) PopupCardSelectedBackground else CardBackgroundHighlight)
                        .clickable { onSmartImportClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "Smart Import",
                        tint = TextWhite,
                        modifier = Modifier
                            .size(20.dp)
                            .then(
                                if (hasPending) {
                                    Modifier.graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                        rotationZ = iconRotation
                                    }
                                } else Modifier
                            )
                    )
                }

                // High-visibility badge with AccentOrange background
                if (hasPending) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 1.dp, y = (-1).dp)
                            .size(19.dp)
                            .graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            }
                            .clip(CircleShape)
                            .background(AccentOrange),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (pendingImportCount > 9) "9+" else pendingImportCount.toString(),
                            color = TextWhite,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Data Backup icon button
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(CardBackgroundHighlight)
                    .clickable { onBackupClick() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Backup,
                    contentDescription = "Data Backup",
                    tint = TextWhite,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun GenderNeutralAvatar(
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Background circle gradient
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF243B4A),
                    Color(0xFF141C24)
                ),
                center = Offset(w * 0.4f, h * 0.35f),
                radius = w * 0.7f
            )
        )

        // Subtly colored collar / clothes (modern cyan hoodie / tee)
        val clothesPath = Path().apply {
            moveTo(w * 0.12f, h)
            cubicTo(
                w * 0.18f, h * 0.70f,
                w * 0.82f, h * 0.70f,
                w * 0.88f, h
            )
            close()
        }
        drawPath(
            path = clothesPath,
            brush = Brush.linearGradient(
                colors = listOf(AccentCyan, Color(0xFF0288D1))
            )
        )

        // Crew neck collar
        drawArc(
            color = Color(0xFF007593),
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.37f, h * 0.67f),
            size = Size(w * 0.26f, h * 0.12f),
            style = Stroke(width = w * 0.04f, cap = StrokeCap.Round)
        )

        // Neck
        drawRoundRect(
            color = Color(0xFFE2B795),
            topLeft = Offset(w * 0.42f, h * 0.56f),
            size = Size(w * 0.16f, h * 0.16f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
        )

        // Head
        drawOval(
            color = Color(0xFFF6CEAC),
            topLeft = Offset(w * 0.27f, h * 0.20f),
            size = Size(w * 0.46f, h * 0.48f)
        )

        // Hair (gender-neutral modern styled cut)
        val hairPath = Path().apply {
            moveTo(w * 0.25f, h * 0.42f)
            cubicTo(w * 0.20f, h * 0.16f, w * 0.55f, h * 0.10f, w * 0.75f, h * 0.24f)
            cubicTo(w * 0.78f, h * 0.32f, w * 0.76f, h * 0.45f, w * 0.72f, h * 0.45f)
            cubicTo(w * 0.68f, h * 0.32f, w * 0.58f, h * 0.25f, w * 0.45f, h * 0.27f)
            cubicTo(w * 0.37f, h * 0.28f, w * 0.31f, h * 0.35f, w * 0.25f, h * 0.42f)
            close()
        }
        drawPath(
            path = hairPath,
            color = Color(0xFF2C3240)
        )

        // Eyes (friendly smiling eye arcs)
        drawArc(
            color = Color(0xFF4A3B32),
            startAngle = 190f,
            sweepAngle = 160f,
            useCenter = false,
            topLeft = Offset(w * 0.36f, h * 0.40f),
            size = Size(w * 0.09f, h * 0.06f),
            style = Stroke(width = w * 0.035f, cap = StrokeCap.Round)
        )
        drawArc(
            color = Color(0xFF4A3B32),
            startAngle = 190f,
            sweepAngle = 160f,
            useCenter = false,
            topLeft = Offset(w * 0.55f, h * 0.40f),
            size = Size(w * 0.09f, h * 0.06f),
            style = Stroke(width = w * 0.035f, cap = StrokeCap.Round)
        )

        // Cute subtle blush
        drawCircle(
            color = Color(0xFFFF8A80).copy(alpha = 0.45f),
            radius = w * 0.045f,
            center = Offset(w * 0.35f, h * 0.48f)
        )
        drawCircle(
            color = Color(0xFFFF8A80).copy(alpha = 0.45f),
            radius = w * 0.045f,
            center = Offset(w * 0.65f, h * 0.48f)
        )

        // Friendly smile
        drawArc(
            color = Color(0xFF6E5545),
            startAngle = 20f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(w * 0.43f, h * 0.48f),
            size = Size(w * 0.14f, h * 0.09f),
            style = Stroke(width = w * 0.035f, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun SegmentedTabs(
    items: List<String>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val animProgress by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = tween(
            durationMillis = 380,
            easing = FastOutSlowInEasing
        ),
        label = "segmentedTabsIndicator"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(CardBackground)
            .padding(4.dp)
    ) {
        val totalWidth = this.maxWidth
        val count = items.size.coerceAtLeast(1)
        val baseItemWidth = totalWidth / count
        val baseItemWidthPx = with(LocalDensity.current) { baseItemWidth.toPx() }

        // Sliding indicator pill (clean, borderless ChipSelectedBackground)
        Box(
            modifier = Modifier
                .width(baseItemWidth)
                .fillMaxHeight()
                .graphicsLayer {
                    val offsetFromNearest = animProgress - animProgress.roundToInt()
                    val stretchFactor = kotlin.math.sin(kotlin.math.abs(offsetFromNearest) * Math.PI).toFloat()

                    translationX = baseItemWidthPx * animProgress
                    scaleX = 1f + (0.08f * stretchFactor)
                }
                .clip(RoundedCornerShape(8.dp))
                .background(ChipSelectedBackground)
        )

        // Tab titles row
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, title ->
                val distance = kotlin.math.abs(animProgress - index)
                val selectionRatio = (1f - distance).coerceIn(0f, 1f)
                val isSelected = selectionRatio > 0.5f

                val textColor = lerp(
                    TextSecondary,
                    TextWhite,
                    selectionRatio
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelectIndex(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        color = textColor,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.graphicsLayer {
                            val scale = 0.96f + (0.08f * selectionRatio)
                            scaleX = scale
                            scaleY = scale
                        }
                    )
                }
            }
        }
    }
}

/**
 * Animated toggle switch featuring fluid sliding pill physics and squash-and-stretch
 * consistent with the app's clean design language.
 */
@Composable
fun AnimatedToggleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val animProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(
            durationMillis = 350,
            easing = FastOutSlowInEasing
        ),
        label = "switchToggleProgress"
    )

    val offsetFromNearest = animProgress - animProgress.roundToInt()
    val stretchFactor = kotlin.math.sin(kotlin.math.abs(offsetFromNearest) * Math.PI).toFloat()

    val width = 52.dp
    val height = 30.dp
    val thumbSize = 22.dp
    val extraThumbWidth = thumbSize * 0.20f * stretchFactor

    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(percent = 50))
            .background(if (checked) AccentCyan else CardBackgroundHighlight)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onCheckedChange(!checked) }
            .padding(4.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val maxTravel = (width - 8.dp) - thumbSize
        val currentOffset = maxTravel * animProgress

        Box(
            modifier = Modifier
                .offset { IntOffset(currentOffset.roundToPx(), 0) }
                .width(thumbSize + extraThumbWidth)
                .height(thumbSize)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(if (checked) DeepBlack else TextWhite)
        )
    }
}

@Composable
fun StyledInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    leadingIcon: ImageVector? = null,
    trailingText: String? = null,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            color = TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder, color = TextMuted, fontSize = 13.sp) },
            singleLine = singleLine,
            keyboardOptions = keyboardOptions,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = InputBackground,
                unfocusedContainerColor = InputBackground,
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                focusedTextColor = TextWhite,
                unfocusedTextColor = TextWhite
            ),
            leadingIcon = if (leadingIcon != null) {
                {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else null,
            trailingIcon = if (trailingText != null) {
                {
                    Text(
                        text = trailingText,
                        color = TextSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                }
            } else null
        )
    }
}

@Composable
fun PrimaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    backgroundColor: Color = AccentCyan,
    textColor: Color = DeepBlack,
    icon: ImageVector? = null
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = backgroundColor,
            contentColor = textColor,
            disabledContainerColor = CardBackgroundHighlight.copy(alpha = 0.5f),
            disabledContentColor = TextDisabled
        )
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) textColor else TextDisabled,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun SecondaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    textColor: Color = TextWhite,
    icon: ImageVector? = null
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = CardBackgroundHighlight,
            contentColor = textColor,
            disabledContainerColor = CardBackgroundHighlight.copy(alpha = 0.5f),
            disabledContentColor = TextDisabled
        )
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) textColor else TextDisabled,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

/**
 * Standardised Date Picker Input Field.
 * Displays a styled field that shows the selected date and opens the Material3 DatePickerDialog on tap.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun DatePickerInputField(
    selectedDate: String,
    onDateSelected: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "Select date"
) {
    var showDialog by remember { androidx.compose.runtime.mutableStateOf(false) }

    Column(modifier = modifier) {
        Text(
            text = label,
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
                .background(InputBackground)
                .clickable { showDialog = true }
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = selectedDate.ifEmpty { placeholder },
                    color = if (selectedDate.isNotEmpty()) TextWhite else TextMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = "Select Date",
                    tint = AccentCyan,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }

    if (showDialog) {
        val initialEpochMillis = remember(selectedDate) {
            val formats = listOf("MMM d, yyyy", "dd/MM/yyyy", "yyyy-MM-dd", "d MMMM yyyy")
            var parsedMillis: Long? = null
            for (pattern in formats) {
                try {
                    val sdf = java.text.SimpleDateFormat(pattern, java.util.Locale.US)
                    sdf.isLenient = false
                    val d = sdf.parse(selectedDate)
                    if (d != null) {
                        parsedMillis = d.time
                        break
                    }
                } catch (_: Exception) {}
            }
            parsedMillis ?: System.currentTimeMillis()
        }

        val datePickerState = androidx.compose.material3.rememberDatePickerState(
            initialSelectedDateMillis = initialEpochMillis
        )

        androidx.compose.material3.DatePickerDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
                            cal.timeInMillis = millis
                            val formatter = java.text.SimpleDateFormat("MMM d, yyyy", java.util.Locale.US)
                            formatter.timeZone = java.util.TimeZone.getTimeZone("UTC")
                            onDateSelected(formatter.format(cal.time))
                        }
                        showDialog = false
                    }
                ) {
                    Text("OK", color = AccentCyan, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
            colors = androidx.compose.material3.DatePickerDefaults.colors(
                containerColor = CardBackground
            )
        ) {
            androidx.compose.material3.DatePicker(
                state = datePickerState,
                colors = androidx.compose.material3.DatePickerDefaults.colors(
                    containerColor = CardBackground,
                    titleContentColor = TextWhite,
                    headlineContentColor = TextWhite,
                    weekdayContentColor = TextSecondary,
                    subheadContentColor = TextSecondary,
                    yearContentColor = TextWhite,
                    currentYearContentColor = AccentCyan,
                    selectedYearContentColor = DeepBlack,
                    selectedYearContainerColor = AccentCyan,
                    dayContentColor = TextWhite,
                    selectedDayContentColor = DeepBlack,
                    selectedDayContainerColor = AccentCyan,
                    todayContentColor = AccentCyan,
                    todayDateBorderColor = AccentCyan
                )
            )
        }
    }
}

/**
 * Standardised Time Picker Input Field.
 * Displays the selected timestamp and opens a Material3 TimePicker dialog on tap.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerInputField(
    selectedTime: String,
    onTimeSelected: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "Select time"
) {
    var showDialog by remember { androidx.compose.runtime.mutableStateOf(false) }

    Column(modifier = modifier) {
        Text(
            text = label,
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
                .background(InputBackground)
                .clickable { showDialog = true }
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = selectedTime.ifEmpty { placeholder },
                    color = if (selectedTime.isNotEmpty()) TextWhite else TextMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = "Select Time",
                    tint = AccentCyan,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }

    if (showDialog) {
        val (initialHour, initialMinute) = remember(selectedTime) {
            val cal = java.util.Calendar.getInstance()
            val formats = listOf("h:mm a", "hh:mm a", "H:mm", "HH:mm")
            var parsed = false
            for (pattern in formats) {
                try {
                    val sdf = java.text.SimpleDateFormat(pattern, java.util.Locale.US)
                    sdf.isLenient = false
                    val d = sdf.parse(selectedTime.trim())
                    if (d != null) {
                        cal.time = d
                        parsed = true
                        break
                    }
                } catch (_: Exception) {}
            }
            if (!parsed) {
                cal.timeInMillis = System.currentTimeMillis()
            }
            cal.get(java.util.Calendar.HOUR_OF_DAY) to cal.get(java.util.Calendar.MINUTE)
        }

        val timePickerState = androidx.compose.material3.rememberTimePickerState(
            initialHour = initialHour,
            initialMinute = initialMinute,
            is24Hour = false
        )

        BasicAlertDialog(onDismissRequest = { showDialog = false }) {
            CardContainer(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 380.dp),
                cornerRadius = 24.dp,
                backgroundColor = CardBackground
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Select Time",
                        color = TextWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                    )
                    androidx.compose.material3.TimePicker(
                        state = timePickerState,
                        colors = androidx.compose.material3.TimePickerDefaults.colors(
                            clockDialColor = InputBackground,
                            clockDialSelectedContentColor = DeepBlack,
                            clockDialUnselectedContentColor = TextWhite,
                            selectorColor = AccentCyan,
                            containerColor = CardBackground,
                            periodSelectorBorderColor = CardBorder,
                            periodSelectorSelectedContainerColor = AccentCyan.copy(alpha = 0.2f),
                            periodSelectorUnselectedContainerColor = InputBackground,
                            periodSelectorSelectedContentColor = AccentCyan,
                            periodSelectorUnselectedContentColor = TextSecondary,
                            timeSelectorSelectedContainerColor = AccentCyan.copy(alpha = 0.2f),
                            timeSelectorUnselectedContainerColor = InputBackground,
                            timeSelectorSelectedContentColor = AccentCyan,
                            timeSelectorUnselectedContentColor = TextWhite
                        )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        androidx.compose.material3.TextButton(onClick = { showDialog = false }) {
                            Text("Cancel", color = TextSecondary)
                        }
                        androidx.compose.material3.TextButton(
                            onClick = {
                                val cal = java.util.Calendar.getInstance()
                                cal.set(java.util.Calendar.HOUR_OF_DAY, timePickerState.hour)
                                cal.set(java.util.Calendar.MINUTE, timePickerState.minute)
                                val formatter = java.text.SimpleDateFormat("h:mm a", java.util.Locale.US)
                                onTimeSelected(formatter.format(cal.time))
                                showDialog = false
                            }
                        ) {
                            Text("OK", color = AccentCyan, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeleteInvestmentConfirmationDialog(
    investmentName: String,
    onDismissRequest: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    BasicAlertDialog(onDismissRequest = onDismissRequest) {
        CardContainer(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp),
            cornerRadius = 20.dp,
            backgroundColor = CardBackground
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = null,
                        tint = DeleteRed,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Delete Investment?",
                    color = TextWhite,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = if (investmentName.isNotBlank()) {
                        "Are you sure you want to delete \"$investmentName\"? This action cannot be undone."
                    } else {
                        "Are you sure you want to delete this investment? This action cannot be undone."
                    },
                    color = TextSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )

                Spacer(modifier = Modifier.height(22.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SecondaryActionButton(
                        text = "Cancel",
                        onClick = onDismissRequest,
                        modifier = Modifier.weight(1f)
                    )

                    Button(
                        onClick = {
                            onConfirmDelete()
                            onDismissRequest()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = DeleteRed
                        ),
                        elevation = null,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "Delete",
                            color = DeleteRed,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryFilterChipsRow(
    selectedCategory: ExpenseCategory?,
    onCategorySelected: (ExpenseCategory?) -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 16.dp
) {
    val chips = listOf(
        "All" to null,
        "Essentials" to ExpenseCategory.ESSENTIALS,
        "Desires" to ExpenseCategory.DESIRES,
        "Miscellaneous" to ExpenseCategory.MISCELLANEOUS,
        "Investments" to ExpenseCategory.INVESTMENTS
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        chips.forEach { (label, category) ->
            val isSelected = selectedCategory == category
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .then(if (isSelected) Modifier.shadow(2.dp, RoundedCornerShape(10.dp)) else Modifier)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) PopupCardSelectedBackground else ChipBackground)
                    .clickable {
                        onCategorySelected(if (isSelected && category != null) null else category)
                    }
                    .padding(horizontal = 11.dp, vertical = 6.dp)
            ) {
                if (category != null) {
                    CategoryDot(color = category.color, size = 6.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = label,
                    color = if (isSelected) TextWhite else TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

/**
 * Premium Dropdown Field matching modern micro-interaction standards.
 * Features:
 * - V-shaped chevron icon with smooth 180-degree rotation animation.
 * - Subtle border color transitions on expansion.
 * - Floating popup card with rounded corners, subtle elevation, and sleek border.
 * - Non-intrusive popup window that never disrupts or shifts parent screen layouts.
 */
@Composable
fun PremiumDropdownField(
    valueText: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    menuModifier: Modifier = Modifier,
    leadingContent: (@Composable () -> Unit)? = null,
    menuContent: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier) {
        if (label != null) {
            Text(
                text = label,
                color = TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(6.dp))
        }

        val rotation by animateFloatAsState(
            targetValue = if (expanded) 180f else 0f,
            animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
            label = "chevronRotation"
        )

        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(InputBackground)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onExpandedChange(!expanded) }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (leadingContent != null) {
                        leadingContent()
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = valueText.ifBlank { placeholder },
                        color = if (valueText.isNotBlank()) TextWhite else TextMuted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse dropdown" else "Expand dropdown",
                    tint = if (expanded) AccentCyan else TextSecondary,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer { rotationZ = rotation }
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { onExpandedChange(false) },
                modifier = menuModifier
                    .background(CardBackgroundElevated, RoundedCornerShape(14.dp)),
                shape = RoundedCornerShape(14.dp),
                containerColor = CardBackgroundElevated,
                tonalElevation = 8.dp,
                shadowElevation = 12.dp,
                border = null,
                content = menuContent
            )
        }
    }
}

/**
 * Premium Dropdown Menu Item.
 * Features:
 * - Subtle grey-based elevated popup card style for selected items (replacing blue backgrounds).
 * - Rounded corners with smooth tap animation.
 * - Optional leading icon/dot and AccentCyan checkmark indicator for selected state.
 */
@Composable
fun PremiumDropdownMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val backgroundColor = if (selected) PopupCardSelectedBackground else Color.Transparent
    val textColor = if (selected) TextWhite else TextSecondary
    val fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .then(if (selected) Modifier.shadow(1.dp, RoundedCornerShape(8.dp)) else Modifier)
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (leadingContent != null) {
                    leadingContent()
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Text(
                    text = text,
                    color = textColor,
                    fontSize = 13.sp,
                    fontWeight = fontWeight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (trailingContent != null) {
                trailingContent()
            } else if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = AccentCyan,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

