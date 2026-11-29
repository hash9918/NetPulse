package com.netpulse.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// ── Custom semantic colour roles (download = teal, upload = violet) ──────────

val DownloadTealLight = Color(0xFF00796B)
val DownloadTealContainerLight = Color(0xFFD7F2EE)
val UploadVioletLight = Color(0xFF6D28D9)
val UploadVioletContainerLight = Color(0xFFEDE9FE)

val DownloadTealDark = Color(0xFF4DB6AC)
val DownloadTealContainerDark = Color(0xFF0F3531)
val UploadVioletDark = Color(0xFFB388FF)
val UploadVioletContainerDark = Color(0xFF2B1D4A)

/**
 * Custom semantic color roles beyond Material 3's standard [ColorScheme].
 */
@Immutable
data class NetPulseColors(
    val downloadColor: Color,
    val uploadColor: Color,
    val downloadContainer: Color,
    val uploadContainer: Color,
)

val LightNetPulseColors = NetPulseColors(
    downloadColor     = DownloadTealLight,
    uploadColor       = UploadVioletLight,
    downloadContainer = DownloadTealContainerLight,
    uploadContainer   = UploadVioletContainerLight,
)

val DarkNetPulseColors = NetPulseColors(
    downloadColor     = DownloadTealDark,
    uploadColor       = UploadVioletDark,
    downloadContainer = DownloadTealContainerDark,
    uploadContainer   = UploadVioletContainerDark,
)

val LocalNetPulseColors = staticCompositionLocalOf { LightNetPulseColors }

// ── Fallback Material 3 ColorSchemes (used on API 26–30 or when dynamic off) ─

val NetPulseLightColorScheme: ColorScheme = lightColorScheme(
    primary                = Color(0xFF0F6D66),
    onPrimary              = Color(0xFFFFFFFF),
    primaryContainer       = Color(0xFFB8ECE6),
    onPrimaryContainer     = Color(0xFF00201E),
    secondary              = Color(0xFF4A6360),
    onSecondary            = Color(0xFFFFFFFF),
    secondaryContainer     = Color(0xFFCCE8E4),
    onSecondaryContainer   = Color(0xFF05201D),
    tertiary               = Color(0xFF5D4692),
    onTertiary             = Color(0xFFFFFFFF),
    tertiaryContainer      = Color(0xFFE7DEFF),
    onTertiaryContainer    = Color(0xFF1A0150),
    background             = Color(0xFFF7F9F8),
    onBackground           = Color(0xFF171D1C),
    surface                = Color(0xFFF7F9F8),
    onSurface              = Color(0xFF171D1C),
    surfaceVariant         = Color(0xFFDAE5E2),
    onSurfaceVariant       = Color(0xFF3F4947),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow    = Color(0xFFF1F4F3),
    surfaceContainer       = Color(0xFFEBEFED),
    surfaceContainerHigh   = Color(0xFFE5E9E7),
    surfaceContainerHighest = Color(0xFFDFE3E1),
    outline                = Color(0xFF6F7977),
    outlineVariant         = Color(0xFFBEC9C6),
)

val NetPulseDarkColorScheme: ColorScheme = darkColorScheme(
    primary                = Color(0xFF7AD6CC),
    onPrimary              = Color(0xFF003733),
    primaryContainer       = Color(0xFF00504A),
    onPrimaryContainer     = Color(0xFFB8ECE6),
    secondary              = Color(0xFFB1CCC8),
    onSecondary            = Color(0xFF1C3532),
    secondaryContainer     = Color(0xFF334B48),
    onSecondaryContainer   = Color(0xFFCCE8E4),
    tertiary               = Color(0xFFCCBFFF),
    onTertiary             = Color(0xFF301961),
    tertiaryContainer      = Color(0xFF463078),
    onTertiaryContainer    = Color(0xFFE7DEFF),
    background             = Color(0xFF0F1414),
    onBackground           = Color(0xFFDFE3E2),
    surface                = Color(0xFF0F1414),
    onSurface              = Color(0xFFDFE3E2),
    surfaceVariant         = Color(0xFF3F4947),
    onSurfaceVariant       = Color(0xFFBEC9C6),
    surfaceContainerLowest = Color(0xFF0A0F0E),
    surfaceContainerLow    = Color(0xFF171D1C),
    surfaceContainer       = Color(0xFF1B2120),
    surfaceContainerHigh   = Color(0xFF252B2A),
    surfaceContainerHighest = Color(0xFF303635),
    outline                = Color(0xFF899391),
    outlineVariant         = Color(0xFF3F4947),
)

/**
 * Applies true-black (`#000000`) background and subtle dark container surfaces
 * for OLED/AMOLED screens while preserving the active accent colors (including
 * Android 12+ dynamic accents).
 */
fun ColorScheme.toAmoledBlack(): ColorScheme = copy(
    background              = Color.Black,
    surface                 = Color.Black,
    surfaceContainerLowest  = Color.Black,
    surfaceContainerLow     = Color(0xFF0B0C0E),
    surfaceContainer        = Color(0xFF121316),
    surfaceContainerHigh    = Color(0xFF191B1F),
    surfaceContainerHighest = Color(0xFF222429),
    surfaceVariant          = Color(0xFF181A1E),
)
