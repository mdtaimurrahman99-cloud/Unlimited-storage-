package com.example.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Full-screen Telefy frost canvas: soft cool-white radial-vertical wash in light mode
 * and deep graphite charcoal in dark mode.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalLiquidGlass.current
    val brush = when {
        glass.isDark -> Brush.verticalGradient(
            colors = listOf(Color(0xFF11151C), Color(0xFF0B0E13))
        )
        glass.themeStyle == "PAPER" -> Brush.verticalGradient(
            colors = listOf(PaperTop, PaperBackground, PaperBottom)
        )
        else -> Brush.verticalGradient(
            colors = listOf(LightFrostTop, Color(0xFFE7EDF3), LightFrostBottom)
        )
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(brush),
        content = content
    )
}

/**
 * Crisp white rounded card modifier matching the Telefy minimalist style.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(26.dp),
    elevated: Boolean = false,
    isSelected: Boolean = false,
    selectedBorderColor: Color? = null,
    borderWidth: Dp = 1.dp
): Modifier {
    val glass = LocalLiquidGlass.current
    val fillColor = if (elevated) glass.glassFillElevated else glass.glassFillTop
    val strokeColor = if (isSelected && selectedBorderColor != null) {
        selectedBorderColor.copy(alpha = 0.9f)
    } else {
        glass.specularBorderMid.copy(alpha = if (glass.isDark) 0.9f else 0.7f)
    }

    return this
        .clip(shape)
        .background(color = fillColor, shape = shape)
        .border(
            width = if (isSelected) 1.5.dp else borderWidth,
            color = strokeColor,
            shape = shape
        )
}
