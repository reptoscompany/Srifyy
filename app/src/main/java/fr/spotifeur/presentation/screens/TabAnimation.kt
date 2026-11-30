package fr.spotifeur.presentation.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import fr.spotifeur.ui.glass.GlassMotionSpecs
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.glass.LocalGlassMotion

@Composable
fun TabAnimation(
    modifier: Modifier = Modifier,
    index: Int,
    selectedColor: Color = MaterialTheme.colorScheme.primary,
    onSelectedColor: Color = MaterialTheme.colorScheme.onPrimary,
    unselectedColor: Color = MaterialTheme.colorScheme.surface,
    onUnselectedColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
    title: String,
    selectedIndex: Int,
    onClick: () -> Unit,
    transformOrigin: TransformOrigin = TransformOrigin.Center,
    useGlass: Boolean = false,
    content: @Composable () -> Unit
) {
    val hapticFeedback = LocalHapticFeedback.current
    val motion = LocalGlassMotion.current
    val isSelected = index == selectedIndex

    val targetSelectedColor = if (useGlass) GlassTokens.FillAccent else selectedColor
    val targetOnSelectedColor = if (useGlass) GlassTokens.TextPrimary else onSelectedColor
    val targetUnselectedColor = if (useGlass) GlassTokens.FillSubtle else unselectedColor
    val targetOnUnselectedColor = if (useGlass) GlassTokens.TextSecondary else onUnselectedColor

    val colorSpec = motion.spec(GlassMotionSpecs.FastColor)
    val backgroundColor by animateColorAsState(
        targetValue = if (isSelected) targetSelectedColor else targetUnselectedColor,
        animationSpec = colorSpec,
        label = "Tab Background Color"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) targetOnSelectedColor else targetOnUnselectedColor,
        animationSpec = colorSpec,
        label = "Tab Content Color"
    )
    val scale by animateFloatAsState(
        targetValue = if (isSelected && !motion.reducedMotion) 1.02f else 1f,
        animationSpec = motion.spec(GlassMotionSpecs.PressScale),
        label = "TabScale",
    )

    Tab(
        modifier = modifier
            .padding(all = 5.dp)
            .then(
                if (scale != 1f) {
                    Modifier.graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        this.transformOrigin = transformOrigin
                    }
                } else {
                    Modifier
                }
            )
            .clip(CircleShape)
            .background(
                color = backgroundColor,
                shape = CircleShape
            )
            .then(
                if (useGlass) {
                    Modifier.border(
                        width = if (isSelected) 1.dp else 0.75.dp,
                        brush = if (isSelected) GlassTokens.VioletBorderBrush else GlassTokens.SubtleBorderBrush,
                        shape = CircleShape
                    )
                } else {
                    Modifier
                }
            ),
        selected = isSelected,
        text = content,
        onClick = {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        selectedContentColor = contentColor,
        unselectedContentColor = contentColor
    )
}
