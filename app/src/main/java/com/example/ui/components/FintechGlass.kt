package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmbientNavyDeep
import com.example.ui.theme.AmbientNavyLow
import com.example.ui.theme.AmbientNavyMid
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.EuroAccent
import com.example.ui.theme.GlassWhiteBorder
import com.example.ui.theme.GlassWhiteFillBottom
import com.example.ui.theme.GlassWhiteFillTop
import com.example.ui.theme.KambioRadius
import com.example.ui.theme.TurquoisePrimary

/**
 * Full-bleed edge-to-edge dark atmospheric hero surface with multi-source ambient light,
 * subtle architectural grid lines, and automatic status-bar safe padding for inner content.
 */
@Composable
fun AmbientHeroContainer(
    ambientAccent: Color = TurquoisePrimary,
    secondaryAmbient: Color = EuroAccent,
    bottomCornerRadius: Dp = 32.dp,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val animatedAccent by animateColorAsState(
        targetValue = ambientAccent,
        animationSpec = tween(durationMillis = 420),
        label = "ambient_hero_accent"
    )

    val shape = RoundedCornerShape(
        topStart = 0.dp,
        topEnd = 0.dp,
        bottomStart = bottomCornerRadius,
        bottomEnd = bottomCornerRadius
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .drawBehind {
                // Deep navy vertical foundation
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(AmbientNavyDeep, AmbientNavyMid, AmbientNavyLow)
                    )
                )

                // Primary top-right ambient light bloom (reactive to asset/brand accent)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            animatedAccent.copy(alpha = 0.30f),
                            animatedAccent.copy(alpha = 0.10f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.14f),
                        radius = size.width * 0.72f
                    )
                )

                // Secondary left atmospheric cool depth light
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            secondaryAmbient.copy(alpha = 0.18f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.10f, size.height * 0.58f),
                        radius = size.width * 0.62f
                    )
                )

                // Subtle warm coral counter-glow near bottom right for optical depth
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            CoralAccent.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.76f, size.height * 0.94f),
                        radius = size.width * 0.48f
                    )
                )

                // Delicate horizontal light-catching hairline near bottom edge
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.16f),
                            animatedAccent.copy(alpha = 0.28f),
                            Color.White.copy(alpha = 0.14f),
                            Color.Transparent
                        )
                    ),
                    start = Offset(0f, size.height - 1.dp.toPx()),
                    end = Offset(size.width, size.height - 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .statusBarsPadding(),
        content = content
    )
}

/**
 * Layered dark-mode frosted glass surface with a top-to-bottom specular gradient fill
 * and a luminous gradient hairline border.
 */
@Composable
fun DarkGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = KambioRadius.SubCardShape,
    accentTint: Color = TurquoisePrimary,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val fillBrush = Brush.verticalGradient(
        colors = if (highlighted) {
            listOf(
                accentTint.copy(alpha = 0.24f),
                accentTint.copy(alpha = 0.09f)
            )
        } else {
            listOf(
                GlassWhiteFillTop,
                GlassWhiteFillBottom
            )
        }
    )

    val borderBrush = Brush.linearGradient(
        colors = if (highlighted) {
            listOf(
                accentTint.copy(alpha = 0.85f),
                Color.White.copy(alpha = 0.24f),
                accentTint.copy(alpha = 0.35f)
            )
        } else {
            listOf(
                GlassWhiteBorder,
                Color.White.copy(alpha = 0.08f),
                accentTint.copy(alpha = 0.18f)
            )
        }
    )

    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = Color.Transparent,
            border = BorderStroke(1.dp, borderBrush),
            modifier = modifier
        ) {
            Box(
                modifier = Modifier.background(brush = fillBrush, shape = shape),
                content = content
            )
        }
    } else {
        Surface(
            shape = shape,
            color = Color.Transparent,
            border = BorderStroke(1.dp, borderBrush),
            modifier = modifier
        ) {
            Box(
                modifier = Modifier.background(brush = fillBrush, shape = shape),
                content = content
            )
        }
    }
}

/**
 * Elevated floating frosted sheet that bridges the dark ambient hero and the light/dark canvas
 * with a crisp luminous rim highlight and soft ambient depth shadow.
 */
@Composable
fun ElevatedGlassSheet(
    modifier: Modifier = Modifier,
    shape: Shape = KambioRadius.CardShape,
    shadowElevation: Dp = 8.dp,
    content: @Composable () -> Unit
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val borderBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.72f),
            MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        )
    )

    Surface(
        shape = shape,
        color = surfaceColor.copy(alpha = 0.96f),
        tonalElevation = 4.dp,
        shadowElevation = shadowElevation,
        border = BorderStroke(1.dp, borderBrush),
        modifier = modifier,
        content = content
    )
}
