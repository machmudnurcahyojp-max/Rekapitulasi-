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
    primary = ShimbashiIndigo,
    onPrimary = Color.White,
    primaryContainer = ShimbashiIndigoContainer,
    onPrimaryContainer = ShimbashiIndigoDeep,
    secondary = TerracottaCoral,
    onSecondary = Color.White,
    secondaryContainer = TerracottaContainer,
    onSecondaryContainer = Color(0xFF4A1809),
    tertiary = TypeKaniColor,
    onTertiary = Color.White,
    tertiaryContainer = TypeKaniContainer,
    onTertiaryContainer = Color(0xFF063D39),
    background = WashiIvory,
    onBackground = SumiInk,
    surface = WashiSurface,
    onSurface = SumiInk,
    surfaceVariant = WashiSurfaceVariant,
    onSurfaceVariant = SumiMuted,
    outline = WashiOutline,
    outlineVariant = Color(0xFFE7E1D8),
    error = ErrorCrimson,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = Color(0xFF410002)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF9EC1F7),
    onPrimary = ShimbashiIndigoDeep,
    primaryContainer = ShimbashiIndigoLight,
    onPrimaryContainer = Color(0xFFE6EFFB),
    secondary = Color(0xFFFFB59D),
    onSecondary = Color(0xFF5D1C08),
    secondaryContainer = Color(0xFF7D2E16),
    onSecondaryContainer = TerracottaContainer,
    tertiary = Color(0xFF5EEAD4),
    onTertiary = Color(0xFF042F2E),
    tertiaryContainer = Color(0xFF115E59),
    onTertiaryContainer = TypeKaniContainer,
    background = NightIndigoBg,
    onBackground = NightText,
    surface = NightSurface,
    onSurface = NightText,
    surfaceVariant = NightSurfaceVariant,
    onSurfaceVariant = NightTextMuted,
    outline = NightOutline,
    outlineVariant = Color(0xFF27344A),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = ErrorContainerLight
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ShimbashiCleanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
