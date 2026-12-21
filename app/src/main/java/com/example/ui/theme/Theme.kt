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

private val DarkGlassTokens = LiquidGlassTokens(
    isDark = true,
    glassFillTop = Color(0xFF181C23),
    glassFillBottom = Color(0xFF151920),
    glassFillElevated = Color(0xFF222731),
    specularBorderTopLeft = Color(0xFF2E3541),
    specularBorderMid = Color(0xFF262C36),
    specularBorderBottomRight = Color(0xFF1F242D),
    innerSheenTop = Color.White.copy(alpha = 0.03f),
    dockBackgroundTop = Color(0xFF1A1F27).copy(alpha = 0.98f),
    dockBackgroundBottom = Color(0xFF171B22).copy(alpha = 0.99f),
    activePillFill = Color(0xFFF3F4F6),
    orbPrimary = Color.Transparent,
    orbSecondary = Color.Transparent,
    orbTertiary = Color.Transparent
)

private val LightGlassTokens = LiquidGlassTokens(
    isDark = false,
    glassFillTop = Color(0xFFFFFFFF),
    glassFillBottom = Color(0xFFFAFBFD),
    glassFillElevated = Color(0xFFFFFFFF),
    specularBorderTopLeft = Color(0xFFFFFFFF),
    specularBorderMid = Color(0xFFE6EBF0),
    specularBorderBottomRight = Color(0xFFDDE4EC),
    innerSheenTop = Color.White.copy(alpha = 0.6f),
    dockBackgroundTop = Color(0xFFFFFFFF).copy(alpha = 0.97f),
    dockBackgroundBottom = Color(0xFFFAFCFE).copy(alpha = 0.99f),
    activePillFill = Color(0xFF14181F),
    orbPrimary = Color.Transparent,
    orbSecondary = Color.Transparent,
    orbTertiary = Color.Transparent
)

val LocalLiquidGlass = staticCompositionLocalOf { LightGlassTokens }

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
    onBackground = Color(0xFFF3F4F6),
    surface = DarkSurface,
    onSurface = Color(0xFFF3F4F6),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFF9CA3AF),
    surfaceContainerLow = Color(0xFF14181F),
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineSubtle,
    error = CoralError,
    onError = Color(0xFF450A0A),
    errorContainer = CoralContainer,
    onErrorContainer = Color(0xFFFECACA)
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
    onBackground = Color(0xFF14181F),
    surface = LightSurface,
    onSurface = Color(0xFF14181F),
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = Color(0xFF647080),
    surfaceContainerLow = Color(0xFFF5F7FA),
    surfaceContainer = LightSurface,
    surfaceContainerHigh = Color(0xFFEDF1F5),
    outline = LightOutline,
    outlineVariant = LightDivider,
    error = LightError,
    onError = Color.White,
    errorContainer = LightErrorContainer,
    onErrorContainer = Color(0xFF7F1D1D)
)

val TelefyShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(30.dp)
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
