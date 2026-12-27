package com.example.service

import com.example.CalculadoraVenezuelaApp
import com.example.domain.RateAlertBaseline
import com.example.domain.RateChangeDetector
import com.example.domain.model.MarketRateAsset
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Receives real-time Firebase Cloud Messaging (FCM) push notifications whenever
 * BCV, USDT, Euro, or Bitcoin rates change on the backend / Firebase Console.
 *
 * Supported data payload formats:
 * - Single currency: { "asset": "BCV"|"USDT"|"EUR", "rate": "58.90", "previous": "58.40", "delta_percent": "0.86" }
 * - Multi-currency snapshot: { "bcv": "58.90", "usdt": "64.80", "eur": "63.20" }
 * - Standard notification message: title + body (+ optional data["asset"] for deep-linking)
 */
class RateFcmService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val app = applicationContext as? CalculadoraVenezuelaApp ?: return
        val container = app.container
        serviceScope.launch {
            container.preferencesRepository.saveFcmDeviceToken(token)
            val prefs = container.preferencesRepository.getSnapshot()
            PushNotificationManager.syncSubscriptions(
                context = applicationContext,
                prefs = prefs,
                preferencesRepository = container.preferencesRepository
            )
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val app = applicationContext as? CalculadoraVenezuelaApp ?: return
        val container = app.container

        serviceScope.launch {
            val prefs = container.preferencesRepository.getSnapshot()
            if (!prefs.priceAlertsEnabled || !prefs.pushAlertsEnabled) return@launch
            if (!RateNotificationManager.hasNotificationPermission(applicationContext)) return@launch

            val baseline = RateAlertBaseline(
                bcv = prefs.lastAlertedBcv,
                usdt = prefs.lastAlertedUsdt,
                eur = prefs.lastAlertedEur,
                btc = prefs.lastAlertedBtc
            )

            val parsedChanges = RateChangeDetector.parsePushPayload(
                data = message.data,
                baseline = baseline,
                enabledAssets = prefs.enabledAlertAssets
            )

            if (parsedChanges.isNotEmpty()) {
                RateNotificationManager.postPriceChangeNotification(
                    context = applicationContext,
                    changes = parsedChanges,
                    style = prefs.numberFormatStyle,
                    isPush = true
                )

                // Sync baseline immediately with received push prices so local WorkManager won't duplicate the alert
                val updatedBcv = parsedChanges.firstOrNull { it.asset == MarketRateAsset.BCV }?.currentValue ?: prefs.lastAlertedBcv
                val updatedUsdt = parsedChanges.firstOrNull { it.asset == MarketRateAsset.USDT }?.currentValue ?: prefs.lastAlertedUsdt
                val updatedEur = parsedChanges.firstOrNull { it.asset == MarketRateAsset.EUR }?.currentValue ?: prefs.lastAlertedEur
                val updatedBtc = parsedChanges.firstOrNull { it.asset == MarketRateAsset.BTC }?.currentValue ?: prefs.lastAlertedBtc
                container.preferencesRepository.saveAlertBaseline(
                    bcv = updatedBcv,
                    usdt = updatedUsdt,
                    eur = updatedEur,
                    btc = updatedBtc
                )

                val summary = RateNotificationManager.buildSummaryLine(parsedChanges.first(), prefs.numberFormatStyle)
                container.preferencesRepository.recordLastAlert("Push · $summary")

                // Quietly refresh cached local rates so the app opens with the new values immediately
                runCatching { container.ratesRepository.refreshRates(force = true) }
                return@launch
            }

            // Fallback: standard notification title/body sent from Firebase Console
            val title = message.notification?.title ?: message.data["title"]
            val body = message.notification?.body ?: message.data["body"]
            if (!title.isNullOrBlank() || !body.isNullOrBlank()) {
                val targetAsset = RateChangeDetector.parseAsset(message.data["asset"] ?: message.data["currency"])
                val resolvedTitle = title ?: "Actualización de tasas"
                val resolvedBody = body ?: "Se registró una variación en las tasas de cambio."
                RateNotificationManager.postGenericPushNotification(
                    context = applicationContext,
                    title = resolvedTitle,
                    body = resolvedBody,
                    targetAsset = targetAsset
                )
                container.preferencesRepository.recordLastAlert("Push · $resolvedTitle")
            }
        }
    }
}
