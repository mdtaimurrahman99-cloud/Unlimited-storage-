package com.example.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Full-screen Liquid Glass canvas with soft iridescent ambient orbs cached via
 * [drawWithCache] so frosted cards and the floating draggable dock refract depth
 * smoothly at high refresh rates in Light & Dark modes with zero frame jank.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalLiquidGlass.current
    val baseBrush = remember(glass.isDark, glass.themeStyle) {
        when {
            glass.isDark -> Brush.verticalGradient(
                colors = listOf(Color(0xFF0C121C), Color(0xFF090D15), Color(0xFF0E1420))
            )
            glass.themeStyle == "PAPER" -> Brush.verticalGradient(
                colors = listOf(Color(0xFFF6F4EE), Color(0xFFECE9E2), Color(0xFFE5E1D8))
            )
            else -> Brush.verticalGradient(
                colors = listOf(Color(0xFFE7F0FA), Color(0xFFDEE8F4), Color(0xFFD5E1F0))
            )
        }
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBrush)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val orb1Center = Offset(w * 0.14f, h * 0.10f)
                val orb1Radius = w * 0.78f
                val orb1Brush = Brush.radialGradient(
                    colors = listOf(glass.orbPrimary, Color.Transparent),
                    center = orb1Center,
                    radius = orb1Radius
                )
                val orb2Center = Offset(w * 0.88f, h * 0.34f)
                val orb2Radius = w * 0.72f
                val orb2Brush = Brush.radialGradient(
                    colors = listOf(glass.orbSecondary, Color.Transparent),
                    center = orb2Center,
                    radius = orb2Radius
                )
                val orb3Center = Offset(w * 0.28f, h * 0.86f)
                val orb3Radius = w * 0.82f
                val orb3Brush = Brush.radialGradient(
                    colors = listOf(glass.orbTertiary, Color.Transparent),
                    center = orb3Center,
                    radius = orb3Radius
                )
                onDrawBehind {
                    drawCircle(brush = orb1Brush, center = orb1Center, radius = orb1Radius)
                    drawCircle(brush = orb2Brush, center = orb2Center, radius = orb2Radius)
                    drawCircle(brush = orb3Brush, center = orb3Center, radius = orb3Radius)
                }
            },
        content = content
    )
}

/**
 * Translucent Liquid Glass card container with specular gradient rim and cached top sheen.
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
 * and cached top-edge sheen — zero Brush allocations during scroll or animation frames.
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
    val fillBrush = remember(glass.glassFillElevated, glass.glassFillTop, glass.glassFillBottom, elevated) {
        if (elevated) {
            Brush.verticalGradient(
                colors = listOf(glass.glassFillElevated, glass.glassFillTop)
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(glass.glassFillTop, glass.glassFillBottom)
            )
        }
    }
    val borderBrush = remember(
        glass.specularBorderTopLeft,
        glass.specularBorderMid,
        glass.specularBorderBottomRight,
        isSelected,
        selectedBorderColor
    ) {
        if (isSelected && selectedBorderColor != null) {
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
    }
    val sheenColor = glass.innerSheenTop

    return this
        .clip(shape)
        .background(brush = fillBrush, shape = shape)
        .drawWithCache {
            val sheenBrush = Brush.verticalGradient(
                colors = listOf(sheenColor, Color.Transparent),
                startY = 0f,
                endY = (size.height * 0.36f).coerceAtLeast(1f)
            )
            onDrawWithContent {
                drawContent()
                drawRect(brush = sheenBrush)
            }
        }
        .border(
            width = if (isSelected) 1.5.dp else borderWidth,
            brush = borderBrush,
            shape = shape
        )
}

/**
 * Lightweight Liquid Glass pill/chip modifier without an extra drawWithContent pass,
 * ideal for dense scrollable filter chips, action pills, and media controls.
 */
@Composable
fun Modifier.liquidGlassPill(
    shape: Shape = RoundedCornerShape(50),
    isSelected: Boolean = false,
    accentColor: Color? = null,
    borderWidth: Dp = 1.dp
): Modifier {
    val glass = LocalLiquidGlass.current
    val fillBrush = remember(glass.glassFillElevated, glass.glassFillTop, glass.glassFillBottom, isSelected, accentColor) {
        when {
            isSelected && accentColor != null -> Brush.verticalGradient(
                colors = listOf(accentColor.copy(alpha = 0.94f), accentColor.copy(alpha = 0.80f))
            )
            else -> Brush.verticalGradient(
                colors = listOf(glass.glassFillElevated, glass.glassFillBottom)
            )
        }
    }
    val borderBrush = remember(glass.specularBorderTopLeft, glass.specularBorderBottomRight, isSelected, accentColor) {
        when {
            isSelected && accentColor != null -> Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = 0.55f), accentColor.copy(alpha = 0.7f))
            )
            else -> Brush.linearGradient(
                colors = listOf(glass.specularBorderTopLeft, glass.specularBorderBottomRight)
            )
        }
    }
    return this
        .clip(shape)
        .background(brush = fillBrush, shape = shape)
        .border(width = borderWidth, brush = borderBrush, shape = shape)
}
