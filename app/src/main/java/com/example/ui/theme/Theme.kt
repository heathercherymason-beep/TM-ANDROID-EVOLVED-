package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MediumDarkColorScheme = darkColorScheme(
    primary = SpectralTeal,
    onPrimary = ObsidianBg,
    primaryContainer = SpectralTealContainer,
    onPrimaryContainer = SpectralTeal,
    secondary = MaterialCopper,
    onSecondary = ObsidianBg,
    secondaryContainer = MaterialCopperContainer,
    onSecondaryContainer = MaterialCopper,
    tertiary = MaterialCopperDim,
    onTertiary = ParchmentText,
    background = ObsidianBg,
    onBackground = ParchmentText,
    surface = ConcreteSurface,
    onSurface = ParchmentText,
    surfaceVariant = ConcreteSurfaceHigh,
    onSurfaceVariant = MutedSlateText,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ConcreteSurface,
    surfaceContainer = ConcreteSurfaceHigh,
    surfaceContainerHigh = ConcreteSurfaceHighest,
    outline = BorderHairline,
    outlineVariant = BorderHairline,
    error = StatusFail,
    onError = ObsidianBg,
    errorContainer = StatusFailContainer,
    onErrorContainer = StatusFail
)

private val MediumShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun MediumEvolvedTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MediumDarkColorScheme,
        typography = MediumTypography,
        shapes = MediumShapes,
        content = content
    )
}
