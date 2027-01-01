package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.ApricotBright
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.DmSansFamily
import com.example.ui.theme.FloatingNavDarkBg
import com.example.ui.theme.KambioSpacing
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ObsidianDarkElevated
import com.example.ui.theme.PureWhite
import kotlin.math.abs

data class FloatingNavItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
    val isSelected: Boolean,
    val badgeCount: Int = 0,
    val tourTargetId: TourTargetId? = null,
    val onClick: () -> Unit
)

/**
 * Compact, self-contained floating ribbon navigation bar:
 * - Zero top margin above the pill so scrollable screen content clips flush at the bar's top edge.
 * - Supports 4 or 5 top-level destinations cleanly with >= 48dp accessible touch targets.
 * - Active tab indicator glides smoothly INSIDE the ribbon with dual-spring liquid droplet stretch physics.
 */
@Composable
fun FloatingPillNavBar(
    items: List<FloatingNavItem>,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val selectedIndex = items.indexOfFirst { it.isSelected }.coerceAtLeast(0)
    val isCompactFiveTabs = items.size >= 5

    // Smooth, unhurried dual-spring liquid capsule physics synchronized with screen glides
    val targetIndex = selectedIndex.toFloat()
    val leadIndex by animateFloatAsState(
        targetValue = targetIndex,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 290f),
        label = "nav_pill_lead"
    )
    val trailIndex by animateFloatAsState(
        targetValue = targetIndex,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = 190f),
        label = "nav_pill_trail"
    )

    val stretchIntensity = (abs(leadIndex - trailIndex) * 1.3f).coerceIn(0f, 1f)

    val dockBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF193543),
                Color(0xFF122732)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(PureWhite, Color(0xFFFDFCFA))
        )
    }

    val borderColor = if (isDark) {
        Color(0xFF3A6073)
    } else {
        DeepNavy.copy(alpha = 0.22f)
    }

    val activeTint = PureWhite
    val inactiveTint = if (isDark) {
        PureWhite.copy(alpha = 0.72f)
    } else {
        DeepNavy.copy(alpha = 0.68f)
    }

    var swipeDelta by remember { mutableFloatStateOf(0f) }

    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                start = if (isCompactFiveTabs) KambioSpacing.Medium else KambioSpacing.ScreenHorizontal,
                end = if (isCompactFiveTabs) KambioSpacing.Medium else KambioSpacing.ScreenHorizontal,
                top = 0.dp,
                bottom = KambioSpacing.Small
            )
    ) {
        val navBarHeight = 60.dp * LocalDensity.current.fontScale.coerceIn(1.0f, 1.25f)
        Surface(
            shape = CircleShape,
            color = Color.Transparent,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .height(navBarHeight)
                .tourTarget(TourTargetId.BOTTOM_NAV)
                .shadow(
                    elevation = if (isDark) 10.dp else 8.dp,
                    shape = CircleShape,
                    ambientColor = if (isDark) Color.Black.copy(alpha = 0.45f) else DeepNavy.copy(alpha = 0.14f),
                    spotColor = if (isDark) Color.Black.copy(alpha = 0.45f) else DeepNavy.copy(alpha = 0.14f)
                )
                .clip(CircleShape)
                .background(dockBrush)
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(KambioSpacing.Micro)
            ) {
                // Sliding liquid Warm Apricot capsule contained cleanly INSIDE the ribbon
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val slotW = size.width / items.size.toFloat()
                    val minIdx = minOf(leadIndex, trailIndex)
                    val maxIdx = maxOf(leadIndex, trailIndex)
                    val leftPx = minIdx * slotW
                    val rightPx = (maxIdx + 1f) * slotW

                    drawLiquidDropletPill(
                        leftPx = leftPx,
                        rightPx = rightPx,
                        topPx = 0f,
                        bottomPx = size.height,
                        baseColor = ApricotAccent,
                        highlightColor = PureWhite,
                        stretchIntensity = stretchIntensity,
                        glowColor = ApricotBright
                    )
                }

                // Interactive Tab Slots (all contained cleanly inside the 60dp ribbon!)
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEach { item ->
                        val interactionSource = remember { MutableInteractionSource() }
                        val isPressed by interactionSource.collectIsPressedAsState()

                        val scale by animateFloatAsState(
                            targetValue = if (isPressed) 0.94f else 1f,
                            animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
                            label = "nav_slot_scale"
                        )
                        val contentColor by animateColorAsState(
                            targetValue = if (item.isSelected) activeTint else inactiveTint,
                            animationSpec = tween(280),
                            label = "nav_slot_tint"
                        )

                        val targetModifier = if (item.tourTargetId != null) {
                            Modifier.tourTarget(item.tourTargetId)
                        } else {
                            Modifier
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 48.dp)
                                .then(targetModifier)
                                .clip(CircleShape)
                                .scale(scale)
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
                            Box(contentAlignment = Alignment.TopEnd) {
                                Icon(
                                    imageVector = if (item.isSelected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = null,
                                    tint = contentColor,
                                    modifier = Modifier.size(if (isCompactFiveTabs) 19.dp else 20.dp)
                                )
                                if (item.badgeCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(if (item.isSelected) PureWhite else ApricotAccent)
                                    )
                                }
                            }
                            val navScale = (MaterialTheme.typography.labelSmall.fontSize.value / 11f)
                                .coerceIn(0.92f, 1.06f)
                            val navFontSp = (if (isCompactFiveTabs) 9.5f else 10.5f) * navScale
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DmSansFamily,
                                    fontSize = navFontSp.sp,
                                    lineHeight = (navFontSp + 1.5f).sp,
                                    fontWeight = if (item.isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = contentColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
