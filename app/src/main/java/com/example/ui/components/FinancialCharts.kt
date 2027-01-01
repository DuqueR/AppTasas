package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.domain.MoneyFormatter
import com.example.domain.model.MarketRateAsset
import com.example.domain.model.NumberFormatStyle
import com.example.domain.model.RateHistoryPoint
import com.example.ui.theme.BcvAccent
import com.example.ui.theme.BitcoinAccent
import com.example.ui.theme.EuroAccent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.UsdtAccent
import kotlin.math.floor
import kotlin.math.roundToInt

fun MarketRateAsset.accentColor(): Color = when (this) {
    MarketRateAsset.BCV -> BcvAccent
    MarketRateAsset.USDT -> UsdtAccent
    MarketRateAsset.EUR -> EuroAccent
    MarketRateAsset.BTC -> BitcoinAccent
}

@Composable
fun InteractiveRateLineChart(
    points: List<RateHistoryPoint>,
    accentColor: Color,
    gridColor: Color,
    selectedIndex: Int?,
    onSelectIndex: (Int?) -> Unit,
    style: NumberFormatStyle,
    onDarkHero: Boolean = false,
    chartHeight: Dp = 216.dp,
    modifier: Modifier = Modifier
) {
    if (points.size < 2) {
        Box(modifier = modifier.height(chartHeight), contentAlignment = Alignment.Center) {
            Text(
                text = "Recopilando historial de tasas...",
                style = MaterialTheme.typography.bodySmall,
                color = if (onDarkHero) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val haptic = LocalHapticFeedback.current
    val isDark = LocalIsDarkTheme.current

    val revealProgress = remember(points) { Animatable(0f) }
    LaunchedEffect(points) {
        revealProgress.snapTo(0f)
        revealProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
        )
    }

    // Continuous smooth radar-ripple + breathing glow on the active/selected chart point!
    val infiniteTransition = rememberInfiniteTransition(label = "chart_beacon_pulse")
    val rippleProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "beacon_ripple"
    )
    val coreBreath by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "beacon_breath"
    )

    val values = remember(points) { points.map { it.value.toDouble() } }
    val rawMin = remember(values) { values.minOrNull() ?: 0.0 }
    val rawMax = remember(values) { values.maxOrNull() ?: 1.0 }
    val paddingRange = remember(rawMin, rawMax) {
        val diff = rawMax - rawMin
        if (diff <= 0.0001) rawMax * 0.05 + 0.5 else diff * 0.16
    }
    val minVal = rawMin - paddingRange
    val maxVal = rawMax + paddingRange
    val range = (maxVal - minVal).coerceAtLeast(0.0001)

    val activeIdx = selectedIndex?.coerceIn(0, points.lastIndex) ?: points.lastIndex
    val activePoint = points[activeIdx]
    val animatedIdx by animateFloatAsState(
        targetValue = activeIdx.toFloat(),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 540f),
        label = "chart_active_idx_glide"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val horizontalPadPx = with(density) { 10.dp.toPx() }
        var pillWidthPx by remember { mutableIntStateOf(0) }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
        ) {
            val totalWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val usableChartWidthPx = (totalWidthPx - horizontalPadPx * 2f).coerceAtLeast(1f)
            val normX = (animatedIdx / (points.size - 1).toFloat()).coerceIn(0f, 1f)
            val activeDotX = horizontalPadPx + normX * usableChartWidthPx

            fun indexForTouchX(touchX: Float, canvasWidth: Float): Int {
                val usable = (canvasWidth - horizontalPadPx * 2f).coerceAtLeast(1f)
                val fraction = ((touchX - horizontalPadPx) / usable).coerceIn(0f, 1f)
                return (fraction * (points.size - 1))
                    .roundToInt()
                    .coerceIn(0, points.lastIndex)
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(points) {
                        detectTapGestures(
                            onTap = { offset ->
                                val idx = indexForTouchX(offset.x, size.width.toFloat())
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectIndex(if (selectedIndex == idx) null else idx)
                            }
                        )
                    }
                    .pointerInput(points) {
                        var lastScrubIdx = -1
                        detectHorizontalDragGestures(
                            onDragStart = { startOffset ->
                                val idx = indexForTouchX(startOffset.x, size.width.toFloat())
                                lastScrubIdx = idx
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectIndex(idx)
                            },
                            onDragEnd = { lastScrubIdx = -1 },
                            onDragCancel = { lastScrubIdx = -1 },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                val idx = indexForTouchX(change.position.x, size.width.toFloat())
                                if (idx != lastScrubIdx) {
                                    lastScrubIdx = idx
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectIndex(idx)
                                }
                            }
                        )
                    }
            ) {
                val topPad = 38.dp.toPx()
                val bottomPad = 16.dp.toPx()
                val horizontalPad = horizontalPadPx
                val chartW = (size.width - horizontalPad * 2).coerceAtLeast(1f)
                val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                // Horizontal subtle dashed gridlines
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 10f), 0f)
                for (step in 0..3) {
                    val y = topPad + (chartH / 3f) * step
                    drawLine(
                        color = gridColor.copy(alpha = 0.22f),
                        start = Offset(horizontalPad, y),
                        end = Offset(size.width - horizontalPad, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect
                    )
                }

                // Compute screen coordinates
                val coords = points.mapIndexed { idx, pt ->
                    val x = horizontalPad + (idx.toFloat() / (points.size - 1).toFloat()) * chartW
                    val normY = ((pt.value.toDouble() - minVal) / range).toFloat().coerceIn(0f, 1f)
                    val y = topPad + chartH - (normY * chartH)
                    Offset(x, y)
                }

                // Build smooth cubic Bezier curve
                val linePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 0 until coords.lastIndex) {
                        val p0 = coords[i]
                        val p1 = coords[i + 1]
                        val midX = (p0.x + p1.x) / 2f
                        cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                    }
                }

                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(coords.last().x, topPad + chartH)
                    lineTo(coords.first().x, topPad + chartH)
                    close()
                }

                // Clip reveal animation from left to right
                clipRect(right = size.width * revealProgress.value) {
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.24f),
                                accentColor.copy(alpha = 0.05f),
                                Color.Transparent
                            ),
                            startY = topPad,
                            endY = topPad + chartH
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = accentColor,
                        style = Stroke(
                            width = 2.8.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                val clampedAnimIdx = animatedIdx.coerceIn(0f, coords.lastIndex.toFloat())
                val lowerIdx = floor(clampedAnimIdx).toInt().coerceIn(0, coords.lastIndex)
                val upperIdx = (lowerIdx + 1).coerceAtMost(coords.lastIndex)
                val frac = (clampedAnimIdx - lowerIdx).coerceIn(0f, 1f)
                val activePt = Offset(
                    x = coords[lowerIdx].x + (coords[upperIdx].x - coords[lowerIdx].x) * frac,
                    y = coords[lowerIdx].y + (coords[upperIdx].y - coords[lowerIdx].y) * frac
                )

                // Vertical & horizontal hairline crosshairs when inspecting a point
                if (selectedIndex != null) {
                    drawLine(
                        color = accentColor.copy(alpha = 0.55f),
                        start = Offset(activePt.x, topPad - 6.dp.toPx()),
                        end = Offset(activePt.x, topPad + chartH),
                        strokeWidth = 1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )
                    drawLine(
                        color = accentColor.copy(alpha = 0.30f),
                        start = Offset(horizontalPad, activePt.y),
                        end = Offset(size.width - horizontalPad, activePt.y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 7f), 0f)
                    )
                }

                // 1. Expanding pulsing radar wave ring (titilante / beacon effect!)
                val maxRippleRadius = (if (selectedIndex != null) 26.dp else 19.dp).toPx()
                val minRippleRadius = 6.dp.toPx()
                val currentRippleRadius = minRippleRadius + (maxRippleRadius - minRippleRadius) * rippleProgress
                val rippleAlpha = (1f - rippleProgress) * (if (selectedIndex != null) 0.62f else 0.45f)
                drawCircle(
                    color = accentColor.copy(alpha = rippleAlpha),
                    radius = currentRippleRadius,
                    center = activePt,
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCircle(
                    color = accentColor.copy(alpha = rippleAlpha * 0.45f),
                    radius = currentRippleRadius * 0.78f,
                    center = activePt
                )

                // 2. Soft breathing radial glow halo
                val haloRadius = (if (selectedIndex != null) 15.dp else 11.dp).toPx() * coreBreath
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.45f),
                            Color.Transparent
                        ),
                        center = activePt,
                        radius = haloRadius
                    ),
                    radius = haloRadius,
                    center = activePt
                )

                // 3. Crisp glowing center dot with bright white inner beacon
                val dotRadius = (if (selectedIndex != null) 6.dp else 4.8.dp).toPx() * (0.94f + (coreBreath - 0.88f) * 0.25f)
                drawCircle(
                    color = accentColor,
                    radius = dotRadius,
                    center = activePt
                )
                drawCircle(
                    color = Color.White,
                    radius = (if (selectedIndex != null) 2.7.dp else 2.1.dp).toPx(),
                    center = activePt
                )
            }

            // Floating Value + Date Callout Pill measured with onSizeChanged & aligned to exact active dot X
            val tooltipLabel = "${activePoint.dateLabel} · ${MoneyFormatter.formatNumber(activePoint.value, style, 2)}"
            val effectivePillW = if (pillWidthPx > 0) pillWidthPx.toFloat() else (tooltipLabel.length * 8.5f + 24f) * density.density
            val maxOffsetX = (totalWidthPx - effectivePillW - 4f).coerceAtLeast(4f)
            val clampedOffsetX = (activeDotX - effectivePillW / 2f)
                .coerceIn(4f, maxOffsetX)
                .roundToInt()

            Surface(
                shape = CircleShape,
                color = when {
                    selectedIndex != null -> accentColor
                    onDarkHero -> Color.White.copy(alpha = 0.14f)
                    else -> MaterialTheme.colorScheme.surfaceVariant
                },
                border = if (selectedIndex == null) {
                    BorderStroke(
                        1.dp,
                        if (onDarkHero) Color.White.copy(alpha = 0.24f) else accentColor.copy(alpha = 0.4f)
                    )
                } else {
                    null
                },
                shadowElevation = if (selectedIndex != null) 6.dp else 1.dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .onSizeChanged { pillWidthPx = it.width }
                    .offset { IntOffset(clampedOffsetX, 0) }
            ) {
                Text(
                    text = tooltipLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    fontWeight = FontWeight.Bold,
                    color = when {
                        selectedIndex != null -> if (isDark || onDarkHero) Color(0xFF102A33) else Color.White
                        onDarkHero -> Color.White
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // Bottom axis date labels (Start, Middle, End)
        val axisLabelColor = if (onDarkHero) {
            Color.White.copy(alpha = 0.68f)
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val midIdx = points.size / 2
            Text(
                text = points.first().dateLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                color = axisLabelColor
            )
            Text(
                text = points[midIdx].dateLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                color = axisLabelColor
            )
            Text(
                text = points.last().dateLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                color = if (selectedIndex == null) accentColor else axisLabelColor,
                fontWeight = if (selectedIndex == null) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

@Composable
fun MiniSparkline(
    values: List<Double>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    if (values.size < 2) return
    val min = values.minOrNull() ?: 0.0
    val max = values.maxOrNull() ?: 1.0
    val span = (max - min).takeIf { it > 0.0001 } ?: 1.0

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val padY = h * 0.14f
        val usableH = (h - padY * 2).coerceAtLeast(1f)

        val coords = values.mapIndexed { idx, v ->
            val x = (idx.toFloat() / (values.size - 1).toFloat()) * w
            val norm = ((v - min) / span).toFloat().coerceIn(0f, 1f)
            val y = padY + usableH - norm * usableH
            Offset(x, y)
        }

        val path = Path().apply {
            moveTo(coords.first().x, coords.first().y)
            for (i in 0 until coords.lastIndex) {
                val p0 = coords[i]
                val p1 = coords[i + 1]
                val midX = (p0.x + p1.x) / 2f
                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
            }
        }

        val fillPath = Path().apply {
            addPath(path)
            lineTo(coords.last().x, h)
            lineTo(coords.first().x, h)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent)
            )
        )
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
