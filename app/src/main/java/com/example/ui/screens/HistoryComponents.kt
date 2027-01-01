package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.HistoryOperation
import com.example.domain.MoneyFormatter
import com.example.domain.model.Currency
import com.example.domain.model.NumberFormatStyle
import com.example.domain.model.OperationType
import com.example.ui.components.CurrencyCircleBadge
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.DialogSurfaceDark
import com.example.ui.theme.DialogSurfaceLight
import com.example.ui.theme.KambioRadius
import com.example.ui.theme.KambioSpacing
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ObsidianDarkBg
import com.example.ui.theme.PeachCream
import com.example.ui.theme.PeachDarkTint
import com.example.ui.theme.PetrolDarker
import com.example.ui.theme.PetrolDeep
import com.example.ui.theme.PureWhite
import com.example.ui.theme.TurquoiseBright
import com.example.ui.theme.TurquoisePrimary
import com.example.ui.theme.WarmShadowColor
import com.example.ui.viewmodel.HistoryDatePreset
import com.example.ui.viewmodel.HistoryUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val historyTimeFormatter = ThreadLocal.withInitial {
    SimpleDateFormat("hh:mm a", Locale.forLanguageTag("es-VE"))
}

@Composable
internal fun HistorySummaryHeroCard(
    state: HistoryUiState,
    onOpenDateRange: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val cardShape = KambioRadius.CardShape
    val heroGradient = Brush.linearGradient(
        colors = listOf(PetrolDeep, Color(0xFF163E4B), PetrolDarker)
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (isDark) 14.dp else 12.dp,
                shape = cardShape,
                ambientColor = PetrolDeep.copy(alpha = 0.28f),
                spotColor = PetrolDeep.copy(alpha = 0.28f)
            )
            .clip(cardShape)
            .background(heroGradient)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        PureWhite.copy(alpha = 0.22f),
                        Color.White.copy(alpha = 0.05f)
                    )
                ),
                shape = cardShape
            )
            .animateContentSize(animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f))
    ) {
        Column(
            modifier = Modifier.padding(KambioSpacing.HeroCardPadding),
            verticalArrangement = Arrangement.spacedBy(KambioSpacing.SectionGap)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Actividad del período",
                        style = MaterialTheme.typography.labelMedium,
                        color = PureWhite.copy(alpha = 0.72f)
                    )
                    Text(
                        text = "${state.operations.size} registros",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite
                    )
                }

                Surface(
                    onClick = onOpenDateRange,
                    shape = CircleShape,
                    color = ApricotAccent,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Small),
                        modifier = Modifier.padding(horizontal = KambioSpacing.Standard, vertical = KambioSpacing.Small)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = PureWhite,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = state.activeDateRangeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite,
                            maxLines = 1
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryStatChip(
                    label = "Conversiones",
                    count = state.conversionsCount,
                    modifier = Modifier.weight(1f)
                )
                SummaryStatChip(
                    label = "Escaneos",
                    count = state.scansCount,
                    modifier = Modifier.weight(1f)
                )
                SummaryStatChip(
                    label = "Vueltos",
                    count = state.changeCount,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SummaryStatChip(
    label: String,
    count: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = KambioRadius.SubCardShape,
        color = PureWhite.copy(alpha = 0.09f),
        border = BorderStroke(0.8.dp, PureWhite.copy(alpha = 0.12f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = KambioSpacing.Medium, vertical = KambioSpacing.Small),
            verticalArrangement = Arrangement.spacedBy(KambioSpacing.Micro)
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = PureWhite
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = PureWhite.copy(alpha = 0.68f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun HistoryAnimatedPill(
    label: String,
    icon: ImageVector?,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    subtleStyle: Boolean = false
) {
    val isDark = LocalIsDarkTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "hist_pill_scale"
    )

    val activeBg = when {
        subtleStyle -> (if (isDark) TurquoiseBright else TurquoisePrimary).copy(alpha = 0.16f)
        isDark -> TurquoiseBright
        else -> DeepNavy
    }
    val activeFg = when {
        subtleStyle -> if (isDark) TurquoiseBright else TurquoisePrimary
        isDark -> ObsidianDarkBg
        else -> PureWhite
    }
    val bgColor by animateColorAsState(
        targetValue = if (selected) activeBg else MaterialTheme.colorScheme.surface,
        animationSpec = spring(stiffness = 360f),
        label = "hist_pill_bg"
    )
    val fgColor by animateColorAsState(
        targetValue = if (selected) activeFg else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = spring(stiffness = 360f),
        label = "hist_pill_fg"
    )

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected && subtleStyle) {
                (if (isDark) TurquoiseBright else TurquoisePrimary).copy(alpha = 0.6f)
            } else if (selected) {
                Color.Transparent
            } else {
                MaterialTheme.colorScheme.outline
            }
        ),
        modifier = Modifier
            .scale(scale)
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Small),
            modifier = Modifier.padding(horizontal = KambioSpacing.Standard, vertical = KambioSpacing.Small)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = fgColor,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun FintechHistoryActivityCard(
    op: HistoryOperation,
    style: NumberFormatStyle,
    decimals: Int,
    onRepeat: () -> Unit,
    onCopyPagoMovil: (String) -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val cardShape = KambioRadius.SubCardShape
    val shadowMod = if (!isDark) {
        Modifier.shadow(
            elevation = 6.dp,
            shape = cardShape,
            ambientColor = WarmShadowColor.copy(alpha = 0.08f),
            spotColor = WarmShadowColor.copy(alpha = 0.08f)
        )
    } else {
        Modifier
    }

    val timeText = remember(op.timestampMillis) {
        historyTimeFormatter.get()?.format(Date(op.timestampMillis)).orEmpty()
    }
    val sourceFormatted = MoneyFormatter.formatWithCurrency(op.sourceAmount, op.sourceCurrency, style, decimals)
    val targetFormatted = MoneyFormatter.formatWithCurrency(op.targetAmount, op.targetCurrency, style, decimals)
    val rateFormatted = MoneyFormatter.formatNumber(op.rateUsed, style, decimals)

    val typeColor = when (op.type) {
        OperationType.CONVERSION -> if (isDark) TurquoiseBright else TurquoisePrimary
        OperationType.OCR_SCAN -> Color(0xFF2B67E5)
        OperationType.CHANGE_CALC -> Color(0xFFF0911E)
    }

    val usePeachCard = (op.id % 2L == 0L)
    val cardColor = when {
        usePeachCard && isDark -> PeachDarkTint
        usePeachCard -> PeachCream
        else -> MaterialTheme.colorScheme.surface
    }

    Surface(
        shape = cardShape,
        color = cardColor,
        border = BorderStroke(
            1.dp,
            when {
                usePeachCard && !isDark -> ApricotAccent.copy(alpha = 0.45f)
                usePeachCard && isDark -> ApricotAccent.copy(alpha = 0.42f)
                else -> MaterialTheme.colorScheme.outline
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .then(shadowMod)
            .testTag("history_item_${op.id}")
    ) {
        Column(
            modifier = Modifier.padding(KambioSpacing.CardPadding),
            verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.width(50.dp).height(34.dp)) {
                    CurrencyCircleBadge(
                        currency = op.sourceCurrency,
                        size = 30.dp,
                        modifier = Modifier.align(Alignment.CenterStart)
                    )
                    CurrencyCircleBadge(
                        currency = op.targetCurrency,
                        size = 30.dp,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .offset(x = (-2).dp)
                            .border(2.dp, cardColor, CircleShape)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = op.sourceCurrency.shortLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = op.targetCurrency.shortLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Surface(
                            shape = CircleShape,
                            color = typeColor.copy(alpha = 0.13f)
                        ) {
                            Text(
                                text = op.type.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = typeColor,
                                modifier = Modifier.padding(horizontal = KambioSpacing.Small, vertical = KambioSpacing.Micro)
                            )
                        }
                    }

                    Text(
                        text = "$timeText · Tasa $rateFormatted · ${if (op.isManualRate) "Manual" else "Oficial"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = targetFormatted,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) TurquoiseBright else TurquoisePrimary,
                        maxLines = 1
                    )
                    Text(
                        text = sourceFormatted,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    onClick = onRepeat,
                    shape = CircleShape,
                    color = (if (isDark) TurquoiseBright else TurquoisePrimary).copy(alpha = 0.12f),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Micro),
                        modifier = Modifier.padding(horizontal = KambioSpacing.Medium, vertical = KambioSpacing.Small)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Replay,
                            contentDescription = null,
                            tint = if (isDark) TurquoiseBright else TurquoisePrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Repetir",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) TurquoiseBright else TurquoisePrimary
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    val vesAmount = when {
                        op.targetCurrency == Currency.VES -> op.targetAmount
                        op.sourceCurrency == Currency.VES -> op.sourceAmount
                        else -> null
                    }
                    if (vesAmount != null) {
                        val cleanPagoMovil = MoneyFormatter.formatForPagoMovil(
                            value = vesAmount,
                            style = style,
                            includeDecimals = true
                        )
                        IconButton(
                            onClick = { onCopyPagoMovil(cleanPagoMovil) },
                            modifier = Modifier.testTag("history_copy_pagomovil_${op.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copiar bolívares para Pago Móvil",
                                tint = ApricotAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(onClick = onShare) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Compartir operación",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Eliminar operación",
                            tint = CoralAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun HistoryEmptyStateCard(
    hasActiveFilters: Boolean,
    activeDateLabel: String,
    onResetFilters: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = KambioRadius.CardShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_empty_state")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap),
            modifier = Modifier.padding(KambioSpacing.EmptyStatePadding)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background((if (isDark) TurquoiseBright else TurquoisePrimary).copy(alpha = 0.14f))
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                    contentDescription = null,
                    tint = if (isDark) TurquoiseBright else TurquoisePrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = if (hasActiveFilters) "Sin movimientos en este rango" else "Tu historial está vacío",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (hasActiveFilters) {
                    "No encontramos operaciones para \"$activeDateLabel\" con los filtros activos."
                } else {
                    "Cada conversión guardada, escaneo de precio o cálculo de vuelto aparecerá aquí ordenado por fecha."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (hasActiveFilters) {
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onResetFilters,
                    shape = CircleShape,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ver todo el historial", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HistoryDateRangePickerModal(
    state: HistoryUiState,
    onApply: (Long?, Long?) -> Unit,
    onClearCustomRange: () -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val pickerState = rememberDateRangePickerState(
        initialSelectedStartDateMillis = state.customStartMillis,
        initialSelectedEndDateMillis = state.customEndMillis
    )
    val dialogBg = if (isDark) DialogSurfaceDark else DialogSurfaceLight
    DatePickerDialog(
        onDismissRequest = onDismiss,
        shape = KambioRadius.CardShape,
        colors = DatePickerDefaults.colors(containerColor = dialogBg),
        confirmButton = {
            Button(
                onClick = {
                    onApply(
                        pickerState.selectedStartDateMillis,
                        pickerState.selectedEndDateMillis
                    )
                    onDismiss()
                },
                enabled = pickerState.selectedStartDateMillis != null,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ApricotAccent,
                    contentColor = PureWhite
                )
            ) {
                Text("Aplicar", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (state.selectedDatePreset == HistoryDatePreset.CUSTOM) {
                    TextButton(
                        onClick = {
                            onClearCustomRange()
                            onDismiss()
                        }
                    ) {
                        Text("Limpiar", color = CoralAccent)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancelar")
                }
            }
        }
    ) {
        DateRangePicker(
            state = pickerState,
            colors = DatePickerDefaults.colors(containerColor = dialogBg),
            title = {
                Text(
                    text = "Filtrar por fechas",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 24.dp, top = 16.dp, end = 24.dp)
                )
            },
            headline = {
                Text(
                    text = "Elige fecha de inicio y fin",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 24.dp, bottom = 12.dp, end = 24.dp)
                )
            },
            showModeToggle = true,
            modifier = Modifier.height(460.dp)
        )
    }
}
