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
    primary = ScholarIndigo,
    onPrimary = Color.White,
    primaryContainer = ScholarIndigoLight,
    onPrimaryContainer = ScholarIndigoDark,
    secondary = SaffronAmber,
    onSecondary = Color.White,
    secondaryContainer = SaffronAmberLight,
    onSecondaryContainer = SaffronAmberDark,
    tertiary = SageEmerald,
    onTertiary = Color.White,
    tertiaryContainer = SageEmeraldLight,
    onTertiaryContainer = Color(0xFF073826),
    background = IvoryParchment,
    onBackground = DeepInk,
    surface = WarmCreamSurface,
    onSurface = DeepInk,
    surfaceVariant = SoftSandVariant,
    onSurfaceVariant = MutedInk,
    outline = InkOutline,
    outlineVariant = Color(0xFFE7DFD3),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val DarkColorScheme = darkColorScheme(
    primary = SkyChalk,
    onPrimary = ScholarIndigoDark,
    primaryContainer = Color(0xFF23395B),
    onPrimaryContainer = ScholarIndigoLight,
    secondary = WarmGoldChalk,
    onSecondary = Color(0xFF3E1C00),
    secondaryContainer = Color(0xFF532B09),
    onSecondaryContainer = SaffronAmberLight,
    tertiary = MintChalk,
    onTertiary = Color(0xFF003825),
    tertiaryContainer = Color(0xFF0E4D37),
    onTertiaryContainer = SageEmeraldLight,
    background = MidnightBoard,
    onBackground = ChalkWhite,
    surface = SlateBoardSurface,
    onSurface = ChalkWhite,
    surfaceVariant = ChalkboardVariant,
    onSurfaceVariant = ChalkMuted,
    outline = ChalkOutline,
    outlineVariant = Color(0xFF26334A),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PathshalaTheme(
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
