package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val LocalDarkTheme = staticCompositionLocalOf { false }

private val TelecomLightColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = SoftWhite,
    primaryContainer = SurfaceVariantLight,
    onPrimaryContainer = NavyPrimary,
    secondary = SignalTeal,
    onSecondary = SoftWhite,
    secondaryContainer = Color(0xFFCDE9E5),
    onSecondaryContainer = Color(0xFF083933),
    tertiary = OrangeElectric,
    onTertiary = SoftWhite,
    background = CanvasLight,
    onBackground = TextPrimaryLight,
    surface = SurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = SignalError,
    onError = SoftWhite,
    errorContainer = SignalErrorContainer,
    onErrorContainer = Color(0xFF690005)
)

private val TelecomDarkColorScheme = darkColorScheme(
    primary = SignalTealLight,
    onPrimary = Color(0xFF00201C),
    primaryContainer = NavyLight,
    onPrimaryContainer = Color.White,
    secondary = SignalTealLight,
    onSecondary = Color(0xFF003731),
    secondaryContainer = Color(0xFF0E3E39),
    onSecondaryContainer = SignalTealContainer,
    tertiary = OrangeOnContainerDark,
    onTertiary = Color(0xFF331B00),
    background = CanvasDark,
    onBackground = TextPrimaryDark,
    surface = SurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = TextSecondaryDark,
    outline = OutlineDark,
    outlineVariant = Color(0xFF222F3E),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF490002),
    errorContainer = Color(0xFF4B1515),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val TelecomShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TelecomSitesTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) TelecomDarkColorScheme else TelecomLightColorScheme

    CompositionLocalProvider(LocalDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TelecomTypography,
            shapes = TelecomShapes,
            content = content
        )
    }
}
