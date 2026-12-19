package com.example.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Clean full-screen Google Photos Material 3 canvas (pure crisp white in light mode,
 * deep obsidian charcoal in dark mode) for edge-to-edge photos and crisp card contrast.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        content = content
    )
}

/**
 * Refined Google Photos Material 3 tonal container modifier: crisp rounded box,
 * clean solid tonal surface, and subtle hairline border for elevated legibility.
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
    val fillColor = when {
        isSelected && selectedBorderColor != null ->
            if (elevated) glass.glassFillElevated else glass.glassFillTop
        elevated -> glass.glassFillElevated
        else -> glass.glassFillTop
    }
    val strokeColor = if (isSelected && selectedBorderColor != null) {
        selectedBorderColor.copy(alpha = 0.85f)
    } else {
        glass.specularBorderMid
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
