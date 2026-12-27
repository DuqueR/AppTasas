package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.Currency
import com.example.domain.model.MarketRateAsset
import com.example.ui.theme.DmSansFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Crisp, vector-rendered circular currency badges inspired by Revolut & Wise.
 * Avoids blurry or inconsistent platform emoji flags across Android versions.
 */
@Composable
fun CurrencyCircleBadge(
    currency: Currency,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    when (currency) {
        Currency.USD -> CircularFlagCanvas(size = size, modifier = modifier) { drawUsFlag() }
        Currency.VES -> CircularFlagCanvas(size = size, modifier = modifier) { drawVenezuelaFlag() }
        Currency.EUR -> CircularFlagCanvas(size = size, modifier = modifier) { drawEuroFlag() }
        Currency.COP -> CircularFlagCanvas(size = size, modifier = modifier) { drawColombiaFlag() }
        Currency.USDT -> CircularCryptoEmblem(
            symbol = "₮",
            gradientColors = listOf(Color(0xFF2AC293), Color(0xFF198765)),
            size = size,
            modifier = modifier
        )
        Currency.BTC -> CircularCryptoEmblem(
            symbol = "₿",
            gradientColors = listOf(Color(0xFFFFA726), Color(0xFFE67E00)),
            size = size,
            modifier = modifier
        )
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
private fun CircularFlagCanvas(
    size: Dp,
    modifier: Modifier = Modifier,
    drawFlag: DrawScope.() -> Unit
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(0.75.dp, Color.Black.copy(alpha = 0.08f), CircleShape)
    ) {
        Canvas(modifier = Modifier.size(size)) {
            drawFlag()
        }
    }
}

@Composable
private fun CircularCryptoEmblem(
    symbol: String,
    gradientColors: List<Color>,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val fontSize = (size.value * 0.56f).sp
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(gradientColors))
            .border(0.75.dp, Color.White.copy(alpha = 0.18f), CircleShape)
    ) {
        Text(
            text = symbol,
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = fontSize,
            color = Color.White,
            maxLines = 1
        )
    }
}

private fun DrawScope.drawVenezuelaFlag() {
    val w = size.width
    val h = size.height
    val band = h / 3f
    drawRect(color = Color(0xFFF7C927), topLeft = Offset(0f, 0f), size = Size(w, band + 1f))
    drawRect(color = Color(0xFF0E3386), topLeft = Offset(0f, band), size = Size(w, band + 1f))
    drawRect(color = Color(0xFFCF142B), topLeft = Offset(0f, band * 2f), size = Size(w, band + 1f))

    // Iconic 8-star Venezuelan arc centered in the royal blue stripe
    val starRadius = (w * 0.032f).coerceAtLeast(1.1f)
    val arcCenterX = w * 0.5f
    val arcCenterY = h * 0.62f
    val arcRadius = w * 0.25f
    val starCount = 8
    val startAngleDeg = -146.0
    val endAngleDeg = -34.0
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
    val cantonW = w * 0.50f
    val cantonH = stripeH * 6f
    drawRect(color = Color(0xFF1A346B), topLeft = Offset.Zero, size = Size(cantonW, cantonH))

    // Crisp star dots grid
    val dotR = (w * 0.025f).coerceAtLeast(0.9f)
    for (row in 0..2) {
        for (col in 0..2) {
            val cx = cantonW * (0.24f + col * 0.27f)
            val cy = cantonH * (0.26f + row * 0.25f)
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
    val starR = (w * 0.036f).coerceAtLeast(1.1f)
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
