package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

val LocalBaseDensity = compositionLocalOf<Density?> { null }

private val IronboundDarkScheme = darkColorScheme(
    primary = ForgedGold,
    onPrimary = IronObsidian,
    primaryContainer = TarnishedBrass,
    onPrimaryContainer = ParchmentBright,
    secondary = ArterialCrimson,
    onSecondary = ParchmentBright,
    secondaryContainer = Oxblood,
    onSecondaryContainer = ParchmentBright,
    tertiary = SteelLight,
    onTertiary = IronObsidian,
    background = IronObsidian,
    onBackground = ParchmentBright,
    surface = IronCharcoal,
    onSurface = ParchmentBright,
    surfaceVariant = IronSurfaceVariant,
    onSurfaceVariant = ParchmentMuted,
    outline = IronBorder,
    outlineVariant = IronSlate,
    error = ArterialCrimson,
    onError = ParchmentBright,
)

private val IronboundShapes = Shapes(
    small = RoundedCornerShape(3.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(10.dp),
)

@Composable
fun IronboundTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = IronboundDarkScheme,
        typography = IronboundTypography,
        shapes = IronboundShapes,
        content = content,
    )
}
