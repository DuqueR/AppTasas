package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.preferences.UserPreferences
import com.example.domain.MoneyFormatter
import com.example.domain.model.Currency
import com.example.domain.model.NumberFormatStyle
import com.example.ui.components.AppElevatedDialog
import com.example.ui.components.CurrencySelectorPill
import com.example.ui.components.KambioSegmentedSwitch
import com.example.ui.components.SegmentedSwitchOption
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.ApricotBright
import com.example.ui.theme.ApricotDeep
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KambioRadius
import com.example.ui.theme.KambioSpacing
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.PeachCream
import com.example.ui.theme.PeachDarkTint
import com.example.ui.theme.PetrolDeep
import com.example.ui.theme.TextSizePreference
import com.example.ui.theme.ThemeMode
import java.math.BigDecimal

@Composable
internal fun ManualRatesSettingsDialog(
    initialUsdToVes: BigDecimal,
    initialUsdtToVes: BigDecimal,
    fallbackUsdToVes: BigDecimal,
    fallbackUsdtToVes: BigDecimal,
    style: NumberFormatStyle,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Boolean
) {
    val seedBcv = if (initialUsdToVes > BigDecimal.ZERO) initialUsdToVes else fallbackUsdToVes
    val seedUsdt = if (initialUsdtToVes > BigDecimal.ZERO) initialUsdtToVes else fallbackUsdtToVes

    var bcvText by remember(seedBcv, style) {
        mutableStateOf(
            if (seedBcv > BigDecimal.ZERO) MoneyFormatter.formatEditableInput(seedBcv, style, 2) else ""
        )
    }
    var usdtText by remember(seedUsdt, style) {
        mutableStateOf(
            if (seedUsdt > BigDecimal.ZERO) MoneyFormatter.formatEditableInput(seedUsdt, style, 2) else ""
        )
    }

    AppElevatedDialog(
        title = "Tasas manuales",
        subtitle = "Define tus propias tasas en bolívares por 1 USD o 1 USDT",
        headerIcon = Icons.Default.Edit,
        headerAccent = ApricotAccent,
        confirmText = "Aplicar tasas",
        confirmTestTag = "settings_save_manual_rate_button",
        onDismiss = onDismiss,
        onConfirm = {
            if (onSave(bcvText, usdtText)) {
                onDismiss()
            }
        }
    ) {
        OutlinedTextField(
            value = bcvText,
            onValueChange = { bcvText = it },
            label = { Text("Tasa BCV (Bs por 1 USD)") },
            placeholder = { Text("Ej: 58,40") },
            singleLine = true,
            shape = KambioRadius.InputShape,
            textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_manual_rate_input")
        )
        OutlinedTextField(
            value = usdtText,
            onValueChange = { usdtText = it },
            label = { Text("Tasa USDT (opcional)") },
            placeholder = { Text("Ej: 64,20") },
            singleLine = true,
            shape = KambioRadius.InputShape,
            textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_manual_usdt_input")
        )
        Text(
            text = "Mientras el modo Manual esté activo, Kambio usará estas tasas en toda la app.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun FavoriteCurrenciesSettingsDialog(
    prefs: UserPreferences,
    onSetDefaultFrom: (Currency) -> Unit,
    onSetDefaultTo: (Currency) -> Unit,
    onMoveUp: (Currency) -> Unit,
    onMoveDown: (Currency) -> Unit,
    onDismiss: () -> Unit
) {
    AppElevatedDialog(
        title = "Monedas favoritas",
        subtitle = "Elige el par inicial al abrir Kambio y su orden en los menús",
        headerIcon = Icons.Default.CurrencyExchange,
        headerAccent = PetrolDeep,
        dismissText = "Listo",
        showCloseIcon = true,
        onDismiss = onDismiss
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Moneda de origen",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            CurrencySelectorPill(
                selected = prefs.defaultFromCurrency,
                currencies = prefs.favoriteCurrencies,
                onSelect = onSetDefaultFrom,
                testTag = "settings_default_from_currency"
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Moneda de destino",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            CurrencySelectorPill(
                selected = prefs.defaultToCurrency,
                currencies = prefs.favoriteCurrencies,
                onSelect = onSetDefaultTo,
                testTag = "settings_default_to_currency"
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

        Text(
            text = "Orden de preferencia",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )

        Column(verticalArrangement = Arrangement.spacedBy(KambioSpacing.Small)) {
            prefs.favoriteCurrencies.forEachIndexed { index, currency ->
                Surface(
                    shape = KambioRadius.InputShape,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = KambioSpacing.Medium,
                                end = KambioSpacing.Micro,
                                top = KambioSpacing.Micro,
                                bottom = KambioSpacing.Micro
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${index + 1}. ${currency.shortLabel} · ${currency.displayName}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Row {
                            IconButton(
                                onClick = { onMoveUp(currency) },
                                enabled = index > 0
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ArrowUpward,
                                    contentDescription = "Subir ${currency.shortLabel}",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onMoveDown(currency) },
                                enabled = index < prefs.favoriteCurrencies.lastIndex
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ArrowDownward,
                                    contentDescription = "Bajar ${currency.shortLabel}",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AppearanceSettingsDialog(
    currentTheme: ThemeMode,
    currentTextSize: TextSizePreference,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectTextSize: (TextSizePreference) -> Unit,
    onDismiss: () -> Unit
) {
    AppElevatedDialog(
        title = "Apariencia y texto",
        subtitle = "Personaliza el tema visual y el tamaño de lectura",
        headerIcon = Icons.Default.Palette,
        headerAccent = ApricotAccent,
        dismissText = "Listo",
        showCloseIcon = true,
        onDismiss = onDismiss
    ) {
        Text(
            text = "Tema de la app",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        KambioSegmentedSwitch(
            options = listOf(
                SegmentedSwitchOption(ThemeMode.LIGHT, "Claro", testTag = "settings_theme_light"),
                SegmentedSwitchOption(ThemeMode.DARK, "Oscuro", testTag = "settings_theme_dark"),
                SegmentedSwitchOption(ThemeMode.SYSTEM, "Sistema", testTag = "settings_theme_system")
            ),
            selectedValue = currentTheme,
            onSelect = onSelectTheme,
            modifier = Modifier.fillMaxWidth()
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

        Text(
            text = "Tamaño de texto",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        KambioSegmentedSwitch(
            options = TextSizePreference.entries.map { sizePref ->
                SegmentedSwitchOption(
                    value = sizePref,
                    label = sizePref.label,
                    testTag = "settings_textsize_${sizePref.name.lowercase()}"
                )
            },
            selectedValue = currentTextSize,
            onSelect = onSelectTextSize,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun NumberFormatSettingsDialog(
    currentStyle: NumberFormatStyle,
    currentDecimals: Int,
    onSelectStyle: (NumberFormatStyle) -> Unit,
    onSelectDecimals: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val previewAmount = remember(currentStyle, currentDecimals) {
        MoneyFormatter.formatNumber(BigDecimal("1234.5678"), currentStyle, currentDecimals)
    }

    AppElevatedDialog(
        title = "Formato de números",
        subtitle = "Elige cómo se muestran miles, decimales y precios",
        headerIcon = Icons.Default.FormatListNumbered,
        headerAccent = PetrolDeep,
        dismissText = "Listo",
        showCloseIcon = true,
        onDismiss = onDismiss
    ) {
        Surface(
            shape = KambioRadius.SubCardShape,
            color = if (isDark) PeachDarkTint else PeachCream.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, ApricotAccent.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(KambioSpacing.Micro),
                modifier = Modifier.padding(KambioSpacing.CardPadding)
            ) {
                Text(
                    text = "Vista previa",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "$previewAmount Bs",
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) ApricotBright else ApricotDeep
                )
            }
        }

        Text(
            text = "Separadores",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        KambioSegmentedSwitch(
            options = NumberFormatStyle.entries.map { itemStyle ->
                SegmentedSwitchOption(
                    value = itemStyle,
                    label = itemStyle.example,
                    subtitle = itemStyle.label,
                    testTag = "settings_format_${itemStyle.name.lowercase()}"
                )
            },
            selectedValue = currentStyle,
            onSelect = onSelectStyle,
            height = 54.dp,
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = "Decimales visibles",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        KambioSegmentedSwitch(
            options = listOf(
                SegmentedSwitchOption(0, "0 dec.", testTag = "settings_decimals_0"),
                SegmentedSwitchOption(2, "2 dec.", testTag = "settings_decimals_2"),
                SegmentedSwitchOption(4, "4 dec.", testTag = "settings_decimals_4")
            ),
            selectedValue = currentDecimals,
            onSelect = onSelectDecimals,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
