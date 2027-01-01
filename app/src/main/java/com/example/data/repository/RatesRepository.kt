package com.example.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.local.CachedRateDao
import com.example.data.local.CachedRateEntity
import com.example.data.local.RateHistoryDao
import com.example.data.local.RateHistoryPointEntity
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.DolarApiHistoricalItem
import com.example.data.remote.RatesApiService
import com.example.domain.model.ExchangeRates
import com.example.domain.model.MarketRateAsset
import com.example.domain.model.RateHistoryPoint
import com.example.domain.model.RateMode
import com.example.domain.model.RateSourceType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.InetAddress
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.random.Random

data class RateRefreshResult(
    val success: Boolean,
    val message: String
)

class RatesRepository(
    private val context: Context,
    private val cachedRateDao: CachedRateDao,
    private val rateHistoryDao: RateHistoryDao,
    private val preferencesRepository: UserPreferencesRepository,
    private val apiService: RatesApiService,
    private val onRatesUpdated: (triggerAlertEvaluation: Boolean) -> Unit = {}
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _networkWarning = MutableStateFlow<String?>(null)
    val networkWarning: StateFlow<String?> = _networkWarning.asStateFlow()

    private val _lastFetchWasOffline = MutableStateFlow(false)

    // Client-side TTL + random jitter to avoid thundering herd at multi-million user scale
    private val autoRefreshTtlMs: Long = 15L * 60L * 1000L + Random.nextLong(0L, 120_000L)
    @Volatile
    private var lastManualRefreshAtMs: Long = 0L

    val activeRates: StateFlow<ExchangeRates> = combine(
        cachedRateDao.observeLatest(),
        preferencesRepository.preferencesFlow,
        _lastFetchWasOffline,
        _networkWarning
    ) { cached, prefs, offlineFlag, warning ->
        resolveActiveRates(cached, prefs, offlineFlag, warning)
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = ExchangeRates.unavailable()
    )

    /**
     * Emits strictly REAL historical points persisted in Room.
     * Never injects synthetic sine waves or hardcoded dummy values.
     */
    val rateHistoryByAsset: StateFlow<Map<MarketRateAsset, List<RateHistoryPoint>>> =
        rateHistoryDao.observeAll()
            .map { entities ->
                val grouped = entities.mapNotNull { it.toDomain() }
                    .groupBy { it.asset }
                MarketRateAsset.entries.associateWith { asset ->
                    val uniqueOrdered = grouped[asset].orEmpty()
                        .associateBy { it.dateIso }
                        .values
                        .sortedBy { it.dateIso }
                    sanitizeHistorySeries(uniqueOrdered)
                }
            }
            .stateIn(
                scope = scope,
                started = SharingStarted.Eagerly,
                initialValue = emptyMap()
            )

    suspend fun getActiveRatesOnce(): ExchangeRates {
        val cached = cachedRateDao.getLatestOnce()
        val prefs = preferencesRepository.getSnapshot()
        return resolveActiveRates(cached, prefs, !isNetworkAvailable(), _networkWarning.value)
    }

    private fun resolveActiveRates(
        cached: CachedRateEntity?,
        prefs: UserPreferences,
        offlineFlag: Boolean,
        warning: String?
    ): ExchangeRates {
        val baseCached = cached?.toDomain()

        if (prefs.rateMode == RateMode.MANUAL && prefs.manualUsdToVes > BigDecimal.ZERO) {
            return ExchangeRates(
                usdToVes = prefs.manualUsdToVes,
                usdtToVes = prefs.manualUsdtToVes.takeIf { it > BigDecimal.ZERO }
                    ?: baseCached?.usdtToVes?.takeIf { it > BigDecimal.ZERO }
                    ?: prefs.manualUsdToVes,
                usdToEur = prefs.manualUsdToEur.takeIf { it > BigDecimal.ZERO }
                    ?: baseCached?.usdToEur?.takeIf { it > BigDecimal.ZERO }
                    ?: ExchangeRates.NEUTRAL_USD_TO_EUR,
                usdToCop = prefs.manualUsdToCop.takeIf { it > BigDecimal.ZERO }
                    ?: baseCached?.usdToCop?.takeIf { it > BigDecimal.ZERO }
                    ?: ExchangeRates.NEUTRAL_USD_TO_COP,
                btcToUsd = baseCached?.btcToUsd ?: BigDecimal.ZERO,
                sourceName = "Tasa manual",
                sourceType = RateSourceType.MANUAL,
                updatedAtEpochMillis = System.currentTimeMillis(),
                isOfflineFallback = false,
                errorMessage = null
            )
        }

        if (baseCached == null || !baseCached.hasRealRates) {
            return ExchangeRates.unavailable(
                isOffline = offlineFlag,
                message = warning ?: if (offlineFlag) {
                    "Sin conexión y sin tasa guardada todavía."
                } else {
                    null
                }
            )
        }

        val isOffline = offlineFlag || baseCached.sourceType == RateSourceType.CACHED_OFFLINE
        return baseCached.copy(
            isOfflineFallback = isOffline,
            errorMessage = if (isOffline) {
                warning ?: "Sin conexión. Usando la última tasa guardada."
            } else {
                warning
            }
        )
    }

    /**
     * Fetches real rates from the configured Edge CDN (Cloudflare Pages / Worker) or public APIs.
     * Uses an atomic compareAndSet lock so concurrent foreground/widget/worker callers never overlap.
     * When [force] is false, skips unnecessary network hits if real cached data is fresher than TTL+jitter.
     */
    suspend fun refreshRates(
        force: Boolean = true,
        triggerAlertEvaluation: Boolean = true
    ): RateRefreshResult = withContext(Dispatchers.IO) {
        if (!_isRefreshing.compareAndSet(false, true)) {
            return@withContext RateRefreshResult(false, "Actualización en curso")
        }

        try {
            val now = System.currentTimeMillis()
            val cached = cachedRateDao.getLatestOnce()?.toDomain()

            if (!force && cached != null && cached.hasRealRates) {
                val ageMs = now - cached.updatedAtEpochMillis
                if (ageMs in 0..autoRefreshTtlMs) {
                    if (rateHistoryDao.countAll() < 5 && isNetworkAvailable()) {
                        scope.launch { runCatching { syncHistoricalSeries(cached) } }
                    }
                    return@withContext RateRefreshResult(true, "Tasas al día")
                }
            }

            if (force && triggerAlertEvaluation && (now - lastManualRefreshAtMs) < 8_000L && cached != null && cached.hasRealRates) {
                return@withContext RateRefreshResult(true, "Tasas recién actualizadas")
            }

            if (!isNetworkAvailable()) {
                _lastFetchWasOffline.value = true
                val msg = if (cached != null && cached.hasRealRates) {
                    "Sin conexión. Usando la última tasa guardada."
                } else {
                    "Sin conexión. Conéctate o ingresa una tasa manual."
                }
                _networkWarning.value = msg
                return@withContext RateRefreshResult(false, msg)
            }

            lastManualRefreshAtMs = now
            val prefs = preferencesRepository.getSnapshot()
            val cdnBaseUrl = prefs.cloudflareApiUrl.trim().trimEnd('/')

            // 1. Prefer free Edge CDN / Cloudflare endpoint if configured and validated
            var updatedRates: ExchangeRates? = null
            if (isValidRemoteEndpointUrl(cdnBaseUrl)) {
                updatedRates = runCatching { fetchFromEdgeCdn(cdnBaseUrl) }.getOrNull()
            }

            // 2. Fallback to real free public APIs (BCV + Paralelo/USDT + OpenER EUR/COP + Coinbase BTC)
            if (updatedRates == null || !updatedRates.isValid()) {
                updatedRates = runCatching { fetchFromPublicApis() }.getOrNull()
            }

            if (updatedRates != null && updatedRates.isValid()) {
                persistRate(updatedRates)
                scope.launch {
                    runCatching { syncHistoricalSeries(updatedRates, cdnBaseUrl) }
                }
                _lastFetchWasOffline.value = false
                _networkWarning.value = null
                onRatesUpdated(triggerAlertEvaluation)
                return@withContext RateRefreshResult(true, "Tasas actualizadas (${updatedRates.sourceName})")
            }

            _lastFetchWasOffline.value = true
            val failMsg = if (cached != null && cached.hasRealRates) {
                "Fuente no disponible. Usando última tasa guardada."
            } else {
                "No se pudieron obtener tasas. Ingresa una tasa manual."
            }
            _networkWarning.value = failMsg
            RateRefreshResult(false, failMsg)
        } finally {
            _isRefreshing.value = false
        }
    }

    suspend fun refreshHistoryNow() = withContext(Dispatchers.IO) {
        if (!isNetworkAvailable()) return@withContext
        val current = activeRates.value
        if (!current.hasRealRates) return@withContext
        val cdnBaseUrl = preferencesRepository.getSnapshot().cloudflareApiUrl.trim().trimEnd('/')
        runCatching { syncHistoricalSeries(current, cdnBaseUrl) }
    }

    suspend fun saveQuickManualRate(bcvRate: BigDecimal, usdtRate: BigDecimal? = null) {
        if (bcvRate <= BigDecimal.ZERO) return
        preferencesRepository.setManualRates(
            usdToVes = bcvRate,
            usdtToVes = usdtRate?.takeIf { it > BigDecimal.ZERO } ?: bcvRate
        )
        preferencesRepository.setRateMode(RateMode.MANUAL)
        onRatesUpdated(false)
    }

    suspend fun checkCloudflareHealth(baseUrl: String): Boolean = withContext(Dispatchers.IO) {
        val clean = baseUrl.trim().trimEnd('/')
        if (!isValidRemoteEndpointUrl(clean)) return@withContext false
        runCatching {
            val health = apiService.getCloudflareHealth("$clean/health")
            health.status.equals("ok", ignoreCase = true)
        }.getOrDefault(false)
    }

    private suspend fun fetchFromEdgeCdn(baseUrl: String): ExchangeRates? {
        val ratesEndpoint = if (baseUrl.endsWith(".json")) baseUrl else "$baseUrl/rates"
        val response = apiService.getCloudflareRates(ratesEndpoint)
        val ves = response.rates["VES"] ?: response.rates["Bs"] ?: return null
        val usdt = response.rates["USDT"] ?: 0.0
        val eur = response.rates["EUR"] ?: ExchangeRates.NEUTRAL_USD_TO_EUR.toDouble()
        val cop = response.rates["COP"] ?: ExchangeRates.NEUTRAL_USD_TO_COP.toDouble()
        val btc = response.rates["BTC_USD"] ?: 0.0
        if (ves <= 0.0 || eur <= 0.0 || cop <= 0.0) return null

        return ExchangeRates(
            usdToVes = BigDecimal.valueOf(ves).setScale(4, RoundingMode.HALF_UP),
            usdtToVes = if (usdt > 0.0) BigDecimal.valueOf(usdt).setScale(4, RoundingMode.HALF_UP) else BigDecimal.ZERO,
            usdToEur = BigDecimal.valueOf(eur).setScale(4, RoundingMode.HALF_UP),
            usdToCop = BigDecimal.valueOf(cop).setScale(2, RoundingMode.HALF_UP),
            btcToUsd = if (btc > 0.0) BigDecimal.valueOf(btc).setScale(2, RoundingMode.HALF_UP) else BigDecimal.ZERO,
            sourceName = response.source?.takeIf { it.isNotBlank() } ?: "CDN · BCV",
            sourceType = RateSourceType.AUTOMATIC_CLOUDFLARE,
            updatedAtEpochMillis = response.updatedAtEpochMs ?: System.currentTimeMillis(),
            isOfflineFallback = false
        )
    }

    private suspend fun fetchFromPublicApis(): ExchangeRates? = coroutineScope {
        val bcvDeferred = async { runCatching { apiService.getDolarApiOfficial() }.getOrNull() }
        val parallelDeferred = async { runCatching { apiService.getDolarApiParallel() }.getOrNull() }
        val openDeferred = async { runCatching { apiService.getOpenExchangeRates() }.getOrNull() }
        val btcDeferred = async { runCatching { apiService.getCoinbaseBtcSpot() }.getOrNull() }

        val bcv = bcvDeferred.await()
        val parallel = parallelDeferred.await()
        val openRates = openDeferred.await()
        val btcSpot = btcDeferred.await()

        val vesFromBcv = bcv?.promedio?.takeIf { it > 0.0 }
        val vesFromOpen = openRates?.rates?.get("VES")?.takeIf { it > 0.0 }
        val finalVes = vesFromBcv ?: vesFromOpen ?: return@coroutineScope null

        val finalUsdt = parallel?.promedio?.takeIf { it > 0.0 } ?: 0.0
        val finalEur = openRates?.rates?.get("EUR")?.takeIf { it > 0.0 }
            ?: ExchangeRates.NEUTRAL_USD_TO_EUR.toDouble()
        val finalCop = openRates?.rates?.get("COP")?.takeIf { it > 0.0 }
            ?: ExchangeRates.NEUTRAL_USD_TO_COP.toDouble()
        val finalBtc = btcSpot?.data?.amount?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 0.0

        val sourceLabel = if (vesFromBcv != null) "Tasas al día" else "Referencia pública"

        ExchangeRates(
            usdToVes = BigDecimal.valueOf(finalVes).setScale(4, RoundingMode.HALF_UP),
            usdtToVes = if (finalUsdt > 0.0) BigDecimal.valueOf(finalUsdt).setScale(4, RoundingMode.HALF_UP) else BigDecimal.ZERO,
            usdToEur = BigDecimal.valueOf(finalEur).setScale(4, RoundingMode.HALF_UP),
            usdToCop = BigDecimal.valueOf(finalCop).setScale(2, RoundingMode.HALF_UP),
            btcToUsd = if (finalBtc > 0.0) BigDecimal.valueOf(finalBtc).setScale(2, RoundingMode.HALF_UP) else BigDecimal.ZERO,
            sourceName = sourceLabel,
            sourceType = RateSourceType.AUTOMATIC_PUBLIC,
            updatedAtEpochMillis = System.currentTimeMillis(),
            isOfflineFallback = false
        )
    }

    private suspend fun syncHistoricalSeries(
        latestRates: ExchangeRates,
        cdnBaseUrl: String = ""
    ) = coroutineScope {
        // 1. Try unified Edge CDN /history endpoint first if configured and validated
        if (isValidRemoteEndpointUrl(cdnBaseUrl)) {
            val historyUrl = if (cdnBaseUrl.endsWith(".json")) {
                cdnBaseUrl.replace("rates.json", "history.json")
            } else {
                "$cdnBaseUrl/history"
            }
            val cdnHistory = runCatching { apiService.getCloudflareHistory(historyUrl) }.getOrNull()
            if (cdnHistory != null && cdnHistory.series.isNotEmpty()) {
                val cdnEntities = mutableListOf<RateHistoryPointEntity>()
                cdnHistory.series.forEach { (assetKey, items) ->
                    val assetEnum = MarketRateAsset.entries.firstOrNull { it.id.equals(assetKey, ignoreCase = true) }
                        ?: return@forEach
                    items.forEach { item ->
                        val dateRaw = item.dateIso?.take(10) ?: return@forEach
                        val value = item.value?.takeIf { it > 0.0 } ?: return@forEach
                        val epoch = parseIsoDateNoonUtc(dateRaw) ?: return@forEach
                        cdnEntities.add(
                            RateHistoryPointEntity(
                                asset = assetEnum.id,
                                dateIso = dateRaw,
                                value = BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toPlainString(),
                                epochMillis = epoch
                            )
                        )
                    }
                }
                if (cdnEntities.isNotEmpty()) {
                    val deduped = cdnEntities.associateBy { it.asset to it.dateIso }.values.toList()
                    rateHistoryDao.replaceAll(deduped)
                    return@coroutineScope
                }
            }
        }

        // 2. Fallback to real public historical APIs
        val bcvHistoryDeferred = async {
            runCatching {
                apiService.getDolarApiHistory("https://ve.dolarapi.com/v1/historicos/dolares/oficial")
            }.getOrNull()
        }
        val usdtHistoryDeferred = async {
            runCatching {
                apiService.getDolarApiHistory("https://ve.dolarapi.com/v1/historicos/dolares/paralelo")
            }.getOrNull()
        }
        val btcKlinesDeferred = async {
            runCatching {
                apiService.getBinanceBtcKlinesRaw().use { it.string() }
            }.getOrNull()
        }

        val allEntities = mutableListOf<RateHistoryPointEntity>()

        // Parse real BCV + derive real EUR/VES history from BCV / usdToEur
        val bcvItems = bcvHistoryDeferred.await().orEmpty().takeLast(90)
        bcvItems.forEach { item ->
            parseDolarHistoryEntity(MarketRateAsset.BCV, item)?.let { bcvEntity ->
                allEntities.add(bcvEntity)
                val bcvVal = bcvEntity.value.toBigDecimalOrNull()
                if (bcvVal != null && latestRates.usdToEur > BigDecimal.ZERO) {
                    val eurVes = bcvVal.divide(latestRates.usdToEur, 4, RoundingMode.HALF_UP)
                    allEntities.add(
                        RateHistoryPointEntity(
                            asset = MarketRateAsset.EUR.id,
                            dateIso = bcvEntity.dateIso,
                            value = eurVes.setScale(2, RoundingMode.HALF_UP).toPlainString(),
                            epochMillis = bcvEntity.epochMillis
                        )
                    )
                }
            }
        }

        // Parse real USDT / Paralelo history
        val usdtItems = usdtHistoryDeferred.await().orEmpty().takeLast(90)
        usdtItems.forEach { item ->
            parseDolarHistoryEntity(MarketRateAsset.USDT, item)?.let {
                allEntities.add(it)
            }
        }

        // Parse real Bitcoin daily klines from Binance public API
        val utcIsoFormatter = utcIsoDateFormat.get()!!
        val btcJson = btcKlinesDeferred.await()
        if (!btcJson.isNullOrBlank()) {
            runCatching {
                val root = JSONArray(btcJson)
                for (i in 0 until root.length()) {
                    val candle = root.optJSONArray(i) ?: continue
                    val openTimeMs = candle.optLong(0, 0L)
                    val closePrice = candle.optString(4, "").toBigDecimalOrNull() ?: continue
                    if (openTimeMs > 0L && closePrice > BigDecimal.ZERO) {
                        val dateIso = utcIsoFormatter.format(Date(openTimeMs))
                        val noonEpoch = parseIsoDateNoonUtc(dateIso) ?: openTimeMs
                        allEntities.add(
                            RateHistoryPointEntity(
                                asset = MarketRateAsset.BTC.id,
                                dateIso = dateIso,
                                value = closePrice.setScale(2, RoundingMode.HALF_UP).toPlainString(),
                                epochMillis = noonEpoch
                            )
                        )
                    }
                }
            }
        }

        // Append today's verified real live point ONLY when it doesn't invert a newer official BCV value date
        val todayIso = localIsoDateFormat.get()!!.format(Date())
        val todayNoonEpoch = parseIsoDateNoonUtc(todayIso) ?: System.currentTimeMillis()
        MarketRateAsset.entries.forEach { asset ->
            val currentVal = latestRates.valueForAsset(asset)
            if (currentVal > BigDecimal.ZERO) {
                val latestExisting = allEntities
                    .filter { it.asset == asset.id }
                    .maxByOrNull { it.dateIso }
                val targetIso = if (latestExisting != null && latestExisting.dateIso > todayIso) {
                    latestExisting.dateIso
                } else {
                    todayIso
                }
                val targetEpoch = parseIsoDateNoonUtc(targetIso) ?: todayNoonEpoch
                allEntities.add(
                    RateHistoryPointEntity(
                        asset = asset.id,
                        dateIso = targetIso,
                        value = currentVal.setScale(2, RoundingMode.HALF_UP).toPlainString(),
                        epochMillis = targetEpoch
                    )
                )
            }
        }

        if (allEntities.isNotEmpty()) {
            val deduped = allEntities.associateBy { it.asset to it.dateIso }.values.toList()
            rateHistoryDao.replaceAll(deduped)
        }
    }

    /**
     * Filters out anomalous API glitches (zero/negative values or impossible >2.5x single-point spikes
     * compared to median) so charts never display bogus outlier spikes.
     */
    private fun sanitizeHistorySeries(points: List<RateHistoryPoint>): List<RateHistoryPoint> {
        val positive = points.filter { it.value > BigDecimal.ZERO }
        if (positive.size < 4) return positive
        val sortedVals = positive.map { it.value.toDouble() }.sorted()
        val median = sortedVals[sortedVals.size / 2]
        if (median <= 0.0) return positive
        val minAllowed = median * 0.35
        val maxAllowed = median * 2.5
        return positive.filter { pt ->
            val v = pt.value.toDouble()
            v in minAllowed..maxAllowed
        }
    }

    private fun parseDolarHistoryEntity(
        asset: MarketRateAsset,
        item: DolarApiHistoricalItem
    ): RateHistoryPointEntity? {
        val dateRaw = item.fecha?.take(10) ?: return null
        val value = item.promedio?.takeIf { it > 0.0 } ?: return null
        val epoch = parseIsoDateNoonUtc(dateRaw) ?: return null
        return RateHistoryPointEntity(
            asset = asset.id,
            dateIso = dateRaw,
            value = BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toPlainString(),
            epochMillis = epoch
        )
    }

    private fun parseIsoDateNoonUtc(dateIso: String): Long? {
        val parser = utcIsoDateFormat.get()!!
        val midnightUtc = runCatching { parser.parse(dateIso)?.time }.getOrNull() ?: return null
        return midnightUtc + 12L * 60L * 60L * 1000L
    }

    private suspend fun persistRate(rates: ExchangeRates) {
        cachedRateDao.upsert(
            CachedRateEntity(
                id = 1,
                usdToVes = rates.usdToVes.toPlainString(),
                usdtToVes = rates.usdtToVes.toPlainString(),
                usdToEur = rates.usdToEur.toPlainString(),
                usdToCop = rates.usdToCop.toPlainString(),
                btcToUsd = rates.btcToUsd.toPlainString(),
                sourceName = rates.sourceName,
                sourceType = rates.sourceType.name,
                updatedAtMillis = rates.updatedAtEpochMillis
            )
        )
    }

    suspend fun clearCachedRates() {
        cachedRateDao.clear()
        rateHistoryDao.clear()
        _networkWarning.value = null
    }

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun CachedRateEntity.toDomain(): ExchangeRates? {
        val ves = usdToVes.toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO } ?: return null
        val eur = usdToEur.toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO } ?: ExchangeRates.NEUTRAL_USD_TO_EUR
        val cop = usdToCop.toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO } ?: ExchangeRates.NEUTRAL_USD_TO_COP
        val parsedSource = runCatching { RateSourceType.valueOf(sourceType) }
            .getOrDefault(RateSourceType.CACHED_OFFLINE)
        return ExchangeRates(
            usdToVes = ves,
            usdtToVes = usdtToVes.toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO } ?: BigDecimal.ZERO,
            usdToEur = eur,
            usdToCop = cop,
            btcToUsd = btcToUsd.toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO } ?: BigDecimal.ZERO,
            sourceName = sourceName,
            sourceType = parsedSource,
            updatedAtEpochMillis = updatedAtMillis
        )
    }

    private fun RateHistoryPointEntity.toDomain(): RateHistoryPoint? {
        val assetEnum = MarketRateAsset.entries.firstOrNull { it.id == asset } ?: return null
        val bd = value.toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO } ?: return null
        val canonicalEpoch = parseIsoDateNoonUtc(dateIso) ?: epochMillis
        val labelFmt = utcShortLabelFormat.get()!!
        return RateHistoryPoint(
            asset = assetEnum,
            dateIso = dateIso,
            dateLabel = labelFmt.format(Date(canonicalEpoch)),
            value = bd,
            epochMillis = canonicalEpoch
        )
    }

    companion object {
        private val utcIsoDateFormat: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
                isLenient = false
            }
        }

        private val localIsoDateFormat: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                isLenient = false
            }
        }

        private val utcShortLabelFormat: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
            SimpleDateFormat("dd MMM", Locale.forLanguageTag("es-VE")).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
        }

        /**
         * Validates that a custom Edge CDN / remote rates base URL is strictly HTTPS,
         * carries no embedded credentials, and targets a public domain rather than local/private hosts.
         */
        fun isValidRemoteEndpointUrl(rawUrl: String): Boolean {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty() || !trimmed.startsWith("https://", ignoreCase = true)) return false
            val parsed = trimmed.toHttpUrlOrNull() ?: return false
            if (!parsed.isHttps) return false
            if (parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) return false
            val host = parsed.host.lowercase(Locale.US)
            if (host.isBlank() || !host.contains('.')) return false
            if (host == "localhost" || host.endsWith(".local") || host.endsWith(".internal")) return false
            if (isPrivateOrLoopbackIpLiteral(host)) return false
            return true
        }

        private fun isPrivateOrLoopbackIpLiteral(host: String): Boolean {
            val cleanHost = host.removePrefix("[").removeSuffix("]")
            val isIpLiteral = cleanHost.all { it.isDigit() || it == '.' } || cleanHost.contains(':')
            if (!isIpLiteral) return false
            return runCatching {
                val addr = InetAddress.getByName(cleanHost)
                addr.isAnyLocalAddress ||
                    addr.isLoopbackAddress ||
                    addr.isLinkLocalAddress ||
                    addr.isSiteLocalAddress ||
                    addr.isMulticastAddress
            }.getOrDefault(true)
        }
    }
}
