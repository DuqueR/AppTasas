package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.DmSansFamily
import com.example.ui.theme.FloatingNavDarkBg
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ObsidianDarkBg
import com.example.ui.theme.ObsidianDarkElevated
import com.example.ui.theme.PureWhite
import com.example.ui.theme.TurquoiseBright
import com.example.ui.theme.TurquoiseGlow
import com.example.ui.theme.TurquoisePrimary
import kotlin.math.abs

data class FloatingNavItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
    val isSelected: Boolean,
    val onClick: () -> Unit
)

/**
 * Curved Liquid-Notch Bubble Dock inspired by Dribbble / Pinterest top-tier mobile UI kits:
 * - Sculpted glassmorphic floating dock with a live concave Bezier liquid cradle carved into
 *   its top edge that smoothly glides underneath whichever tab is selected.
 * - A luminous gradient water-droplet orb floats ABOVE the curved liquid cradle, stretching
 *   organically (squash-and-stretch) while gliding between tabs and settling with spring bounce.
 * - Supports both tap and horizontal swipe across the dock, respects navigationBarsPadding(),
 *   and guarantees >= 48dp accessible touch targets on every tab.
 */
@Composable
fun FloatingPillNavBar(
    items: List<FloatingNavItem>,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val selectedIndex = items.indexOfFirst { it.isSelected }.coerceAtLeast(0)
    var previousIndex by remember { mutableIntStateOf(selectedIndex) }
    SideEffect {
        if (selectedIndex != previousIndex) {
            previousIndex = selectedIndex
        }
    }

    // Dual-spring droplet motion for notch + floating orb
    val targetFraction = (selectedIndex + 0.5f) / items.size.toFloat()
    val orbFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 360f),
        label = "curved_dock_orb_fraction"
    )
    val trailFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 195f),
        label = "curved_dock_trail_fraction"
    )

    // Liquid stretch intensity peaks while gliding between tabs
    val velocityStretch = (abs(orbFraction - trailFraction) * 5.2f).coerceIn(0f, 1f)

    // Surface & glass colors matching Petrol Teal + Warm Apricot editorial system
    val dockTopColor = if (isDark) ObsidianDarkElevated.copy(alpha = 0.96f) else PureWhite
    val dockBottomColor = if (isDark) FloatingNavDarkBg.copy(alpha = 0.98f) else Color(0xFFFCFAF7)
    val rimLight = if (isDark) Color.White.copy(alpha = 0.15f) else Color.White
    val rimEdge = if (isDark) TurquoiseBright.copy(alpha = 0.25f) else DeepNavy.copy(alpha = 0.08f)
    val shadowColor = if (isDark) Color.Black.copy(alpha = 0.50f) else DeepNavy.copy(alpha = 0.11f)

    val activeIconColor = PureWhite
    val activeLabelColor = if (isDark) TurquoiseBright else DeepNavy
    val inactiveIconColor = if (isDark) Color.White.copy(alpha = 0.48f) else DeepNavy.copy(alpha = 0.44f)

    var swipeDelta by remember { mutableFloatStateOf(0f) }

    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 10.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .height(78.dp)
                .pointerInput(selectedIndex, items.size) {
                    detectHorizontalDragGestures(
                        onDragStart = { swipeDelta = 0f },
                        onHorizontalDrag = { _, d -> swipeDelta += d },
                        onDragEnd = {
                            if (swipeDelta > 36f && selectedIndex < items.lastIndex) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                items[selectedIndex + 1].onClick()
                            } else if (swipeDelta < -36f && selectedIndex > 0) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                items[selectedIndex - 1].onClick()
                            }
                            swipeDelta = 0f
                        }
                    )
                }
        ) {
            val topPopPx = with(density) { 18.dp.toPx() }
            val cornerRadiusPx = with(density) { 22.dp.toPx() }
            val orbRadiusPx = with(density) { 23.dp.toPx() }

            // 1. Sculpted Curved Liquid-Notch Dock & Floating Luminous Apricot Droplet Orb Canvas
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val barTop = topPopPx
                val barBottom = h
                val cr = cornerRadiusPx.coerceAtMost((barBottom - barTop) / 2f)

                // Notch horizontal center follows orbFraction dead-on for every tab (including edge tabs)
                val minCenter = cr + 10.dp.toPx()
                val maxCenter = (w - cr - 10.dp.toPx()).coerceAtLeast(minCenter)
                val notchCenterX = (w * orbFraction).coerceIn(minCenter, maxCenter)

                // Organic concave U-cradle geometry (widens slightly during liquid glide)
                val notchHalfWidth = 34.dp.toPx() + 5.dp.toPx() * velocityStretch
                val notchDepth = 25.dp.toPx() - 4.dp.toPx() * velocityStretch
                val notchLeft = (notchCenterX - notchHalfWidth).coerceAtLeast(cr)
                val notchRight = (notchCenterX + notchHalfWidth).coerceAtMost(w - cr)

                val dockPath = Path().apply {
                    moveTo(cr, barTop)
                    lineTo(notchLeft, barTop)

                    cubicTo(
                        notchLeft + notchHalfWidth * 0.44f, barTop,
                        notchCenterX - notchHalfWidth * 0.48f, barTop + notchDepth,
                        notchCenterX, barTop + notchDepth
                    )
                    cubicTo(
                        notchCenterX + notchHalfWidth * 0.48f, barTop + notchDepth,
                        notchRight - notchHalfWidth * 0.44f, barTop,
                        notchRight, barTop
                    )

                    lineTo(w - cr, barTop)
                    quadraticTo(w, barTop, w, barTop + cr)
                    lineTo(w, barBottom - cr)
                    quadraticTo(w, barBottom, w - cr, barBottom)
                    lineTo(cr, barBottom)
                    quadraticTo(0f, barBottom, 0f, barBottom - cr)
                    lineTo(0f, barTop + cr)
                    quadraticTo(0f, barTop, cr, barTop)
                    close()
                }

                // Soft floating elevation drop shadow underneath the dock
                drawPath(
                    path = dockPath,
                    color = shadowColor,
                    style = Stroke(width = 6.dp.toPx())
                )

                // Dock vertical glass fill
                drawPath(
                    path = dockPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(dockTopColor, dockBottomColor),
                        startY = barTop,
                        endY = barBottom
                    )
                )

                // Soft warm apricot ambient reflection right inside the curved liquid cradle
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            TurquoiseBright.copy(alpha = if (isDark) 0.24f else 0.16f),
                            Color.Transparent
                        ),
                        center = Offset(notchCenterX, barTop + notchDepth * 0.6f),
                        radius = notchHalfWidth * 1.15f
                    ),
                    radius = notchHalfWidth * 1.15f,
                    center = Offset(notchCenterX, barTop + notchDepth * 0.6f)
                )

                // Crisp outer highlight rim tracing the dock + liquid notch
                drawPath(
                    path = dockPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(rimLight, rimEdge),
                        startY = barTop,
                        endY = barBottom
                    ),
                    style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round)
                )

                // --- FLOATING LUMINOUS WARM APRICOT LIQUID DROPLET ORB ---
                val orbCenterX = w * orbFraction
                val trailCenterX = w * trailFraction
                val orbCenterY = barTop + 3.dp.toPx() - 2.dp.toPx() * (1f - velocityStretch)

                // Warm golden-apricot glowing halo under the lifted droplet orb
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            TurquoiseBright.copy(alpha = if (isDark) 0.45f else 0.36f),
                            TurquoiseGlow.copy(alpha = 0.12f),
                            Color.Transparent
                        ),
                        center = Offset(orbCenterX, orbCenterY + 3.dp.toPx()),
                        radius = orbRadiusPx * 1.7f
                    ),
                    radius = orbRadiusPx * 1.7f,
                    center = Offset(orbCenterX, orbCenterY + 3.dp.toPx())
                )

                if (velocityStretch > 0.08f) {
                    val tailLeft = minOf(orbCenterX, trailCenterX) - orbRadiusPx * 0.72f
                    val tailRight = maxOf(orbCenterX, trailCenterX) + orbRadiusPx * 0.72f
                    drawLiquidDropletPill(
                        leftPx = tailLeft,
                        rightPx = tailRight,
                        topPx = orbCenterY - orbRadiusPx * (0.94f - 0.10f * velocityStretch),
                        bottomPx = orbCenterY + orbRadiusPx * (0.94f - 0.10f * velocityStretch),
                        baseColor = TurquoiseBright,
                        highlightColor = PureWhite,
                        stretchIntensity = velocityStretch,
                        glowColor = TurquoiseGlow
                    )
                } else {
                    // Settled warm apricot jewel orb (matches reference glowing orange-peach orb!)
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(TurquoiseGlow, TurquoiseBright, Color(0xFFE08C34)),
                            start = Offset(orbCenterX - orbRadiusPx, orbCenterY - orbRadiusPx),
                            end = Offset(orbCenterX + orbRadiusPx, orbCenterY + orbRadiusPx)
                        ),
                        radius = orbRadiusPx,
                        center = Offset(orbCenterX, orbCenterY)
                    )
                    // Specular top water-drop glint
                    val glintPath = Path().apply {
                        moveTo(orbCenterX - orbRadiusPx * 0.44f, orbCenterY - orbRadiusPx * 0.46f)
                        quadraticTo(
                            orbCenterX,
                            orbCenterY - orbRadiusPx * 0.72f,
                            orbCenterX + orbRadiusPx * 0.44f,
                            orbCenterY - orbRadiusPx * 0.46f
                        )
                    }
                    drawPath(
                        path = glintPath,
                        color = PureWhite.copy(alpha = 0.44f),
                        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // 2. Interactive Tab Slots (icons pop cleanly into the floating droplet orb when selected!)
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.Bottom
            ) {
                items.forEach { item ->
                    val interactionSource = remember { MutableInteractionSource() }
                    val isPressed by interactionSource.collectIsPressedAsState()

                    val iconLiftDp by animateDpAsState(
                        targetValue = if (item.isSelected) (-24).dp else 0.dp,
                        animationSpec = spring(dampingRatio = 0.56f, stiffness = 420f),
                        label = "nav_icon_lift"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = when {
                            isPressed -> 0.86f
                            item.isSelected -> 1.12f
                            else -> 0.96f
                        },
                        animationSpec = spring(dampingRatio = 0.54f, stiffness = 540f),
                        label = "nav_icon_scale"
                    )
                    val iconTint by animateColorAsState(
                        targetValue = if (item.isSelected) activeIconColor else inactiveIconColor,
                        animationSpec = tween(180),
                        label = "nav_icon_tint"
                    )
                    val labelAlpha by animateFloatAsState(
                        targetValue = if (item.isSelected) 1f else 0.72f,
                        animationSpec = tween(200),
                        label = "nav_label_alpha"
                    )
                    val labelColor by animateColorAsState(
                        targetValue = if (item.isSelected) activeLabelColor else inactiveIconColor,
                        animationSpec = tween(200),
                        label = "nav_label_color"
                    )

                    Box(
                        contentAlignment = Alignment.BottomCenter,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 60.dp)
                            .fillMaxSize()
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Tab,
                                onClick = {
                                    if (!item.isSelected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    item.onClick()
                                }
                            )
                            .semantics {
                                selected = item.isSelected
                                contentDescription = item.label
                            }
                            .testTag(item.testTag)
                    ) {
                        // Lifted icon (rises cleanly into the glowing droplet orb!)
                        Icon(
                            imageVector = if (item.isSelected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 24.dp)
                                .offset(y = iconLiftDp)
                                .size(22.dp)
                                .scale(iconScale)
                        )

                        // Crisp tab label sitting cleanly in the dock beneath the orb / icon
                        Text(
                            text = item.label,
                            fontFamily = DmSansFamily,
                            fontSize = if (item.isSelected) 11.5.sp else 10.5.sp,
                            fontWeight = if (item.isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = labelColor,
                            maxLines = 1,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp)
                                .graphicsLayer { alpha = labelAlpha }
                        )
                    }
                }
            }
        }
    }
}
