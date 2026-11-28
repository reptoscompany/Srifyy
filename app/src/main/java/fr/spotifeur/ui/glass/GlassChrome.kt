package fr.spotifeur.ui.glass

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Icon
import fr.spotifeur.ui.theme.GoogleSansRounded

/**
 * Translucent obsidian top header with status bar insets, soft gradient scrim, and optional
 * scrolled hairline divider.
 */
@Composable
fun GlassTopBar(
    modifier: Modifier = Modifier,
    height: Dp = 64.dp,
    isScrolled: Boolean = false,
    navigationIcon: (@Composable () -> Unit)? = null,
    title: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val blurEnabled = rememberGlassBlurEnabled()
    val topAlpha = if (isScrolled) if (blurEnabled) 0.88f else 0.96f else 0.72f
    val bottomAlpha = if (isScrolled) if (blurEnabled) 0.68f else 0.86f else 0.0f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0.0f to GlassTokens.CanvasBlack.copy(alpha = topAlpha),
                    0.75f to Color(0xFF0A0910).copy(alpha = bottomAlpha),
                    1.0f to Color.Transparent,
                )
            )
            .padding(top = statusBarTop, start = GlassSpacing.md, end = GlassSpacing.md)
            .height(height),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GlassSpacing.sm),
        ) {
            if (navigationIcon != null) {
                navigationIcon()
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                title()
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
        if (isScrolled) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(Color.White.copy(alpha = 0.14f))
            )
        }
    }
}

/**
 * Liquid Glass text input field with focus-aware violet rim and readable obsidian surface.
 */
@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    label: String? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 6,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    isError: Boolean = false,
    shape: Shape = GlassShapes.sm,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    textStyle: TextStyle = TextStyle(
        fontFamily = GoogleSansRounded,
        fontSize = 15.sp,
        fontWeight = FontWeight.Normal,
        color = GlassTokens.TextPrimary,
    ),
) {
    var focused by remember { mutableStateOf(false) }
    val motion = LocalGlassMotion.current
    val focusOverlayAlpha by animateFloatAsState(
        targetValue = if (focused && !isError) 1f else 0f,
        animationSpec = motion.spec(GlassMotionSpecs.FastFloat),
        label = "glassFieldFocusBorder",
    )
    val labelColor by animateColorAsState(
        targetValue = when {
            isError -> GlassTokens.TextError
            focused -> GlassTokens.VioletHighlight
            else -> GlassTokens.TextSecondary
        },
        animationSpec = motion.spec(GlassMotionSpecs.FastColor),
        label = "glassFieldLabelColor",
    )
    val borderBrush = if (isError) GlassTokens.ErrorBorderBrush else GlassTokens.SpecularBorderBrush

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = GlassTypography.chipLabel.copy(color = labelColor),
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 50.dp)
                .then(
                    if (focusOverlayAlpha > 0f) {
                        Modifier.border(
                            width = 1.dp,
                            brush = GlassTokens.VioletBorderBrush,
                            shape = shape,
                        )
                    } else {
                        Modifier
                    }
                ),
            shape = shape,
            tier = if (focused) GlassTier.Elevated else GlassTier.Standard,
            borderBrush = borderBrush,
            animateFill = true,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (leadingIcon != null) leadingIcon()
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(
                            text = placeholder,
                            style = textStyle.copy(color = GlassTokens.TextMuted),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focused = it.isFocused },
                        enabled = enabled,
                        readOnly = readOnly,
                        textStyle = textStyle.copy(
                            color = if (enabled) textStyle.color else GlassTokens.TextMuted,
                        ),
                        keyboardOptions = keyboardOptions,
                        keyboardActions = keyboardActions,
                        singleLine = singleLine,
                        maxLines = maxLines,
                        visualTransformation = visualTransformation,
                        cursorBrush = SolidColor(if (isError) GlassTokens.TextError else GlassTokens.VioletAccent),
                    )
                }
                if (trailingIcon != null) trailingIcon()
            }
        }
    }
}

/**
 * Centered Liquid Glass modal dialog replacing default opaque Material AlertDialogs.
 */
@Composable
fun GlassDialog(
    onDismissRequest: () -> Unit,
    title: String? = null,
    icon: (@Composable () -> Unit)? = null,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    properties: DialogProperties = DialogProperties(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val blurEnabled = rememberGlassBlurEnabled()
    val motion = LocalGlassMotion.current
    val visibleState = remember { MutableTransitionState(motion.reducedMotion).apply { targetState = true } }
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = properties,
    ) {
        AnimatedVisibility(
            visibleState = visibleState,
            enter = if (motion.reducedMotion) {
                EnterTransition.None
            } else {
                fadeIn(animationSpec = motion.spec(GlassMotionSpecs.FastFloat)) +
                    scaleIn(
                        initialScale = 0.94f,
                        animationSpec = motion.spec(GlassMotionSpecs.StandardFloat),
                    )
            },
            exit = ExitTransition.None,
        ) {
            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                shape = GlassShapes.xl,
                tier = GlassTier.Elevated,
                containerColor = if (blurEnabled) GlassTokens.FillDialog else GlassTokens.FillDialogFallback,
                borderBrush = GlassTokens.SpotlightBorderBrush,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(GlassSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(GlassSpacing.sm),
                ) {
                    if (icon != null || !title.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (icon != null) icon()
                            if (!title.isNullOrBlank()) {
                                Text(
                                    text = title,
                                    style = GlassTypography.sheetTitle,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(GlassSpacing.sm),
                        content = content,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = GlassSpacing.xs),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (dismissButton != null) {
                            dismissButton()
                            Spacer(Modifier.width(GlassSpacing.xs))
                        }
                        confirmButton()
                    }
                }
            }
        }
    }
}

/**
 * Liquid Glass modal bottom sheet with translucent obsidian styling and refined drag pill.
 */
@Suppress("DEPRECATION")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    title: String? = null,
    showDragHandle: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val blurEnabled = rememberGlassBlurEnabled()
    val motion = LocalGlassMotion.current
    val contentVisible = remember { MutableTransitionState(motion.reducedMotion).apply { targetState = true } }
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        modifier = modifier,
        shape = GlassShapes.sheetTop,
        containerColor = if (blurEnabled) GlassTokens.FillSheet else GlassTokens.FillSheetFallback,
        contentColor = GlassTokens.TextPrimary,
        scrimColor = GlassTokens.OverlayScrim,
        dragHandle = if (showDragHandle) {
            {
                Box(
                    modifier = Modifier
                        .padding(top = 12.dp, bottom = 8.dp)
                        .size(width = 38.dp, height = 4.dp)
                        .clip(GlassShapes.pill)
                        .background(Color.White.copy(alpha = 0.28f))
                )
            }
        } else {
            null
        },
    ) {
        AnimatedVisibility(
            visibleState = contentVisible,
            enter = if (motion.reducedMotion) {
                EnterTransition.None
            } else {
                fadeIn(animationSpec = motion.spec(GlassMotionSpecs.FastFloat))
            },
            exit = ExitTransition.None,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
            ) {
                if (!title.isNullOrBlank()) {
                    Text(
                        text = title,
                        style = GlassTypography.sheetTitle,
                        modifier = Modifier.padding(
                            start = GlassSpacing.lg,
                            end = GlassSpacing.lg,
                            top = GlassSpacing.xs,
                            bottom = GlassSpacing.sm,
                        ),
                    )
                }
                content()
            }
        }
    }
}

/**
 * Lightweight static Liquid Glass placeholder skeleton replacing flat Material grey shimmers
 * without adding extra animation passes.
 */
@Composable
fun GlassShimmerBox(
    modifier: Modifier = Modifier,
    shape: Shape = GlassShapes.sm,
) {
    GlassSurface(
        modifier = modifier,
        shape = shape,
        tier = GlassTier.Subtle,
        borderWidth = 0.75.dp,
        borderBrush = GlassTokens.SubtleBorderBrush,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.03f),
                            GlassTokens.VioletAccent.copy(alpha = 0.09f),
                            Color.White.copy(alpha = 0.02f),
                        )
                    )
                )
        )
    }
}

/**
 * Shared Liquid Glass empty/error state panel with optional icon and primary CTA.
 */
@Composable
fun GlassEmptyState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    isError: Boolean = false,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val blurEnabled = rememberGlassBlurEnabled()
    val motion = LocalGlassMotion.current
    val targetColor = when {
        isError && blurEnabled -> GlassTokens.FillError
        isError -> GlassTokens.FillErrorFallback
        else -> Color.Transparent
    }
    val containerColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = motion.spec(GlassMotionSpecs.FastColor),
        label = "glassEmptyStateContainer",
    )
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = GlassShapes.lg,
        tier = GlassTier.Standard,
        containerColor = if (isError) containerColor else null,
        borderBrush = if (isError) GlassTokens.ErrorBorderBrush else GlassTokens.SpecularBorderBrush,
    ) {
        Column(
            modifier = Modifier.padding(GlassSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(GlassSpacing.xs),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isError) GlassTokens.TextError else GlassTokens.VioletAccent,
                    modifier = Modifier.size(26.dp),
                )
            }
            Text(
                text = title,
                style = GlassTypography.sectionTitle,
                color = GlassTokens.TextPrimary,
            )
            Text(
                text = subtitle,
                style = GlassTypography.body,
                color = if (isError) GlassTokens.TextPrimary.copy(alpha = 0.88f) else GlassTokens.TextSecondary,
            )
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                Spacer(Modifier.height(GlassSpacing.xxs))
                GlassTonalButton(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}
