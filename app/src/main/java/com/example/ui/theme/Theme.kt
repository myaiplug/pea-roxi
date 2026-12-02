package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF60A5FA), // Blue-400
    onPrimary = Color(0xFF0F172A),
    primaryContainer = Color(0xFF1E3A8A), // Blue-900
    onPrimaryContainer = Color(0xFFDBEAFE), // Blue-100
    secondary = Color(0xFF94A3B8), // Slate-400
    onSecondary = Color(0xFF0F172A),
    background = Color(0xFF0F172A), // Slate-900
    surface = Color(0xFF1E293B), // Slate-800
    onBackground = Color(0xFFF8FAFC), // Slate-50
    onSurface = Color(0xFFF1F5F9), // Slate-100
    outline = Color(0xFF334155) // Slate-700
)

private val LightColorScheme = lightColorScheme(
    primary = HighDensityPrimary,
    onPrimary = Color.White,
    primaryContainer = HighDensityPrimaryContainer,
    onPrimaryContainer = HighDensityOnPrimaryContainer,
    secondary = HighDensitySecondary,
    onSecondary = Color.White,
    secondaryContainer = HighDensitySecondaryContainer,
    onSecondaryContainer = HighDensityOnSecondaryContainer,
    background = HighDensityBackground,
    surface = HighDensitySurface,
    onBackground = HighDensityOnBackground,
    onSurface = HighDensityOnSurface,
    outline = HighDensityOutline
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
