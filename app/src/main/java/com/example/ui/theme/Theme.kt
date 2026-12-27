package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MsMasihColorScheme = darkColorScheme(
    primary = AntiqueGold,
    onPrimary = ObsidianNavy,
    primaryContainer = BurnishedBronze,
    onPrimaryContainer = BrightGold,
    secondary = ChampagneTint,
    onSecondary = ObsidianNavy,
    secondaryContainer = ElevatedNavy,
    onSecondaryContainer = IvoryWhite,
    tertiary = BrightGold,
    onTertiary = ObsidianNavy,
    background = ObsidianNavy,
    onBackground = IvoryWhite,
    surface = MidnightNavy,
    onSurface = IvoryWhite,
    surfaceVariant = CardSlateNavy,
    onSurfaceVariant = SoftSilver,
    surfaceContainerLowest = ObsidianNavy,
    surfaceContainerLow = MidnightNavy,
    surfaceContainer = DeepSlateNavy,
    surfaceContainerHigh = CardSlateNavy,
    surfaceContainerHighest = ElevatedNavy,
    outline = NavyBorder,
    outlineVariant = DeepSlateNavy,
    error = CrimsonError,
    onError = ObsidianNavy,
    errorContainer = ErrorContainerDark,
    onErrorContainer = CrimsonError,
)

private val OttShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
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
