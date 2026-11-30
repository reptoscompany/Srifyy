package fr.spotifeur.presentation.components.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.spotifeur.R
import fr.spotifeur.data.preferences.AppSettings
import fr.spotifeur.playback.VisualizerRuntime
import fr.spotifeur.ui.glass.GlassMotionSpecs
import fr.spotifeur.ui.glass.GlassShapes
import fr.spotifeur.ui.glass.GlassTier
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.glass.GlassTypography
import fr.spotifeur.ui.glass.LocalGlassCapabilities
import fr.spotifeur.ui.glass.LocalGlassMotion
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Coordinates [VisualizerRuntime] subscription and the display-synced `withFrameNanos` sampling loop
 * for [FullPlayerContent], remaining completely idle when paused, collapsed, backgrounded, casting,
 * or disabled.
 */
@Composable
internal fun rememberActiveVisualizerController(
    enabled: Boolean,
    style: String,
    accent: String,
    artworkPrimary: Color,
    artworkSecondary: Color,
    allowRealtimeUpdates: Boolean,
    expansionFractionProvider: () -> Float,
    isPlayingProvider: () -> Boolean,
    showLyricsSheet: Boolean,
    runtime: VisualizerRuntime = VisualizerRuntime.shared,
): Pair<VisualizerCanvasState, VisualizerPalette> {
    val visualizerState = remember { VisualizerCanvasState() }
    val lifecycleOwner = LocalLifecycleOwner.current
    var lifecycleStarted by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            lifecycleStarted = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isCastActive by runtime.isCastActive.collectAsStateWithLifecycle()
    val motion = LocalGlassMotion.current
    val isExpandedEnough by remember(allowRealtimeUpdates, expansionFractionProvider) {
        derivedStateOf { allowRealtimeUpdates && expansionFractionProvider() > 0.08f }
    }
    val active = shouldActivateVisualizer(
        enabled = enabled,
        allowRealtimeUpdates = allowRealtimeUpdates,
        expansionFraction = if (isExpandedEnough) 1f else 0f,
        lifecycleStarted = lifecycleStarted,
        showLyricsSheet = showLyricsSheet,
        isCastActive = isCastActive,
    )

    DisposableEffect(runtime, active) {
        val subscription = if (active) runtime.subscribe() else null
        onDispose { subscription?.close() }
    }

    val latestStyle = rememberUpdatedState(style)
    val latestIsPlayingProvider = rememberUpdatedState(isPlayingProvider)
    val latestCastActive = rememberUpdatedState(isCastActive)
    val latestReducedMotion = rememberUpdatedState(motion.reducedMotion)

    LaunchedEffect(runtime, active) {
        if (!active) {
            visualizerState.resetImmediate()
            return@LaunchedEffect
        }
        while (isActive) {
            if (!latestIsPlayingProvider.value()) {
                var lastNs = 0L
                var decaying = true
                while (isActive && decaying && !latestIsPlayingProvider.value()) {
                    withFrameNanos { frameNs ->
                        val dt = if (lastNs == 0L) 1f / 60f else (frameNs - lastNs) / 1_000_000_000f
                        lastNs = frameNs
                        decaying = visualizerState.stepFrame(
                            runtime = runtime,
                            style = latestStyle.value,
                            isPlaying = false,
                            isCastActive = latestCastActive.value,
                            reducedMotion = latestReducedMotion.value,
                            dtSeconds = dt,
                            frameTimeNanos = frameNs,
                        )
                    }
                }
                if (!latestIsPlayingProvider.value()) {
                    snapshotFlow { latestIsPlayingProvider.value() }.first { it }
                }
            }

            var lastNs = 0L
            var lastDrawNs = 0L
            while (isActive && latestIsPlayingProvider.value()) {
                withFrameNanos { frameNs ->
                    val reduced = latestReducedMotion.value
                    if (reduced && lastDrawNs != 0L && (frameNs - lastDrawNs) < 66_000_000L) {
                        return@withFrameNanos
                    }
                    val dt = if (lastNs == 0L) 1f / 60f else (frameNs - lastNs) / 1_000_000_000f
                    lastNs = frameNs
                    lastDrawNs = frameNs
                    visualizerState.stepFrame(
                        runtime = runtime,
                        style = latestStyle.value,
                        isPlaying = true,
                        isCastActive = latestCastActive.value,
                        reducedMotion = reduced,
                        dtSeconds = dt,
                        frameTimeNanos = frameNs,
                    )
                }
            }
        }
    }

    val targetPalette = remember(accent, artworkPrimary, artworkSecondary) {
        resolveVisualizerPalette(accent, artworkPrimary, artworkSecondary)
    }
    val primaryColor by animateColorAsState(
        targetValue = targetPalette.primary,
        animationSpec = motion.spec(GlassMotionSpecs.StandardColor),
        label = "VisualizerPrimary",
    )
    val glowColor by animateColorAsState(
        targetValue = targetPalette.glow,
        animationSpec = motion.spec(GlassMotionSpecs.StandardColor),
        label = "VisualizerGlow",
    )
    val highlightColor by animateColorAsState(
        targetValue = targetPalette.highlight,
        animationSpec = motion.spec(GlassMotionSpecs.StandardColor),
        label = "VisualizerHighlight",
    )
    val ambientColor by animateColorAsState(
        targetValue = targetPalette.ambientTint,
        animationSpec = motion.spec(GlassMotionSpecs.StandardColor),
        label = "VisualizerAmbient",
    )

    val animatedPalette = remember(primaryColor, glowColor, highlightColor, ambientColor) {
        VisualizerPalette(primaryColor, glowColor, highlightColor, ambientColor)
    }
    return visualizerState to animatedPalette
}

/**
 * Lightweight audio-reactive halo drawn behind the player's centered album artwork.
 *
 * Uses a cached radial gradient inside [drawWithCache] driven strictly via hardware GPU transforms
 * ([graphicsLayer]) so Skia does not re-rasterize the large artwork backdrop on every frame.
 */
@Composable
internal fun ArtworkVisualizerHalo(
    state: VisualizerCanvasState,
    palette: VisualizerPalette,
    style: String,
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!visible) return
    val isCircular = AppSettings.sanitizeVisualizerStyle(style) == AppSettings.VISUALIZER_STYLE_CIRCULAR
    val ambientColor = palette.ambientTint

    Box(
        modifier = modifier
            .graphicsLayer {
                @Suppress("UNUSED_VARIABLE")
                val tick = state.frameTick
                val bass = state.bassLevel
                val energy = state.energyLevel
                val hasActivity = energy > 0.004f || isCircular
                val scale = if (hasActivity) 1.0f + bass * 0.075f else 1.0f
                scaleX = scale
                scaleY = scale
                alpha = when {
                    !hasActivity -> 0f
                    isCircular -> (0.28f + bass * 0.34f).coerceIn(0.20f, 0.65f)
                    else -> (0.16f + bass * 0.28f).coerceIn(0.12f, 0.50f)
                }
            }
            .drawWithCache {
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val haloRadius = (min(size.width, size.height) * 0.48f).coerceAtLeast(1f)
                val haloBrush = Brush.radialGradient(
                    0.0f to ambientColor.copy(alpha = 0.55f),
                    0.65f to ambientColor.copy(alpha = 0.32f),
                    1.0f to Color.Transparent,
                    center = Offset(cx, cy),
                    radius = haloRadius,
                )
                onDrawBehind {
                    drawCircle(
                        brush = haloBrush,
                        radius = haloRadius,
                        center = Offset(cx, cy),
                    )
                }
            }
    )
}

/**
 * Midnight Liquid Glass visualizer panel containing the active Canvas visualization and the
 * synchronized 4-style segmented pill selector (`Spectrum`, `Waveform`, `Circular`, `Particles`).
 */
@Composable
internal fun AudioVisualizerDeck(
    state: VisualizerCanvasState,
    palette: VisualizerPalette,
    style: String,
    onStyleSelected: (String) -> Unit,
    isLandscape: Boolean,
    modifier: Modifier = Modifier,
) {
    val cleanStyle = AppSettings.sanitizeVisualizerStyle(style)
    val blurEnabled = LocalGlassCapabilities.current.blurEnabled
    val containerFill = GlassTokens.fillFor(GlassTier.Subtle, blurEnabled)
    val styleTitle = styleLabel(cleanStyle)
    val canvasDescription = stringResource(R.string.visualizer_cd_canvas, styleTitle)
    val density = LocalDensity.current

    val spectrumBrush = remember(palette) {
        Brush.verticalGradient(
            0.0f to palette.highlight,
            0.45f to palette.primary,
            1.0f to palette.glow.copy(alpha = 0.72f),
        )
    }
    val waveformBrush = remember(palette) {
        Brush.horizontalGradient(
            listOf(
                palette.glow,
                palette.primary,
                palette.highlight,
                palette.primary,
                palette.glow,
            )
        )
    }
    val cachedStrokes = remember(density) {
        with(density) {
            CachedVisualizerStrokes(
                waveformGlow = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                waveformMain = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                waveformHighlight = Stroke(width = 0.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                circularRing = Stroke(width = 1.dp.toPx()),
            )
        }
    }

    val particlesAmbientBrush = remember(palette) {
        Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.65f to palette.glow.copy(alpha = 0.08f),
            1.0f to palette.glow.copy(alpha = 0.22f),
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(GlassShapes.md)
            .background(containerFill, GlassShapes.md)
            .drawBehind { drawRect(GlassTokens.SpecularSheenBrush) }
            .border(1.dp, GlassTokens.SpecularBorderBrush, GlassShapes.md)
            .padding(
                horizontal = if (isLandscape) 10.dp else 12.dp,
                vertical = if (isLandscape) 7.dp else 9.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 8.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isLandscape) 38.dp else 52.dp)
                .semantics { contentDescription = canvasDescription },
        ) {
            @Suppress("UNUSED_VARIABLE")
            val tick = state.frameTick
            when (cleanStyle) {
                AppSettings.VISUALIZER_STYLE_WAVEFORM ->
                    drawWaveformStyle(state, palette, waveformBrush, cachedStrokes)
                AppSettings.VISUALIZER_STYLE_CIRCULAR ->
                    drawCircularMiniStyle(state, palette, cachedStrokes.circularRing)
                AppSettings.VISUALIZER_STYLE_PARTICLES ->
                    drawParticlesStyle(state, palette, waveformBrush, particlesAmbientBrush)
                else -> drawSpectrumStyle(state, palette, spectrumBrush)
            }
        }

        VisualizerStyleSelector(
            selectedStyle = cleanStyle,
            palette = palette,
            blurEnabled = blurEnabled,
            onStyleSelected = onStyleSelected,
        )
    }
}

@Composable
private fun VisualizerStyleSelector(
    selectedStyle: String,
    palette: VisualizerPalette,
    blurEnabled: Boolean,
    onStyleSelected: (String) -> Unit,
) {
    val selectorDesc = stringResource(R.string.visualizer_cd_style_selector)
    val pillBackground = if (blurEnabled) GlassTokens.CanvasObsidian.copy(alpha = 0.52f) else GlassTokens.FillPillFallback

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(pillBackground, CircleShape)
            .border(1.dp, GlassTokens.SubtleBorderBrush, CircleShape)
            .padding(3.dp)
            .semantics { contentDescription = selectorDesc },
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (option in VISUALIZER_STYLE_OPTIONS) {
            val selected = option.key == selectedStyle
            val label = stringResource(option.labelRes)
            val actionDesc = stringResource(R.string.visualizer_cd_select_style, label)
            val pillFill = if (selected) palette.glow.copy(alpha = 0.42f) else Color.Transparent
            val textColor = if (selected) GlassTokens.TextPrimary else GlassTokens.TextSecondary

            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 34.dp)
                    .clip(CircleShape)
                    .background(pillFill, CircleShape)
                    .then(
                        if (selected) {
                            Modifier.border(1.dp, palette.highlight.copy(alpha = 0.55f), CircleShape)
                        } else {
                            Modifier
                        }
                    )
                    .clickable { onStyleSelected(option.key) }
                    .semantics {
                        role = Role.Tab
                        this.selected = selected
                        contentDescription = actionDesc
                    }
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = GlassTypography.chipLabel.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private class CachedVisualizerStrokes(
    val waveformGlow: Stroke,
    val waveformMain: Stroke,
    val waveformHighlight: Stroke,
    val circularRing: Stroke,
)

private fun DrawScope.drawSpectrumStyle(
    state: VisualizerCanvasState,
    palette: VisualizerPalette,
    barBrush: Brush,
) {
    val count = VisualizerRuntime.BAND_COUNT
    val gap = 3.dp.toPx()
    val totalGap = gap * (count - 1)
    val barWidth = ((size.width - totalGap) / count).coerceAtLeast(2.dp.toPx())
    val stepX = barWidth + gap
    val minHeight = 3.dp.toPx()
    val maxHeight = size.height - 4.dp.toPx()
    val glowPad = 2.dp.toPx()
    val halfGlowPad = barWidth * 0.25f
    val glowWidth = barWidth * 1.5f
    val corner = CornerRadius(barWidth * 0.5f, barWidth * 0.5f)
    val glowRadius = CornerRadius(barWidth * 0.85f, barWidth * 0.85f)

    for (i in 0 until count) {
        val level = state.displayBands[i]
        val barHeight = (minHeight + level * maxHeight).coerceAtMost(size.height)
        val left = i * stepX
        val top = size.height - barHeight

        if (level > 0.08f) {
            drawRoundRect(
                color = palette.glow.copy(alpha = (level * 0.24f).coerceIn(0.03f, 0.24f)),
                topLeft = Offset((left - halfGlowPad).coerceAtLeast(0f), (top - glowPad).coerceAtLeast(0f)),
                size = Size(glowWidth, (barHeight + glowPad).coerceAtMost(size.height)),
                cornerRadius = glowRadius,
            )
        }
        drawRoundRect(
            brush = barBrush,
            topLeft = Offset(left, top),
            size = Size(barWidth, barHeight),
            cornerRadius = corner,
        )
    }
}

private fun DrawScope.drawWaveformStyle(
    state: VisualizerCanvasState,
    palette: VisualizerPalette,
    strokeBrush: Brush,
    strokes: CachedVisualizerStrokes,
) {
    val points = state.smoothedWave
    val count = VisualizerCanvasState.WAVEFORM_POINTS
    if (count < 2) return

    val centerY = size.height * 0.5f
    val amplitude = (size.height * 0.44f).coerceAtLeast(4.dp.toPx())
    val stepX = size.width / (count - 1).toFloat()

    val path = state.waveformPath
    path.reset()
    val firstY = centerY + points[0] * amplitude
    path.moveTo(0f, firstY)

    var prevX = 0f
    var prevY = firstY
    for (i in 1 until count) {
        val x = i * stepX
        val y = centerY + points[i] * amplitude
        val midX = (prevX + x) * 0.5f
        val midY = (prevY + y) * 0.5f
        path.quadraticTo(prevX, prevY, midX, midY)
        prevX = x
        prevY = y
    }
    path.lineTo(size.width, prevY)

    // Baseline hairline for Midnight Glass depth when paused or silent.
    drawLine(
        color = Color.White.copy(alpha = 0.08f),
        start = Offset(0f, centerY),
        end = Offset(size.width, centerY),
        strokeWidth = 1.dp.toPx(),
    )
    drawPath(
        path = path,
        color = palette.glow.copy(alpha = 0.22f + state.energyLevel * 0.16f),
        style = strokes.waveformGlow,
    )
    drawPath(
        path = path,
        brush = strokeBrush,
        style = strokes.waveformMain,
    )
    drawPath(
        path = path,
        color = Color.White.copy(alpha = 0.24f + state.energyLevel * 0.18f),
        style = strokes.waveformHighlight,
    )
}

private fun DrawScope.drawCircularMiniStyle(
    state: VisualizerCanvasState,
    palette: VisualizerPalette,
    ringStroke: Stroke,
) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val maxR = min(size.width, size.height) * 0.46f
    val innerR = maxR * 0.44f
    val maxLen = maxR - innerR

    drawCircle(
        color = palette.glow.copy(alpha = 0.18f + state.bassLevel * 0.22f),
        radius = innerR * (0.85f + state.bassLevel * 0.18f),
        center = Offset(cx, cy),
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.20f),
        radius = innerR,
        center = Offset(cx, cy),
        style = ringStroke,
    )

    val spokes = VisualizerRuntime.BAND_COUNT
    val angleBase = state.rotationPhaseRad - (PI / 2.0).toFloat()
    val cosB = cos(angleBase.toDouble()).toFloat()
    val sinB = sin(angleBase.toDouble()).toFloat()
    val unitCos = VisualizerCanvasState.CIRCULAR_UNIT_COS
    val unitSin = VisualizerCanvasState.CIRCULAR_UNIT_SIN
    val strokeW = 2.dp.toPx()
    val minLenPx = 1.5.dp.toPx()

    for (i in 0 until spokes) {
        val level = state.displayBands[i]
        val uCos = unitCos[i]
        val uSin = unitSin[i]
        val cosT = cosB * uCos - sinB * uSin
        val sinT = sinB * uCos + cosB * uSin
        val len = minLenPx + level * maxLen
        val endR = innerR + len
        drawLine(
            color = if (level > 0.5f) palette.highlight else palette.primary.copy(alpha = 0.55f + level * 0.42f),
            start = Offset(cx + cosT * innerR, cy + sinT * innerR),
            end = Offset(cx + cosT * endR, cy + sinT * endR),
            strokeWidth = strokeW,
            cap = StrokeCap.Round,
        )
    }

    // Subtle symmetric side pulse bars balancing wide deck horizontal space cleanly.
    val span = (cx - maxR - 14.dp.toPx()).coerceAtLeast(0f)
    if (span > 16.dp.toPx()) {
        val midLevel = state.energyLevel
        val sidePad = 10.dp.toPx()
        val pulseLen = span * (0.25f + midLevel * 0.75f)
        val sideColor = palette.primary.copy(alpha = 0.22f + midLevel * 0.35f)
        drawLine(
            color = sideColor,
            start = Offset(sidePad, cy),
            end = Offset(sidePad + pulseLen, cy),
            strokeWidth = strokeW,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = sideColor,
            start = Offset(size.width - sidePad, cy),
            end = Offset(size.width - sidePad - pulseLen, cy),
            strokeWidth = strokeW,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawParticlesStyle(
    state: VisualizerCanvasState,
    palette: VisualizerPalette,
    horizonBrush: Brush,
    ambientBrush: Brush,
) {
    // Single cached bass-reactive ambient wash avoids 28 redundant full-field glow overdraws.
    drawRect(
        brush = ambientBrush,
        alpha = 0.45f + state.bassLevel * 0.55f,
    )

    val horizonY = size.height - 2.dp.toPx()
    // Grounding soft horizon line reacting subtly to bass.
    drawLine(
        brush = horizonBrush,
        start = Offset(0f, horizonY),
        end = Offset(size.width, horizonY),
        strokeWidth = 1.5.dp.toPx(),
        alpha = 0.22f + state.bassLevel * 0.38f,
    )

    val count = VisualizerCanvasState.PARTICLE_COUNT
    val bassBoost = (1f + state.bassLevel * 0.45f) * 1.dp.toPx()
    val padX = 8.dp.toPx()
    val padY = 6.dp.toPx()
    val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
    val usableH = (size.height - padY * 2f - 4.dp.toPx()).coerceAtLeast(1f)
    for (i in 0 until count) {
        val x = padX + state.particleX[i] * usableW
        val y = padY + state.particleY[i] * usableH
        val radius = state.particleRadius[i] * bassBoost
        val alpha = state.particleAlpha[i]
        val center = Offset(x, y)

        if (state.particleHasHalo[i]) {
            drawCircle(
                color = palette.glow.copy(alpha = (alpha * 0.28f).coerceIn(0.04f, 0.26f)),
                radius = radius * 1.70f,
                center = center,
            )
        }
        drawCircle(
            color = if (state.particleHighlight[i]) {
                palette.highlight.copy(alpha = alpha)
            } else {
                palette.primary.copy(alpha = alpha)
            },
            radius = radius,
            center = center,
        )
    }
}

@Composable
private fun styleLabel(styleKey: String): String = when (styleKey) {
    AppSettings.VISUALIZER_STYLE_WAVEFORM -> stringResource(R.string.settings_visualizer_style_waveform)
    AppSettings.VISUALIZER_STYLE_CIRCULAR -> stringResource(R.string.settings_visualizer_style_circular)
    AppSettings.VISUALIZER_STYLE_PARTICLES -> stringResource(R.string.settings_visualizer_style_particles)
    else -> stringResource(R.string.settings_visualizer_style_spectrum)
}

private data class VisualizerStyleOption(
    val key: String,
    val labelRes: Int,
)

private val VISUALIZER_STYLE_OPTIONS = listOf(
    VisualizerStyleOption(AppSettings.VISUALIZER_STYLE_SPECTRUM, R.string.settings_visualizer_style_spectrum),
    VisualizerStyleOption(AppSettings.VISUALIZER_STYLE_WAVEFORM, R.string.settings_visualizer_style_waveform),
    VisualizerStyleOption(AppSettings.VISUALIZER_STYLE_CIRCULAR, R.string.settings_visualizer_style_circular),
    VisualizerStyleOption(AppSettings.VISUALIZER_STYLE_PARTICLES, R.string.settings_visualizer_style_particles),
)
