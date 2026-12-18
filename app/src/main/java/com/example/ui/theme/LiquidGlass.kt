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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Full-screen ambient mesh/aurora canvas that provides luminous depth behind translucent
 * Apple Liquid Glass surfaces.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalLiquidGlass.current
    val baseColor = if (glass.isDark) DarkBackground else LightBackground

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseColor)
            .drawBehind {
                // Top-left cyan/sky orb
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.orbPrimary, Color.Transparent),
                        center = Offset(size.width * 0.16f, size.height * 0.12f),
                        radius = size.maxDimension * 0.55f
                    ),
                    radius = size.maxDimension * 0.55f,
                    center = Offset(size.width * 0.16f, size.height * 0.12f)
                )
                // Center-right indigo/lavender orb
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.orbSecondary, Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.36f),
                        radius = size.maxDimension * 0.52f
                    ),
                    radius = size.maxDimension * 0.52f,
                    center = Offset(size.width * 0.88f, size.height * 0.36f)
                )
                // Bottom-left mint/teal refraction orb
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.orbTertiary, Color.Transparent),
                        center = Offset(size.width * 0.28f, size.height * 0.86f),
                        radius = size.maxDimension * 0.48f
                    ),
                    radius = size.maxDimension * 0.48f,
                    center = Offset(size.width * 0.28f, size.height * 0.86f)
                )
            },
        content = content
    )
}

/**
 * Apple Liquid Glass modifier with translucent frosted fill, subtle top specular sheen,
 * and beveled top-left-to-bottom-right refraction border.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(22.dp),
    elevated: Boolean = false,
    isSelected: Boolean = false,
    selectedBorderColor: Color? = null,
    borderWidth: Dp = 1.dp
): Modifier {
    val glass = LocalLiquidGlass.current
    val fillBrush = if (elevated) {
        Brush.verticalGradient(
            colors = listOf(glass.glassFillElevated, glass.glassFillBottom)
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(glass.glassFillTop, glass.glassFillBottom)
        )
    }
    val borderBrush = if (isSelected && selectedBorderColor != null) {
        Brush.linearGradient(
            colors = listOf(
                selectedBorderColor.copy(alpha = 0.95f),
                selectedBorderColor.copy(alpha = 0.55f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                glass.specularBorderTopLeft,
                glass.specularBorderMid,
                glass.specularBorderBottomRight
            )
        )
    }

    return this
        .clip(shape)
        .background(brush = fillBrush, shape = shape)
        .drawBehind {
            // Subtle top specular highlight band
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(glass.innerSheenTop, Color.Transparent),
                    startY = 0f,
                    endY = size.height * 0.35f
                )
            )
        }
        .border(
            width = if (isSelected) 1.5.dp else borderWidth,
            brush = borderBrush,
            shape = shape
        )
}
