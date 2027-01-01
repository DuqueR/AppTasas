package com.example.ui.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Centralized Material Design 3 spacing scale (strict 4dp / 8dp grid) for Kambio.
 * Provides a single source of truth for screen margins, section rhythm, card paddings,
 * responsive widths, and bottom scroll clearances across every screen and dialog.
 */
object KambioSpacing {
    // Base 4dp / 8dp Material 3 grid
    val Micro: Dp = 4.dp
    val Small: Dp = 8.dp
    val Medium: Dp = 12.dp
    val Standard: Dp = 16.dp
    val Large: Dp = 20.dp
    val XLarge: Dp = 24.dp

    // Screen margins & vertical rhythm
    val ScreenHorizontal: Dp = 16.dp
    val ScreenTop: Dp = 8.dp
    val SectionGap: Dp = 16.dp
    val ItemGap: Dp = 12.dp
    val CompactGap: Dp = 8.dp

    // Card, dialog & empty state internal paddings
    val CardPadding: Dp = 16.dp
    val HeroCardPadding: Dp = 20.dp
    val DialogPadding: Dp = 24.dp
    val EmptyStatePadding: Dp = 24.dp

    // Uniform bottom clearance policies
    val BottomStandard: Dp = 24.dp
    val BottomWithFab: Dp = 88.dp

    // Uniform tablet / foldable max content width (Material 3 Compact -> Medium)
    val MaxContentWidth: Dp = 600.dp

    // Standard list contentPadding presets
    val ScreenListPadding = PaddingValues(
        start = ScreenHorizontal,
        end = ScreenHorizontal,
        top = ScreenTop,
        bottom = BottomStandard
    )

    val ScreenListPaddingWithFab = PaddingValues(
        start = ScreenHorizontal,
        end = ScreenHorizontal,
        top = ScreenTop,
        bottom = BottomWithFab
    )
}

/**
 * Unified corner radius hierarchy aligned to Material 3 concentric geometry.
 */
object KambioRadius {
    val Control: Dp = 8.dp     // Mini badges, progress bars, compact indicators
    val Input: Dp = 12.dp      // Text fields, secondary buttons, nested icon boxes
    val SubCard: Dp = 16.dp    // Sub-cards, settings rows, KPI tiles, snackbars, list items
    val Card: Dp = 24.dp       // Primary cards, hero containers, dialogs & sheets

    val ControlShape = RoundedCornerShape(Control)
    val InputShape = RoundedCornerShape(Input)
    val SubCardShape = RoundedCornerShape(SubCard)
    val CardShape = RoundedCornerShape(Card)
}
