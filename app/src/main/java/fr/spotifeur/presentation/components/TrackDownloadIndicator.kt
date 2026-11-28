package fr.spotifeur.presentation.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.spotifeur.R
import fr.spotifeur.playback.DownloadCenter
import fr.spotifeur.ui.glass.GlassMotionSpecs
import fr.spotifeur.ui.glass.GlassMotionSprings
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.glass.LocalGlassMotion

private enum class TrackDownloadVisualState { COMPLETE, FAILED, PROGRESS, INDETERMINATE }

/** A track's stored state is independent of the album or playlist currently displaying it. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun TrackDownloadIndicator(
    trackId: String,
    title: String,
    useGlass: Boolean = false,
) {
    val downloads by DownloadCenter.downloads.collectAsStateWithLifecycle()
    val entry = downloads[trackId] ?: return
    val label = when {
        entry.isComplete -> stringResource(R.string.track_download_complete, title)
        entry.failed -> stringResource(R.string.track_download_failed, title)
        entry.paused -> stringResource(R.string.track_download_paused, title)
        entry.queued -> stringResource(R.string.track_download_queued, title)
        else -> stringResource(R.string.track_download_progress, title, entry.percent.toInt().coerceIn(0, 99))
    }
    val accentTint = if (useGlass) GlassTokens.VioletHighlight else MaterialTheme.colorScheme.primary
    val errorTint = if (useGlass) GlassTokens.TextError else MaterialTheme.colorScheme.error
    val trackBg = if (useGlass) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
    val motion = LocalGlassMotion.current
    val animatedProgress by animateFloatAsState(
        targetValue = (entry.percent / 100f).coerceIn(0f, 1f),
        animationSpec = motion.spec(GlassMotionSpecs.FastFloat),
        label = "trackDownloadProgress",
    )
    val visualState = when {
        entry.isComplete -> TrackDownloadVisualState.COMPLETE
        entry.failed -> TrackDownloadVisualState.FAILED
        entry.paused || (!entry.queued && entry.percent > 0f) -> TrackDownloadVisualState.PROGRESS
        else -> TrackDownloadVisualState.INDETERMINATE
    }
    val modifier = Modifier.size(18.dp)
    AnimatedContent(
        targetState = visualState,
        transitionSpec = {
            (fadeIn(motion.spec(GlassMotionSpecs.VeryFastFloat)) +
                scaleIn(initialScale = 0.85f, animationSpec = motion.spec(GlassMotionSprings.snappy())))
                .togetherWith(
                    fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat)) +
                        scaleOut(targetScale = 0.85f, animationSpec = motion.spec(GlassMotionSpecs.FastExitFloat))
                )
        },
        label = "trackDownloadState",
    ) { state ->
        when (state) {
            TrackDownloadVisualState.COMPLETE ->
                Icon(Icons.Rounded.DownloadForOffline, label, modifier, tint = accentTint)
            TrackDownloadVisualState.FAILED ->
                Icon(Icons.Outlined.ErrorOutline, label, modifier, tint = errorTint)
            TrackDownloadVisualState.PROGRESS ->
                CircularProgressIndicator(
                    progress = { animatedProgress },
                    modifier = modifier.semantics { contentDescription = label },
                    color = accentTint,
                    strokeWidth = 2.dp,
                    trackColor = trackBg,
                )
            TrackDownloadVisualState.INDETERMINATE ->
                CircularProgressIndicator(
                    modifier = modifier.semantics { contentDescription = label },
                    color = accentTint,
                    strokeWidth = 2.dp,
                )
        }
    }
    Spacer(Modifier.width(6.dp))
}
