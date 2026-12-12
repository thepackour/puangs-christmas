package com.puang.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * One fixed scheme from the mockups (no dynamic color, no dark variant):
 * light lavender panels with navy text on a night-sky background, purple accents, yellow main buttons.
 */
private val PixelColorScheme = lightColorScheme(
    // Purple reads well on the light panels; the yellow is kept for PixelButton and highlights.
    primary = ButtonLavenderText,
    onPrimary = Color.White,
    primaryContainer = PanelVariant,
    onPrimaryContainer = Navy,
    secondary = ButtonYellowBottom,
    onSecondary = ButtonYellowText,
    secondaryContainer = PanelVariant,
    onSecondaryContainer = Navy,
    tertiary = Color(0xFF4FA36B),
    onTertiary = Color.White,
    background = NightLow,
    onBackground = Color.White,
    surface = PanelLight,
    onSurface = Navy,
    surfaceVariant = PanelVariant,
    onSurfaceVariant = Lavender,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = PanelLight,
    surfaceContainer = PanelLight,
    surfaceContainerHigh = PanelLight,
    surfaceContainerHighest = PanelVariant,
    outline = Lavender,
    outlineVariant = PanelVariant,
    error = ErrorRed,
    onError = Color.White,
    errorContainer = Color(0xFFFFE1E1),
    onErrorContainer = Color(0xFF8C1D1D),
)

/** Small corners for a blocky, pixel look. */
private val PixelShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(10.dp),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PixelColorScheme,
        typography = Typography,
        shapes = PixelShapes,
        content = content,
    )
}
