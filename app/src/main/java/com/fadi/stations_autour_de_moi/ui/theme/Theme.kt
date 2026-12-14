package com.fadi.stations_autour_de_moi.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = StationMarkerLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8F4EB),
    onPrimaryContainer = Color(0xFF004D45),
    secondaryContainer = Color(0xFFE5EFFC),
    onSecondaryContainer = Color(0xFF203D60),
    tertiaryContainer = Color(0xFFF0EAFB),
    onTertiaryContainer = Color(0xFF47346A),
    surface = Color(0xFFF6F8F7),
    background = Color(0xFFF6F8F7),
    onSurface = Color(0xFF172824),
    onBackground = Color(0xFF172824),
    onSurfaceVariant = Color(0xFF475B55),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFEDF3F0),
    outlineVariant = Color(0xFFD7E1DC),
)

private val DarkColorScheme = darkColorScheme(
    primary = StationMarkerDark,
    onPrimary = Color(0xFF00382F),
    primaryContainer = Color(0xFF174339),
    onPrimaryContainer = Color(0xFFBCF3E4),
    secondaryContainer = Color(0xFF223A54),
    onSecondaryContainer = Color(0xFFD8E9FC),
    tertiaryContainer = Color(0xFF3D3056),
    onTertiaryContainer = Color(0xFFECDDFA),
    surface = Color(0xFF121D1A),
    background = Color(0xFF121D1A),
    onSurface = Color(0xFFE8F1ED),
    onBackground = Color(0xFFE8F1ED),
    onSurfaceVariant = Color(0xFFB7CAC1),
    surfaceContainerLowest = Color(0xFF1B2925),
    surfaceContainerLow = Color(0xFF1D302A),
    outlineVariant = Color(0xFF394F47),
)

@Composable
fun StationsautourdemoiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = StationsTypography,
        content = content,
    )
}
