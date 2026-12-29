package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = InteraGreenPrimary,
    onPrimary = InteraWhite,
    primaryContainer = InteraGreenContainer,
    onPrimaryContainer = InteraGreenOnContainer,
    secondary = InteraGreenMuted,
    onSecondary = InteraWhite,
    secondaryContainer = InteraSurfaceContainer,
    onSecondaryContainer = InteraTextPrimary,
    tertiary = InteraGreenDark,
    onTertiary = InteraWhite,
    background = InteraWhite,
    onBackground = InteraTextPrimary,
    surface = InteraWhite,
    onSurface = InteraTextPrimary,
    surfaceVariant = InteraCanvas,
    onSurfaceVariant = InteraTextSecondary,
    surfaceContainerLowest = InteraWhite,
    surfaceContainerLow = InteraCanvas,
    surfaceContainer = InteraSurfaceLow,
    surfaceContainerHigh = InteraSurfaceContainer,
    outline = InteraOutline,
    outlineVariant = InteraDivider,
    error = InteraError,
    onError = InteraWhite,
    errorContainer = InteraErrorContainer,
    onErrorContainer = InteraError
)

private val DarkColorScheme = darkColorScheme(
    primary = InteraDarkGreen,
    onPrimary = InteraGreenOnContainer,
    primaryContainer = InteraDarkGreenContainer,
    onPrimaryContainer = InteraGreenContainer,
    background = InteraDarkBg,
    onBackground = InteraDarkText,
    surface = InteraDarkSurface,
    onSurface = InteraDarkText,
    surfaceVariant = InteraDarkSurface,
    onSurfaceVariant = InteraDarkTextSecondary,
    outline = InteraDarkOutline,
    outlineVariant = InteraDarkOutline,
    error = InteraError,
    onError = InteraWhite
)

val InteraShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun InteraTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = InteraShapes,
        content = content
    )
}
