package com.kova.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/**
 * Liquid-glass surface: a translucent frosted fill with a hairline gradient
 * border that catches light along its top edge. Pair with [AmbientBackdrop]
 * for the full frosted look (the blurred blobs behind read through the
 * translucent fill).
 */
@Composable
fun Modifier.liquidGlass(shape: Shape = RoundedCornerShape(20.dp)): Modifier {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val fill = if (isDark) {
        Color.White.copy(alpha = 0.07f)
    } else {
        Color.White.copy(alpha = 0.55f)
    }
    val edge = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isDark) 0.30f else 0.80f),
            Color.White.copy(alpha = if (isDark) 0.06f else 0.20f)
        )
    )
    return this
        .clip(shape)
        .background(fill, shape)
        .border(BorderStroke(1.dp, edge), shape)
}

/**
 * Ambient liquid backdrop: three huge, slow-drifting color blobs, heavily
 * blurred. Surfaces layered on top with [liquidGlass] inherit the frosted
 * glass feel. On Android < 12 the blur is skipped and the blobs render as
 * soft pastel fields, which still reads as glass.
 */
@Composable
fun AmbientBackdrop(modifier: Modifier = Modifier, intensity: Float = 1f) {
    val transition = rememberInfiniteTransition(label = "ambient")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambientDrift"
    )
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val baseAlpha = if (isDark) 0.30f else 0.22f
    val accentColor = MaterialTheme.colorScheme.primary

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .blur(80.dp)
    ) {
        drawBlob(
            center = Offset(
                size.width * (0.18f + 0.10f * drift),
                size.height * (0.22f + 0.06f * drift)
            ),
            radius = size.minDimension * 0.42f,
            color = accentColor.copy(alpha = baseAlpha * intensity)
        )
        drawBlob(
            center = Offset(
                size.width * (0.86f - 0.08f * drift),
                size.height * (0.38f + 0.10f * drift)
            ),
            radius = size.minDimension * 0.34f,
            color = Color(0xFF64D2FF).copy(alpha = baseAlpha * 0.8f * intensity)
        )
        drawBlob(
            center = Offset(
                size.width * (0.42f + 0.12f * drift),
                size.height * (0.92f - 0.08f * drift)
            ),
            radius = size.minDimension * 0.40f,
            color = Color(0xFFFF8FB1).copy(alpha = baseAlpha * 0.7f * intensity)
        )
    }
}

private fun DrawScope.drawBlob(center: Offset, radius: Float, color: Color) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color, Color.Transparent),
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center
    )
}
