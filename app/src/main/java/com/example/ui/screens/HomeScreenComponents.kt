package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.MoneyFormatter
import com.example.domain.model.MarketRateAsset
import com.example.domain.model.NumberFormatStyle
import com.example.ui.components.AppElevatedDialog
import com.example.ui.components.MarketAssetCircleBadge
import com.example.ui.components.MiniSparkline
import com.example.ui.components.accentColor
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.KambioRadius
import com.example.ui.theme.KambioSpacing
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ObsidianDarkSurface
import com.example.ui.theme.PetrolDarker
import com.example.ui.theme.PetrolDeep
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WarmShadowColor
import com.example.ui.viewmodel.AssetMarketSummary
import kotlinx.coroutines.delay
import java.math.BigDecimal

/**
 * Custom layout that stacks the top and bottom converter cards with a fixed gap and
 * places the swap button mathematically dead-center on the seam between the two cards.
 * When given a bounded height (e.g., via Modifier.weight), it splits the available height
 * symmetrically between both cards so the converter adapts smoothly to any screen size.
 */
@Composable
internal fun ConverterCardsWithCenteredSwap(
    gap: Dp,
    modifier: Modifier = Modifier,
    topCard: @Composable () -> Unit,
    bottomCard: @Composable () -> Unit,
    swapButton: @Composable () -> Unit
) {
    Layout(
        content = {
            topCard()
            bottomCard()
            swapButton()
        },
        modifier = modifier
    ) { measurables, constraints ->
        val gapPx = gap.roundToPx()
        val swapPlaceable = measurables[2].measure(
            constraints.copy(minWidth = 0, minHeight = 0)
        )

        val hasBoundedHeight = constraints.hasBoundedHeight && constraints.maxHeight > gapPx
        val (topPlaceable, bottomPlaceable) = if (hasBoundedHeight) {
            val eachCardH = ((constraints.maxHeight - gapPx) / 2).coerceAtLeast(0)
            val boundedCardConstraints = constraints.copy(minHeight = eachCardH, maxHeight = eachCardH)
            measurables[0].measure(boundedCardConstraints) to measurables[1].measure(boundedCardConstraints)
        } else {
            val freeCardConstraints = constraints.copy(minHeight = 0)
            measurables[0].measure(freeCardConstraints) to measurables[1].measure(freeCardConstraints)
        }

        val totalWidth = maxOf(topPlaceable.width, bottomPlaceable.width, swapPlaceable.width)
        val totalHeight = topPlaceable.height + gapPx + bottomPlaceable.height

        layout(totalWidth, totalHeight) {
            topPlaceable.placeRelative(0, 0)
            bottomPlaceable.placeRelative(0, topPlaceable.height + gapPx)
            val seamCenterY = topPlaceable.height + (gapPx / 2)
            val swapX = (totalWidth - swapPlaceable.width) / 2
            val swapY = seamCenterY - (swapPlaceable.height / 2)
            swapPlaceable.placeRelative(swapX, swapY)
        }
    }
}

@Composable
internal fun SculptedConverterCard(
    isDark: Boolean,
    isHeroResult: Boolean = false,
    fillHeight: Boolean = false,
    content: @Composable () -> Unit
) {
    val shape = KambioRadius.CardShape
    val shadowMod = Modifier.shadow(
        elevation = if (isHeroResult) 14.dp else if (isDark) 6.dp else 8.dp,
        shape = shape,
        ambientColor = if (isHeroResult) PetrolDeep.copy(alpha = 0.30f) else WarmShadowColor.copy(alpha = 0.14f),
        spotColor = if (isHeroResult) PetrolDeep.copy(alpha = 0.30f) else WarmShadowColor.copy(alpha = 0.14f)
    )

    val cardBrush = when {
        isHeroResult -> Brush.linearGradient(
            colors = listOf(
                PetrolDeep,
                Color(0xFF16404E),
                PetrolDarker
            )
        )
        isDark -> Brush.linearGradient(
            colors = listOf(
                Color(0xFF1B3745),
                ObsidianDarkSurface
            )
        )
        else -> Brush.linearGradient(
            colors = listOf(
                PureWhite,
                Color(0xFFFFF8F0)
            )
        )
    }

    val borderBrush = when {
        isHeroResult -> Brush.verticalGradient(
            colors = listOf(
                PureWhite.copy(alpha = 0.24f),
                ApricotAccent.copy(alpha = 0.20f),
                Color.White.copy(alpha = 0.08f)
            )
        )
        isDark -> Brush.verticalGradient(
            colors = listOf(
                Color(0xFF3E687D),
                Color(0xFF284757)
            )
        )
        else -> Brush.verticalGradient(
            colors = listOf(
                ApricotAccent.copy(alpha = 0.52f),
                Color(0xFFC8C3B7)
            )
        )
    }

    Box(
        modifier = Modifier
            .then(if (fillHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
            .then(shadowMod)
            .clip(shape)
            .background(cardBrush)
            .border(width = 1.2.dp, brush = borderBrush, shape = shape)
            .then(
                if (fillHeight) Modifier
                else Modifier.animateContentSize(animationSpec = spring(dampingRatio = 0.82f, stiffness = 300f))
            )
    ) {
        content()
    }
}

@Composable
internal fun MarketTwoCardCarousel(
    tickers: List<AssetMarketSummary>,
    style: NumberFormatStyle,
    compact: Boolean,
    onClickAsset: (MarketRateAsset) -> Unit,
    modifier: Modifier = Modifier
) {
    var currentIndex by remember(tickers.size) { mutableIntStateOf(0) }
    var slideDirection by remember { mutableIntStateOf(1) }
    var userInteractionTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(tickers.size, userInteractionTick) {
        if (tickers.size <= 2) return@LaunchedEffect
        while (true) {
            delay(5800L)
            slideDirection = 1
            currentIndex = (currentIndex + 1) % tickers.size
        }
    }

    var dragAccumulator by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(KambioSpacing.Micro),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(tickers.size) {
                    if (tickers.size <= 2) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccumulator = 0f },
                        onDragEnd = {
                            if (dragAccumulator < -45f) {
                                slideDirection = 1
                                currentIndex = (currentIndex + 1) % tickers.size
                                userInteractionTick++
                            } else if (dragAccumulator > 45f) {
                                slideDirection = -1
                                currentIndex = (currentIndex - 1 + tickers.size) % tickers.size
                                userInteractionTick++
                            }
                            dragAccumulator = 0f
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            dragAccumulator += dragAmount
                        }
                    )
                }
        ) {
            val slideEasing = remember { CubicBezierEasing(0.20f, 0.0f, 0.0f, 1.0f) }
            AnimatedContent(
                targetState = currentIndex,
                transitionSpec = {
                    if (slideDirection >= 0) {
                        (slideInHorizontally(tween(680, easing = slideEasing)) { fullW -> fullW / 3 } +
                            fadeIn(tween(520, easing = slideEasing))) togetherWith
                            (slideOutHorizontally(tween(620, easing = slideEasing)) { fullW -> -fullW / 3 } +
                                fadeOut(tween(460, easing = slideEasing)))
                    } else {
                        (slideInHorizontally(tween(680, easing = slideEasing)) { fullW -> -fullW / 3 } +
                            fadeIn(tween(520, easing = slideEasing))) togetherWith
                            (slideOutHorizontally(tween(620, easing = slideEasing)) { fullW -> fullW / 3 } +
                                fadeOut(tween(460, easing = slideEasing)))
                    }
                },
                label = "two_card_market_carousel"
            ) { idx ->
                val first = tickers[idx % tickers.size]
                val second = if (tickers.size > 1) tickers[(idx + 1) % tickers.size] else null

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
                ) {
                    MarketMiniChartCard(
                        summary = first,
                        style = style,
                        compact = compact,
                        onClick = { onClickAsset(first.asset) },
                        modifier = Modifier.weight(1f)
                    )
                    if (second != null) {
                        MarketMiniChartCard(
                            summary = second,
                            style = style,
                            compact = compact,
                            onClick = { onClickAsset(second.asset) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (tickers.size > 2) {
            val activeAccent = tickers[currentIndex % tickers.size].asset.accentColor()
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tickers.indices.forEach { dotIdx ->
                    val active = dotIdx == currentIndex
                    val dotWidth by animateDpAsState(
                        targetValue = if (active) 16.dp else 5.dp,
                        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
                        label = "carousel_dot_w"
                    )
                    val dotColor by animateColorAsState(
                        targetValue = if (active) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f),
                        label = "carousel_dot_c"
                    )
                    Box(
                        modifier = Modifier
                            .height(4.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
            }
        }
    }
}

private data class CurrencyCardGlowPalette(
    val primaryGlow: Color,
    val secondaryGlow: Color,
    val darkBaseStart: Color,
    val darkBaseEnd: Color,
    val lightBaseStart: Color,
    val lightBaseEnd: Color
)

private fun MarketRateAsset.cardGlowPalette(): CurrencyCardGlowPalette = when (this) {
    MarketRateAsset.BCV -> CurrencyCardGlowPalette(
        primaryGlow = Color(0xFF1F8A9C),
        secondaryGlow = Color(0xFF34B3A0),
        darkBaseStart = Color(0xFF163A48),
        darkBaseEnd = Color(0xFF112631),
        lightBaseStart = Color(0xFFDDF1F4),
        lightBaseEnd = Color(0xFFF3FAFB)
    )
    MarketRateAsset.USDT -> CurrencyCardGlowPalette(
        primaryGlow = Color(0xFF26A17B),
        secondaryGlow = Color(0xFF47D9AD),
        darkBaseStart = Color(0xFF123B35),
        darkBaseEnd = Color(0xFF102527),
        lightBaseStart = Color(0xFFD9F3EA),
        lightBaseEnd = Color(0xFFF2FBF8)
    )
    MarketRateAsset.EUR -> CurrencyCardGlowPalette(
        primaryGlow = Color(0xFF3B74E3),
        secondaryGlow = Color(0xFF6B9BFF),
        darkBaseStart = Color(0xFF182F57),
        darkBaseEnd = Color(0xFF122138),
        lightBaseStart = Color(0xFFDEE9FD),
        lightBaseEnd = Color(0xFFF4F8FF)
    )
    MarketRateAsset.BTC -> CurrencyCardGlowPalette(
        primaryGlow = Color(0xFFF7931A),
        secondaryGlow = Color(0xFFFFC15E),
        darkBaseStart = Color(0xFF3E2A17),
        darkBaseEnd = Color(0xFF231D1A),
        lightBaseStart = Color(0xFFFDEBD4),
        lightBaseEnd = Color(0xFFFFF8EE)
    )
}

@Composable
private fun MarketMiniChartCard(
    summary: AssetMarketSummary,
    style: NumberFormatStyle,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "mini_card_scale"
    )

    val accent = summary.asset.accentColor()
    val palette = remember(summary.asset) { summary.asset.cardGlowPalette() }
    val hasVal = summary.currentValue > BigDecimal.ZERO
    val formattedVal = when {
        !hasVal -> "—"
        summary.asset == MarketRateAsset.BTC -> "$${MoneyFormatter.formatNumber(summary.currentValue, style, 0)}"
        else -> "${MoneyFormatter.formatNumber(summary.currentValue, style, 2)} Bs"
    }

    val shape = KambioRadius.SubCardShape
    val shadowMod = if (!isDark) {
        Modifier.shadow(
            elevation = if (pressed) 2.dp else 6.dp,
            shape = shape,
            ambientColor = palette.primaryGlow.copy(alpha = 0.22f),
            spotColor = palette.primaryGlow.copy(alpha = 0.20f)
        )
    } else {
        Modifier
    }

    val baseBrush = if (isDark) {
        Brush.linearGradient(
            colors = listOf(palette.darkBaseStart, palette.darkBaseEnd)
        )
    } else {
        Brush.linearGradient(
            colors = listOf(palette.lightBaseStart, palette.lightBaseEnd)
        )
    }

    val borderBrush = Brush.linearGradient(
        colors = if (pressed) {
            listOf(palette.primaryGlow.copy(alpha = 0.85f), palette.secondaryGlow.copy(alpha = 0.55f))
        } else if (isDark) {
            listOf(palette.primaryGlow.copy(alpha = 0.50f), palette.secondaryGlow.copy(alpha = 0.14f))
        } else {
            listOf(palette.primaryGlow.copy(alpha = 0.44f), palette.secondaryGlow.copy(alpha = 0.16f))
        }
    )

    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        interactionSource = interactionSource,
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderBrush),
        modifier = modifier
            .scale(scale)
            .heightIn(min = if (compact) 54.dp else 58.dp)
            .then(shadowMod)
            .clip(shape)
            .background(baseBrush)
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.primaryGlow.copy(alpha = if (isDark) 0.42f else 0.30f),
                            palette.primaryGlow.copy(alpha = if (isDark) 0.14f else 0.10f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.14f, size.height * 0.16f),
                        radius = size.width * 0.88f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.secondaryGlow.copy(alpha = if (isDark) 0.24f else 0.20f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.92f, size.height * 0.92f),
                        radius = size.width * 0.72f
                    )
                )
            }
            .testTag("home_ticker_${summary.asset.id.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = KambioSpacing.Medium,
                vertical = KambioSpacing.Small
            ),
            verticalArrangement = Arrangement.spacedBy(KambioSpacing.Micro)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MarketAssetCircleBadge(asset = summary.asset, size = 20.dp)
                    Text(
                        text = summary.asset.shortTitle,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) PureWhite.copy(alpha = 0.90f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f)
                    )
                }

                if (summary.sparklineValues.size >= 2) {
                    Spacer(modifier = Modifier.width(6.dp))
                    MiniSparkline(
                        values = summary.sparklineValues,
                        lineColor = if (isDark) palette.secondaryGlow else accent,
                        modifier = Modifier
                            .width(38.dp)
                            .height(16.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = formattedVal,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                val deltaDouble = summary.changePercent7d.toDouble()
                if (summary.sparklineValues.size >= 2 && deltaDouble != 0.0) {
                    val isUp = deltaDouble > 0.0
                    val deltaColor = if (isUp) PositiveGreen else CoralAccent
                    val sign = if (isUp) "+" else ""
                    Surface(
                        shape = CircleShape,
                        color = deltaColor.copy(alpha = if (isDark) 0.22f else 0.14f)
                    ) {
                        val pctText = MoneyFormatter.formatNumber(summary.changePercent7d.abs(), style, 1)
                        Text(
                            text = "$sign$pctText%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = deltaColor,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = KambioSpacing.Micro, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun QuickManualRateDialog(
    initialBcv: String,
    initialUsdt: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var bcvText by remember { mutableStateOf(initialBcv) }
    var usdtText by remember { mutableStateOf(initialUsdt) }

    AppElevatedDialog(
        title = "Ingresar tasa manual",
        subtitle = "Úsala sin internet hasta volver a modo automático",
        headerIcon = Icons.Default.Edit,
        headerAccent = ApricotAccent,
        confirmText = "Guardar",
        confirmEnabled = bcvText.isNotBlank(),
        confirmTestTag = "quick_manual_rate_save",
        onDismiss = onDismiss,
        onConfirm = { onSave(bcvText, usdtText) }
    ) {
        OutlinedTextField(
            value = bcvText,
            onValueChange = { bcvText = it },
            label = { Text("USD BCV (Bs)") },
            placeholder = { Text("Ej: 58,40") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = KambioRadius.InputShape,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = usdtText,
            onValueChange = { usdtText = it },
            label = { Text("USDT / Paralelo (opcional)") },
            placeholder = { Text("Ej: 64,20") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = KambioRadius.InputShape,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
