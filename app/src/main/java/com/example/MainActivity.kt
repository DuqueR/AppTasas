package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.ui.navigation.CalculadoraVenezuelaRoot

class MainActivity : ComponentActivity() {

    private var pendingShortcutAction by mutableStateOf<String?>(null)
    private var pendingMarketAssetId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        extractIntentActions(intent)

        val container = (application as CalculadoraVenezuelaApp).container

        setContent {
            CalculadoraVenezuelaRoot(
                container = container,
                pendingShortcutAction = pendingShortcutAction,
                onShortcutHandled = { pendingShortcutAction = null },
                pendingMarketAssetId = pendingMarketAssetId,
                onMarketAssetHandled = { pendingMarketAssetId = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractIntentActions(intent)
    }

    private fun extractIntentActions(intent: Intent?) {
        intent?.getStringExtra(EXTRA_SHORTCUT_ACTION)?.let { action ->
            pendingShortcutAction = action
        }
        intent?.getStringExtra(EXTRA_OPEN_MARKET_ASSET)?.let { assetId ->
            pendingMarketAssetId = assetId
        }
    }

    companion object {
        const val EXTRA_SHORTCUT_ACTION = "shortcut_action"
        const val EXTRA_OPEN_MARKET_ASSET = "open_market_asset"
        const val SHORTCUT_SCAN = "scan"
        const val SHORTCUT_CHANGE = "change"
        const val SHORTCUT_USD_BS = "usd_bs"
        const val SHORTCUT_LAST_OP = "last_op"
    }
}
