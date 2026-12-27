package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

/**
 * Clean geometric humanist Google-style typeface (DM Sans) with tabular numerals ("tnum")
 * for all numeric figures so digits stay crisp, modern, and aligned without monospace clunkiness.
 */
val DmSansFamily = FontFamily(
    Font(R.font.dm_sans, FontWeight.Normal),
    Font(R.font.dm_sans, FontWeight.Medium),
    Font(R.font.dm_sans, FontWeight.SemiBold),
    Font(R.font.dm_sans, FontWeight.Bold)
)

// Keep aliases pointing to DM Sans so every screen renders uniform Google-style typography
val PlusJakartaSansFamily = DmSansFamily
val JetBrainsMonoFamily = DmSansFamily

fun buildAppTypography(scaleFactor: Float = 1.0f): Typography {
    fun scaled(sp: Float) = (sp * scaleFactor).sp
    return Typography(
        displayLarge = TextStyle(
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.Bold,
            fontSize = scaled(38f),
            lineHeight = scaled(44f),
            letterSpacing = (-1.0).sp,
            fontFeatureSettings = "tnum"
        ),
        displayMedium = TextStyle(
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.Bold,
            fontSize = scaled(30f),
            lineHeight = scaled(36f),
            letterSpacing = (-0.6).sp,
            fontFeatureSettings = "tnum"
        ),
        displaySmall = TextStyle(
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.Bold,
            fontSize = scaled(24f),
            lineHeight = scaled(32f),
            letterSpacing = (-0.4).sp,
            fontFeatureSettings = "tnum"
        ),
        headlineLarge = TextStyle(
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.Bold,
            fontSize = scaled(26f),
            lineHeight = scaled(32f),
            letterSpacing = (-0.4).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.Bold,
            fontSize = scaled(22f),
            lineHeight = scaled(28f),
            letterSpacing = (-0.3).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = scaled(18f),
            lineHeight = scaled(24f),
            letterSpacing = (-0.2).sp
        ),
        titleLarge = TextStyle(
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.Bold,
            fontSize = scaled(20f),
            lineHeight = scaled(26f),
            letterSpacing = (-0.2).sp
        ),
        titleMedium = TextStyle(
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = scaled(16f),
            lineHeight = scaled(22f)
        ),
        titleSmall = TextStyle(
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = scaled(14f),
            lineHeight = scaled(20f),
            fontFeatureSettings = "tnum"
        ),
        bodyLarge = TextStyle(
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.Normal,
            fontSize = scaled(16f),
            lineHeight = scaled(24f)
        ),
        bodyMedium = TextStyle(
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.Normal,
            fontSize = scaled(14f),
            lineHeight = scaled(20f)
        ),
        bodySmall = TextStyle(
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.Normal,
            fontSize = scaled(12f),
            lineHeight = scaled(16f)
        ),
        labelLarge = TextStyle(
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = scaled(14f),
            lineHeight = scaled(20f),
            fontFeatureSettings = "tnum"
        ),
        labelMedium = TextStyle(
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.Medium,
            fontSize = scaled(12f),
            lineHeight = scaled(16f),
            fontFeatureSettings = "tnum"
        ),
        labelSmall = TextStyle(
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.Medium,
            fontSize = scaled(11f),
            lineHeight = scaled(16f),
            fontFeatureSettings = "tnum"
        )
    )
}

val Typography = buildAppTypography(1.0f)
