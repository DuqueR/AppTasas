package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Container-driven Material Design 3 width tiers computed from live BoxWithConstraints
 * (never from LocalConfiguration screen totals), so split-screen, foldables, and
 * landscape tablets adapt seamlessly without flicker.
 */
enum class KambioWidthClass {
    /** < 600.dp — Compact phones & narrow split-screen panes. */
    COMPACT,

    /** 600.dp .. 839.dp — Portrait foldables & medium split-screen windows. */
    MEDIUM,

    /** >= 840.dp — Landscape tablets, unfolded wide devices, desktop/DeX. */
    EXPANDED
}

enum class KambioHeightClass {
    /** < 640.dp — Small phones or landscape split-screen. */
    SHORT,

    /** 640.dp .. 819.dp — Standard handhelds & landscape tablets. */
    STANDARD,

    /** >= 820.dp — Tall phones & portrait tablets. */
    TALL
}

@Immutable
data class KambioAdaptiveSpec(
    val containerWidth: Dp,
    val containerHeight: Dp,
    val widthClass: KambioWidthClass,
    val heightClass: KambioHeightClass
) {
    val isCompact: Boolean get() = widthClass == KambioWidthClass.COMPACT
    val isMedium: Boolean get() = widthClass == KambioWidthClass.MEDIUM
    val isExpanded: Boolean get() = widthClass == KambioWidthClass.EXPANDED

    /**
     * True when the available content area (after NavigationRail) can render the
     * full Propuesta C 12-column Bento dashboard cleanly in a single viewport.
     */
    val isExpandedBento: Boolean
        get() = widthClass == KambioWidthClass.EXPANDED && containerHeight >= 480.dp

    /** True for 2-column Bento layouts in Medium-wide or Expanded containers. */
    val useMultiColumnCards: Boolean
        get() = containerWidth >= 680.dp

    /** Horizontal margin aligned to M3 4dp/8dp grid. */
    val horizontalPadding: Dp
        get() = when (widthClass) {
            KambioWidthClass.COMPACT -> KambioSpacing.ScreenHorizontal
            KambioWidthClass.MEDIUM -> KambioSpacing.Large
            KambioWidthClass.EXPANDED -> KambioSpacing.XLarge
        }

    /** Gap between Bento panels and columns. */
    val paneGap: Dp
        get() = when (widthClass) {
            KambioWidthClass.COMPACT -> KambioSpacing.Medium
            KambioWidthClass.MEDIUM -> KambioSpacing.Standard
            KambioWidthClass.EXPANDED -> KambioSpacing.Standard
        }

    /**
     * Bounded workspace width preventing phone-style controls from stretching awkwardly
     * across Medium screens while unlocking wide Bento compositions on Expanded screens.
     */
    val maxSingleColumnWidth: Dp
        get() = when (widthClass) {
            KambioWidthClass.COMPACT -> 600.dp
            KambioWidthClass.MEDIUM -> 620.dp
            KambioWidthClass.EXPANDED -> 1240.dp
        }

    /** Ergonomic maximum width for dialogs across all screen tiers. */
    val dialogMaxWidth: Dp
        get() = when (widthClass) {
            KambioWidthClass.COMPACT -> 420.dp
            KambioWidthClass.MEDIUM -> 500.dp
            KambioWidthClass.EXPANDED -> 560.dp
        }

    /** Number of columns for uniform tool/metric grids. */
    val bentoGridColumns: Int
        get() = when {
            containerWidth >= 840.dp -> 3
            containerWidth >= 560.dp -> 2
            else -> 2
        }

    /** Number of columns for operation/history feeds and settings cards. */
    val feedColumns: Int
        get() = when {
            containerWidth >= 760.dp -> 2
            else -> 1
        }

    /**
     * Container-proportional chart height (replaces fixed heights) so charts breathe on
     * tall tablets and remain legible on short phones or landscape split-screen.
     */
    fun chartHeight(
        minHeight: Dp = 176.dp,
        maxHeight: Dp = 290.dp,
        fraction: Float = 0.30f
    ): Dp = (containerHeight * fraction).coerceIn(minHeight, maxHeight)
}

fun computeKambioAdaptiveSpec(width: Dp, height: Dp): KambioAdaptiveSpec {
    val widthClass = when {
        width >= 840.dp -> KambioWidthClass.EXPANDED
        width >= 600.dp -> KambioWidthClass.MEDIUM
        else -> KambioWidthClass.COMPACT
    }
    val heightClass = when {
        height >= 820.dp -> KambioHeightClass.TALL
        height >= 640.dp -> KambioHeightClass.STANDARD
        else -> KambioHeightClass.SHORT
    }
    return KambioAdaptiveSpec(
        containerWidth = width,
        containerHeight = height,
        widthClass = widthClass,
        heightClass = heightClass
    )
}

val LocalKambioAdaptive = staticCompositionLocalOf {
    computeKambioAdaptiveSpec(width = 412.dp, height = 892.dp)
}
