package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.MoneyFormatter
import com.example.domain.model.Currency
import com.example.domain.model.ExchangeRates
import com.example.domain.model.NumberFormatStyle
import com.example.domain.model.RateSourceType
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.ApricotDeep
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ObsidianDarkElevated
import com.example.ui.theme.ObsidianDarkSurface
import com.example.ui.theme.PeachCream
import com.example.ui.theme.PureWhite
import com.example.ui.theme.TurquoiseBright
import com.example.ui.theme.TurquoisePrimary
import com.example.ui.theme.WarmShadowColor

object ShareHelper {
    private fun isSystemNight(context: Context): Boolean {
        val nightModeFlags = context.resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK
        return nightModeFlags == android.content.res.Configuration.UI_MODE_NIGHT_YES
    }

    fun shareConversionCard(
        context: Context,
        payload: ShareCardPayload.Conversion,
        darkTheme: Boolean = isSystemNight(context)
    ) {
        ShareCardRenderer.sharePayloadAsImage(
            context = context,
            payload = payload,
            darkTheme = darkTheme,
            chooserTitle = "Compartir conversión"
        )
    }

    fun shareMarketCard(
        context: Context,
        payload: ShareCardPayload.Market,
        darkTheme: Boolean = isSystemNight(context)
    ) {
        ShareCardRenderer.sharePayloadAsImage(
            context = context,
            payload = payload,
            darkTheme = darkTheme,
            chooserTitle = "Compartir tasa y gráfico"
        )
    }

    fun shareText(
        context: Context,
        text: String,
        chooserTitle: String = "Compartir tarjeta",
        darkTheme: Boolean = isSystemNight(context)
    ) {
        val badge = when {
            chooserTitle.contains("vuelto", ignoreCase = true) -> "Cálculo de vuelto"
            chooserTitle.contains("lista", ignoreCase = true) -> "Lista de compra"
            chooserTitle.contains("tasas", ignoreCase = true) -> "Tasas de cambio"
            else -> "Calculadora Venezuela"
        }
        val payload = ShareCardRenderer.parseSummaryFromText(text, fallbackBadge = badge)
        ShareCardRenderer.sharePayloadAsImage(
            context = context,
            payload = payload,
            darkTheme = darkTheme,
            chooserTitle = chooserTitle
        )
    }
}

@Composable
fun CurrencySelectorPill(
    selected: Currency,
    currencies: List<Currency>,
    onSelect: (Currency) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    showBadgeOutside: Boolean = false,
    onDarkHero: Boolean = false
) {
    var expanded by remember { mutableStateOf(false) }
    val isDark = LocalIsDarkTheme.current

    val pillBg = when {
        onDarkHero -> PureWhite.copy(alpha = 0.14f)
        isDark -> Color.White.copy(alpha = 0.08f)
        else -> PeachCream.copy(alpha = 0.78f)
    }
    val pillBorder = when {
        onDarkHero -> PureWhite.copy(alpha = 0.24f)
        isDark -> Color.White.copy(alpha = 0.10f)
        else -> ApricotAccent.copy(alpha = 0.28f)
    }
    val labelColor = if (onDarkHero) PureWhite else MaterialTheme.colorScheme.onSurface
    val chevronTint = if (onDarkHero) PureWhite.copy(alpha = 0.80f) else MaterialTheme.colorScheme.onSurfaceVariant

    Box(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (showBadgeOutside) {
                CurrencyCircleBadge(currency = selected, size = 34.dp)
            }
            Surface(
                onClick = { expanded = true },
                shape = CircleShape,
                color = pillBg,
                border = BorderStroke(1.dp, pillBorder),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(testTag)
                    .semantics { contentDescription = "Seleccionar moneda, actual ${selected.displayName}" }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(
                        start = if (showBadgeOutside) 14.dp else 8.dp,
                        end = 10.dp,
                        top = 8.dp,
                        bottom = 8.dp
                    )
                ) {
                    if (!showBadgeOutside) {
                        CurrencyCircleBadge(currency = selected, size = 24.dp)
                    }
                    Text(
                        text = selected.shortLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = labelColor
                    )
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = chevronTint,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp)
        ) {
            currencies.forEach { currency ->
                DropdownMenuItem(
                    leadingIcon = {
                        CurrencyCircleBadge(currency = currency, size = 26.dp)
                    },
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = currency.shortLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (currency == selected) TurquoisePrimary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = currency.displayName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(currency)
                    }
                )
            }
        }
    }
}

@Composable
fun RateStatusBanner(
    rates: ExchangeRates,
    ratePairText: String,
    isRefreshing: Boolean,
    onRefreshClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = ratePairText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val isManual = rates.sourceType == RateSourceType.MANUAL
                    val badgeColor = when {
                        isManual -> MaterialTheme.colorScheme.primaryContainer
                        rates.isOfflineFallback -> MaterialTheme.colorScheme.tertiaryContainer
                        else -> MaterialTheme.colorScheme.primaryContainer
                    }
                    val badgeIcon = when {
                        isManual -> Icons.Default.Edit
                        rates.isOfflineFallback -> Icons.Default.CloudOff
                        else -> Icons.Default.Verified
                    }
                    val badgeTint = if (rates.isOfflineFallback && !isManual) {
                        CoralAccent
                    } else {
                        TurquoisePrimary
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = badgeColor
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = badgeIcon,
                                contentDescription = null,
                                tint = badgeTint,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = rates.sourceName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!isManual && rates.updatedAtEpochMillis > 0L) {
                        Text(
                            text = MoneyFormatter.formatRelativeUpdate(rates.updatedAtEpochMillis),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            IconButton(
                onClick = onRefreshClick,
                enabled = !isRefreshing,
                modifier = Modifier.testTag("refresh_rate_button")
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = TurquoisePrimary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Actualizar tasa",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (rates.isOfflineFallback && rates.sourceType != RateSourceType.MANUAL) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                border = BorderStroke(1.dp, CoralAccent.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("offline_rate_warning")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudOff,
                        contentDescription = null,
                        tint = CoralAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = rates.errorMessage ?: "Sin conexión. Usando la última tasa guardada.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }
    }
}

/**
 * Tactile sculpted pill-shaped keypad (Concepto B light elevated white pills / Concepto A dark slate pills)
 * with spring compression micro-animation, haptic feedback, and long-press clear on backspace.
 */
@Composable
fun IntegratedNumericKeypad(
    formatStyle: NumberFormatStyle,
    onDigit: (String) -> Unit,
    onDecimal: () -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    keyHeight: Dp = 50.dp,
    rowSpacing: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    val decimalLabel = formatStyle.decimalSeparator.toString()
    val isDark = LocalIsDarkTheme.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(rowSpacing)
    ) {
        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9")
        )

        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { digit ->
                    TactilePillKey(
                        label = digit,
                        keyHeight = keyHeight,
                        elevated = true,
                        onClick = { onDigit(digit) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("keypad_key_$digit")
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TactilePillKey(
                label = decimalLabel,
                keyHeight = keyHeight,
                elevated = isDark,
                onClick = onDecimal,
                modifier = Modifier
                    .weight(1f)
                    .testTag("keypad_key_decimal")
            )
            TactilePillKey(
                label = "0",
                keyHeight = keyHeight,
                elevated = true,
                onClick = { onDigit("0") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("keypad_key_0")
            )
            TactileBackspaceKey(
                keyHeight = keyHeight,
                elevated = true,
                onBackspace = onBackspace,
                onClear = onClear,
                modifier = Modifier
                    .weight(1f)
                    .testTag("keypad_key_backspace")
            )
        }
    }
}

@Composable
private fun TactilePillKey(
    label: String,
    keyHeight: Dp,
    elevated: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.50f, stiffness = 780f),
        label = "key_scale"
    )

    val labelColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (pressed) {
            if (isDark) ApricotAccent else ApricotDeep
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = spring(stiffness = 750f),
        label = "key_fg"
    )

    val keyBrush = when {
        pressed -> Brush.verticalGradient(
            colors = if (isDark) {
                listOf(ApricotAccent.copy(alpha = 0.28f), ApricotAccent.copy(alpha = 0.14f))
            } else {
                listOf(PeachCream, Color(0xFFFCE2C8))
            }
        )
        !elevated -> Brush.verticalGradient(colors = listOf(Color.Transparent, Color.Transparent))
        isDark -> Brush.verticalGradient(
            colors = listOf(
                Color(0xFF1F3E4D),
                ObsidianDarkElevated,
                ObsidianDarkSurface
            )
        )
        else -> Brush.verticalGradient(
            colors = listOf(
                PureWhite,
                Color(0xFFFAF8F4)
            )
        )
    }

    val rimBrush = when {
        pressed -> Brush.verticalGradient(
            colors = listOf(
                ApricotAccent.copy(alpha = 0.78f),
                ApricotAccent.copy(alpha = 0.35f)
            )
        )
        !elevated -> null
        isDark -> Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.14f),
                Color.White.copy(alpha = 0.04f)
            )
        )
        else -> Brush.verticalGradient(
            colors = listOf(
                PureWhite,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            )
        )
    }

    val shadowModifier = if (elevated && !isDark) {
        Modifier.shadow(
            elevation = if (pressed) 1.dp else 5.dp,
            shape = CircleShape,
            ambientColor = WarmShadowColor.copy(alpha = 0.14f),
            spotColor = WarmShadowColor.copy(alpha = 0.14f)
        )
    } else {
        Modifier
    }

    val borderModifier = if (rimBrush != null) {
        Modifier.border(width = if (pressed) 1.25.dp else 1.dp, brush = rimBrush, shape = CircleShape)
    } else {
        Modifier
    }

    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        interactionSource = interactionSource,
        shape = CircleShape,
        color = Color.Transparent,
        modifier = modifier
            .scale(scale)
            .height(keyHeight.coerceAtLeast(48.dp))
            .then(shadowModifier)
            .clip(CircleShape)
            .background(keyBrush)
            .then(borderModifier)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = labelColor
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TactileBackspaceKey(
    keyHeight: Dp,
    elevated: Boolean,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.89f else 1f,
        animationSpec = spring(dampingRatio = 0.50f, stiffness = 780f),
        label = "backspace_scale"
    )

    val bgBrush = when {
        pressed -> Brush.verticalGradient(
            colors = listOf(
                CoralAccent.copy(alpha = 0.36f),
                CoralAccent.copy(alpha = 0.20f)
            )
        )
        !elevated -> Brush.verticalGradient(colors = listOf(Color.Transparent, Color.Transparent))
        isDark -> Brush.verticalGradient(
            colors = listOf(
                CoralAccent.copy(alpha = 0.22f),
                CoralAccent.copy(alpha = 0.11f)
            )
        )
        else -> Brush.verticalGradient(
            colors = listOf(
                CoralAccent.copy(alpha = 0.15f),
                CoralAccent.copy(alpha = 0.08f)
            )
        )
    }

    val rimBrush = Brush.verticalGradient(
        colors = listOf(
            CoralAccent.copy(alpha = if (pressed) 0.78f else 0.42f),
            CoralAccent.copy(alpha = if (pressed) 0.36f else 0.14f)
        )
    )

    Surface(
        shape = CircleShape,
        color = Color.Transparent,
        modifier = modifier
            .scale(scale)
            .height(keyHeight.coerceAtLeast(48.dp))
            .clip(CircleShape)
            .background(bgBrush)
            .border(width = if (pressed) 1.25.dp else 1.dp, brush = rimBrush, shape = CircleShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = CoralAccent.copy(alpha = 0.3f)),
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onBackspace()
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClear()
                }
            )
            .semantics { contentDescription = "Borrar último dígito. Mantén presionado para limpiar" }
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.Backspace,
                contentDescription = "Borrar",
                tint = CoralAccent,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
fun QuickAmountRow(
    amounts: List<String>,
    currencySymbol: String,
    onSelectAmount: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        amounts.forEach { amount ->
            Surface(
                onClick = { onSelectAmount(amount) },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("quick_amount_$amount")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "$currencySymbol$amount",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
