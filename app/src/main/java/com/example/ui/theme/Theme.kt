package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MsMasihColorScheme = darkColorScheme(
    primary = LogoBlue,
    onPrimary = PureCrispWhite,
    primaryContainer = ActiveBlueContainer,
    onPrimaryContainer = LogoBlueHighlight,
    secondary = LogoOrange,
    onSecondary = MidnightNavy,
    secondaryContainer = ElevatedGraphiteNavy,
    onSecondaryContainer = MetallicSilver,
    tertiary = LogoRed,
    onTertiary = PureCrispWhite,
    background = MidnightNavy,
    onBackground = MetallicSilver,
    surface = GraphiteNavy,
    onSurface = MetallicSilver,
    surfaceVariant = GraphiteNavy,
    onSurfaceVariant = SoftSilver,
    surfaceContainerLowest = MidnightNavy,
    surfaceContainerLow = GraphiteNavy,
    surfaceContainer = GraphiteNavy,
    surfaceContainerHigh = GraphiteNavy,
    surfaceContainerHighest = ElevatedGraphiteNavy,
    outline = NavyDivider,
    outlineVariant = NavyDivider,
    error = LogoRed,
    onError = PureCrispWhite,
    errorContainer = ErrorContainerDark,
    onErrorContainer = MetallicSilver,
)

private val OttShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun MsMasihOttTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = MsMasihColorScheme,
        typography = AppTypography,
        shapes = OttShapes,
        content = content,
    )
}
