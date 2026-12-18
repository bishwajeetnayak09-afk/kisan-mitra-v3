package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = ForestCanopy,
    onPrimary = Color.White,
    primaryContainer = SageMist,
    onPrimaryContainer = DeepPine,
    secondary = HarvestGold,
    onSecondary = Color.White,
    secondaryContainer = WarmWheat,
    onSecondaryContainer = Color(0xFF4A2C00),
    tertiary = SoilClay,
    onTertiary = Color.White,
    tertiaryContainer = WarmEarth,
    onTertiaryContainer = Color(0xFF2D1B14),
    background = MorningCream,
    onBackground = InkDarkGreen,
    surface = LeafSurface,
    onSurface = InkDarkGreen,
    surfaceVariant = SageSurfaceVariant,
    onSurfaceVariant = MutedMoss,
    outline = OutlineSage,
    error = AlertRed,
    onError = Color.White,
    errorContainer = AlertRedContainer,
    onErrorContainer = Color(0xFF7F0000)
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkSproutPrimary,
    onPrimary = DeepPine,
    primaryContainer = Color(0xFF1E4D24),
    onPrimaryContainer = SoftClover,
    secondary = DarkHarvestGold,
    onSecondary = Color(0xFF3E2400),
    secondaryContainer = Color(0xFF5A3700),
    onSecondaryContainer = WarmWheat,
    tertiary = Color(0xFFBCAAA4),
    onTertiary = Color(0xFF2E1F1A),
    tertiaryContainer = Color(0xFF4E342E),
    onTertiaryContainer = WarmEarth,
    background = DarkCanopyBg,
    onBackground = DarkSageText,
    surface = DarkSurface,
    onSurface = DarkSageText,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkMutedMoss,
    outline = Color(0xFF36543A),
    error = Color(0xFFEF9A9A),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val KisanShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KisanMitraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = KisanTypography,
        shapes = KisanShapes,
        content = content
    )
}
