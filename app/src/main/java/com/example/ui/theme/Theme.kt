package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme =
  darkColorScheme(
    primary = ElegantAccentBlue,
    secondary = ElegantActiveGreen,
    tertiary = ElegantDestroyOrange,
    background = ElegantSlateBg,
    surface = ElegantCardBg,
    outline = ElegantBorder,
    onBackground = ElegantTextBody,
    onSurface = ElegantTextBody,
    onPrimary = ElegantSlateBg,
    surfaceVariant = ElegantSubSurface
  )

private val LightColorScheme =
  darkColorScheme( // Fallback to dark theme unconditionally for system virtualization dashboard
    primary = ElegantAccentBlue,
    secondary = ElegantActiveGreen,
    tertiary = ElegantDestroyOrange,
    background = ElegantSlateBg,
    surface = ElegantCardBg,
    outline = ElegantBorder,
    onBackground = ElegantTextBody,
    onSurface = ElegantTextBody,
    onPrimary = ElegantSlateBg,
    surfaceVariant = ElegantSubSurface
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = true, // Force Dark mode for a virtualization control panel feel
  dynamicColor: Boolean = false, // Disable dynamic system colors to preserve specific Elegant design
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme


  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
