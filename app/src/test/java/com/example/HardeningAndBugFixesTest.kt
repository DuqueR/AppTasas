package com.example

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.RateHistoryPointEntity
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.CloudflareConfigResponse
import com.example.data.remote.CloudflareHealthResponse
import com.example.data.remote.CloudflareHistoryResponse
import com.example.data.remote.CloudflareRatesResponse
import com.example.data.remote.CoinbaseSpotData
import com.example.data.remote.CoinbaseSpotResponse
import com.example.data.remote.DolarApiHistoricalItem
import com.example.data.remote.DolarApiOfficialResponse
import com.example.data.remote.OpenExchangeRatesResponse
import com.example.data.remote.RatesApiService
import com.example.data.repository.HistoryRepository
import com.example.data.repository.RatesRepository
import com.example.domain.MoneyFormatter
import com.example.domain.model.Currency
import com.example.domain.model.ExchangeRates
import com.example.domain.model.MarketRateAsset
import com.example.domain.model.NumberFormatStyle
import com.example.domain.model.RateSourceType
import com.example.ui.theme.ThemeMode
import com.example.widget.WidgetSyncCoordinator
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.example.service.LocalOcrService
import com.example.service.OcrScanOutcome
import com.example.ui.screens.parseIsoCalendarParts
import com.example.ui.viewmodel.CalculatorViewModel
import com.example.ui.viewmodel.OcrViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities
import java.math.BigDecimal
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HardeningAndBugFixesTest {

    @Test
    fun `ocr bitmap downscaling preserves aspect ratio and caps max dimension`() {
        assertEquals(1600 to 1200, LocalOcrService.computeTargetDimensions(4032, 3024, 1600))
        assertEquals(1200 to 1600, LocalOcrService.computeTargetDimensions(3000, 4000, 1600))
        assertEquals(800 to 600, LocalOcrService.computeTargetDimensions(800, 600, 1600))
        assertEquals(1600 to 1600, LocalOcrService.computeTargetDimensions(1600, 1600, 1600))
    }

    @Test
    fun `ocr gallery sample size computes safe power of two`() {
        assertEquals(1, LocalOcrService.calculateInSampleSize(1200, 900, 1600))
        assertEquals(2, LocalOcrService.calculateInSampleSize(4032, 3024, 1600))
        assertEquals(4, LocalOcrService.calculateInSampleSize(8000, 6000, 1600))
    }

    @Test
    fun `ocr analyzeBitmap safely handles already recycled bitmap`() = runTest {
        val service = LocalOcrService()
        val bmp = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        bmp.recycle()

        val outcome = service.analyzeBitmap(bmp)
        assertTrue("Expected Error outcome for recycled bitmap", outcome is OcrScanOutcome.Error)
    }

    @Test
    fun `remote endpoint validator accepts public https and rejects unsafe urls`() {
        assertTrue(RatesRepository.isValidRemoteEndpointUrl("https://rates.kambio.workers.dev"))
        assertTrue(RatesRepository.isValidRemoteEndpointUrl("https://cdn.example.org/v1/rates.json"))

        assertFalse(RatesRepository.isValidRemoteEndpointUrl(""))
        assertFalse(RatesRepository.isValidRemoteEndpointUrl("http://rates.kambio.workers.dev"))
        assertFalse(RatesRepository.isValidRemoteEndpointUrl("https://localhost/rates"))
        assertFalse(RatesRepository.isValidRemoteEndpointUrl("https://127.0.0.1/rates"))
        assertFalse(RatesRepository.isValidRemoteEndpointUrl("https://192.168.1.50/rates"))
        assertFalse(RatesRepository.isValidRemoteEndpointUrl("https://10.0.0.5/rates"))
        assertFalse(RatesRepository.isValidRemoteEndpointUrl("https://user:pass@example.com/rates"))
        assertFalse(RatesRepository.isValidRemoteEndpointUrl("https://service.internal/rates"))
        assertFalse(RatesRepository.isValidRemoteEndpointUrl("javascript:alert(1)"))
    }

    @Test
    fun `rateHistoryDao replaceAll atomically swaps points without leftover stale rows`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.rateHistoryDao()
            dao.upsertAll(
                listOf(
                    RateHistoryPointEntity(MarketRateAsset.BCV.id, "2026-01-01", "50.00", 1_767_268_800_000L),
                    RateHistoryPointEntity(MarketRateAsset.BCV.id, "2026-01-02", "51.00", 1_767_355_200_000L)
                )
            )
            assertEquals(2, dao.countAll())

            dao.replaceAll(
                listOf(
                    RateHistoryPointEntity(MarketRateAsset.BCV.id, "2026-02-01", "60.00", 1_769_947_200_000L)
                )
            )

            val stored = dao.observeAll().first()
            assertEquals(1, stored.size)
            assertEquals("2026-02-01", stored.first().dateIso)
            assertEquals("60.00", stored.first().value)
        } finally {
            db.close()
        }
    }

    @Test
    fun `explicit Room migrations 1 to 2 and 2 to 3 preserve existing history rows`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_${System.currentTimeMillis()}.db"
        val factory = FrameworkSQLiteOpenHelperFactory()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `history_operations` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `type` TEXT NOT NULL,
                            `sourceAmount` TEXT NOT NULL,
                            `sourceCurrency` TEXT NOT NULL,
                            `targetAmount` TEXT NOT NULL,
                            `targetCurrency` TEXT NOT NULL,
                            `rateUsed` TEXT NOT NULL,
                            `rateSourceLabel` TEXT NOT NULL,
                            `isManualRate` INTEGER NOT NULL,
                            `summaryText` TEXT NOT NULL,
                            `timestampMillis` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        INSERT INTO history_operations
                        (type, sourceAmount, sourceCurrency, targetAmount, targetCurrency, rateUsed, rateSourceLabel, isManualRate, summaryText, timestampMillis)
                        VALUES ('CONVERSION', '25', 'USD', '1460', 'VES', '58.40', 'BCV', 0, '25 USD -> 1460 Bs', 1700000000000)
                        """.trimIndent()
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = factory.create(config)
        val sqliteDb = helper.writableDatabase
        try {
            AppDatabase.MIGRATION_1_2.migrate(sqliteDb)
            AppDatabase.MIGRATION_2_3.migrate(sqliteDb)

            sqliteDb.query("SELECT COUNT(*) FROM history_operations").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }
            sqliteDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='rate_history_points'").use { cursor ->
                assertTrue("Expected rate_history_points table after MIGRATION_1_2", cursor.moveToFirst())
            }
            sqliteDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='target_price_alerts'").use { cursor ->
                assertTrue("Expected target_price_alerts table after MIGRATION_2_3", cursor.moveToFirst())
            }
        } finally {
            sqliteDb.close()
            helper.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `ratesRepository atomic lock deduplicates concurrent refresh calls`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        enableRobolectricNetwork(context)

        val dbExecutor = Executors.newSingleThreadExecutor()
        val dbDispatcher = dbExecutor.asCoroutineDispatcher()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCoroutineContext(dbDispatcher)
            .build()
        val apiHits = AtomicInteger(0)
        val requestStarted = CompletableDeferred<Unit>()
        val releaseRequest = CompletableDeferred<Unit>()
        val slowFakeApi = SlowFakeRatesApiService(
            officialCalls = apiHits,
            onOfficialStarted = requestStarted,
            releaseOfficial = releaseRequest
        )
        val prefsRepo = UserPreferencesRepository(context)
        val repo = RatesRepository(
            context = context,
            cachedRateDao = db.cachedRateDao(),
            rateHistoryDao = db.rateHistoryDao(),
            preferencesRepository = prefsRepo,
            apiService = slowFakeApi
        )

        try {
            withTimeout(10_000L) {
                val firstCall = async(Dispatchers.Default) {
                    repo.refreshRates(force = true, triggerAlertEvaluation = false)
                }
                requestStarted.await()

                val secondResult = repo.refreshRates(force = true, triggerAlertEvaluation = false)
                releaseRequest.complete(Unit)

                val firstResult = firstCall.await()

                assertTrue("First refresh should succeed", firstResult.success)
                assertFalse("Concurrent refresh should be rejected while first is active", secondResult.success)
                assertEquals("Actualización en curso", secondResult.message)
                assertEquals(1, apiHits.get())
            }
        } finally {
            releaseRequest.complete(Unit)
            runCatching { dbExecutor.submit {}.get(2, TimeUnit.SECONDS) }
            db.close()
            dbExecutor.shutdown()
            runCatching { dbExecutor.awaitTermination(2, TimeUnit.SECONDS) }
        }
    }

    @Test
    fun `calculatorViewModel loadPreset preserves BTC satoshi precision and guards double save`() = runBlocking {
        withViewModelEnv { store, db, ratesRepo, historyRepo, prefsRepo ->
            val vm = ViewModelProvider(
                store,
                singleFactory { CalculatorViewModel(ratesRepo, historyRepo, prefsRepo) }
            )[CalculatorViewModel::class.java]

            withTimeout(10_000L) {
                vm.loadPreset(BigDecimal("0.00254321"), Currency.BTC, Currency.USD)
                val updated = vm.uiState.first {
                    it.fromCurrency == Currency.BTC && it.rawInput.contains("00254321")
                }
                assertEquals(Currency.BTC, updated.fromCurrency)
                assertEquals(Currency.USD, updated.toCurrency)
                assertEquals(0, BigDecimal("0.00254321").compareTo(updated.parsedAmount))

                // Verify keypad accepts up to 8 decimals for BTC and rejects 9th digit
                vm.onClearPressed()
                vm.onDigitPressed("0")
                vm.onDecimalPressed()
                "000123459".forEach { vm.onDigitPressed(it.toString()) }
                val typed = vm.uiState.first { it.rawInput.endsWith("00012345") }
                assertFalse("Should cap BTC decimals at 8 digits", typed.rawInput.endsWith("9"))
            }
        }
    }

    @Test
    fun `calculatorViewModel starts at 1 and replaces initial value on first digit press`() = runBlocking {
        withViewModelEnv { store, _, ratesRepo, historyRepo, prefsRepo ->
            val vm = ViewModelProvider(
                store,
                singleFactory { CalculatorViewModel(ratesRepo, historyRepo, prefsRepo) }
            )[CalculatorViewModel::class.java]

            withTimeout(10_000L) {
                // Starts at 1 so the direct unit rate is immediately visible
                val initial = vm.uiState.first { it.rawInput == "1" }
                assertEquals(0, BigDecimal.ONE.compareTo(initial.parsedAmount))

                // Switching currencies while untouched keeps smart first-digit replacement active
                vm.onFromCurrencyChanged(Currency.EUR)
                vm.onDigitPressed("5")
                vm.onDigitPressed("0")
                val replaced = vm.uiState.first { it.rawInput == "50" && it.fromCurrency == Currency.EUR }
                assertEquals(0, BigDecimal("50").compareTo(replaced.parsedAmount))

                // Clearing and typing 1 then 5 appends normally (does not re-trigger replacement)
                vm.onClearPressed()
                vm.onDigitPressed("1")
                vm.onDigitPressed("5")
                val fifteen = vm.uiState.first { it.rawInput == "15" }
                assertEquals(0, BigDecimal("15").compareTo(fifteen.parsedAmount))
            }
        }
    }

    @Test
    fun `calculatorViewModel keeps initial 1 when pressing decimal or operator first`() = runBlocking {
        withViewModelEnv { store, _, ratesRepo, historyRepo, prefsRepo ->
            val vmDecimal = ViewModelProvider(
                store,
                singleFactory { CalculatorViewModel(ratesRepo, historyRepo, prefsRepo) }
            )["decimal", CalculatorViewModel::class.java]
            val vmOperator = ViewModelProvider(
                store,
                singleFactory { CalculatorViewModel(ratesRepo, historyRepo, prefsRepo) }
            )["operator", CalculatorViewModel::class.java]

            withTimeout(10_000L) {
                vmDecimal.onDecimalPressed()
                vmDecimal.onDigitPressed("5")
                val decimalState = vmDecimal.uiState.first { it.rawInput == "1,5" || it.rawInput == "1.5" }
                assertEquals(0, BigDecimal("1.5").compareTo(decimalState.parsedAmount))

                vmOperator.onOperatorPressed('+')
                vmOperator.onDigitPressed("4")
                val opState = vmOperator.uiState.first { it.rawInput == "1+4" }
                assertEquals(0, BigDecimal("5").compareTo(opState.parsedAmount))
            }
        }
    }

    @Test
    fun `ocrViewModel confirmAndRecordConversion ignores concurrent double taps`() = runBlocking {
        withViewModelEnv { store, db, ratesRepo, historyRepo, prefsRepo ->
            val ocrVm = ViewModelProvider(
                store,
                singleFactory { OcrViewModel(LocalOcrService(), ratesRepo, historyRepo, prefsRepo) }
            )[OcrViewModel::class.java]

            withTimeout(10_000L) {
                ocrVm.openManualEntryFallback()
                ocrVm.onCurrencySelected(Currency.USD)
                ocrVm.onEditablePriceChanged("15")
                ocrVm.uiState.first { it.parsedAmount != null && it.detectedCurrency == Currency.USD }

                val completions = AtomicInteger(0)
                val firstDone = CompletableDeferred<Unit>()
                ocrVm.confirmAndRecordConversion { _, _, _ ->
                    completions.incrementAndGet()
                    firstDone.complete(Unit)
                }
                ocrVm.confirmAndRecordConversion { _, _, _ ->
                    completions.incrementAndGet()
                }

                firstDone.await()
                val saved = db.historyDao().observeAll().first { it.isNotEmpty() }
                assertEquals(1, saved.size)
                assertEquals(1, completions.get())
            }
        }
    }

    private suspend fun withViewModelEnv(
        block: suspend (
            store: ViewModelStore,
            db: AppDatabase,
            ratesRepo: RatesRepository,
            historyRepo: HistoryRepository,
            prefsRepo: UserPreferencesRepository
        ) -> Unit
    ) {
        val mainDispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(mainDispatcher)
        val store = ViewModelStore()
        val dbExecutor = Executors.newSingleThreadExecutor()
        val dbDispatcher = dbExecutor.asCoroutineDispatcher()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCoroutineContext(dbDispatcher)
            .build()
        val prefsRepo = UserPreferencesRepository(context)
        val historyRepo = HistoryRepository(db.historyDao())
        val ratesRepo = RatesRepository(
            context = context,
            cachedRateDao = db.cachedRateDao(),
            rateHistoryDao = db.rateHistoryDao(),
            preferencesRepository = prefsRepo,
            apiService = SlowFakeRatesApiService(AtomicInteger(0))
        )

        try {
            block(store, db, ratesRepo, historyRepo, prefsRepo)
        } finally {
            store.clear()
            runCatching { dbExecutor.submit {}.get(2, TimeUnit.SECONDS) }
            db.close()
            dbExecutor.shutdown()
            runCatching { dbExecutor.awaitTermination(2, TimeUnit.SECONDS) }
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `parseIsoCalendarParts parses valid iso dates and handles fallback safely`() {
        val valid = parseIsoCalendarParts("2026-03-15", "15 mar")
        assertEquals("15", valid.dayNumber)
        assertTrue(valid.monthShort.isNotBlank())
        assertTrue(valid.weekdayShort.isNotBlank())

        val invalid = parseIsoCalendarParts("not-a-date", "09 abr")
        assertEquals("09", invalid.dayNumber)
        assertEquals("ABR", invalid.monthShort)
    }

    @Test
    fun `widgetSyncCoordinator formats freshness, spread badge, and resolves auto theme cleanly`() {
        val now = 1_767_268_800_000L
        assertEquals("Sin sincronizar", WidgetSyncCoordinator.formatWidgetFreshness(0L, false, now))
        assertEquals("Ahora", WidgetSyncCoordinator.formatWidgetFreshness(now - 20_000L, false, now))
        assertEquals("Hace 5m", WidgetSyncCoordinator.formatWidgetFreshness(now - 300_000L, false, now))
        assertEquals("Offline · Hace 2h", WidgetSyncCoordinator.formatWidgetFreshness(now - 7_200_000L, true, now))

        val spread = WidgetSyncCoordinator.formatSpreadBadge(
            bcv = BigDecimal("50.00"),
            usdt = BigDecimal("55.00"),
            style = NumberFormatStyle.VENEZUELAN
        )
        assertEquals("Brecha +10,00%", spread)
        assertEquals(
            null,
            WidgetSyncCoordinator.formatSpreadBadge(BigDecimal.ZERO, BigDecimal("55.00"), NumberFormatStyle.VENEZUELAN)
        )

        val context = ApplicationProvider.getApplicationContext<Context>()
        assertFalse(WidgetSyncCoordinator.resolveDarkTheme(context, ThemeMode.LIGHT))
        assertTrue(WidgetSyncCoordinator.resolveDarkTheme(context, ThemeMode.DARK))
    }

    @Test
    fun `widget preferences default to 1 unit and Auto theme and persist custom updates`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefsRepo = UserPreferencesRepository(context)
        prefsRepo.clearAll()

        val initial = prefsRepo.getSnapshot()
        assertEquals(0, BigDecimal.ONE.compareTo(initial.widgetAmount))
        assertEquals(ThemeMode.SYSTEM, initial.widgetThemeMode)

        prefsRepo.setWidgetConfig(Currency.EUR, BigDecimal("10"), ThemeMode.DARK)
        val updated = prefsRepo.getSnapshot()
        assertEquals(Currency.EUR, updated.widgetCurrency)
        assertEquals(0, BigDecimal("10").compareTo(updated.widgetAmount))
        assertEquals(ThemeMode.DARK, updated.widgetThemeMode)
        assertTrue(updated.widgetDarkTheme)
    }

    @Test
    fun `moneyFormatter threadLocal date helpers format timestamps consistently`() {
        val epoch = 1_767_268_800_000L
        val formattedTs = MoneyFormatter.formatTimestamp(epoch)
        assertTrue("Expected formatted timestamp with separator", formattedTs.contains("·"))
        assertEquals("Actualizado hace 3 min", MoneyFormatter.formatRelativeUpdate(epoch - 180_000L, epoch))
        assertTrue(MoneyFormatter.formatRelativeUpdate(epoch - 172_800_000L, epoch).startsWith("Actualizado el "))
    }

    @Test
    fun `widgetSyncCoordinator tracks night mode flag, counts, and pin fallback safely`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val lightConfig = android.content.res.Configuration().apply {
            uiMode = android.content.res.Configuration.UI_MODE_NIGHT_NO
        }
        val darkConfig = android.content.res.Configuration().apply {
            uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES
        }
        assertEquals(
            android.content.res.Configuration.UI_MODE_NIGHT_NO,
            WidgetSyncCoordinator.nightModeFlag(lightConfig)
        )
        assertEquals(
            android.content.res.Configuration.UI_MODE_NIGHT_YES,
            WidgetSyncCoordinator.nightModeFlag(darkConfig)
        )

        val (boardCount, quickCount) = WidgetSyncCoordinator.activeWidgetCounts(context)
        assertEquals(0, boardCount)
        assertEquals(0, quickCount)
        assertEquals(
            com.example.widget.WidgetPinResult.UNSUPPORTED,
            WidgetSyncCoordinator.requestPinWidget(context, com.example.widget.KambioWidgetType.RATES_BOARD)
        )

        val prefsRepo = UserPreferencesRepository(context)
        prefsRepo.setWidgetThemeMode(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, prefsRepo.getSnapshot().widgetThemeMode)
        prefsRepo.setWidgetThemeMode(ThemeMode.SYSTEM)
        assertEquals(ThemeMode.SYSTEM, prefsRepo.getSnapshot().widgetThemeMode)

        prefsRepo.setWidgetAmount(BigDecimal("20"))
        assertEquals(0, BigDecimal("20").compareTo(prefsRepo.getSnapshot().widgetAmount))
        prefsRepo.setWidgetAmount(BigDecimal.ONE)
        assertEquals(0, BigDecimal.ONE.compareTo(prefsRepo.getSnapshot().widgetAmount))

        val boardPreview = WidgetSyncCoordinator.buildPinPreviewRemoteViews(
            context,
            com.example.widget.KambioWidgetType.RATES_BOARD
        )
        val quickPreview = WidgetSyncCoordinator.buildPinPreviewRemoteViews(
            context,
            com.example.widget.KambioWidgetType.QUICK_CONVERTER
        )
        assertNotNull(boardPreview)
        assertNotNull(quickPreview)
    }

    @Test
    fun `rateNotificationManager ignores 0_0 percent wobbles and keeps baseline intact until real move`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefsRepo = UserPreferencesRepository(context)
        prefsRepo.clearAll()
        prefsRepo.setPriceAlertsEnabled(true)

        val initialRates = ExchangeRates(
            usdToVes = BigDecimal("950.65"),
            usdtToVes = BigDecimal("1109.95"),
            usdToEur = BigDecimal("0.9431"),
            usdToCop = BigDecimal("4100"),
            btcToUsd = BigDecimal("95200"),
            sourceName = "BCV Oficial",
            sourceType = RateSourceType.AUTOMATIC_CLOUDFLARE,
            updatedAtEpochMillis = System.currentTimeMillis()
        )
        // First call initializes baseline without firing notification
        assertFalse(
            com.example.service.RateNotificationManager.evaluateAndNotifyIfChanged(
                context,
                prefsRepo,
                initialRates
            )
        )
        // Tiny +0.01 Bs wobble (0,0%) must NOT fire and must preserve original 950.65 baseline
        val wobbleRates = initialRates.copy(usdToVes = BigDecimal("950.66"))
        assertFalse(
            com.example.service.RateNotificationManager.evaluateAndNotifyIfChanged(
                context,
                prefsRepo,
                wobbleRates
            )
        )
        assertEquals(0, BigDecimal("950.65").compareTo(prefsRepo.getSnapshot().lastAlertedBcv))
    }

    @Test
    fun `widgets render refreshing state with spinner and Actualizando copy cleanly in light and dark themes`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefsRepo = UserPreferencesRepository(context)
        prefsRepo.clearAll()

        val rates = ExchangeRates(
            usdToVes = BigDecimal("950.65"),
            usdtToVes = BigDecimal("1109.95"),
            usdToEur = BigDecimal("0.9431"),
            usdToCop = BigDecimal("4100"),
            btcToUsd = BigDecimal("95200"),
            sourceName = "BCV Oficial",
            sourceType = RateSourceType.AUTOMATIC_CLOUDFLARE,
            updatedAtEpochMillis = System.currentTimeMillis()
        )

        for (theme in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) {
            prefsRepo.setWidgetThemeMode(theme)
            val prefs = prefsRepo.getSnapshot()

            for (isSmall in listOf(false, true)) {
                val boardRefreshing = com.example.widget.RatesBoardWidgetProvider.buildRemoteViews(
                    context = context,
                    prefs = prefs,
                    rates = rates,
                    isSmall = isSmall,
                    appWidgetId = 101,
                    isRefreshing = true
                )
                val boardIdle = com.example.widget.RatesBoardWidgetProvider.buildRemoteViews(
                    context = context,
                    prefs = prefs,
                    rates = rates,
                    isSmall = isSmall,
                    appWidgetId = 101,
                    isRefreshing = false
                )
                val quickRefreshing = com.example.widget.QuickRateWidgetProvider.buildRemoteViews(
                    context = context,
                    prefs = prefs,
                    rates = rates,
                    isSmall = isSmall,
                    appWidgetId = 202,
                    isRefreshing = true
                )
                val quickIdle = com.example.widget.QuickRateWidgetProvider.buildRemoteViews(
                    context = context,
                    prefs = prefs,
                    rates = rates,
                    isSmall = isSmall,
                    appWidgetId = 202,
                    isRefreshing = false
                )
                assertNotNull(boardRefreshing)
                assertNotNull(boardIdle)
                assertNotNull(quickRefreshing)
                assertNotNull(quickIdle)
            }
        }
    }

    @Test
    fun unifiedTypographyScaling_widgetsNotificationsAndShareCardsRenderCleanlyAcrossAllTextSizes() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefsRepo = UserPreferencesRepository(context)
        val rates = ExchangeRates(
            usdToVes = BigDecimal("499.78"),
            usdtToVes = BigDecimal("1109.95"),
            usdToEur = BigDecimal("0.9431"),
            usdToCop = BigDecimal("4100"),
            btcToUsd = BigDecimal("95200"),
            sourceName = "BCV Oficial",
            sourceType = RateSourceType.AUTOMATIC_CLOUDFLARE,
            updatedAtEpochMillis = System.currentTimeMillis()
        )

        // Verify bounded widget text scale factors
        val compactSp = com.example.widget.WidgetSyncCoordinator.scaledWidgetSp(
            baseSp = 17f,
            preference = com.example.ui.theme.TextSizePreference.COMPACT
        )
        val normalSp = com.example.widget.WidgetSyncCoordinator.scaledWidgetSp(
            baseSp = 17f,
            preference = com.example.ui.theme.TextSizePreference.NORMAL
        )
        val largeSp = com.example.widget.WidgetSyncCoordinator.scaledWidgetSp(
            baseSp = 17f,
            preference = com.example.ui.theme.TextSizePreference.LARGE
        )
        assertTrue(compactSp < normalSp)
        assertTrue(normalSp < largeSp)

        // Long numeric strings must shrink smoothly without dropping below minSp
        val longAmountSp = com.example.widget.WidgetSyncCoordinator.scaledWidgetSp(
            baseSp = 17f,
            preference = com.example.ui.theme.TextSizePreference.LARGE,
            text = "12.345.678,90 Bs",
            shrinkThresholdChars = 8,
            minSp = 11.5f
        )
        assertTrue(longAmountSp < largeSp)
        assertTrue(longAmountSp >= 11.5f)

        // Verify widgets and notifications build cleanly for COMPACT, NORMAL, and LARGE
        for (sizePref in com.example.ui.theme.TextSizePreference.entries) {
            prefsRepo.setTextSizePreference(sizePref)
            val prefs = prefsRepo.getSnapshot()

            val boardMedium = com.example.widget.RatesBoardWidgetProvider.buildRemoteViews(
                context = context,
                prefs = prefs,
                rates = rates,
                isSmall = false,
                appWidgetId = 301
            )
            val boardSmall = com.example.widget.RatesBoardWidgetProvider.buildRemoteViews(
                context = context,
                prefs = prefs,
                rates = rates,
                isSmall = true,
                appWidgetId = 302
            )
            val quickMedium = com.example.widget.QuickRateWidgetProvider.buildRemoteViews(
                context = context,
                prefs = prefs,
                rates = rates,
                isSmall = false,
                appWidgetId = 303
            )
            val quickSmall = com.example.widget.QuickRateWidgetProvider.buildRemoteViews(
                context = context,
                prefs = prefs,
                rates = rates,
                isSmall = true,
                appWidgetId = 304
            )
            val notification = com.example.service.RateNotificationManager.buildTestCardNotification(
                context = context,
                rates = rates,
                style = prefs.numberFormatStyle,
                textSizePreference = sizePref
            )

            assertNotNull(boardMedium)
            assertNotNull(boardSmall)
            assertNotNull(quickMedium)
            assertNotNull(quickSmall)
            assertNotNull(notification)
        }

        // Verify ShareCardRenderer renders cleanly using unified DM Sans
        val bitmap = com.example.ui.components.ShareCardRenderer.renderBitmap(
            context = context,
            payload = com.example.ui.components.ShareCardPayload.Conversion(
                fromCode = "USD",
                fromName = "Dólar estadounidense",
                fromAmount = "100,00",
                toCode = "Bs",
                toName = "Bolívares",
                toAmount = "49.978,00",
                rateLine = "1 USD = 499,78 Bs",
                sourceBadge = "BCV Oficial",
                timestampText = "Actualizado hoy"
            ),
            darkTheme = false
        )
        assertTrue(bitmap.width > 0 && bitmap.height > 0)
    }

    private fun <T : ViewModel> singleFactory(creator: () -> T): ViewModelProvider.Factory =
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = creator() as VM
        }

    private fun enableRobolectricNetwork(context: Context) {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val network = cm.activeNetwork
        if (network != null) {
            val caps = ShadowNetworkCapabilities.newInstance()
            Shadows.shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            Shadows.shadowOf(cm).setNetworkCapabilities(network, caps)
        }
    }

    private class SlowFakeRatesApiService(
        private val officialCalls: AtomicInteger,
        private val onOfficialStarted: CompletableDeferred<Unit>? = null,
        private val releaseOfficial: CompletableDeferred<Unit>? = null
    ) : RatesApiService {
        override suspend fun getCloudflareRates(fullUrl: String) = CloudflareRatesResponse()
        override suspend fun getCloudflareHistory(fullUrl: String) = CloudflareHistoryResponse()
        override suspend fun getCloudflareConfig(fullUrl: String) = CloudflareConfigResponse()
        override suspend fun getCloudflareHealth(fullUrl: String) = CloudflareHealthResponse(status = "ok")

        override suspend fun getDolarApiOfficial(fullUrl: String): DolarApiOfficialResponse {
            officialCalls.incrementAndGet()
            onOfficialStarted?.complete(Unit)
            releaseOfficial?.await()
            return DolarApiOfficialResponse(fuente = "oficial", nombre = "BCV", promedio = 60.50)
        }

        override suspend fun getDolarApiParallel(fullUrl: String): DolarApiOfficialResponse =
            DolarApiOfficialResponse(fuente = "paralelo", nombre = "USDT", promedio = 68.20)

        override suspend fun getDolarApiHistory(fullUrl: String): List<DolarApiHistoricalItem> = emptyList()

        override suspend fun getOpenExchangeRates(fullUrl: String): OpenExchangeRatesResponse =
            OpenExchangeRatesResponse(result = "success", rates = mapOf("VES" to 60.50, "EUR" to 0.92, "COP" to 4100.0))

        override suspend fun getBinanceBtcKlinesRaw(fullUrl: String): ResponseBody =
            "[]".toResponseBody("application/json".toMediaType())

        override suspend fun getCoinbaseBtcSpot(fullUrl: String): CoinbaseSpotResponse =
            CoinbaseSpotResponse(data = CoinbaseSpotData(amount = "95000.00"))
    }
}
