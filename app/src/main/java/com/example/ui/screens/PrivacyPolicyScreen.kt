package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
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
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    PrivacySectionCard(
                        title = "Sin registro ni cuentas obligatorias",
                        body = "Calculadora Venezuela funciona desde el primer segundo sin exigir correo electrónico, contraseña, teléfono ni perfil personal."
                    )
                }
                item {
                    PrivacySectionCard(
                        title = "OCR 100 % local en tu dispositivo",
                        body = "Al escanear una etiqueta de precio o elegir una foto desde la galería, el reconocimiento de texto ocurre exclusivamente en tu teléfono. Ninguna fotografía o recibo se sube a servidores externos."
                    )
                }
                item {
                    PrivacySectionCard(
                        title = "Datos almacenados solo localmente",
                        body = "Tu historial de operaciones, listas de compra, presupuestos, monedas favoritas y tasa manual se guardan únicamente en el almacenamiento local del dispositivo. Puedes borrarlos por completo en cualquier momento desde Ajustes."
                    )
                }
                item {
                    PrivacySectionCard(
                        title = "Permisos mínimos y transparencia",
                        body = "No solicitamos acceso a contactos, ubicación ni archivos completos. El permiso de cámara se pide únicamente cuando tocas 'Escanear precio', y la selección de imágenes usa el selector seguro del sistema Android."
                    )
                }
                item {
                    PrivacySectionCard(
                        title = "Tasas de cambio referenciales",
                        body = "Las tasas mostradas son referencias informativas y pueden variar según comercios o entidades. La aplicación siempre indica de forma visible si la tasa es automática, manual o la última tasa guardada sin conexión."
                    )
                }
                item {
                    PrivacySectionCard(
                        title = "Cero venta de datos",
                        body = "No vendemos ni compartimos información personal con terceros, redes publicitarias ni corredores de datos."
                    )
                }
            }
        }
    }
}

@Composable
private fun PrivacySectionCard(title: String, body: String) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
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
