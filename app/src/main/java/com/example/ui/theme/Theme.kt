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
    primary = PrimaryCyberGreen,
    secondary = SecondaryCyberPurple,
    tertiary = TertiaryAmberWarning,
    background = CyberBlackBg,
    surface = CyberCardBg,
    onPrimary = CyberBlackBg,
    onSecondary = CyberTextWhite,
    onBackground = CyberTextWhite,
    onSurface = CyberTextWhite
  )

private val LightColorScheme = DarkColorScheme // Standardize on beautiful cyber dark mode always!

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = true, // Force Dark theme for high-end crypto aesthetics
  dynamicColor: Boolean = false, // Disable dynamic colors to preserve our brand palette
  content: @Composable () -> Unit,
) {
  val colorScheme = DarkColorScheme

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
