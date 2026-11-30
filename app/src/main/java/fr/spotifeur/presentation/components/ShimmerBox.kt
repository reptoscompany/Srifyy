package fr.spotifeur.presentation.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.withTransform
import fr.spotifeur.ui.glass.LocalGlassMotion

@Composable
fun ShimmerBox(modifier: Modifier = Modifier) {
    val baseColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlightColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val motion = LocalGlassMotion.current
    if (motion.reducedMotion) {
        Box(modifier = modifier.background(baseColor))
        return
    }

    val brush = remember(baseColor, highlightColor) {
        Brush.linearGradient(
            colors = listOf(baseColor, highlightColor, baseColor),
            start = Offset.Zero,
            end = Offset(400f, 400f),
            tileMode = TileMode.Clamp,
        )
    }

    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, delayMillis = 200, easing = LinearEasing),
        ),
        label = "shimmerTranslate"
    )

    Box(
        modifier = modifier
            .clipToBounds()
            .drawBehind {
                drawRect(baseColor)
                val shift = progress * (size.width + size.height)
                withTransform({ translate(left = shift, top = shift * 0.35f) }) {
                    drawRect(brush = brush)
                }
            }
    )
}