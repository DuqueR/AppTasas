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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ObsidianDarkBg
import com.example.ui.theme.PureWhite
import com.example.ui.theme.TurquoiseBright
import com.example.ui.theme.TurquoisePrimary
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws an organic liquid water-droplet pill between [leftPx] and [rightPx].
 * When the leading edge outpaces the trailing edge (dual-spring physics),
 * the middle pinches inward like surface tension on a stretching droplet,
 * accompanied by a subtle top glossy water-specular highlight.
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
    // Organic liquid surface-tension pinch in the middle waist while moving
    val waistPinch = height * 0.20f * clampedStretch

    val path = Path().apply {
        // Start top-left rounded tangent
        moveTo(minLeft + radius, topPx)
        // Top curved liquid waist
        cubicTo(
            minLeft + width * 0.34f, topPx + waistPinch * 0.85f,
            minLeft + width * 0.66f, topPx + waistPinch * 0.85f,
            maxRight - radius, topPx
        )
        // Right rounded droplet nose
        cubicTo(
            maxRight + radius * 0.04f, topPx,
            maxRight + radius * 0.04f, bottomPx,
            maxRight - radius, bottomPx
        )
        // Bottom curved liquid waist
        cubicTo(
            minLeft + width * 0.66f, bottomPx - waistPinch * 0.85f,
            minLeft + width * 0.34f, bottomPx - waistPinch * 0.85f,
            minLeft + radius, bottomPx
        )
        // Left rounded droplet nose
        cubicTo(
            minLeft - radius * 0.04f, bottomPx,
            minLeft - radius * 0.04f, topPx,
            minLeft + radius, topPx
        )
        close()
    }

    if (glowColor != null) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    glowColor.copy(alpha = 0.28f + clampedStretch * 0.14f),
                    Color.Transparent
                ),
                center = Offset(midX, centerY),
                radius = (width * 0.62f).coerceAtLeast(height)
            ),
            radius = (width * 0.62f).coerceAtLeast(height),
            center = Offset(midX, centerY)
        )
    }

    // Main glossy liquid-jewel gradient fill
    drawPath(
        path = path,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(
                    red = (baseColor.red + 0.10f).coerceAtMost(1f),
                    green = (baseColor.green + 0.12f).coerceAtMost(1f),
                    blue = (baseColor.blue + 0.10f).coerceAtMost(1f),
                    alpha = baseColor.alpha
                ),
                baseColor,
                Color(
                    red = (baseColor.red * 0.86f).coerceIn(0f, 1f),
                    green = (baseColor.green * 0.90f).coerceIn(0f, 1f),
                    blue = (baseColor.blue * 0.94f).coerceIn(0f, 1f),
                    alpha = baseColor.alpha
                )
            ),
            start = Offset(minLeft, topPx),
            end = Offset(maxRight, bottomPx)
        )
    )

    // Water-drop specular highlight crescent near top edge
    if (width > height * 0.65f) {
        val glossInset = radius * 0.48f
        val glossY = topPx + height * 0.22f + waistPinch * 0.35f
        val glossPath = Path().apply {
            moveTo(minLeft + glossInset, glossY)
            quadraticTo(
                midX, glossY + waistPinch * 0.4f,
                maxRight - glossInset, glossY
            )
        }
        drawPath(
            path = glossPath,
            color = highlightColor.copy(alpha = 0.24f + clampedStretch * 0.12f),
            style = Stroke(
                width = (height * 0.08f).coerceIn(1.5f, 3.2f),
                cap = StrokeCap.Round
            )
        )
    }
}

/**
 * Liquid water-droplet BCV | USDT segmented switch.
 * Uses dual-spring physics (fast leading edge + viscous trailing edge) so the thumb
 * stretches organically like a droplet of liquid when tapped or dragged horizontally.
 */
@Composable
fun LiquidDropletSwitch(
    isUsdtActive: Boolean,
    onSelectBcv: () -> Unit,
    onSelectUsdt: () -> Unit,
    onDarkHero: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val trackColor = when {
        onDarkHero -> PureWhite.copy(alpha = 0.14f)
        isDark -> Color.White.copy(alpha = 0.08f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f)
    }
    val thumbColor = when {
        onDarkHero -> TurquoiseBright // Warm Apricot glowing droplet on Petrol Hero!
        isDark -> TurquoiseBright
        else -> DeepNavy
    }
    val activeTextColor = when {
        onDarkHero -> PureWhite
        isDark -> ObsidianDarkBg
        else -> PureWhite
    }
    val inactiveTextColor = if (onDarkHero) {
        PureWhite.copy(alpha = 0.74f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    val target = if (isUsdtActive) 1f else 0f

    // Asymmetric dual-spring droplet physics:
    // Leading edge accelerates quickly; trailing edge stretches behind with surface tension!
    val movingRight = isUsdtActive
    val leftEdge by animateFloatAsState(
        targetValue = target,
        animationSpec = if (movingRight) {
            spring(dampingRatio = 0.66f, stiffness = 210f) // Viscous trailing tail
        } else {
            spring(dampingRatio = 0.56f, stiffness = 560f) // Snappy leading droplet head
        },
        label = "droplet_switch_left"
    )
    val rightEdge by animateFloatAsState(
        targetValue = target,
        animationSpec = if (movingRight) {
            spring(dampingRatio = 0.56f, stiffness = 560f) // Snappy leading droplet head
        } else {
            spring(dampingRatio = 0.66f, stiffness = 210f) // Viscous trailing tail
        },
        label = "droplet_switch_right"
    )

    val bcvLabelColor by animateColorAsState(
        targetValue = if (!isUsdtActive) activeTextColor else inactiveTextColor,
        animationSpec = tween(180),
        label = "bcv_label_color"
    )
    val usdtLabelColor by animateColorAsState(
        targetValue = if (isUsdtActive) activeTextColor else inactiveTextColor,
        animationSpec = tween(180),
        label = "usdt_label_color"
    )

    var dragDelta by remember { mutableFloatStateOf(0f) }

    Surface(
        shape = CircleShape,
        color = trackColor,
        border = BorderStroke(
            0.85.dp,
            if (onDarkHero) PureWhite.copy(alpha = 0.22f)
            else if (isDark) Color.White.copy(alpha = 0.11f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.52f)
        ),
        modifier = modifier
            .width(130.dp)
            .height(48.dp)
            .pointerInput(isUsdtActive) {
                detectHorizontalDragGestures(
                    onDragStart = { dragDelta = 0f },
                    onHorizontalDrag = { _, dragAmount -> dragDelta += dragAmount },
                    onDragEnd = {
                        if (dragDelta > 20f && !isUsdtActive) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectUsdt()
                        } else if (dragDelta < -20f && isUsdtActive) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectBcv()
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
            // Liquid droplet thumb canvas
            Canvas(modifier = Modifier.fillMaxSize()) {
                val halfW = size.width / 2f
                val leftPx = leftEdge * halfW
                val rightPx = halfW + rightEdge * halfW
                val stretch = (abs(rightEdge - leftEdge) * 2.2f).coerceIn(0f, 1f)

                drawLiquidDropletPill(
                    leftPx = leftPx,
                    rightPx = rightPx,
                    topPx = 0f,
                    bottomPx = size.height,
                    baseColor = thumbColor,
                    highlightColor = if (isDark) PureWhite else TurquoiseBright,
                    stretchIntensity = stretch,
                    glowColor = if (isDark) TurquoiseBright else TurquoisePrimary
                )
            }

            Row(modifier = Modifier.fillMaxSize()) {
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
                                if (isUsdtActive) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSelectBcv()
                            }
                        )
                        .semantics { selected = !isUsdtActive }
                        .testTag("home_quick_ref_usd")
                ) {
                    Text(
                        text = "BCV",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = bcvLabelColor
                    )
                }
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
                                if (!isUsdtActive) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSelectUsdt()
                            }
                        )
                        .semantics { selected = isUsdtActive }
                        .testTag("home_quick_ref_usdt")
                ) {
                    Text(
                        text = "USDT",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = usdtLabelColor
                    )
                }
            }
        }
    }
}

/**
 * Boolean toggle switch with liquid water-droplet stretch physics (replaces standard flat Switch).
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

    val leftEdge by animateFloatAsState(
        targetValue = target,
        animationSpec = if (checked) {
            spring(dampingRatio = 0.64f, stiffness = 210f)
        } else {
            spring(dampingRatio = 0.54f, stiffness = 560f)
        },
        label = "toggle_droplet_left"
    )
    val rightEdge by animateFloatAsState(
        targetValue = target,
        animationSpec = if (checked) {
            spring(dampingRatio = 0.54f, stiffness = 560f)
        } else {
            spring(dampingRatio = 0.64f, stiffness = 210f)
        },
        label = "toggle_droplet_right"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) {
            if (isDark) TurquoiseBright.copy(alpha = 0.28f) else TurquoisePrimary.copy(alpha = 0.22f)
        } else {
            if (isDark) Color.White.copy(alpha = 0.11f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        },
        animationSpec = tween(220),
        label = "toggle_track_color"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) {
            if (isDark) TurquoiseBright else TurquoisePrimary
        } else {
            if (isDark) Color(0xFF8C9BB0) else PureWhite
        },
        animationSpec = tween(220),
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
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(!checked)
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
            val pad = 3.5.dp.toPx()
            val knobSize = size.height - pad * 2f
            val travel = (size.width - pad * 2f - knobSize).coerceAtLeast(1f)

            // Pill track
            drawRoundRect(
                color = trackColor,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2f, size.height / 2f)
            )
            // Subtle border
            drawRoundRect(
                color = if (checked) {
                    (if (isDark) TurquoiseBright else TurquoisePrimary).copy(alpha = 0.55f)
                } else {
                    Color.White.copy(alpha = if (isDark) 0.14f else 0.08f)
                },
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2f, size.height / 2f),
                style = Stroke(width = 1.dp.toPx())
            )

            val leftPx = pad + leftEdge * travel
            val rightPx = pad + knobSize + rightEdge * travel
            val stretch = (abs(rightEdge - leftEdge) * 2.4f).coerceIn(0f, 1f)

            drawLiquidDropletPill(
                leftPx = leftPx,
                rightPx = rightPx,
                topPx = pad,
                bottomPx = size.height - pad,
                baseColor = thumbColor,
                highlightColor = PureWhite,
                stretchIntensity = stretch,
                glowColor = if (checked) (if (isDark) TurquoiseBright else TurquoisePrimary) else null
            )
        }
    }
}

/**
 * Liquid water-droplet wave sweep overlay that plays whenever the user slides or switches
 * between screens/tabs. Draws a curved organic Bezier liquid wave crest + glossy rim +
 * delicate trailing micro-droplets that sweep across in the exact navigation direction.
 */
@Composable
fun LiquidScreenTransitionOverlay(
    transitionKey: Any?,
    direction: Int, // >= 0 sweeps right-to-left (forward), < 0 sweeps left-to-right (backward)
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
                animationSpec = tween(durationMillis = 460, easing = FastOutSlowInEasing)
            )
        }
    }

    val p = progress.value
    if (p >= 0.999f) return

    val dropletColor = TurquoiseBright

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        // Bell-curve opacity & bulge amplitude peaks cleanly in the middle of the glide
        val envelope = sin(p * Math.PI).toFloat().coerceIn(0f, 1f)
        val crestThickness = w * 0.14f * (0.45f + envelope * 0.85f)
        val bulgeDepth = w * 0.16f * envelope

        // Sweep x position in direction of navigation
        val sweepX = if (activeDirection >= 0) {
            w * (1.12f - p * 1.24f)
        } else {
            w * (-0.12f + p * 1.24f)
        }
        val sign = if (activeDirection >= 0) -1f else 1f
        val centerY = h * 0.46f

        // Curved liquid wave body with central droplet bulge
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

        // Luminous leading water-meniscus highlight line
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

        // Two subtle trailing water micro-droplets detaching behind the main crest
        val drop1X = sweepX - sign * (crestThickness * 0.95f + 14.dp.toPx() * p)
        val drop2X = sweepX - sign * (crestThickness * 1.35f + 22.dp.toPx() * p)
        drawCircle(
            color = dropletColor.copy(alpha = 0.36f * envelope),
            radius = 5.dp.toPx() * envelope,
            center = Offset(drop1X, centerY - 26.dp.toPx())
        )
        drawCircle(
            color = dropletColor.copy(alpha = 0.26f * envelope),
            radius = 3.2.dp.toPx() * envelope,
            center = Offset(drop2X, centerY + 34.dp.toPx())
        )
    }
}
