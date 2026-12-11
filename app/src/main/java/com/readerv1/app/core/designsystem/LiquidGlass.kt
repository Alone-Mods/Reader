package com.readerv1.app.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Applies the signature READERv1 iOS-style liquid glass effect without inner shadow artifacts:
 * - Real-time backdrop blur when [hazeState] is provided (floating overlays)
 * - Clean obsidian surface + 1px specular gradient border for static cards
 */
@Composable
fun Modifier.liquidGlass(
    hazeState: HazeState? = null,
    shape: Shape = RoundedCornerShape(24.dp),
    glowElevation: Dp = 0.dp,
    tintAlpha: Float = 0.62f,
): Modifier {
    val config = LocalGlassConfig.current
    val palette = LocalThemePalette.current
    val effectiveIntensity = config.intensity.coerceIn(0f, 1f)
    val glowBoost = if (config.glowEnabled && glowElevation > 0.dp) 0.14f else 0f

    val specularBorder = Brush.verticalGradient(
        colors = listOf(
            palette.accent.copy(alpha = (0.24f + glowBoost) * (0.45f + 0.55f * effectiveIntensity)),
            Color.White.copy(alpha = 0.06f),
            palette.accent.copy(alpha = 0.12f + glowBoost * 0.4f),
        )
    )

    val clipped = this.clip(shape)

    val surfaceModifier = if (hazeState != null && effectiveIntensity > 0.05f) {
        clipped.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = palette.background,
                tint = HazeTint(palette.cardSurface.copy(alpha = tintAlpha)),
                blurRadius = (18.dp * effectiveIntensity),
                noiseFactor = 0.02f,
            )
        )
    } else {
        clipped.background(palette.cardSurface.copy(alpha = 0.92f))
    }

    return surfaceModifier
        .background(
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = (0.05f + glowBoost * 0.2f) * effectiveIntensity),
                    Color.Transparent,
                )
            )
        )
        .border(
            width = 1.dp,
            brush = specularBorder,
            shape = shape,
        )
}
