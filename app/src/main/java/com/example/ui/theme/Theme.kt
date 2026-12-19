package com.example.ui.theme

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

data class LiquidGlassTokens(
    val isDark: Boolean,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glassFillElevated: Color,
    val specularBorderTopLeft: Color,
    val specularBorderMid: Color,
    val specularBorderBottomRight: Color,
    val innerSheenTop: Color,
    val dockBackgroundTop: Color,
    val dockBackgroundBottom: Color,
    val activePillFill: Color,
    val orbPrimary: Color,
    val orbSecondary: Color,
    val orbTertiary: Color
)

// Clean Material 3 Google Photos Tonal Surface tokens (crisp cards, soft borders, no muddy glare)
private val DarkGlassTokens = LiquidGlassTokens(
    isDark = true,
    glassFillTop = Color(0xFF1E1F20),
    glassFillBottom = Color(0xFF1B1C1E),
    glassFillElevated = Color(0xFF282A2C),
    specularBorderTopLeft = Color(0xFF3E4044),
    specularBorderMid = Color(0xFF2F3135),
    specularBorderBottomRight = Color(0xFF282A2D),
    innerSheenTop = Color.White.copy(alpha = 0.03f),
    dockBackgroundTop = Color(0xFF1E1F20).copy(alpha = 0.96f),
    dockBackgroundBottom = Color(0xFF1B1C1D).copy(alpha = 0.98f),
    activePillFill = Color(0xFF004A77),
    orbPrimary = Color.Transparent,
    orbSecondary = Color.Transparent,
    orbTertiary = Color.Transparent
)

private val LightGlassTokens = LiquidGlassTokens(
    isDark = false,
    glassFillTop = Color(0xFFF3F6FC),
    glassFillBottom = Color(0xFFF0F4F9),
    glassFillElevated = Color(0xFFE9EEF6),
    specularBorderTopLeft = Color(0xFFE2E7EF),
    specularBorderMid = Color(0xFFDDE3EA),
    specularBorderBottomRight = Color(0xFFD5DCE6),
    innerSheenTop = Color.White.copy(alpha = 0.35f),
    dockBackgroundTop = Color(0xFFF3F6FC).copy(alpha = 0.96f),
    dockBackgroundBottom = Color(0xFFF0F4F9).copy(alpha = 0.98f),
    activePillFill = Color(0xFFC2E7FF),
    orbPrimary = Color.Transparent,
    orbSecondary = Color.Transparent,
    orbTertiary = Color.Transparent
)

val LocalLiquidGlass = staticCompositionLocalOf { DarkGlassTokens }

private val TelefyDarkColorScheme = darkColorScheme(
    primary = CyanPrimary,
    onPrimary = CyanOnPrimary,
    primaryContainer = CyanContainer,
    onPrimaryContainer = CyanOnContainer,
    secondary = IndigoSecondary,
    onSecondary = IndigoOnSecondary,
    secondaryContainer = IndigoContainer,
    onSecondaryContainer = IndigoOnContainer,
    tertiary = EmeraldTertiary,
    onTertiary = EmeraldOnTertiary,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = EmeraldOnContainer,
    background = DarkBackground,
    onBackground = Color(0xFFE3E3E3),
    surface = DarkSurface,
    onSurface = Color(0xFFE3E3E3),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFC4C7C5),
    surfaceContainerLow = Color(0xFF1A1B1C),
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineSubtle,
    error = CoralError,
    onError = Color(0xFF601410),
    errorContainer = CoralContainer,
    onErrorContainer = Color(0xFFF9DEDC)
)

private val TelefyLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    background = LightBackground,
    onBackground = Color(0xFF1F1F1F),
    surface = LightSurface,
    onSurface = Color(0xFF1F1F1F),
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = Color(0xFF444746),
    surfaceContainerLow = Color(0xFFF8FAFD),
    surfaceContainer = LightSurfaceVariant,
    surfaceContainerHigh = Color(0xFFE9EEF6),
    outline = LightOutline,
    outlineVariant = Color(0xFFE4E8EE),
    error = LightError,
    onError = Color.White,
    errorContainer = LightErrorContainer,
    onErrorContainer = Color(0xFF410E0B)
)

val TelefyShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TelefyCloudTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) TelefyDarkColorScheme else TelefyLightColorScheme
    val glassTokens = if (darkTheme) DarkGlassTokens else LightGlassTokens

    CompositionLocalProvider(LocalLiquidGlass provides glassTokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TelefyTypography,
            shapes = TelefyShapes,
            content = content
        )
    }
}
