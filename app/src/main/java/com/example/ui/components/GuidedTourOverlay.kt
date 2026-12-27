package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ObsidianDarkBg
import com.example.ui.theme.PureWhite
import com.example.ui.theme.TurquoiseBright
import com.example.ui.theme.TurquoisePrimary

private enum class SpotlightZone(val verticalFraction: Float, val horizontalFraction: Float) {
    HEADER_ACTIONS(0.08f, 0.80f),
    TOP_CAROUSEL(0.18f, 0.50f),
    CONVERTER_CARD(0.37f, 0.50f),
    QUICK_TOOLS(0.56f, 0.50f),
    BOTTOM_NAV(0.92f, 0.50f)
}

private data class GuidedTourStep(
    val badge: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val zone: SpotlightZone,
    val cardAlignment: Alignment
)

private val guidedTourSteps = listOf(
    GuidedTourStep(
        badge = "Paso 1 de 5 · Cotizaciones",
        title = "Carrusel de tasas al instante",
        description = "Las dos tarjetas superiores muestran BCV, USDT, EUR y BTC con sus mini gráficos. Deslízalas manualmente o toca cualquiera para abrir su curva completa.",
        icon = Icons.Default.TrendingUp,
        zone = SpotlightZone.TOP_CAROUSEL,
        cardAlignment = Alignment.Center
    ),
    GuidedTourStep(
        badge = "Paso 2 de 5 · Conversión",
        title = "Switch gota BCV / USDT e intercambio",
        description = "Desliza el switch entre BCV y USDT, toca el botón circular central para invertir monedas o toca cada divisa para cambiar entre Bs, USD, USDT, EUR y BTC.",
        icon = Icons.Default.SwapVert,
        zone = SpotlightZone.CONVERTER_CARD,
        cardAlignment = Alignment.BottomCenter
    ),
    GuidedTourStep(
        badge = "Paso 3 de 5 · Guardar y compartir",
        title = "Comparte tarjetas en imagen PNG",
        description = "Toca el monto convertido para copiarlo al instante, o usa los botones de la barra superior para guardar en Historial y compartir una imagen lista para WhatsApp.",
        icon = Icons.Default.Share,
        zone = SpotlightZone.HEADER_ACTIONS,
        cardAlignment = Alignment.Center
    ),
    GuidedTourStep(
        badge = "Paso 4 de 5 · Herramientas",
        title = "Escanear, Vuelto y Lista de compras",
        description = "Usa la cámara para escanear etiquetas de precios sin internet, calcula vueltos mixtos en dólares y bolívares, y controla tu presupuesto de mercado.",
        icon = Icons.Default.QrCodeScanner,
        zone = SpotlightZone.QUICK_TOOLS,
        cardAlignment = Alignment.TopCenter
    ),
    GuidedTourStep(
        badge = "Paso 5 de 5 · Gráficos e Historial",
        title = "Alertas de precio e Historial por fechas",
        description = "Navega en la barra flotante inferior hacia Tasas para activar alertas de variación con gráfico interactivo, o entra a Historial para filtrar por día o rango de fechas.",
        icon = Icons.AutoMirrored.Filled.ShowChart,
        zone = SpotlightZone.BOTTOM_NAV,
        cardAlignment = Alignment.Center
    )
)

@Composable
fun GuidedTourOverlay(
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    var stepIndex by remember { mutableIntStateOf(0) }
    val currentStep = guidedTourSteps[stepIndex]
    val accent = TurquoiseBright

    val pulseTransition = rememberInfiniteTransition(label = "tour_beacon_pulse")
    val pulseProgress by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "tour_pulse_ring"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {} // Consume backdrop taps so user interacts with tour controls
            )
            .drawBehind {
                val center = Offset(
                    x = size.width * currentStep.zone.horizontalFraction,
                    y = size.height * currentStep.zone.verticalFraction
                )
                // Soft spotlight scrim that leaves a gentle illuminated window over the focused area
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.24f),
                            Color.Black.copy(alpha = 0.68f),
                            Color.Black.copy(alpha = 0.80f)
                        ),
                        center = center,
                        radius = size.minDimension * 0.78f
                    )
                )
                // Pulsing turquoise focus beacon ring on the highlighted UI region
                val baseRadius = 26.dp.toPx()
                val ringRadius = baseRadius + 34.dp.toPx() * pulseProgress
                drawCircle(
                    color = accent.copy(alpha = (1f - pulseProgress) * 0.55f),
                    radius = ringRadius,
                    center = center
                )
                drawCircle(
                    color = accent.copy(alpha = 0.28f),
                    radius = baseRadius * 0.8f,
                    center = center
                )
                drawCircle(
                    color = accent,
                    radius = 7.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = PureWhite,
                    radius = 3.dp.toPx(),
                    center = center
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 22.dp)
            .testTag("guided_tour_overlay")
    ) {
        val cardAlignment = currentStep.cardAlignment

        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = 1.2.dp,
                color = accent.copy(alpha = if (isDark) 0.42f else 0.35f)
            ),
            modifier = Modifier
                .align(cardAlignment)
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .padding(
                    top = if (cardAlignment == Alignment.TopCenter) 36.dp else 0.dp,
                    bottom = if (cardAlignment == Alignment.BottomCenter) 78.dp else 0.dp
                )
                .shadow(
                    elevation = 20.dp,
                    shape = RoundedCornerShape(28.dp),
                    ambientColor = accent.copy(alpha = 0.28f),
                    spotColor = accent.copy(alpha = 0.28f)
                )
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Top bar: Step badge + Skip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = currentStep.badge,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    TextButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onFinish()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("guided_tour_skip_button")
                    ) {
                        Text(
                            text = "Saltar",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Animated step content
                AnimatedContent(
                    targetState = stepIndex,
                    transitionSpec = {
                        if (targetState > initialState) {
                            (slideInHorizontally(tween(240)) { it / 3 } + fadeIn(tween(220))) togetherWith
                                (slideOutHorizontally(tween(200)) { -it / 3 } + fadeOut(tween(180)))
                        } else {
                            (slideInHorizontally(tween(240)) { -it / 3 } + fadeIn(tween(220))) togetherWith
                                (slideOutHorizontally(tween(200)) { it / 3 } + fadeOut(tween(180)))
                        }
                    },
                    label = "guided_tour_step_content"
                ) { idx ->
                    val step = guidedTourSteps[idx]
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.16f))
                            ) {
                                Icon(
                                    imageVector = step.icon,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Text(
                                text = step.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Text(
                            text = step.description,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Elastic capsule progress dots
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    guidedTourSteps.indices.forEach { dotIdx ->
                        val active = dotIdx == stepIndex
                        val dotW by animateDpAsState(
                            targetValue = if (active) 24.dp else 7.dp,
                            animationSpec = spring(dampingRatio = 0.62f, stiffness = 480f),
                            label = "tour_dot_w"
                        )
                        val dotC by animateColorAsState(
                            targetValue = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f),
                            label = "tour_dot_c"
                        )
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .height(6.dp)
                                .width(dotW)
                                .clip(CircleShape)
                                .background(dotC)
                        )
                    }
                }

                // Controls: Previous + Next / Finish
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (stepIndex > 0) {
                        OutlinedButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                stepIndex--
                            },
                            shape = CircleShape,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("guided_tour_prev_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Anterior",
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Anterior", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    val isLast = stepIndex == guidedTourSteps.lastIndex
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (isLast) onFinish() else stepIndex++
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = if (isDark) ObsidianDarkBg else PureWhite
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag(if (isLast) "guided_tour_finish_button" else "guided_tour_next_button")
                    ) {
                        Text(
                            text = if (isLast) "¡Empezar!" else "Siguiente",
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = if (isLast) Icons.Default.Check else Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
