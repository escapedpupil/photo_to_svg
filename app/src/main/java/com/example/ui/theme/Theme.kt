package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorElevatedHighest = androidx.compose.ui.graphics.Color(0xFF2B3544)

private val StudioDarkColorScheme = darkColorScheme(
    primary = StudioCyan,
    onPrimary = StudioGraphite,
    primaryContainer = StudioCyanContainer,
    onPrimaryContainer = StudioCyan,
    secondary = StudioLime,
    onSecondary = StudioGraphite,
    secondaryContainer = StudioLimeContainer,
    onSecondaryContainer = StudioLime,
    tertiary = StudioTeal,
    onTertiary = StudioGraphite,
    background = StudioGraphite,
    onBackground = StudioTextPrimary,
    surface = StudioPanel,
    onSurface = StudioTextPrimary,
    surfaceVariant = StudioCard,
    onSurfaceVariant = StudioTextSecondary,
    surfaceContainerLowest = StudioGraphite,
    surfaceContainerLow = StudioPanel,
    surfaceContainer = StudioCard,
    surfaceContainerHigh = StudioCardElevated,
    surfaceContainerHighest = ColorElevatedHighest,
    outline = StudioBorder,
    outlineVariant = StudioBorderStrong,
    error = StudioCoral,
    onError = StudioGraphite,
    errorContainer = StudioCoralContainer,
    onErrorContainer = StudioCoral
)

private val StudioShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun VectorStudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudioDarkColorScheme,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content
    )
}
