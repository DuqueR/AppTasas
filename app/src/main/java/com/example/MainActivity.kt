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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingShortcutAction = intent?.getStringExtra(EXTRA_SHORTCUT_ACTION)

        val container = (application as CalculadoraVenezuelaApp).container

        setContent {
            CalculadoraVenezuelaRoot(
                container = container,
                pendingShortcutAction = pendingShortcutAction,
                onShortcutHandled = { pendingShortcutAction = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(EXTRA_SHORTCUT_ACTION)?.let { action ->
            pendingShortcutAction = action
        }
    }

    companion object {
        const val EXTRA_SHORTCUT_ACTION = "shortcut_action"
        const val SHORTCUT_SCAN = "scan"
        const val SHORTCUT_CHANGE = "change"
        const val SHORTCUT_USD_BS = "usd_bs"
        const val SHORTCUT_LAST_OP = "last_op"
    }
}
