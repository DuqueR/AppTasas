package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.KambioRadius
import com.example.ui.theme.KambioSpacing
import com.example.ui.theme.LocalKambioAdaptive

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    val adaptive = LocalKambioAdaptive.current
    val sections = listOf(
        "Sin registro ni cuentas obligatorias" to "Kambio funciona desde el primer segundo sin exigir correo electrónico, contraseña, teléfono ni perfil personal.",
        "OCR 100 % local en tu dispositivo" to "Al escanear una etiqueta de precio o elegir una foto desde la galería, el reconocimiento de texto ocurre exclusivamente en tu teléfono. Ninguna fotografía o recibo se sube a servidores externos.",
        "Datos almacenados solo localmente" to "Tu historial de operaciones, listas de compra, presupuestos, monedas favoritas y tasa manual se guardan únicamente en el almacenamiento local del dispositivo. Puedes borrarlos por completo en cualquier momento desde Ajustes.",
        "Permisos mínimos y transparencia" to "No solicitamos acceso a contactos, ubicación ni archivos completos. El permiso de cámara se pide únicamente cuando tocas 'Escanear precio', y la selección de imágenes usa el selector seguro del sistema Android.",
        "Tasas de cambio referenciales" to "Las tasas mostradas son referencias informativas y pueden variar según comercios o entidades. La aplicación siempre indica de forma visible si la tasa es automática, manual o la última tasa guardada sin conexión.",
        "Cero venta de datos" to "No vendemos ni compartimos información personal con terceros, redes publicitarias ni corredores de datos."
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Política de privacidad", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("privacy_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = adaptive.maxSingleColumnWidth),
                contentPadding = PaddingValues(
                    start = adaptive.horizontalPadding,
                    end = adaptive.horizontalPadding,
                    top = KambioSpacing.ScreenTop,
                    bottom = KambioSpacing.BottomStandard
                ),
                verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
            ) {
                if (adaptive.feedColumns >= 2) {
                    items(sections.chunked(2)) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(adaptive.paneGap),
                            verticalAlignment = Alignment.Top
                        ) {
                            pair.forEach { (title, body) ->
                                Box(modifier = Modifier.weight(1f)) {
                                    PrivacySectionCard(title = title, body = body)
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                } else {
                    items(sections) { (title, body) ->
                        PrivacySectionCard(title = title, body = body)
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacySectionCard(title: String, body: String) {
    Surface(
        shape = KambioRadius.SubCardShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(KambioSpacing.CardPadding),
            verticalArrangement = Arrangement.spacedBy(KambioSpacing.Small)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
