package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapVert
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.ApricotBright
import com.example.ui.theme.DialogBorderDark
import com.example.ui.theme.DialogBorderLight
import com.example.ui.theme.DialogSurfaceDark
import com.example.ui.theme.DialogSurfaceLight
import com.example.ui.theme.KambioRadius
import com.example.ui.theme.KambioSpacing
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.PureWhite
import kotlin.math.abs
import kotlin.math.roundToInt

enum class TourTargetId {
    TOP_CAROUSEL,
    CONVERTER_CARD,
    HEADER_ACTIONS,
    QUICK_TOOLS,
    BOTTOM_NAV
}

class TourTargetRegistry {
    private val boundsMap = mutableStateMapOf<TourTargetId, Rect>()

    fun register(id: TourTargetId, rect: Rect) {
        if (rect.width <= 1f || rect.height <= 1f) return
        val existing = boundsMap[id]
        if (existing != null &&
            abs(existing.left - rect.left) < 0.5f &&
            abs(existing.top - rect.top) < 0.5f &&
            abs(existing.right - rect.right) < 0.5f &&
            abs(existing.bottom - rect.bottom) < 0.5f
        ) {
            return
        }
        boundsMap[id] = rect
    }

    fun get(id: TourTargetId): Rect? = boundsMap[id]
}

val LocalTourTargetRegistry = staticCompositionLocalOf<TourTargetRegistry?> { null }

/**
 * Registers the real screen-root pixel bounds of a composable so the onboarding spotlight
 * always highlights the exact target regardless of screen size, notch, or font scale.
 */
fun Modifier.tourTarget(id: TourTargetId): Modifier = composed {
    val registry = LocalTourTargetRegistry.current
    if (registry == null) {
        this
    } else {
        this.onGloballyPositioned { coords ->
            if (coords.isAttached) {
                registry.register(id, coords.boundsInRoot())
            }
        }
    }
}

private data class GuidedTourStep(
    val badge: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val targetId: TourTargetId,
    val cutoutCornerRadiusDp: Float,
    val fallbackVerticalFraction: Float,
    val fallbackHorizontalFraction: Float
)

private val guidedTourSteps = listOf(
    GuidedTourStep(
        badge = "Paso 1 de 5 · Cotizaciones",
        title = "Carrusel de tasas al instante",
        description = "Las tarjetas superiores muestran BCV, USDT, Euro y Bitcoin con sus tendencias. Deslízalas manualmente o toca cualquiera para abrir su gráfico completo.",
        icon = Icons.AutoMirrored.Filled.TrendingUp,
        targetId = TourTargetId.TOP_CAROUSEL,
        cutoutCornerRadiusDp = 22f,
        fallbackVerticalFraction = 0.16f,
        fallbackHorizontalFraction = 0.50f
    ),
    GuidedTourStep(
        badge = "Paso 2 de 5 · Conversión",
        title = "Switch BCV / USDT e intercambio",
        description = "Cambia entre BCV y USDT con el switch naranja, toca el botón circular central para invertir divisas o toca el resultado para copiarlo al instante.",
        icon = Icons.Default.SwapVert,
        targetId = TourTargetId.CONVERTER_CARD,
        cutoutCornerRadiusDp = 28f,
        fallbackVerticalFraction = 0.36f,
        fallbackHorizontalFraction = 0.50f
    ),
    GuidedTourStep(
        badge = "Paso 3 de 5 · Guardar y compartir",
        title = "Guarda y comparte tarjetas PNG",
        description = "Usa estos botones superiores para guardar tu operación en el Historial, compartir una tarjeta visual lista para WhatsApp o refrescar las tasas.",
        icon = Icons.Default.Share,
        targetId = TourTargetId.HEADER_ACTIONS,
        cutoutCornerRadiusDp = 18f,
        fallbackVerticalFraction = 0.07f,
        fallbackHorizontalFraction = 0.80f
    ),
    GuidedTourStep(
        badge = "Paso 4 de 5 · Herramientas",
        title = "Centro de utilidades diarias",
        description = "Abre la pestaña Herramientas en la barra de navegación para usar Pagos Mixtos (USD + Bs), Divisor de Cuentas, Alertas, Vuelto, Escáner OCR y Lista de compras.",
        icon = Icons.Default.Apps,
        targetId = TourTargetId.QUICK_TOOLS,
        cutoutCornerRadiusDp = 28f,
        fallbackVerticalFraction = 0.93f,
        fallbackHorizontalFraction = 0.50f
    ),
    GuidedTourStep(
        badge = "Paso 5 de 5 · Navegación",
        title = "Inicio, Tasas, Historial y Ajustes",
        description = "Navega entre tus 5 secciones principales: cotizaciones en vivo en Tasas, utilidades en Herramientas, registro por fechas en Historial y formato o alertas en Ajustes.",
        icon = Icons.AutoMirrored.Filled.ShowChart,
        targetId = TourTargetId.BOTTOM_NAV,
        cutoutCornerRadiusDp = 32f,
        fallbackVerticalFraction = 0.93f,
        fallbackHorizontalFraction = 0.50f
    )
)

@Composable
fun GuidedTourOverlay(
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val registry = LocalTourTargetRegistry.current

    var stepIndex by remember { mutableIntStateOf(0) }
    val currentStep = guidedTourSteps[stepIndex]
    val accent = ApricotAccent
    val cardSurface = if (isDark) DialogSurfaceDark else DialogSurfaceLight
    val cardBorder = if (isDark) DialogBorderDark else DialogBorderLight

    BackHandler(enabled = true) {
        if (stepIndex > 0) {
            stepIndex--
        } else {
            onFinish()
        }
    }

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

    var overlayOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var cardMeasuredHeightPx by remember { mutableIntStateOf(0) }

    val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()
    val navBarBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    overlayOriginInRoot = coords.positionInRoot()
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {} // Consume backdrop taps so user interacts with tour controls
            )
            .testTag("guided_tour_overlay")
    ) {
        val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val padPx = with(density) { KambioSpacing.Small.toPx() }
        val cardSideMarginPx = with(density) { KambioSpacing.ScreenHorizontal.toPx() }
        val gapToTargetPx = with(density) { KambioSpacing.SectionGap.toPx() }
        val safeTopPx = statusBarTopPx + with(density) { KambioSpacing.Medium.toPx() }
        val safeBottomPx = containerH - navBarBottomPx - with(density) { KambioSpacing.Standard.toPx() }

        // Resolve real measured target bounds in overlay-local coordinates, with safe fallback
        val measuredInRoot = registry?.get(currentStep.targetId)
        val rawTargetRect = if (measuredInRoot != null && measuredInRoot.width > 4f && measuredInRoot.height > 4f) {
            Rect(
                left = (measuredInRoot.left - overlayOriginInRoot.x - padPx).coerceIn(4f, containerW - 4f),
                top = (measuredInRoot.top - overlayOriginInRoot.y - padPx).coerceIn(4f, containerH - 4f),
                right = (measuredInRoot.right - overlayOriginInRoot.x + padPx).coerceIn(4f, containerW - 4f),
                bottom = (measuredInRoot.bottom - overlayOriginInRoot.y + padPx).coerceIn(4f, containerH - 4f)
            )
        } else {
            val cx = containerW * currentStep.fallbackHorizontalFraction
            val cy = containerH * currentStep.fallbackVerticalFraction
            val halfW = containerW * 0.38f
            val halfH = with(density) { 32.dp.toPx() }
            Rect(
                left = (cx - halfW).coerceAtLeast(16f),
                top = (cy - halfH).coerceAtLeast(safeTopPx),
                right = (cx + halfW).coerceAtMost(containerW - 16f),
                bottom = (cy + halfH).coerceAtMost(safeBottomPx)
            )
        }

        // Smoothly glide spotlight cutout between elements
        val animLeft by animateFloatAsState(
            targetValue = rawTargetRect.left,
            animationSpec = spring(dampingRatio = 0.80f, stiffness = 360f),
            label = "tour_rect_left"
        )
        val animTop by animateFloatAsState(
            targetValue = rawTargetRect.top,
            animationSpec = spring(dampingRatio = 0.80f, stiffness = 360f),
            label = "tour_rect_top"
        )
        val animRight by animateFloatAsState(
            targetValue = rawTargetRect.right,
            animationSpec = spring(dampingRatio = 0.80f, stiffness = 360f),
            label = "tour_rect_right"
        )
        val animBottom by animateFloatAsState(
            targetValue = rawTargetRect.bottom,
            animationSpec = spring(dampingRatio = 0.80f, stiffness = 360f),
            label = "tour_rect_bottom"
        )

        val cutoutRect = Rect(
            left = animLeft,
            top = animTop,
            right = animRight.coerceAtLeast(animLeft + 8f),
            bottom = animBottom.coerceAtLeast(animTop + 8f)
        )

        // Smart placement: ALWAYS place the tooltip card strictly below or above the highlighted element
        val estimatedCardH = if (cardMeasuredHeightPx > 0) {
            cardMeasuredHeightPx.toFloat()
        } else {
            with(density) { 248.dp.toPx() }
        }
        val spaceBelow = safeBottomPx - rawTargetRect.bottom
        val spaceAbove = rawTargetRect.top - safeTopPx
        val placeBelow = spaceBelow >= estimatedCardH + gapToTargetPx || spaceBelow >= spaceAbove

        val rawCardTopPx = if (placeBelow) {
            rawTargetRect.bottom + gapToTargetPx
        } else {
            rawTargetRect.top - gapToTargetPx - estimatedCardH
        }
        val clampedCardTopPx = rawCardTopPx.coerceIn(
            minimumValue = safeTopPx,
            maximumValue = (safeBottomPx - estimatedCardH).coerceAtLeast(safeTopPx)
        )
        val animCardTopPx by animateFloatAsState(
            targetValue = clampedCardTopPx,
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f),
            label = "tour_card_top"
        )

        // Full-screen true spotlight scrim with BlendMode.Clear cutout + pulsing Apricot rim + directional arrow
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        ) {
            val cornerPx = currentStep.cutoutCornerRadiusDp.dp.toPx()

            // 1. High-contrast dark veil over everything except the target
            drawRect(color = Color(0xC6071016))

            // 2. Punch a crisp crystal-clear window directly over the real target widget
            drawRoundRect(
                color = Color.Transparent,
                topLeft = Offset(cutoutRect.left, cutoutRect.top),
                size = Size(cutoutRect.width, cutoutRect.height),
                cornerRadius = CornerRadius(cornerPx, cornerPx),
                blendMode = BlendMode.Clear
            )

            // 3. Expanding pulsing Apricot halo around the highlighted target
            val haloExpand = 10.dp.toPx() * pulseProgress
            drawRoundRect(
                color = accent.copy(alpha = (1f - pulseProgress) * 0.58f),
                topLeft = Offset(cutoutRect.left - haloExpand, cutoutRect.top - haloExpand),
                size = Size(cutoutRect.width + haloExpand * 2f, cutoutRect.height + haloExpand * 2f),
                cornerRadius = CornerRadius(cornerPx + haloExpand * 0.6f, cornerPx + haloExpand * 0.6f),
                style = Stroke(width = 3.dp.toPx())
            )

            // 4. Crisp solid Warm Apricot border framing the highlighted component
            drawRoundRect(
                color = ApricotBright,
                topLeft = Offset(cutoutRect.left, cutoutRect.top),
                size = Size(cutoutRect.width, cutoutRect.height),
                cornerRadius = CornerRadius(cornerPx, cornerPx),
                style = Stroke(width = 2.4.dp.toPx())
            )

            // 5. Directional pointer triangle connecting the tooltip card to the highlighted target
            val maxCardW = minOf(size.width - cardSideMarginPx * 2f, 440.dp.toPx())
            val cardLeft = (size.width - maxCardW) / 2f
            val cardRight = cardLeft + maxCardW
            val arrowHalfW = 10.dp.toPx()
            val arrowH = 10.dp.toPx()
            val pointerX = cutoutRect.center.x.coerceIn(cardLeft + 34.dp.toPx(), cardRight - 34.dp.toPx())

            val cardBottomY = animCardTopPx + estimatedCardH
            val arrowPath = Path()
            if (placeBelow && animCardTopPx >= cutoutRect.bottom - 2f) {
                // Arrow on top edge of tooltip pointing UP toward target
                arrowPath.moveTo(pointerX, animCardTopPx - arrowH)
                arrowPath.lineTo(pointerX - arrowHalfW, animCardTopPx + 1f)
                arrowPath.lineTo(pointerX + arrowHalfW, animCardTopPx + 1f)
                arrowPath.close()
                drawPath(path = arrowPath, color = cardSurface)
                drawLine(
                    color = accent.copy(alpha = 0.85f),
                    start = Offset(pointerX, animCardTopPx - arrowH),
                    end = Offset(pointerX - arrowHalfW, animCardTopPx),
                    strokeWidth = 1.6.dp.toPx()
                )
                drawLine(
                    color = accent.copy(alpha = 0.85f),
                    start = Offset(pointerX, animCardTopPx - arrowH),
                    end = Offset(pointerX + arrowHalfW, animCardTopPx),
                    strokeWidth = 1.6.dp.toPx()
                )
            } else if (!placeBelow && cardBottomY <= cutoutRect.top + 2f) {
                // Arrow on bottom edge of tooltip pointing DOWN toward target
                arrowPath.moveTo(pointerX, cardBottomY + arrowH)
                arrowPath.lineTo(pointerX - arrowHalfW, cardBottomY - 1f)
                arrowPath.lineTo(pointerX + arrowHalfW, cardBottomY - 1f)
                arrowPath.close()
                drawPath(path = arrowPath, color = cardSurface)
                drawLine(
                    color = accent.copy(alpha = 0.85f),
                    start = Offset(pointerX, cardBottomY + arrowH),
                    end = Offset(pointerX - arrowHalfW, cardBottomY),
                    strokeWidth = 1.6.dp.toPx()
                )
                drawLine(
                    color = accent.copy(alpha = 0.85f),
                    start = Offset(pointerX, cardBottomY + arrowH),
                    end = Offset(pointerX + arrowHalfW, cardBottomY),
                    strokeWidth = 1.6.dp.toPx()
                )
            }
        }

        // Elevated high-contrast Tooltip Card positioned cleanly above/below the real target
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(x = 0, y = animCardTopPx.roundToInt()) }
                .padding(horizontal = KambioSpacing.ScreenHorizontal),
            contentAlignment = Alignment.TopCenter
        ) {
            Surface(
                shape = KambioRadius.CardShape,
                color = cardSurface,
                border = BorderStroke(
                    width = 1.4.dp,
                    color = accent.copy(alpha = if (isDark) 0.65f else 0.55f)
                ),
                shadowElevation = 22.dp,
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth()
                    .onSizeChanged { sz ->
                        if (sz.height > 0) cardMeasuredHeightPx = sz.height
                    }
                    .shadow(
                        elevation = 20.dp,
                        shape = KambioRadius.CardShape,
                        ambientColor = Color.Black.copy(alpha = 0.40f),
                        spotColor = Color.Black.copy(alpha = 0.40f)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(KambioSpacing.HeroCardPadding),
                    verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
                ) {
                    // Top bar: Step badge + Skip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = accent.copy(alpha = if (isDark) 0.22f else 0.14f)
                        ) {
                            Text(
                                text = currentStep.badge,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) ApricotBright else accent,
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
                                (slideInHorizontally(tween(220)) { it / 4 } + fadeIn(tween(200))) togetherWith
                                    (slideOutHorizontally(tween(180)) { -it / 4 } + fadeOut(tween(160)))
                            } else {
                                (slideInHorizontally(tween(220)) { -it / 4 } + fadeIn(tween(200))) togetherWith
                                    (slideOutHorizontally(tween(180)) { it / 4 } + fadeOut(tween(160)))
                            }
                        },
                        label = "guided_tour_step_content"
                    ) { idx ->
                        val step = guidedTourSteps[idx]
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = if (isDark) 0.22f else 0.14f))
                                ) {
                                    Icon(
                                        imageVector = step.icon,
                                        contentDescription = null,
                                        tint = if (isDark) ApricotBright else accent,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                Text(
                                    text = step.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Text(
                                text = step.description,
                                style = MaterialTheme.typography.bodyMedium,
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
                        horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (stepIndex > 0) {
                            OutlinedButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    stepIndex--
                                },
                                shape = CircleShape,
                                border = BorderStroke(1.dp, cardBorder),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("guided_tour_prev_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Anterior",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Anterior",
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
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
                                contentColor = PureWhite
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
}
