package fr.spotifeur.presentation.components.scoped

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.spotifeur.ui.glass.GlassMotionDurations
import fr.spotifeur.ui.glass.GlassMotionSpecs
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.glass.GlassTypography
import fr.spotifeur.ui.glass.LocalGlassMotion

// En un nuevo archivo o junto a PlayerInternalNavigationItemsRow.kt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RowScope.CustomNavigationBarItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    selectedIcon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compactMode: Boolean = false,
    label: @Composable (() -> Unit)? = null,
    contentDescription: String? = null,
    alwaysShowLabel: Boolean = true,
    selectedIconColor: Color = GlassTokens.VioletHighlight,
    unselectedIconColor: Color = GlassTokens.TextSecondary.copy(alpha = 0.80f),
    selectedTextColor: Color = GlassTokens.TextPrimary,
    unselectedTextColor: Color = GlassTokens.TextSecondary.copy(alpha = 0.80f),
    indicatorColor: Color = GlassTokens.FillAccent,
    showIndicator: Boolean = true,
    onIndicatorSlotPlaced: ((LayoutCoordinates) -> Unit)? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
) {
    val motion = LocalGlassMotion.current
    val colorSpec = motion.spec(GlassMotionSpecs.FastColor)
    val iconColor by animateColorAsState(
        targetValue = if (selected) selectedIconColor else unselectedIconColor,
        animationSpec = colorSpec,
        label = "iconColor"
    )

    val textColor by animateColorAsState(
        targetValue = if (selected) selectedTextColor else unselectedTextColor,
        animationSpec = colorSpec,
        label = "textColor"
    )

    val iconScale by animateFloatAsState(
        targetValue = if (selected && !motion.reducedMotion) 1.06f else 1f,
        animationSpec = motion.spec(GlassMotionSpecs.StandardSpring),
        label = "iconScale"
    )

    // Determinar si mostrar la etiqueta
    val showLabel = label != null && (alwaysShowLabel || selected)
    val indicatorWidth = 64.dp
    val indicatorHeight = 32.dp
    val iconWidth = 48.dp
    val iconHeight = 24.dp
    val indicatorPadding = 4.dp
    val indicatorShape = RoundedCornerShape(16.dp)
    val iconShape = RoundedCornerShape(12.dp)

    // Layout principal
    Column(
        modifier = modifier
            .weight(1f)
            .fillMaxHeight()
            .clickable(
                onClick = onClick,
                enabled = enabled,
                role = Role.Tab,
                interactionSource = interactionSource,
                indication = null //ripple(bounded = true, radius = 24.dp) // Ripple contenido
            )
            .semantics {
                 if (contentDescription != null) {
                     this.contentDescription = contentDescription
                 }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Container para el ícono con indicador
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(indicatorWidth, indicatorHeight)
                .then(
                    if (onIndicatorSlotPlaced != null) Modifier.onPlaced(onIndicatorSlotPlaced)
                    else Modifier
                )
        ) {
            if (showIndicator) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = selected,
                    enter = fadeIn(animationSpec = motion.spec(GlassMotionSpecs.VeryFastFloat)) +
                        scaleIn(animationSpec = motion.spec(GlassMotionSpecs.StandardSpring)),
                    exit = fadeOut(animationSpec = motion.spec(GlassMotionSpecs.VeryFastFloat)) +
                        scaleOut(animationSpec = motion.spec(GlassMotionSpecs.FastExitFloat)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = indicatorPadding)
                            .clip(CircleShape)
                            .background(indicatorColor)
                            .background(GlassTokens.SpecularSheenBrush)
                            .border(0.85.dp, GlassTokens.VioletBorderBrush, CircleShape)
                    )
                }
            }

            // Área clicable del ícono (más pequeña que el container)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(iconWidth, iconHeight)
                    .clip(iconShape)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }

            ) {
                // Ícono
                CompositionLocalProvider(LocalContentColor provides iconColor) {
                    Box(
                        modifier = Modifier.clearAndSetSemantics {
                            if (showLabel) {
                                // La semántica se maneja en el nivel superior
                            }
                        }
                    ) {
                        if (selected) selectedIcon() else icon()
                    }
                }
            }
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = showLabel,
            enter = fadeIn(animationSpec = motion.transitionTween(GlassMotionDurations.Fast)),
            exit = fadeOut(animationSpec = motion.spec(GlassMotionSpecs.FastExitFloat)),
        ) {
            Box(
                modifier = Modifier.padding(top = 5.dp)
            ) {
                ProvideTextStyle(
                    value = GlassTypography.chipLabel.copy(
                        color = textColor,
                        fontSize = 12.5.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    )
                ) {
                    label?.invoke()
                }
            }
        }
    }
}
