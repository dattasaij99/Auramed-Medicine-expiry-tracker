package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AuramedDarkColorScheme = darkColorScheme(
    primary = ChampagneGold,
    onPrimary = ObsidianOnGold,
    primaryContainer = GoldTintContainer,
    onPrimaryContainer = LuminousGold,
    secondary = LuminousGold,
    onSecondary = ObsidianOnGold,
    secondaryContainer = ObsidianCardHigh,
    onSecondaryContainer = SoftGold,
    tertiary = EmeraldSafe,
    onTertiary = ObsidianVoid,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = EmeraldSafe,
    error = CrimsonExpired,
    onError = ObsidianVoid,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonExpired,
    background = ObsidianVoid,
    onBackground = IvoryText,
    surface = ObsidianSurface,
    onSurface = IvoryText,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = ChampagneMuted,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianElevated,
    surfaceContainerHigh = ObsidianCardHigh,
    surfaceContainerHighest = ObsidianCardHigh,
    outline = BurnishedGold,
    outlineVariant = ObsidianBorder
)

val AuramedShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AuramedTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AuramedDarkColorScheme,
        typography = AuramedTypography,
        shapes = AuramedShapes,
        content = content
    )
}
