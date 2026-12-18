package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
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
    glassFillTop = Color(0xFF1A2847).copy(alpha = 0.62f),
    glassFillBottom = Color(0xFF0E172C).copy(alpha = 0.46f),
    glassFillElevated = Color(0xFF22345B).copy(alpha = 0.72f),
    specularBorderTopLeft = Color.White.copy(alpha = 0.42f),
    specularBorderMid = Color(0xFF7DD3FC).copy(alpha = 0.18f),
    specularBorderBottomRight = Color.White.copy(alpha = 0.08f),
    innerSheenTop = Color.White.copy(alpha = 0.11f),
    dockBackgroundTop = Color(0xFF192643).copy(alpha = 0.76f),
    dockBackgroundBottom = Color(0xFF0C1324).copy(alpha = 0.82f),
    activePillFill = Color(0xFF5CE1FF).copy(alpha = 0.22f),
    orbPrimary = Color(0xFF0EA5E9).copy(alpha = 0.26f),
    orbSecondary = Color(0xFF6366F1).copy(alpha = 0.24f),
    orbTertiary = Color(0xFF14B8A6).copy(alpha = 0.16f)
)

private val LightGlassTokens = LiquidGlassTokens(
    isDark = false,
    glassFillTop = Color.White.copy(alpha = 0.78f),
    glassFillBottom = Color(0xFFF0F7FF).copy(alpha = 0.56f),
    glassFillElevated = Color.White.copy(alpha = 0.88f),
    specularBorderTopLeft = Color.White.copy(alpha = 0.96f),
    specularBorderMid = Color(0xFF93C5FD).copy(alpha = 0.45f),
    specularBorderBottomRight = Color(0xFF64748B).copy(alpha = 0.16f),
    innerSheenTop = Color.White.copy(alpha = 0.55f),
    dockBackgroundTop = Color.White.copy(alpha = 0.82f),
    dockBackgroundBottom = Color(0xFFEBF4FF).copy(alpha = 0.74f),
    activePillFill = Color(0xFF007AFF).copy(alpha = 0.14f),
    orbPrimary = Color(0xFF38BDF8).copy(alpha = 0.26f),
    orbSecondary = Color(0xFF818CF8).copy(alpha = 0.22f),
    orbTertiary = Color(0xFF34D399).copy(alpha = 0.18f)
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
    onBackground = Color(0xFFF8FAFC),
    surface = DarkSurface,
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFA8B8D0),
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = DarkSurfaceElevated,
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
    onBackground = Color(0xFF0F172A),
    surface = LightSurface,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainerLow = Color(0xFFF8FBFF),
    surfaceContainer = LightSurfaceVariant,
    surfaceContainerHigh = Color(0xFFDCE9F9),
    outline = LightOutline,
    outlineVariant = Color(0xFFD5E3F4),
    error = LightError,
    onError = Color.White,
    errorContainer = LightErrorContainer,
    onErrorContainer = Color(0xFF7F1D1D)
)

val TelefyShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun TelefyCloudTheme(
    darkTheme: Boolean = true,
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
