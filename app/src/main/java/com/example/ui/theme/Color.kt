package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Signature Editorial Petrol Teal + Warm Apricot + High-Contrast Stone Cream Palette
// Engineered for crisp figure-ground separation in BOTH Light and Dark themes on real Android displays.
val PetrolDeep = Color(0xFF194756)
val PetrolDarker = Color(0xFF0F2E38)
val PetrolLight = Color(0xFF235D6F)
val PetrolNightBg = Color(0xFF08141A)
val PetrolNightSurface = Color(0xFF132833)
val PetrolNightElevated = Color(0xFF1D3A49)

val ApricotAccent = Color(0xFFF5A64B)
val ApricotBright = Color(0xFFFFBF73)
val ApricotDeep = Color(0xFFC86D14)
val PeachCream = Color(0xFFFCE4C9)
val PeachSoft = Color(0xFFFFF3E6)
val PeachDarkTint = Color(0xFF32261C)

// Light canvas (#ECEAE3) creates unmistakable contrast against PureWhite (#FFFFFF) cards & keys
val PaperWhiteBg = Color(0xFFECEAE3)
val PureWhite = Color(0xFFFFFFFF)
val SoftWarmSurface = Color(0xFFDFDCD3)
val SubtleBorderLight = Color(0xFFC8C3B7)
val SubtleBorderDark = Color(0xFF335769)

// Backward-compatible semantic aliases wired to the signature Petrol + Apricot system
val DeepNavy = PetrolDeep
val ObsidianDarkBg = PetrolNightBg
val ObsidianDarkSurface = PetrolNightSurface
val ObsidianDarkElevated = PetrolNightElevated
val DeepNavyElevated = PetrolNightSurface
val DeepNavyCard = PetrolNightElevated

val TurquoisePrimary = PetrolDeep
val TurquoiseBright = ApricotAccent
val TurquoiseGlow = ApricotBright
val TurquoiseDark = PetrolDarker
val TurquoiseSoft = PeachCream
val TurquoiseDarkContainer = Color(0xFF203E4A)

val WarmCream = PaperWhiteBg
val SoftGraySurface = SoftWarmSurface

val CoralAccent = Color(0xFFD94F3E)
val CoralSoft = Color(0xFFFDE8E4)
val CoralDarkContainer = Color(0xFF472320)

// High-contrast ink tokens (WCAG AA/AAA compliant on both light & dark surfaces)
val InkDark = Color(0xFF102C36)
val InkMutedLight = Color(0xFF475E67)
val InkLight = Color(0xFFF4F7F8)
val InkMutedDark = Color(0xFFB0C5CE)

// Floating Curved Dock & Shadows
val FloatingNavLightBg = PureWhite
val FloatingNavDarkBg = PetrolNightSurface
val WarmShadowColor = Color(0xFF10262E)

// High-Contrast Elevated Popups, Dialogs, Menus & Scrim (always visually distinct from app background)
val DialogSurfaceLight = PureWhite
val DialogBorderLight = Color(0xFFB5C3CA)
val DialogSurfaceDark = Color(0xFF1A3543)
val DialogBorderDark = Color(0xFF4A748A)
val PopupScrimColor = Color(0xB8071016)
val AdaptiveTealAccentDark = Color(0xFF56D2E4)

// Financial asset accents (distinct & legible on both light & petrol surfaces)
val BcvAccent = Color(0xFF1A7385)
val UsdtAccent = Color(0xFF198F6B)
val EuroAccent = Color(0xFF3267D6)
val BitcoinAccent = Color(0xFFE0821B)
val PositiveGreen = Color(0xFF168F68)

// Legacy compatibility tokens
val DeepNavyHeaderTop = PetrolNightBg
val DeepNavyHeaderBottom = PetrolNightSurface
val AmbientNavyDeep = PetrolNightBg
val AmbientNavyMid = PetrolNightSurface
val AmbientNavyLow = PetrolNightElevated
val GlassWhiteFillTop = Color(0x1CFFFFFF)
val GlassWhiteFillBottom = Color(0x08FFFFFF)
val GlassWhiteStroke = Color(0x2EFFFFFF)
val GlassWhiteBorder = GlassWhiteStroke
