package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.domain.model.Currency
import com.example.domain.model.ExchangeRates
import com.example.domain.model.MarketRateAsset
import com.example.domain.model.NumberFormatStyle
import com.example.domain.model.RateMode
import com.example.ui.theme.TextSizePreference
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.math.BigDecimal

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "calculadora_venezuela_prefs"
)

data class UserPreferences(
    val favoriteCurrencies: List<Currency> = Currency.defaultOrder,
    val defaultFromCurrency: Currency = Currency.USD,
    val defaultToCurrency: Currency = Currency.VES,
    val rateMode: RateMode = RateMode.AUTOMATIC,
    val manualUsdToVes: BigDecimal = BigDecimal.ZERO,
    val manualUsdtToVes: BigDecimal = BigDecimal.ZERO,
    val manualUsdToEur: BigDecimal = ExchangeRates.NEUTRAL_USD_TO_EUR,
    val manualUsdToCop: BigDecimal = ExchangeRates.NEUTRAL_USD_TO_COP,
    val cloudflareApiUrl: String = BuildConfig.RATES_API_BASE_URL,
    val numberFormatStyle: NumberFormatStyle = NumberFormatStyle.VENEZUELAN,
    val decimalPlaces: Int = 2,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val textSizePreference: TextSizePreference = TextSizePreference.NORMAL,
    val vibrateOnScan: Boolean = true,
    val widgetCurrency: Currency = Currency.USD,
    val widgetAmount: BigDecimal = BigDecimal.ONE,
    val widgetThemeMode: ThemeMode = ThemeMode.SYSTEM,
    val widgetDarkTheme: Boolean = false,
    val hasCompletedOnboarding: Boolean = false,
    val priceAlertsEnabled: Boolean = false,
    val alertBcvEnabled: Boolean = true,
    val alertUsdtEnabled: Boolean = true,
    val alertEurEnabled: Boolean = true,
    val alertBtcEnabled: Boolean = false,
    val pushAlertsEnabled: Boolean = true,
    val alertCheckIntervalMinutes: Int = 15,
    val fcmDeviceToken: String = "",
    val lastAlertSummary: String = "",
    val lastAlertTimestampMs: Long = 0L,
    val lastBackgroundCheckTimestampMs: Long = 0L,
    val lastAlertedBcv: BigDecimal = BigDecimal.ZERO,
    val lastAlertedUsdt: BigDecimal = BigDecimal.ZERO,
    val lastAlertedEur: BigDecimal = BigDecimal.ZERO,
    val lastAlertedBtc: BigDecimal = BigDecimal.ZERO
) {
    val enabledAlertAssets: Set<MarketRateAsset>
        get() = buildSet {
            if (alertBcvEnabled) add(MarketRateAsset.BCV)
            if (alertUsdtEnabled) add(MarketRateAsset.USDT)
            if (alertEurEnabled) add(MarketRateAsset.EUR)
            if (alertBtcEnabled) add(MarketRateAsset.BTC)
        }
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val FAVORITE_CURRENCIES = stringPreferencesKey("favorite_currencies")
        val DEFAULT_FROM_CURRENCY = stringPreferencesKey("default_from_currency")
        val DEFAULT_TO_CURRENCY = stringPreferencesKey("default_to_currency")
        val RATE_MODE = stringPreferencesKey("rate_mode")
        val MANUAL_USD_TO_VES = stringPreferencesKey("manual_usd_to_ves")
        val MANUAL_USDT_TO_VES = stringPreferencesKey("manual_usdt_to_ves")
        val MANUAL_USD_TO_EUR = stringPreferencesKey("manual_usd_to_eur")
        val MANUAL_USD_TO_COP = stringPreferencesKey("manual_usd_to_cop")
        val CLOUDFLARE_API_URL = stringPreferencesKey("cloudflare_api_url")
        val NUMBER_FORMAT = stringPreferencesKey("number_format")
        val DECIMAL_PLACES = intPreferencesKey("decimal_places")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val TEXT_SIZE = stringPreferencesKey("text_size")
        val VIBRATE_ON_SCAN = booleanPreferencesKey("vibrate_on_scan")
        val WIDGET_CURRENCY = stringPreferencesKey("widget_currency")
        val WIDGET_AMOUNT = stringPreferencesKey("widget_amount")
        val WIDGET_AMOUNT_V2_MIGRATED = booleanPreferencesKey("widget_amount_v2_migrated")
        val WIDGET_THEME_MODE = stringPreferencesKey("widget_theme_mode")
        val WIDGET_DARK_THEME = booleanPreferencesKey("widget_dark_theme")
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
        val PRICE_ALERTS_ENABLED = booleanPreferencesKey("price_alerts_enabled")
        val ALERT_BCV_ENABLED = booleanPreferencesKey("alert_bcv_enabled")
        val ALERT_USDT_ENABLED = booleanPreferencesKey("alert_usdt_enabled")
        val ALERT_EUR_ENABLED = booleanPreferencesKey("alert_eur_enabled")
        val ALERT_BTC_ENABLED = booleanPreferencesKey("alert_btc_enabled")
        val PUSH_ALERTS_ENABLED = booleanPreferencesKey("push_alerts_enabled")
        val ALERT_INTERVAL_MINUTES = intPreferencesKey("alert_interval_minutes")
        val FCM_DEVICE_TOKEN = stringPreferencesKey("fcm_device_token")
        val LAST_ALERT_SUMMARY = stringPreferencesKey("last_alert_summary")
        val LAST_ALERT_TIMESTAMP_MS = longPreferencesKey("last_alert_timestamp_ms")
        val LAST_BG_CHECK_TIMESTAMP_MS = longPreferencesKey("last_bg_check_timestamp_ms")
        val LAST_ALERTED_BCV = stringPreferencesKey("last_alerted_bcv")
        val LAST_ALERTED_USDT = stringPreferencesKey("last_alerted_usdt")
        val LAST_ALERTED_EUR = stringPreferencesKey("last_alerted_eur")
        val LAST_ALERTED_BTC = stringPreferencesKey("last_alerted_btc")
    }

    val preferencesFlow: Flow<UserPreferences> = context.userPreferencesDataStore.data.map { prefs ->
        val favCodes = prefs[Keys.FAVORITE_CURRENCIES]
            ?.split(",")
            ?.mapNotNull { code -> Currency.entries.firstOrNull { it.code == code.trim() } }
            ?.distinct()
            ?.takeIf { it.isNotEmpty() }
            ?: Currency.defaultOrder

        val orderedCurrencies = (favCodes + Currency.defaultOrder).distinct()

        UserPreferences(
            favoriteCurrencies = orderedCurrencies,
            defaultFromCurrency = Currency.fromCode(prefs[Keys.DEFAULT_FROM_CURRENCY]),
            defaultToCurrency = prefs[Keys.DEFAULT_TO_CURRENCY]?.let { Currency.fromCode(it) } ?: Currency.VES,
            rateMode = prefs[Keys.RATE_MODE]?.let { runCatching { RateMode.valueOf(it) }.getOrNull() }
                ?: RateMode.AUTOMATIC,
            manualUsdToVes = prefs[Keys.MANUAL_USD_TO_VES]?.toBigDecimalOrNull()
                ?.takeIf { it > BigDecimal.ZERO } ?: BigDecimal.ZERO,
            manualUsdtToVes = prefs[Keys.MANUAL_USDT_TO_VES]?.toBigDecimalOrNull()
                ?.takeIf { it > BigDecimal.ZERO } ?: BigDecimal.ZERO,
            manualUsdToEur = prefs[Keys.MANUAL_USD_TO_EUR]?.toBigDecimalOrNull()
                ?.takeIf { it > BigDecimal.ZERO } ?: ExchangeRates.NEUTRAL_USD_TO_EUR,
            manualUsdToCop = prefs[Keys.MANUAL_USD_TO_COP]?.toBigDecimalOrNull()
                ?.takeIf { it > BigDecimal.ZERO } ?: ExchangeRates.NEUTRAL_USD_TO_COP,
            cloudflareApiUrl = prefs[Keys.CLOUDFLARE_API_URL] ?: BuildConfig.RATES_API_BASE_URL,
            numberFormatStyle = prefs[Keys.NUMBER_FORMAT]?.let {
                runCatching { NumberFormatStyle.valueOf(it) }.getOrNull()
            } ?: NumberFormatStyle.VENEZUELAN,
            decimalPlaces = (prefs[Keys.DECIMAL_PLACES] ?: 2).coerceIn(0, 4),
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
            } ?: ThemeMode.SYSTEM,
            textSizePreference = prefs[Keys.TEXT_SIZE]?.let {
                runCatching { TextSizePreference.valueOf(it) }.getOrNull()
            } ?: TextSizePreference.NORMAL,
            vibrateOnScan = prefs[Keys.VIBRATE_ON_SCAN] ?: true,
            widgetCurrency = prefs[Keys.WIDGET_CURRENCY]?.let { Currency.fromCode(it) } ?: Currency.USD,
            widgetAmount = run {
                val migrated = prefs[Keys.WIDGET_AMOUNT_V2_MIGRATED] ?: false
                val stored = prefs[Keys.WIDGET_AMOUNT]?.toBigDecimalOrNull()
                    ?.takeIf { it > BigDecimal.ZERO }
                when {
                    stored == null -> BigDecimal.ONE
                    !migrated && stored.compareTo(BigDecimal("25")) == 0 -> BigDecimal.ONE
                    else -> stored
                }
            },
            widgetThemeMode = prefs[Keys.WIDGET_THEME_MODE]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
            } ?: if (prefs[Keys.WIDGET_DARK_THEME] == true) ThemeMode.DARK else ThemeMode.SYSTEM,
            widgetDarkTheme = prefs[Keys.WIDGET_DARK_THEME] ?: false,
            hasCompletedOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false,
            priceAlertsEnabled = prefs[Keys.PRICE_ALERTS_ENABLED] ?: false,
            alertBcvEnabled = prefs[Keys.ALERT_BCV_ENABLED] ?: true,
            alertUsdtEnabled = prefs[Keys.ALERT_USDT_ENABLED] ?: true,
            alertEurEnabled = prefs[Keys.ALERT_EUR_ENABLED] ?: true,
            alertBtcEnabled = prefs[Keys.ALERT_BTC_ENABLED] ?: false,
            pushAlertsEnabled = prefs[Keys.PUSH_ALERTS_ENABLED] ?: true,
            alertCheckIntervalMinutes = (prefs[Keys.ALERT_INTERVAL_MINUTES] ?: 15).coerceIn(15, 120),
            fcmDeviceToken = prefs[Keys.FCM_DEVICE_TOKEN] ?: "",
            lastAlertSummary = prefs[Keys.LAST_ALERT_SUMMARY] ?: "",
            lastAlertTimestampMs = prefs[Keys.LAST_ALERT_TIMESTAMP_MS] ?: 0L,
            lastBackgroundCheckTimestampMs = prefs[Keys.LAST_BG_CHECK_TIMESTAMP_MS] ?: 0L,
            lastAlertedBcv = prefs[Keys.LAST_ALERTED_BCV]?.toBigDecimalOrNull() ?: BigDecimal.ZERO,
            lastAlertedUsdt = prefs[Keys.LAST_ALERTED_USDT]?.toBigDecimalOrNull() ?: BigDecimal.ZERO,
            lastAlertedEur = prefs[Keys.LAST_ALERTED_EUR]?.toBigDecimalOrNull() ?: BigDecimal.ZERO,
            lastAlertedBtc = prefs[Keys.LAST_ALERTED_BTC]?.toBigDecimalOrNull() ?: BigDecimal.ZERO
        )
    }

    suspend fun getSnapshot(): UserPreferences = preferencesFlow.first()

    suspend fun setFavoriteOrder(currencies: List<Currency>) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.FAVORITE_CURRENCIES] = currencies.distinct().joinToString(",") { it.code }
        }
    }

    suspend fun setDefaultCurrencies(from: Currency, to: Currency) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_FROM_CURRENCY] = from.code
            prefs[Keys.DEFAULT_TO_CURRENCY] = to.code
        }
    }

    suspend fun setRateMode(mode: RateMode) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.RATE_MODE] = mode.name
        }
    }

    suspend fun setManualRates(
        usdToVes: BigDecimal,
        usdtToVes: BigDecimal? = null,
        usdToEur: BigDecimal? = null,
        usdToCop: BigDecimal? = null
    ) {
        context.userPreferencesDataStore.edit { prefs ->
            if (usdToVes > BigDecimal.ZERO) prefs[Keys.MANUAL_USD_TO_VES] = usdToVes.toPlainString()
            if (usdtToVes != null && usdtToVes > BigDecimal.ZERO) prefs[Keys.MANUAL_USDT_TO_VES] = usdtToVes.toPlainString()
            if (usdToEur != null && usdToEur > BigDecimal.ZERO) prefs[Keys.MANUAL_USD_TO_EUR] = usdToEur.toPlainString()
            if (usdToCop != null && usdToCop > BigDecimal.ZERO) prefs[Keys.MANUAL_USD_TO_COP] = usdToCop.toPlainString()
        }
    }

    suspend fun setCloudflareApiUrl(url: String) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.CLOUDFLARE_API_URL] = url.trim().trimEnd('/')
        }
    }

    suspend fun setNumberFormatStyle(style: NumberFormatStyle) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.NUMBER_FORMAT] = style.name
        }
    }

    suspend fun setDecimalPlaces(decimals: Int) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.DECIMAL_PLACES] = decimals.coerceIn(0, 4)
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setTextSizePreference(pref: TextSizePreference) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.TEXT_SIZE] = pref.name
        }
    }

    suspend fun setVibrateOnScan(enabled: Boolean) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.VIBRATE_ON_SCAN] = enabled
        }
    }

    suspend fun setWidgetConfig(
        currency: Currency,
        amount: BigDecimal,
        themeMode: ThemeMode
    ) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.WIDGET_CURRENCY] = currency.code
            prefs[Keys.WIDGET_AMOUNT] = amount.toPlainString()
            prefs[Keys.WIDGET_AMOUNT_V2_MIGRATED] = true
            prefs[Keys.WIDGET_THEME_MODE] = themeMode.name
            prefs[Keys.WIDGET_DARK_THEME] = (themeMode == ThemeMode.DARK)
        }
    }

    suspend fun setWidgetAmount(amount: BigDecimal) {
        if (amount <= BigDecimal.ZERO) return
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.WIDGET_AMOUNT] = amount.toPlainString()
            prefs[Keys.WIDGET_AMOUNT_V2_MIGRATED] = true
        }
    }

    suspend fun setWidgetThemeMode(themeMode: ThemeMode) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.WIDGET_THEME_MODE] = themeMode.name
            prefs[Keys.WIDGET_DARK_THEME] = (themeMode == ThemeMode.DARK)
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.HAS_COMPLETED_ONBOARDING] = completed
        }
    }

    suspend fun setPriceAlertsEnabled(enabled: Boolean) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.PRICE_ALERTS_ENABLED] = enabled
        }
    }

    suspend fun setAlertAssetEnabled(asset: MarketRateAsset, enabled: Boolean) {
        context.userPreferencesDataStore.edit { prefs ->
            when (asset) {
                MarketRateAsset.BCV -> prefs[Keys.ALERT_BCV_ENABLED] = enabled
                MarketRateAsset.USDT -> prefs[Keys.ALERT_USDT_ENABLED] = enabled
                MarketRateAsset.EUR -> prefs[Keys.ALERT_EUR_ENABLED] = enabled
                MarketRateAsset.BTC -> prefs[Keys.ALERT_BTC_ENABLED] = enabled
            }
        }
    }

    suspend fun setPushAlertsEnabled(enabled: Boolean) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.PUSH_ALERTS_ENABLED] = enabled
        }
    }

    suspend fun setAlertCheckIntervalMinutes(minutes: Int) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.ALERT_INTERVAL_MINUTES] = minutes.coerceIn(15, 120)
        }
    }

    suspend fun saveFcmDeviceToken(token: String) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.FCM_DEVICE_TOKEN] = token.trim()
        }
    }

    suspend fun recordLastAlert(summary: String, timestampMs: Long = System.currentTimeMillis()) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.LAST_ALERT_SUMMARY] = summary
            prefs[Keys.LAST_ALERT_TIMESTAMP_MS] = timestampMs
        }
    }

    suspend fun recordLastBackgroundCheck(timestampMs: Long = System.currentTimeMillis()) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.LAST_BG_CHECK_TIMESTAMP_MS] = timestampMs
        }
    }

    suspend fun saveAlertBaseline(
        bcv: BigDecimal,
        usdt: BigDecimal,
        eur: BigDecimal,
        btc: BigDecimal
    ) {
        context.userPreferencesDataStore.edit { prefs ->
            if (bcv > BigDecimal.ZERO) prefs[Keys.LAST_ALERTED_BCV] = bcv.toPlainString()
            if (usdt > BigDecimal.ZERO) prefs[Keys.LAST_ALERTED_USDT] = usdt.toPlainString()
            if (eur > BigDecimal.ZERO) prefs[Keys.LAST_ALERTED_EUR] = eur.toPlainString()
            if (btc > BigDecimal.ZERO) prefs[Keys.LAST_ALERTED_BTC] = btc.toPlainString()
        }
    }

    suspend fun clearAll() {
        context.userPreferencesDataStore.edit { it.clear() }
    }
}
