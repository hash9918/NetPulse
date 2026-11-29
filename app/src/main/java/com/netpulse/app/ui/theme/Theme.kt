package com.netpulse.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalContext

/**
 * Root Material 3 theme for NetPulse.
 *
 * - Uses Dynamic Color on Android 12+ (API 31+) when [dynamicColor] is `true`.
 * - Falls back to [NetPulseLightColorScheme] / [NetPulseDarkColorScheme] on older devices.
 * - Supports true-black AMOLED surfaces when both [darkTheme] and [amoledBlack] are `true`.
 * - Provides custom semantic colour roles via [MaterialTheme.netPulseColors].
 */
@Composable
fun NetPulseTheme(
    darkTheme: Boolean    = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    amoledBlack: Boolean  = false,
    content: @Composable () -> Unit,
) {
    val baseColorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> NetPulseDarkColorScheme
        else      -> NetPulseLightColorScheme
    }

    val colorScheme = if (darkTheme && amoledBlack) {
        baseColorScheme.toAmoledBlack()
    } else {
        baseColorScheme
    }

    val netPulseColors = if (darkTheme) DarkNetPulseColors else LightNetPulseColors

    CompositionLocalProvider(LocalNetPulseColors provides netPulseColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography  = NetPulseTypography,
            content     = content,
        )
    }
}

/** Convenience accessor for custom semantic roles (`downloadColor`, `uploadColor`). */
val MaterialTheme.netPulseColors: NetPulseColors
    @Composable
    @ReadOnlyComposable
    get() = LocalNetPulseColors.current
