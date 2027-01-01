package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.Currency
import com.example.domain.model.MarketRateAsset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Crisp, vector-rendered circular currency badges inspired by Revolut & Wise.
 * Every emblem and flag is drawn directly in normalized Canvas coordinates so
 * logos stay optically centered inside their circular container at all sizes
 * and across any system font scale.
 */
@Composable
fun CurrencyCircleBadge(
    currency: Currency,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    when (currency) {
        Currency.USD -> CircularVectorBadge(
            size = size,
            borderColor = Color.Black.copy(alpha = 0.08f),
            modifier = modifier
        ) { drawUsFlag() }

        Currency.VES -> CircularVectorBadge(
            size = size,
            borderColor = Color.Black.copy(alpha = 0.08f),
            modifier = modifier
        ) { drawVesFlag() }

        Currency.EUR -> CircularVectorBadge(
            size = size,
            borderColor = Color.Black.copy(alpha = 0.08f),
            modifier = modifier
        ) { drawEuroFlag() }

        Currency.COP -> CircularVectorBadge(
            size = size,
            borderColor = Color.Black.copy(alpha = 0.08f),
            modifier = modifier
        ) { drawColombiaFlag() }

        Currency.USDT -> CircularVectorBadge(
            size = size,
            borderColor = Color.White.copy(alpha = 0.22f),
            modifier = modifier
        ) { drawTetherEmblem() }

        Currency.BTC -> CircularVectorBadge(
            size = size,
            borderColor = Color.White.copy(alpha = 0.22f),
            modifier = modifier
        ) { drawBitcoinEmblem() }
    }
}

@Composable
fun MarketAssetCircleBadge(
    asset: MarketRateAsset,
    size: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    val currency = when (asset) {
        MarketRateAsset.BCV -> Currency.USD
        MarketRateAsset.USDT -> Currency.USDT
        MarketRateAsset.EUR -> Currency.EUR
        MarketRateAsset.BTC -> Currency.BTC
    }
    CurrencyCircleBadge(currency = currency, size = size, modifier = modifier)
}

@Composable
private fun CircularVectorBadge(
    size: Dp,
    borderColor: Color,
    modifier: Modifier = Modifier,
    drawContent: DrawScope.() -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(0.75.dp, borderColor, CircleShape)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawContent()
        }
    }
}

/**
 * Geometric Tether (USDT) emblem mathematically centered on (cx, cy).
 */
private fun DrawScope.drawTetherEmblem() {
    val d = size.minDimension
    val cx = size.width / 2f
    val cy = size.height / 2f

    // Emerald-jade gradient fill + subtle top-left sheen
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF2ED1A0), Color(0xFF198A67)),
            start = Offset(0f, 0f),
            end = Offset(size.width, size.height)
        )
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
            center = Offset(size.width * 0.28f, size.height * 0.24f),
            radius = d * 0.55f
        )
    )

    val topY = cy - d * 0.20f
    val botY = cy + d * 0.24f
    val barHalfW = d * 0.21f
    val stemStroke = (d * 0.095f).coerceAtLeast(1.4f)
    val ringStroke = (d * 0.068f).coerceAtLeast(1.1f)

    // Elliptical Tether ring centered around the vertical stem
    val ovalW = d * 0.54f
    val ovalH = d * 0.16f
    val ovalCenterY = cy - d * 0.03f
    drawOval(
        color = Color.White,
        topLeft = Offset(cx - ovalW / 2f, ovalCenterY - ovalH / 2f),
        size = Size(ovalW, ovalH),
        style = Stroke(width = ringStroke)
    )

    // Top horizontal crossbar
    drawLine(
        color = Color.White,
        start = Offset(cx - barHalfW, topY),
        end = Offset(cx + barHalfW, topY),
        strokeWidth = stemStroke,
        cap = StrokeCap.Round
    )

    // Centered vertical stem
    drawLine(
        color = Color.White,
        start = Offset(cx, topY),
        end = Offset(cx, botY),
        strokeWidth = stemStroke,
        cap = StrokeCap.Round
    )
}

/**
 * Geometric Bitcoin (BTC) emblem optically centered on (cx, cy).
 */
private fun DrawScope.drawBitcoinEmblem() {
    val d = size.minDimension
    val cx = size.width / 2f
    val cy = size.height / 2f

    // Vibrant Bitcoin amber-gold gradient + soft highlight
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFFFB43B), Color(0xFFE67700)),
            start = Offset(0f, 0f),
            end = Offset(size.width, size.height)
        )
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.24f), Color.Transparent),
            center = Offset(size.width * 0.28f, size.height * 0.24f),
            radius = d * 0.55f
        )
    )

    val strokeW = (d * 0.088f).coerceAtLeast(1.3f)
    val serifStrokeW = (d * 0.072f).coerceAtLeast(1.1f)

    rotate(degrees = -7f, pivot = Offset(cx, cy)) {
        val spineX = cx - d * 0.125f
        val topY = cy - d * 0.195f
        val midY = cy - d * 0.01f
        val botY = cy + d * 0.195f
        val upperRightX = cx + d * 0.145f
        val lowerRightX = cx + d * 0.175f

        // Twin top & bottom vertical Bitcoin serifs centered horizontally
        val serifX1 = cx - d * 0.045f
        val serifX2 = cx + d * 0.055f
        val serifExt = d * 0.09f

        drawLine(
            color = Color.White,
            start = Offset(serifX1, topY - serifExt),
            end = Offset(serifX1, topY + d * 0.01f),
            strokeWidth = serifStrokeW,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White,
            start = Offset(serifX2, topY - serifExt),
            end = Offset(serifX2, topY + d * 0.01f),
            strokeWidth = serifStrokeW,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White,
            start = Offset(serifX1, botY - d * 0.01f),
            end = Offset(serifX1, botY + serifExt),
            strokeWidth = serifStrokeW,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White,
            start = Offset(serifX2, botY - d * 0.01f),
            end = Offset(serifX2, botY + serifExt),
            strokeWidth = serifStrokeW,
            cap = StrokeCap.Round
        )

        // Crisp geometric B body (spine + upper & lower rounded bowls)
        val bPath = Path().apply {
            // Left top serif stub -> spine -> left bottom serif stub
            moveTo(spineX - d * 0.045f, topY)
            lineTo(spineX + d * 0.15f, topY)
            arcTo(
                rect = Rect(
                    left = spineX + d * 0.07f,
                    top = topY,
                    right = upperRightX,
                    bottom = midY
                ),
                startAngleDegrees = -90f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false
            )
            lineTo(spineX, midY)

            moveTo(spineX, midY)
            lineTo(spineX + d * 0.17f, midY)
            arcTo(
                rect = Rect(
                    left = spineX + d * 0.08f,
                    top = midY,
                    right = lowerRightX,
                    bottom = botY
                ),
                startAngleDegrees = -90f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false
            )
            lineTo(spineX - d * 0.045f, botY)

            moveTo(spineX, topY)
            lineTo(spineX, botY)
        }

        drawPath(
            path = bPath,
            color = Color.White,
            style = Stroke(
                width = strokeW,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

private fun DrawScope.drawVesFlag() {
    val w = size.width
    val h = size.height
    val band = h / 3f
    drawRect(color = Color(0xFFF7C927), topLeft = Offset(0f, 0f), size = Size(w, band + 1f))
    drawRect(color = Color(0xFF0E3386), topLeft = Offset(0f, band), size = Size(w, band + 1f))
    drawRect(color = Color(0xFFCF142B), topLeft = Offset(0f, band * 2f), size = Size(w, band + 1f))

    // 8-star white arc optically centered inside the middle royal blue band (0.33h..0.67h)
    val starRadius = (w * 0.032f).coerceAtLeast(1.05f)
    val arcCenterX = w * 0.5f
    val arcCenterY = h * 0.675f
    val arcRadius = w * 0.235f
    val starCount = 8
    val startAngleDeg = -144.0
    val endAngleDeg = -36.0
    for (i in 0 until starCount) {
        val t = i.toDouble() / (starCount - 1)
        val angleRad = (startAngleDeg + t * (endAngleDeg - startAngleDeg)) * PI / 180.0
        val sx = arcCenterX + (arcRadius * cos(angleRad)).toFloat()
        val sy = arcCenterY + (arcRadius * sin(angleRad)).toFloat()
        drawCircle(color = Color.White, radius = starRadius, center = Offset(sx, sy))
    }
}

private fun DrawScope.drawUsFlag() {
    val w = size.width
    val h = size.height
    val stripes = 11
    val stripeH = h / stripes
    for (i in 0 until stripes) {
        val color = if (i % 2 == 0) Color(0xFFC81E32) else Color.White
        drawRect(
            color = color,
            topLeft = Offset(0f, i * stripeH),
            size = Size(w, stripeH + 0.8f)
        )
    }
    // Navy blue canton
    val cantonW = w * 0.52f
    val cantonH = stripeH * 6f
    drawRect(color = Color(0xFF1A346B), topLeft = Offset.Zero, size = Size(cantonW, cantonH))

    // Star grid optically centered inside the circularly visible region of the canton
    val dotR = (w * 0.026f).coerceAtLeast(0.95f)
    for (row in 0..2) {
        for (col in 0..2) {
            val cx = cantonW * (0.36f + col * 0.24f)
            val cy = cantonH * (0.36f + row * 0.23f)
            drawCircle(color = Color.White, radius = dotR, center = Offset(cx, cy))
        }
    }
}

private fun DrawScope.drawEuroFlag() {
    val w = size.width
    val h = size.height
    drawRect(color = Color(0xFF003399), size = size)
    val cx = w / 2f
    val cy = h / 2f
    val ringR = w * 0.30f
    val starR = (w * 0.036f).coerceAtLeast(1.05f)
    for (i in 0 until 12) {
        val angle = (i * 30.0) * PI / 180.0
        val sx = cx + (ringR * cos(angle)).toFloat()
        val sy = cy + (ringR * sin(angle)).toFloat()
        drawCircle(color = Color(0xFFFFCC00), radius = starR, center = Offset(sx, sy))
    }
}

private fun DrawScope.drawColombiaFlag() {
    val w = size.width
    val h = size.height
    drawRect(color = Color(0xFFFCD116), topLeft = Offset(0f, 0f), size = Size(w, h * 0.50f + 1f))
    drawRect(color = Color(0xFF003893), topLeft = Offset(0f, h * 0.50f), size = Size(w, h * 0.25f + 1f))
    drawRect(color = Color(0xFFCE1126), topLeft = Offset(0f, h * 0.75f), size = Size(w, h * 0.25f + 1f))
}
