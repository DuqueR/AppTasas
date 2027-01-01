package com.example.service

import android.content.Context
import android.util.Log
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.model.MarketRateAsset
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Manages Firebase Cloud Messaging (FCM) topic subscriptions and registration token sync
 * for real-time push notifications on BCV, USDT, Euro, and Bitcoin rate variations.
 *
 * Gracefully checks whether `app/google-services.json` has been configured in Firebase Console
 * so local WorkManager notifications always work cleanly without crashing if FCM is not yet provisioned.
 */
object PushNotificationManager {

    private const val TAG = "PushNotificationManager"

    const val TOPIC_BCV = "tasas_bcv"
    const val TOPIC_USDT = "tasas_usdt"
    const val TOPIC_EUR = "tasas_eur"
    const val TOPIC_BTC = "tasas_btc"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun topicFor(asset: MarketRateAsset): String = when (asset) {
        MarketRateAsset.BCV -> TOPIC_BCV
        MarketRateAsset.USDT -> TOPIC_USDT
        MarketRateAsset.EUR -> TOPIC_EUR
        MarketRateAsset.BTC -> TOPIC_BTC
    }

    /**
     * Returns true only when Firebase is initialized with a valid `google-services.json`.
     */
    fun isFcmConfigured(context: Context): Boolean {
        return runCatching {
            val apps = FirebaseApp.getApps(context)
            if (apps.isNotEmpty()) {
                true
            } else {
                FirebaseApp.initializeApp(context) != null
            }
        }.getOrDefault(false)
    }

    /**
     * Subscribes or unsubscribes FCM currency topics and refreshes the device FCM token.
     */
    fun syncSubscriptions(
        context: Context,
        prefs: UserPreferences,
        preferencesRepository: UserPreferencesRepository
    ): Boolean {
        if (!isFcmConfigured(context)) {
            Log.i(TAG, "FCM no configurado todavía (falta google-services.json). Usando alertas locales.")
            return false
        }

        return runCatching {
            val messaging = FirebaseMessaging.getInstance()
            val pushActive = prefs.priceAlertsEnabled && prefs.pushAlertsEnabled
            val enabledAssets = prefs.enabledAlertAssets

            MarketRateAsset.entries.forEach { asset ->
                val topic = topicFor(asset)
                val shouldSubscribe = pushActive && (asset in enabledAssets)
                if (shouldSubscribe) {
                    messaging.subscribeToTopic(topic)
                } else {
                    messaging.unsubscribeFromTopic(topic)
                }
            }

            @Suppress("DEPRECATION")
            val tokenTask = messaging.token
            tokenTask.addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val token = task.result?.trim().orEmpty()
                    if (token.isNotEmpty()) {
                        scope.launch {
                            preferencesRepository.saveFcmDeviceToken(token)
                        }
                    }
                }
            }
            true
        }.getOrElse { error ->
            Log.w(TAG, "Error sincronizando temas FCM: ${error.message}")
            false
        }
    }

    fun unsubscribeAll(context: Context) {
        if (!isFcmConfigured(context)) return
        runCatching {
            val messaging = FirebaseMessaging.getInstance()
            MarketRateAsset.entries.forEach { asset ->
                messaging.unsubscribeFromTopic(topicFor(asset))
            }
        }
    }
}
