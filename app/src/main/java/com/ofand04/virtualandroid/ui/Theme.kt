package com.ofand04.virtualandroid.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.Color

private val Dark = darkColorScheme(
    primary = Color(0xFF7CDBAA),
    onPrimary = Color(0xFF00391F),
    secondary = Color(0xFF9FC8FF),
    background = Color(0xFF0F1412),
    surface = Color(0xFF0F1412),
    surfaceVariant = Color(0xFF1C2421),
    error = Color(0xFFFFB4AB)
)

private val Light = lightColorScheme(
    primary = Color(0xFF1B6B4A),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF2C5F9E),
    background = Color(0xFFF6FAF7),
    surface = Color(0xFFF6FAF7),
    surfaceVariant = Color(0xFFE3EAE6),
    error = Color(0xFFBA1A1A)
)

/**
 * [fontScale] multiplies text size and [uiScale] multiplies the size of everything (layout and text) on top of the
 * system's own font size and display size settings, which are always honoured.
 */
@Composable
fun AppTheme(fontScale: Float = 1f, uiScale: Float = 1f, content: @Composable () -> Unit) {
    val base = LocalDensity.current
    val scaled = Density(base.density * uiScale, base.fontScale * fontScale)
    CompositionLocalProvider(LocalDensity provides scaled) {
        MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
    }
}
