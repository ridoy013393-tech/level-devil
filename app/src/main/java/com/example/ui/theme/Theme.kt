package com.example.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val LevelDevilDarkScheme =
  darkColorScheme(
    primary = DevilCrimson,
    secondary = DevilAmber,
    tertiary = DevilCyan,
    background = ObsidianDeep,
    surface = ObsidianSurface,
    onPrimary = TextLight,
    onSecondary = ObsidianDeep,
    onBackground = TextLight,
    onSurface = TextLight,
  )

@Composable
fun MyApplicationTheme(
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      dynamicDarkColorScheme(LocalContext.current)
    } else {
      LevelDevilDarkScheme
    }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
