package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme =
  darkColorScheme(
    primary = SleekCoral,
    secondary = SleekYellow,
    tertiary = SleekCoralDark,
    background = SleekDarkBg,
    surface = SleekSurface,
    onPrimary = Color.White,
    onSecondary = Color.Black,
    onBackground = SleekTextPrimary,
    onSurface = SleekTextPrimary
  )

private val LightColorScheme =
  darkColorScheme(
    primary = SleekCoral,
    secondary = SleekYellow,
    tertiary = SleekCoralDark,
    background = SleekDarkBg,
    surface = SleekSurface,
    onPrimary = Color.White,
    onSecondary = Color.Black,
    onBackground = SleekTextPrimary,
    onSurface = SleekTextPrimary
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = true,
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme = DarkColorScheme

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
