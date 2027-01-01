package com.example.ui.components

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.PositiveGreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * Shared editorial motion specs for Kambio.
 * All interactions are purely visual (fluid spring physics, no extra vibration).
 */
object KambioMotionSpecs {
    val EditorialEasing = CubicBezierEasing(0.20f, 0.0f, 0.0f, 1.0f)

    fun softBounceSpring() = spring<Float>(
        dampingRatio = 0.68f,
        stiffness = 420f
    )
}

@Composable
fun rememberReducedMotionEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
}

/**
 * Purely visual soft-bounce scale animation driven by an [InteractionSource].
 */
fun Modifier.kambioPressBounce(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.96f
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = KambioMotionSpecs.softBounceSpring(),
        label = "kambio_press_bounce"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Editorial staggered entrance container for cards and sections.
 */
@Composable
fun KambioEditorialEntrance(
    index: Int = 0,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val reducedMotion = rememberReducedMotionEnabled()
    val progress = remember { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        val staggerDelay = (index * 45L).coerceAtMost(220L)
        if (staggerDelay > 0L) delay(staggerDelay)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 320, easing = KambioMotionSpecs.EditorialEasing)
        )
    }

    Box(
        modifier = modifier.graphicsLayer {
            val v = progress.value
            alpha = v
            translationY = (1f - v) * 20f
        }
    ) {
        content()
    }
}

/**
 * Smooth editorial numeric transition (subtle vertical glide + crossfade) for rates and totals.
 */
@Composable
fun KambioAnimatedValue(
    targetValue: String,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.CenterStart,
    content: @Composable (String) -> Unit
) {
    val reducedMotion = rememberReducedMotionEnabled()
    AnimatedContent(
        targetState = targetValue,
        transitionSpec = {
            if (reducedMotion) {
                fadeIn(tween(1)) togetherWith fadeOut(tween(1))
            } else {
                (slideInVertically(tween(220, easing = KambioMotionSpecs.EditorialEasing)) { it / 4 } +
                    fadeIn(tween(180))) togetherWith
                    (slideOutVertically(tween(170, easing = KambioMotionSpecs.EditorialEasing)) { -it / 4 } +
                        fadeOut(tween(140)))
            }
        },
        contentAlignment = contentAlignment,
        label = "kambio_animated_value",
        modifier = modifier
    ) { value ->
        content(value)
    }
}

private enum class RefreshVisualState {
    IDLE,
    SPINNING,
    SUCCESS
}

/**
 * Unified editorial refresh button used across Home, Market, Settings, and Rate Banners.
 * - Soft visual spring press (no extra vibration)
 * - Guarantees at least one full smooth 360-degree spin (~650ms) on every tap even when
 *   cached/CDN responses return instantaneously
 * - Transitions briefly to a crisp emerald checkmark confirmation before returning to idle
 */
@Composable
fun KambioRefreshButton(
    isRefreshing: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
    idleTint: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    iconSize: Dp = 20.dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = KambioMotionSpecs.softBounceSpring(),
        label = "refresh_press_scale"
    )

    var spinSession by remember { mutableIntStateOf(0) }
    var visualState by remember { mutableStateOf(RefreshVisualState.IDLE) }
    val rotation = remember { Animatable(0f) }
    val latestRefreshing by rememberUpdatedState(isRefreshing)

    LaunchedEffect(isRefreshing) {
        if (isRefreshing && visualState != RefreshVisualState.SPINNING) {
            spinSession++
        }
    }

    LaunchedEffect(spinSession) {
        if (spinSession == 0) return@LaunchedEffect

        visualState = RefreshVisualState.SPINNING
        var completedTurns = 0
        while (isActive && (latestRefreshing || completedTurns < 1)) {
            val targetAngle = rotation.value + 360f
            rotation.animateTo(
                targetValue = targetAngle,
                animationSpec = tween(durationMillis = 620, easing = LinearEasing)
            )
            completedTurns++
        }
        rotation.snapTo(0f)

        visualState = RefreshVisualState.SUCCESS
        delay(900L)
        visualState = RefreshVisualState.IDLE
    }

    val haloColor by animateColorAsState(
        targetValue = when (visualState) {
            RefreshVisualState.IDLE -> Color.Transparent
            RefreshVisualState.SPINNING -> ApricotAccent.copy(alpha = 0.16f)
            RefreshVisualState.SUCCESS -> PositiveGreen.copy(alpha = 0.16f)
        },
        animationSpec = tween(220),
        label = "refresh_halo_color"
    )

    val iconTint by animateColorAsState(
        targetValue = when (visualState) {
            RefreshVisualState.IDLE -> idleTint
            RefreshVisualState.SPINNING -> ApricotAccent
            RefreshVisualState.SUCCESS -> PositiveGreen
        },
        animationSpec = tween(200),
        label = "refresh_icon_tint"
    )

    IconButton(
        onClick = {
            if (visualState != RefreshVisualState.SPINNING) {
                spinSession++
                onClick()
            }
        },
        enabled = visualState != RefreshVisualState.SPINNING,
        interactionSource = interactionSource,
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(haloColor)
        ) {
            AnimatedContent(
                targetState = visualState == RefreshVisualState.SUCCESS,
                transitionSpec = {
                    (scaleIn(KambioMotionSpecs.softBounceSpring(), initialScale = 0.65f) + fadeIn(tween(180))) togetherWith
                        (scaleOut(tween(140), targetScale = 0.65f) + fadeOut(tween(140)))
                },
                label = "refresh_icon_morph"
            ) { isSuccess ->
                if (isSuccess) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = contentDescription,
                        tint = iconTint,
                        modifier = Modifier.size(iconSize)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = contentDescription,
                        tint = iconTint,
                        modifier = Modifier
                            .size(iconSize)
                            .graphicsLayer { rotationZ = rotation.value }
                    )
                }
            }
        }
    }
}
