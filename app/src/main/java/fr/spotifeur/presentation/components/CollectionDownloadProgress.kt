package fr.spotifeur.presentation.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.spotifeur.R
import fr.spotifeur.data.Music
import fr.spotifeur.presentation.viewmodel.PlayerViewModel
import fr.spotifeur.playback.downloadProgressText
import fr.spotifeur.ui.glass.GlassMotionSpecs
import fr.spotifeur.ui.glass.GlassMotionSprings
import fr.spotifeur.ui.glass.GlassShapes
import fr.spotifeur.ui.glass.GlassSurface
import fr.spotifeur.ui.glass.GlassTier
import fr.spotifeur.ui.glass.GlassTonalButton
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.glass.LocalGlassMotion
import fr.spotifeur.ui.glass.glassPressScale

@Composable
fun CollectionDownloadButton(ui: PlayerViewModel, item: Music) {
    val collections by ui.downloadCollections.collectAsStateWithLifecycle()
    val preparations by ui.downloadPreparations.collectAsStateWithLifecycle()
    val progress = collections[item.id]
    val complete = progress?.isComplete == true
    val requested = progress != null || item.id in preparations
    val motion = LocalGlassMotion.current
    val interaction = remember { MutableInteractionSource() }
    val containerColor by animateColorAsState(
        targetValue = if (complete) GlassTokens.FillAccent else GlassTokens.FillSubtle,
        animationSpec = motion.spec(GlassMotionSpecs.FastColor),
        label = "collectionDownloadContainer",
    )
    val contentColor by animateColorAsState(
        targetValue = if (complete) GlassTokens.VioletHighlight else GlassTokens.TextPrimary,
        animationSpec = motion.spec(GlassMotionSpecs.FastColor),
        label = "collectionDownloadContent",
    )
    FilledTonalIconButton(
        onClick = { ui.toggleDownloadItem(item) },
        interactionSource = interaction,
        modifier = Modifier
            .glassPressScale(interaction)
            .border(
                width = if (complete) 1.dp else 0.75.dp,
                brush = if (complete) GlassTokens.VioletBorderBrush else GlassTokens.SpecularBorderBrush,
                shape = CircleShape,
            ),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
    ) {
        val label = stringResource(if (complete) R.string.download_remove else if (requested) R.string.download_cancel else R.string.download_action)
        AnimatedContent(
            targetState = complete,
            transitionSpec = {
                (fadeIn(motion.spec(GlassMotionSpecs.VeryFastFloat)) +
                    scaleIn(initialScale = 0.85f, animationSpec = motion.spec(GlassMotionSprings.snappy())))
                    .togetherWith(
                        fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat)) +
                            scaleOut(targetScale = 0.85f, animationSpec = motion.spec(GlassMotionSpecs.FastExitFloat))
                    )
            },
            label = "collectionDownloadIcon",
        ) { isDone ->
            Icon(
                if (isDone) Icons.Rounded.DownloadForOffline else Icons.Outlined.DownloadForOffline,
                label,
            )
        }
    }
}

@Composable
fun CollectionDownloadProgress(ui: PlayerViewModel, item: Music) {
    val collections by ui.downloadCollections.collectAsStateWithLifecycle()
    val preparations by ui.downloadPreparations.collectAsStateWithLifecycle()
    if (item.id in preparations) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            shape = GlassShapes.md,
            tier = GlassTier.Subtle,
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.download_preparing), style = MaterialTheme.typography.labelMedium, color = GlassTokens.TextPrimary)
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().clip(CircleShape),
                    color = GlassTokens.VioletPrimary,
                    trackColor = Color.White.copy(alpha = 0.14f),
                )
            }
        }
        return
    }
    val progress = collections[item.id] ?: return
    if (progress.isComplete) return
    val context = LocalContext.current
    val motion = LocalGlassMotion.current
    val animatedPercent by animateFloatAsState(
        targetValue = (progress.percent / 100f).coerceIn(0f, 1f),
        animationSpec = motion.spec(GlassMotionSpecs.StandardFloat),
        label = "collectionDownloadPercent",
    )
    val indicatorColor by animateColorAsState(
        targetValue = if (progress.failed) GlassTokens.TextError else GlassTokens.VioletPrimary,
        animationSpec = motion.spec(GlassMotionSpecs.FastColor),
        label = "collectionDownloadIndicatorColor",
    )
    GlassSurface(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        shape = GlassShapes.md,
        tier = if (progress.failed) GlassTier.Standard else GlassTier.Subtle,
        borderBrush = if (progress.failed) GlassTokens.ErrorBorderBrush else GlassTokens.SubtleBorderBrush,
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                downloadProgressText(context, progress.percent, progress.completed, progress.total, progress.remainingSeconds),
                style = MaterialTheme.typography.labelMedium,
                color = GlassTokens.TextPrimary,
            )
            LinearProgressIndicator(
                progress = { animatedPercent },
                modifier = Modifier.fillMaxWidth().clip(CircleShape),
                color = indicatorColor,
                trackColor = Color.White.copy(alpha = 0.14f),
            )
            if (progress.paused) Text(stringResource(R.string.download_waiting_network), style = MaterialTheme.typography.bodySmall, color = GlassTokens.TextSecondary)
            if (progress.failed) {
                GlassTonalButton(onClick = { ui.downloadItem(item) }) {
                    Text(stringResource(R.string.download_retry_needed))
                }
            }
        }
    }
}
