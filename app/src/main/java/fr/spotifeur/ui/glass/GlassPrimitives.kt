package fr.spotifeur.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val BackdropVerticalBrush = Brush.verticalGradient(
    0.0f to GlassTokens.CanvasObsidian,
    0.45f to GlassTokens.CanvasBlack,
    1.0f to GlassTokens.CanvasBlack,
)

private val BackdropPrimaryAuraBrush = Brush.radialGradient(
    colors = listOf(
        GlassTokens.AuraPrimary.copy(alpha = 0.28f),
        Color(0xFF1F0E3D).copy(alpha = 0.14f),
        Color.Transparent,
    ),
    center = Offset(180f, 120f),
    radius = 900f,
)

private val BackdropSecondaryAuraBrush = Brush.radialGradient(
    colors = listOf(
        GlassTokens.AuraSecondary.copy(alpha = 0.20f),
        Color.Transparent,
    ),
    center = Offset(980f, 540f),
    radius = 780f,
)

/**
 * Full-screen deep obsidian canvas with ambient SRIFYY violet radial lighting.
 * Uses zero live blur passes for crisp 60fps scrolling performance.
 */
@Composable
fun GlassBackdrop(
    modifier: Modifier = Modifier,
    showAura: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(GlassTokens.CanvasBlack)
                drawRect(BackdropVerticalBrush)
                if (showAura) {
                    drawRect(BackdropPrimaryAuraBrush)
                    drawRect(BackdropSecondaryAuraBrush)
                }
            },
        content = content,
    )
}

/**
 * Core Liquid Glass container with specular hairline rim, translucent fill (blur-aware fallback),
 * delicate reflection sheen, and optional animated tonal transitions.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = GlassShapes.md,
    tier: GlassTier = GlassTier.Standard,
    containerColor: Color? = null,
    borderWidth: Dp = 1.dp,
    borderBrush: Brush = GlassTokens.borderFor(tier),
    includeSheen: Boolean = true,
    contentColor: Color = GlassTokens.TextPrimary,
    animateFill: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val blurEnabled = rememberGlassBlurEnabled()
    val targetFill = containerColor ?: GlassTokens.fillFor(tier, blurEnabled)
    val resolvedFill = if (animateFill) {
        val motion = LocalGlassMotion.current
        animateColorAsState(
            targetValue = targetFill,
            animationSpec = motion.spec(GlassMotionSpecs.FastColor),
            label = "glassSurfaceFill",
        ).value
    } else {
        targetFill
    }
    Box(
        modifier = modifier
            .clip(shape)
            .drawBehind {
                drawRect(resolvedFill)
                if (includeSheen) {
                    drawRect(GlassTokens.SpecularSheenBrush)
                }
            }
            .border(width = borderWidth, brush = borderBrush, shape = shape),
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

@Composable
fun Modifier.glassPressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
): Modifier = glassPressFeedback(
    interactionSource = interactionSource,
    enabled = enabled,
    disabledAlpha = 1f,
)

@Composable
private fun Modifier.glassPressFeedback(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    disabledAlpha: Float = 0.45f,
    highlightAlphaOnPress: Float = 0.06f,
): Modifier {
    val motion = LocalGlassMotion.current
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = motion.pressScaleTarget(enabled && pressed),
        animationSpec = motion.spec(GlassMotionSpecs.PressScale),
        label = "glassPressScale",
    )
    val contentAlpha = if (enabled) 1f else disabledAlpha
    val pressDenominator = (1f - GlassMotionSpecs.PressScaleTarget).coerceAtLeast(0.001f)
    val glowAlpha = if (!motion.reducedMotion && highlightAlphaOnPress > 0f && scale < 0.999f) {
        (((1f - scale) / pressDenominator).coerceIn(0f, 1f)) * highlightAlphaOnPress
    } else {
        0f
    }
    return this
        .then(
            if (scale != 1f || contentAlpha != 1f) {
                Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    alpha = contentAlpha
                }
            } else {
                Modifier
            }
        )
        .then(
            if (glowAlpha > 0.001f) {
                Modifier.drawWithContent {
                    drawContent()
                    drawRect(Color.White.copy(alpha = glowAlpha))
                }
            } else {
                Modifier
            }
        )
}

/**
 * Interactive Liquid Glass card supporting tap and optional long-press actions without any
 * per-item live blur overhead inside scrolling lists.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    shape: Shape = GlassShapes.md,
    tier: GlassTier = GlassTier.Standard,
    containerColor: Color? = null,
    borderWidth: Dp = 1.dp,
    borderBrush: Brush = GlassTokens.borderFor(tier),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    onClickLabel: String? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    GlassSurface(
        modifier = modifier
            .glassPressFeedback(interactionSource, enabled = enabled, disabledAlpha = 0.5f, highlightAlphaOnPress = 0.05f)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClickLabel = onClickLabel,
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        shape = shape,
        tier = tier,
        containerColor = containerColor,
        borderWidth = borderWidth,
        borderBrush = borderBrush,
        animateFill = false,
    ) {
        Box(Modifier.padding(contentPadding), content = content)
    }
}

/**
 * Primary high-contrast Liquid Glass button for featured actions and confirmations.
 */
@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = GlassShapes.pill,
    brush: Brush = GlassTokens.PrimaryButtonBrush,
    contentColor: Color = GlassTokens.TextOnAccent,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 46.dp)
            .glassPressFeedback(interactionSource, enabled = enabled, disabledAlpha = 0.45f, highlightAlphaOnPress = 0.08f)
            .clip(shape)
            .background(brush)
            .border(0.75.dp, Color.White.copy(alpha = 0.55f), shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            ProvideTextStyle(GlassTypography.buttonLabel.copy(color = contentColor)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = content,
                )
            }
        }
    }
}

/**
 * Violet-tinted translucent glass button for secondary prominent actions.
 */
@Composable
fun GlassTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = GlassShapes.pill,
    containerColor: Color? = null,
    borderBrush: Brush = GlassTokens.VioletBorderBrush,
    contentColor: Color = GlassTokens.TextPrimary,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    GlassSurface(
        modifier = modifier
            .defaultMinSize(minHeight = 42.dp)
            .glassPressFeedback(interactionSource, enabled = enabled, disabledAlpha = 0.45f)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        shape = shape,
        tier = GlassTier.Accent,
        containerColor = containerColor,
        borderBrush = borderBrush,
        contentColor = contentColor,
        animateFill = true,
    ) {
        ProvideTextStyle(GlassTypography.buttonLabel.copy(color = contentColor)) {
            Row(
                modifier = Modifier.padding(contentPadding).align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

/**
 * Subtle transparent glass pill button framed by a crisp specular hairline border.
 */
@Composable
fun GlassOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = GlassShapes.pill,
    borderBrush: Brush = GlassTokens.SpecularBorderBrush,
    contentColor: Color = GlassTokens.TextPrimary,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    GlassSurface(
        modifier = modifier
            .defaultMinSize(minHeight = 42.dp)
            .glassPressFeedback(interactionSource, enabled = enabled, disabledAlpha = 0.45f)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        shape = shape,
        tier = GlassTier.Subtle,
        borderBrush = borderBrush,
        contentColor = contentColor,
        animateFill = true,
    ) {
        ProvideTextStyle(GlassTypography.buttonLabel.copy(color = contentColor)) {
            Row(
                modifier = Modifier.padding(contentPadding).align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

/**
 * Circular Liquid Glass icon button preserving accessibility semantics and touch target size.
 */
@Composable
fun GlassCircleIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    enabled: Boolean = true,
    tier: GlassTier = GlassTier.Pill,
    containerColor: Color? = null,
    borderBrush: Brush = GlassTokens.borderFor(tier),
    contentColor: Color = GlassTokens.TextPrimary,
    icon: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    GlassSurface(
        modifier = modifier
            .size(size)
            .glassPressFeedback(interactionSource, enabled = enabled, disabledAlpha = 0.45f)
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClickLabel = contentDescription,
                role = Role.Button,
                onClick = onClick,
            ),
        shape = GlassShapes.pill,
        tier = tier,
        containerColor = containerColor,
        borderBrush = borderBrush,
        contentColor = contentColor,
        animateFill = true,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            icon()
        }
    }
}
