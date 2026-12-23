package com.example.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Full-screen Liquid Glass canvas with soft iridescent ambient orbs so frosted
 * cards and the floating draggable dock refract depth cleanly in Light & Dark modes.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalLiquidGlass.current
    val baseBrush = when {
        glass.isDark -> Brush.verticalGradient(
            colors = listOf(Color(0xFF0E131B), Color(0xFF0A0D14), Color(0xFF0D1119))
        )
        glass.themeStyle == "PAPER" -> Brush.verticalGradient(
            colors = listOf(Color(0xFFF6F5F1), Color(0xFFECEAE4), Color(0xFFE7E4DC))
        )
        else -> Brush.verticalGradient(
            colors = listOf(Color(0xFFEAF1F8), Color(0xFFE1E9F4), Color(0xFFD8E3F0))
        )
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBrush)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glass.orbPrimary, Color.Transparent),
                    center = Offset(w * 0.14f, h * 0.12f),
                    radius = w * 0.72f
                ),
                center = Offset(w * 0.14f, h * 0.12f),
                radius = w * 0.72f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glass.orbSecondary, Color.Transparent),
                    center = Offset(w * 0.88f, h * 0.36f),
                    radius = w * 0.68f
                ),
                center = Offset(w * 0.88f, h * 0.36f),
                radius = w * 0.68f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glass.orbTertiary, Color.Transparent),
                    center = Offset(w * 0.32f, h * 0.88f),
                    radius = w * 0.78f
                ),
                center = Offset(w * 0.32f, h * 0.88f),
                radius = w * 0.78f
            )
        }
        content()
    }
}

/**
 * Translucent Liquid Glass card container with specular gradient rim and subtle top sheen.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    elevated: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.liquidGlass(
            shape = shape,
            elevated = elevated
        ),
        content = content
    )
}

/**
 * Liquid Glass surface modifier: layered translucent fill, specular diagonal border,
 * and delicate inner top-edge sheen.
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
    val fillBrush = if (elevated) {
        Brush.verticalGradient(
            colors = listOf(glass.glassFillElevated, glass.glassFillTop)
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
                selectedBorderColor.copy(alpha = 0.6f)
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
        .drawWithContent {
            drawContent()
            // Subtle top specular inner sheen
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(glass.innerSheenTop, Color.Transparent),
                    startY = 0f,
                    endY = size.height * 0.36f
                )
            )
        }
        .border(
            width = if (isSelected) 1.5.dp else borderWidth,
            brush = borderBrush,
            shape = shape
        )
}
