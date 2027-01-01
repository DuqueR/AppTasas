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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import com.example.ui.theme.AdaptiveTealAccentDark
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.ApricotBright
import com.example.ui.theme.ApricotDeep
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.DialogBorderDark
import com.example.ui.theme.DialogBorderLight
import com.example.ui.theme.DialogSurfaceDark
import com.example.ui.theme.DialogSurfaceLight
import com.example.ui.theme.KambioRadius
import com.example.ui.theme.KambioSpacing
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ObsidianDarkElevated
import com.example.ui.theme.ObsidianDarkSurface
import com.example.ui.theme.PeachCream
import com.example.ui.theme.PetrolDeep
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
            chooserTitle.contains("mixto", ignoreCase = true) -> "Pago mixto USD + Bs"
            chooserTitle.contains("divid", ignoreCase = true) || chooserTitle.contains("cuenta", ignoreCase = true) -> "Divisor de cuenta"
            chooserTitle.contains("lista", ignoreCase = true) -> "Lista de compra"
            chooserTitle.contains("tasas", ignoreCase = true) -> "Tasas de cambio"
            else -> "Kambio"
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
        onDarkHero -> PureWhite.copy(alpha = 0.16f)
        isDark -> Color(0xFF1D3C4C)
        else -> PureWhite
    }
    val pillBorder = when {
        onDarkHero -> PureWhite.copy(alpha = 0.30f)
        isDark -> PureWhite.copy(alpha = 0.22f)
        else -> PetrolDeep.copy(alpha = 0.24f)
    }
    val labelColor = if (onDarkHero) PureWhite else MaterialTheme.colorScheme.onSurface
    val chevronTint = if (onDarkHero) PureWhite.copy(alpha = 0.80f) else MaterialTheme.colorScheme.onSurfaceVariant

    Box(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Small)
        ) {
            if (showBadgeOutside) {
                CurrencyCircleBadge(currency = selected, size = 34.dp)
            }
            val pillInteraction = remember { MutableInteractionSource() }
            Surface(
                onClick = { expanded = true },
                interactionSource = pillInteraction,
                shape = CircleShape,
                color = pillBg,
                border = BorderStroke(1.dp, pillBorder),
                modifier = Modifier
                    .kambioPressBounce(pillInteraction, pressedScale = 0.94f)
                    .heightIn(min = 48.dp)
                    .testTag(testTag)
                    .semantics { contentDescription = "Seleccionar moneda, actual ${selected.displayName}" }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Small),
                    modifier = Modifier.padding(
                        start = if (showBadgeOutside) KambioSpacing.Medium else KambioSpacing.Small,
                        end = KambioSpacing.Medium,
                        top = KambioSpacing.Small,
                        bottom = KambioSpacing.Small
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

        val menuBg = if (isDark) DialogSurfaceDark else DialogSurfaceLight
        val menuBorder = if (isDark) DialogBorderDark else DialogBorderLight
        val selectedTextColor = if (isDark) ApricotBright else PetrolDeep

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = menuBg,
            shape = KambioRadius.CardShape,
            shadowElevation = 14.dp,
            border = BorderStroke(1.2.dp, menuBorder)
        ) {
            currencies.forEach { currency ->
                val isSelected = currency == selected
                DropdownMenuItem(
                    leadingIcon = {
                        CurrencyCircleBadge(currency = currency, size = 28.dp)
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(KambioSpacing.Micro)) {
                            Text(
                                text = currency.shortLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) selectedTextColor else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = currency.displayName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    trailingIcon = {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Seleccionada",
                                tint = selectedTextColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    modifier = Modifier
                        .padding(horizontal = KambioSpacing.Small, vertical = KambioSpacing.Micro)
                        .clip(KambioRadius.InputShape)
                        .background(
                            if (isSelected) {
                                (if (isDark) ApricotAccent else PetrolDeep).copy(alpha = if (isDark) 0.18f else 0.09f)
                            } else {
                                Color.Transparent
                            }
                        ),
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
                KambioAnimatedValue(targetValue = ratePairText) { animatedPair ->
                    Text(
                        text = animatedPair,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(KambioSpacing.Micro))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Small)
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
                    val isDarkBanner = LocalIsDarkTheme.current
                    val badgeTint = if (rates.isOfflineFallback && !isManual) {
                        CoralAccent
                    } else if (isDarkBanner) {
                        ApricotBright
                    } else {
                        PetrolDeep
                    }

                    Surface(
                        shape = KambioRadius.ControlShape,
                        color = badgeColor
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Micro),
                            modifier = Modifier.padding(horizontal = KambioSpacing.Small, vertical = KambioSpacing.Micro)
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

            KambioRefreshButton(
                isRefreshing = isRefreshing,
                onClick = onRefreshClick,
                contentDescription = "Actualizar tasa",
                idleTint = MaterialTheme.colorScheme.primary,
                iconSize = 20.dp,
                testTag = "refresh_rate_button"
            )
        }

        if (rates.isOfflineFallback && rates.sourceType != RateSourceType.MANUAL) {
            Surface(
                shape = KambioRadius.InputShape,
                color = MaterialTheme.colorScheme.tertiaryContainer,
                border = BorderStroke(1.dp, CoralAccent.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("offline_rate_warning")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Small),
                    modifier = Modifier.padding(horizontal = KambioSpacing.Medium, vertical = KambioSpacing.Small)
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
 * Tactile high-contrast pill-shaped keypad with an unmistakable 4th column of
 * arithmetic operators (+, −, ×, ÷), smooth spring compression, haptic feedback,
 * and long-press clear on backspace.
 */
@Composable
fun IntegratedNumericKeypad(
    formatStyle: NumberFormatStyle,
    onDigit: (String) -> Unit,
    onDecimal: () -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onOperator: ((Char) -> Unit)? = null,
    onEquals: (() -> Unit)? = null,
    isExpressionActive: Boolean = false,
    keyHeight: Dp = 50.dp,
    maxKeyHeight: Dp = 74.dp,
    rowSpacing: Dp = KambioSpacing.Small,
    fillHeight: Boolean = false,
    modifier: Modifier = Modifier
) {
    val decimalLabel = formatStyle.decimalSeparator.toString()
    val showOperators = onOperator != null
    val colSpacing = if (showOperators) KambioSpacing.Small else KambioSpacing.Medium

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(rowSpacing)
    ) {
        val rows = listOf(
            Triple(listOf("1", "2", "3"), '+', "keypad_op_add"),
            Triple(listOf("4", "5", "6"), '-', "keypad_op_sub"),
            Triple(listOf("7", "8", "9"), '×', "keypad_op_mul")
        )

        rows.forEach { (digits, opChar, opTag) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (fillHeight) Modifier.weight(1f) else Modifier),
                horizontalArrangement = Arrangement.spacedBy(colSpacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                digits.forEach { digit ->
                    TactilePillKey(
                        label = digit,
                        keyHeight = keyHeight,
                        maxKeyHeight = maxKeyHeight,
                        fillHeight = fillHeight,
                        elevated = true,
                        onClick = { onDigit(digit) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("keypad_key_$digit")
                    )
                }
                if (showOperators) {
                    TactileOperatorKey(
                        label = if (opChar == '-') "−" else opChar.toString(),
                        keyHeight = keyHeight,
                        maxKeyHeight = maxKeyHeight,
                        fillHeight = fillHeight,
                        highlighted = false,
                        contentDescription = when (opChar) {
                            '+' -> "Sumar"
                            '-' -> "Restar"
                            else -> "Multiplicar"
                        },
                        onClick = { onOperator.invoke(opChar) },
                        modifier = Modifier
                            .weight(0.92f)
                            .testTag(opTag)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (fillHeight) Modifier.weight(1f) else Modifier),
            horizontalArrangement = Arrangement.spacedBy(colSpacing),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TactilePillKey(
                label = decimalLabel,
                keyHeight = keyHeight,
                maxKeyHeight = maxKeyHeight,
                fillHeight = fillHeight,
                elevated = true,
                onClick = onDecimal,
                modifier = Modifier
                    .weight(1f)
                    .testTag("keypad_key_decimal")
            )
            TactilePillKey(
                label = "0",
                keyHeight = keyHeight,
                maxKeyHeight = maxKeyHeight,
                fillHeight = fillHeight,
                elevated = true,
                onClick = { onDigit("0") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("keypad_key_0")
            )
            TactileBackspaceKey(
                keyHeight = keyHeight,
                maxKeyHeight = maxKeyHeight,
                fillHeight = fillHeight,
                elevated = true,
                onBackspace = onBackspace,
                onClear = onClear,
                modifier = Modifier
                    .weight(1f)
                    .testTag("keypad_key_backspace")
            )
            if (showOperators) {
                TactileOperatorKey(
                    label = if (isExpressionActive && onEquals != null) "=" else "÷",
                    keyHeight = keyHeight,
                    maxKeyHeight = maxKeyHeight,
                    fillHeight = fillHeight,
                    highlighted = isExpressionActive && onEquals != null,
                    contentDescription = if (isExpressionActive && onEquals != null) {
                        "Calcular resultado"
                    } else {
                        "Dividir"
                    },
                    onClick = {
                        if (isExpressionActive && onEquals != null) {
                            onEquals.invoke()
                        } else {
                            onOperator.invoke('÷')
                        }
                    },
                    modifier = Modifier
                        .weight(0.92f)
                        .testTag(if (isExpressionActive && onEquals != null) "keypad_op_equals" else "keypad_op_div")
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TactileOperatorKey(
    label: String,
    keyHeight: Dp,
    maxKeyHeight: Dp,
    fillHeight: Boolean,
    highlighted: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 380f),
        label = "op_key_scale"
    )

    // Bold, unmistakable operator contrast in both Light (Deep Petrol + White) and Dark (Elevated Petrol + Apricot)
    val bgBrush = when {
        highlighted -> Brush.verticalGradient(
            colors = listOf(ApricotBright, ApricotAccent, Color(0xFFD97D1E))
        )
        pressed -> Brush.verticalGradient(
            colors = listOf(ApricotAccent, Color(0xFFD97D1E))
        )
        isDark -> Brush.verticalGradient(
            colors = listOf(Color(0xFF265366), Color(0xFF1A3F4F))
        )
        else -> Brush.verticalGradient(
            colors = listOf(Color(0xFF1F5466), PetrolDeep)
        )
    }

    val borderColor = when {
        highlighted || pressed -> ApricotBright
        isDark -> ApricotBright.copy(alpha = 0.58f)
        else -> PetrolDeep
    }

    val fgColor = when {
        highlighted -> if (isDark) Color(0xFF0F2E38) else PureWhite
        pressed -> PureWhite
        isDark -> ApricotBright
        else -> PureWhite
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .scale(scale)
            .then(
                if (fillHeight) {
                    Modifier
                        .fillMaxHeight()
                        .heightIn(min = 48.dp, max = maxKeyHeight)
                } else {
                    Modifier.height(keyHeight.coerceAtLeast(48.dp))
                }
            )
            .shadow(
                elevation = if (pressed) 1.dp else 4.dp,
                shape = CircleShape,
                ambientColor = if (highlighted) ApricotAccent.copy(alpha = 0.45f) else PetrolDeep.copy(alpha = 0.30f),
                spotColor = if (highlighted) ApricotAccent.copy(alpha = 0.45f) else PetrolDeep.copy(alpha = 0.30f)
            )
            .clip(CircleShape)
            .background(bgBrush)
            .border(width = 1.2.dp, color = borderColor, shape = CircleShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = PureWhite.copy(alpha = 0.32f)),
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
            .semantics { this.contentDescription = contentDescription }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.displaySmall.copy(
                fontWeight = FontWeight.Bold
            ),
            color = fgColor,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TactilePillKey(
    label: String,
    keyHeight: Dp,
    maxKeyHeight: Dp,
    fillHeight: Boolean,
    elevated: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 380f),
        label = "key_scale"
    )

    val labelColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (pressed) {
            if (isDark) ApricotBright else ApricotDeep
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 380f),
        label = "key_fg"
    )

    val keyBrush = when {
        pressed -> Brush.verticalGradient(
            colors = if (isDark) {
                listOf(ApricotAccent.copy(alpha = 0.32f), ApricotAccent.copy(alpha = 0.18f))
            } else {
                listOf(PeachCream, Color(0xFFFBD4AE))
            }
        )
        !elevated -> Brush.verticalGradient(colors = listOf(Color.Transparent, Color.Transparent))
        isDark -> Brush.verticalGradient(
            colors = listOf(
                Color(0xFF1F3E4E),
                Color(0xFF16313E)
            )
        )
        else -> Brush.verticalGradient(
            colors = listOf(
                PureWhite,
                Color(0xFFF9F8F5)
            )
        )
    }

    val borderColor = when {
        pressed -> ApricotAccent
        !elevated -> Color.Transparent
        isDark -> Color(0xFF3A6073)
        else -> Color(0xFFC2BDB0)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .scale(scale)
            .then(
                if (fillHeight) {
                    Modifier
                        .fillMaxHeight()
                        .heightIn(min = 48.dp, max = maxKeyHeight)
                } else {
                    Modifier.height(keyHeight.coerceAtLeast(48.dp))
                }
            )
            .then(
                if (elevated) {
                    Modifier.shadow(
                        elevation = if (pressed) 1.dp else if (isDark) 2.dp else 4.dp,
                        shape = CircleShape,
                        ambientColor = WarmShadowColor.copy(alpha = if (isDark) 0.35f else 0.16f),
                        spotColor = WarmShadowColor.copy(alpha = if (isDark) 0.35f else 0.16f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(CircleShape)
            .background(keyBrush)
            .then(
                if (elevated || pressed) {
                    Modifier.border(
                        width = if (pressed) 1.3.dp else 1.dp,
                        color = borderColor,
                        shape = CircleShape
                    )
                } else {
                    Modifier
                }
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = ApricotAccent.copy(alpha = 0.25f)),
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.SemiBold
            ),
            color = labelColor,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TactileBackspaceKey(
    keyHeight: Dp,
    maxKeyHeight: Dp,
    fillHeight: Boolean,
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
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 380f),
        label = "backspace_scale"
    )

    val bgBrush = when {
        pressed -> Brush.verticalGradient(
            colors = listOf(
                CoralAccent.copy(alpha = 0.38f),
                CoralAccent.copy(alpha = 0.24f)
            )
        )
        !elevated -> Brush.verticalGradient(colors = listOf(Color.Transparent, Color.Transparent))
        isDark -> Brush.verticalGradient(
            colors = listOf(Color(0xFF422220), Color(0xFF331917))
        )
        else -> Brush.verticalGradient(
            colors = listOf(Color(0xFFFDE6E2), Color(0xFFFAD7D0))
        )
    }

    val borderColor = when {
        pressed -> CoralAccent
        isDark -> CoralAccent.copy(alpha = 0.62f)
        else -> CoralAccent.copy(alpha = 0.48f)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .scale(scale)
            .then(
                if (fillHeight) {
                    Modifier
                        .fillMaxHeight()
                        .heightIn(min = 48.dp, max = maxKeyHeight)
                } else {
                    Modifier.height(keyHeight.coerceAtLeast(48.dp))
                }
            )
            .shadow(
                elevation = if (pressed) 1.dp else if (isDark) 2.dp else 3.dp,
                shape = CircleShape,
                ambientColor = CoralAccent.copy(alpha = 0.22f),
                spotColor = CoralAccent.copy(alpha = 0.22f)
            )
            .clip(CircleShape)
            .background(bgBrush)
            .border(width = if (pressed) 1.3.dp else 1.dp, color = borderColor, shape = CircleShape)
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
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.Backspace,
            contentDescription = "Borrar",
            tint = if (isDark) Color(0xFFFF8A7A) else Color(0xFFC43D2D),
            modifier = Modifier.size(21.dp)
        )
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
            val chipInteraction = remember { MutableInteractionSource() }
            Surface(
                onClick = { onSelectAmount(amount) },
                interactionSource = chipInteraction,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .weight(1f)
                    .kambioPressBounce(chipInteraction, pressedScale = 0.94f)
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
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
