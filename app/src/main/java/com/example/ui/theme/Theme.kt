package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val GeoShiftColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = OnCyan,
    primaryContainer = CyanMuted,
    onPrimaryContainer = TextPrimary,
    secondary = SignalEmerald,
    onSecondary = OnCyan,
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = SignalEmerald,
    tertiary = TacticalAmber,
    onTertiary = OnCyan,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = TacticalAmber,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = HudGlassBorder,
    error = CrimsonAlert,
    onError = TextPrimary
)

private val GeoShiftShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GeoShiftTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = GeoShiftColorScheme,
        typography = AppTypography,
        shapes = GeoShiftShapes,
        content = content
    )
}
