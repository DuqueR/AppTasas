package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.MoneyFormatter
import com.example.domain.model.MarketRateAsset
import com.example.domain.model.NumberFormatStyle
import com.example.domain.model.RateHistoryPoint
import com.example.ui.components.AutoSizeMoneyText
import com.example.ui.components.MarketAssetCircleBadge
import com.example.ui.components.MiniSparkline
import com.example.ui.components.accentColor
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.ApricotBright
import com.example.ui.theme.ApricotDeep
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KambioRadius
import com.example.ui.theme.KambioSpacing
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ObsidianDarkSurface
import com.example.ui.theme.PeachCream
import com.example.ui.theme.PeachDarkTint
import com.example.ui.theme.PetrolDeep
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WarmShadowColor
import com.example.ui.viewmodel.AssetMarketSummary
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

internal data class DailyCalendarParts(
    val dayNumber: String,
    val monthShort: String,
    val weekdayShort: String
)

private val esVeLocale: Locale = Locale.forLanguageTag("es-VE")
private val utcTimeZone: TimeZone = TimeZone.getTimeZone("UTC")

private val isoDateParser: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = utcTimeZone
        isLenient = false
    }
}

private val dayFormat: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
    SimpleDateFormat("dd", esVeLocale).apply { timeZone = utcTimeZone }
}

private val monthFormat: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
    SimpleDateFormat("MMM", esVeLocale).apply { timeZone = utcTimeZone }
}

private val weekdayFormat: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
    SimpleDateFormat("EEE", esVeLocale).apply { timeZone = utcTimeZone }
}

internal fun parseIsoCalendarParts(dateIso: String, fallbackLabel: String): DailyCalendarParts {
    return runCatching {
        val date = isoDateParser.get()!!.parse(dateIso.trim().take(10))
        if (date != null) {
            val rawMonth = monthFormat.get()!!.format(date).replace(".", "").uppercase(esVeLocale).take(3)
            val rawWeek = weekdayFormat.get()!!.format(date).replace(".", "").replaceFirstChar { it.uppercase(esVeLocale) }.take(3)
            DailyCalendarParts(
                dayNumber = dayFormat.get()!!.format(date),
                monthShort = rawMonth,
                weekdayShort = rawWeek
            )
        } else {
            fallbackParts(fallbackLabel)
        }
    }.getOrElse { fallbackParts(fallbackLabel) }
}

private fun fallbackParts(fallbackLabel: String): DailyCalendarParts {
    val tokens = fallbackLabel.trim().split(" ").filter { it.isNotBlank() }
    return DailyCalendarParts(
        dayNumber = tokens.firstOrNull() ?: "--",
        monthShort = tokens.getOrNull(1)?.uppercase(esVeLocale)?.take(3) ?: "",
        weekdayShort = ""
    )
}

@Composable
internal fun DailyHistoryRowCard(
    point: RateHistoryPoint,
    asset: MarketRateAsset,
    style: NumberFormatStyle,
    decimals: Int,
    dayDeltaAbs: BigDecimal,
    dayDeltaPct: BigDecimal,
    hasPreviousDay: Boolean,
    rangeFraction: Float,
    isPeriodHigh: Boolean,
    isPeriodLow: Boolean,
    isLatest: Boolean,
    isSelected: Boolean,
    usePeachTint: Boolean,
    onSelectRow: () -> Unit,
    onJumpToChart: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val calParts = remember(point.dateIso, point.dateLabel) {
        parseIsoCalendarParts(point.dateIso, point.dateLabel)
    }

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val cardScale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.98f
            isSelected -> 1.01f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "daily_row_scale"
    )
    val animatedRange by animateFloatAsState(
        targetValue = rangeFraction,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 300f),
        label = "daily_row_range"
    )

    val borderColor by animateColorAsState(
        targetValue = when {
            isSelected -> ApricotAccent
            usePeachTint && !isDark -> ApricotAccent.copy(alpha = 0.45f)
            usePeachTint && isDark -> ApricotAccent.copy(alpha = 0.42f)
            else -> MaterialTheme.colorScheme.outline
        },
        animationSpec = spring(stiffness = 360f),
        label = "daily_row_border"
    )

    val cardBrush = when {
        isSelected && isDark -> Brush.linearGradient(
            colors = listOf(Color(0xFF284654), Color(0xFF193542))
        )
        isSelected -> Brush.linearGradient(
            colors = listOf(Color(0xFFFFF4E6), PeachCream)
        )
        isDark && usePeachTint -> Brush.linearGradient(
            colors = listOf(PeachDarkTint, Color(0xFF1E2225))
        )
        isDark -> Brush.linearGradient(
            colors = listOf(Color(0xFF1A3440), ObsidianDarkSurface)
        )
        usePeachTint -> Brush.linearGradient(
            colors = listOf(PeachCream, Color(0xFFFFF6EC))
        )
        else -> Brush.linearGradient(
            colors = listOf(Color(0xFFEAF1F3), Color(0xFFF5F8F9))
        )
    }

    val formattedRate = if (asset == MarketRateAsset.BTC) {
        "$${MoneyFormatter.formatNumber(point.value, style, 2)}"
    } else {
        "${MoneyFormatter.formatNumber(point.value, style, decimals)} ${asset.unitSuffix}"
    }

    val deltaSignCmp = dayDeltaAbs.compareTo(BigDecimal.ZERO)
    val isUp = deltaSignCmp > 0
    val isFlat = deltaSignCmp == 0
    val deltaTint = when {
        isFlat -> MaterialTheme.colorScheme.onSurfaceVariant
        isUp -> PositiveGreen
        else -> CoralAccent
    }

    val shape = KambioRadius.SubCardShape
    val shadowMod = if (!isDark) {
        Modifier.shadow(
            elevation = if (isSelected) 8.dp else 3.dp,
            shape = shape,
            ambientColor = if (isSelected) ApricotAccent.copy(alpha = 0.26f) else WarmShadowColor.copy(alpha = 0.06f),
            spotColor = if (isSelected) ApricotAccent.copy(alpha = 0.26f) else WarmShadowColor.copy(alpha = 0.06f)
        )
    } else {
        Modifier
    }

    Surface(
        onClick = onSelectRow,
        interactionSource = interactionSource,
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(if (isSelected) 1.6.dp else 1.dp, borderColor),
        modifier = modifier
            .scale(cardScale)
            .fillMaxWidth()
            .then(shadowMod)
            .clip(shape)
            .background(cardBrush)
            .animateContentSize(
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)
            )
            .testTag("daily_history_row_${point.dateIso}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(KambioSpacing.CardPadding),
            verticalArrangement = Arrangement.spacedBy(KambioSpacing.Small)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
            ) {
                val calTileBg by animateColorAsState(
                    targetValue = when {
                        isSelected -> ApricotAccent
                        isDark -> PureWhite.copy(alpha = 0.09f)
                        else -> PureWhite.copy(alpha = 0.85f)
                    },
                    animationSpec = spring(stiffness = 480f),
                    label = "cal_tile_bg"
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(52.dp)
                        .clip(KambioRadius.InputShape)
                        .background(calTileBg)
                        .border(
                            width = 0.8.dp,
                            color = if (isSelected) Color.Transparent else MaterialTheme.colorScheme.outline.copy(alpha = 0.28f),
                            shape = KambioRadius.InputShape
                        )
                        .padding(vertical = KambioSpacing.Small)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (calParts.weekdayShort.isNotBlank()) {
                            Text(
                                text = calParts.weekdayShort,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) PureWhite.copy(alpha = 0.88f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = calParts.dayNumber,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) PureWhite else MaterialTheme.colorScheme.onSurface
                        )
                        if (calParts.monthShort.isNotBlank()) {
                            Text(
                                text = calParts.monthShort,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) PureWhite.copy(alpha = 0.90f) else if (isDark) ApricotBright else ApricotDeep
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = formattedRate,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val tagLabel = when {
                            isLatest -> "Reciente"
                            isPeriodHigh -> "Máx"
                            isPeriodLow -> "Mín"
                            else -> null
                        }
                        if (tagLabel != null) {
                            val tagColor = when {
                                isLatest -> if (isDark) ApricotBright else ApricotDeep
                                isPeriodHigh -> CoralAccent
                                else -> PositiveGreen
                            }
                            Surface(
                                shape = CircleShape,
                                color = tagColor.copy(alpha = if (isDark) 0.20f else 0.14f)
                            ) {
                                Text(
                                    text = tagLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = tagColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(
                                if (isDark) PureWhite.copy(alpha = 0.10f)
                                else PetrolDeep.copy(alpha = 0.10f)
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedRange)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = if (isSelected) {
                                            listOf(ApricotAccent, ApricotBright)
                                        } else {
                                            listOf(PetrolDeep.copy(alpha = 0.72f), ApricotAccent)
                                        }
                                    )
                                )
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (hasPreviousDay) {
                        Surface(
                            shape = CircleShape,
                            color = if (isFlat) {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.12f)
                            } else {
                                deltaTint.copy(alpha = if (isDark) 0.22f else 0.14f)
                            }
                        ) {
                            val pctText = when {
                                isFlat -> "0,00%"
                                isUp -> "▲ +${MoneyFormatter.formatNumber(dayDeltaPct, style, 2)}%"
                                else -> "▼ ${MoneyFormatter.formatNumber(dayDeltaPct, style, 2)}%"
                            }
                            Text(
                                text = pctText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = deltaTint,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }

                        val absText = when {
                            isFlat -> "Sin cambio"
                            isUp -> "+${MoneyFormatter.formatNumber(dayDeltaAbs, style, 2)} ${asset.unitSuffix}"
                            else -> "${MoneyFormatter.formatNumber(dayDeltaAbs, style, 2)} ${asset.unitSuffix}"
                        }
                        Text(
                            text = absText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isFlat) MaterialTheme.colorScheme.onSurfaceVariant else deltaTint.copy(alpha = 0.9f),
                            fontWeight = FontWeight.Medium
                        )
                    } else {
                        Text(
                            text = "Inicio",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isSelected,
                enter = expandVertically(spring(dampingRatio = 0.76f, stiffness = 420f)) + fadeIn(tween(180)),
                exit = shrinkVertically(spring(dampingRatio = 0.85f, stiffness = 460f)) + fadeOut(tween(140))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(KambioRadius.InputShape)
                        .background(
                            if (isDark) PureWhite.copy(alpha = 0.08f) else PureWhite.copy(alpha = 0.72f)
                        )
                        .padding(horizontal = KambioSpacing.Medium, vertical = KambioSpacing.Small),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Marcado en el gráfico (${point.dateLabel})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        onClick = onJumpToChart,
                        shape = CircleShape,
                        color = ApricotAccent
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Micro),
                            modifier = Modifier.padding(horizontal = KambioSpacing.Medium, vertical = KambioSpacing.Small)
                        ) {
                            Text(
                                text = "Ver gráfico",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = PureWhite
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowUpward,
                                contentDescription = "Subir al gráfico",
                                tint = PureWhite,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PeriodStatCard(
    label: String,
    value: String,
    suffix: String,
    onDarkHero: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = KambioRadius.InputShape,
        color = if (onDarkHero) PureWhite.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = if (onDarkHero) BorderStroke(1.dp, PureWhite.copy(alpha = 0.14f)) else null,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = KambioSpacing.Medium, vertical = KambioSpacing.Small),
            verticalArrangement = Arrangement.spacedBy(KambioSpacing.Micro)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (onDarkHero) PureWhite.copy(alpha = 0.70f) else MaterialTheme.colorScheme.onSurfaceVariant
            )
            AutoSizeMoneyText(
                text = "$value $suffix",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (onDarkHero) PureWhite else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Start,
                maxFontSize = 14.sp,
                minFontSize = 11.sp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
internal fun MarketAssetSummaryCard(
    summary: AssetMarketSummary,
    style: NumberFormatStyle,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = summary.asset.accentColor()
    val hasVal = summary.currentValue > BigDecimal.ZERO
    val isUp = summary.changePercent7d >= BigDecimal.ZERO
    val deltaColor = if (isUp) PositiveGreen else CoralAccent

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "summary_card_scale"
    )
    val animatedBorderColor by animateColorAsState(
        targetValue = if (isSelected) accent else MaterialTheme.colorScheme.outline,
        animationSpec = spring(stiffness = 460f),
        label = "summary_card_border"
    )

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = KambioRadius.SubCardShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = animatedBorderColor
        ),
        modifier = modifier
            .scale(scale)
            .fillMaxWidth()
            .testTag("market_summary_card_${summary.asset.id.lowercase()}")
    ) {
        Row(
            modifier = Modifier.padding(KambioSpacing.CardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
        ) {
            MarketAssetCircleBadge(
                asset = summary.asset,
                size = 40.dp
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.asset.shortTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = summary.secondaryCaption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (summary.sparklineValues.size >= 2) {
                MiniSparkline(
                    values = summary.sparklineValues,
                    lineColor = accent,
                    modifier = Modifier
                        .width(56.dp)
                        .height(28.dp)
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                val formatted = when {
                    !hasVal -> "—"
                    summary.asset == MarketRateAsset.BTC -> "$${MoneyFormatter.formatNumber(summary.currentValue, style, 2)}"
                    else -> "${MoneyFormatter.formatNumber(summary.currentValue, style, 2)} Bs"
                }
                Text(
                    text = formatted,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (summary.sparklineValues.size >= 2) {
                    Text(
                        text = "${if (isUp) "+" else ""}${MoneyFormatter.formatNumber(summary.changePercent7d, style, 2)}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = deltaColor
                    )
                }
            }
        }
    }
}
