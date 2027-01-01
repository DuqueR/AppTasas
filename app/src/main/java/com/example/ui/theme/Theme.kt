package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

val LocalIsDarkTheme = staticCompositionLocalOf { false }

private val LightColorScheme = lightColorScheme(
    primary = PetrolDeep,
    onPrimary = PureWhite,
    primaryContainer = PeachCream,
    onPrimaryContainer = PetrolDeep,
    secondary = ApricotAccent,
    onSecondary = PureWhite,
    secondaryContainer = PeachSoft,
    onSecondaryContainer = InkDark,
    tertiary = CoralAccent,
    onTertiary = PureWhite,
    tertiaryContainer = CoralSoft,
    onTertiaryContainer = InkDark,
    background = PaperWhiteBg,
    onBackground = InkDark,
    surface = PureWhite,
    onSurface = InkDark,
    surfaceVariant = SoftWarmSurface,
    onSurfaceVariant = InkMutedLight,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = PaperWhiteBg,
    surfaceContainer = SoftWarmSurface,
    surfaceContainerHigh = PeachCream,
    outline = SubtleBorderLight,
    outlineVariant = SubtleBorderLight,
    error = CoralAccent,
    onError = PureWhite,
    errorContainer = CoralSoft,
    onErrorContainer = InkDark
)

private val DarkColorScheme = darkColorScheme(
    primary = ApricotAccent,
    onPrimary = PetrolDarker,
    primaryContainer = PetrolDeep,
    onPrimaryContainer = InkLight,
    secondary = ApricotBright,
    onSecondary = PetrolDarker,
    secondaryContainer = PetrolNightElevated,
    onSecondaryContainer = InkLight,
    tertiary = CoralAccent,
    onTertiary = PetrolNightBg,
    tertiaryContainer = CoralDarkContainer,
    onTertiaryContainer = CoralSoft,
    background = PetrolNightBg,
    onBackground = InkLight,
    surface = PetrolNightSurface,
    onSurface = InkLight,
    surfaceVariant = PetrolNightElevated,
    onSurfaceVariant = InkMutedDark,
    surfaceContainerLowest = PetrolNightBg,
    surfaceContainerLow = PetrolNightSurface,
    surfaceContainer = PetrolNightElevated,
    surfaceContainerHigh = DialogSurfaceDark,
    surfaceContainerHighest = Color(0xFF25485A),
    outline = SubtleBorderDark,
    outlineVariant = SubtleBorderDark,
    error = CoralAccent,
    onError = PetrolNightBg,
    errorContainer = CoralDarkContainer,
    onErrorContainer = CoralSoft
)

val AppShapes = Shapes(
    extraSmall = KambioRadius.ControlShape,
    small = KambioRadius.InputShape,
    medium = KambioRadius.SubCardShape,
    large = KambioRadius.CardShape,
    extraLarge = RoundedCornerShape(28.dp)
)

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

enum class TextSizePreference(val scaleFactor: Float, val label: String) {
    COMPACT(0.92f, "Compacto"),
    NORMAL(1.0f, "Normal"),
    LARGE(1.12f, "Grande")
}

@Composable
fun KambioTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    textSizePreference: TextSizePreference = TextSizePreference.NORMAL,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val typography = remember(textSizePreference) {
        buildAppTypography(textSizePreference.scaleFactor)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = AppShapes,
            content = content
        )
    }
}
