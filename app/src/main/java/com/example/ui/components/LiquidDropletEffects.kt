package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.ApricotBright
import com.example.ui.theme.ApricotDeep
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ObsidianDarkElevated
import com.example.ui.theme.PetrolDeep
import com.example.ui.theme.PureWhite
import com.example.ui.theme.TurquoiseBright
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws an organic smooth capsule pill between [leftPx] and [rightPx].
 * Uses gentle fluid surface-tension stretching during motion so sliding switches
 * feel silky and cohesive across the entire app without abrupt snapping.
 */
fun DrawScope.drawLiquidDropletPill(
    leftPx: Float,
    rightPx: Float,
    topPx: Float,
    bottomPx: Float,
    baseColor: Color,
    highlightColor: Color = Color.White,
    stretchIntensity: Float = 0f,
    glowColor: Color? = null
) {
    val minLeft = min(leftPx, rightPx)
    val maxRight = kotlin.math.max(leftPx, rightPx)
    val width = (maxRight - minLeft).coerceAtLeast(1f)
    val height = (bottomPx - topPx).coerceAtLeast(1f)
    val radius = min(height / 2f, width / 2f)
    val centerY = (topPx + bottomPx) / 2f
    val midX = (minLeft + maxRight) / 2f

    val clampedStretch = stretchIntensity.coerceIn(0f, 1f)
    val waistPinch = height * 0.12f * clampedStretch
    val leftCap = Rect(minLeft, topPx, minLeft + radius * 2f, bottomPx)
    val rightCap = Rect(maxRight - radius * 2f, topPx, maxRight, bottomPx)

    val path = Path().apply {
        // Exact semicircular endcaps so the pill fills 100% from minLeft to maxRight
        // and hugs the outer CircleShape switch track concentrically with zero edge gap.
        moveTo(minLeft + radius, topPx)
        if (maxRight - minLeft > radius * 2f + 0.5f) {
            if (clampedStretch > 0.01f) {
                cubicTo(
                    minLeft + width * 0.34f, topPx + waistPinch,
                    minLeft + width * 0.66f, topPx + waistPinch,
                    maxRight - radius, topPx
                )
            } else {
                lineTo(maxRight - radius, topPx)
            }
        }
        arcTo(
            rect = rightCap,
            startAngleDegrees = -90f,
            sweepAngleDegrees = 180f,
            forceMoveTo = false
        )
        if (maxRight - minLeft > radius * 2f + 0.5f) {
            if (clampedStretch > 0.01f) {
                cubicTo(
                    minLeft + width * 0.66f, bottomPx - waistPinch,
                    minLeft + width * 0.34f, bottomPx - waistPinch,
                    minLeft + radius, bottomPx
                )
            } else {
                lineTo(minLeft + radius, bottomPx)
            }
        }
        arcTo(
            rect = leftCap,
            startAngleDegrees = 90f,
            sweepAngleDegrees = 180f,
            forceMoveTo = false
        )
        close()
    }

    if (glowColor != null) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    glowColor.copy(alpha = 0.22f + clampedStretch * 0.10f),
                    Color.Transparent
                ),
                center = Offset(midX, centerY),
                radius = (width * 0.60f).coerceAtLeast(height)
            ),
            radius = (width * 0.60f).coerceAtLeast(height),
            center = Offset(midX, centerY)
        )
    }

    drawPath(
        path = path,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(
                    red = (baseColor.red + 0.08f).coerceAtMost(1f),
                    green = (baseColor.green + 0.09f).coerceAtMost(1f),
                    blue = (baseColor.blue + 0.08f).coerceAtMost(1f),
                    alpha = baseColor.alpha
                ),
                baseColor,
                Color(
                    red = (baseColor.red * 0.88f).coerceIn(0f, 1f),
                    green = (baseColor.green * 0.90f).coerceIn(0f, 1f),
                    blue = (baseColor.blue * 0.92f).coerceIn(0f, 1f),
                    alpha = baseColor.alpha
                )
            ),
            start = Offset(minLeft, topPx),
            end = Offset(maxRight, bottomPx)
        )
    )
}

/**
 * Option descriptor for Kambio's unified [KambioSegmentedSwitch].
 */
data class SegmentedSwitchOption<T>(
    val value: T,
    val label: String,
    val subtitle: String? = null,
    val testTag: String? = null
)

/**
 * Unified Kambio sliding-capsule segmented switch used across the entire app
 * (Home BCV/USDT, Settings rate mode/frequency/theme/text/decimals, Mixed Payment,
 * Bill Splitter, Target Alerts). Guarantees 100% visual & motion consistency with
 * silky, unhurried spring glide and >= 48dp touch targets.
 */
@Composable
fun <T> KambioSegmentedSwitch(
    options: List<SegmentedSwitchOption<T>>,
    selectedValue: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    onDarkHero: Boolean = false,
    height: Dp = 48.dp,
    activeThumbColor: Color = ApricotAccent
) {
    if (options.isEmpty()) return

    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val selectedIndex = options.indexOfFirst { it.value == selectedValue }.coerceAtLeast(0)

    val trackColor = when {
        onDarkHero -> PureWhite.copy(alpha = 0.16f)
        isDark -> Color(0xFF193442)
        else -> Color(0xFFDAD7CE)
    }
    val trackBorder = when {
        onDarkHero -> PureWhite.copy(alpha = 0.30f)
        isDark -> Color(0xFF3E677B)
        else -> PetrolDeep.copy(alpha = 0.24f)
    }
    val inactiveTextColor = when {
        onDarkHero -> PureWhite.copy(alpha = 0.86f)
        isDark -> PureWhite.copy(alpha = 0.80f)
        else -> PetrolDeep.copy(alpha = 0.82f)
    }

    val targetIdx = selectedIndex.toFloat()
    // Silky, unhurried dual-spring glide (smooth organic motion without twitchy snapping)
    val leadIndex by animateFloatAsState(
        targetValue = targetIdx,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 310f),
        label = "segmented_lead"
    )
    val trailIndex by animateFloatAsState(
        targetValue = targetIdx,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 200f),
        label = "segmented_trail"
    )
    val animatedThumbColor by animateColorAsState(
        targetValue = activeThumbColor,
        animationSpec = tween(280, easing = FastOutSlowInEasing),
        label = "segmented_thumb_color"
    )

    var dragDelta by remember { mutableFloatStateOf(0f) }

    Surface(
        shape = CircleShape,
        color = trackColor,
        border = BorderStroke(1.dp, trackBorder),
        modifier = modifier
            .height(height.coerceAtLeast(48.dp))
            .pointerInput(selectedIndex, options.size) {
                detectHorizontalDragGestures(
                    onDragStart = { dragDelta = 0f },
                    onHorizontalDrag = { _, d -> dragDelta += d },
                    onDragEnd = {
                        if (dragDelta > 28f && selectedIndex < options.lastIndex) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(options[selectedIndex + 1].value)
                        } else if (dragDelta < -28f && selectedIndex > 0) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(options[selectedIndex - 1].value)
                        }
                        dragDelta = 0f
                    }
                )
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val slotW = size.width / options.size.toFloat()
                val minIdx = minOf(leadIndex, trailIndex)
                val maxIdx = maxOf(leadIndex, trailIndex)
                val leftPx = minIdx * slotW
                val rightPx = (maxIdx + 1f) * slotW
                val stretch = (abs(leadIndex - trailIndex) * 1.45f).coerceIn(0f, 1f)

                drawLiquidDropletPill(
                    leftPx = leftPx,
                    rightPx = rightPx,
                    topPx = 0f,
                    bottomPx = size.height,
                    baseColor = animatedThumbColor,
                    highlightColor = PureWhite,
                    stretchIntensity = stretch,
                    glowColor = animatedThumbColor
                )
            }

            Row(modifier = Modifier.fillMaxSize()) {
                options.forEach { option ->
                    val isSelected = option.value == selectedValue
                    val fgColor by animateColorAsState(
                        targetValue = if (isSelected) PureWhite else inactiveTextColor,
                        animationSpec = tween(260, easing = FastOutSlowInEasing),
                        label = "segmented_fg_${option.label}"
                    )

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Tab,
                                onClick = {
                                    if (!isSelected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onSelect(option.value)
                                }
                            )
                            .semantics { selected = isSelected }
                            .let { if (option.testTag != null) it.testTag(option.testTag) else it }
                    ) {
                        if (option.subtitle != null) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = fgColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = option.subtitle,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = fgColor.copy(alpha = 0.88f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                color = fgColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * BCV | USDT reference segmented switch on HomeScreen, backed by Kambio's unified
 * [KambioSegmentedSwitch] for 100% consistent visual and motion behavior.
 */
@Composable
fun LiquidDropletSwitch(
    isUsdtActive: Boolean,
    onSelectBcv: () -> Unit,
    onSelectUsdt: () -> Unit,
    onDarkHero: Boolean = false,
    modifier: Modifier = Modifier
) {
    KambioSegmentedSwitch(
        options = listOf(
            SegmentedSwitchOption(value = false, label = "BCV", testTag = "home_quick_ref_usd"),
            SegmentedSwitchOption(value = true, label = "USDT", testTag = "home_quick_ref_usdt")
        ),
        selectedValue = isUsdtActive,
        onSelect = { usdt -> if (usdt) onSelectUsdt() else onSelectBcv() },
        onDarkHero = onDarkHero,
        height = 48.dp,
        modifier = modifier.width(134.dp)
    )
}

/**
 * Unified Kambio boolean ON/OFF Switch used across the entire app (Settings, Target Alerts, etc.).
 * Features the exact same capsule silhouette, Warm Apricot active palette, subtle depth rim,
 * and silky unhurried liquid glide as [KambioSegmentedSwitch].
 * Enforces >= 48dp accessible touch target via minimumInteractiveComponentSize().
 */
@Composable
fun LiquidDropletToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 56.dp,
    height: Dp = 32.dp
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val target = if (checked) 1f else 0f

    // Silky, calm fluid motion matching KambioSegmentedSwitch (no twitchy snapping)
    val leftEdge by animateFloatAsState(
        targetValue = target,
        animationSpec = if (checked) {
            spring(dampingRatio = 0.80f, stiffness = 200f)
        } else {
            spring(dampingRatio = 0.74f, stiffness = 310f)
        },
        label = "toggle_droplet_left"
    )
    val rightEdge by animateFloatAsState(
        targetValue = target,
        animationSpec = if (checked) {
            spring(dampingRatio = 0.74f, stiffness = 310f)
        } else {
            spring(dampingRatio = 0.80f, stiffness = 200f)
        },
        label = "toggle_droplet_right"
    )

    // Unified Warm Apricot active track & high-contrast OFF track across both Light & Dark themes
    val trackStartColor by animateColorAsState(
        targetValue = if (checked) {
            ApricotAccent
        } else {
            if (isDark) Color(0xFF214152) else Color(0xFFC4CED4)
        },
        animationSpec = tween(280, easing = FastOutSlowInEasing),
        label = "toggle_track_start"
    )
    val trackEndColor by animateColorAsState(
        targetValue = if (checked) {
            ApricotDeep
        } else {
            if (isDark) Color(0xFF183240) else Color(0xFFB5C3CA)
        },
        animationSpec = tween(280, easing = FastOutSlowInEasing),
        label = "toggle_track_end"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) {
            ApricotBright.copy(alpha = 0.80f)
        } else {
            if (isDark) Color(0xFF477287) else PetrolDeep.copy(alpha = 0.34f)
        },
        animationSpec = tween(280, easing = FastOutSlowInEasing),
        label = "toggle_border_color"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) {
            PureWhite
        } else {
            if (isDark) Color(0xFFDDE7EC) else PureWhite
        },
        animationSpec = tween(260, easing = FastOutSlowInEasing),
        label = "toggle_thumb_color"
    )

    var dragDelta by remember { mutableFloatStateOf(0f) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .width(width)
            .height(height)
            .clip(CircleShape)
            .toggleable(
                value = checked,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch,
                onValueChange = { next ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(next)
                }
            )
            .pointerInput(checked) {
                detectHorizontalDragGestures(
                    onDragStart = { dragDelta = 0f },
                    onHorizontalDrag = { _, d -> dragDelta += d },
                    onDragEnd = {
                        if (dragDelta > 16f && !checked) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCheckedChange(true)
                        } else if (dragDelta < -16f && checked) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCheckedChange(false)
                        }
                        dragDelta = 0f
                    }
                )
            }
            .semantics {
                role = Role.Switch
                stateDescription = if (checked) "Activado" else "Desactivado"
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pad = 3.dp.toPx()
            val knobSize = size.height - pad * 2f
            val travel = (size.width - pad * 2f - knobSize).coerceAtLeast(1f)
            val corner = CornerRadius(size.height / 2f, size.height / 2f)

            // Pill track with warm gradient when ON, crisp recessed surface when OFF
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(trackStartColor, trackEndColor)),
                cornerRadius = corner
            )
            drawRoundRect(
                color = borderColor,
                cornerRadius = corner,
                style = Stroke(width = 1.dp.toPx())
            )

            val leftPx = pad + leftEdge * travel
            val rightPx = pad + knobSize + rightEdge * travel
            val stretch = (abs(rightEdge - leftEdge) * 1.9f).coerceIn(0f, 1f)

            drawLiquidDropletPill(
                leftPx = leftPx,
                rightPx = rightPx,
                topPx = pad,
                bottomPx = size.height - pad,
                baseColor = thumbColor,
                highlightColor = PureWhite,
                stretchIntensity = stretch,
                glowColor = if (checked) PureWhite.copy(alpha = 0.55f) else null
            )
        }
    }
}

/**
 * Liquid water-droplet wave sweep overlay for optional screen transitions.
 */
@Composable
fun LiquidScreenTransitionOverlay(
    transitionKey: Any?,
    direction: Int,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val progress = remember { Animatable(1f) }
    var lastKey by remember { mutableStateOf(transitionKey) }
    var activeDirection by remember { mutableIntStateOf(direction) }

    LaunchedEffect(transitionKey) {
        if (transitionKey != null && transitionKey != lastKey) {
            lastKey = transitionKey
            activeDirection = direction
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
            )
        }
    }

    val p = progress.value
    if (p >= 0.999f) return

    val dropletColor = TurquoiseBright

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val envelope = sin(p * Math.PI).toFloat().coerceIn(0f, 1f)
        val crestThickness = w * 0.14f * (0.45f + envelope * 0.85f)
        val bulgeDepth = w * 0.16f * envelope

        val sweepX = if (activeDirection >= 0) {
            w * (1.12f - p * 1.24f)
        } else {
            w * (-0.12f + p * 1.24f)
        }
        val sign = if (activeDirection >= 0) -1f else 1f
        val centerY = h * 0.46f

        val wavePath = Path().apply {
            val leadEdge = sweepX + sign * crestThickness * 0.45f
            val trailEdge = sweepX - sign * crestThickness * 0.55f

            moveTo(leadEdge, 0f)
            cubicTo(
                leadEdge + sign * bulgeDepth * 0.15f, h * 0.24f,
                leadEdge + sign * bulgeDepth, centerY - h * 0.12f,
                leadEdge + sign * bulgeDepth * 1.15f, centerY
            )
            cubicTo(
                leadEdge + sign * bulgeDepth, centerY + h * 0.12f,
                leadEdge + sign * bulgeDepth * 0.15f, h * 0.76f,
                leadEdge, h
            )
            lineTo(trailEdge, h)
            cubicTo(
                trailEdge + sign * bulgeDepth * 0.08f, h * 0.74f,
                trailEdge + sign * bulgeDepth * 0.42f, centerY + h * 0.10f,
                trailEdge + sign * bulgeDepth * 0.45f, centerY
            )
            cubicTo(
                trailEdge + sign * bulgeDepth * 0.42f, centerY - h * 0.10f,
                trailEdge + sign * bulgeDepth * 0.08f, h * 0.26f,
                trailEdge, 0f
            )
            close()
        }

        drawPath(
            path = wavePath,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    dropletColor.copy(alpha = (if (isDark) 0.19f else 0.15f) * envelope),
                    dropletColor.copy(alpha = (if (isDark) 0.30f else 0.22f) * envelope),
                    Color.Transparent
                ),
                startX = (sweepX - crestThickness * 1.6f).coerceIn(-w, w * 2f),
                endX = (sweepX + crestThickness * 1.6f).coerceIn(-w, w * 2f)
            )
        )

        val rimPath = Path().apply {
            val leadEdge = sweepX + sign * crestThickness * 0.42f
            moveTo(leadEdge, 0f)
            cubicTo(
                leadEdge + sign * bulgeDepth * 0.15f, h * 0.24f,
                leadEdge + sign * bulgeDepth, centerY - h * 0.12f,
                leadEdge + sign * bulgeDepth * 1.15f, centerY
            )
            cubicTo(
                leadEdge + sign * bulgeDepth, centerY + h * 0.12f,
                leadEdge + sign * bulgeDepth * 0.15f, h * 0.76f,
                leadEdge, h
            )
        }
        drawPath(
            path = rimPath,
            color = dropletColor.copy(alpha = 0.48f * envelope),
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}
