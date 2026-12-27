package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.CalculadoraVenezuelaApp
import com.example.domain.MoneyFormatter
import com.example.domain.ParseAmountResult
import com.example.domain.model.Currency
import com.example.domain.model.NumberFormatStyle
import com.example.ui.theme.CalculadoraVenezuelaTheme
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.TurquoisePrimary
import kotlinx.coroutines.launch
import java.math.BigDecimal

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

        val container = (application as CalculadoraVenezuelaApp).container

        setContent {
            CalculadoraVenezuelaTheme {
                var selectedCurrency by remember { mutableStateOf(Currency.USD) }
                var amountInput by remember { mutableStateOf("25") }
                var darkTheme by remember { mutableStateOf(false) }
                val scope = rememberCoroutineScope()

                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = { Text("Configurar widget", fontWeight = FontWeight.Bold) }
                        )
                    }
                ) { padding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text("Moneda principal del widget", style = MaterialTheme.typography.titleMedium)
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

                        Text("Monto predeterminado", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = amountInput,
                            onValueChange = { amountInput = it },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            placeholder = { Text("25") },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text("Estilo visual del widget", style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = !darkTheme,
                                onClick = { darkTheme = false },
                                label = { Text("Crema claro") },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            )
                            FilterChip(
                                selected = darkTheme,
                                onClick = { darkTheme = true },
                                label = { Text("Azul marino") },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            )
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        Button(
                            onClick = {
                                val parsed = (MoneyFormatter.parseAmount(amountInput, NumberFormatStyle.VENEZUELAN) as? ParseAmountResult.Valid)
                                    ?.value?.takeIf { it > BigDecimal.ZERO } ?: BigDecimal("25")
                                scope.launch {
                                    container.preferencesRepository.setWidgetConfig(
                                        currency = selectedCurrency,
                                        amount = parsed,
                                        darkTheme = darkTheme
                                    )
                                    val manager = AppWidgetManager.getInstance(this@WidgetConfigActivity)
                                    QuickRateWidgetProvider.updateSingleWidget(
                                        this@WidgetConfigActivity,
                                        manager,
                                        appWidgetId
                                    )
                                    val resultIntent = Intent().putExtra(
                                        AppWidgetManager.EXTRA_APPWIDGET_ID,
                                        appWidgetId
                                    )
                                    setResult(RESULT_OK, resultIntent)
                                    finish()
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TurquoisePrimary,
                                contentColor = DeepNavy
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                        ) {
                            Text("Guardar widget", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
