package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

data class LiquidGlassTokens(
    val isDark: Boolean,
    val themeStyle: String,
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
    themeStyle = "DARK",
    glassFillTop = Color(0xFF1F2734).copy(alpha = 0.72f),
    glassFillBottom = Color(0xFF151B24).copy(alpha = 0.64f),
    glassFillElevated = Color(0xFF283244).copy(alpha = 0.78f),
    specularBorderTopLeft = Color.White.copy(alpha = 0.24f),
    specularBorderMid = Color.White.copy(alpha = 0.11f),
    specularBorderBottomRight = Color.White.copy(alpha = 0.06f),
    innerSheenTop = Color.White.copy(alpha = 0.08f),
    dockBackgroundTop = Color(0xFF1F2837).copy(alpha = 0.72f),
    dockBackgroundBottom = Color(0xFF121720).copy(alpha = 0.64f),
    activePillFill = Color.White.copy(alpha = 0.22f),
    orbPrimary = Color(0xFF38BDF8).copy(alpha = 0.16f),
    orbSecondary = Color(0xFF818CF8).copy(alpha = 0.14f),
    orbTertiary = Color(0xFF2DD4BF).copy(alpha = 0.10f)
)

private val SilverGlassTokens = LiquidGlassTokens(
    isDark = false,
    themeStyle = "SILVER_GLASS",
    glassFillTop = Color(0xFFFFFFFF).copy(alpha = 0.76f),
    glassFillBottom = Color(0xFFF1F6FC).copy(alpha = 0.62f),
    glassFillElevated = Color(0xFFFFFFFF).copy(alpha = 0.86f),
    specularBorderTopLeft = Color.White.copy(alpha = 0.96f),
    specularBorderMid = Color.White.copy(alpha = 0.60f),
    specularBorderBottomRight = Color(0xFFBBD0E6).copy(alpha = 0.55f),
    innerSheenTop = Color.White.copy(alpha = 0.42f),
    dockBackgroundTop = Color(0xFFFFFFFF).copy(alpha = 0.68f),
    dockBackgroundBottom = Color(0xFFEBF3FC).copy(alpha = 0.56f),
    activePillFill = Color(0xFF14181F),
    orbPrimary = Color(0xFF7DD3FC).copy(alpha = 0.28f),
    orbSecondary = Color(0xFFC4B5FD).copy(alpha = 0.22f),
    orbTertiary = Color(0xFF99F6E4).copy(alpha = 0.20f)
)

private val PaperLightTokens = LiquidGlassTokens(
    isDark = false,
    themeStyle = "PAPER",
    glassFillTop = Color(0xFFFFFFFF).copy(alpha = 0.78f),
    glassFillBottom = Color(0xFFFAF8F3).copy(alpha = 0.64f),
    glassFillElevated = Color(0xFFFFFFFF).copy(alpha = 0.88f),
    specularBorderTopLeft = Color.White.copy(alpha = 0.96f),
    specularBorderMid = Color.White.copy(alpha = 0.60f),
    specularBorderBottomRight = Color(0xFFDCD6C9).copy(alpha = 0.60f),
    innerSheenTop = Color.White.copy(alpha = 0.36f),
    dockBackgroundTop = Color(0xFFFFFFFF).copy(alpha = 0.70f),
    dockBackgroundBottom = Color(0xFFF5F2EC).copy(alpha = 0.58f),
    activePillFill = Color(0xFF14181F),
    orbPrimary = Color(0xFFBFDBFE).copy(alpha = 0.26f),
    orbSecondary = Color(0xFFE9D5FF).copy(alpha = 0.18f),
    orbTertiary = Color(0xFFFDE68A).copy(alpha = 0.20f)
)

val LocalLiquidGlass = staticCompositionLocalOf { SilverGlassTokens }
val LocalAnimationsEnabled = staticCompositionLocalOf { true }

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

private val TelefySilverLightColorScheme = lightColorScheme(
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

private val TelefyPaperLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = Color(0xFF5D5C57),
    onSecondary = Color.White,
    secondaryContainer = PaperSurfaceVariant,
    onSecondaryContainer = Color(0xFF14181F),
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    background = PaperBackground,
    onBackground = Color(0xFF14181F),
    surface = PaperSurface,
    onSurface = Color(0xFF14181F),
    surfaceVariant = PaperSurfaceVariant,
    onSurfaceVariant = Color(0xFF6A6962),
    surfaceContainerLow = Color(0xFFF7F6F2),
    surfaceContainer = PaperSurface,
    surfaceContainerHigh = Color(0xFFECEAE3),
    outline = PaperOutline,
    outlineVariant = PaperDivider,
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
    themeStyle: String = "PAPER",
    dynamicColors: Boolean = false,
    animationsEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val useDynamic = dynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colorScheme = when {
        useDynamic && darkTheme -> dynamicDarkColorScheme(context)
        useDynamic -> dynamicLightColorScheme(context)
        darkTheme -> TelefyDarkColorScheme
        themeStyle == "PAPER" -> TelefyPaperLightColorScheme
        else -> TelefySilverLightColorScheme
    }
    val glassTokens = when {
        darkTheme -> DarkGlassTokens
        themeStyle == "PAPER" -> PaperLightTokens
        else -> SilverGlassTokens
    }

    CompositionLocalProvider(
        LocalLiquidGlass provides glassTokens,
        LocalAnimationsEnabled provides animationsEnabled
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TelefyTypography,
            shapes = TelefyShapes,
            content = content
        )
    }
}
