package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.domain.MoneyFormatter
import com.example.domain.model.Currency
import com.example.domain.model.MarketRateAsset
import com.example.domain.model.NumberFormatStyle
import com.example.domain.model.RateMode
import com.example.service.PushNotificationManager
import com.example.service.RateNotificationManager
import com.example.ui.components.CurrencySelectorPill
import com.example.ui.components.LiquidDropletToggle
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.PeachCream
import com.example.ui.theme.PeachDarkTint
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.TextSizePreference
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.TurquoisePrimary
import com.example.ui.theme.WarmShadowColor
import com.example.ui.viewmodel.SettingsUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onMoveFavoriteUp: (Currency) -> Unit,
    onMoveFavoriteDown: (Currency) -> Unit,
    onSetDefaultFrom: (Currency) -> Unit,
    onSetDefaultTo: (Currency) -> Unit,
    onSetRateMode: (RateMode) -> Unit,
    onSaveManualRate: (String, String) -> Unit,
    onSaveCloudflareUrl: (String) -> Unit,
    onRefreshRates: () -> Unit,
    onSetNumberFormat: (NumberFormatStyle) -> Unit,
    onSetDecimals: (Int) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetTextSize: (TextSizePreference) -> Unit,
    onSetVibrateOnScan: (Boolean) -> Unit,
    onSetPriceAlertsEnabled: (Boolean) -> Unit,
    onSetAlertAssetEnabled: (MarketRateAsset, Boolean) -> Unit = { _, _ -> },
    onSetPushAlertsEnabled: (Boolean) -> Unit = {},
    onSetAlertIntervalMinutes: (Int) -> Unit = {},
    onSendTestNotification: () -> Unit = {},
    onReplayGuidedTour: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onClearAllData: () -> Unit,
    onClearSnackbar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val isDark = LocalIsDarkTheme.current
    val snackbarHostState = remember { SnackbarHostState() }
    val prefs = state.preferences
    val style = prefs.numberFormatStyle
    var notifPermissionDenied by remember { mutableStateOf(false) }
    var pendingTestAfterGrant by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            notifPermissionDenied = false
            onSetPriceAlertsEnabled(true)
            if (pendingTestAfterGrant) {
                pendingTestAfterGrant = false
                onSendTestNotification()
            }
        } else {
            notifPermissionDenied = true
            pendingTestAfterGrant = false
            onSetPriceAlertsEnabled(false)
        }
    }

    fun handleTogglePriceAlerts(enable: Boolean) {
        if (!enable) {
            notifPermissionDenied = false
            onSetPriceAlertsEnabled(false)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !RateNotificationManager.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            notifPermissionDenied = false
            onSetPriceAlertsEnabled(true)
        }
    }

    fun handleSendTestNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !RateNotificationManager.hasNotificationPermission(context)
        ) {
            pendingTestAfterGrant = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onSendTestNotification()
        }
    }

    var manualRateText by remember(prefs.manualUsdToVes, style) {
        mutableStateOf(
            if (prefs.manualUsdToVes > java.math.BigDecimal.ZERO) {
                MoneyFormatter.formatEditableInput(prefs.manualUsdToVes, style, 2)
            } else {
                ""
            }
        )
    }
    var manualUsdtRateText by remember(prefs.manualUsdtToVes, style) {
        mutableStateOf(
            if (prefs.manualUsdtToVes > java.math.BigDecimal.ZERO) {
                MoneyFormatter.formatEditableInput(prefs.manualUsdtToVes, style, 2)
            } else {
                ""
            }
        )
    }
    var cloudflareUrlText by remember(prefs.cloudflareApiUrl) {
        mutableStateOf(prefs.cloudflareApiUrl)
    }
    var showClearDataDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onClearSnackbar()
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Ajustes", fontWeight = FontWeight.Bold) },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item { SnackbarHost(snackbarHostState) }

                // 1. Exchange Rates Section
                item {
                    SettingsGroupCard(title = "Tasas de cambio") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RateMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = prefs.rateMode == mode,
                                    onClick = { onSetRateMode(mode) },
                                    label = { Text(mode.label) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_rate_mode_${mode.name.lowercase()}")
                                )
                            }
                        }

                        Text(
                            text = "BCV: ${MoneyFormatter.formatNumber(state.activeRates.usdToVes, style, prefs.decimalPlaces)} Bs · USDT: ${MoneyFormatter.formatNumber(state.activeRates.usdtToVes, style, prefs.decimalPlaces)} Bs",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Button(
                            onClick = onRefreshRates,
                            enabled = !state.isRefreshing,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_refresh_rate_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (state.isRefreshing) "Actualizando..." else "Actualizar tasas ahora")
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                        Text(
                            text = "Tasas manuales (Bs por 1 USD / 1 USDT)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = manualRateText,
                                onValueChange = { manualRateText = it },
                                label = { Text("BCV") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                placeholder = { Text("Ej: 58,40") },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_manual_rate_input")
                            )
                            OutlinedTextField(
                                value = manualUsdtRateText,
                                onValueChange = { manualUsdtRateText = it },
                                label = { Text("USDT") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                placeholder = { Text("Ej: 64,20") },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_manual_usdt_input")
                            )
                        }
                        Button(
                            onClick = { onSaveManualRate(manualRateText, manualUsdtRateText) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TurquoisePrimary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_save_manual_rate_button")
                        ) {
                            Text("Aplicar tasas manuales", fontWeight = FontWeight.Bold)
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                        Text(
                            text = "Endpoint Cloudflare Workers (opcional)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedTextField(
                            value = cloudflareUrlText,
                            onValueChange = { cloudflareUrlText = it },
                            singleLine = true,
                            placeholder = { Text("https://tu-worker.workers.dev") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_cloudflare_url_input")
                        )
                        OutlinedButton(
                            onClick = { onSaveCloudflareUrl(cloudflareUrlText) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_save_cloudflare_button")
                        ) {
                            Text("Guardar y probar conexión (/health)")
                        }
                    }
                }

                // 2. Currencies & Favorites
                item {
                    SettingsGroupCard(title = "Monedas favoritas y predeterminadas") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Origen por defecto", style = MaterialTheme.typography.bodyMedium)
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
                            Text("Destino por defecto", style = MaterialTheme.typography.bodyMedium)
                            CurrencySelectorPill(
                                selected = prefs.defaultToCurrency,
                                currencies = prefs.favoriteCurrencies,
                                onSelect = onSetDefaultTo,
                                testTag = "settings_default_to_currency"
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        Text(
                            text = "Orden de monedas favoritas",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        prefs.favoriteCurrencies.forEachIndexed { index, currency ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${index + 1}. ${currency.shortLabel} · ${currency.displayName}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Row {
                                    IconButton(
                                        onClick = { onMoveFavoriteUp(currency) },
                                        enabled = index > 0
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ArrowUpward,
                                            contentDescription = "Subir ${currency.shortLabel}",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onMoveFavoriteDown(currency) },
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

                // 3. Number Format & Decimals
                item {
                    SettingsGroupCard(title = "Formato numérico") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NumberFormatStyle.entries.forEach { itemStyle ->
                                FilterChip(
                                    selected = prefs.numberFormatStyle == itemStyle,
                                    onClick = { onSetNumberFormat(itemStyle) },
                                    label = { Text("${itemStyle.label} (${itemStyle.example})") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_format_${itemStyle.name.lowercase()}")
                                )
                            }
                        }

                        Text(
                            text = "Cantidad de decimales",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(0, 2, 4).forEach { count ->
                                FilterChip(
                                    selected = prefs.decimalPlaces == count,
                                    onClick = { onSetDecimals(count) },
                                    label = { Text("$count dec.") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_decimals_$count")
                                )
                            }
                        }
                    }
                }

                // 4. Appearance & Accessibility
                item {
                    SettingsGroupCard(title = "Apariencia y accesibilidad") {
                        Text(
                            text = "Tema",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val labels = mapOf(
                                ThemeMode.LIGHT to "Claro",
                                ThemeMode.DARK to "Oscuro",
                                ThemeMode.SYSTEM to "Sistema"
                            )
                            listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.SYSTEM).forEach { mode ->
                                FilterChip(
                                    selected = prefs.themeMode == mode,
                                    onClick = { onSetThemeMode(mode) },
                                    label = { Text(labels[mode] ?: mode.name) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_theme_${mode.name.lowercase()}")
                                )
                            }
                        }

                        Text(
                            text = "Tamaño de texto",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TextSizePreference.entries.forEach { sizePref ->
                                FilterChip(
                                    selected = prefs.textSizePreference == sizePref,
                                    onClick = { onSetTextSize(sizePref) },
                                    label = { Text(sizePref.label) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_textsize_${sizePref.name.lowercase()}")
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Vibración al completar escaneo",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Confirmación táctil al detectar un precio con OCR",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            LiquidDropletToggle(
                                checked = prefs.vibrateOnScan,
                                onCheckedChange = onSetVibrateOnScan,
                                modifier = Modifier.testTag("settings_vibrate_switch")
                            )
                        }
                    }
                }

                // 4B. Dedicated Local + Push Notifications Card (BCV, USDT, Euro)
                item {
                    SettingsGroupCard(title = "Notificaciones de tasas (Locales y Push)") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    tint = if (prefs.priceAlertsEnabled) ApricotAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Alertas de variación",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (notifPermissionDenied) {
                                            "Permiso de notificaciones denegado en el sistema."
                                        } else {
                                            "Avisa con variación (% y Bs) cuando cambien las divisas elegidas"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (notifPermissionDenied) CoralAccent else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            LiquidDropletToggle(
                                checked = prefs.priceAlertsEnabled,
                                onCheckedChange = { handleTogglePriceAlerts(it) },
                                modifier = Modifier.testTag("settings_price_alerts_switch")
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                        Text(
                            text = "Divisas monitoreadas",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val assetChips = listOf(
                                Triple(MarketRateAsset.BCV, "BCV", prefs.alertBcvEnabled),
                                Triple(MarketRateAsset.USDT, "USDT", prefs.alertUsdtEnabled),
                                Triple(MarketRateAsset.EUR, "Euro", prefs.alertEurEnabled),
                                Triple(MarketRateAsset.BTC, "BTC", prefs.alertBtcEnabled)
                            )
                            assetChips.forEach { (asset, label, enabled) ->
                                FilterChip(
                                    selected = enabled,
                                    onClick = { onSetAlertAssetEnabled(asset, !enabled) },
                                    label = { Text(label, fontWeight = if (enabled) FontWeight.Bold else FontWeight.Medium) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_alert_asset_${asset.id.lowercase()}")
                                )
                            }
                        }

                        Text(
                            text = "Frecuencia de revisión local en segundo plano",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(15, 30, 60).forEach { mins ->
                                FilterChip(
                                    selected = prefs.alertCheckIntervalMinutes == mins,
                                    onClick = { onSetAlertIntervalMinutes(mins) },
                                    label = { Text("$mins min") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_alert_interval_$mins")
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (state.isFcmConfigured) Icons.Default.CloudDone else Icons.Default.CloudQueue,
                                    contentDescription = null,
                                    tint = if (state.isFcmConfigured) PositiveGreen else ApricotAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Notificaciones Push (FCM)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (state.isFcmConfigured) {
                                            "Conectado · Temas activos: ${PushNotificationManager.TOPIC_BCV}, ${PushNotificationManager.TOPIC_USDT}, ${PushNotificationManager.TOPIC_EUR}"
                                        } else {
                                            "Alertas locales activas · Agrega google-services.json de Firebase Console para Push remoto"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            LiquidDropletToggle(
                                checked = prefs.pushAlertsEnabled,
                                onCheckedChange = onSetPushAlertsEnabled,
                                modifier = Modifier.testTag("settings_push_alerts_switch")
                            )
                        }

                        if (state.isFcmConfigured && prefs.fcmDeviceToken.isNotBlank()) {
                            Surface(
                                onClick = {
                                    clipboard.setText(AnnotatedString(prefs.fcmDeviceToken))
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isDark) PeachDarkTint else PeachCream.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_copy_fcm_token")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Token FCM del dispositivo",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${prefs.fcmDeviceToken.take(26)}...",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copiar token FCM",
                                        tint = ApricotAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        if (prefs.lastAlertSummary.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Última alerta: ${prefs.lastAlertSummary}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }

                        Button(
                            onClick = { handleSendTestNotification() },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ApricotAccent,
                                contentColor = PureWhite
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_test_notification_button")
                        ) {
                            Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Probar notificación local ahora", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // 5. Guided Tour, Privacy, Local Data & App Info
                item {
                    SettingsGroupCard(title = "Ayuda, privacidad y datos locales") {
                        Surface(
                            onClick = onReplayGuidedTour,
                            shape = RoundedCornerShape(14.dp),
                            color = TurquoisePrimary.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, TurquoisePrimary.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("settings_guided_tour_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.Explore, contentDescription = null, tint = TurquoisePrimary)
                                    Column {
                                        Text(
                                            text = "Ver recorrido guiado",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Guía rápida de 5 pasos por todas las funciones",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = TurquoisePrimary)
                            }
                        }

                        Surface(
                            onClick = onOpenPrivacyPolicy,
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("settings_privacy_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.PrivacyTip, contentDescription = null, tint = TurquoisePrimary)
                                    Text("Política de privacidad", style = MaterialTheme.typography.titleSmall)
                                }
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                            }
                        }

                        OutlinedButton(
                            onClick = { showClearDataDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, CoralAccent.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("settings_clear_local_data_button")
                        ) {
                            Icon(Icons.Default.DeleteForever, contentDescription = null, tint = CoralAccent)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Borrar datos locales", color = CoralAccent, fontWeight = FontWeight.SemiBold)
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Column {
                                Text(
                                    text = "Calculadora Venezuela",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Versión ${BuildConfig.VERSION_NAME} · Gratuita y 100 % local",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    if (showClearDataDialog) {
        AlertDialog(
            onDismissRequest = { showClearDataDialog = false },
            title = { Text("Borrar todos los datos locales") },
            text = {
                Text("Se eliminará el historial, todas tus listas de compra, tasas guardadas y preferencias en este dispositivo.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDataDialog = false
                        onClearAllData()
                    }
                ) {
                    Text("Borrar todo", color = CoralAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDataDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(24.dp)
    val shadowMod = if (!isDark) {
        Modifier.shadow(
            elevation = 6.dp,
            shape = shape,
            ambientColor = WarmShadowColor.copy(alpha = 0.08f),
            spotColor = WarmShadowColor.copy(alpha = 0.08f)
        )
    } else {
        Modifier
    }

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (isDark) Color.White.copy(alpha = 0.07f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.48f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .then(shadowMod)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            content()
        }
    }
}
