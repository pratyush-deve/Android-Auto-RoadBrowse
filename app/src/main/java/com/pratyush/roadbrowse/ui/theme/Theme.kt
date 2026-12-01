package com.pratyush.roadbrowse.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val RoadBrowseDarkColorScheme = darkColorScheme(
    primary = AutoAccent,
    onPrimary = CharcoalBackground,
    primaryContainer = AutoAccentContainer,
    onPrimaryContainer = TextPrimary,
    secondary = AutoTeal,
    onSecondary = CharcoalBackground,
    background = CharcoalBackground,
    onBackground = TextPrimary,
    surface = CharcoalSurface,
    onSurface = TextPrimary,
    surfaceVariant = CharcoalSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = CharcoalBorder,
    error = StatusFail,
    onError = CharcoalBackground,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

@Composable
fun RoadBrowseTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RoadBrowseDarkColorScheme,
        typography = Typography,
        content = content
    )
}
