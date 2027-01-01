package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.KambioApp
import com.example.domain.CurrencyConverter
import com.example.domain.MoneyFormatter
import com.example.domain.ParseAmountResult
import com.example.domain.model.Currency
import com.example.domain.model.ExchangeRates
import com.example.domain.model.NumberFormatStyle
import com.example.ui.components.KambioSegmentedSwitch
import com.example.ui.components.SegmentedSwitchOption
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.ApricotBright
import com.example.ui.theme.ApricotDeep
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KambioTheme
import com.example.ui.theme.PaperWhiteBg
import com.example.ui.theme.PetrolDarker
import com.example.ui.theme.PetrolDeep
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.TextSizePreference
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.math.BigDecimal

/**
 * Shared live configurator for both Kambio home-screen widgets:
 * - [RatesBoardWidgetProvider] ("Monitor de tasas")
 * - [QuickRateWidgetProvider] ("Conversor rápido")
 *
 * Supports Auto / Light / Dark widget theming with real-time Editorial Kambio preview.
 */
class WidgetConfigActivity : ComponentActivity() {

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        setResult(RESULT_CANCELED)
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val manager = AppWidgetManager.getInstance(this)
        val providerClassName = manager.getAppWidgetInfo(appWidgetId)?.provider?.className.orEmpty()
        val isBoardWidget = providerClassName.endsWith(RatesBoardWidgetProvider::class.java.simpleName)
        val container = (application as KambioApp).container

        setContent {
            var appThemeMode by remember { mutableStateOf(ThemeMode.SYSTEM) }
            var textSize by remember { mutableStateOf(TextSizePreference.NORMAL) }
            var formatStyle by remember { mutableStateOf(NumberFormatStyle.VENEZUELAN) }
            var decimals by remember { mutableStateOf(2) }
            var selectedCurrency by remember { mutableStateOf(Currency.USD) }
            var amountInput by remember { mutableStateOf("1") }
            var widgetThemeMode by remember { mutableStateOf(ThemeMode.SYSTEM) }
            var currentRates by remember { mutableStateOf(ExchangeRates.unavailable()) }
            val scope = rememberCoroutineScope()

            LaunchedEffect(Unit) {
                val prefs = container.preferencesRepository.preferencesFlow.first()
                appThemeMode = prefs.themeMode
                textSize = prefs.textSizePreference
                formatStyle = prefs.numberFormatStyle
                decimals = prefs.decimalPlaces
                selectedCurrency = prefs.widgetCurrency
                amountInput = MoneyFormatter.formatEditableInput(prefs.widgetAmount, prefs.numberFormatStyle, 2)
                widgetThemeMode = prefs.widgetThemeMode
                currentRates = container.ratesRepository.getActiveRatesOnce()
            }

            KambioTheme(
                themeMode = appThemeMode,
                textSizePreference = textSize
            ) {
                val systemDark = isSystemInDarkTheme()
                val previewDark = when (widgetThemeMode) {
                    ThemeMode.DARK -> true
                    ThemeMode.LIGHT -> false
                    ThemeMode.SYSTEM -> systemDark
                }

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    topBar = {
                        TopAppBar(
                            title = {
                                Text(
                                    text = if (isBoardWidget) "Monitor de tasas" else "Conversor rápido",
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background
                            )
                        )
                    }
                ) { padding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .imePadding()
                            .navigationBarsPadding(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 600.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            val parsedPreviewAmount =
                                (MoneyFormatter.parseAmount(amountInput, formatStyle) as? ParseAmountResult.Valid)
                                    ?.value?.takeIf { it > BigDecimal.ZERO } ?: BigDecimal.ONE
                            val targetCurrency = if (selectedCurrency == Currency.VES) Currency.USD else Currency.VES
                            val convertedPreview = CurrencyConverter.convertAmountOrZero(
                                parsedPreviewAmount,
                                selectedCurrency,
                                targetCurrency,
                                currentRates
                            )
                            val previewRate = CurrencyConverter.unitRate(selectedCurrency, targetCurrency, currentRates)

                            val previewTextPrimary = if (previewDark) PureWhite else PetrolDeep
                            val previewTextMuted = if (previewDark) Color(0xFF9AB0B9) else Color(0xFF617882)
                            val previewBorder = if (previewDark) {
                                BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                            } else {
                                BorderStroke(1.dp, PetrolDeep.copy(alpha = 0.14f))
                            }
                            val themeLabel = when (widgetThemeMode) {
                                ThemeMode.SYSTEM -> if (previewDark) "Auto (Oscuro)" else "Auto (Claro)"
                                ThemeMode.DARK -> "Petrol oscuro"
                                ThemeMode.LIGHT -> "Crema claro"
                            }

                            // Live Editorial Kambio Widget Preview Card
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = if (previewDark) Color.Transparent else PaperWhiteBg,
                                border = previewBorder,
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("widget_live_preview_card")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .let {
                                            if (previewDark) {
                                                it.background(
                                                    Brush.linearGradient(
                                                        listOf(Color(0xFF153845), PetrolDarker)
                                                    )
                                                )
                                            } else {
                                                it
                                            }
                                        }
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "Kambio",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = previewTextPrimary
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(PositiveGreen)
                                            )
                                            Text(
                                                text = "Sincronizado",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = previewTextMuted
                                            )
                                        }
                                        Text(
                                            text = themeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (previewDark) ApricotBright else ApricotDeep
                                        )
                                    }

                                    if (isBoardWidget) {
                                        val bcvVal = if (currentRates.hasRealRates) {
                                            "${MoneyFormatter.formatNumber(currentRates.usdToVes, formatStyle, decimals)} Bs"
                                        } else {
                                            "950,65 Bs"
                                        }
                                        val usdtVal = if (currentRates.hasRealRates) {
                                            "${MoneyFormatter.formatNumber(currentRates.usdtToVes, formatStyle, decimals)} Bs"
                                        } else {
                                            "1.109,95 Bs"
                                        }
                                        val eurVal = if (currentRates.hasRealRates) {
                                            "${MoneyFormatter.formatNumber(currentRates.eurToVes, formatStyle, decimals)} Bs"
                                        } else {
                                            "1.008,00 Bs"
                                        }
                                        val btcVal = if (currentRates.hasRealRates && currentRates.btcToUsd > BigDecimal.ZERO) {
                                            "$${MoneyFormatter.formatNumber(currentRates.btcToUsd, formatStyle, 0)}"
                                        } else {
                                            "$95.200"
                                        }
                                        val spreadLabel = if (currentRates.hasRealRates) {
                                            WidgetSyncCoordinator.formatSpreadBadge(
                                                currentRates.usdToVes,
                                                currentRates.usdtToVes,
                                                formatStyle
                                            )
                                        } else {
                                            "Brecha +16,76%"
                                        }
                                        val innerBg = if (previewDark) Color(0xFF133340) else PureWhite
                                        val usdtLabelColor = if (previewDark) Color(0xFF4ADE80) else Color(0xFF168052)
                                        val btcLabelColor = if (previewDark) ApricotBright else ApricotDeep

                                        @androidx.compose.runtime.Composable
                                        fun PreviewTile(
                                            label: String,
                                            value: String,
                                            labelColor: Color,
                                            dotColor: Color,
                                            tileModifier: Modifier
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(15.dp),
                                                color = innerBg,
                                                border = previewBorder,
                                                modifier = tileModifier
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = label,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = labelColor
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .size(7.dp)
                                                                .clip(CircleShape)
                                                                .background(dotColor)
                                                        )
                                                    }
                                                    Text(
                                                        text = value,
                                                        style = MaterialTheme.typography.titleSmall.copy(
                                                            fontFamily = JetBrainsMonoFamily
                                                        ),
                                                        fontWeight = FontWeight.Bold,
                                                        color = previewTextPrimary,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }

                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                PreviewTile(
                                                    label = "BCV",
                                                    value = bcvVal,
                                                    labelColor = previewTextMuted,
                                                    dotColor = Color(0xFF38BDF8),
                                                    tileModifier = Modifier.weight(1f)
                                                )
                                                PreviewTile(
                                                    label = "USDT",
                                                    value = usdtVal,
                                                    labelColor = usdtLabelColor,
                                                    dotColor = Color(0xFF22C55E),
                                                    tileModifier = Modifier.weight(1f)
                                                )
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                PreviewTile(
                                                    label = "EUR",
                                                    value = eurVal,
                                                    labelColor = previewTextMuted,
                                                    dotColor = Color(0xFF60A5FA),
                                                    tileModifier = Modifier.weight(1f)
                                                )
                                                PreviewTile(
                                                    label = "BTC",
                                                    value = btcVal,
                                                    labelColor = btcLabelColor,
                                                    dotColor = ApricotAccent,
                                                    tileModifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                        if (spreadLabel != null) {
                                            Text(
                                                text = "$spreadLabel · Cuadrícula 2×2 simétrica",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = previewTextMuted
                                            )
                                        }
                                    } else {
                                        val conversionLine = if (currentRates.hasRealRates) {
                                            "${MoneyFormatter.formatNumber(parsedPreviewAmount, formatStyle, 2, stripTrailingZerosIfWhole = true)} ${selectedCurrency.shortLabel} → ${
                                                MoneyFormatter.formatNumber(
                                                    convertedPreview,
                                                    formatStyle,
                                                    if (targetCurrency == Currency.COP) 0 else decimals,
                                                    stripTrailingZerosIfWhole = true
                                                )
                                            } ${targetCurrency.shortLabel}"
                                        } else {
                                            "${MoneyFormatter.formatNumber(parsedPreviewAmount, formatStyle, 2, stripTrailingZerosIfWhole = true)} ${selectedCurrency.shortLabel} → ${targetCurrency.shortLabel}"
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = Color.Transparent,
                                            border = BorderStroke(1.dp, ApricotAccent.copy(alpha = 0.22f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(
                                                        Brush.linearGradient(
                                                            listOf(PetrolDeep, Color(0xFF102C36))
                                                        )
                                                    )
                                                    .padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = conversionLine,
                                                    style = MaterialTheme.typography.titleLarge.copy(
                                                        fontFamily = JetBrainsMonoFamily
                                                    ),
                                                    fontWeight = FontWeight.Bold,
                                                    color = PureWhite,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = if (currentRates.hasRealRates) {
                                                        "${MoneyFormatter.formatRatePair(selectedCurrency, targetCurrency, previewRate, formatStyle, decimals)} · ${currentRates.sourceName}"
                                                    } else {
                                                        "Toca para sincronizar tasas"
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Color(0xFFBBD0D7),
                                                    maxLines = 1
                                                )
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            QuickRateWidgetProvider.QUICK_CHIP_AMOUNTS.forEach { chipAmt ->
                                                val isActive = parsedPreviewAmount.compareTo(chipAmt) == 0
                                                Surface(
                                                    onClick = { amountInput = chipAmt.toPlainString() },
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = when {
                                                        isActive -> ApricotAccent
                                                        previewDark -> Color(0xFF143643)
                                                        else -> PureWhite
                                                    },
                                                    border = if (isActive) null else previewBorder,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text(
                                                            text = chipAmt.toPlainString(),
                                                            style = MaterialTheme.typography.labelLarge.copy(
                                                                fontFamily = JetBrainsMonoFamily
                                                            ),
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (isActive) Color(0xFF0E252E) else previewTextPrimary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (!isBoardWidget) {
                                Text(
                                    text = "Moneda principal del widget",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(Currency.defaultOrder) { currency ->
                                        FilterChip(
                                            selected = selectedCurrency == currency,
                                            onClick = { selectedCurrency = currency },
                                            label = { Text(currency.shortLabel) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = "Monto predeterminado",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                OutlinedTextField(
                                    value = amountInput,
                                    onValueChange = { amountInput = it },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    placeholder = { Text("1") },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("widget_amount_input")
                                )
                            }

                            Text(
                                text = "Tema visual de los widgets",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            KambioSegmentedSwitch(
                                options = listOf(
                                    SegmentedSwitchOption(
                                        value = ThemeMode.SYSTEM,
                                        label = "Auto",
                                        testTag = "widget_theme_auto"
                                    ),
                                    SegmentedSwitchOption(
                                        value = ThemeMode.LIGHT,
                                        label = "Claro",
                                        testTag = "widget_theme_light"
                                    ),
                                    SegmentedSwitchOption(
                                        value = ThemeMode.DARK,
                                        label = "Oscuro",
                                        testTag = "widget_theme_dark"
                                    )
                                ),
                                selectedValue = widgetThemeMode,
                                onSelect = { widgetThemeMode = it },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "Los widgets se sincronizan automáticamente cada 30 min con conexión y al recibir cambios de tasas.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Button(
                                onClick = {
                                    val parsed =
                                        (MoneyFormatter.parseAmount(amountInput, formatStyle) as? ParseAmountResult.Valid)
                                            ?.value?.takeIf { it > BigDecimal.ZERO } ?: BigDecimal.ONE
                                    scope.launch {
                                        if (isBoardWidget) {
                                            container.preferencesRepository.setWidgetThemeMode(widgetThemeMode)
                                        } else {
                                            container.preferencesRepository.setWidgetConfig(
                                                currency = selectedCurrency,
                                                amount = parsed,
                                                themeMode = widgetThemeMode
                                            )
                                        }
                                        WidgetSyncCoordinator.syncPeriodicSchedule(this@WidgetConfigActivity)
                                        if (isBoardWidget) {
                                            RatesBoardWidgetProvider.updateSingleWidget(
                                                this@WidgetConfigActivity,
                                                manager,
                                                appWidgetId
                                            )
                                        } else {
                                            QuickRateWidgetProvider.updateSingleWidget(
                                                this@WidgetConfigActivity,
                                                manager,
                                                appWidgetId
                                            )
                                        }
                                        WidgetSyncCoordinator.updateAllWidgetsDirectly(this@WidgetConfigActivity)
                                        val resultIntent = Intent().putExtra(
                                            AppWidgetManager.EXTRA_APPWIDGET_ID,
                                            appWidgetId
                                        )
                                        setResult(RESULT_OK, resultIntent)
                                        finish()
                                    }
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ApricotAccent,
                                    contentColor = PureWhite
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("widget_save_button")
                            ) {
                                Text("Guardar widget", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
