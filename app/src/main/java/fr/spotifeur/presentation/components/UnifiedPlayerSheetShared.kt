@file:kotlin.OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package fr.spotifeur.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.size.Size
import fr.spotifeur.R
import fr.spotifeur.data.model.Song
import fr.spotifeur.ui.glass.GlassCircleIconButton
import fr.spotifeur.ui.glass.GlassMotionSpecs
import fr.spotifeur.ui.glass.GlassMotionSprings
import fr.spotifeur.ui.glass.GlassShapes
import fr.spotifeur.ui.glass.GlassTier
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.glass.GlassTypography
import fr.spotifeur.ui.glass.LocalGlassMotion
import fr.spotifeur.ui.theme.GoogleSansRounded

internal val LocalMaterialTheme = compositionLocalOf<ColorScheme> { error("No ColorScheme provided") }

val MiniPlayerHeight = 64.dp
const val ANIMATION_DURATION_MS = 255
val MiniPlayerBottomSpacer = 10.dp

@Composable
fun getNavigationBarHeight(): Dp {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    return sanitizeNavigationBarBottomInset(insets.calculateBottomPadding())
}

@Composable
internal fun MiniPlayerContentInternal(
    song: Song,
    isPlaying: Boolean,
    isCastConnecting: Boolean,
    isPreparingPlayback: Boolean,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    currentPositionProvider: () -> Long = { 0L },
    totalDurationMs: Long = 0L,
    artworkAccentColor: Color = GlassTokens.VioletAccent,
    canScroll: Boolean = true,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val controlsEnabled = !isCastConnecting && !isPreparingPlayback
    val glowAccent = artworkAccentColor.takeIf { it != Color.Transparent && it != Color.Unspecified }
        ?: GlassTokens.VioletAccent
    val glowBrush = remember(glowAccent) {
        Brush.radialGradient(
            colors = listOf(glowAccent.copy(alpha = 0.28f), Color.Transparent)
        )
    }
    val progressBrush = remember {
        Brush.horizontalGradient(
            colors = listOf(GlassTokens.VioletGlow, GlassTokens.VioletAccent, GlassTokens.VioletHighlight)
        )
    }

    Box(modifier = modifier.fillMaxWidth().height(MiniPlayerHeight)) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 10.dp, end = 12.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val motion = LocalGlassMotion.current
            val albumArtModel = song.albumArtUriString?.takeIf { it.isNotBlank() }
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(glowBrush)
                )
                Crossfade(
                    targetState = song.id to albumArtModel,
                    animationSpec = motion.spec(GlassMotionSpecs.StandardFloat),
                    label = "miniPlayerArtworkCrossfade",
                ) { (_, artUri) ->
                    SmartImage(
                        model = artUri,
                        contentDescription = stringResource(R.string.album_cover_for, song.title),
                        shape = GlassShapes.xs,
                        targetSize = Size(150, 150),
                        modifier = Modifier
                            .size(44.dp)
                            .border(0.75.dp, Color.White.copy(alpha = 0.22f), GlassShapes.xs),
                        placeholderModel = if (artUri?.startsWith("telegram_art") == true) {
                            "$artUri?quality=thumb"
                        } else null,
                    )
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = isCastConnecting,
                    enter = fadeIn(motion.spec(GlassMotionSpecs.VeryFastFloat)) +
                        scaleIn(initialScale = 0.85f, animationSpec = motion.spec(GlassMotionSprings.standard())),
                    exit = fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat)) +
                        scaleOut(targetScale = 0.85f, animationSpec = motion.spec(GlassMotionSpecs.FastExitFloat)),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = GlassTokens.TextPrimary,
                    )
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = !isCastConnecting && isPreparingPlayback,
                    enter = fadeIn(motion.spec(GlassMotionSpecs.VeryFastFloat)) +
                        scaleIn(initialScale = 0.85f, animationSpec = motion.spec(GlassMotionSprings.standard())),
                    exit = fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat)) +
                        scaleOut(targetScale = 0.85f, animationSpec = motion.spec(GlassMotionSpecs.FastExitFloat)),
                ) {
                    CircularWavyProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = GlassTokens.VioletAccent,
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                val titleStyle = GlassTypography.cardTitle.copy(
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.2).sp,
                    fontFamily = GoogleSansRounded,
                    shadow = null,
                    color = GlassTokens.TextPrimary,
                )
                val artistStyle = GlassTypography.cardSubtitle.copy(
                    fontSize = 12.sp,
                    letterSpacing = 0.sp,
                    fontFamily = GoogleSansRounded,
                    color = GlassTokens.TextSecondary,
                )

                AutoScrollingText(
                    text = when {
                        isCastConnecting -> "Connecting to device…"
                        isPreparingPlayback -> "Preparing playback…"
                        else -> song.title
                    },
                    style = titleStyle,
                    gradientEdgeColor = GlassTokens.CharcoalSurface,
                    canScroll = canScroll,
                )
                AutoScrollingText(
                    text = if (isPreparingPlayback) stringResource(R.string.player_loading_audio) else song.displayArtist,
                    style = artistStyle,
                    gradientEdgeColor = GlassTokens.CharcoalSurface,
                    canScroll = canScroll,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassCircleIconButton(
                    onClick = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPrevious()
                    },
                    contentDescription = stringResource(R.string.player_cd_previous),
                    size = 34.dp,
                    enabled = controlsEnabled,
                    tier = GlassTier.Subtle,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = null,
                        tint = GlassTokens.TextPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }

                GlassCircleIconButton(
                    onClick = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPlayPause()
                    },
                    contentDescription = stringResource(if (isPlaying) R.string.player_cd_pause else R.string.common_play),
                    size = 38.dp,
                    enabled = controlsEnabled,
                    tier = GlassTier.Accent,
                    borderBrush = GlassTokens.VioletBorderBrush,
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = GlassTokens.TextPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }

                GlassCircleIconButton(
                    onClick = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onNext()
                    },
                    contentDescription = stringResource(R.string.player_cd_next),
                    size = 34.dp,
                    enabled = controlsEnabled,
                    tier = GlassTier.Subtle,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = null,
                        tint = GlassTokens.TextPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // Draw-phase hairline playback progress bar along bottom edge (zero per-tick recomposition).
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 2.dp)
                .height(2.dp)
                .drawBehind {
                    val corner = CornerRadius(size.height / 2f, size.height / 2f)
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.12f),
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = corner,
                    )
                    if (totalDurationMs > 0L) {
                        val fraction = (currentPositionProvider().toFloat() / totalDurationMs.toFloat())
                            .coerceIn(0f, 1f)
                        if (fraction > 0f) {
                            drawRoundRect(
                                brush = progressBrush,
                                topLeft = Offset.Zero,
                                size = ComposeSize(size.width * fraction, size.height),
                                cornerRadius = corner,
                            )
                        }
                    }
                }
        )
    }
}
